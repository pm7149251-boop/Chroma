package com.example.ui

import android.app.Application
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.StudioRepository
import com.example.engine.NativeEngine
import com.example.model.ActivePanel
import com.example.model.AppScreen
import com.example.model.ArtworkRecord
import com.example.model.BlendMode
import com.example.model.BrushPreset
import com.example.model.BrushSettings
import com.example.model.BuiltInPalettes
import com.example.model.BuiltInPresets
import com.example.model.ColorFormat
import com.example.model.ColorPalette
import com.example.model.GalleryFilter
import com.example.model.LayerState
import com.example.model.LoupeState
import com.example.model.OklabColor
import com.example.model.OklchColor
import com.example.model.ToolType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class ChromaUiState(
    val screen: AppScreen = AppScreen.GALLERY,
    val artworks: List<ArtworkRecord> = emptyList(),
    val galleryFilter: GalleryFilter = GalleryFilter.ALL,
    val selectedArtworkIds: Set<String> = emptySet(),
    val currentArtwork: ArtworkRecord? = null,
    val tool: ToolType = ToolType.BRUSH,
    val colorFormat: ColorFormat = ColorFormat.OKLCH,
    val oklch: OklchColor = OklchColor(l = 0.25f, c = 0.02f, h = 250f),
    val oklab: OklabColor = OklabColor(l = 0.25f, a = -0.007f, b = -0.019f),
    val colorArgb: Int = 0xFF1F2229.toInt(),
    val recentColors: List<Int> = listOf(
        0xFF1F2229.toInt(),
        0xFFE54D2E.toInt(),
        0xFFF7931A.toInt(),
        0xFF2B9A66.toInt(),
        0xFF0091FF.toInt(),
        0xFF8E4EC6.toInt(),
        0xFFEDEDEF.toInt(),
        0xFF7B7F8C.toInt(),
    ),
    val palettes: List<ColorPalette> = BuiltInPalettes.all,
    val activePaletteId: String = "studio",
    val loupe: LoupeState = LoupeState(),
    val brushSettings: BrushSettings = BuiltInPresets.brushPresets.first { it.id == "ink" }.settings,
    val eraserSettings: BrushSettings = BuiltInPresets.eraserPresets.first().settings,
    val activeBrushPresetId: String = "ink",
    val activeEraserPresetId: String = "eraser_smooth",
    val customPresets: List<BrushPreset> = emptyList(),
    val canvasWidth: Int = 1080,
    val canvasHeight: Int = 1440,
    val zoom: Float = 1.0f,
    val rotationRad: Float = 0.0f,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val bgTransparent: Boolean = true,
    val layers: List<LayerState> = emptyList(),
    val layerThumbs: Map<Int, ImageBitmap> = emptyMap(),
    val activeLayerId: Int = 1,
    val activePanel: ActivePanel = ActivePanel.NONE,
    val statusMessage: String? = null,
    val showQuickPaletteBar: Boolean = true,
    val showQuickBrushBar: Boolean = true,
) {
    val activeSettings: BrushSettings
        get() = if (tool == ToolType.ERASER) eraserSettings else brushSettings

    val activePresetId: String
        get() = if (tool == ToolType.ERASER) activeEraserPresetId else activeBrushPresetId

    val activePalette: ColorPalette
        get() = palettes.firstOrNull { it.id == activePaletteId } ?: BuiltInPalettes.all.first()

    val isMultiSelecting: Boolean
        get() = selectedArtworkIds.isNotEmpty()

    val filteredArtworks: List<ArtworkRecord>
        get() = when (galleryFilter) {
            GalleryFilter.ALL, GalleryFilter.PINNED -> artworks
                .filter { !it.archived && !it.trashed }
                .sortedWith(compareByDescending<ArtworkRecord> { it.pinned }.thenByDescending { it.updatedAt })
            GalleryFilter.ARCHIVED -> artworks
                .filter { it.archived && !it.trashed }
                .sortedWith(compareByDescending<ArtworkRecord> { it.pinned }.thenByDescending { it.updatedAt })
            GalleryFilter.TRASH -> artworks
                .filter { it.trashed }
                .sortedByDescending { it.updatedAt }
        }
}

class CanvasViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = StudioRepository(application.applicationContext)
    private val _uiState = MutableStateFlow(ChromaUiState())
    val uiState: StateFlow<ChromaUiState> = _uiState.asStateFlow()

    private var lastSyncedVersion = -1L
    private var lastSyncedThumbVersion = -1L
    private var requestRenderCallback: (() -> Unit)? = null
    private var pendingInitAction: (() -> Unit)? = null
    private var editorReturnScreen: AppScreen = AppScreen.GALLERY
    private var dropperDragActive: Boolean = false
    private var dropperBaselineRecents: List<Int>? = null

    init {
        val initColor = _uiState.value.colorArgb
        val lab = NativeEngine.argbToOklab(initColor)
        val lch = NativeEngine.argbToOklch(initColor)
        _uiState.update {
            it.copy(
                oklab = OklabColor(lab[0], lab[1], lab[2]),
                oklch = OklchColor(lch[0], lch[1], lch[2]),
            )
        }
        pushColorToEngine(initColor)
        pushBrushSettingsToEngine(false, _uiState.value.brushSettings)
        pushBrushSettingsToEngine(true, _uiState.value.eraserSettings)
        NativeEngine.setTool(ToolType.BRUSH.id)

        // Load saved gallery artworks & custom color palettes
        viewModelScope.launch {
            val savedArtworks = repository.loadArtworks()
            val customPalettes = repository.loadCustomPalettes()
            _uiState.update {
                it.copy(
                    artworks = savedArtworks,
                    palettes = BuiltInPalettes.all + customPalettes,
                )
            }
        }
    }

    // ---------- Gallery Navigation & Actions ----------

    fun setGalleryFilter(filter: GalleryFilter) {
        _uiState.update { it.copy(galleryFilter = filter, selectedArtworkIds = emptySet()) }
    }

    fun toggleArtworkSelection(id: String) {
        _uiState.update { state ->
            val next = if (id in state.selectedArtworkIds) {
                state.selectedArtworkIds - id
            } else {
                state.selectedArtworkIds + id
            }
            state.copy(selectedArtworkIds = next)
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedArtworkIds = emptySet()) }
    }

    fun selectAllVisible() {
        _uiState.update { state ->
            state.copy(selectedArtworkIds = state.filteredArtworks.map { it.id }.toSet())
        }
    }

    fun createAndOpenArtwork(name: String, width: Int, height: Int, bgTransparent: Boolean) {
        val safeW = width.coerceIn(128, 4096)
        val safeH = height.coerceIn(128, 4096)
        editorReturnScreen = AppScreen.GALLERY
        viewModelScope.launch {
            val record = repository.createArtwork(name, safeW, safeH, bgTransparent)
            pendingInitAction = {
                NativeEngine.setBackground(bgTransparent, 1f, 1f, 1f)
                NativeEngine.newCanvas(safeW, safeH)
                NativeEngine.setTool(ToolType.BRUSH.id)
            }
            _uiState.update {
                it.copy(
                    artworks = listOf(record) + it.artworks,
                    currentArtwork = record,
                    canvasWidth = safeW,
                    canvasHeight = safeH,
                    bgTransparent = bgTransparent,
                    tool = ToolType.BRUSH,
                    activePanel = ActivePanel.NONE,
                    selectedArtworkIds = emptySet(),
                    screen = AppScreen.EDITOR,
                )
            }
        }
    }

    fun openViewer(record: ArtworkRecord) {
        _uiState.update {
            it.copy(
                currentArtwork = record,
                selectedArtworkIds = emptySet(),
                activePanel = ActivePanel.NONE,
                screen = AppScreen.VIEWER,
            )
        }
    }

    fun setCurrentViewerArtwork(record: ArtworkRecord) {
        _uiState.update { it.copy(currentArtwork = record) }
    }

    fun closeViewerToGallery() {
        _uiState.update { it.copy(screen = AppScreen.GALLERY, activePanel = ActivePanel.NONE) }
    }

    fun togglePinArtwork(id: String) = mutateByIds(setOf(id)) { list ->
        list.map { it.copy(pinned = !it.pinned) }
    }

    fun toggleArchiveArtwork(id: String) = mutateByIds(setOf(id)) { list ->
        list.map { it.copy(archived = !it.archived, trashed = false) }
    }

    fun trashArtwork(id: String) {
        mutateByIds(setOf(id)) { list ->
            list.map { it.copy(trashed = true, pinned = false) }
        }
        _uiState.update { if (it.screen == AppScreen.VIEWER) it.copy(screen = AppScreen.GALLERY) else it }
    }

    fun restoreArtwork(id: String) = mutateByIds(setOf(id)) { list ->
        list.map { it.copy(trashed = false) }
    }

    fun importImageFromUri(uri: Uri) {
        viewModelScope.launch {
            val record = repository.importArtworkFromUri(uri)
            if (record != null) {
                val refreshed = repository.loadArtworks()
                _uiState.update { it.copy(artworks = refreshed) }
                openArtwork(record)
            } else {
                _uiState.update { it.copy(statusMessage = "Import failed") }
            }
        }
    }

    fun duplicateArtwork(record: ArtworkRecord) {
        viewModelScope.launch {
            val copy = repository.duplicateArtwork(record)
            val refreshed = repository.loadArtworks()
            _uiState.update { it.copy(artworks = refreshed, currentArtwork = copy) }
        }
    }

    fun deleteArtworkPermanently(id: String) {
        viewModelScope.launch {
            repository.deleteArtworkPermanently(setOf(id))
            val refreshed = repository.loadArtworks()
            _uiState.update {
                it.copy(
                    artworks = refreshed,
                    currentArtwork = null,
                    screen = if (it.screen == AppScreen.VIEWER) AppScreen.GALLERY else it.screen,
                )
            }
        }
    }

    fun shareArtwork(context: Context, record: ArtworkRecord) {
        val uri = repository.getShareUri(record) ?: return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share"))
    }

    fun openArtwork(record: ArtworkRecord) {
        if (record.trashed) return
        editorReturnScreen = if (_uiState.value.screen == AppScreen.VIEWER) AppScreen.VIEWER else AppScreen.GALLERY
        viewModelScope.launch {
            val projFile = repository.getProjectFile(record)
            val hasProject = projFile.exists()
            val fallbackBmp = if (hasProject) null else repository.loadArtworkBitmap(record)
            pendingInitAction = {
                NativeEngine.setBackground(record.bgTransparent, 1f, 1f, 1f)
                val loaded = if (hasProject) {
                    NativeEngine.loadProjectFile(projFile.absolutePath)
                } else {
                    false
                }
                if (!loaded) {
                    if (fallbackBmp != null) {
                        NativeEngine.loadCanvasFromBitmap(fallbackBmp, record.bgTransparent)
                        fallbackBmp.recycle()
                    } else {
                        NativeEngine.newCanvas(record.width, record.height)
                    }
                }
                NativeEngine.setTool(ToolType.BRUSH.id)
            }
            _uiState.update {
                it.copy(
                    currentArtwork = record,
                    canvasWidth = record.width,
                    canvasHeight = record.height,
                    bgTransparent = record.bgTransparent,
                    tool = ToolType.BRUSH,
                    activePanel = ActivePanel.NONE,
                    selectedArtworkIds = emptySet(),
                    screen = AppScreen.EDITOR,
                )
            }
        }
    }

    fun saveAndExitToGallery() {
        val active = _uiState.value.currentArtwork
        val destination = editorReturnScreen
        if (active == null) {
            _uiState.update { it.copy(screen = AppScreen.GALLERY, activePanel = ActivePanel.NONE) }
            return
        }
        viewModelScope.launch {
            val projFile = repository.getProjectFile(active).apply { parentFile?.mkdirs() }
            val saved = awaitNativeCapture {
                NativeEngine.trySaveProjectBundle(
                    projFile.absolutePath,
                    active.imagePath,
                    active.thumbPath,
                )
            }
            if (saved) {
                val metrics = NativeEngine.getCanvasMetrics()
                val w = if (metrics.size >= 2) metrics[0] else active.width
                val h = if (metrics.size >= 2) metrics[1] else active.height
                val updated = repository.recordSavedArtwork(
                    active.copy(bgTransparent = _uiState.value.bgTransparent),
                    w,
                    h,
                )
                val refreshed = repository.loadArtworks()
                _uiState.update {
                    it.copy(
                        artworks = refreshed,
                        currentArtwork = updated,
                        screen = destination,
                        activePanel = ActivePanel.NONE,
                        loupe = LoupeState(),
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        screen = destination,
                        activePanel = ActivePanel.NONE,
                        loupe = LoupeState(),
                    )
                }
            }
        }
    }

    fun renameArtwork(id: String, newName: String) {
        val trimmed = newName.trim().ifEmpty { "Untitled" }
        viewModelScope.launch {
            val updated = _uiState.value.artworks.map {
                if (it.id == id) it.copy(name = trimmed, updatedAt = System.currentTimeMillis()) else it
            }
            repository.saveArtworksIndex(updated)
            _uiState.update {
                it.copy(
                    artworks = sortArtworks(updated),
                    currentArtwork = if (it.currentArtwork?.id == id) it.currentArtwork.copy(name = trimmed) else it.currentArtwork,
                )
            }
        }
    }

    fun togglePinSelected() = mutateSelected { list ->
        val allPinned = list.all { it.pinned }
        list.map { it.copy(pinned = !allPinned) }
    }

    fun toggleArchiveSelected() = mutateSelected { list ->
        val allArchived = list.all { it.archived }
        list.map { it.copy(archived = !allArchived, trashed = false) }
    }

    fun trashSelected() = mutateSelected { list ->
        list.map { it.copy(trashed = true, pinned = false) }
    }

    fun restoreSelected() = mutateSelected { list ->
        list.map { it.copy(trashed = false) }
    }

    fun duplicateSelected() {
        val ids = _uiState.value.selectedArtworkIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val targets = _uiState.value.artworks.filter { it.id in ids }
            targets.forEach { repository.duplicateArtwork(it) }
            val refreshed = repository.loadArtworks()
            _uiState.update { it.copy(artworks = refreshed, selectedArtworkIds = emptySet()) }
        }
    }

    fun deleteSelectedPermanently() {
        val ids = _uiState.value.selectedArtworkIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.deleteArtworkPermanently(ids)
            val refreshed = repository.loadArtworks()
            _uiState.update { it.copy(artworks = refreshed, selectedArtworkIds = emptySet()) }
        }
    }

    fun shareSelected(context: Context) {
        val ids = _uiState.value.selectedArtworkIds
        val records = _uiState.value.artworks.filter { it.id in ids }
        val uris = ArrayList(records.mapNotNull { repository.getShareUri(it) })
        if (uris.isEmpty()) return

        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "image/png"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        context.startActivity(Intent.createChooser(intent, "Share"))
        clearSelection()
    }

    private fun mutateSelected(transform: (List<ArtworkRecord>) -> List<ArtworkRecord>) {
        val ids = _uiState.value.selectedArtworkIds
        mutateByIds(ids, transform)
    }

    private fun mutateByIds(ids: Set<String>, transform: (List<ArtworkRecord>) -> List<ArtworkRecord>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val targets = _uiState.value.artworks.filter { it.id in ids }
            val changed = transform(targets).associateBy { it.id }
            val next = sortArtworks(_uiState.value.artworks.map { changed[it.id] ?: it })
            repository.saveArtworksIndex(next)
            _uiState.update { state ->
                val updatedCurrent = state.currentArtwork?.let { cur -> changed[cur.id] ?: cur }
                state.copy(
                    artworks = next,
                    currentArtwork = updatedCurrent,
                    selectedArtworkIds = if (ids == state.selectedArtworkIds) emptySet() else state.selectedArtworkIds,
                )
            }
        }
    }

    private fun sortArtworks(list: List<ArtworkRecord>): List<ArtworkRecord> =
        list.sortedWith(compareByDescending<ArtworkRecord> { it.pinned }.thenByDescending { it.updatedAt })

    // ---------- GL Surface Binding ----------

    fun onGlSurfaceReady() {
        val pending = pendingInitAction
        pendingInitAction = null
        if (pending != null) {
            pending()
        }
        pushColorToEngine(_uiState.value.colorArgb)
        pushBrushSettingsToEngine(false, _uiState.value.brushSettings)
        pushBrushSettingsToEngine(true, _uiState.value.eraserSettings)
        NativeEngine.setTool(_uiState.value.tool.id)
        requestRender()
    }

    fun attachRenderRequester(requester: () -> Unit) {
        requestRenderCallback = requester
        syncFromEngine()
        requester()
    }

    fun detachRenderRequester() {
        requestRenderCallback = null
    }

    fun requestRender() {
        requestRenderCallback?.invoke()
    }

    fun syncFromEngine() {
        val version = NativeEngine.getStateVersion()
        if (version == lastSyncedVersion) return
        lastSyncedVersion = version

        val metrics = NativeEngine.getCanvasMetrics()
        if (metrics.size < 7) return
        val layerInts = NativeEngine.getLayerInts()
        val layerNames = NativeEngine.getLayerNames()

        val layers = mutableListOf<LayerState>()
        val count = minOf(layerNames.size, layerInts.size / 4)
        for (i in 0 until count) {
            val base = i * 4
            layers.add(
                LayerState(
                    id = layerInts[base],
                    name = layerNames[i],
                    visible = layerInts[base + 1] == 1,
                    opacity = layerInts[base + 2] / 1000f,
                    blendMode = BlendMode.fromId(layerInts[base + 3]),
                )
            )
        }

        val picked = NativeEngine.consumePickedColor()
        val loupeArr = NativeEngine.getLoupeState()
        val newLoupe = if (loupeArr != null && loupeArr.size >= 124) {
            LoupeState(
                active = true,
                screenX = loupeArr[0].toFloat(),
                screenY = loupeArr[1].toFloat(),
                centerArgb = loupeArr[2],
                pixels = loupeArr.copyOfRange(3, 124),
            )
        } else {
            LoupeState(active = false)
        }

        val thumbVersion = NativeEngine.getLayerThumbVersion()
        val updatedThumbs = if (thumbVersion != lastSyncedThumbVersion) {
            lastSyncedThumbVersion = thumbVersion
            buildMap<Int, ImageBitmap> {
                for (layer in layers) {
                    val pixels = NativeEngine.getLayerThumb(layer.id)
                    if (pixels != null && pixels.size == 48 * 48) {
                        val bmp = Bitmap.createBitmap(pixels, 48, 48, Bitmap.Config.ARGB_8888)
                        put(layer.id, bmp.asImageBitmap())
                    }
                }
            }
        } else {
            null
        }

        _uiState.update { state ->
            var next = state.copy(
                canvasWidth = metrics[0],
                canvasHeight = metrics[1],
                activeLayerId = metrics[2],
                canUndo = metrics[3] == 1,
                canRedo = metrics[4] == 1,
                zoom = metrics[5] / 1000f,
                bgTransparent = metrics[6] == 1,
                rotationRad = if (metrics.size >= 8) metrics[7] / 1000f else state.rotationRad,
                layers = layers,
                layerThumbs = updatedThumbs ?: state.layerThumbs,
                loupe = newLoupe,
            )
            if (picked != null && picked.size >= 9) {
                val r = (picked[0].coerceIn(0f, 1f) * 255f + 0.5f).toInt()
                val g = (picked[1].coerceIn(0f, 1f) * 255f + 0.5f).toInt()
                val b = (picked[2].coerceIn(0f, 1f) * 255f + 0.5f).toInt()
                val argb = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                val recents = if (dropperDragActive) {
                    val baseline = dropperBaselineRecents ?: next.recentColors.also {
                        dropperBaselineRecents = it
                    }
                    (listOf(argb) + baseline.filter { it != argb }).take(8)
                } else {
                    (listOf(argb) + next.recentColors.filter { it != argb }).take(8)
                }
                next = next.copy(
                    colorArgb = argb,
                    oklab = OklabColor(picked[3], picked[4], picked[5]),
                    oklch = OklchColor(picked[6], picked[7], picked[8]),
                    recentColors = recents,
                )
            }
            next
        }
    }

    fun beginDropperDrag() {
        dropperDragActive = true
        dropperBaselineRecents = null
    }

    fun endDropperDrag() {
        dropperDragActive = false
        dropperBaselineRecents = null
    }

    fun selectTool(tool: ToolType) {
        _uiState.update { it.copy(tool = tool, loupe = LoupeState()) }
        NativeEngine.setTool(tool.id)
        requestRender()
    }

    fun togglePanel(panel: ActivePanel) {
        _uiState.update { state ->
            val closingColor = state.activePanel == ActivePanel.COLOR && panel != ActivePanel.NONE
            val updatedRecents = if (closingColor || (state.activePanel == ActivePanel.COLOR && state.activePanel == panel)) {
                (listOf(state.colorArgb) + state.recentColors.filter { it != state.colorArgb }).take(8)
            } else {
                state.recentColors
            }
            if (state.activePanel == panel) {
                state.copy(activePanel = ActivePanel.NONE, recentColors = updatedRecents)
            } else {
                state.copy(activePanel = panel, recentColors = updatedRecents)
            }
        }
    }

    fun closePanel() {
        _uiState.update { state ->
            val updatedRecents = if (state.activePanel == ActivePanel.COLOR) {
                (listOf(state.colorArgb) + state.recentColors.filter { it != state.colorArgb }).take(8)
            } else {
                state.recentColors
            }
            state.copy(activePanel = ActivePanel.NONE, recentColors = updatedRecents)
        }
    }

    fun toggleQuickPaletteBar() {
        _uiState.update { it.copy(showQuickPaletteBar = !it.showQuickPaletteBar) }
    }

    fun toggleQuickBrushBar() {
        _uiState.update { it.copy(showQuickBrushBar = !it.showQuickBrushBar) }
    }

    // ---------- Color (OKLCH / OKLab) & Palettes ----------

    fun setColorFormat(format: ColorFormat) {
        _uiState.update { it.copy(colorFormat = format) }
    }

    fun updateOklch(l: Float, c: Float, h: Float) {
        val clampedL = l.coerceIn(0f, 1f)
        val normH = ((h % 360f) + 360f) % 360f
        val maxC = NativeEngine.getMaxChromaForLH(clampedL, normH)
        val clampedC = c.coerceIn(0f, maxC)
        val argb = NativeEngine.oklchToArgb(clampedL, clampedC, normH)
        val lab = NativeEngine.oklchToOklab(clampedL, clampedC, normH)
        _uiState.update {
            it.copy(
                oklch = OklchColor(clampedL, clampedC, normH),
                oklab = OklabColor(lab[0], lab[1], lab[2]),
                colorArgb = argb,
            )
        }
        pushColorToEngine(argb)
    }

    fun updateOklab(l: Float, a: Float, b: Float) {
        val clampedL = l.coerceIn(0f, 1f)
        var clampedA = a.coerceIn(-0.37f, 0.37f)
        var clampedB = b.coerceIn(-0.37f, 0.37f)
        if (!NativeEngine.isOklabInGamut(clampedL, clampedA, clampedB)) {
            val boundsA = NativeEngine.getOklabAxisBounds(clampedL, clampedB, 1)
            if (boundsA[1] > boundsA[0]) {
                clampedA = clampedA.coerceIn(boundsA[0], boundsA[1])
            } else {
                val boundsB = NativeEngine.getOklabAxisBounds(clampedL, clampedA, 2)
                if (boundsB[1] > boundsB[0]) {
                    clampedB = clampedB.coerceIn(boundsB[0], boundsB[1])
                } else {
                    val safeB = NativeEngine.getOklabAxisBounds(clampedL, 0f, 2)
                    clampedB = clampedB.coerceIn(safeB[0], safeB[1])
                    val safeA = NativeEngine.getOklabAxisBounds(clampedL, clampedB, 1)
                    clampedA = clampedA.coerceIn(safeA[0], safeA[1])
                }
            }
        }
        val argb = NativeEngine.oklabToArgb(clampedL, clampedA, clampedB)
        val lch = NativeEngine.oklabToOklch(clampedL, clampedA, clampedB)
        _uiState.update {
            it.copy(
                oklab = OklabColor(clampedL, clampedA, clampedB),
                oklch = OklchColor(lch[0], lch[1], lch[2]),
                colorArgb = argb,
            )
        }
        pushColorToEngine(argb)
    }

    fun selectSwatch(argb: Int, addToRecent: Boolean = true) {
        val opaque = argb or (0xFF shl 24)
        val lch = NativeEngine.argbToOklch(opaque)
        val lab = NativeEngine.argbToOklab(opaque)
        _uiState.update { state ->
            val recents = if (addToRecent) {
                (listOf(opaque) + state.recentColors.filter { it != opaque }).take(8)
            } else {
                state.recentColors
            }
            state.copy(
                colorArgb = opaque,
                oklch = OklchColor(lch[0], lch[1], lch[2]),
                oklab = OklabColor(lab[0], lab[1], lab[2]),
                recentColors = recents,
            )
        }
        pushColorToEngine(opaque)
    }

    fun commitRecentColor() {
        val stateNow = _uiState.value
        if (stateNow.tool != ToolType.BRUSH) return
        val current = stateNow.colorArgb
        _uiState.update { state ->
            val list = listOf(current) + state.recentColors.filter { it != current }
            state.copy(recentColors = list.take(8))
        }
    }

    fun selectPalette(id: String) {
        _uiState.update { it.copy(activePaletteId = id) }
    }

    fun createPalette(name: String) {
        val trimmed = name.trim().ifEmpty { "Custom" }
        val palette = ColorPalette(
            id = "pal_${UUID.randomUUID().toString().take(8)}",
            name = trimmed,
            colors = listOf(_uiState.value.colorArgb),
            isBuiltIn = false,
        )
        val next = _uiState.value.palettes + palette
        _uiState.update { it.copy(palettes = next, activePaletteId = palette.id) }
        viewModelScope.launch { repository.saveCustomPalettes(next) }
    }

    fun deleteActiveCustomPalette() {
        val active = _uiState.value.activePalette
        if (active.isBuiltIn) return
        val next = _uiState.value.palettes.filterNot { it.id == active.id }
        _uiState.update { it.copy(palettes = next, activePaletteId = BuiltInPalettes.all.first().id) }
        viewModelScope.launch { repository.saveCustomPalettes(next) }
    }

    fun addCurrentColorToPalette() {
        val active = _uiState.value.activePalette
        val color = _uiState.value.colorArgb
        if (active.isBuiltIn) {
            // Auto-fork into a custom palette so built-ins remain intact
            val forked = ColorPalette(
                id = "pal_${UUID.randomUUID().toString().take(8)}",
                name = "${active.name} Custom",
                colors = (active.colors + color).distinct(),
                isBuiltIn = false,
            )
            val next = _uiState.value.palettes + forked
            _uiState.update { it.copy(palettes = next, activePaletteId = forked.id) }
            viewModelScope.launch { repository.saveCustomPalettes(next) }
            return
        }
        val next = _uiState.value.palettes.map {
            if (it.id == active.id && color !in it.colors) it.copy(colors = it.colors + color) else it
        }
        _uiState.update { it.copy(palettes = next) }
        viewModelScope.launch { repository.saveCustomPalettes(next) }
    }

    fun removeColorFromActivePalette(colorArgb: Int) {
        val active = _uiState.value.activePalette
        if (active.isBuiltIn) return
        val next = _uiState.value.palettes.map {
            if (it.id == active.id) it.copy(colors = it.colors.filterNot { c -> c == colorArgb }) else it
        }
        _uiState.update { it.copy(palettes = next) }
        viewModelScope.launch { repository.saveCustomPalettes(next) }
    }

    private fun pushColorToEngine(argb: Int) {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        NativeEngine.setBrushColor(r, g, b)
        requestRender()
    }

    // ---------- Brush / Eraser Settings & Presets ----------

    fun updateActiveBrushSettings(transform: (BrushSettings) -> BrushSettings) {
        val isEraser = _uiState.value.tool == ToolType.ERASER
        _uiState.update { state ->
            if (isEraser) {
                val updated = transform(state.eraserSettings)
                pushBrushSettingsToEngine(true, updated)
                state.copy(eraserSettings = updated, activeEraserPresetId = "custom")
            } else {
                val updated = transform(state.brushSettings)
                pushBrushSettingsToEngine(false, updated)
                state.copy(brushSettings = updated, activeBrushPresetId = "custom")
            }
        }
    }

    fun adjustBrushSize(delta: Float) {
        updateActiveBrushSettings { s -> s.copy(size = (s.size + delta).coerceIn(2f, 260f)) }
    }

    fun adjustBrushOpacity(delta: Float) {
        updateActiveBrushSettings { s -> s.copy(opacity = (s.opacity + delta).coerceIn(0.05f, 1f)) }
    }

    fun applyPreset(preset: BrushPreset) {
        _uiState.update { state ->
            if (preset.isEraser) {
                pushBrushSettingsToEngine(true, preset.settings)
                state.copy(
                    tool = ToolType.ERASER,
                    eraserSettings = preset.settings,
                    activeEraserPresetId = preset.id,
                )
            } else {
                pushBrushSettingsToEngine(false, preset.settings)
                state.copy(
                    tool = ToolType.BRUSH,
                    brushSettings = preset.settings,
                    activeBrushPresetId = preset.id,
                )
            }
        }
        NativeEngine.setTool(if (preset.isEraser) ToolType.ERASER.id else ToolType.BRUSH.id)
        requestRender()
    }

    fun saveCustomPreset(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val isEraser = _uiState.value.tool == ToolType.ERASER
        val preset = BrushPreset(
            id = "custom_${UUID.randomUUID()}",
            name = trimmed,
            isEraser = isEraser,
            isBuiltIn = false,
            settings = if (isEraser) _uiState.value.eraserSettings else _uiState.value.brushSettings,
        )
        _uiState.update { state ->
            state.copy(
                customPresets = state.customPresets + preset,
                activeBrushPresetId = if (!isEraser) preset.id else state.activeBrushPresetId,
                activeEraserPresetId = if (isEraser) preset.id else state.activeEraserPresetId,
            )
        }
    }

    fun deleteCustomPreset(presetId: String) {
        _uiState.update { state ->
            state.copy(customPresets = state.customPresets.filter { it.id != presetId })
        }
    }

    private fun pushBrushSettingsToEngine(isEraser: Boolean, s: BrushSettings) {
        NativeEngine.setBrushParams(
            isEraser = isEraser,
            tipShape = s.tipShape.id,
            size = s.size,
            scaleWithZoom = s.scaleWithZoom,
            flow = s.flow,
            opacity = s.opacity,
            spacing = s.spacing,
            hardness = s.hardness,
            roundness = s.roundness,
            stabilization = s.stabilization,
            pressureMode = s.pressureMode.id,
            grainMode = s.grainMode.id,
            grainStrength = s.grainStrength,
            grainScale = s.grainScale,
            taper = s.taper,
            velocityDynamics = s.velocityDynamics,
            scatter = s.scatter,
            sizeJitter = s.sizeJitter,
            angleJitter = s.angleJitter,
            colorJitter = s.colorJitter,
            followDirection = s.followDirection,
            wetMixEnabled = s.wetMixEnabled,
            wetMixStrength = s.wetMixStrength,
            wetViscosity = s.wetViscosity,
            pigmentDiffusion = s.pigmentDiffusion,
            wetEdge = s.wetEdge,
            impasto = s.impasto,
        )
        requestRender()
    }

    // ---------- Canvas & Navigation ----------

    fun undo() {
        NativeEngine.undo()
        requestRender()
    }

    fun redo() {
        NativeEngine.redo()
        requestRender()
    }

    fun fitToView() {
        NativeEngine.fitToView()
        requestRender()
    }

    fun resetRotation() {
        NativeEngine.resetRotation()
        requestRender()
    }

    fun zoomStep(factor: Float) {
        NativeEngine.setZoom((_uiState.value.zoom * factor).coerceIn(0.15f, 12f))
        requestRender()
    }

    fun toggleBackgroundTransparent() {
        val next = !_uiState.value.bgTransparent
        NativeEngine.setBackground(next, 1f, 1f, 1f)
        requestRender()
    }

    // ---------- Layers ----------

    fun addLayer() {
        NativeEngine.addLayer("")
        requestRender()
    }

    fun selectLayer(id: Int) {
        NativeEngine.selectLayer(id)
        requestRender()
    }

    fun duplicateLayer(id: Int) {
        NativeEngine.duplicateLayer(id)
        requestRender()
    }

    fun deleteLayer(id: Int) {
        NativeEngine.deleteLayer(id)
        requestRender()
    }

    fun moveLayerUp(id: Int) {
        NativeEngine.moveLayerUp(id)
        requestRender()
    }

    fun moveLayerDown(id: Int) {
        NativeEngine.moveLayerDown(id)
        requestRender()
    }

    fun moveLayerToIndex(layerId: Int, targetIndex: Int) {
        NativeEngine.moveLayerToIndex(layerId, targetIndex)
        requestRender()
    }

    fun setLayerVisibility(id: Int, visible: Boolean) {
        NativeEngine.setLayerVisibility(id, visible)
        requestRender()
    }

    fun setLayerOpacity(id: Int, opacity: Float) {
        NativeEngine.setLayerOpacity(id, opacity)
        requestRender()
    }

    fun setLayerBlendMode(id: Int, mode: BlendMode) {
        NativeEngine.setLayerBlendMode(id, mode.id)
        requestRender()
    }

    fun renameLayer(id: Int, name: String) {
        NativeEngine.renameLayer(id, name.trim())
        requestRender()
    }

    fun clearLayer(id: Int) {
        NativeEngine.clearLayer(id)
        requestRender()
    }

    fun mergeLayerDown(id: Int) {
        NativeEngine.mergeLayerDown(id)
        requestRender()
    }

    // ---------- Export ----------

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private suspend fun awaitNativeCapture(action: () -> Boolean): Boolean = withContext(Dispatchers.IO) {
        if (action()) return@withContext true
        repeat(90) {
            requestRender()
            delay(16)
            if (action()) return@withContext true
        }
        false
    }

    private suspend fun copyFileToUri(context: Context, file: File, uri: Uri): Boolean =
        withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
                true
            } ?: false
        }

    fun exportToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val tmp = repository.createTempExportFile("png")
            val ok = try {
                val captured = awaitNativeCapture { NativeEngine.tryExportPngFile(tmp.absolutePath) }
                captured && tmp.exists() && copyFileToUri(context, tmp, uri)
            } catch (_: Exception) {
                false
            } finally {
                tmp.delete()
            }
            _uiState.update { it.copy(statusMessage = if (ok) "Saved" else "Save failed") }
        }
    }

    fun exportPsdToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val tmp = repository.createTempExportFile("psd")
            val ok = try {
                val captured = awaitNativeCapture { NativeEngine.tryExportPsdFile(tmp.absolutePath) }
                captured && tmp.exists() && copyFileToUri(context, tmp, uri)
            } catch (_: Exception) {
                false
            } finally {
                tmp.delete()
            }
            _uiState.update { it.copy(statusMessage = if (ok) "Saved" else "Save failed") }
        }
    }

    fun exportToGallery(context: Context) {
        viewModelScope.launch {
            val tmp = repository.createTempExportFile("png")
            val ok = try {
                val captured = awaitNativeCapture { NativeEngine.tryExportPngFile(tmp.absolutePath) }
                if (!captured || !tmp.exists()) {
                    false
                } else {
                    withContext(Dispatchers.IO) {
                        val values = ContentValues().apply {
                            put(MediaStore.Images.Media.DISPLAY_NAME, "chroma_${System.currentTimeMillis()}.png")
                            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Chroma")
                                put(MediaStore.Images.Media.IS_PENDING, 1)
                            }
                        }
                        val resolver = context.contentResolver
                        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                            ?: return@withContext false
                        val wrote = resolver.openOutputStream(uri)?.use { out ->
                            tmp.inputStream().use { input -> input.copyTo(out) }
                            true
                        } ?: false
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            values.clear()
                            values.put(MediaStore.Images.Media.IS_PENDING, 0)
                            resolver.update(uri, values, null, null)
                        }
                        wrote
                    }
                }
            } catch (_: Exception) {
                false
            } finally {
                tmp.delete()
            }
            _uiState.update { it.copy(statusMessage = if (ok) "Saved" else "Save failed") }
        }
    }
}
