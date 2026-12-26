package com.example.model

enum class ToolType(val id: Int) {
    BRUSH(0),
    ERASER(1),
    EYEDROPPER(2),
    PAN(3),
}

enum class AppScreen {
    GALLERY,
    VIEWER,
    EDITOR,
}

enum class GalleryFilter(val label: String) {
    ALL("All"),
    PINNED("Pinned"),
    ARCHIVED("Archive"),
    TRASH("Trash"),
}

enum class ColorFormat {
    OKLCH,
    OKLAB,
}

enum class TipShape(val id: Int, val label: String) {
    HARD_ROUND(0, "Round"),
    TEXTURED(1, "Textured"),
    IRREGULAR(2, "Irregular"),
    BRISTLE(3, "Bristle"),
}

enum class PressureMode(val id: Int, val label: String) {
    SIZE_ONLY(0, "Size"),
    FLOW_AND_SIZE(1, "Flow & Size"),
}

enum class BlendMode(val id: Int, val label: String) {
    NORMAL(0, "Normal"),
    MULTIPLY(1, "Multiply"),
    SCREEN(2, "Screen"),
    OVERLAY(3, "Overlay"),
    DARKEN(4, "Darken"),
    LIGHTEN(5, "Lighten"),
    COLOR_DODGE(6, "Dodge"),
    COLOR_BURN(7, "Burn"),
    HARD_LIGHT(8, "Hard Light"),
    SOFT_LIGHT(9, "Soft Light"),
    DIFFERENCE(10, "Difference"),
    EXCLUSION(11, "Exclusion");

    companion object {
        fun fromId(id: Int): BlendMode = entries.firstOrNull { it.id == id } ?: NORMAL
    }
}

data class BrushSettings(
    val tipShape: TipShape = TipShape.HARD_ROUND,
    val size: Float = 18f,              // px diameter (2..260)
    val flow: Float = 0.90f,            // 0.05..1
    val opacity: Float = 1.0f,          // 0.05..1
    val spacing: Float = 0.025f,        // 0.01..0.15 (1%..15%)
    val hardness: Float = 0.92f,        // 0..1
    val stabilization: Float = 0.55f,   // 0..1 (Off=0, Low=0.2, Med=0.55, High=0.85)
    val pressureMode: PressureMode = PressureMode.SIZE_ONLY,
    val wetMixEnabled: Boolean = false,
    val wetMixStrength: Float = 0.0f,   // 0..1
    val wetViscosity: Float = 0.45f,    // 0..1 (low = fluid, high = thick impasto)
    val pigmentDiffusion: Float = 0.35f,// 0..1 (wet-edge bleed & bloom)
    val scatter: Float = 0.0f,          // 0..1 perpendicular stamp offset
    val sizeJitter: Float = 0.0f,       // 0..1 per-stamp size variance
    val angleJitter: Float = 0.0f,      // 0..1 per-stamp angle variance
    val followDirection: Boolean = false,
)

data class BrushPreset(
    val id: String,
    val name: String,
    val isEraser: Boolean,
    val isBuiltIn: Boolean,
    val settings: BrushSettings,
)

data class LayerState(
    val id: Int,
    val name: String,
    val visible: Boolean,
    val opacity: Float,
    val blendMode: BlendMode,
)

data class OklchColor(
    val l: Float = 0.25f,   // 0..1
    val c: Float = 0.02f,   // 0..0.37
    val h: Float = 260f,    // 0..360
)

data class OklabColor(
    val l: Float = 0.25f,   // 0..1
    val a: Float = 0f,      // -0.37..0.37
    val b: Float = 0f,      // -0.37..0.37
)

data class ColorPalette(
    val id: String,
    val name: String,
    val colors: List<Int>,
    val isBuiltIn: Boolean = false,
)

data class LoupeState(
    val active: Boolean = false,
    val screenX: Float = 0f,
    val screenY: Float = 0f,
    val centerArgb: Int = 0xFFFFFFFF.toInt(),
    val pixels: IntArray = IntArray(0),
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LoupeState) return false
        return active == other.active &&
            screenX == other.screenX &&
            screenY == other.screenY &&
            centerArgb == other.centerArgb &&
            pixels.contentEquals(other.pixels)
    }

    override fun hashCode(): Int {
        var r = active.hashCode()
        r = 31 * r + screenX.hashCode()
        r = 31 * r + screenY.hashCode()
        r = 31 * r + centerArgb
        r = 31 * r + pixels.contentHashCode()
        return r
    }
}

data class ArtworkRecord(
    val id: String,
    val name: String,
    val width: Int,
    val height: Int,
    val bgTransparent: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val trashed: Boolean = false,
    val imagePath: String,
    val thumbPath: String,
)

data class CanvasPresetSize(
    val label: String,
    val width: Int,
    val height: Int,
)

enum class ActivePanel {
    NONE,
    COLOR,
    BRUSH_SETTINGS,
    LAYERS,
    SHORTCUTS,
    NEW_CANVAS,
}

object BuiltInPalettes {
    val all: List<ColorPalette> = listOf(
        ColorPalette(
            id = "studio",
            name = "Studio",
            isBuiltIn = true,
            colors = listOf(
                0xFF141416.toInt(), 0xFF3E414C.toInt(), 0xFF8B90A0.toInt(), 0xFFF2F2F5.toInt(),
                0xFFE54D2E.toInt(), 0xFFF7931A.toInt(), 0xFFF5C518.toInt(), 0xFF2B9A66.toInt(),
                0xFF0091FF.toInt(), 0xFF5B5BD6.toInt(), 0xFF8E4EC6.toInt(), 0xFFE93D82.toInt(),
            ),
        ),
        ColorPalette(
            id = "earth",
            name = "Earth",
            isBuiltIn = true,
            colors = listOf(
                0xFF2B2118.toInt(), 0xFF5C3D2E.toInt(), 0xFF8D5B4C.toInt(), 0xFFB87D4B.toInt(),
                0xFFD4A373.toInt(), 0xFFE9EDC9.toInt(), 0xFFCCD5AE.toInt(), 0xFF6B705C.toInt(),
                0xFF4A5759.toInt(), 0xFFB08968.toInt(), 0xFF7F5539.toInt(), 0xFFEDE0D4.toInt(),
            ),
        ),
        ColorPalette(
            id = "pastel",
            name = "Pastel",
            isBuiltIn = true,
            colors = listOf(
                0xFFFFB3BA.toInt(), 0xFFFFDFBA.toInt(), 0xFFFFFFBA.toInt(), 0xFFBAFFC9.toInt(),
                0xFFBAE1FF.toInt(), 0xFFD9B8FF.toInt(), 0xFFFFC8DD.toInt(), 0xFFCDEAC0.toInt(),
                0xFFA2D2FF.toInt(), 0xFFFDE2E4.toInt(), 0xFFE2ECE9.toInt(), 0xFFF0EFEB.toInt(),
            ),
        ),
        ColorPalette(
            id = "mono",
            name = "Mono",
            isBuiltIn = true,
            colors = listOf(
                0xFF000000.toInt(), 0xFF1A1A1D.toInt(), 0xFF333338.toInt(), 0xFF4D4D54.toInt(),
                0xFF66666F.toInt(), 0xFF80808A.toInt(), 0xFF9999A3.toInt(), 0xFFB3B3BC.toInt(),
                0xFFCCCCD4.toInt(), 0xFFE5E5EB.toInt(), 0xFFF5F5F8.toInt(), 0xFFFFFFFF.toInt(),
            ),
        ),
    )
}

object BuiltInPresets {
    val brushPresets: List<BrushPreset> = listOf(
        BrushPreset(
            id = "smooth_inking",
            name = "Smooth Inking",
            isEraser = false,
            isBuiltIn = true,
            settings = BrushSettings(
                tipShape = TipShape.HARD_ROUND,
                size = 16f,
                flow = 0.92f,
                opacity = 1.0f,
                spacing = 0.02f,
                hardness = 0.94f,
                stabilization = 0.65f,
                pressureMode = PressureMode.SIZE_ONLY,
                wetMixEnabled = false,
                wetMixStrength = 0.0f,
                followDirection = false,
            ),
        ),
        BrushPreset(
            id = "natural_painting",
            name = "Natural Painting",
            isEraser = false,
            isBuiltIn = true,
            settings = BrushSettings(
                tipShape = TipShape.BRISTLE,
                size = 42f,
                flow = 0.68f,
                opacity = 1.0f,
                spacing = 0.085f,
                hardness = 0.55f,
                stabilization = 0.10f,
                pressureMode = PressureMode.FLOW_AND_SIZE,
                wetMixEnabled = true,
                wetMixStrength = 0.58f,
                wetViscosity = 0.72f,
                pigmentDiffusion = 0.22f,
                sizeJitter = 0.08f,
                angleJitter = 0.10f,
                followDirection = true,
            ),
        ),
        BrushPreset(
            id = "watercolor",
            name = "Watercolor",
            isEraser = false,
            isBuiltIn = true,
            settings = BrushSettings(
                tipShape = TipShape.HARD_ROUND,
                size = 56f,
                flow = 0.52f,
                opacity = 0.78f,
                spacing = 0.04f,
                hardness = 0.24f,
                stabilization = 0.25f,
                pressureMode = PressureMode.FLOW_AND_SIZE,
                wetMixEnabled = true,
                wetMixStrength = 0.72f,
                wetViscosity = 0.16f,
                pigmentDiffusion = 0.85f,
                followDirection = false,
            ),
        ),
        BrushPreset(
            id = "textured_charcoal",
            name = "Charcoal",
            isEraser = false,
            isBuiltIn = true,
            settings = BrushSettings(
                tipShape = TipShape.TEXTURED,
                size = 34f,
                flow = 0.60f,
                opacity = 0.95f,
                spacing = 0.06f,
                hardness = 0.45f,
                stabilization = 0.15f,
                pressureMode = PressureMode.FLOW_AND_SIZE,
                wetMixEnabled = false,
                wetMixStrength = 0.0f,
                scatter = 0.06f,
                sizeJitter = 0.14f,
                angleJitter = 0.24f,
                followDirection = false,
            ),
        ),
        BrushPreset(
            id = "gouache_dab",
            name = "Gouache",
            isEraser = false,
            isBuiltIn = true,
            settings = BrushSettings(
                tipShape = TipShape.IRREGULAR,
                size = 48f,
                flow = 0.80f,
                opacity = 1.0f,
                spacing = 0.09f,
                hardness = 0.72f,
                stabilization = 0.08f,
                pressureMode = PressureMode.FLOW_AND_SIZE,
                wetMixEnabled = true,
                wetMixStrength = 0.42f,
                wetViscosity = 0.82f,
                pigmentDiffusion = 0.16f,
                sizeJitter = 0.10f,
                angleJitter = 0.18f,
                followDirection = true,
            ),
        ),
    )

    val eraserPresets: List<BrushPreset> = listOf(
        BrushPreset(
            id = "eraser_smooth",
            name = "Smooth Inking",
            isEraser = true,
            isBuiltIn = true,
            settings = BrushSettings(
                tipShape = TipShape.HARD_ROUND,
                size = 32f,
                flow = 0.95f,
                opacity = 1.0f,
                spacing = 0.025f,
                hardness = 0.92f,
                stabilization = 0.55f,
                pressureMode = PressureMode.SIZE_ONLY,
                wetMixEnabled = false,
                wetMixStrength = 0.0f,
                followDirection = false,
            ),
        ),
        BrushPreset(
            id = "eraser_natural",
            name = "Natural Painting",
            isEraser = true,
            isBuiltIn = true,
            settings = BrushSettings(
                tipShape = TipShape.TEXTURED,
                size = 48f,
                flow = 0.60f,
                opacity = 1.0f,
                spacing = 0.08f,
                hardness = 0.50f,
                stabilization = 0.10f,
                pressureMode = PressureMode.FLOW_AND_SIZE,
                wetMixEnabled = false,
                wetMixStrength = 0.0f,
                followDirection = false,
            ),
        ),
    )

    val canvasSizes: List<CanvasPresetSize> = listOf(
        CanvasPresetSize("1080 × 1440", 1080, 1440),
        CanvasPresetSize("1024 × 1024", 1024, 1024),
        CanvasPresetSize("1440 × 1080", 1440, 1080),
        CanvasPresetSize("1920 × 1080", 1920, 1080),
    )
}
