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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
                    elevation = androidx.compose.material3.FloatingActionButtonDefaults.elevation(
                        defaultElevation = 8.dp,
                        pressedElevation = 10.dp,
                    ),
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .testTag("fab_draw"),
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Brush,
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
                // Header or Contextual Multi-Select Action Bar
                if (state.isMultiSelecting) {
                    MultiSelectTopBar(
                        selectedCount = state.selectedArtworkIds.size,
                        inTrash = state.galleryFilter == GalleryFilter.TRASH,
                        inArchive = state.galleryFilter == GalleryFilter.ARCHIVED,
                        onClose = viewModel::clearSelection,
                        onSelectAll = viewModel::selectAllVisible,
                        onPin = viewModel::togglePinSelected,
                        onArchive = viewModel::toggleArchiveSelected,
                        onDuplicate = viewModel::duplicateSelected,
                        onShare = { viewModel.shareSelected(context) },
                        onRestore = viewModel::restoreSelected,
                        onTrashOrDelete = {
                            if (state.galleryFilter == GalleryFilter.TRASH) {
                                confirmPermanentDelete = true
                            } else {
                                viewModel.trashSelected()
                            }
                        },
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
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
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

                        // Right-side Import, Archive & Trash buttons on top app bar
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val inArchive = state.galleryFilter == GalleryFilter.ARCHIVED
                            val inTrash = state.galleryFilter == GalleryFilter.TRASH
                            if (state.galleryFilter == GalleryFilter.ALL) {
                                GalleryTopIconButton(
                                    icon = Icons.Rounded.AddPhotoAlternate,
                                    contentDescription = stringResource(R.string.action_import),
                                    active = false,
                                    tag = "topbar_import",
                                    onClick = {
                                        imagePickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                )
                            }
                            GalleryTopIconButton(
                                icon = Icons.Rounded.Archive,
                                contentDescription = stringResource(R.string.filter_archived),
                                active = inArchive,
                                tag = "topbar_archive",
                                onClick = {
                                    viewModel.setGalleryFilter(if (inArchive) GalleryFilter.ALL else GalleryFilter.ARCHIVED)
                                },
                            )
                            GalleryTopIconButton(
                                icon = Icons.Rounded.Delete,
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
                                imageVector = Icons.Rounded.Brush,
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
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        val total = visibleItems.size
                        itemsIndexed(visibleItems, key = { _, it -> it.id }) { index, artwork ->
                            val col = index % columns
                            val isOuterLeft = col == 0
                            val isOuterRight = (col == columns - 1) || (index == total - 1)
                            ArtworkCard(
                                artwork = artwork,
                                isOuterLeft = isOuterLeft,
                                isOuterRight = isOuterRight,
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
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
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
        )
    }

    if (confirmPermanentDelete) {
        ChromaDialog(
            title = stringResource(R.string.action_delete_forever),
            icon = Icons.Rounded.DeleteForever,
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
}

@Composable
private fun GalleryTopIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
    inTrash: Boolean,
    inArchive: Boolean,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onPin: () -> Unit,
    onArchive: () -> Unit,
    onDuplicate: () -> Unit,
    onShare: () -> Unit,
    onRestore: () -> Unit,
    onTrashOrDelete: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .border(1.dp, StudioBorder, RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        color = StudioSurface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose, modifier = Modifier.testTag("sel_close")) {
                Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = StudioText, modifier = Modifier.size(20.dp))
            }
            Text(
                text = "$selectedCount",
                color = StudioText,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
            )
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = onSelectAll, modifier = Modifier.testTag("sel_all")) {
                Icon(Icons.Rounded.SelectAll, contentDescription = stringResource(R.string.action_select_all), tint = StudioText, modifier = Modifier.size(20.dp))
            }
            if (inTrash) {
                IconButton(onClick = onRestore, modifier = Modifier.testTag("sel_restore")) {
                    Icon(Icons.Rounded.RestoreFromTrash, contentDescription = stringResource(R.string.action_restore), tint = StudioText, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onTrashOrDelete, modifier = Modifier.testTag("sel_delete_forever")) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = stringResource(R.string.action_delete_forever), tint = StudioDanger, modifier = Modifier.size(20.dp))
                }
            } else {
                IconButton(onClick = onPin, modifier = Modifier.testTag("sel_pin")) {
                    Icon(Icons.Rounded.PushPin, contentDescription = stringResource(R.string.action_pin), tint = StudioText, modifier = Modifier.size(19.dp))
                }
                IconButton(onClick = onArchive, modifier = Modifier.testTag("sel_archive")) {
                    Icon(
                        imageVector = if (inArchive) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                        contentDescription = stringResource(if (inArchive) R.string.action_unarchive else R.string.action_archive),
                        tint = StudioText,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onDuplicate, modifier = Modifier.testTag("sel_duplicate")) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.action_duplicate), tint = StudioText, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onShare, modifier = Modifier.testTag("sel_share")) {
                    Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.action_share), tint = StudioText, modifier = Modifier.size(19.dp))
                }
                IconButton(onClick = onTrashOrDelete, modifier = Modifier.testTag("sel_trash")) {
                    Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.action_trash), tint = StudioDanger, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ArtworkCard(
    artwork: ArtworkRecord,
    isOuterLeft: Boolean,
    isOuterRight: Boolean,
    selected: Boolean,
    multiSelectActive: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val thumb by produceState<ImageBitmap?>(initialValue = null, artwork.thumbPath, artwork.updatedAt) {
        value = withContext(Dispatchers.IO) {
            val file = File(artwork.thumbPath)
            if (file.exists()) {
                BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
            } else null
        }
    }

    val cornerSpring = spring<androidx.compose.ui.unit.Dp>(stiffness = Spring.StiffnessMediumLow)
    val startCorner by animateDpAsState(
        targetValue = if (isOuterLeft) 26.dp else 8.dp,
        animationSpec = cornerSpring,
        label = "card_start_corner",
    )
    val endCorner by animateDpAsState(
        targetValue = if (isOuterRight) 26.dp else 8.dp,
        animationSpec = cornerSpring,
        label = "card_end_corner",
    )
    val cardShape = RoundedCornerShape(
        topStart = startCorner,
        bottomStart = startCorner,
        topEnd = endCorner,
        bottomEnd = endCorner,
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
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(StudioSurface),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = "Pinned",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp),
                    )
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
                            imageVector = Icons.Rounded.CheckCircle,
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
