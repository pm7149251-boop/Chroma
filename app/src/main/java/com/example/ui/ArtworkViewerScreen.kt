package com.example.ui

import android.graphics.BitmapFactory
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.theme.StudioIcons
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.ArtworkRecord
import com.example.ui.panels.ChromaDialog
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioDanger
import com.example.ui.theme.StudioDesk
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceSolid
import com.example.ui.theme.StudioText
import com.example.ui.theme.StudioTextMuted
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ArtworkViewerScreen(viewModel: CanvasViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val items = state.filteredArtworks
    var chromeVisible by remember { mutableStateOf(true) }
    var isZoomed by remember { mutableStateOf(false) }
    var confirmPermanentDelete by remember { mutableStateOf(false) }

    var moreExpanded by remember { mutableStateOf(false) }
    var backProgress by remember { mutableFloatStateOf(0f) }
    var backSwipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }

    PredictiveBackHandler { progress: Flow<BackEventCompat> ->
        try {
            progress.collect { event ->
                backProgress = event.progress
                backSwipeEdge = event.swipeEdge
            }
            backProgress = 0f
            viewModel.closeViewerToGallery()
        } catch (e: CancellationException) {
            backProgress = 0f
            throw e
        }
    }

    if (items.isEmpty()) {
        LaunchedEffect(Unit) { viewModel.closeViewerToGallery() }
        return
    }

    val initialIdx = remember(state.currentArtwork?.id) {
        items.indexOfFirst { it.id == state.currentArtwork?.id }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = initialIdx, pageCount = { items.size })

    LaunchedEffect(pagerState.currentPage, items) {
        items.getOrNull(pagerState.currentPage)?.let { record ->
            viewModel.setCurrentViewerArtwork(record)
        }
        isZoomed = false
    }

    val current = items.getOrNull(pagerState.currentPage) ?: items.first()
    val backDir = if (backSwipeEdge == BackEventCompat.EDGE_LEFT) 1f else -1f

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioDesk)
            .graphicsLayer {
                val s = 1f - (backProgress * 0.09f)
                scaleX = s
                scaleY = s
                translationX = backDir * backProgress * 48f
                shape = RoundedCornerShape((backProgress * 28f).dp)
                clip = backProgress > 0.01f
            },
    ) {
        val isWide = maxWidth >= 700.dp
        // Swipeable full-screen viewer with smooth pinch-to-zoom & pan
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !isZoomed,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val artwork = items[page]
            ZoomableArtworkPage(
                artwork = artwork,
                isActivePage = page == pagerState.currentPage,
                onZoomChanged = { zoomed ->
                    if (page == pagerState.currentPage) isZoomed = zoomed
                },
                onSingleTap = { chromeVisible = !chromeVisible },
            )
        }

        // Top Bar: Separate Back button on top-left + Artwork Name in top center
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(horizontal = if (isWide) 24.dp else 12.dp, vertical = 8.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // Separate standalone Back button on top-left
                Surface(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .border(1.dp, StudioBorder, RoundedCornerShape(14.dp)),
                    shape = RoundedCornerShape(14.dp),
                    color = StudioSurface,
                    shadowElevation = 4.dp,
                ) {
                    IconButton(
                        onClick = viewModel::closeViewerToGallery,
                        modifier = Modifier.testTag("viewer_back"),
                    ) {
                        Icon(
                            imageVector = StudioIcons.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = StudioText,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // Centered Artwork Name
                Surface(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 60.dp)
                        .border(1.dp, StudioBorder, RoundedCornerShape(14.dp)),
                    shape = RoundedCornerShape(14.dp),
                    color = StudioSurface,
                    shadowElevation = 4.dp,
                ) {
                    Text(
                        text = current.name,
                        color = StudioText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
        }

        // Elevated Colored Bottom Action Bar: Share, Edit, and 3-dot More menu
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 22.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (current.trashed) {
                    ViewerLabeledAction(
                        icon = StudioIcons.RestoreFromTrash,
                        label = stringResource(R.string.action_restore),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = StudioDesk,
                        tag = "viewer_restore",
                        onClick = { viewModel.restoreArtwork(current.id) },
                    )
                    ViewerLabeledAction(
                        icon = StudioIcons.DeleteForever,
                        label = stringResource(R.string.action_delete_forever),
                        containerColor = StudioDanger,
                        contentColor = StudioText,
                        tag = "viewer_delete_forever",
                        onClick = { confirmPermanentDelete = true },
                    )
                } else {
                    ViewerLabeledAction(
                        icon = StudioIcons.Share,
                        label = stringResource(R.string.action_share),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = StudioDesk,
                        tag = "viewer_share",
                        onClick = { viewModel.shareArtwork(context, current) },
                    )
                    ViewerLabeledAction(
                        icon = StudioIcons.Edit,
                        label = stringResource(R.string.action_edit),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = StudioDesk,
                        tag = "viewer_edit_button",
                        onClick = { viewModel.openArtwork(current) },
                    )

                    Box {
                        Surface(
                            onClick = { moreExpanded = true },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = StudioDesk,
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("viewer_more"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = StudioIcons.MoreVert,
                                    contentDescription = stringResource(R.string.action_menu),
                                    tint = StudioDesk,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = moreExpanded,
                            onDismissRequest = { moreExpanded = false },
                            modifier = Modifier.background(Color(0xFF24242A)),
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(if (current.pinned) R.string.action_unpin else R.string.action_pin),
                                            color = StudioText,
                                            fontSize = 13.sp,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = StudioIcons.PushPin,
                                            contentDescription = null,
                                            tint = if (current.pinned) MaterialTheme.colorScheme.primary else StudioTextMuted,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    onClick = {
                                        moreExpanded = false
                                        viewModel.togglePinArtwork(current.id)
                                    },
                                    modifier = Modifier.testTag("viewer_pin"),
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.action_duplicate),
                                            color = StudioText,
                                            fontSize = 13.sp,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = StudioIcons.ContentCopy,
                                            contentDescription = null,
                                            tint = StudioTextMuted,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    onClick = {
                                        moreExpanded = false
                                        viewModel.duplicateArtwork(current)
                                    },
                                    modifier = Modifier.testTag("viewer_duplicate"),
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.action_share),
                                            color = StudioText,
                                            fontSize = 13.sp,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = StudioIcons.Share,
                                            contentDescription = null,
                                            tint = StudioTextMuted,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    onClick = {
                                        moreExpanded = false
                                        viewModel.shareArtwork(context, current)
                                    },
                                    modifier = Modifier.testTag("viewer_more_share"),
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(if (current.archived) R.string.action_unarchive else R.string.action_archive),
                                            color = StudioText,
                                            fontSize = 13.sp,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (current.archived) StudioIcons.Unarchive else StudioIcons.Archive,
                                            contentDescription = null,
                                            tint = StudioTextMuted,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    onClick = {
                                        moreExpanded = false
                                        viewModel.toggleArchiveArtwork(current.id)
                                    },
                                    modifier = Modifier.testTag("viewer_archive"),
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.action_trash),
                                            color = StudioDanger,
                                            fontSize = 13.sp,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = StudioIcons.Delete,
                                            contentDescription = null,
                                            tint = StudioDanger,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    onClick = {
                                        moreExpanded = false
                                        viewModel.trashArtwork(current.id)
                                    },
                                    modifier = Modifier.testTag("viewer_trash"),
                                )
                            }
                        }
                    }
                }
            }
        }

    if (confirmPermanentDelete) {
        ChromaDialog(
            title = stringResource(R.string.action_delete_forever),
            icon = StudioIcons.DeleteForever,
            destructive = true,
            onDismiss = { confirmPermanentDelete = false },
            confirmLabel = stringResource(R.string.action_delete_forever),
            confirmTag = "viewer_confirm_delete",
            onConfirm = {
                confirmPermanentDelete = false
                viewModel.deleteArtworkPermanently(current.id)
            },
        ) {
            Text(
                text = current.name,
                color = StudioTextMuted,
                fontSize = 14.sp,
            )
        }
    }
}

@Composable
private fun ViewerLabeledAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        contentColor = contentColor,
        shadowElevation = 8.dp,
        modifier = Modifier
            .height(48.dp)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                color = contentColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ZoomableArtworkPage(
    artwork: ArtworkRecord,
    isActivePage: Boolean,
    onZoomChanged: (Boolean) -> Unit,
    onSingleTap: () -> Unit,
) {
    val imageBitmap by produceState<ImageBitmap?>(initialValue = null, artwork.imagePath, artwork.updatedAt) {
        value = withContext(Dispatchers.IO) {
            val file = File(artwork.imagePath)
            if (file.exists()) {
                BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
            } else null
        }
    }

    var scale by remember(artwork.id) { mutableFloatStateOf(1f) }
    var offset by remember(artwork.id) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(isActivePage) {
        if (!isActivePage) {
            scale = 1f
            offset = Offset.Zero
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(artwork.id) {
                detectTapGestures(
                    onTap = { onSingleTap() },
                    onDoubleTap = {
                        if (scale > 1.05f) {
                            scale = 1f
                            offset = Offset.Zero
                            onZoomChanged(false)
                        } else {
                            scale = 2.5f
                            onZoomChanged(true)
                        }
                    },
                )
            }
            .pointerInput(artwork.id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount >= 2 || scale > 1.02f) {
                            val zoomChange = if (pressedCount >= 2) event.calculateZoom() else 1f
                            val panChange = event.calculatePan()
                            val newScale = (scale * zoomChange).coerceIn(1f, 6f)
                            scale = newScale
                            if (newScale > 1.02f) {
                                val maxX = (size.width * (newScale - 1f)) * 0.5f
                                val maxY = (size.height * (newScale - 1f)) * 0.5f
                                offset = Offset(
                                    x = (offset.x + panChange.x).coerceIn(-maxX, maxX),
                                    y = (offset.y + panChange.y).coerceIn(-maxY, maxY),
                                )
                                onZoomChanged(true)
                            } else {
                                offset = Offset.Zero
                                onZoomChanged(false)
                            }
                            if (pressedCount >= 2 || (scale > 1.02f && panChange != Offset.Zero)) {
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        imageBitmap?.let { bmp ->
            val ratio = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()).coerceAtLeast(0.05f)
            Box(
                modifier = Modifier
                    .padding(12.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
                    .aspectRatio(ratio)
                    .background(if (artwork.bgTransparent) Color(0xFFC8C8CE) else Color.White),
            ) {
                Image(
                    bitmap = bmp,
                    contentDescription = artwork.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
