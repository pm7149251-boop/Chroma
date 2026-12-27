package com.example.engine

import android.graphics.Bitmap

object NativeEngine {
    init {
        System.loadLibrary("chroma_engine")
    }

    // Color math & native pixel buffer generation (C++ OKLCH / OKLab / sRGB with gamut mapping)
    external fun oklchToArgb(l: Float, c: Float, h: Float): Int
    external fun oklabToArgb(l: Float, a: Float, b: Float): Int
    external fun argbToOklch(argb: Int): FloatArray
    external fun argbToOklab(argb: Int): FloatArray
    external fun oklchToOklab(l: Float, c: Float, h: Float): FloatArray
    external fun oklabToOklch(l: Float, a: Float, b: Float): FloatArray
    external fun isOklchInGamut(l: Float, c: Float, h: Float): Boolean
    external fun isOklabInGamut(l: Float, a: Float, b: Float): Boolean
    external fun getMaxChromaForLH(l: Float, h: Float): Float
    external fun getOklabAxisBounds(l: Float, fixedVal: Float, axis: Int): FloatArray
    external fun parseHexArgb(raw: String): Long
    external fun fillOklchPlaneBitmap(bitmap: Bitmap, hueDeg: Float, dimOutOfGamut: Boolean): Boolean
    external fun fillOklabPlaneBitmap(bitmap: Bitmap, lightness: Float, dimOutOfGamut: Boolean): Boolean
    external fun getOklchGradient(mode: Int, l: Float, c: Float, hDeg: Float, count: Int): IntArray
    external fun getOklabGradient(mode: Int, l: Float, a: Float, b: Float, count: Int): IntArray

    // GL lifecycle
    external fun onSurfaceCreated()
    external fun onSurfaceChanged(width: Int, height: Int)
    external fun onDrawFrame()
    external fun releaseGL()

    // Document & tools
    external fun newCanvas(width: Int, height: Int)
    external fun setTool(toolId: Int)
    external fun setBrushColor(r: Float, g: Float, b: Float)
    external fun setBrushParams(
        isEraser: Boolean,
        tipShape: Int,
        size: Float,
        scaleWithZoom: Boolean,
        flow: Float,
        opacity: Float,
        spacing: Float,
        hardness: Float,
        roundness: Float,
        stabilization: Float,
        pressureMode: Int,
        grainMode: Int,
        grainStrength: Float,
        grainScale: Float,
        taper: Float,
        velocityDynamics: Float,
        scatter: Float,
        sizeJitter: Float,
        angleJitter: Float,
        colorJitter: Float,
        followDirection: Boolean,
        wetMixEnabled: Boolean,
        wetMixStrength: Float,
        wetViscosity: Float,
        pigmentDiffusion: Float,
        wetEdge: Float,
        impasto: Float,
    )
    external fun setBackground(transparent: Boolean, r: Float, g: Float, b: Float)

    // Pointer & navigation (includes stylus tilt, orientation & event timestamp)
    external fun pointerDown(
        x: Float,
        y: Float,
        pressure: Float,
        tilt: Float,
        orientation: Float,
        timeMs: Long,
    )
    external fun pointerMove(
        x: Float,
        y: Float,
        pressure: Float,
        tilt: Float,
        orientation: Float,
        timeMs: Long,
    )
    external fun pointerUp(x: Float, y: Float)
    external fun pointerCancel()
    external fun beginTempEyedropper(x: Float, y: Float)
    external fun moveTempEyedropper(x: Float, y: Float)
    external fun endTempEyedropper()
    external fun panBy(dx: Float, dy: Float)
    external fun zoomAt(scale: Float, pivotX: Float, pivotY: Float)
    external fun rotateBy(deltaRad: Float, pivotX: Float, pivotY: Float)
    external fun setRotation(angleRad: Float)
    external fun resetRotation()
    external fun fitToView()
    external fun setZoom(zoom: Float)

    // Undo / Redo
    external fun undo()
    external fun redo()

    // Layers
    external fun addLayer(name: String)
    external fun duplicateLayer(layerId: Int)
    external fun deleteLayer(layerId: Int)
    external fun selectLayer(layerId: Int)
    external fun moveLayerUp(layerId: Int)
    external fun moveLayerDown(layerId: Int)
    external fun moveLayerToIndex(layerId: Int, targetIndex: Int)
    external fun setLayerVisibility(layerId: Int, visible: Boolean)
    external fun setLayerOpacity(layerId: Int, opacity: Float)
    external fun setLayerBlendMode(layerId: Int, blendMode: Int)
    external fun renameLayer(layerId: Int, name: String)
    external fun clearLayer(layerId: Int)
    external fun mergeLayerDown(layerId: Int)

    // State polling & native bitmap/file I/O
    external fun getStateVersion(): Long
    external fun getCanvasMetrics(): IntArray
    external fun getLayerInts(): IntArray
    external fun getLayerNames(): Array<String>
    external fun getLayerThumbVersion(): Long
    external fun getLayerThumb(layerId: Int): IntArray?
    external fun consumePickedColor(): FloatArray?
    external fun getLoupeState(): IntArray?
    external fun loadCanvasFromBitmap(bitmap: Bitmap, bgTransparent: Boolean): Boolean
    external fun copyExportToBitmap(bitmap: Bitmap): Boolean

    // Native C++ File Serialization (.chroma layered project, PNG, Thumbnail, PSD)
    external fun loadProjectFile(projectPath: String): Boolean
    external fun trySaveProjectBundle(projectPath: String, imagePath: String, thumbPath: String): Boolean
    external fun tryExportPngFile(pngPath: String): Boolean
    external fun tryExportPsdFile(psdPath: String): Boolean
    external fun createBlankArtworkFiles(
        width: Int,
        height: Int,
        bgTransparent: Boolean,
        projectPath: String,
        imagePath: String,
        thumbPath: String,
    ): Boolean
}
