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
    ROUND(0, "Round"),
    FLAT(1, "Flat"),
    TEXTURED(2, "Textured"),
    IRREGULAR(3, "Irregular"),
    BRISTLE(4, "Bristle"),
    WATERCOLOR(5, "Wash"),
    DRY_RAKE(6, "Rake"),
    ATMOSPHERIC(7, "Mist"),
}

enum class GrainMode(val id: Int, val label: String) {
    PAPER(0, "Paper"),
    CANVAS(1, "Canvas"),
    STIPPLE(2, "Stipple"),
}

enum class BrushCategory(val label: String) {
    ALL("All"),
    PAINT("Paint"),
    INK_DRY("Ink & Dry"),
    STYLE("Style"),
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
    val tipShape: TipShape = TipShape.ROUND,
    val size: Float = 18f,               // diameter (screen px when scaleWithZoom, canvas px otherwise)
    val scaleWithZoom: Boolean = true,   // keeps consistent visual size across canvas zoom
    val flow: Float = 0.90f,             // 0.05..1
    val opacity: Float = 1.0f,           // 0.05..1
    val spacing: Float = 0.025f,         // 0.01..0.80
    val hardness: Float = 0.92f,         // 0..1
    val roundness: Float = 1.0f,         // 0.15..1.0 aspect ratio
    val stabilization: Float = 0.55f,    // 0..1
    val pressureMode: PressureMode = PressureMode.SIZE_ONLY,
    val grainMode: GrainMode = GrainMode.PAPER,
    val grainStrength: Float = 0.0f,     // 0..1 canvas-space tooth
    val grainScale: Float = 1.0f,        // 0.4..3.0
    val taper: Float = 0.0f,             // 0..1 smooth start/end stroke taper
    val velocityDynamics: Float = 0.0f,  // -1..1 (-: thin/dry when fast, +: wider when fast)
    val scatter: Float = 0.0f,           // 0..1 perpendicular stamp offset
    val sizeJitter: Float = 0.0f,        // 0..1 per-stamp size variance
    val angleJitter: Float = 0.0f,       // 0..1 per-stamp angle variance
    val colorJitter: Float = 0.0f,       // 0..1 OKLab lightness/hue variation
    val followDirection: Boolean = false,
    val wetMixEnabled: Boolean = false,
    val wetMixStrength: Float = 0.0f,    // 0..1
    val wetViscosity: Float = 0.45f,     // 0..1 (low = fluid, high = thick oil)
    val pigmentDiffusion: Float = 0.35f, // 0..1 (wet spread & bloom)
    val wetEdge: Float = 0.0f,           // 0..1 continuous outer-edge watercolor pooling
    val impasto: Float = 0.0f,           // 0..1 continuous 3D bevel ridge & specular highlight
)

data class BrushPreset(
    val id: String,
    val name: String,
    val isEraser: Boolean,
    val isBuiltIn: Boolean,
    val category: BrushCategory = BrushCategory.STYLE,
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
        // Paint media
        BrushPreset(
            id = "watercolor",
            name = "Watercolor",
            isEraser = false,
            isBuiltIn = true,
            category = BrushCategory.PAINT,
            settings = BrushSettings(
                tipShape = TipShape.WATERCOLOR,
                size = 58f,
                scaleWithZoom = true,
                flow = 0.44f,
                opacity = 0.78f,
                spacing = 0.045f,
                hardness = 0.14f,
                roundness = 0.90f,
                stabilization = 0.28f,
                pressureMode = PressureMode.FLOW_AND_SIZE,
                grainMode = GrainMode.PAPER,
                grainStrength = 0.56f,
                grainScale = 1.10f,
                taper = 0.25f,
                velocityDynamics = 0.30f,
                scatter = 0.05f,
                sizeJitter = 0.14f,
                angleJitter = 0.35f,
                colorJitter = 0.08f,
                followDirection = false,
                wetMixEnabled = true,
                wetMixStrength = 0.68f,
                wetViscosity = 0.12f,
                pigmentDiffusion = 0.88f,
                wetEdge = 0.78f,
                impasto = 0.0f,
            ),
        ),
        BrushPreset(
            id = "gouache",
            name = "Gouache",
            isEraser = false,
            isBuiltIn = true,
            category = BrushCategory.PAINT,
            settings = BrushSettings(
                tipShape = TipShape.IRREGULAR,
                size = 44f,
                scaleWithZoom = true,
                flow = 0.86f,
                opacity = 1.0f,
                spacing = 0.065f,
                hardness = 0.74f,
                roundness = 0.82f,
                stabilization = 0.18f,
                pressureMode = PressureMode.FLOW_AND_SIZE,
                grainMode = GrainMode.PAPER,
                grainStrength = 0.34f,
                grainScale = 0.90f,
                taper = 0.30f,
                velocityDynamics = -0.15f,
                scatter = 0.02f,
                sizeJitter = 0.08f,
                angleJitter = 0.22f,
                colorJitter = 0.10f,
                followDirection = true,
                wetMixEnabled = true,
                wetMixStrength = 0.35f,
                wetViscosity = 0.78f,
                pigmentDiffusion = 0.16f,
                wetEdge = 0.18f,
                impasto = 0.18f,
            ),
        ),
        BrushPreset(
            id = "oil",
            name = "Oil",
            isEraser = false,
            isBuiltIn = true,
            category = BrushCategory.PAINT,
            settings = BrushSettings(
                tipShape = TipShape.BRISTLE,
                size = 46f,
                scaleWithZoom = true,
                flow = 0.72f,
                opacity = 1.0f,
                spacing = 0.060f,
                hardness = 0.58f,
                roundness = 0.66f,
                stabilization = 0.12f,
                pressureMode = PressureMode.FLOW_AND_SIZE,
                grainMode = GrainMode.CANVAS,
                grainStrength = 0.44f,
                grainScale = 1.0f,
                taper = 0.20f,
                velocityDynamics = -0.10f,
                sizeJitter = 0.08f,
                angleJitter = 0.12f,
                colorJitter = 0.14f,
                followDirection = true,
                wetMixEnabled = true,
                wetMixStrength = 0.62f,
                wetViscosity = 0.80f,
                pigmentDiffusion = 0.20f,
                wetEdge = 0.0f,
                impasto = 0.52f,
            ),
        ),
        BrushPreset(
            id = "acrylic",
            name = "Acrylic",
            isEraser = false,
            isBuiltIn = true,
            category = BrushCategory.PAINT,
            settings = BrushSettings(
                tipShape = TipShape.FLAT,
                size = 42f,
                scaleWithZoom = true,
                flow = 0.90f,
                opacity = 1.0f,
                spacing = 0.045f,
                hardness = 0.86f,
                roundness = 0.56f,
                stabilization = 0.22f,
                pressureMode = PressureMode.FLOW_AND_SIZE,
                grainMode = GrainMode.CANVAS,
                grainStrength = 0.32f,
                grainScale = 1.0f,
                taper = 0.22f,
                velocityDynamics = -0.12f,
                sizeJitter = 0.04f,
                angleJitter = 0.06f,
                colorJitter = 0.08f,
                followDirection = true,
                wetMixEnabled = true,
                wetMixStrength = 0.40f,
                wetViscosity = 0.84f,
                pigmentDiffusion = 0.12f,
                wetEdge = 0.0f,
                impasto = 0.42f,
            ),
        ),
        BrushPreset(
            id = "heavy_impasto",
            name = "Heavy Impasto",
            isEraser = false,
            isBuiltIn = true,
            category = BrushCategory.PAINT,
            settings = BrushSettings(
                tipShape = TipShape.BRISTLE,
                size = 50f,
                scaleWithZoom = true,
                flow = 0.92f,
                opacity = 1.0f,
                spacing = 0.055f,
                hardness = 0.72f,
                roundness = 0.60f,
                stabilization = 0.10f,
                pressureMode = PressureMode.FLOW_AND_SIZE,
                grainMode = GrainMode.CANVAS,
                grainStrength = 0.52f,
                grainScale = 1.15f,
                taper = 0.15f,
                velocityDynamics = 0.0f,
                scatter = 0.03f,
                sizeJitter = 0.10f,
                angleJitter = 0.20f,
                colorJitter = 0.18f,
                followDirection = true,
                wetMixEnabled = true,
                wetMixStrength = 0.50f,
                wetViscosity = 0.94f,
                pigmentDiffusion = 0.08f,
                wetEdge = 0.0f,
                impasto = 0.94f,
            ),
        ),

        // Ink & Dry media
        BrushPreset(
            id = "ink",
            name = "Ink",
            isEraser = false,
            isBuiltIn = true,
            category = BrushCategory.INK_DRY,
            settings = BrushSettings(
                tipShape = TipShape.ROUND,
                size = 12f,
                scaleWithZoom = true,
                flow = 0.98f,
                opacity = 1.0f,
                spacing = 0.015f,
                hardness = 0.97f,
                roundness = 0.76f,
                stabilization = 0.68f,
                pressureMode = PressureMode.SIZE_ONLY,
                grainMode = GrainMode.PAPER,
                grainStrength = 0.0f,
                taper = 0.78f,
                velocityDynamics = -0.45f,
                followDirection = true,
            ),
        ),
        BrushPreset(
            id = "dry_media",
            name = "Dry Media",
            isEraser = false,
            isBuiltIn = true,
            category = BrushCategory.INK_DRY,
            settings = BrushSettings(
                tipShape = TipShape.TEXTURED,
                size = 32f,
                scaleWithZoom = true,
                flow = 0.58f,
                opacity = 0.95f,
                spacing = 0.055f,
                hardness = 0.46f,
                roundness = 0.88f,
                stabilization = 0.16f,
                pressureMode = PressureMode.FLOW_AND_SIZE,
                grainMode = GrainMode.PAPER,
                grainStrength = 0.80f,
                grainScale = 0.85f,
                taper = 0.35f,
                velocityDynamics = -0.38f,
                scatter = 0.06f,
                sizeJitter = 0.14f,
                angleJitter = 0.26f,
                colorJitter = 0.06f,
            ),
        ),
        BrushPreset(
            id = "textured",
            name = "Textured",
            isEraser = false,
            isBuiltIn = true,
            category = BrushCategory.INK_DRY,
            settings = BrushSettings(
                tipShape = TipShape.DRY_RAKE,
                size = 40f,
                scaleWithZoom = true,
                flow = 0.64f,
                opacity = 0.96f,
                spacing = 0.085f,
                hardness = 0.62f,
                roundness = 0.78f,
                stabilization = 0.14f,
                pressureMode = PressureMode.FLOW_AND_SIZE,
                grainMode = GrainMode.STIPPLE,
                grainStrength = 0.86f,
                grainScale = 0.95f,
                taper = 0.28f,
                velocityDynamics = -0.32f,
                scatter = 0.08f,
                sizeJitter = 0.16f,
                angleJitter = 0.22f,
                colorJitter = 0.08f,
                followDirection = true,
                impasto = 0.16f,
            ),
        ),

        // Artistic Styles
        BrushPreset(
            id = "loose",
            name = "Loose",
            isEraser = false,
            isBuiltIn = true,
            category = BrushCategory.STYLE,
            settings = BrushSettings(
                tipShape = TipShape.IRREGULAR,
                size = 48f,
                scaleWithZoom = true,
                flow = 0.68f,
                opacity = 0.94f,
                spacing = 0.18f,
                hardness = 0.56f,
                roundness = 0.74f,
                stabilization = 0.08f,
                pressureMode = PressureMode.FLOW_AND_SIZE,
                grainMode = GrainMode.PAPER,
                grainStrength = 0.42f,
                grainScale = 1.15f,
                taper = 0.45f,
                velocityDynamics = 0.34f,
                scatter = 0.24f,
                sizeJitter = 0.30f,
                angleJitter = 0.38f,
                colorJitter = 0.20f,
                followDirection = true,
                wetMixEnabled = true,
                wetMixStrength = 0.44f,
                wetViscosity = 0.52f,
                pigmentDiffusion = 0.38f,
                wetEdge = 0.24f,
                impasto = 0.22f,
            ),
        ),
        BrushPreset(
            id = "atmospheric",
            name = "Atmospheric",
            isEraser = false,
            isBuiltIn = true,
            category = BrushCategory.STYLE,
            settings = BrushSettings(
                tipShape = TipShape.ATMOSPHERIC,
                size = 78f,
                scaleWithZoom = true,
                flow = 0.24f,
                opacity = 0.68f,
                spacing = 0.15f,
                hardness = 0.08f,
                roundness = 0.96f,
                stabilization = 0.35f,
                pressureMode = PressureMode.FLOW_AND_SIZE,
                grainMode = GrainMode.PAPER,
                grainStrength = 0.46f,
                grainScale = 1.60f,
                taper = 0.20f,
                velocityDynamics = 0.25f,
                scatter = 0.34f,
                sizeJitter = 0.36f,
                angleJitter = 0.45f,
                colorJitter = 0.10f,
                wetMixEnabled = true,
                wetMixStrength = 0.28f,
                wetViscosity = 0.18f,
                pigmentDiffusion = 0.74f,
                wetEdge = 0.14f,
            ),
        ),
        BrushPreset(
            id = "detailed",
            name = "Detailed",
            isEraser = false,
            isBuiltIn = true,
            category = BrushCategory.STYLE,
            settings = BrushSettings(
                tipShape = TipShape.ROUND,
                size = 6f,
                scaleWithZoom = true,
                flow = 0.94f,
                opacity = 1.0f,
                spacing = 0.015f,
                hardness = 0.95f,
                roundness = 0.92f,
                stabilization = 0.58f,
                pressureMode = PressureMode.SIZE_ONLY,
                grainStrength = 0.0f,
                taper = 0.64f,
                velocityDynamics = -0.36f,
            ),
        ),
        BrushPreset(
            id = "realism",
            name = "Realism",
            isEraser = false,
            isBuiltIn = true,
            category = BrushCategory.STYLE,
            settings = BrushSettings(
                tipShape = TipShape.BRISTLE,
                size = 30f,
                scaleWithZoom = true,
                flow = 0.44f,
                opacity = 0.92f,
                spacing = 0.040f,
                hardness = 0.38f,
                roundness = 0.76f,
                stabilization = 0.28f,
                pressureMode = PressureMode.FLOW_AND_SIZE,
                grainMode = GrainMode.CANVAS,
                grainStrength = 0.26f,
                grainScale = 0.90f,
                taper = 0.48f,
                velocityDynamics = -0.24f,
                sizeJitter = 0.06f,
                angleJitter = 0.10f,
                colorJitter = 0.12f,
                followDirection = true,
                wetMixEnabled = true,
                wetMixStrength = 0.48f,
                wetViscosity = 0.64f,
                pigmentDiffusion = 0.32f,
                impasto = 0.14f,
            ),
        ),
        BrushPreset(
            id = "stylized",
            name = "Stylized",
            isEraser = false,
            isBuiltIn = true,
            category = BrushCategory.STYLE,
            settings = BrushSettings(
                tipShape = TipShape.FLAT,
                size = 34f,
                scaleWithZoom = true,
                flow = 0.94f,
                opacity = 1.0f,
                spacing = 0.025f,
                hardness = 0.92f,
                roundness = 0.50f,
                stabilization = 0.48f,
                pressureMode = PressureMode.SIZE_ONLY,
                grainMode = GrainMode.PAPER,
                grainStrength = 0.10f,
                taper = 0.58f,
                velocityDynamics = -0.30f,
                colorJitter = 0.04f,
                followDirection = true,
                wetEdge = 0.20f,
                impasto = 0.08f,
            ),
        ),
        BrushPreset(
            id = "illustration",
            name = "Illustration",
            isEraser = false,
            isBuiltIn = true,
            category = BrushCategory.STYLE,
            settings = BrushSettings(
                tipShape = TipShape.ROUND,
                size = 20f,
                scaleWithZoom = true,
                flow = 0.88f,
                opacity = 1.0f,
                spacing = 0.020f,
                hardness = 0.88f,
                roundness = 0.82f,
                stabilization = 0.52f,
                pressureMode = PressureMode.SIZE_ONLY,
                grainMode = GrainMode.PAPER,
                grainStrength = 0.28f,
                grainScale = 0.90f,
                taper = 0.66f,
                velocityDynamics = -0.34f,
                sizeJitter = 0.04f,
                angleJitter = 0.04f,
                colorJitter = 0.04f,
                followDirection = true,
                wetEdge = 0.10f,
            ),
        ),
    )

    val eraserPresets: List<BrushPreset> = listOf(
        BrushPreset(
            id = "eraser_smooth",
            name = "Smooth",
            isEraser = true,
            isBuiltIn = true,
            settings = BrushSettings(
                tipShape = TipShape.ROUND,
                size = 32f,
                scaleWithZoom = true,
                flow = 0.95f,
                opacity = 1.0f,
                spacing = 0.025f,
                hardness = 0.92f,
                stabilization = 0.55f,
            ),
        ),
        BrushPreset(
            id = "eraser_soft",
            name = "Soft",
            isEraser = true,
            isBuiltIn = true,
            settings = BrushSettings(
                tipShape = TipShape.WATERCOLOR,
                size = 56f,
                scaleWithZoom = true,
                flow = 0.45f,
                opacity = 0.85f,
                spacing = 0.04f,
                hardness = 0.16f,
                stabilization = 0.25f,
                grainMode = GrainMode.PAPER,
                grainStrength = 0.28f,
            ),
        ),
        BrushPreset(
            id = "eraser_textured",
            name = "Textured",
            isEraser = true,
            isBuiltIn = true,
            settings = BrushSettings(
                tipShape = TipShape.TEXTURED,
                size = 44f,
                scaleWithZoom = true,
                flow = 0.62f,
                opacity = 1.0f,
                spacing = 0.07f,
                hardness = 0.48f,
                stabilization = 0.14f,
                grainMode = GrainMode.PAPER,
                grainStrength = 0.72f,
                grainScale = 0.90f,
            ),
        ),
        BrushPreset(
            id = "eraser_rake",
            name = "Dry Rake",
            isEraser = true,
            isBuiltIn = true,
            settings = BrushSettings(
                tipShape = TipShape.DRY_RAKE,
                size = 48f,
                scaleWithZoom = true,
                flow = 0.68f,
                opacity = 1.0f,
                spacing = 0.08f,
                hardness = 0.60f,
                stabilization = 0.12f,
                grainMode = GrainMode.STIPPLE,
                grainStrength = 0.68f,
                followDirection = true,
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
