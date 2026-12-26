package com.example.ui

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.ActivePanel
import com.example.model.ToolType
import com.example.ui.panels.BrushSettingsPanel
import com.example.ui.panels.ColorPanel
import com.example.ui.panels.LayersPanel
import com.example.ui.panels.NewArtworkDialog
import com.example.ui.panels.ShortcutsDialog
import com.example.ui.panels.VerticalPillSwatch
import com.example.ui.theme.StudioAccentSoft
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioDesk
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceHigh
import com.example.ui.theme.StudioText
import com.example.ui.theme.StudioTextMuted
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow

@Composable
fun ChromaStudioScreen(viewModel: CanvasViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val density = LocalDensity.current
    val focusRequester = remember { FocusRequester() }
    var menuExpanded by remember { mutableStateOf(false) }
    var previousToolBeforeSpace by remember { mutableStateOf<ToolType?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png"),
    ) { uri ->
        if (uri != null) viewModel.exportToUri(context, uri)
    }

    val psdExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/vnd.adobe.photoshop"),
    ) { uri ->
        if (uri != null) viewModel.exportPsdToUri(context, uri)
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    LaunchedEffect(state.statusMessage) {
        if (state.statusMessage != null) {
            delay(1800)
            viewModel.clearStatusMessage()
        }
    }

    var backProgress by remember { mutableFloatStateOf(0f) }
    var backSwipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    val hasActivePanel = state.activePanel != ActivePanel.NONE

    PredictiveBackHandler { progress: Flow<BackEventCompat> ->
        val closingPanel = state.activePanel != ActivePanel.NONE
        try {
            progress.collect { event ->
                backProgress = event.progress
                backSwipeEdge = event.swipeEdge
            }
            backProgress = 0f
            if (closingPanel) {
                viewModel.closePanel()
            } else {
                viewModel.saveAndExitToGallery()
            }
        } catch (e: CancellationException) {
            backProgress = 0f
            throw e
        }
    }

    val exitScale = if (!hasActivePanel) 1f - (backProgress * 0.08f) else 1f
    val exitShiftX = if (!hasActivePanel) {
        val dir = if (backSwipeEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
        dir * backProgress * 42f
    } else 0f

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioDesk)
            .graphicsLayer {
                scaleX = exitScale
                scaleY = exitScale
                translationX = exitShiftX
                shape = RoundedCornerShape((backProgress * if (!hasActivePanel) 28f else 0f).dp)
                clip = !hasActivePanel && backProgress > 0.01f
            }
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    val ctrl = event.isCtrlPressed
                    val shift = event.isShiftPressed
                    when (event.key) {
                        Key.Z -> if (ctrl) {
                            if (shift) viewModel.redo() else viewModel.undo()
                            true
                        } else false
                        Key.Y -> if (ctrl) {
                            viewModel.redo()
                            true
                        } else false
                        Key.E -> if (ctrl) {
                            exportLauncher.launch("${state.currentArtwork?.name ?: "chroma"}.png")
                            true
                        } else {
                            viewModel.selectTool(ToolType.ERASER)
                            true
                        }
                        Key.B -> { viewModel.selectTool(ToolType.BRUSH); true }
                        Key.I -> { viewModel.selectTool(ToolType.EYEDROPPER); true }
                        Key.H -> { viewModel.selectTool(ToolType.PAN); true }
                        Key.Spacebar -> {
                            if (previousToolBeforeSpace == null && state.tool != ToolType.PAN) {
                                previousToolBeforeSpace = state.tool
                                viewModel.selectTool(ToolType.PAN)
                            }
                            true
                        }
                        Key.LeftBracket -> { viewModel.adjustBrushSize(-4f); true }
                        Key.RightBracket -> { viewModel.adjustBrushSize(4f); true }
                        Key.Equals, Key.NumPadAdd -> { viewModel.zoomStep(1.25f); true }
                        Key.Minus, Key.NumPadSubtract -> { viewModel.zoomStep(0.8f); true }
                        Key.Zero -> { viewModel.fitToView(); true }
                        Key.C -> { viewModel.togglePanel(ActivePanel.COLOR); true }
                        Key.P -> { viewModel.togglePanel(ActivePanel.BRUSH_SETTINGS); true }
                        Key.L -> { viewModel.togglePanel(ActivePanel.LAYERS); true }
                        Key.Escape -> { viewModel.closePanel(); true }
                        else -> false
                    }
                } else if (event.type == KeyEventType.KeyUp && event.key == Key.Spacebar) {
                    previousToolBeforeSpace?.let { prev ->
                        viewModel.selectTool(prev)
                        previousToolBeforeSpace = null
                    }
                    true
                } else false
            },
    ) {
        val isWide = maxWidth >= 700.dp
        val maxWPx = with(density) { maxWidth.toPx() }
        val maxHPx = with(density) { maxHeight.toPx() }

        // Full-bleed C++ OpenGL ES 3.0 Canvas
        ChromaGLCanvas(
            viewModel = viewModel,
            onStrokeCommitted = { viewModel.commitRecentColor() },
            modifier = Modifier.fillMaxSize(),
        )

        // Zoomed 11x11 pixel preview loupe while dragging Eyedropper
        EyedropperLoupe(
            loupe = state.loupe,
            maxWidthPx = maxWPx,
            maxHeightPx = maxHPx,
        )

        // Separate standalone Back button on top-left
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(start = 10.dp, top = 8.dp)
                .border(1.dp, StudioBorder, RoundedCornerShape(14.dp)),
            shape = RoundedCornerShape(14.dp),
            color = StudioSurface,
            tonalElevation = 0.dp,
        ) {
            IconButton(
                onClick = { viewModel.saveAndExitToGallery() },
                modifier = Modifier.testTag("action_back_gallery"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = StudioText,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // Minimal Centered Top Toolbar
        Surface(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(top = 8.dp)
                .border(1.dp, StudioBorder, RoundedCornerShape(14.dp)),
            shape = RoundedCornerShape(14.dp),
            color = StudioSurface,
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { viewModel.undo() },
                    enabled = state.canUndo,
                    modifier = Modifier.testTag("action_undo"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = stringResource(R.string.action_undo),
                        tint = if (state.canUndo) StudioText else StudioTextMuted.copy(alpha = 0.3f),
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = { viewModel.redo() },
                    enabled = state.canRedo,
                    modifier = Modifier.testTag("action_redo"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = stringResource(R.string.action_redo),
                        tint = if (state.canRedo) StudioText else StudioTextMuted.copy(alpha = 0.3f),
                        modifier = Modifier.size(20.dp),
                    )
                }

                Box(modifier = Modifier.width(1.dp).height(22.dp).background(StudioBorder))

                // Zoom readout (tap to Fit canvas)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { viewModel.fitToView() }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .testTag("action_fit_zoom"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${(state.zoom * 100).toInt()}%",
                        color = StudioText,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }

                if (!isWide) {
                    DockIconButton(
                        icon = Icons.Rounded.Layers,
                        desc = stringResource(R.string.action_layers),
                        selected = state.activePanel == ActivePanel.LAYERS,
                        tag = "panel_layers_button",
                        onClick = { viewModel.togglePanel(ActivePanel.LAYERS) },
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("action_menu"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.action_menu),
                            tint = StudioText,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier.background(Color(0xFF24242A)),
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_save_gallery), color = StudioText, fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.Rounded.PhotoLibrary, null, tint = StudioTextMuted, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                menuExpanded = false
                                viewModel.exportToGallery(context)
                            },
                            modifier = Modifier.testTag("menu_save_gallery"),
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_export_png), color = StudioText, fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.Rounded.Download, null, tint = StudioTextMuted, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                menuExpanded = false
                                exportLauncher.launch("${state.currentArtwork?.name ?: "chroma"}.png")
                            },
                            modifier = Modifier.testTag("menu_export_png"),
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_export_psd), color = StudioText, fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.Rounded.Layers, null, tint = StudioTextMuted, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                menuExpanded = false
                                psdExportLauncher.launch("${state.currentArtwork?.name ?: "chroma"}.psd")
                            },
                            modifier = Modifier.testTag("menu_export_psd"),
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_new_canvas), color = StudioText, fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.Rounded.NoteAdd, null, tint = StudioTextMuted, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                menuExpanded = false
                                viewModel.togglePanel(ActivePanel.NEW_CANVAS)
                            },
                            modifier = Modifier.testTag("menu_new_canvas"),
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_shortcuts), color = StudioText, fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.Rounded.Keyboard, null, tint = StudioTextMuted, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                menuExpanded = false
                                viewModel.togglePanel(ActivePanel.SHORTCUTS)
                            },
                            modifier = Modifier.testTag("menu_shortcuts"),
                        )
                    }
                }
            }
        }

        val panelVisible = state.activePanel == ActivePanel.COLOR ||
            state.activePanel == ActivePanel.BRUSH_SETTINGS ||
            state.activePanel == ActivePanel.LAYERS
        val showPaletteQuick = !panelVisible && state.showQuickPaletteBar && state.tool == ToolType.BRUSH
        val showBrushQuick = !panelVisible && state.showQuickBrushBar &&
            (state.tool == ToolType.BRUSH || state.tool == ToolType.ERASER)

        // Subtle status toast pill
        AnimatedVisibility(
            visible = state.statusMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = if (showPaletteQuick) 130.dp else 64.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = StudioSurfaceHigh,
                modifier = Modifier.border(1.dp, StudioBorder, RoundedCornerShape(10.dp)),
            ) {
                Text(
                    text = state.statusMessage.orEmpty(),
                    color = StudioText,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        // Primary Tool Dock (no separate Zoom tool — Pan handles pan & pinch zoom!)
        if (isWide) {
            Surface(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .windowInsetsPadding(WindowInsets.displayCutout)
                    .padding(start = 12.dp)
                    .border(1.dp, StudioBorder, RoundedCornerShape(16.dp)),
                shape = RoundedCornerShape(16.dp),
                color = StudioSurface,
                tonalElevation = 0.dp,
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    ToolDockButtons(state, viewModel, vertical = true, showLayers = true)
                }
            }
        } else {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 10.dp, start = 8.dp, end = 8.dp)
                    .border(1.dp, StudioBorder, RoundedCornerShape(16.dp)),
                shape = RoundedCornerShape(16.dp),
                color = StudioSurface,
                tonalElevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ToolDockButtons(state, viewModel, vertical = false, showLayers = false)
                }
            }
        }

        // Floating Contextual Panels (Color / Brush Settings / Layers)

        // Separate Quick Palette Bar directly below the top action bar (Brush tool only)
        AnimatedVisibility(
            visible = showPaletteQuick,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(top = 64.dp, start = 12.dp, end = 12.dp),
        ) {
            QuickPaletteBar(
                state = state,
                viewModel = viewModel,
            )
        }

        // Separate Brush / Eraser Quick Bar floating above the bottom dock (Brush & Eraser only)
        AnimatedVisibility(
            visible = showBrushQuick,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(
                    start = 12.dp,
                    end = 12.dp,
                    bottom = if (isWide) 14.dp else 68.dp,
                )
                .widthIn(max = 360.dp),
        ) {
            QuickBrushBar(
                state = state,
                viewModel = viewModel,
            )
        }

        AnimatedVisibility(
            visible = panelVisible,
            enter = if (isWide) fadeIn() + slideInHorizontally { it / 2 } else fadeIn() + slideInVertically { it / 2 },
            exit = if (isWide) fadeOut() + slideOutHorizontally { it / 2 } else fadeOut() + slideOutVertically { it / 2 },
            modifier = (if (isWide) {
                Modifier
                    .align(Alignment.CenterEnd)
                    .windowInsetsPadding(WindowInsets.displayCutout)
                    .padding(end = 12.dp, top = 64.dp, bottom = 20.dp)
                    .widthIn(max = 330.dp)
            } else {
                Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 10.dp, end = 10.dp, bottom = 68.dp)
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
            }).graphicsLayer {
                if (hasActivePanel && backProgress > 0f) {
                    alpha = 1f - (backProgress * 0.45f)
                    if (isWide) {
                        translationX = backProgress * 56f
                    } else {
                        translationY = backProgress * 72f
                    }
                }
            },
        ) {
            when (state.activePanel) {
                ActivePanel.COLOR -> ColorPanel(
                    format = state.colorFormat,
                    oklch = state.oklch,
                    oklab = state.oklab,
                    colorArgb = state.colorArgb,
                    recentColors = state.recentColors,
                    palettes = state.palettes,
                    activePalette = state.activePalette,
                    showQuickBar = state.showQuickPaletteBar,
                    onToggleQuickBar = viewModel::toggleQuickPaletteBar,
                    onFormatChange = viewModel::setColorFormat,
                    onOklchChange = viewModel::updateOklch,
                    onOklabChange = viewModel::updateOklab,
                    onSwatchSelect = viewModel::selectSwatch,
                    onSelectPalette = viewModel::selectPalette,
                    onCreatePalette = viewModel::createPalette,
                    onDeleteActivePalette = viewModel::deleteActiveCustomPalette,
                    onAddCurrentColorToPalette = viewModel::addCurrentColorToPalette,
                    onRemoveColorFromPalette = viewModel::removeColorFromActivePalette,
                    onClose = viewModel::closePanel,
                    modifier = if (isWide) Modifier.fillMaxHeight(0.88f) else Modifier,
                )

                ActivePanel.BRUSH_SETTINGS -> BrushSettingsPanel(
                    isEraser = state.tool == ToolType.ERASER,
                    settings = state.activeSettings,
                    activePresetId = state.activePresetId,
                    customPresets = state.customPresets,
                    showQuickBar = state.showQuickBrushBar,
                    onToggleQuickBar = viewModel::toggleQuickBrushBar,
                    onSettingsChange = viewModel::updateActiveBrushSettings,
                    onSelectPreset = viewModel::applyPreset,
                    onSavePreset = viewModel::saveCustomPreset,
                    onDeletePreset = viewModel::deleteCustomPreset,
                    onClose = viewModel::closePanel,
                    modifier = if (isWide) Modifier.fillMaxHeight(0.88f) else Modifier.widthIn(max = 420.dp),
                )

                ActivePanel.LAYERS -> LayersPanel(
                    layers = state.layers,
                    activeLayerId = state.activeLayerId,
                    bgTransparent = state.bgTransparent,
                    onAddLayer = viewModel::addLayer,
                    onSelectLayer = viewModel::selectLayer,
                    onDuplicateLayer = viewModel::duplicateLayer,
                    onDeleteLayer = viewModel::deleteLayer,
                    onMoveToIndex = viewModel::moveLayerToIndex,
                    onToggleVisibility = viewModel::setLayerVisibility,
                    onOpacityChange = viewModel::setLayerOpacity,
                    onBlendModeChange = viewModel::setLayerBlendMode,
                    onRenameLayer = viewModel::renameLayer,
                    onClearLayer = viewModel::clearLayer,
                    onMergeDown = viewModel::mergeLayerDown,
                    onToggleBgTransparent = viewModel::toggleBackgroundTransparent,
                    onClose = viewModel::closePanel,
                )

                else -> Unit
            }
        }

        if (state.activePanel == ActivePanel.NEW_CANVAS) {
            NewArtworkDialog(
                onCreate = { name, w, h, bgTransparent ->
                    viewModel.createAndOpenArtwork(name, w, h, bgTransparent)
                    viewModel.onGlSurfaceReady()
                },
                onDismiss = viewModel::closePanel,
            )
        }
        if (state.activePanel == ActivePanel.SHORTCUTS) {
            ShortcutsDialog(onDismiss = viewModel::closePanel)
        }
    }
}

@Composable
private fun ToolDockButtons(
    state: ChromaUiState,
    viewModel: CanvasViewModel,
    vertical: Boolean,
    showLayers: Boolean,
) {
    DockIconButton(
        icon = Icons.Rounded.Brush,
        desc = stringResource(R.string.tool_brush),
        selected = state.tool == ToolType.BRUSH,
        tag = "tool_brush",
        onClick = { viewModel.selectTool(ToolType.BRUSH) },
    )
    DockIconButton(
        icon = Icons.Rounded.AutoFixHigh,
        desc = stringResource(R.string.tool_eraser),
        selected = state.tool == ToolType.ERASER,
        tag = "tool_eraser",
        onClick = { viewModel.selectTool(ToolType.ERASER) },
    )
    DockIconButton(
        icon = Icons.Rounded.Colorize,
        desc = stringResource(R.string.tool_eyedropper),
        selected = state.tool == ToolType.EYEDROPPER,
        tag = "tool_eyedropper",
        onClick = { viewModel.selectTool(ToolType.EYEDROPPER) },
    )
    DockIconButton(
        icon = Icons.Rounded.OpenWith,
        desc = stringResource(R.string.tool_pan),
        selected = state.tool == ToolType.PAN,
        tag = "tool_pan",
        onClick = { viewModel.selectTool(ToolType.PAN) },
    )

    if (vertical) {
        Box(modifier = Modifier.width(24.dp).height(1.dp).background(StudioBorder))
    } else {
        Box(modifier = Modifier.width(1.dp).height(24.dp).background(StudioBorder))
    }

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (state.activePanel == ActivePanel.COLOR) StudioAccentSoft else Color.Transparent)
            .clickable { viewModel.togglePanel(ActivePanel.COLOR) }
            .testTag("panel_color_button"),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(Color(state.colorArgb))
                .border(
                    width = if (state.activePanel == ActivePanel.COLOR) 2.dp else 1.5.dp,
                    color = if (state.activePanel == ActivePanel.COLOR) MaterialTheme.colorScheme.primary else StudioText,
                    shape = CircleShape,
                ),
        )
    }

    DockIconButton(
        icon = Icons.Rounded.Tune,
        desc = stringResource(R.string.action_settings),
        selected = state.activePanel == ActivePanel.BRUSH_SETTINGS,
        tag = "panel_settings_button",
        onClick = { viewModel.togglePanel(ActivePanel.BRUSH_SETTINGS) },
    )
    if (showLayers) {
        DockIconButton(
            icon = Icons.Rounded.Layers,
            desc = stringResource(R.string.action_layers),
            selected = state.activePanel == ActivePanel.LAYERS,
            tag = "panel_layers_button",
            onClick = { viewModel.togglePanel(ActivePanel.LAYERS) },
        )
    }
}

@Composable
private fun QuickBrushBar(
    state: ChromaUiState,
    viewModel: CanvasViewModel,
) {
    val active = state.activeSettings
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioBorder, RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        color = StudioSurface,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            // Precision Size slider row with - / + steppers
            QuickPrecisionSliderRow(
                label = "${active.size.toInt()}px",
                value = active.size,
                valueRange = 2f..220f,
                decTag = "quick_size_dec",
                incTag = "quick_size_inc",
                sliderTag = "quick_size_slider",
                onDec = { viewModel.adjustBrushSize(-1f) },
                onInc = { viewModel.adjustBrushSize(1f) },
                onValueChange = { v -> viewModel.updateActiveBrushSettings { it.copy(size = v) } },
            )
            // Precision Opacity slider row with - / + steppers
            QuickPrecisionSliderRow(
                label = "${(active.opacity * 100).toInt()}%",
                value = active.opacity,
                valueRange = 0.05f..1f,
                decTag = "quick_opacity_dec",
                incTag = "quick_opacity_inc",
                sliderTag = "quick_opacity_slider",
                onDec = { viewModel.adjustBrushOpacity(-0.01f) },
                onInc = { viewModel.adjustBrushOpacity(0.01f) },
                onValueChange = { v -> viewModel.updateActiveBrushSettings { it.copy(opacity = v) } },
            )
        }
    }
}

@Composable
private fun QuickPrecisionSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    decTag: String,
    incTag: String,
    sliderTag: String,
    onDec: () -> Unit,
    onInc: () -> Unit,
    onValueChange: (Float) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        QuickStepChip(label = "−", tag = decTag, onClick = onDec)
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier
                .weight(1f)
                .testTag(sliderTag),
            colors = SliderDefaults.colors(
                thumbColor = StudioText,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = StudioSurfaceHigh,
            ),
        )
        QuickStepChip(label = "+", tag = incTag, onClick = onInc)
        Text(
            text = label,
            color = StudioText,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(38.dp),
        )
    }
}

@Composable
private fun QuickPaletteBar(
    state: ChromaUiState,
    viewModel: CanvasViewModel,
) {
    Surface(
        modifier = Modifier.border(1.dp, StudioBorder, RoundedCornerShape(28.dp)),
        shape = RoundedCornerShape(28.dp),
        color = StudioSurface,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            state.recentColors.take(8).forEachIndexed { idx, argb ->
                VerticalPillSwatch(
                    argb = argb,
                    selected = argb == state.colorArgb,
                    tag = "quick_swatch_$idx",
                    onClick = { viewModel.selectSwatch(argb, addToRecent = false) },
                )
            }
        }
    }
}

@Composable
private fun QuickStepChip(
    label: String,
    tag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(StudioSurfaceHigh)
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = StudioText,
            fontSize = 14.sp,
            fontFamily = FontFamily.Monospace,
        )
    }
}

@Composable
private fun DockIconButton(
    icon: ImageVector,
    desc: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) StudioAccentSoft else Color.Transparent)
            .testTag(tag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = desc,
            tint = if (selected) MaterialTheme.colorScheme.primary else StudioText,
            modifier = Modifier.size(20.dp),
        )
    }
}
