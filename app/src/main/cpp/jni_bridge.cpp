#include <jni.h>
#include <android/bitmap.h>
#include <cmath>
#include <cstring>
#include <memory>
#include <string>
#include <vector>

#include "color_oklab.h"
#include "engine.h"
#include "file_io.h"

namespace {
std::unique_ptr<chroma::ChromaEngine> g_engine;

chroma::ChromaEngine* engine() {
    if (!g_engine) {
        g_engine = std::make_unique<chroma::ChromaEngine>();
    }
    return g_engine.get();
}

std::string jstringToStd(JNIEnv* env, jstring s) {
    if (!s) return "";
    const char* chars = env->GetStringUTFChars(s, nullptr);
    if (!chars) return "";
    std::string out(chars);
    env->ReleaseStringUTFChars(s, chars);
    return out;
}
} // namespace

extern "C" {

// ---------- Color math & native pixel buffer generation (OKLCH / OKLab / sRGB) ----------

JNIEXPORT jint JNICALL
Java_com_example_engine_NativeEngine_oklchToArgb(JNIEnv*, jobject, jfloat L, jfloat C, jfloat h) {
    auto srgb = chroma::oklchToSrgb({L, C, h}, true);
    return static_cast<jint>(chroma::srgbToArgb8888(srgb, 1.0f));
}

JNIEXPORT jint JNICALL
Java_com_example_engine_NativeEngine_oklabToArgb(JNIEnv*, jobject, jfloat L, jfloat a, jfloat b) {
    auto srgb = chroma::oklabToSrgb({L, a, b}, true);
    return static_cast<jint>(chroma::srgbToArgb8888(srgb, 1.0f));
}

JNIEXPORT jfloatArray JNICALL
Java_com_example_engine_NativeEngine_argbToOklch(JNIEnv* env, jobject, jint argb) {
    auto srgb = chroma::argb8888ToSrgb(static_cast<uint32_t>(argb));
    auto lch = chroma::srgbToOklch(srgb);
    float vals[3] = {lch.L, lch.C, lch.h};
    jfloatArray out = env->NewFloatArray(3);
    env->SetFloatArrayRegion(out, 0, 3, vals);
    return out;
}

JNIEXPORT jfloatArray JNICALL
Java_com_example_engine_NativeEngine_argbToOklab(JNIEnv* env, jobject, jint argb) {
    auto srgb = chroma::argb8888ToSrgb(static_cast<uint32_t>(argb));
    auto lab = chroma::srgbToOklab(srgb);
    float vals[3] = {lab.L, lab.a, lab.b};
    jfloatArray out = env->NewFloatArray(3);
    env->SetFloatArrayRegion(out, 0, 3, vals);
    return out;
}

JNIEXPORT jfloatArray JNICALL
Java_com_example_engine_NativeEngine_oklchToOklab(JNIEnv* env, jobject, jfloat L, jfloat C, jfloat h) {
    auto lab = chroma::oklchToOklab({L, C, h});
    float vals[3] = {lab.L, lab.a, lab.b};
    jfloatArray out = env->NewFloatArray(3);
    env->SetFloatArrayRegion(out, 0, 3, vals);
    return out;
}

JNIEXPORT jfloatArray JNICALL
Java_com_example_engine_NativeEngine_oklabToOklch(JNIEnv* env, jobject, jfloat L, jfloat a, jfloat b) {
    auto lch = chroma::oklabToOklch({L, a, b});
    float vals[3] = {lch.L, lch.C, lch.h};
    jfloatArray out = env->NewFloatArray(3);
    env->SetFloatArrayRegion(out, 0, 3, vals);
    return out;
}

JNIEXPORT jboolean JNICALL
Java_com_example_engine_NativeEngine_isOklchInGamut(JNIEnv*, jobject, jfloat L, jfloat C, jfloat h) {
    return chroma::isOklchInSrgbGamut({L, C, h}) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_engine_NativeEngine_isOklabInGamut(JNIEnv*, jobject, jfloat L, jfloat a, jfloat b) {
    return chroma::isOklabInSrgbGamut({L, a, b}) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jfloat JNICALL
Java_com_example_engine_NativeEngine_getMaxChromaForLH(JNIEnv*, jobject, jfloat L, jfloat h) {
    return chroma::maxChromaInSrgb(L, h);
}

JNIEXPORT jfloatArray JNICALL
Java_com_example_engine_NativeEngine_getOklabAxisBounds(
    JNIEnv* env, jobject, jfloat L, jfloat fixedVal, jint axis
) {
    float mn = 0.0f;
    float mx = 0.0f;
    chroma::getOklabAxisRange(L, fixedVal, axis, mn, mx);
    float vals[2] = {mn, mx};
    jfloatArray out = env->NewFloatArray(2);
    env->SetFloatArrayRegion(out, 0, 2, vals);
    return out;
}

JNIEXPORT jlong JNICALL
Java_com_example_engine_NativeEngine_parseHexArgb(JNIEnv* env, jobject, jstring raw) {
    std::string s = jstringToStd(env, raw);
    uint32_t argb = 0;
    if (!chroma::parseHexColor(s.c_str(), argb)) return -1L;
    return static_cast<jlong>(argb);
}

JNIEXPORT jboolean JNICALL
Java_com_example_engine_NativeEngine_fillOklchPlaneBitmap(
    JNIEnv* env, jobject, jobject bitmap, jfloat hueDeg, jboolean dimOutOfGamut
) {
    if (!bitmap) return JNI_FALSE;
    AndroidBitmapInfo info;
    if (AndroidBitmap_getInfo(env, bitmap, &info) != ANDROID_BITMAP_RESULT_SUCCESS ||
        info.format != ANDROID_BITMAP_FORMAT_RGBA_8888) {
        return JNI_FALSE;
    }
    void* ptr = nullptr;
    if (AndroidBitmap_lockPixels(env, bitmap, &ptr) != ANDROID_BITMAP_RESULT_SUCCESS) {
        return JNI_FALSE;
    }
    chroma::renderOklchPlaneRgba(static_cast<int>(info.width), static_cast<int>(info.height),
                                 hueDeg, dimOutOfGamut == JNI_TRUE,
                                 static_cast<uint8_t*>(ptr), static_cast<int>(info.stride));
    AndroidBitmap_unlockPixels(env, bitmap);
    return JNI_TRUE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_engine_NativeEngine_fillOklabPlaneBitmap(
    JNIEnv* env, jobject, jobject bitmap, jfloat lightness, jboolean dimOutOfGamut
) {
    if (!bitmap) return JNI_FALSE;
    AndroidBitmapInfo info;
    if (AndroidBitmap_getInfo(env, bitmap, &info) != ANDROID_BITMAP_RESULT_SUCCESS ||
        info.format != ANDROID_BITMAP_FORMAT_RGBA_8888) {
        return JNI_FALSE;
    }
    void* ptr = nullptr;
    if (AndroidBitmap_lockPixels(env, bitmap, &ptr) != ANDROID_BITMAP_RESULT_SUCCESS) {
        return JNI_FALSE;
    }
    chroma::renderOklabPlaneRgba(static_cast<int>(info.width), static_cast<int>(info.height),
                                 lightness, dimOutOfGamut == JNI_TRUE,
                                 static_cast<uint8_t*>(ptr), static_cast<int>(info.stride));
    AndroidBitmap_unlockPixels(env, bitmap);
    return JNI_TRUE;
}

JNIEXPORT jintArray JNICALL
Java_com_example_engine_NativeEngine_getOklchGradient(
    JNIEnv* env, jobject, jint mode, jfloat L, jfloat C, jfloat hDeg, jint count
) {
    int n = count < 2 ? 2 : (count > 128 ? 128 : count);
    std::vector<uint32_t> vals(n);
    chroma::renderOklchGradientStops(mode, L, C, hDeg, n, vals.data());
    jintArray out = env->NewIntArray(n);
    env->SetIntArrayRegion(out, 0, n, reinterpret_cast<const jint*>(vals.data()));
    return out;
}

JNIEXPORT jintArray JNICALL
Java_com_example_engine_NativeEngine_getOklabGradient(
    JNIEnv* env, jobject, jint mode, jfloat L, jfloat a, jfloat b, jint count
) {
    int n = count < 2 ? 2 : (count > 128 ? 128 : count);
    std::vector<uint32_t> vals(n);
    chroma::renderOklabGradientStops(mode, L, a, b, n, vals.data());
    jintArray out = env->NewIntArray(n);
    env->SetIntArrayRegion(out, 0, n, reinterpret_cast<const jint*>(vals.data()));
    return out;
}

// ---------- Lifecycle ----------

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_onSurfaceCreated(JNIEnv*, jobject) {
    engine()->onSurfaceCreated();
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_onSurfaceChanged(JNIEnv*, jobject, jint width, jint height) {
    engine()->onSurfaceChanged(width, height);
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_onDrawFrame(JNIEnv*, jobject) {
    engine()->onDrawFrame();
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_releaseGL(JNIEnv*, jobject) {
    if (g_engine) g_engine->releaseGL();
}

// ---------- Canvas & Tool Configuration ----------

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_newCanvas(JNIEnv*, jobject, jint width, jint height) {
    engine()->newCanvas(width, height);
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_setTool(JNIEnv*, jobject, jint toolId) {
    engine()->setTool(static_cast<chroma::ToolType>(toolId));
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_setBrushColor(JNIEnv*, jobject, jfloat r, jfloat g, jfloat b) {
    engine()->setBrushColorSrgb(r, g, b);
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_setBrushParams(
    JNIEnv*, jobject,
    jboolean isEraser,
    jint tipShape,
    jfloat size,
    jboolean scaleWithZoom,
    jfloat flow,
    jfloat opacity,
    jfloat spacing,
    jfloat hardness,
    jfloat roundness,
    jfloat stabilization,
    jint pressureMode,
    jint grainMode,
    jfloat grainStrength,
    jfloat grainScale,
    jfloat taper,
    jfloat velocityDynamics,
    jfloat scatter,
    jfloat sizeJitter,
    jfloat angleJitter,
    jfloat colorJitter,
    jboolean followDirection,
    jboolean wetMixEnabled,
    jfloat wetMixStrength,
    jfloat wetViscosity,
    jfloat pigmentDiffusion,
    jfloat wetEdge,
    jfloat impasto
) {
    chroma::BrushParams p;
    p.tipShape = static_cast<chroma::TipShape>(tipShape);
    p.size = size;
    p.scaleWithZoom = (scaleWithZoom == JNI_TRUE);
    p.flow = flow;
    p.opacity = opacity;
    p.spacing = spacing;
    p.hardness = hardness;
    p.roundness = roundness;
    p.stabilization = stabilization;
    p.pressureMode = static_cast<chroma::PressureMode>(pressureMode);
    p.grainMode = static_cast<chroma::GrainMode>(grainMode);
    p.grainStrength = grainStrength;
    p.grainScale = grainScale;
    p.taper = taper;
    p.velocityDynamics = velocityDynamics;
    p.scatter = scatter;
    p.sizeJitter = sizeJitter;
    p.angleJitter = angleJitter;
    p.colorJitter = colorJitter;
    p.followDirection = (followDirection == JNI_TRUE);
    p.wetMixEnabled = (wetMixEnabled == JNI_TRUE);
    p.wetMixStrength = wetMixStrength;
    p.wetViscosity = wetViscosity;
    p.pigmentDiffusion = pigmentDiffusion;
    p.wetEdge = wetEdge;
    p.impasto = impasto;

    if (isEraser == JNI_TRUE) {
        engine()->setEraserParams(p);
    } else {
        engine()->setBrushParams(p);
    }
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_setBackground(
    JNIEnv*, jobject, jboolean transparent, jfloat r, jfloat g, jfloat b
) {
    engine()->setBackground(transparent == JNI_TRUE, r, g, b);
}

// ---------- Input & Navigation (with stylus tilt, orientation & timestamp) ----------

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_pointerDown(
    JNIEnv*, jobject, jfloat x, jfloat y, jfloat pressure, jfloat tilt, jfloat orientation, jlong timeMs
) {
    engine()->pointerDown(x, y, pressure, tilt, orientation, static_cast<int64_t>(timeMs));
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_pointerMove(
    JNIEnv*, jobject, jfloat x, jfloat y, jfloat pressure, jfloat tilt, jfloat orientation, jlong timeMs
) {
    engine()->pointerMove(x, y, pressure, tilt, orientation, static_cast<int64_t>(timeMs));
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_pointerUp(JNIEnv*, jobject, jfloat x, jfloat y) {
    engine()->pointerUp(x, y);
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_pointerCancel(JNIEnv*, jobject) {
    engine()->pointerCancel();
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_beginTempEyedropper(JNIEnv*, jobject, jfloat x, jfloat y) {
    engine()->beginTempEyedropper(x, y);
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_moveTempEyedropper(JNIEnv*, jobject, jfloat x, jfloat y) {
    engine()->moveTempEyedropper(x, y);
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_endTempEyedropper(JNIEnv*, jobject) {
    engine()->endTempEyedropper();
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_panBy(JNIEnv*, jobject, jfloat dx, jfloat dy) {
    engine()->panBy(dx, dy);
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_zoomAt(JNIEnv*, jobject, jfloat scale, jfloat px, jfloat py) {
    engine()->zoomAt(scale, px, py);
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_rotateBy(JNIEnv*, jobject, jfloat deltaRad, jfloat px, jfloat py) {
    engine()->rotateBy(deltaRad, px, py);
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_setRotation(JNIEnv*, jobject, jfloat angleRad) {
    engine()->setRotation(angleRad);
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_resetRotation(JNIEnv*, jobject) {
    engine()->resetRotation();
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_fitToView(JNIEnv*, jobject) {
    engine()->fitToView();
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_setZoom(JNIEnv*, jobject, jfloat zoom) {
    engine()->setZoom(zoom);
}

// ---------- Undo / Redo ----------

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_undo(JNIEnv*, jobject) {
    engine()->undo();
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_redo(JNIEnv*, jobject) {
    engine()->redo();
}

// ---------- Layers ----------

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_addLayer(JNIEnv* env, jobject, jstring name) {
    engine()->addLayer(jstringToStd(env, name));
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_duplicateLayer(JNIEnv*, jobject, jint layerId) {
    engine()->duplicateLayer(layerId);
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_deleteLayer(JNIEnv*, jobject, jint layerId) {
    engine()->deleteLayer(layerId);
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_selectLayer(JNIEnv*, jobject, jint layerId) {
    engine()->selectLayer(layerId);
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_moveLayerUp(JNIEnv*, jobject, jint layerId) {
    engine()->moveLayerUp(layerId);
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_moveLayerDown(JNIEnv*, jobject, jint layerId) {
    engine()->moveLayerDown(layerId);
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_moveLayerToIndex(JNIEnv*, jobject, jint layerId, jint targetIndex) {
    engine()->moveLayerToIndex(layerId, targetIndex);
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_setLayerVisibility(JNIEnv*, jobject, jint layerId, jboolean visible) {
    engine()->setLayerVisibility(layerId, visible == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_setLayerOpacity(JNIEnv*, jobject, jint layerId, jfloat opacity) {
    engine()->setLayerOpacity(layerId, opacity);
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_setLayerBlendMode(JNIEnv*, jobject, jint layerId, jint blendMode) {
    engine()->setLayerBlendMode(layerId, blendMode);
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_renameLayer(JNIEnv* env, jobject, jint layerId, jstring name) {
    engine()->renameLayer(layerId, jstringToStd(env, name));
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_clearLayer(JNIEnv*, jobject, jint layerId) {
    engine()->clearLayer(layerId);
}

JNIEXPORT void JNICALL
Java_com_example_engine_NativeEngine_mergeLayerDown(JNIEnv*, jobject, jint layerId) {
    engine()->mergeLayerDown(layerId);
}

// ---------- State Snapshot & Queries ----------

JNIEXPORT jlong JNICALL
Java_com_example_engine_NativeEngine_getStateVersion(JNIEnv*, jobject) {
    return static_cast<jlong>(engine()->stateVersion());
}

JNIEXPORT jintArray JNICALL
Java_com_example_engine_NativeEngine_getCanvasMetrics(JNIEnv* env, jobject) {
    auto s = engine()->getStateSnapshot();
    jint vals[8] = {
        s.canvasWidth,
        s.canvasHeight,
        s.activeLayerId,
        s.canUndo ? 1 : 0,
        s.canRedo ? 1 : 0,
        static_cast<jint>(std::lround(s.zoom * 1000.0f)),
        s.bgTransparent ? 1 : 0,
        static_cast<jint>(std::lround(s.rotation * 1000.0f))
    };
    jintArray out = env->NewIntArray(8);
    env->SetIntArrayRegion(out, 0, 8, vals);
    return out;
}

JNIEXPORT jintArray JNICALL
Java_com_example_engine_NativeEngine_getLayerInts(JNIEnv* env, jobject) {
    auto s = engine()->getStateSnapshot();
    std::vector<jint> vals;
    vals.reserve(s.layers.size() * 4);
    for (const auto& l : s.layers) {
        vals.push_back(l.id);
        vals.push_back(l.visible ? 1 : 0);
        vals.push_back(static_cast<jint>(std::lround(l.opacity * 1000.0f)));
        vals.push_back(l.blendMode);
    }
    jintArray out = env->NewIntArray(static_cast<jsize>(vals.size()));
    if (!vals.empty()) {
        env->SetIntArrayRegion(out, 0, static_cast<jsize>(vals.size()), vals.data());
    }
    return out;
}

JNIEXPORT jobjectArray JNICALL
Java_com_example_engine_NativeEngine_getLayerNames(JNIEnv* env, jobject) {
    auto s = engine()->getStateSnapshot();
    jclass strCls = env->FindClass("java/lang/String");
    jobjectArray out = env->NewObjectArray(static_cast<jsize>(s.layers.size()), strCls, nullptr);
    for (size_t i = 0; i < s.layers.size(); ++i) {
        jstring jn = env->NewStringUTF(s.layers[i].name.c_str());
        env->SetObjectArrayElement(out, static_cast<jsize>(i), jn);
        env->DeleteLocalRef(jn);
    }
    return out;
}

JNIEXPORT jlong JNICALL
Java_com_example_engine_NativeEngine_getLayerThumbVersion(JNIEnv*, jobject) {
    return static_cast<jlong>(engine()->layerThumbVersion());
}

JNIEXPORT jintArray JNICALL
Java_com_example_engine_NativeEngine_getLayerThumb(JNIEnv* env, jobject, jint layerId) {
    std::vector<uint32_t> argb;
    if (!engine()->getLayerThumb(layerId, argb)) return nullptr;
    jintArray out = env->NewIntArray(static_cast<jsize>(argb.size()));
    env->SetIntArrayRegion(out, 0, static_cast<jsize>(argb.size()),
                           reinterpret_cast<const jint*>(argb.data()));
    return out;
}

JNIEXPORT jfloatArray JNICALL
Java_com_example_engine_NativeEngine_consumePickedColor(JNIEnv* env, jobject) {
    chroma::RGB srgb;
    chroma::OKLab lab;
    chroma::OKLCH lch;
    if (!engine()->consumePickedColor(srgb, lab, lch)) return nullptr;
    float vals[9] = {srgb.r, srgb.g, srgb.b, lab.L, lab.a, lab.b, lch.L, lch.C, lch.h};
    jfloatArray out = env->NewFloatArray(9);
    env->SetFloatArrayRegion(out, 0, 9, vals);
    return out;
}

JNIEXPORT jintArray JNICALL
Java_com_example_engine_NativeEngine_getLoupeState(JNIEnv* env, jobject) {
    bool active = false;
    float x = 0.0f, y = 0.0f;
    uint32_t centerArgb = 0;
    std::vector<uint32_t> pixels;
    if (!engine()->getLoupeSnapshot(active, x, y, centerArgb, pixels)) {
        return nullptr;
    }
    std::vector<jint> out(3 + pixels.size());
    out[0] = static_cast<jint>(x);
    out[1] = static_cast<jint>(y);
    out[2] = static_cast<jint>(centerArgb);
    for (size_t i = 0; i < pixels.size(); ++i) {
        out[3 + i] = static_cast<jint>(pixels[i]);
    }
    jintArray arr = env->NewIntArray(static_cast<jsize>(out.size()));
    env->SetIntArrayRegion(arr, 0, static_cast<jsize>(out.size()), out.data());
    return arr;
}

JNIEXPORT jboolean JNICALL
Java_com_example_engine_NativeEngine_loadCanvasFromBitmap(JNIEnv* env, jobject, jobject bitmap, jboolean bgTransparent) {
    if (!bitmap) return JNI_FALSE;
    AndroidBitmapInfo info;
    if (AndroidBitmap_getInfo(env, bitmap, &info) != ANDROID_BITMAP_RESULT_SUCCESS) {
        return JNI_FALSE;
    }
    if (info.format != ANDROID_BITMAP_FORMAT_RGBA_8888) {
        return JNI_FALSE;
    }
    void* pixelsPtr = nullptr;
    if (AndroidBitmap_lockPixels(env, bitmap, &pixelsPtr) != ANDROID_BITMAP_RESULT_SUCCESS) {
        return JNI_FALSE;
    }
    int w = static_cast<int>(info.width);
    int h = static_cast<int>(info.height);
    size_t rowBytes = static_cast<size_t>(w) * 4;
    std::vector<uint8_t> rgba(rowBytes * static_cast<size_t>(h));
    auto* src = static_cast<const uint8_t*>(pixelsPtr);
    for (int y = 0; y < h; ++y) {
        std::memcpy(rgba.data() + static_cast<size_t>(y) * rowBytes,
                    src + static_cast<size_t>(y) * info.stride, rowBytes);
    }
    AndroidBitmap_unlockPixels(env, bitmap);
    engine()->loadCanvasFromRgba(w, h, bgTransparent == JNI_TRUE, std::move(rgba));
    return JNI_TRUE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_engine_NativeEngine_copyExportToBitmap(JNIEnv* env, jobject, jobject bitmap) {
    int w = 0, h = 0;
    std::vector<uint8_t> rgba;
    if (!engine()->exportCanvasRgba(w, h, rgba)) {
        return JNI_FALSE;
    }
    if (!bitmap) return JNI_FALSE;
    AndroidBitmapInfo info;
    if (AndroidBitmap_getInfo(env, bitmap, &info) != ANDROID_BITMAP_RESULT_SUCCESS) {
        return JNI_FALSE;
    }
    if (info.format != ANDROID_BITMAP_FORMAT_RGBA_8888 ||
        static_cast<int>(info.width) != w ||
        static_cast<int>(info.height) != h) {
        return JNI_FALSE;
    }
    void* pixelsPtr = nullptr;
    if (AndroidBitmap_lockPixels(env, bitmap, &pixelsPtr) != ANDROID_BITMAP_RESULT_SUCCESS) {
        return JNI_FALSE;
    }
    auto* dst = static_cast<uint8_t*>(pixelsPtr);
    const size_t rowBytes = static_cast<size_t>(w) * 4;
    for (int y = 0; y < h; ++y) {
        const uint8_t* srcRow = rgba.data() + static_cast<size_t>(h - 1 - y) * rowBytes;
        uint8_t* dstRow = dst + static_cast<size_t>(y) * info.stride;
        std::memcpy(dstRow, srcRow, rowBytes);
    }
    AndroidBitmap_unlockPixels(env, bitmap);
    return JNI_TRUE;
}

// ---------- Native C++ File Serialization (.chroma, PNG, Thumb, PSD) ----------

JNIEXPORT jboolean JNICALL
Java_com_example_engine_NativeEngine_loadProjectFile(JNIEnv* env, jobject, jstring projectPath) {
    std::string path = jstringToStd(env, projectPath);
    chroma::SerializedDocument doc;
    if (!chroma::loadChromaProject(path, doc)) {
        return JNI_FALSE;
    }
    engine()->loadProjectDocument(std::move(doc));
    return JNI_TRUE;
}

// Returns true once document is captured on GL thread and saved cleanly in C++
JNIEXPORT jboolean JNICALL
Java_com_example_engine_NativeEngine_trySaveProjectBundle(
    JNIEnv* env, jobject, jstring projectPath, jstring imagePath, jstring thumbPath
) {
    chroma::SerializedDocument doc;
    if (!engine()->requestDocumentCapture(doc)) {
        return JNI_FALSE;
    }
    std::string pPath = jstringToStd(env, projectPath);
    std::string iPath = jstringToStd(env, imagePath);
    std::string tPath = jstringToStd(env, thumbPath);

    bool okProj = chroma::saveChromaProject(pPath, doc);
    auto merged = chroma::compositeLayersCpuRgbaTopDown(doc);
    bool okPng = !merged.empty() && chroma::writePngFile(iPath, doc.width, doc.height, merged.data());
    bool okThumb = !merged.empty() && chroma::writeThumbnailPngFile(tPath, doc.width, doc.height, merged.data(), 480);
    return (okProj && okPng && okThumb) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_engine_NativeEngine_tryExportPngFile(JNIEnv* env, jobject, jstring pngPath) {
    chroma::SerializedDocument doc;
    if (!engine()->requestDocumentCapture(doc)) {
        return JNI_FALSE;
    }
    auto merged = chroma::compositeLayersCpuRgbaTopDown(doc);
    if (merged.empty()) return JNI_FALSE;
    return chroma::writePngFile(jstringToStd(env, pngPath), doc.width, doc.height, merged.data())
        ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_engine_NativeEngine_tryExportPsdFile(JNIEnv* env, jobject, jstring psdPath) {
    chroma::SerializedDocument doc;
    if (!engine()->requestDocumentCapture(doc)) {
        return JNI_FALSE;
    }
    return chroma::writePsdFile(jstringToStd(env, psdPath), doc) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_engine_NativeEngine_createBlankArtworkFiles(
    JNIEnv* env, jobject,
    jint width, jint height, jboolean bgTransparent,
    jstring projectPath, jstring imagePath, jstring thumbPath
) {
    int w = width < 64 ? 64 : (width > 4096 ? 4096 : width);
    int h = height < 64 ? 64 : (height > 4096 ? 4096 : height);

    chroma::SerializedDocument doc;
    doc.width = w;
    doc.height = h;
    doc.bgTransparent = (bgTransparent == JNI_TRUE);
    doc.bgR = 255; doc.bgG = 255; doc.bgB = 255;
    doc.activeLayerId = 1;

    chroma::SerializedLayer base;
    base.id = 1;
    base.name = "Layer 1";
    base.visible = true;
    base.opacity = 1.0f;
    base.blendMode = 0;
    base.premulRgbaBottomUp.assign(static_cast<size_t>(w) * static_cast<size_t>(h) * 4, 0);
    doc.layers.push_back(std::move(base));

    bool okProj = chroma::saveChromaProject(jstringToStd(env, projectPath), doc);
    auto merged = chroma::compositeLayersCpuRgbaTopDown(doc);
    bool okPng = !merged.empty() && chroma::writePngFile(jstringToStd(env, imagePath), w, h, merged.data());
    bool okThumb = !merged.empty() && chroma::writeThumbnailPngFile(jstringToStd(env, thumbPath), w, h, merged.data(), 480);
    return (okProj && okPng && okThumb) ? JNI_TRUE : JNI_FALSE;
}

} // extern "C"
