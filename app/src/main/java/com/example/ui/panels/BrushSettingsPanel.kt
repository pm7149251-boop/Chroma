package com.example.ui.panels

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.BrushCategory
import com.example.model.BrushPreset
import com.example.model.BrushSettings
import com.example.model.BuiltInPresets
import com.example.model.GrainMode
import com.example.model.PressureMode
import com.example.model.TipShape
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioIcons
import com.example.ui.theme.StudioSliderTrack
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceHigh
import com.example.ui.theme.StudioText
import com.example.ui.theme.StudioTextMuted
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class BrushTab(val labelRes: Int) {
    SHAPE(R.string.section_shape),
    TEXTURE(R.string.section_grain),
    DYNAMICS(R.string.section_feel),
    PAINT(R.string.section_paint),
}

@Composable
fun BrushSettingsPanel(
    isEraser: Boolean,
    settings: BrushSettings,
    activePresetId: String,
    customPresets: List<BrushPreset>,
    showQuickBar: Boolean,
    onToggleQuickBar: () -> Unit,
    onSettingsChange: ((BrushSettings) -> BrushSettings) -> Unit,
    onSelectPreset: (BrushPreset) -> Unit,
    onSavePreset: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(BrushCategory.ALL) }
    var selectedTab by remember(isEraser) { mutableStateOf(BrushTab.SHAPE) }

    val builtIn = if (isEraser) BuiltInPresets.eraserPresets else BuiltInPresets.brushPresets
    val saved = customPresets.filter { it.isEraser == isEraser }
    val filteredBuiltIn = if (isEraser || selectedCategory == BrushCategory.ALL) {
        builtIn
    } else {
        builtIn.filter { it.category == selectedCategory }
    }
    val visiblePresets = filteredBuiltIn + saved
    val isCustomModified = activePresetId == "custom"
    val tabs = if (isEraser) {
        listOf(BrushTab.SHAPE, BrushTab.TEXTURE, BrushTab.DYNAMICS)
    } else {
        BrushTab.entries
    }

    Surface(
        modifier = modifier
            .border(1.dp, StudioBorder, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        color = StudioSurface,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(if (isEraser) R.string.tool_eraser else R.string.tool_brush),
                        color = StudioText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (isCustomModified) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(StudioSurfaceHigh)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.label_custom),
                                color = StudioTextMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            presetName = ""
                            showSaveDialog = true
                        },
                        modifier = Modifier.testTag("save_preset_button"),
                    ) {
                        Icon(
                            imageVector = StudioIcons.Add,
                            contentDescription = "Save preset",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("close_brush_panel"),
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

            // Preset category filter (Brush only)
            if (!isEraser) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioSurfaceHigh.copy(alpha = 0.65f))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    BrushCategory.entries.forEach { category ->
                        val active = selectedCategory == category
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) StudioText else Color.Transparent)
                                .clickable { selectedCategory = category }
                                .padding(vertical = 5.dp)
                                .testTag("brush_cat_${category.name.lowercase()}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = category.label,
                                color = if (active) Color(0xFF141416) else StudioTextMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Preset chips strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                visiblePresets.forEach { preset ->
                    val selected = preset.id == activePresetId
                    val containerColor = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        StudioSurfaceHigh
                    }
                    val contentColor = if (selected) Color(0xFF141416) else StudioText

                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(containerColor)
                            .clickable { onSelectPreset(preset) }
                            .padding(
                                start = 12.dp,
                                end = if (preset.isBuiltIn) 12.dp else 4.dp,
                                top = 6.dp,
                                bottom = 6.dp,
                            )
                            .testTag("preset_${preset.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = preset.name,
                            color = contentColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                        if (!preset.isBuiltIn) {
                            Spacer(Modifier.width(2.dp))
                            IconButton(
                                onClick = { onDeletePreset(preset.id) },
                                modifier = Modifier.testTag("delete_preset_${preset.id}"),
                            ) {
                                Icon(
                                    imageVector = StudioIcons.DeleteOutline,
                                    contentDescription = "Delete preset",
                                    tint = contentColor,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = StudioBorder.copy(alpha = 0.7f))

            // Clean section tab switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioSurfaceHigh.copy(alpha = 0.55f))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                tabs.forEach { tab ->
                    val active = selectedTab == tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                            )
                            .clickable { selectedTab = tab }
                            .padding(vertical = 6.dp)
                            .testTag("brush_tab_${tab.name.lowercase()}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(tab.labelRes),
                            color = if (active) Color(0xFF141416) else StudioTextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Tab Content (scrollable within bounded height so canvas remains visible)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                when (selectedTab) {
                    BrushTab.SHAPE -> ShapeTabContent(
                        settings = settings,
                        onSettingsChange = onSettingsChange,
                    )
                    BrushTab.TEXTURE -> TextureTabContent(
                        settings = settings,
                        onSettingsChange = onSettingsChange,
                    )
                    BrushTab.DYNAMICS -> DynamicsTabContent(
                        isEraser = isEraser,
                        settings = settings,
                        showQuickBar = showQuickBar,
                        onToggleQuickBar = onToggleQuickBar,
                        onSettingsChange = onSettingsChange,
                    )
                    BrushTab.PAINT -> PaintTabContent(
                        settings = settings,
                        onSettingsChange = onSettingsChange,
                    )
                }
            }
        }
    }

    if (showSaveDialog) {
        ChromaDialog(
            title = stringResource(R.string.label_presets),
            icon = StudioIcons.Brush,
            onDismiss = { showSaveDialog = false },
            confirmLabel = stringResource(R.string.action_save),
            confirmTag = "confirm_save_preset",
            onConfirm = {
                onSavePreset(presetName)
                showSaveDialog = false
            },
        ) {
            OutlinedTextField(
                value = presetName,
                onValueChange = { presetName = it },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = chromaTextFieldColors(),
                placeholder = { Text(stringResource(R.string.label_name), color = StudioTextMuted) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("preset_name_input"),
            )
        }
    }
}

@Composable
private fun ShapeTabContent(
    settings: BrushSettings,
    onSettingsChange: ((BrushSettings) -> BrushSettings) -> Unit,
) {
    // 8 procedural tips arranged as a crisp 4x2 grid
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TipShape.entries.chunked(4).forEach { rowTips ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                rowTips.forEach { tip ->
                    val selected = settings.tipShape == tip
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(9.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary else StudioSurfaceHigh,
                            )
                            .clickable { onSettingsChange { it.copy(tipShape = tip) } }
                            .padding(vertical = 7.dp)
                            .testTag("tip_${tip.name.lowercase()}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = tip.label,
                            color = if (selected) Color(0xFF141416) else StudioTextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }

    CompactSlider(
        label = stringResource(R.string.label_size),
        valueText = "${settings.size.toInt()} px",
        value = settings.size,
        valueRange = 2f..260f,
        tag = "slider_brush_size",
        onValueChange = { v -> onSettingsChange { it.copy(size = v) } },
    )
    ToggleRow(
        label = stringResource(R.string.label_zoom_scale),
        checked = settings.scaleWithZoom,
        tag = "switch_zoom_scale",
        onCheckedChange = { enabled -> onSettingsChange { it.copy(scaleWithZoom = enabled) } },
    )
    CompactSlider(
        label = stringResource(R.string.label_opacity),
        valueText = "${(settings.opacity * 100).roundToInt()}%",
        value = settings.opacity,
        valueRange = 0.05f..1f,
        tag = "slider_brush_opacity",
        onValueChange = { v -> onSettingsChange { it.copy(opacity = v) } },
    )
    CompactSlider(
        label = stringResource(R.string.label_flow),
        valueText = "${(settings.flow * 100).roundToInt()}%",
        value = settings.flow,
        valueRange = 0.05f..1f,
        tag = "slider_brush_flow",
        onValueChange = { v -> onSettingsChange { it.copy(flow = v) } },
    )
    CompactSlider(
        label = stringResource(R.string.label_hardness),
        valueText = "${(settings.hardness * 100).roundToInt()}%",
        value = settings.hardness,
        valueRange = 0f..1f,
        tag = "slider_brush_hardness",
        onValueChange = { v -> onSettingsChange { it.copy(hardness = v) } },
    )
    CompactSlider(
        label = stringResource(R.string.label_roundness),
        valueText = "${(settings.roundness * 100).roundToInt()}%",
        value = settings.roundness,
        valueRange = 0.15f..1f,
        tag = "slider_brush_roundness",
        onValueChange = { v -> onSettingsChange { it.copy(roundness = v) } },
    )
    CompactSlider(
        label = stringResource(R.string.label_spacing),
        valueText = "${(settings.spacing * 100).roundToInt()}%",
        value = settings.spacing,
        valueRange = 0.01f..0.80f,
        tag = "slider_brush_spacing",
        onValueChange = { v -> onSettingsChange { it.copy(spacing = v) } },
    )
    ToggleRow(
        label = stringResource(R.string.label_follow_direction),
        checked = settings.followDirection,
        tag = "switch_follow_direction",
        onCheckedChange = { enabled -> onSettingsChange { it.copy(followDirection = enabled) } },
    )
}

@Composable
private fun TextureTabContent(
    settings: BrushSettings,
    onSettingsChange: ((BrushSettings) -> BrushSettings) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StudioSurfaceHigh.copy(alpha = 0.55f))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        GrainMode.entries.forEach { mode ->
            val selected = settings.grainMode == mode
            Box(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable { onSettingsChange { it.copy(grainMode = mode) } }
                    .padding(vertical = 6.dp)
                    .testTag("grain_${mode.name.lowercase()}"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = mode.label,
                    color = if (selected) Color(0xFF141416) else StudioTextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }

    CompactSlider(
        label = stringResource(R.string.label_grain_strength),
        valueText = "${(settings.grainStrength * 100).roundToInt()}%",
        value = settings.grainStrength,
        valueRange = 0f..1f,
        tag = "slider_grain_strength",
        onValueChange = { v -> onSettingsChange { it.copy(grainStrength = v) } },
    )
    AnimatedVisibility(
        visible = settings.grainStrength > 0.01f,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        CompactSlider(
            label = stringResource(R.string.label_grain_scale),
            valueText = "${(settings.grainScale * 100).roundToInt()}%",
            value = settings.grainScale,
            valueRange = 0.4f..3.0f,
            tag = "slider_grain_scale",
            onValueChange = { v -> onSettingsChange { it.copy(grainScale = v) } },
        )
    }
}

@Composable
private fun DynamicsTabContent(
    isEraser: Boolean,
    settings: BrushSettings,
    showQuickBar: Boolean,
    onToggleQuickBar: () -> Unit,
    onSettingsChange: ((BrushSettings) -> BrushSettings) -> Unit,
) {
    CompactSlider(
        label = stringResource(R.string.label_taper),
        valueText = "${(settings.taper * 100).roundToInt()}%",
        value = settings.taper,
        valueRange = 0f..1f,
        tag = "slider_brush_taper",
        onValueChange = { v -> onSettingsChange { it.copy(taper = v) } },
    )
    val speedPct = (settings.velocityDynamics * 100).roundToInt()
    CompactSlider(
        label = stringResource(R.string.label_velocity),
        valueText = if (speedPct > 0) "+$speedPct%" else "$speedPct%",
        value = settings.velocityDynamics,
        valueRange = -1f..1f,
        tag = "slider_velocity_dynamics",
        onValueChange = { v -> onSettingsChange { it.copy(velocityDynamics = v) } },
    )
    CompactSlider(
        label = stringResource(R.string.label_scatter),
        valueText = "${(settings.scatter * 100).roundToInt()}%",
        value = settings.scatter,
        valueRange = 0f..1f,
        tag = "slider_brush_scatter",
        onValueChange = { v -> onSettingsChange { it.copy(scatter = v) } },
    )
    CompactSlider(
        label = stringResource(R.string.label_size_jitter),
        valueText = "${(settings.sizeJitter * 100).roundToInt()}%",
        value = settings.sizeJitter,
        valueRange = 0f..1f,
        tag = "slider_size_jitter",
        onValueChange = { v -> onSettingsChange { it.copy(sizeJitter = v) } },
    )
    CompactSlider(
        label = stringResource(R.string.label_angle_jitter),
        valueText = "${(settings.angleJitter * 100).roundToInt()}%",
        value = settings.angleJitter,
        valueRange = 0f..1f,
        tag = "slider_angle_jitter",
        onValueChange = { v -> onSettingsChange { it.copy(angleJitter = v) } },
    )
    if (!isEraser) {
        CompactSlider(
            label = stringResource(R.string.label_color_jitter),
            valueText = "${(settings.colorJitter * 100).roundToInt()}%",
            value = settings.colorJitter,
            valueRange = 0f..1f,
            tag = "slider_color_jitter",
            onValueChange = { v -> onSettingsChange { it.copy(colorJitter = v) } },
        )
    }

    HorizontalDivider(thickness = 1.dp, color = StudioBorder.copy(alpha = 0.5f))

    // Stabilization preset row
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.label_stabilization),
            color = StudioTextMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = "${(settings.stabilization * 100).roundToInt()}%",
            color = StudioText,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StudioSurfaceHigh.copy(alpha = 0.55f))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf("Off" to 0f, "Low" to 0.2f, "Med" to 0.55f, "High" to 0.85f).forEach { (label, level) ->
            val active = abs(settings.stabilization - level) < 0.08f
            Box(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable { onSettingsChange { it.copy(stabilization = level) } }
                    .padding(vertical = 4.dp)
                    .testTag("stab_${label.lowercase()}"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (active) Color(0xFF141416) else StudioTextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }

    // Stylus Pressure Mode
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.label_pressure),
            color = StudioTextMuted,
            fontSize = 12.sp,
        )
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(StudioSurfaceHigh.copy(alpha = 0.55f))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            PressureMode.entries.forEach { mode ->
                val active = settings.pressureMode == mode
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .clickable { onSettingsChange { it.copy(pressureMode = mode) } }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("pressure_${mode.name.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = mode.label,
                        color = if (active) Color(0xFF141416) else StudioTextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }

    ToggleRow(
        label = stringResource(R.string.label_quick_bar),
        checked = showQuickBar,
        tag = "switch_quick_brush_bar",
        onCheckedChange = { onToggleQuickBar() },
    )
}

@Composable
private fun PaintTabContent(
    settings: BrushSettings,
    onSettingsChange: ((BrushSettings) -> BrushSettings) -> Unit,
) {
    CompactSlider(
        label = stringResource(R.string.label_wet_edge),
        valueText = "${(settings.wetEdge * 100).roundToInt()}%",
        value = settings.wetEdge,
        valueRange = 0f..1f,
        tag = "slider_wet_edge",
        onValueChange = { v -> onSettingsChange { it.copy(wetEdge = v) } },
    )
    CompactSlider(
        label = stringResource(R.string.label_impasto),
        valueText = "${(settings.impasto * 100).roundToInt()}%",
        value = settings.impasto,
        valueRange = 0f..1f,
        tag = "slider_impasto",
        onValueChange = { v -> onSettingsChange { it.copy(impasto = v) } },
    )

    HorizontalDivider(thickness = 1.dp, color = StudioBorder.copy(alpha = 0.5f))

    ToggleRow(
        label = stringResource(R.string.wet_mix),
        checked = settings.wetMixEnabled,
        tag = "switch_wet_mix",
        onCheckedChange = { enabled ->
            onSettingsChange {
                it.copy(
                    wetMixEnabled = enabled,
                    wetMixStrength = if (enabled && it.wetMixStrength < 0.05f) 0.55f else it.wetMixStrength,
                )
            }
        },
    )
    AnimatedVisibility(
        visible = settings.wetMixEnabled,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            CompactSlider(
                label = stringResource(R.string.label_mix),
                valueText = "${(settings.wetMixStrength * 100).roundToInt()}%",
                value = settings.wetMixStrength,
                valueRange = 0.05f..1f,
                tag = "slider_wet_mix",
                onValueChange = { v -> onSettingsChange { it.copy(wetMixStrength = v) } },
            )
            CompactSlider(
                label = stringResource(R.string.label_viscosity),
                valueText = "${(settings.wetViscosity * 100).roundToInt()}%",
                value = settings.wetViscosity,
                valueRange = 0f..1f,
                tag = "slider_wet_viscosity",
                onValueChange = { v -> onSettingsChange { it.copy(wetViscosity = v) } },
            )
            CompactSlider(
                label = stringResource(R.string.label_diffusion),
                valueText = "${(settings.pigmentDiffusion * 100).roundToInt()}%",
                value = settings.pigmentDiffusion,
                valueRange = 0f..1f,
                tag = "slider_pigment_diffusion",
                onValueChange = { v -> onSettingsChange { it.copy(pigmentDiffusion = v) } },
            )
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = StudioTextMuted,
            fontSize = 12.sp,
        )
        ChromaSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            tag = tag,
        )
    }
}

@Composable
internal fun CompactSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    tag: String,
    onValueChange: (Float) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, color = StudioTextMuted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            Text(text = valueText, color = StudioText, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(tag),
            colors = SliderDefaults.colors(
                thumbColor = StudioText,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = StudioSliderTrack,
            ),
        )
    }
}

@Composable
internal fun ChromaSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        thumbContent = {
            Icon(
                imageVector = if (checked) StudioIcons.Check else StudioIcons.Close,
                contentDescription = null,
                modifier = Modifier.size(SwitchDefaults.IconSize),
            )
        },
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color(0xFF141416),
            checkedTrackColor = MaterialTheme.colorScheme.primary,
            checkedBorderColor = Color.Transparent,
            checkedIconColor = MaterialTheme.colorScheme.primary,
            uncheckedThumbColor = Color(0xFFC8C8D4),
            uncheckedTrackColor = Color(0xFF202026),
            uncheckedBorderColor = Color(0xFF5A5A68),
            uncheckedIconColor = Color(0xFF141416),
        ),
        modifier = modifier.testTag(tag),
    )
}
