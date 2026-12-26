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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.BrushPreset
import com.example.model.BrushSettings
import com.example.model.BuiltInPresets
import com.example.model.PressureMode
import com.example.model.TipShape
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceHigh
import com.example.ui.theme.StudioText
import com.example.ui.theme.StudioTextMuted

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

    val builtIn = if (isEraser) BuiltInPresets.eraserPresets else BuiltInPresets.brushPresets
    val saved = customPresets.filter { it.isEraser == isEraser }
    val allPresets = builtIn + saved
    val isCustomModified = activePresetId == "custom"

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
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
                            imageVector = Icons.Rounded.Add,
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
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = StudioTextMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // 1. Presets (clearly separated from customization controls below)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionLabel(text = stringResource(R.string.label_presets))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    allPresets.forEach { preset ->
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
                            )
                            if (!preset.isBuiltIn) {
                                Spacer(Modifier.width(2.dp))
                                IconButton(
                                    onClick = { onDeletePreset(preset.id) },
                                    modifier = Modifier.testTag("delete_preset_${preset.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete preset",
                                        tint = contentColor,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(
                thickness = 1.dp,
                color = StudioBorder.copy(alpha = 0.7f),
            )

            // 2. Tip & Shape
            SectionCard(title = stringResource(R.string.section_tip)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioSurface)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TipShape.entries.forEach { tip ->
                        val selected = settings.tipShape == tip
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                )
                                .clickable {
                                    onSettingsChange { it.copy(tipShape = tip) }
                                }
                                .padding(vertical = 6.dp)
                                .testTag("tip_${tip.name.lowercase()}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tip.label,
                                color = if (selected) Color(0xFF141416) else StudioTextMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                CompactSlider(
                    label = stringResource(R.string.label_hardness),
                    valueText = "${(settings.hardness * 100).toInt()}%",
                    value = settings.hardness,
                    valueRange = 0f..1f,
                    tag = "slider_brush_hardness",
                    onValueChange = { v -> onSettingsChange { it.copy(hardness = v) } },
                )

                ToggleRow(
                    label = stringResource(R.string.label_follow_direction),
                    checked = settings.followDirection,
                    tag = "switch_follow_direction",
                    onCheckedChange = { enabled ->
                        onSettingsChange { it.copy(followDirection = enabled) }
                    },
                )
            }

            // 3. Stroke Geometry
            SectionCard(title = stringResource(R.string.section_stroke)) {
                CompactSlider(
                    label = stringResource(R.string.label_size),
                    valueText = "${settings.size.toInt()} px",
                    value = settings.size,
                    valueRange = 2f..220f,
                    tag = "slider_brush_size",
                    onValueChange = { v -> onSettingsChange { it.copy(size = v) } },
                )
                CompactSlider(
                    label = stringResource(R.string.label_opacity),
                    valueText = "${(settings.opacity * 100).toInt()}%",
                    value = settings.opacity,
                    valueRange = 0.05f..1f,
                    tag = "slider_brush_opacity",
                    onValueChange = { v -> onSettingsChange { it.copy(opacity = v) } },
                )
                CompactSlider(
                    label = stringResource(R.string.label_flow),
                    valueText = "${(settings.flow * 100).toInt()}%",
                    value = settings.flow,
                    valueRange = 0.05f..1f,
                    tag = "slider_brush_flow",
                    onValueChange = { v -> onSettingsChange { it.copy(flow = v) } },
                )
                CompactSlider(
                    label = stringResource(R.string.label_spacing),
                    valueText = "${(settings.spacing * 100).toInt()}%",
                    value = settings.spacing,
                    valueRange = 0.01f..0.15f,
                    tag = "slider_brush_spacing",
                    onValueChange = { v -> onSettingsChange { it.copy(spacing = v) } },
                )
            }

            // 4. Dynamics & Jitter
            SectionCard(title = stringResource(R.string.section_dynamics)) {
                CompactSlider(
                    label = stringResource(R.string.label_scatter),
                    valueText = "${(settings.scatter * 100).toInt()}%",
                    value = settings.scatter,
                    valueRange = 0f..1f,
                    tag = "slider_brush_scatter",
                    onValueChange = { v -> onSettingsChange { it.copy(scatter = v) } },
                )
                CompactSlider(
                    label = stringResource(R.string.label_size_jitter),
                    valueText = "${(settings.sizeJitter * 100).toInt()}%",
                    value = settings.sizeJitter,
                    valueRange = 0f..1f,
                    tag = "slider_size_jitter",
                    onValueChange = { v -> onSettingsChange { it.copy(sizeJitter = v) } },
                )
                CompactSlider(
                    label = stringResource(R.string.label_angle_jitter),
                    valueText = "${(settings.angleJitter * 100).toInt()}%",
                    value = settings.angleJitter,
                    valueRange = 0f..1f,
                    tag = "slider_angle_jitter",
                    onValueChange = { v -> onSettingsChange { it.copy(angleJitter = v) } },
                )
            }

            // 5. Wet Paint (Brush only): Mix, Viscosity & Pigment Diffusion
            if (!isEraser) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StudioSurfaceHigh.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, StudioBorder.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SectionLabel(text = stringResource(R.string.wet_mix))
                            ChromaSwitch(
                                checked = settings.wetMixEnabled,
                                onCheckedChange = { enabled ->
                                    onSettingsChange {
                                        it.copy(
                                            wetMixEnabled = enabled,
                                            wetMixStrength = if (enabled && it.wetMixStrength < 0.05f) 0.55f else it.wetMixStrength,
                                        )
                                    }
                                },
                                tag = "switch_wet_mix",
                            )
                        }
                        AnimatedVisibility(
                            visible = settings.wetMixEnabled,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                CompactSlider(
                                    label = stringResource(R.string.label_mix),
                                    valueText = "${(settings.wetMixStrength * 100).toInt()}%",
                                    value = settings.wetMixStrength,
                                    valueRange = 0.05f..1f,
                                    tag = "slider_wet_mix",
                                    onValueChange = { v -> onSettingsChange { it.copy(wetMixStrength = v) } },
                                )
                                CompactSlider(
                                    label = stringResource(R.string.label_viscosity),
                                    valueText = "${(settings.wetViscosity * 100).toInt()}%",
                                    value = settings.wetViscosity,
                                    valueRange = 0f..1f,
                                    tag = "slider_wet_viscosity",
                                    onValueChange = { v -> onSettingsChange { it.copy(wetViscosity = v) } },
                                )
                                CompactSlider(
                                    label = stringResource(R.string.label_diffusion),
                                    valueText = "${(settings.pigmentDiffusion * 100).toInt()}%",
                                    value = settings.pigmentDiffusion,
                                    valueRange = 0f..1f,
                                    tag = "slider_pigment_diffusion",
                                    onValueChange = { v -> onSettingsChange { it.copy(pigmentDiffusion = v) } },
                                )
                            }
                        }
                    }
                }
            }

            // 6. Input & Quick Bar
            SectionCard(title = stringResource(R.string.section_input)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                            text = "${(settings.stabilization * 100).toInt()}%",
                            color = StudioText,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(StudioSurface)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf("Off" to 0f, "Low" to 0.2f, "Med" to 0.55f, "High" to 0.85f).forEach { (label, level) ->
                            val active = kotlin.math.abs(settings.stabilization - level) < 0.08f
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
                }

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
                            .background(StudioSurface)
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
        }
    }

    if (showSaveDialog) {
        ChromaDialog(
            title = stringResource(R.string.label_presets),
            icon = Icons.Rounded.Brush,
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
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        color = StudioTextMuted,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
    )
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = StudioSurfaceHigh.copy(alpha = 0.45f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioBorder.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SectionLabel(text = title)
            content()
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

/**
 * Standard native Material 3 Slider for brush, eraser, and layer controls.
 */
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
                inactiveTrackColor = StudioSurfaceHigh,
            ),
        )
    }
}

/**
 * High-contrast dark-theme toggle switch with crisp on/off icons inside the thumb.
 */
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
                imageVector = if (checked) Icons.Rounded.Check else Icons.Rounded.Close,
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
