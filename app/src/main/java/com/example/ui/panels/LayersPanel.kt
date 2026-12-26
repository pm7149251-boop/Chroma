package com.example.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.model.BlendMode
import com.example.model.LayerState
import com.example.ui.theme.StudioAccentSoft
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceHigh
import com.example.ui.theme.StudioText
import com.example.ui.theme.StudioTextMuted
import kotlin.math.roundToInt

@Composable
fun LayersPanel(
    layers: List<LayerState>,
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
    val defaultRowHeightPx = with(LocalDensity.current) { 56.dp.toPx() }
    val rowSpacingPx = with(LocalDensity.current) { 4.dp.toPx() }
    var measuredRowHeightPx by remember { mutableIntStateOf(0) }
    val effectiveRowStepPx = (if (measuredRowHeightPx > 0) measuredRowHeightPx.toFloat() else defaultRowHeightPx) + rowSpacingPx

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
                            imageVector = Icons.Rounded.GridOn,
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
                            imageVector = Icons.Rounded.Add,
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
                            imageVector = Icons.Rounded.Close,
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
                                .background(StudioSurfaceHigh)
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
                            Icons.Rounded.ContentCopy,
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
                            Icons.Rounded.MergeType,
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
                            Icons.Rounded.LayersClear,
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
                            Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = if (layers.size > 1) StudioText else StudioTextMuted.copy(alpha = 0.3f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Draggable layer stack
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .verticalScroll(
                        state = rememberScrollState(),
                        enabled = draggingLayerId == null,
                    ),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                displayLayers.forEachIndexed { displayIdx, layer ->
                    val selected = layer.id == activeLayerId
                    val isDragging = draggingLayerId == layer.id
                    val isAnyDragging = draggingLayerId != null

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
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected || isDragging) StudioAccentSoft else StudioSurfaceHigh)
                            .border(
                                width = if (selected || isDragging) 1.dp else 0.dp,
                                color = if (selected || isDragging) MaterialTheme.colorScheme.primary else Color.Transparent,
                                shape = RoundedCornerShape(10.dp),
                            )
                            .clickable { onSelectLayer(layer.id) }
                            .padding(horizontal = 2.dp, vertical = 2.dp)
                            .testTag("layer_row_${layer.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Drag handle for manual layer reordering
                        Box(
                            modifier = Modifier
                                .size(48.dp)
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
                                            // Convert reversed display index back to bottom-up engine index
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
                                imageVector = Icons.Rounded.DragHandle,
                                contentDescription = "Drag layer",
                                tint = if (isDragging) MaterialTheme.colorScheme.primary else StudioTextMuted,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        IconButton(
                            onClick = { onToggleVisibility(layer.id, !layer.visible) },
                            modifier = Modifier.testTag("layer_vis_${layer.id}"),
                        ) {
                            Icon(
                                imageVector = if (layer.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                contentDescription = "Toggle visibility",
                                tint = if (layer.visible) StudioText else StudioTextMuted.copy(alpha = 0.45f),
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = layer.name,
                                color = StudioText,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                            Text(
                                text = "${layer.blendMode.label} · ${(layer.opacity * 100).toInt()}%",
                                color = StudioTextMuted,
                                fontSize = 10.sp,
                            )
                        }

                        IconButton(
                            onClick = {
                                renameTarget = layer
                                renameText = layer.name
                            },
                            modifier = Modifier.testTag("layer_rename_${layer.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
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
            icon = Icons.Rounded.Edit,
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
