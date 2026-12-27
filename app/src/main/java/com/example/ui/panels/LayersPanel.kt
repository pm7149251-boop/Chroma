package com.example.ui.panels

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.example.ui.theme.StudioIcons
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.model.BlendMode
import com.example.model.LayerState
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioLayerCard
import com.example.ui.theme.StudioLayerCardBorder
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceHigh
import com.example.ui.theme.StudioText
import com.example.ui.theme.StudioTextMuted
import kotlin.math.roundToInt

@Composable
fun LayersPanel(
    layers: List<LayerState>,
    layerThumbs: Map<Int, ImageBitmap>,
    canvasWidth: Int,
    canvasHeight: Int,
    activeLayerId: Int,
    bgTransparent: Boolean,
    onAddLayer: () -> Unit,
    onSelectLayer: (Int) -> Unit,
    onDuplicateLayer: (Int) -> Unit,
    onDeleteLayer: (Int) -> Unit,
    onMoveToIndex: (Int, Int) -> Unit,
    onToggleVisibility: (Int, Boolean) -> Unit,
    onOpacityChange: (Int, Float) -> Unit,
    onBlendModeChange: (Int, BlendMode) -> Unit,
    onRenameLayer: (Int, String) -> Unit,
    onClearLayer: (Int) -> Unit,
    onMergeDown: (Int) -> Unit,
    onToggleBgTransparent: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeLayer = layers.firstOrNull { it.id == activeLayerId }
    val activeIndex = layers.indexOfFirst { it.id == activeLayerId }
    var blendExpanded by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<LayerState?>(null) }
    var renameText by remember { mutableStateOf("") }

    // Manual drag-to-reorder state (display order is reversed: top layer at displayIndex 0)
    val displayLayers = remember(layers) { layers.asReversed() }
    var draggingLayerId by remember { mutableStateOf<Int?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val defaultRowHeightPx = with(LocalDensity.current) { 58.dp.toPx() }
    val rowSpacingPx = with(LocalDensity.current) { 6.dp.toPx() }
    var measuredRowHeightPx by remember { mutableIntStateOf(0) }
    val effectiveRowStepPx = (if (measuredRowHeightPx > 0) measuredRowHeightPx.toFloat() else defaultRowHeightPx) + rowSpacingPx

    val previewRatio = (canvasWidth.toFloat() / canvasHeight.coerceAtLeast(1).toFloat()).coerceIn(0.6f, 1.4f)
    val previewH = if (previewRatio >= 1f) (38f / previewRatio).coerceIn(26f, 38f).dp else 40.dp
    val previewW = if (previewRatio >= 1f) 38.dp else (40f * previewRatio).coerceIn(26f, 40f).dp

    Surface(
        modifier = modifier
            .border(1.dp, StudioBorder, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = StudioSurface,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.label_layers),
                    color = StudioText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleBgTransparent,
                        modifier = Modifier.testTag("toggle_bg_transparent"),
                    ) {
                        Icon(
                            imageVector = StudioIcons.GridOn,
                            contentDescription = "Transparency",
                            tint = if (bgTransparent) MaterialTheme.colorScheme.primary else StudioTextMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onAddLayer,
                        modifier = Modifier.testTag("add_layer_button"),
                    ) {
                        Icon(
                            imageVector = StudioIcons.Add,
                            contentDescription = stringResource(R.string.action_add_layer),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("close_layers_panel"),
                    ) {
                        Icon(
                            imageVector = StudioIcons.Close,
                            contentDescription = "Close",
                            tint = StudioTextMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Active layer Blend Mode + Opacity + Quick actions
            if (activeLayer != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.label_blend_mode),
                        color = StudioTextMuted,
                        fontSize = 11.sp,
                    )
                    Box {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(StudioLayerCard)
                                .border(1.dp, StudioLayerCardBorder, RoundedCornerShape(8.dp))
                                .clickable { blendExpanded = true }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("blend_mode_dropdown"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = activeLayer.blendMode.label,
                                color = StudioText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        DropdownMenu(
                            expanded = blendExpanded,
                            onDismissRequest = { blendExpanded = false },
                            modifier = Modifier.background(Color(0xFF24242A)),
                        ) {
                            BlendMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = mode.label,
                                            color = if (mode == activeLayer.blendMode) MaterialTheme.colorScheme.primary else StudioText,
                                            fontSize = 13.sp,
                                        )
                                    },
                                    onClick = {
                                        onBlendModeChange(activeLayer.id, mode)
                                        blendExpanded = false
                                    },
                                    modifier = Modifier.testTag("blend_${mode.name.lowercase()}"),
                                )
                            }
                        }
                    }
                }

                CompactSlider(
                    label = stringResource(R.string.label_opacity),
                    valueText = "${(activeLayer.opacity * 100).toInt()}%",
                    value = activeLayer.opacity,
                    valueRange = 0f..1f,
                    tag = "slider_layer_opacity",
                    onValueChange = { onOpacityChange(activeLayer.id, it) },
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    IconButton(
                        onClick = { onDuplicateLayer(activeLayer.id) },
                        modifier = Modifier.testTag("layer_duplicate"),
                    ) {
                        Icon(
                            StudioIcons.ContentCopy,
                            contentDescription = stringResource(R.string.action_duplicate),
                            tint = StudioText,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = { onMergeDown(activeLayer.id) },
                        enabled = activeIndex > 0,
                        modifier = Modifier.testTag("layer_merge_down"),
                    ) {
                        Icon(
                            StudioIcons.MergeType,
                            contentDescription = stringResource(R.string.action_merge_down),
                            tint = if (activeIndex > 0) StudioText else StudioTextMuted.copy(alpha = 0.3f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = { onClearLayer(activeLayer.id) },
                        modifier = Modifier.testTag("layer_clear"),
                    ) {
                        Icon(
                            StudioIcons.LayersClear,
                            contentDescription = stringResource(R.string.action_clear),
                            tint = StudioText,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = { onDeleteLayer(activeLayer.id) },
                        enabled = layers.size > 1,
                        modifier = Modifier.testTag("layer_delete"),
                    ) {
                        Icon(
                            StudioIcons.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = if (layers.size > 1) StudioText else StudioTextMuted.copy(alpha = 0.3f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // High-contrast draggable layer stack
            val selectedBg = MaterialTheme.colorScheme.primary
                .copy(alpha = 0.18f)
                .compositeOver(StudioLayerCard)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 268.dp)
                    .verticalScroll(
                        state = rememberScrollState(),
                        enabled = draggingLayerId == null,
                    ),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                displayLayers.forEachIndexed { displayIdx, layer ->
                    val selected = layer.id == activeLayerId
                    val isDragging = draggingLayerId == layer.id
                    val isAnyDragging = draggingLayerId != null
                    val rowShape = RoundedCornerShape(12.dp)
                    val thumb = layerThumbs[layer.id]

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { size ->
                                if (size.height > 0 && displayIdx == 0) {
                                    measuredRowHeightPx = size.height
                                }
                            }
                            .zIndex(if (isDragging) 1f else 0f)
                            .graphicsLayer {
                                translationY = if (isDragging) dragOffsetY else 0f
                                scaleX = if (isDragging) 1.02f else 1f
                                scaleY = if (isDragging) 1.02f else 1f
                                alpha = if (isAnyDragging && !isDragging) 0.65f else 1f
                                shadowElevation = if (isDragging) 14f else 0f
                            }
                            .clip(rowShape)
                            .background(if (selected || isDragging) selectedBg else StudioLayerCard)
                            .border(
                                width = if (selected || isDragging) 1.5.dp else 1.dp,
                                color = if (selected || isDragging) MaterialTheme.colorScheme.primary else StudioLayerCardBorder,
                                shape = rowShape,
                            )
                            .clickable { onSelectLayer(layer.id) }
                            .padding(end = 2.dp, top = 3.dp, bottom = 3.dp)
                            .testTag("layer_row_${layer.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // 1. Drag handle for manual layer reordering
                        Box(
                            modifier = Modifier
                                .size(width = 40.dp, height = 48.dp)
                                .pointerInput(layer.id, displayIdx, displayLayers.size, effectiveRowStepPx) {
                                    detectVerticalDragGestures(
                                        onDragStart = {
                                            draggingLayerId = layer.id
                                            dragOffsetY = 0f
                                        },
                                        onVerticalDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffsetY += dragAmount
                                        },
                                        onDragEnd = {
                                            val deltaSteps = (dragOffsetY / effectiveRowStepPx).roundToInt()
                                            val newDisplayIdx = (displayIdx + deltaSteps)
                                                .coerceIn(0, displayLayers.lastIndex)
                                            val targetEngineIdx = displayLayers.lastIndex - newDisplayIdx
                                            draggingLayerId = null
                                            dragOffsetY = 0f
                                            if (newDisplayIdx != displayIdx) {
                                                onMoveToIndex(layer.id, targetEngineIdx)
                                            }
                                        },
                                        onDragCancel = {
                                            draggingLayerId = null
                                            dragOffsetY = 0f
                                        },
                                    )
                                }
                                .testTag("layer_drag_${layer.id}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = StudioIcons.DragHandle,
                                contentDescription = "Drag layer",
                                tint = if (isDragging) MaterialTheme.colorScheme.primary else StudioTextMuted,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        // 2. Live C++ layer preview thumbnail with checkerboard transparency grid
                        LayerThumbnail(
                            bitmap = thumb,
                            visible = layer.visible,
                            modifier = Modifier
                                .size(width = previewW, height = previewH)
                                .testTag("layer_preview_${layer.id}"),
                        )

                        Spacer(Modifier.width(10.dp))

                        // 3. Layer name + blend mode & opacity
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .alpha(if (layer.visible) 1f else 0.55f),
                        ) {
                            Text(
                                text = layer.name,
                                color = StudioText,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${layer.blendMode.label} · ${(layer.opacity * 100).toInt()}%",
                                color = StudioTextMuted,
                                fontSize = 10.sp,
                                maxLines = 1,
                            )
                        }

                        // 4. Eye visibility toggle (right side, just left of edit name)
                        IconButton(
                            onClick = { onToggleVisibility(layer.id, !layer.visible) },
                            modifier = Modifier.testTag("layer_vis_${layer.id}"),
                        ) {
                            Icon(
                                imageVector = if (layer.visible) StudioIcons.Visibility else StudioIcons.VisibilityOff,
                                contentDescription = "Toggle visibility",
                                tint = if (layer.visible) StudioText else StudioTextMuted.copy(alpha = 0.5f),
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        // 5. Edit name button
                        IconButton(
                            onClick = {
                                renameTarget = layer
                                renameText = layer.name
                            },
                            modifier = Modifier.testTag("layer_rename_${layer.id}"),
                        ) {
                            Icon(
                                imageVector = StudioIcons.Edit,
                                contentDescription = stringResource(R.string.action_rename),
                                tint = StudioTextMuted,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        ChromaDialog(
            title = stringResource(R.string.action_rename),
            icon = StudioIcons.Edit,
            onDismiss = { renameTarget = null },
            confirmLabel = stringResource(R.string.action_save),
            confirmTag = "confirm_rename_layer",
            onConfirm = {
                onRenameLayer(target.id, renameText)
                renameTarget = null
            },
        ) {
            OutlinedTextField(
                value = renameText,
                onValueChange = { renameText = it },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = chromaTextFieldColors(),
                placeholder = { Text(stringResource(R.string.label_name), color = StudioTextMuted) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rename_layer_input"),
            )
        }
    }
}

@Composable
private fun LayerThumbnail(
    bitmap: ImageBitmap?,
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    val thumbShape = RoundedCornerShape(7.dp)
    Box(
        modifier = modifier
            .alpha(if (visible) 1f else 0.45f)
            .clip(thumbShape)
            .border(1.dp, StudioLayerCardBorder, thumbShape),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cell = 6.dp.toPx()
            val light = Color(0xFFD6D6DC)
            val dark = Color(0xFFB4B4BE)
            var y = 0f
            var row = 0
            while (y < size.height) {
                var x = 0f
                var col = 0
                while (x < size.width) {
                    drawRect(
                        color = if ((row + col) % 2 == 0) light else dark,
                        topLeft = Offset(x, y),
                        size = Size(cell, cell),
                    )
                    x += cell
                    col++
                }
                y += cell
                row++
            }
        }
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
