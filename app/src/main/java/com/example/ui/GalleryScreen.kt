package com.example.ui

import android.graphics.BitmapFactory
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.theme.StudioIcons
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.ArtworkRecord
import com.example.model.GalleryFilter
import com.example.ui.panels.ChromaDialog
import com.example.ui.panels.NewArtworkDialog
import com.example.ui.theme.StudioAccentSoft
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioDanger
import com.example.ui.theme.StudioDesk
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceHigh
import com.example.ui.theme.StudioSurfaceSolid
import com.example.ui.theme.StudioText
import com.example.ui.theme.StudioTextMuted
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun GalleryScreen(viewModel: CanvasViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showNewDialog by remember { mutableStateOf(false) }
    var confirmPermanentDelete by remember { mutableStateOf(false) }
    var singleDeleteTarget by remember { mutableStateOf<ArtworkRecord?>(null) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) viewModel.importImageFromUri(uri)
    }

    var backProgress by remember { mutableFloatStateOf(0f) }
    var backSwipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }

    PredictiveBackHandler(enabled = state.isMultiSelecting || state.galleryFilter != GalleryFilter.ALL) { progress: Flow<BackEventCompat> ->
        try {
            progress.collect { event ->
                backProgress = event.progress
                backSwipeEdge = event.swipeEdge
            }
            backProgress = 0f
            if (state.isMultiSelecting) {
                viewModel.clearSelection()
            } else {
                viewModel.setGalleryFilter(GalleryFilter.ALL)
            }
        } catch (e: CancellationException) {
            backProgress = 0f
            throw e
        }
    }

    val visibleItems = state.filteredArtworks

    Scaffold(
        containerColor = StudioDesk,
        floatingActionButton = {
            if (!state.isMultiSelecting && state.galleryFilter == GalleryFilter.ALL) {
                ExtendedFloatingActionButton(
                    onClick = { showNewDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = StudioDesk,
                    shape = RoundedCornerShape(16.dp),
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 8.dp,
                        pressedElevation = 10.dp,
                    ),
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .testTag("fab_draw"),
                    icon = {
                        Icon(
                            imageVector = StudioIcons.Brush,
                            contentDescription = stringResource(R.string.action_draw),
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.action_draw),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                        )
                    },
                )
            }
        },
    ) { _ ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(StudioDesk)
                .graphicsLayer {
                    if (backProgress > 0f) {
                        val s = 1f - (backProgress * 0.06f)
                        scaleX = s
                        scaleY = s
                        val dir = if (backSwipeEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                        translationX = dir * backProgress * 32f
                    }
                }
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.displayCutout),
        ) {
            val columns = when {
                maxWidth >= 900.dp -> 4
                maxWidth >= 600.dp -> 3
                else -> 2
            }

            Column(modifier = Modifier.fillMaxSize()) {
                // Header or minimalist Multi-Select Top Bar (Cancel + Counter only)
                if (state.isMultiSelecting) {
                    MultiSelectTopBar(
                        selectedCount = state.selectedArtworkIds.size,
                        onClose = viewModel::clearSelection,
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (state.galleryFilter != GalleryFilter.ALL) {
                                IconButton(
                                    onClick = { viewModel.setGalleryFilter(GalleryFilter.ALL) },
                                    modifier = Modifier.testTag("gallery_back"),
                                ) {
                                    Icon(
                                        imageVector = StudioIcons.ArrowBack,
                                        contentDescription = stringResource(R.string.action_back),
                                        tint = StudioText,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            Text(
                                text = when (state.galleryFilter) {
                                    GalleryFilter.ARCHIVED -> stringResource(R.string.filter_archived)
                                    GalleryFilter.TRASH -> stringResource(R.string.filter_trash)
                                    else -> stringResource(R.string.gallery_title)
                                },
                                color = StudioText,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        // Right-side Archive & Trash buttons on top app bar (Import moved into Draw dialog)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val inArchive = state.galleryFilter == GalleryFilter.ARCHIVED
                            val inTrash = state.galleryFilter == GalleryFilter.TRASH
                            GalleryTopIconButton(
                                icon = StudioIcons.Archive,
                                contentDescription = stringResource(R.string.filter_archived),
                                active = inArchive,
                                tag = "topbar_archive",
                                onClick = {
                                    viewModel.setGalleryFilter(if (inArchive) GalleryFilter.ALL else GalleryFilter.ARCHIVED)
                                },
                            )
                            GalleryTopIconButton(
                                icon = StudioIcons.Delete,
                                contentDescription = stringResource(R.string.filter_trash),
                                active = inTrash,
                                tag = "topbar_trash",
                                onClick = {
                                    viewModel.setGalleryFilter(if (inTrash) GalleryFilter.ALL else GalleryFilter.TRASH)
                                },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                // Artwork Grid or Minimal Empty State
                if (visibleItems.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 80.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = StudioIcons.Brush,
                                contentDescription = null,
                                tint = StudioTextMuted.copy(alpha = 0.45f),
                                modifier = Modifier.size(36.dp),
                            )
                            Text(
                                text = stringResource(R.string.gallery_empty),
                                color = StudioTextMuted,
                                fontSize = 14.sp,
                            )
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(
                            start = 14.dp,
                            end = 14.dp,
                            top = 4.dp,
                            bottom = 110.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        val total = visibleItems.size
                        itemsIndexed(visibleItems, key = { _, it -> it.id }) { index, artwork ->
                            val col = index % columns
                            val hasLeft = col > 0
                            val hasRight = (col < columns - 1) && (index + 1 < total)
                            val hasTop = index - columns >= 0
                            val hasBottom = index + columns < total

                            ArtworkCard(
                                artwork = artwork,
                                hasLeft = hasLeft,
                                hasRight = hasRight,
                                hasTop = hasTop,
                                hasBottom = hasBottom,
                                inTrash = state.galleryFilter == GalleryFilter.TRASH,
                                selected = artwork.id in state.selectedArtworkIds,
                                multiSelectActive = state.isMultiSelecting,
                                onClick = {
                                    if (state.isMultiSelecting) {
                                        viewModel.toggleArtworkSelection(artwork.id)
                                    } else {
                                        viewModel.openViewer(artwork)
                                    }
                                },
                                onLongClick = {
                                    viewModel.toggleArtworkSelection(artwork.id)
                                },
                                onPin = { viewModel.togglePinArtwork(artwork.id) },
                                onDuplicate = { viewModel.duplicateArtwork(artwork) },
                                onShare = { viewModel.shareArtwork(context, artwork) },
                                onArchive = { viewModel.toggleArchiveArtwork(artwork.id) },
                                onTrash = { viewModel.trashArtwork(artwork.id) },
                                onRestore = { viewModel.restoreArtwork(artwork.id) },
                                onDeleteForever = { singleDeleteTarget = artwork },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }

            // Floating bottom toolbar during multi-select (Share, Archive, Trash)
            AnimatedVisibility(
                visible = state.isMultiSelecting,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                MultiSelectBottomBar(
                    inTrash = state.galleryFilter == GalleryFilter.TRASH,
                    inArchive = state.galleryFilter == GalleryFilter.ARCHIVED,
                    onShare = { viewModel.shareSelected(context) },
                    onArchive = viewModel::toggleArchiveSelected,
                    onRestore = viewModel::restoreSelected,
                    onTrashOrDelete = {
                        if (state.galleryFilter == GalleryFilter.TRASH) {
                            confirmPermanentDelete = true
                        } else {
                            viewModel.trashSelected()
                        }
                    },
                )
            }
        }
    }

    if (showNewDialog) {
        NewArtworkDialog(
            onCreate = { name, w, h, bgTransparent ->
                showNewDialog = false
                viewModel.createAndOpenArtwork(name, w, h, bgTransparent)
            },
            onDismiss = { showNewDialog = false },
            onImport = {
                showNewDialog = false
                imagePickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
        )
    }

    if (confirmPermanentDelete) {
        ChromaDialog(
            title = stringResource(R.string.action_delete_forever),
            icon = StudioIcons.DeleteForever,
            destructive = true,
            onDismiss = { confirmPermanentDelete = false },
            confirmLabel = stringResource(R.string.action_delete_forever),
            confirmTag = "confirm_permanent_delete",
            onConfirm = {
                confirmPermanentDelete = false
                viewModel.deleteSelectedPermanently()
            },
        ) {
            Text(
                text = "${state.selectedArtworkIds.size}",
                color = StudioTextMuted,
                fontSize = 14.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
    }

    singleDeleteTarget?.let { target ->
        ChromaDialog(
            title = stringResource(R.string.action_delete_forever),
            icon = StudioIcons.DeleteForever,
            destructive = true,
            onDismiss = { singleDeleteTarget = null },
            confirmLabel = stringResource(R.string.action_delete_forever),
            confirmTag = "confirm_single_delete",
            onConfirm = {
                singleDeleteTarget = null
                viewModel.deleteArtworkPermanently(target.id)
            },
        ) {
            Text(
                text = target.name,
                color = StudioTextMuted,
                fontSize = 14.sp,
            )
        }
    }
}

@Composable
private fun GalleryTopIconButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (active) StudioAccentSoft else StudioSurfaceHigh,
        contentColor = if (active) MaterialTheme.colorScheme.primary else StudioText,
        shadowElevation = 2.dp,
        modifier = Modifier
            .size(48.dp)
            .border(
                width = 1.dp,
                color = if (active) MaterialTheme.colorScheme.primary else StudioBorder,
                shape = RoundedCornerShape(14.dp),
            )
            .testTag(tag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(21.dp),
            )
        }
    }
}

@Composable
private fun MultiSelectTopBar(
    selectedCount: Int,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onClose,
            modifier = Modifier.testTag("sel_close"),
        ) {
            Icon(
                imageVector = StudioIcons.Close,
                contentDescription = stringResource(R.string.action_cancel),
                tint = StudioText,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(4.dp))
        Text(
            text = "$selectedCount",
            color = StudioText,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.testTag("sel_count"),
        )
    }
}

@Composable
private fun MultiSelectBottomBar(
    inTrash: Boolean,
    inArchive: Boolean,
    onShare: () -> Unit,
    onArchive: () -> Unit,
    onRestore: () -> Unit,
    onTrashOrDelete: () -> Unit,
) {
    Surface(
        modifier = Modifier.border(1.dp, StudioBorder, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = StudioSurface,
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (inTrash) {
                SelectionBottomAction(
                    icon = StudioIcons.RestoreFromTrash,
                    label = stringResource(R.string.action_restore),
                    tint = StudioText,
                    tag = "sel_restore",
                    onClick = onRestore,
                )
                SelectionBottomAction(
                    icon = StudioIcons.DeleteForever,
                    label = stringResource(R.string.action_delete_forever),
                    tint = StudioDanger,
                    tag = "sel_delete_forever",
                    onClick = onTrashOrDelete,
                )
            } else {
                SelectionBottomAction(
                    icon = StudioIcons.Share,
                    label = stringResource(R.string.action_share),
                    tint = StudioText,
                    tag = "sel_share",
                    onClick = onShare,
                )
                SelectionBottomAction(
                    icon = if (inArchive) StudioIcons.Unarchive else StudioIcons.Archive,
                    label = stringResource(if (inArchive) R.string.action_unarchive else R.string.action_archive),
                    tint = StudioText,
                    tag = "sel_archive",
                    onClick = onArchive,
                )
                SelectionBottomAction(
                    icon = StudioIcons.Delete,
                    label = stringResource(R.string.action_trash),
                    tint = StudioDanger,
                    tag = "sel_trash",
                    onClick = onTrashOrDelete,
                )
            }
        }
    }
}

@Composable
private fun SelectionBottomAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.testTag(tag),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                color = tint,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ArtworkCard(
    artwork: ArtworkRecord,
    hasLeft: Boolean,
    hasRight: Boolean,
    hasTop: Boolean,
    hasBottom: Boolean,
    inTrash: Boolean,
    selected: Boolean,
    multiSelectActive: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPin: () -> Unit,
    onDuplicate: () -> Unit,
    onShare: () -> Unit,
    onArchive: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val thumb by produceState<ImageBitmap?>(initialValue = null, artwork.thumbPath, artwork.updatedAt) {
        value = withContext(Dispatchers.IO) {
            val file = File(artwork.thumbPath)
            if (file.exists()) {
                BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
            } else null
        }
    }

    val cornerSpring = spring<androidx.compose.ui.unit.Dp>(stiffness = Spring.StiffnessMediumLow)
    val topStart by animateDpAsState(
        targetValue = when {
            !hasLeft && !hasTop -> 26.dp
            !hasLeft -> 20.dp
            else -> 8.dp
        },
        animationSpec = cornerSpring,
        label = "card_ts",
    )
    val topEnd by animateDpAsState(
        targetValue = when {
            !hasRight && !hasTop -> 26.dp
            !hasRight -> 20.dp
            else -> 8.dp
        },
        animationSpec = cornerSpring,
        label = "card_te",
    )
    val bottomStart by animateDpAsState(
        targetValue = when {
            !hasLeft && !hasBottom -> 26.dp
            !hasLeft -> 20.dp
            else -> 8.dp
        },
        animationSpec = cornerSpring,
        label = "card_bs",
    )
    val bottomEnd by animateDpAsState(
        targetValue = when {
            !hasRight && !hasBottom -> 26.dp
            !hasRight -> 20.dp
            else -> 8.dp
        },
        animationSpec = cornerSpring,
        label = "card_be",
    )
    val cardShape = RoundedCornerShape(
        topStart = topStart,
        topEnd = topEnd,
        bottomStart = bottomStart,
        bottomEnd = bottomEnd,
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(StudioSurfaceSolid)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else StudioBorder,
                shape = cardShape,
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .testTag("artwork_card_${artwork.id}"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.86f)
                .background(if (artwork.bgTransparent) Color(0xFFC8C8CE) else Color.White),
        ) {
            thumb?.let { bmp ->
                Image(
                    bitmap = bmp,
                    contentDescription = artwork.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (artwork.pinned && !multiSelectActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(StudioSurface),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = StudioIcons.PushPin,
                        contentDescription = stringResource(R.string.filter_pinned),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }

            if (!multiSelectActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp),
                ) {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("artwork_more_${artwork.id}"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(StudioSurface.copy(alpha = 0.85f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = StudioIcons.MoreVert,
                                contentDescription = stringResource(R.string.action_menu),
                                tint = StudioText,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier.background(Color(0xFF24242A)),
                    ) {
                        if (inTrash) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_restore), color = StudioText, fontSize = 13.sp) },
                                leadingIcon = { Icon(StudioIcons.RestoreFromTrash, null, tint = StudioTextMuted, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    menuExpanded = false
                                    onRestore()
                                },
                                modifier = Modifier.testTag("card_restore_${artwork.id}"),
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_delete_forever), color = StudioDanger, fontSize = 13.sp) },
                                leadingIcon = { Icon(StudioIcons.DeleteForever, null, tint = StudioDanger, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    menuExpanded = false
                                    onDeleteForever()
                                },
                                modifier = Modifier.testTag("card_delete_${artwork.id}"),
                            )
                        } else {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(if (artwork.pinned) R.string.action_unpin else R.string.action_pin),
                                        color = StudioText,
                                        fontSize = 13.sp,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = StudioIcons.PushPin,
                                        contentDescription = null,
                                        tint = if (artwork.pinned) MaterialTheme.colorScheme.primary else StudioTextMuted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onPin()
                                },
                                modifier = Modifier.testTag("card_pin_${artwork.id}"),
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_duplicate), color = StudioText, fontSize = 13.sp) },
                                leadingIcon = { Icon(StudioIcons.ContentCopy, null, tint = StudioTextMuted, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    menuExpanded = false
                                    onDuplicate()
                                },
                                modifier = Modifier.testTag("card_duplicate_${artwork.id}"),
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_share), color = StudioText, fontSize = 13.sp) },
                                leadingIcon = { Icon(StudioIcons.Share, null, tint = StudioTextMuted, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    menuExpanded = false
                                    onShare()
                                },
                                modifier = Modifier.testTag("card_share_${artwork.id}"),
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(if (artwork.archived) R.string.action_unarchive else R.string.action_archive),
                                        color = StudioText,
                                        fontSize = 13.sp,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (artwork.archived) StudioIcons.Unarchive else StudioIcons.Archive,
                                        contentDescription = null,
                                        tint = StudioTextMuted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onArchive()
                                },
                                modifier = Modifier.testTag("card_archive_${artwork.id}"),
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_trash), color = StudioDanger, fontSize = 13.sp) },
                                leadingIcon = { Icon(StudioIcons.Delete, null, tint = StudioDanger, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    menuExpanded = false
                                    onTrash()
                                },
                                modifier = Modifier.testTag("card_trash_${artwork.id}"),
                            )
                        }
                    }
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = multiSelectActive,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(if (selected) MaterialTheme.colorScheme.primary else StudioSurface)
                        .border(1.5.dp, if (selected) MaterialTheme.colorScheme.primary else StudioText, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        Icon(
                            imageVector = StudioIcons.CheckCircle,
                            contentDescription = "Selected",
                            tint = StudioDesk,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = artwork.name,
                color = StudioText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "${artwork.width}×${artwork.height}",
                color = StudioTextMuted,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}
