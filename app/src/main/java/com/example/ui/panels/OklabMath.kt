package com.example.ui.panels

import com.example.engine.NativeEngine

/**
 * Thin Kotlin wrapper delegating all OKLab / OKLCH math, gamut queries, hex parsing,
 * and gradient stop generation directly to the C++ color engine via JNI.
 */
internal object OklabMath {
    const val MAX_CHROMA = 0.37f
    const val MAX_AB = 0.37f

    fun isOklabInSrgbGamut(l: Float, a: Float, b: Float): Boolean =
        NativeEngine.isOklabInGamut(l, a, b)

    fun isOklchInSrgbGamut(l: Float, c: Float, hDeg: Float): Boolean =
        NativeEngine.isOklchInGamut(l, c, hDeg)

    fun maxChromaInSrgb(l: Float, hDeg: Float): Float =
        NativeEngine.getMaxChromaForLH(l, hDeg)

    fun oklabAxisBounds(l: Float, fixedVal: Float, axis: Int): FloatArray =
        NativeEngine.getOklabAxisBounds(l, fixedVal, axis)

    fun oklabToArgb(l: Float, a: Float, b: Float): Int =
        NativeEngine.oklabToArgb(l, a, b)

    fun oklchToArgb(l: Float, c: Float, hDeg: Float): Int =
        NativeEngine.oklchToArgb(l, c, hDeg)

    fun getOklchGradient(mode: Int, l: Float, c: Float, hDeg: Float, count: Int = 25): IntArray =
        NativeEngine.getOklchGradient(mode, l, c, hDeg, count)

    fun getOklabGradient(mode: Int, l: Float, a: Float, b: Float, count: Int = 25): IntArray =
        NativeEngine.getOklabGradient(mode, l, a, b, count)

    fun parseHexColor(raw: String): Int? {
        val result = NativeEngine.parseHexArgb(raw)
        return if (result < 0L) null else result.toInt()
    }
}
