package com.example.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import com.example.ui.theme.StudioIcons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
 * Shared native Material 3 AlertDialog modal shell.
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

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurfaceSolid,
        iconContentColor = accentColor,
        titleContentColor = StudioText,
        textContentColor = StudioTextMuted,
        icon = icon?.let { vec ->
            {
                Icon(
                    imageVector = vec,
                    contentDescription = null,
                )
            }
        },
        title = {
            Text(text = title)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = onAccentColor,
                ),
                modifier = Modifier.testTag(confirmTag),
            ) {
                Text(text = confirmLabel)
            }
        },
        dismissButton = dismissLabel?.let { label ->
            {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag(dismissTag),
                ) {
                    Text(text = label, color = StudioText)
                }
            }
        },
    )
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
    onImport: (() -> Unit)? = null,
) {
    var name by remember { mutableStateOf("Untitled") }
    var widthText by remember { mutableStateOf("1080") }
    var heightText by remember { mutableStateOf("1440") }

    val parsedW = widthText.toIntOrNull()?.coerceIn(128, 4096) ?: 1080
    val parsedH = heightText.toIntOrNull()?.coerceIn(128, 4096) ?: 1440

    ChromaDialog(
        title = stringResource(R.string.action_new_canvas),
        icon = StudioIcons.AddBox,
        onDismiss = onDismiss,
        confirmLabel = stringResource(R.string.action_create),
        confirmTag = "confirm_create_artwork",
        onConfirm = { onCreate(name.trim().ifEmpty { "Untitled" }, parsedW, parsedH, true) },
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

            if (onImport != null) {
                OutlinedButton(
                    onClick = onImport,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_import_image"),
                    border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StudioText),
                ) {
                    Icon(
                        imageVector = StudioIcons.AddPhotoAlternate,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(text = stringResource(R.string.action_import))
                }
            }
        }
    }
}

@Composable
fun ShortcutsDialog(onDismiss: () -> Unit) {
    val entries = listOf(
        "B" to "Brush",
        "E" to "Eraser",
        "I" to "Eyedropper",
        "H / Space" to "Pan / Pinch / Rotate",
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
        icon = StudioIcons.Keyboard,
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
