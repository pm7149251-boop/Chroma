package com.example.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.BuiltInPresets
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioDanger
import com.example.ui.theme.StudioDesk
import com.example.ui.theme.StudioSurfaceHigh
import com.example.ui.theme.StudioSurfaceSolid
import com.example.ui.theme.StudioText
import com.example.ui.theme.StudioTextMuted

/**
 * Shared Material 3 Expressive (Android 17 style) modal dialog with rounded 28.dp container,
 * optional icon badge, and full-height pill Cancel / Confirm button layout.
 */
@Composable
internal fun ChromaDialog(
    title: String,
    onDismiss: () -> Unit,
    confirmLabel: String,
    onConfirm: () -> Unit,
    confirmTag: String = "dialog_confirm",
    dismissLabel: String? = stringResource(R.string.action_cancel),
    dismissTag: String = "dialog_cancel",
    icon: ImageVector? = null,
    destructive: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val accentColor = if (destructive) StudioDanger else MaterialTheme.colorScheme.primary
    val onAccentColor = if (destructive) StudioText else StudioDesk
    val pillShape = RoundedCornerShape(percent = 50)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 400.dp)
                .border(1.dp, StudioBorder, RoundedCornerShape(28.dp)),
            shape = RoundedCornerShape(28.dp),
            color = StudioSurfaceSolid,
            tonalElevation = 6.dp,
            shadowElevation = 16.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 22.dp),
            ) {
                if (icon != null) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                }

                Text(
                    text = title,
                    color = StudioText,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(Modifier.height(16.dp))

                content()

                Spacer(Modifier.height(22.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (dismissLabel != null) {
                        Button(
                            onClick = onDismiss,
                            shape = pillShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioSurfaceHigh,
                                contentColor = StudioText,
                            ),
                            border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag(dismissTag),
                        ) {
                            Text(
                                text = dismissLabel,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }

                    Button(
                        onClick = onConfirm,
                        shape = pillShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = onAccentColor,
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag(confirmTag),
                    ) {
                        Text(
                            text = confirmLabel,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun chromaTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = StudioText,
    unfocusedTextColor = StudioText,
    focusedContainerColor = StudioSurfaceHigh,
    unfocusedContainerColor = StudioSurfaceHigh,
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = StudioBorder,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = StudioTextMuted,
    cursorColor = MaterialTheme.colorScheme.primary,
)

@Composable
fun NewArtworkDialog(
    onCreate: (name: String, width: Int, height: Int, bgTransparent: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("Untitled") }
    var widthText by remember { mutableStateOf("1080") }
    var heightText by remember { mutableStateOf("1440") }
    var bgTransparent by remember { mutableStateOf(false) }

    val parsedW = widthText.toIntOrNull()?.coerceIn(128, 4096) ?: 1080
    val parsedH = heightText.toIntOrNull()?.coerceIn(128, 4096) ?: 1440

    ChromaDialog(
        title = stringResource(R.string.action_new_canvas),
        icon = Icons.Rounded.AddBox,
        onDismiss = onDismiss,
        confirmLabel = stringResource(R.string.action_create),
        confirmTag = "confirm_create_artwork",
        onConfirm = { onCreate(name.trim().ifEmpty { "Untitled" }, parsedW, parsedH, bgTransparent) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = chromaTextFieldColors(),
                label = { Text(stringResource(R.string.label_name), fontSize = 12.sp) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_artwork_name_input"),
            )

            // Preset size chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BuiltInPresets.canvasSizes.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pair.forEach { preset ->
                            val active = parsedW == preset.width && parsedH == preset.height
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (active) MaterialTheme.colorScheme.primary else StudioSurfaceHigh)
                                    .border(
                                        width = 1.dp,
                                        color = if (active) Color.Transparent else StudioBorder,
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    .clickable {
                                        widthText = preset.width.toString()
                                        heightText = preset.height.toString()
                                    }
                                    .padding(vertical = 10.dp)
                                    .testTag("canvas_size_${preset.width}x${preset.height}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = preset.label,
                                    color = if (active) StudioDesk else StudioText,
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                        }
                    }
                }
            }

            // Custom W / H inputs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = widthText,
                    onValueChange = { v -> if (v.length <= 4) widthText = v.filter { it.isDigit() } },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = chromaTextFieldColors(),
                    label = { Text(stringResource(R.string.label_width), fontSize = 11.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("new_artwork_width_input"),
                )
                OutlinedTextField(
                    value = heightText,
                    onValueChange = { v -> if (v.length <= 4) heightText = v.filter { it.isDigit() } },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = chromaTextFieldColors(),
                    label = { Text(stringResource(R.string.label_height), fontSize = 11.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("new_artwork_height_input"),
                )
            }

            // Background segmented pill toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.label_background),
                    color = StudioTextMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
                Row(
                    modifier = Modifier
                        .background(StudioSurfaceHigh, RoundedCornerShape(percent = 50))
                        .border(1.dp, StudioBorder, RoundedCornerShape(percent = 50))
                        .padding(3.dp),
                ) {
                    BgChip(
                        label = stringResource(R.string.label_bg_white),
                        selected = !bgTransparent,
                        tag = "bg_white",
                        onClick = { bgTransparent = false },
                    )
                    BgChip(
                        label = stringResource(R.string.label_bg_transparent),
                        selected = bgTransparent,
                        tag = "bg_transparent",
                        onClick = { bgTransparent = true },
                    )
                }
            }
        }
    }
}

@Composable
private fun BgChip(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    val pill = RoundedCornerShape(percent = 50)
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(pill)
            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) StudioDesk else StudioTextMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun ShortcutsDialog(onDismiss: () -> Unit) {
    val entries = listOf(
        "B" to "Brush",
        "E" to "Eraser",
        "I" to "Eyedropper",
        "H / Space" to "Pan / Pinch Zoom",
        "[ / ]" to "Size − / +",
        "+ / − / 0" to "Zoom / Fit",
        "Ctrl+Z" to "Undo",
        "Ctrl+Shift+Z" to "Redo",
        "C / P / L" to "Color / Brush / Layers",
        "Ctrl+E" to "Export PNG",
        "2-tap / 3-tap" to "Undo / Redo",
    )

    ChromaDialog(
        title = stringResource(R.string.action_shortcuts),
        icon = Icons.Rounded.Keyboard,
        onDismiss = onDismiss,
        dismissLabel = null,
        confirmLabel = stringResource(R.string.action_done),
        confirmTag = "shortcuts_done",
        onConfirm = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            entries.forEach { (key, label) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = label, color = StudioTextMuted, fontSize = 13.sp)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(StudioSurfaceHigh)
                            .border(1.dp, StudioBorder, RoundedCornerShape(8.dp))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = key,
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }
        }
    }
}
