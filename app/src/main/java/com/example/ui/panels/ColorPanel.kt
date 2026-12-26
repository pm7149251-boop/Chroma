package com.example.ui.panels

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.engine.NativeEngine
import com.example.model.ColorFormat
import com.example.model.ColorPalette
import com.example.model.OklabColor
import com.example.model.OklchColor
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceHigh
import com.example.ui.theme.StudioText
import com.example.ui.theme.StudioTextMuted

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ColorPanel(
    format: ColorFormat,
    oklch: OklchColor,
    oklab: OklabColor,
    colorArgb: Int,
    recentColors: List<Int>,
    palettes: List<ColorPalette>,
    activePalette: ColorPalette,
    showQuickBar: Boolean,
    onToggleQuickBar: () -> Unit,
    onFormatChange: (ColorFormat) -> Unit,
    onOklchChange: (Float, Float, Float) -> Unit,
    onOklabChange: (Float, Float, Float) -> Unit,
    onSwatchSelect: (Int) -> Unit,
    onSelectPalette: (String) -> Unit,
    onCreatePalette: (String) -> Unit,
    onDeleteActivePalette: () -> Unit,
    onAddCurrentColorToPalette: () -> Unit,
    onRemoveColorFromPalette: (Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showNewPaletteDialog by remember { mutableStateOf(false) }
    var newPaletteName by remember { mutableStateOf("") }
    var showHexDialog by remember { mutableStateOf(false) }
    var hexInput by remember { mutableStateOf("") }

    // Android 17 (API 37+) native system EyeDropper support
    val systemDropperLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val picked = result.data?.getIntExtra(Intent.EXTRA_COLOR, colorArgb) ?: return@rememberLauncherForActivityResult
            onSwatchSelect(picked)
        }
    }

    val canUseSystemDropper = remember(context) {
        if (Build.VERSION.SDK_INT >= 37) {
            val intent = Intent(Intent.ACTION_OPEN_EYE_DROPPER)
            intent.resolveActivity(context.packageManager) != null
        } else false
    }

    val hexText = remember(colorArgb) {
        String.format("#%06X", colorArgb and 0xFFFFFF)
    }

    val maxCForCurrentLH = remember(oklch.l, oklch.h) {
        OklabMath.maxChromaInSrgb(oklch.l, oklch.h)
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            // Header: OKLCH / OKLab + Swatch + Editable Hex + Native Android 17 Dropper + Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .background(StudioSurfaceHigh, RoundedCornerShape(10.dp))
                        .padding(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FormatChip(
                        label = stringResource(R.string.color_oklch),
                        selected = format == ColorFormat.OKLCH,
                        tag = "color_format_oklch",
                        onClick = { onFormatChange(ColorFormat.OKLCH) },
                    )
                    FormatChip(
                        label = stringResource(R.string.color_oklab),
                        selected = format == ColorFormat.OKLAB,
                        tag = "color_format_oklab",
                        onClick = { onFormatChange(ColorFormat.OKLAB) },
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (canUseSystemDropper) {
                        IconButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= 37) {
                                    systemDropperLauncher.launch(Intent(Intent.ACTION_OPEN_EYE_DROPPER))
                                }
                            },
                            modifier = Modifier.testTag("native_system_dropper"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Colorize,
                                contentDescription = stringResource(R.string.tool_system_dropper),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                hexInput = hexText
                                showHexDialog = true
                            }
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                            .testTag("color_hex_button"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(Color(colorArgb))
                                .border(1.dp, StudioBorder, CircleShape),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = hexText,
                            color = StudioText,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("close_color_panel"),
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

            // Real interactive 2D perceptual color plane (OKLCH L×C slice OR OKLab a×b slice)
            if (format == ColorFormat.OKLCH) {
                OklchPlanePicker(
                    l = oklch.l,
                    c = oklch.c,
                    h = oklch.h,
                    previewArgb = colorArgb,
                    onPickLC = { newL, newC -> onOklchChange(newL, newC, oklch.h) },
                )

                val lColors = remember(oklch.c, oklch.h) {
                    OklabMath.getOklchGradient(0, oklch.l, oklch.c, oklch.h, 33).map { Color(it) }
                }
                val cColors = remember(oklch.l, oklch.h) {
                    OklabMath.getOklchGradient(1, oklch.l, oklch.c, oklch.h, 33).map { Color(it) }
                }
                val hColors = remember(oklch.l, oklch.c) {
                    OklabMath.getOklchGradient(2, oklch.l, oklch.c, oklch.h, 33).map { Color(it) }
                }
                val cFraction = if (maxCForCurrentLH > 0.0005f) {
                    (oklch.c / maxCForCurrentLH).coerceIn(0f, 1f)
                } else 0f

                ExpressiveGradientSlider(
                    label = "L",
                    valueText = String.format("%.2f", oklch.l),
                    fraction = oklch.l,
                    colors = lColors,
                    tag = "slider_oklch_l",
                    onFractionChange = { onOklchChange(it, oklch.c, oklch.h) },
                )
                ExpressiveGradientSlider(
                    label = "C",
                    valueText = String.format("%.3f", oklch.c),
                    fraction = cFraction,
                    colors = cColors,
                    tag = "slider_oklch_c",
                    onFractionChange = {
                        onOklchChange(oklch.l, it * maxCForCurrentLH, oklch.h)
                    },
                )
                ExpressiveGradientSlider(
                    label = "H",
                    valueText = String.format("%.0f°", oklch.h),
                    fraction = (oklch.h / 360f).coerceIn(0f, 1f),
                    colors = hColors,
                    tag = "slider_oklch_h",
                    onFractionChange = { onOklchChange(oklch.l, oklch.c, it * 360f) },
                )
            } else {
                OklabPlanePicker(
                    l = oklab.l,
                    a = oklab.a,
                    b = oklab.b,
                    previewArgb = colorArgb,
                    onPickAB = { newA, newB -> onOklabChange(oklab.l, newA, newB) },
                )

                val aBounds = remember(oklab.l, oklab.b) {
                    OklabMath.oklabAxisBounds(oklab.l, oklab.b, 1)
                }
                val bBounds = remember(oklab.l, oklab.a) {
                    OklabMath.oklabAxisBounds(oklab.l, oklab.a, 2)
                }
                val aSpan = aBounds[1] - aBounds[0]
                val bSpan = bBounds[1] - bBounds[0]
                val aFraction = if (aSpan > 0.0005f) {
                    ((oklab.a - aBounds[0]) / aSpan).coerceIn(0f, 1f)
                } else 0.5f
                val bFraction = if (bSpan > 0.0005f) {
                    ((oklab.b - bBounds[0]) / bSpan).coerceIn(0f, 1f)
                } else 0.5f

                val lColors = remember(oklab.a, oklab.b) {
                    OklabMath.getOklabGradient(0, oklab.l, oklab.a, oklab.b, 33).map { Color(it) }
                }
                val aColors = remember(oklab.l, oklab.b) {
                    OklabMath.getOklabGradient(1, oklab.l, oklab.a, oklab.b, 33).map { Color(it) }
                }
                val bColors = remember(oklab.l, oklab.a) {
                    OklabMath.getOklabGradient(2, oklab.l, oklab.a, oklab.b, 33).map { Color(it) }
                }

                ExpressiveGradientSlider(
                    label = "L",
                    valueText = String.format("%.2f", oklab.l),
                    fraction = oklab.l,
                    colors = lColors,
                    tag = "slider_oklab_l",
                    onFractionChange = { onOklabChange(it, oklab.a, oklab.b) },
                )
                ExpressiveGradientSlider(
                    label = "a",
                    valueText = String.format("%+.3f", oklab.a),
                    fraction = aFraction,
                    colors = aColors,
                    tag = "slider_oklab_a",
                    onFractionChange = {
                        onOklabChange(oklab.l, aBounds[0] + it * aSpan, oklab.b)
                    },
                )
                ExpressiveGradientSlider(
                    label = "b",
                    valueText = String.format("%+.3f", oklab.b),
                    fraction = bFraction,
                    colors = bColors,
                    tag = "slider_oklab_b",
                    onFractionChange = {
                        onOklabChange(oklab.l, oklab.a, bBounds[0] + it * bSpan)
                    },
                )
            }

            // Recent colors strip (Android 17 Wallpaper & Styles vertical pill swatches)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(0.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                recentColors.take(8).forEachIndexed { idx, argb ->
                    VerticalPillSwatch(
                        argb = argb,
                        selected = argb == colorArgb,
                        tag = "swatch_$idx",
                        onClick = { onSwatchSelect(argb) },
                    )
                }
            }

            // Color Palettes section
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        palettes.forEach { pal ->
                            val selected = pal.id == activePalette.id
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) MaterialTheme.colorScheme.primary else StudioSurfaceHigh)
                                    .clickable { onSelectPalette(pal.id) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                                    .testTag("palette_${pal.id}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = pal.name,
                                    color = if (selected) Color(0xFF141416) else StudioTextMuted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!activePalette.isBuiltIn) {
                            IconButton(
                                onClick = onDeleteActivePalette,
                                modifier = Modifier.testTag("delete_palette_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete palette",
                                    tint = StudioTextMuted,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                newPaletteName = ""
                                showNewPaletteDialog = true
                            },
                            modifier = Modifier.testTag("new_palette_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.label_new_palette),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                // Active palette swatch grid (6 columns) — thicker pills with tighter spacing
                val items = activePalette.colors
                val cols = 6
                val rows = (items.size + 1 + cols - 1) / cols
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (r in 0 until rows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            for (c in 0 until cols) {
                                val index = r * cols + c
                                if (index < items.size) {
                                    val argb = items[index]
                                    val selected = argb == colorArgb
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(argb))
                                            .border(
                                                width = if (selected) 2.dp else 1.dp,
                                                color = if (selected) StudioText else StudioBorder.copy(alpha = 0.7f),
                                                shape = RoundedCornerShape(10.dp),
                                            )
                                            .combinedClickable(
                                                onClick = { onSwatchSelect(argb) },
                                                onLongClick = {
                                                    if (!activePalette.isBuiltIn) {
                                                        onRemoveColorFromPalette(argb)
                                                    }
                                                },
                                            )
                                            .testTag("pal_swatch_$index"),
                                    )
                                } else if (index == items.size) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(StudioSurfaceHigh)
                                            .border(1.dp, StudioBorder, RoundedCornerShape(10.dp))
                                            .clickable { onAddCurrentColorToPalette() }
                                            .testTag("add_color_to_palette"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Add color",
                                            tint = StudioText,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // Quick palette bar toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.label_quick_bar),
                    color = StudioTextMuted,
                    fontSize = 12.sp,
                )
                ChromaSwitch(
                    checked = showQuickBar,
                    onCheckedChange = { onToggleQuickBar() },
                    tag = "switch_quick_palette_bar",
                )
            }
        }
    }

    if (showNewPaletteDialog) {
        ChromaDialog(
            title = stringResource(R.string.label_new_palette),
            icon = Icons.Rounded.Palette,
            onDismiss = { showNewPaletteDialog = false },
            confirmLabel = stringResource(R.string.action_create),
            confirmTag = "confirm_new_palette",
            onConfirm = {
                onCreatePalette(newPaletteName)
                showNewPaletteDialog = false
            },
        ) {
            OutlinedTextField(
                value = newPaletteName,
                onValueChange = { newPaletteName = it },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = chromaTextFieldColors(),
                placeholder = { Text(stringResource(R.string.label_name), color = StudioTextMuted) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("palette_name_input"),
            )
        }
    }

    if (showHexDialog) {
        val parsedPreview = remember(hexInput) { OklabMath.parseHexColor(hexInput) }
        ChromaDialog(
            title = stringResource(R.string.label_hex),
            icon = Icons.Rounded.Tag,
            onDismiss = { showHexDialog = false },
            confirmLabel = stringResource(R.string.action_save),
            confirmTag = "confirm_hex_color",
            onConfirm = {
                parsedPreview?.let(onSwatchSelect)
                showHexDialog = false
            },
        ) {
            OutlinedTextField(
                value = hexInput,
                onValueChange = { hexInput = it.take(7) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = chromaTextFieldColors(),
                placeholder = { Text("#RRGGBB", color = StudioTextMuted) },
                trailingIcon = {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(parsedPreview ?: colorArgb))
                            .border(1.dp, StudioBorder, CircleShape),
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hex_color_input"),
            )
        }
    }
}

/**
 * Interactive 2D OKLCH Chroma (X) × Lightness (Y) plane at the current Hue angle,
 * showing the exact curved sRGB gamut boundary silhouette.
 */
@Composable
private fun OklchPlanePicker(
    l: Float,
    c: Float,
    h: Float,
    previewArgb: Int,
    onPickLC: (Float, Float) -> Unit,
) {
    val latestPick by rememberUpdatedState(onPickLC)
    val planeW = 192
    val planeH = 120

    val bitmap = remember((h * 2f).toInt()) {
        val bmp = Bitmap.createBitmap(planeW, planeH, Bitmap.Config.ARGB_8888)
        NativeEngine.fillOklchPlaneBitmap(bmp, h, true)
        bmp.asImageBitmap()
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(132.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, StudioBorder, RoundedCornerShape(14.dp))
            .testTag("oklch_plane")
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val newC = (offset.x / size.width.toFloat()).coerceIn(0f, 1f) * OklabMath.MAX_CHROMA
                    val newL = (1f - offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                    latestPick(newL, newC)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val newC = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f) * OklabMath.MAX_CHROMA
                    val newL = (1f - change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                    latestPick(newL, newC)
                }
            },
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawImage(
                image = bitmap,
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(size.width.toInt(), size.height.toInt()),
            )
            val cx = (c / OklabMath.MAX_CHROMA).coerceIn(0f, 1f) * size.width
            val cy = (1f - l.coerceIn(0f, 1f)) * size.height
            drawCircle(color = Color(previewArgb), radius = 8.dp.toPx(), center = Offset(cx, cy))
            drawCircle(color = Color.Black.copy(alpha = 0.72f), radius = 9.5.dp.toPx(), center = Offset(cx, cy), style = Stroke(width = 3.dp.toPx()))
            drawCircle(color = Color.White, radius = 9.5.dp.toPx(), center = Offset(cx, cy), style = Stroke(width = 1.8.dp.toPx()))
        }
    }
}

/**
 * Interactive 2D OKLab a (X: green↔magenta) × b (Y: yellow↔blue) slice at the current Lightness L,
 * showing the exact sRGB gamut cross-section polygon for that lightness.
 */
@Composable
private fun OklabPlanePicker(
    l: Float,
    a: Float,
    b: Float,
    previewArgb: Int,
    onPickAB: (Float, Float) -> Unit,
) {
    val latestPick by rememberUpdatedState(onPickAB)
    val planeW = 192
    val planeH = 120

    val bitmap = remember((l * 100f).toInt()) {
        val bmp = Bitmap.createBitmap(planeW, planeH, Bitmap.Config.ARGB_8888)
        NativeEngine.fillOklabPlaneBitmap(bmp, l, true)
        bmp.asImageBitmap()
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(132.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, StudioBorder, RoundedCornerShape(14.dp))
            .testTag("oklab_plane")
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val newA = -OklabMath.MAX_AB + (offset.x / size.width.toFloat()).coerceIn(0f, 1f) * (OklabMath.MAX_AB * 2f)
                    val newB = OklabMath.MAX_AB - (offset.y / size.height.toFloat()).coerceIn(0f, 1f) * (OklabMath.MAX_AB * 2f)
                    latestPick(newA, newB)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val newA = -OklabMath.MAX_AB + (change.position.x / size.width.toFloat()).coerceIn(0f, 1f) * (OklabMath.MAX_AB * 2f)
                    val newB = OklabMath.MAX_AB - (change.position.y / size.height.toFloat()).coerceIn(0f, 1f) * (OklabMath.MAX_AB * 2f)
                    latestPick(newA, newB)
                }
            },
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawImage(
                image = bitmap,
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(size.width.toInt(), size.height.toInt()),
            )
            // Subtle crosshair through neutral gray (a=0, b=0)
            drawLine(Color.White.copy(alpha = 0.25f), Offset(size.width * 0.5f, 0f), Offset(size.width * 0.5f, size.height), strokeWidth = 1.dp.toPx())
            drawLine(Color.White.copy(alpha = 0.25f), Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), strokeWidth = 1.dp.toPx())

            val cx = ((a + OklabMath.MAX_AB) / (OklabMath.MAX_AB * 2f)).coerceIn(0f, 1f) * size.width
            val cy = ((OklabMath.MAX_AB - b) / (OklabMath.MAX_AB * 2f)).coerceIn(0f, 1f) * size.height
            drawCircle(color = Color(previewArgb), radius = 8.dp.toPx(), center = Offset(cx, cy))
            drawCircle(color = Color.Black.copy(alpha = 0.72f), radius = 9.5.dp.toPx(), center = Offset(cx, cy), style = Stroke(width = 3.dp.toPx()))
            drawCircle(color = Color.White, radius = 9.5.dp.toPx(), center = Offset(cx, cy), style = Stroke(width = 1.8.dp.toPx()))
        }
    }
}

@Composable
private fun FormatChip(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF141416) else StudioTextMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/**
 * Material 3 Expressive-style color channel slider:
 * Thick split-pill gradient track with matching per-corner outer/inner radii and no crossable limit line.
 * Tracks dynamically adapt their bounds and colors to the exact reachable sRGB gamut.
 */
@Composable
private fun ExpressiveGradientSlider(
    label: String,
    valueText: String,
    fraction: Float,
    colors: List<Color>,
    tag: String,
    onFractionChange: (Float) -> Unit,
) {
    var dragging by remember { mutableStateOf(false) }
    val latestOnChange by rememberUpdatedState(onFractionChange)

    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, color = StudioTextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Text(
                text = valueText,
                color = StudioText,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .testTag(tag)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val pad = 6.dp.toPx()
                        val w = (size.width - pad * 2f).coerceAtLeast(1f)
                        latestOnChange(((offset.x - pad) / w).coerceIn(0f, 1f))
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val pad = 6.dp.toPx()
                            val w = (size.width - pad * 2f).coerceAtLeast(1f)
                            latestOnChange(((change.position.x - pad) / w).coerceIn(0f, 1f))
                        },
                    )
                }
                .drawWithCache {
                    val trackH = 18.dp.toPx()
                    val trackTop = (size.height - trackH) * 0.5f
                    val outerCorner = CornerRadius(trackH * 0.5f, trackH * 0.5f)
                    val innerCorner = CornerRadius(3.5.dp.toPx(), 3.5.dp.toPx())
                    val hPad = 6.dp.toPx()
                    val usableW = (size.width - hPad * 2f).coerceAtLeast(1f)
                    val handleW = if (dragging) 3.dp.toPx() else 4.5.dp.toPx()
                    val handleH = if (dragging) 30.dp.toPx() else 26.dp.toPx()
                    val gap = 4.5.dp.toPx()
                    val strokePx = 1.dp.toPx()
                    val borderCol = StudioBorder.copy(alpha = 0.85f)
                    val gradient = Brush.horizontalGradient(colors, startX = hPad, endX = hPad + usableW)
                    val leftPath = Path()
                    val rightPath = Path()

                    onDrawBehind {
                        val thumbX = hPad + fraction.coerceIn(0f, 1f) * usableW
                        val leftEnd = (thumbX - handleW * 0.5f - gap).coerceAtLeast(hPad)
                        val rightStart = (thumbX + handleW * 0.5f + gap).coerceAtMost(hPad + usableW)

                        if (leftEnd > hPad + 2f) {
                            leftPath.reset()
                            leftPath.addRoundRect(
                                RoundRect(
                                    left = hPad,
                                    top = trackTop,
                                    right = leftEnd,
                                    bottom = trackTop + trackH,
                                    topLeftCornerRadius = outerCorner,
                                    topRightCornerRadius = innerCorner,
                                    bottomRightCornerRadius = innerCorner,
                                    bottomLeftCornerRadius = outerCorner,
                                ),
                            )
                            clipPath(leftPath) {
                                drawRect(
                                    brush = gradient,
                                    topLeft = Offset(hPad, trackTop),
                                    size = Size(usableW, trackH),
                                )
                            }
                            drawPath(
                                path = leftPath,
                                color = borderCol,
                                style = Stroke(width = strokePx),
                            )
                        }

                        if ((hPad + usableW) - rightStart > 2f) {
                            rightPath.reset()
                            rightPath.addRoundRect(
                                RoundRect(
                                    left = rightStart,
                                    top = trackTop,
                                    right = hPad + usableW,
                                    bottom = trackTop + trackH,
                                    topLeftCornerRadius = innerCorner,
                                    topRightCornerRadius = outerCorner,
                                    bottomRightCornerRadius = outerCorner,
                                    bottomLeftCornerRadius = innerCorner,
                                ),
                            )
                            clipPath(rightPath) {
                                drawRect(
                                    brush = gradient,
                                    topLeft = Offset(hPad, trackTop),
                                    size = Size(usableW, trackH),
                                )
                            }
                            drawPath(
                                path = rightPath,
                                color = borderCol,
                                style = Stroke(width = strokePx),
                            )
                        }

                        val handleTop = (size.height - handleH) * 0.5f
                        drawRoundRect(
                            color = Color(0xFF141416),
                            topLeft = Offset(thumbX - handleW * 0.5f - 1.dp.toPx(), handleTop - 1.dp.toPx()),
                            size = Size(handleW + 2.dp.toPx(), handleH + 2.dp.toPx()),
                            cornerRadius = CornerRadius(handleW, handleW),
                        )
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(thumbX - handleW * 0.5f, handleTop),
                            size = Size(handleW, handleH),
                            cornerRadius = CornerRadius(handleW * 0.5f, handleW * 0.5f),
                        )
                    }
                },
        )
    }
}

/**
 * Thick Android 17 Wallpaper & Styles-inspired vertical pill color swatch with snug outer ring.
 */
@Composable
internal fun VerticalPillSwatch(
    argb: Int,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    val pillShape = RoundedCornerShape(percent = 50)
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 42.dp, height = 50.dp)
                .border(
                    width = if (selected) 2.dp else 0.dp,
                    color = if (selected) StudioText else Color.Transparent,
                    shape = pillShape,
                )
                .padding(if (selected) 3.dp else 1.5.dp)
                .clip(pillShape)
                .background(Color(argb))
                .border(
                    width = if (selected) 0.dp else 1.dp,
                    color = if (selected) Color.Transparent else StudioBorder.copy(alpha = 0.75f),
                    shape = pillShape,
                ),
        )
    }
}
