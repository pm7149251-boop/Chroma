package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.LoupeState
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurfaceSolid
import com.example.ui.theme.StudioText
import kotlin.math.roundToInt

@Composable
fun EyedropperLoupe(
    loupe: LoupeState,
    maxWidthPx: Float,
    maxHeightPx: Float,
) {
    if (!loupe.active || loupe.pixels.size < 121) return

    val density = LocalDensity.current
    val loupeSizeDp = 112.dp
    val loupeSizePx = with(density) { loupeSizeDp.toPx() }
    val labelHeightPx = with(density) { 28.dp.toPx() }
    val totalHeightPx = loupeSizePx + labelHeightPx
    val verticalOffsetPx = with(density) { 108.dp.toPx() }

    val centerColor = Color(loupe.centerArgb)
    val hexText = String.format("#%06X", loupe.centerArgb and 0xFFFFFF)

    // Keep loupe + top hex label safely inside viewport and comfortably above the finger
    val rawX = loupe.screenX - loupeSizePx * 0.5f
    val clampedX = rawX.coerceIn(12f, (maxWidthPx - loupeSizePx - 12f).coerceAtLeast(12f))
    val preferAbove = loupe.screenY - verticalOffsetPx - loupeSizePx * 0.5f - labelHeightPx
    val clampedY = if (preferAbove >= 48f) {
        preferAbove
    } else {
        (loupe.screenY + verticalOffsetPx * 0.55f).coerceAtMost(maxHeightPx - totalHeightPx - 48f)
    }

    Column(
        modifier = Modifier
            .offset { IntOffset(clampedX.roundToInt(), clampedY.roundToInt()) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(StudioSurfaceSolid)
                .border(1.dp, StudioBorder, RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 2.dp),
        ) {
            Text(
                text = hexText,
                color = StudioText,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .size(loupeSizeDp)
                .shadow(12.dp, CircleShape)
                .clip(CircleShape)
                .border(5.dp, centerColor, CircleShape)
                .padding(5.dp)
                .clip(CircleShape)
                .border(1.5.dp, StudioBorder, CircleShape),
        ) {
            Canvas(modifier = Modifier.size(loupeSizeDp)) {
                val grid = 11
                val cellW = size.width / grid
                val cellH = size.height / grid
                for (row in 0 until grid) {
                    for (col in 0 until grid) {
                        val argb = loupe.pixels[row * grid + col]
                        drawRect(
                            color = Color(argb),
                            topLeft = Offset(col * cellW, row * cellH),
                            size = Size(cellW + 0.5f, cellH + 0.5f),
                        )
                    }
                }
                // Subtle pixel grid lines
                val gridColor = Color.Black.copy(alpha = 0.14f)
                for (i in 1 until grid) {
                    drawLine(gridColor, Offset(i * cellW, 0f), Offset(i * cellW, size.height), 0.7f)
                    drawLine(gridColor, Offset(0f, i * cellH), Offset(size.width, i * cellH), 0.7f)
                }
                // Crisp center pixel highlight box
                val cx = 5 * cellW
                val cy = 5 * cellH
                drawRect(
                    color = Color.Black.copy(alpha = 0.85f),
                    topLeft = Offset(cx - 1f, cy - 1f),
                    size = Size(cellW + 2f, cellH + 2f),
                    style = Stroke(width = 2.4f),
                )
                drawRect(
                    color = Color.White,
                    topLeft = Offset(cx, cy),
                    size = Size(cellW, cellH),
                    style = Stroke(width = 1.6f),
                )
            }
        }
    }
}
