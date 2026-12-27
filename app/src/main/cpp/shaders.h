#pragma once

namespace chroma {
namespace shaders {

// Shared fullscreen quad vertex shader
inline const char* kQuadVert = R"(#version 300 es
precision highp float;
layout(location = 0) in vec2 aPos;
layout(location = 1) in vec2 aUv;
out vec2 vUv;
void main() {
    vUv = aUv;
    gl_Position = vec4(aPos, 0.0, 1.0);
}
)";

// Brush stamp vertex shader: positions rotated stamp quad in canvas top-left pixel space
inline const char* kStampVert = R"(#version 300 es
precision highp float;
layout(location = 0) in vec2 aPos; // -0.5..0.5
layout(location = 1) in vec2 aUv;  // 0..1

uniform vec2 uCanvasSize;
uniform vec2 uCenter;
uniform float uSize;
uniform float uAngle;

out vec2 vTipUv;
out vec2 vCanvasUv;

void main() {
    float c = cos(uAngle);
    float s = sin(uAngle);
    vec2 local = aPos * uSize;
    vec2 rot = vec2(local.x * c - local.y * s, local.x * s + local.y * c);
    vec2 px = uCenter + rot;

    // Convert top-left pixel space to GL NDC
    vec2 ndc = vec2(
        (px.x / uCanvasSize.x) * 2.0 - 1.0,
        1.0 - (px.y / uCanvasSize.y) * 2.0
    );

    vTipUv = aUv;
    vCanvasUv = vec2(px.x / uCanvasSize.x, 1.0 - px.y / uCanvasSize.y);
    gl_Position = vec4(ndc, 0.0, 1.0);
}
)";

// Standard brush stamp shader (outputs premultiplied sRGB)
inline const char* kBrushStampFrag = R"(#version 300 es
precision highp float;

in vec2 vTipUv;
in vec2 vCanvasUv;

uniform sampler2D uTipTex;
uniform vec3 uColorSrgb;
uniform float uAlpha;
uniform float uHardness;
uniform int uTipShape; // 0 = HardRound

out vec4 fragColor;

void main() {
    float mask;
    if (uTipShape == 0) {
        vec2 d = (vTipUv - 0.5) * 2.0;
        float dist = length(d);
        float inner = mix(0.0, 0.94, clamp(uHardness, 0.0, 1.0));
        mask = 1.0 - smoothstep(inner, 1.0, dist);
    } else {
        mask = texture(uTipTex, vTipUv).r;
        // Gently sharpen or soften textured tip with hardness
        float gamma = mix(1.45, 0.65, clamp(uHardness, 0.0, 1.0));
        mask = pow(clamp(mask, 0.0, 1.0), gamma);
    }
    float a = mask * uAlpha;
    if (a < 0.001) discard;
    fragColor = vec4(uColorSrgb * a, a);
}
)";

// Wet Mix / Smudge shader: samples underlying pigment from layer snapshot with
// spatial pigment diffusion, viscosity-modulated OKLab mixing, and wet-edge pooling.
inline const char* kWetMixStampFrag = R"(#version 300 es
precision highp float;

in vec2 vTipUv;
in vec2 vCanvasUv;

uniform sampler2D uTipTex;
uniform sampler2D uLayerSnapshot;
uniform vec2 uCanvasSize;
uniform float uSize;
uniform vec3 uColorSrgb;
uniform vec3 uCarryOklab;
uniform float uCarryAlpha;
uniform float uAlpha;
uniform float uHardness;
uniform float uWetMix;     // 0..1
uniform float uViscosity;  // 0..1 (low = fluid watercolor, high = thick oil)
uniform float uDiffusion;  // 0..1 (wet pigment spread & capillary bloom)
uniform int uTipShape;

out vec4 fragColor;

vec3 srgbToLinear(vec3 c) {
    vec3 lo = c / 12.92;
    vec3 hi = pow((c + 0.055) / 1.055, vec3(2.4));
    return mix(hi, lo, lessThanEqual(c, vec3(0.04045)));
}

vec3 linearToSrgb(vec3 c) {
    c = clamp(c, 0.0, 1.0);
    vec3 lo = c * 12.92;
    vec3 hi = 1.055 * pow(c, vec3(1.0 / 2.4)) - 0.055;
    return mix(hi, lo, lessThanEqual(c, vec3(0.0031308)));
}

vec3 linearToOklab(vec3 c) {
    float l = 0.4122214708 * c.r + 0.5363325363 * c.g + 0.0514459929 * c.b;
    float m = 0.2119034982 * c.r + 0.6806995451 * c.g + 0.1073969566 * c.b;
    float s = 0.0883024619 * c.r + 0.2817188376 * c.g + 0.6299787005 * c.b;
    float l_ = sign(l) * pow(abs(l), 1.0 / 3.0);
    float m_ = sign(m) * pow(abs(m), 1.0 / 3.0);
    float s_ = sign(s) * pow(abs(s), 1.0 / 3.0);
    return vec3(
        0.2104542553 * l_ + 0.7936177850 * m_ - 0.0040720468 * s_,
        1.9779984951 * l_ - 2.4285922050 * m_ + 0.4505937099 * s_,
        0.0259040371 * l_ + 0.7827717662 * m_ - 0.8086757660 * s_
    );
}

vec3 oklabToLinear(vec3 c) {
    float l_ = c.x + 0.3963377774 * c.y + 0.2158037573 * c.z;
    float m_ = c.x - 0.1055613458 * c.y - 0.0638541728 * c.z;
    float s_ = c.x - 0.0894841775 * c.y - 1.2914855480 * c.z;
    float l = l_ * l_ * l_;
    float m = m_ * m_ * m_;
    float s = s_ * s_ * s_;
    return vec3(
         4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
        -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
        -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s
    );
}

void main() {
    float visc = clamp(uViscosity, 0.0, 1.0);
    float diff = clamp(uDiffusion, 0.0, 1.0);
    vec2 dTip = (vTipUv - 0.5) * 2.0;
    float dist = length(dTip);

    // High diffusion softens tip feather slightly; high viscosity keeps body crisp
    float effHardness = clamp(uHardness + (visc - 0.45) * 0.20 - diff * 0.28, 0.0, 1.0);

    float mask;
    if (uTipShape == 0) {
        float inner = mix(0.0, 0.92, effHardness);
        mask = 1.0 - smoothstep(inner, 1.0, dist);
    } else {
        mask = texture(uTipTex, vTipUv).r;
        float gamma = mix(1.42, 0.68, effHardness);
        mask = pow(clamp(mask, 0.0, 1.0), gamma);
    }

    // Fluid paint slightly softens body opacity compared to thick impasto pigment
    float bodyScale = mix(0.84, 1.08, visc);
    float stampA = clamp(mask * uAlpha * bodyScale, 0.0, 1.0);
    if (stampA < 0.001) discard;

    vec2 uvMin = vec2(0.0005);
    vec2 uvMax = vec2(0.9995);
    vec4 dstCenter = texture(uLayerSnapshot, clamp(vCanvasUv, uvMin, uvMax));
    vec4 dst = dstCenter;

    // 8-tap radial pigment diffusion across the underlying snapshot
    if (diff > 0.01) {
        vec2 safeCanvas = max(uCanvasSize, vec2(1.0));
        float spreadPx = max(1.0, uSize * (0.04 + 0.26 * diff) * mix(1.25, 0.55, visc));
        vec2 stepUv = vec2(spreadPx) / safeCanvas;
        vec4 acc = dstCenter * 2.0;
        float wSum = 2.0;
        vec2 dirs[8] = vec2[8](
            vec2( 1.0,  0.0), vec2(-1.0,  0.0), vec2( 0.0,  1.0), vec2( 0.0, -1.0),
            vec2( 0.707,  0.707), vec2(-0.707,  0.707),
            vec2( 0.707, -0.707), vec2(-0.707, -0.707)
        );
        for (int i = 0; i < 8; ++i) {
            float w = (i < 4) ? 1.0 : 0.72;
            vec4 tap = texture(uLayerSnapshot, clamp(vCanvasUv + dirs[i] * stepUv, uvMin, uvMax));
            acc += tap * w;
            wSum += w;
        }
        vec4 diffused = acc / wSum;
        dst = mix(dstCenter, diffused, diff * 0.62);
    }

    vec3 brushLab = linearToOklab(srgbToLinear(uColorSrgb));

    // Viscosity controls how strongly carried paint dominates vs clean brush recharge
    float carryFactor = mix(0.72, 1.18, visc);
    float carryWeight = clamp(uWetMix * uCarryAlpha * carryFactor, 0.0, 0.96);
    vec3 mixLab = mix(brushLab, uCarryOklab, carryWeight);

    // Fluid paint drinks more local pigment underneath; thick oil stays tighter & ridges sharply
    if (dst.a > 0.005) {
        vec3 dstStraight = clamp(dst.rgb / dst.a, 0.0, 1.0);
        vec3 dstLab = linearToOklab(srgbToLinear(dstStraight));
        float pullStrength = mix(0.58, 0.30, visc) + diff * 0.22;
        mixLab = mix(mixLab, dstLab, clamp(uWetMix * pullStrength * dst.a, 0.0, 0.78));
    }

    // Subtle watercolor capillary edge pooling when diffusion is high & viscosity is low
    float edgeBand = smoothstep(0.52, 0.88, dist) * (1.0 - smoothstep(0.88, 1.0, dist));
    float pooling = edgeBand * diff * (1.0 - visc * 0.78) * uWetMix;
    mixLab.x = clamp(mixLab.x - pooling * 0.085, 0.0, 1.0);

    vec3 outSrgb = linearToSrgb(clamp(oklabToLinear(mixLab), 0.0, 1.0));
    float outA = stampA + dst.a * (1.0 - stampA);
    vec3 outRgb = outSrgb * stampA + dst.rgb * (1.0 - stampA);
    fragColor = vec4(outRgb, outA);
}
)";

// Eraser shader: outputs alpha mask for GL_ZERO, GL_ONE_MINUS_SRC_ALPHA blending
inline const char* kEraseStampFrag = R"(#version 300 es
precision highp float;

in vec2 vTipUv;
in vec2 vCanvasUv;

uniform sampler2D uTipTex;
uniform float uAlpha;
uniform float uHardness;
uniform int uTipShape;

out vec4 fragColor;

void main() {
    float mask;
    if (uTipShape == 0) {
        vec2 d = (vTipUv - 0.5) * 2.0;
        float dist = length(d);
        float inner = mix(0.0, 0.94, clamp(uHardness, 0.0, 1.0));
        mask = 1.0 - smoothstep(inner, 1.0, dist);
    } else {
        mask = texture(uTipTex, vTipUv).r;
        float gamma = mix(1.45, 0.65, clamp(uHardness, 0.0, 1.0));
        mask = pow(clamp(mask, 0.0, 1.0), gamma);
    }
    float a = mask * uAlpha;
    if (a < 0.001) discard;
    fragColor = vec4(0.0, 0.0, 0.0, a);
}
)";

// Layer composite shader with 12 blend modes (premultiplied RGBA)
inline const char* kCompositeFrag = R"(#version 300 es
precision highp float;

in vec2 vUv;

uniform sampler2D uBottomTex;
uniform sampler2D uTopTex;
uniform float uOpacity;
uniform int uBlendMode;

out vec4 fragColor;

float blendOverlayChannel(float b, float s) {
    return (b <= 0.5) ? (2.0 * b * s) : (1.0 - 2.0 * (1.0 - b) * (1.0 - s));
}

float blendSoftLightChannel(float b, float s) {
    if (s <= 0.5) {
        return b - (1.0 - 2.0 * s) * b * (1.0 - b);
    } else {
        float d = (b <= 0.25) ? (((16.0 * b - 12.0) * b + 4.0) * b) : sqrt(b);
        return b + (2.0 * s - 1.0) * (d - b);
    }
}

vec3 applyBlend(vec3 b, vec3 s, int mode) {
    if (mode == 1) return b * s;                                         // Multiply
    if (mode == 2) return b + s - b * s;                                 // Screen
    if (mode == 3) return vec3(                                          // Overlay
        blendOverlayChannel(b.r, s.r),
        blendOverlayChannel(b.g, s.g),
        blendOverlayChannel(b.b, s.b)
    );
    if (mode == 4) return min(b, s);                                     // Darken
    if (mode == 5) return max(b, s);                                     // Lighten
    if (mode == 6) return vec3(                                          // Color Dodge
        (b.r <= 0.0) ? 0.0 : ((s.r >= 1.0) ? 1.0 : min(1.0, b.r / (1.0 - s.r))),
        (b.g <= 0.0) ? 0.0 : ((s.g >= 1.0) ? 1.0 : min(1.0, b.g / (1.0 - s.g))),
        (b.b <= 0.0) ? 0.0 : ((s.b >= 1.0) ? 1.0 : min(1.0, b.b / (1.0 - s.b)))
    );
    if (mode == 7) return vec3(                                          // Color Burn
        (b.r >= 1.0) ? 1.0 : ((s.r <= 0.0) ? 0.0 : 1.0 - min(1.0, (1.0 - b.r) / s.r)),
        (b.g >= 1.0) ? 1.0 : ((s.g <= 0.0) ? 0.0 : 1.0 - min(1.0, (1.0 - b.g) / s.g)),
        (b.b >= 1.0) ? 1.0 : ((s.b <= 0.0) ? 0.0 : 1.0 - min(1.0, (1.0 - b.b) / s.b))
    );
    if (mode == 8) return vec3(                                          // Hard Light
        blendOverlayChannel(s.r, b.r),
        blendOverlayChannel(s.g, b.g),
        blendOverlayChannel(s.b, b.b)
    );
    if (mode == 9) return vec3(                                          // Soft Light
        blendSoftLightChannel(b.r, s.r),
        blendSoftLightChannel(b.g, s.g),
        blendSoftLightChannel(b.b, s.b)
    );
    if (mode == 10) return abs(b - s);                                   // Difference
    if (mode == 11) return b + s - 2.0 * b * s;                          // Exclusion
    return s;                                                            // Normal
}

void main() {
    vec4 dst = texture(uBottomTex, vUv);
    vec4 src = texture(uTopTex, vUv) * uOpacity;

    if (src.a <= 0.0001) {
        fragColor = dst;
        return;
    }
    if (uBlendMode == 0 || dst.a <= 0.0001) {
        float outA = src.a + dst.a * (1.0 - src.a);
        vec3 outRgb = src.rgb + dst.rgb * (1.0 - src.a);
        fragColor = vec4(outRgb, outA);
        return;
    }

    vec3 cb = clamp(dst.rgb / dst.a, 0.0, 1.0);
    vec3 cs = clamp(src.rgb / src.a, 0.0, 1.0);
    vec3 blended = clamp(applyBlend(cb, cs, uBlendMode), 0.0, 1.0);

    // W3C Porter-Duff premultiplied blend formula
    vec3 outRgb = (1.0 - dst.a) * src.rgb +
                  (1.0 - src.a) * dst.rgb +
                  (dst.a * src.a) * blended;
    float outA = src.a + dst.a * (1.0 - src.a);
    fragColor = vec4(outRgb, outA);
}
)";

// Simple copy shader (used to copy textures cleanly)
inline const char* kCopyFrag = R"(#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D uTex;
out vec4 fragColor;
void main() {
    fragColor = texture(uTex, vUv);
}
)";

// Stroke-level opacity composite shader: combines pre-stroke layer with stroke accumulation buffer.
// uMode: 0 = Normal Brush (source-over), 1 = Eraser (mask alpha cut), 2 = Wet Mix (lerp pre->wet)
inline const char* kStrokeCompositeFrag = R"(#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D uPreStrokeTex;
uniform sampler2D uStrokeTex;
uniform float uOpacity;
uniform int uMode;
out vec4 fragColor;
void main() {
    vec4 pre = texture(uPreStrokeTex, vUv);
    vec4 st = texture(uStrokeTex, vUv);
    float op = clamp(uOpacity, 0.0, 1.0);
    if (uMode == 1) {
        float eraseA = clamp(st.a * op, 0.0, 1.0);
        fragColor = pre * (1.0 - eraseA);
    } else if (uMode == 2) {
        fragColor = mix(pre, st, op);
    } else {
        vec4 s = st * op;
        float outA = s.a + pre.a * (1.0 - s.a);
        vec3 outRgb = s.rgb + pre.rgb * (1.0 - s.a);
        fragColor = vec4(outRgb, outA);
    }
}
)";

// Viewport display shader: renders studio desk, drop shadow, checkerboard, and canvas
inline const char* kDisplayFrag = R"(#version 300 es
precision highp float;

in vec2 vUv;

uniform sampler2D uCanvasTex;
uniform vec2 uViewportSize;
uniform vec2 uCanvasSize;
uniform vec2 uPan;
uniform float uZoom;
uniform float uRotation;
uniform int uShowBgChecker;
uniform vec3 uBgColor;

out vec4 fragColor;

void main() {
    // Convert screen UV (bottom-left) to top-left pixel coordinates
    vec2 screenPx = vec2(vUv.x * uViewportSize.x, (1.0 - vUv.y) * uViewportSize.y);
    vec2 viewCenter = uViewportSize * 0.5;
    vec2 delta = screenPx - viewCenter - uPan;
    float cs = cos(-uRotation);
    float sn = sin(-uRotation);
    vec2 unrot = vec2(delta.x * cs - delta.y * sn, delta.x * sn + delta.y * cs);
    vec2 canvasPx = unrot / uZoom + uCanvasSize * 0.5;

    // Neutral dark studio desk
    vec3 desk = vec3(0.078, 0.078, 0.086);

    bool inside = (canvasPx.x >= 0.0 && canvasPx.x < uCanvasSize.x &&
                   canvasPx.y >= 0.0 && canvasPx.y < uCanvasSize.y);

    if (!inside) {
        // Subtle soft drop shadow around canvas sheet
        vec2 clamped = clamp(canvasPx, vec2(0.0), uCanvasSize);
        float distPx = length((canvasPx - clamped) * uZoom);
        float shadow = exp(-distPx * distPx / 520.0) * 0.42;
        fragColor = vec4(desk * (1.0 - shadow), 1.0);
        return;
    }

    vec2 texUv = vec2(canvasPx.x / uCanvasSize.x, 1.0 - canvasPx.y / uCanvasSize.y);
    vec4 c = texture(uCanvasTex, texUv);

    vec3 bg;
    if (uShowBgChecker == 1) {
        float cell = 16.0;
        vec2 grid = floor(canvasPx / cell);
        float checker = mod(grid.x + grid.y, 2.0);
        bg = mix(vec3(0.76), vec3(0.88), checker);
    } else {
        bg = uBgColor;
    }

    vec3 finalRgb = c.rgb + bg * (1.0 - c.a);

    // Subtle crisp hairline border along canvas edge
    float edgeDist = min(min(canvasPx.x, uCanvasSize.x - canvasPx.x),
                         min(canvasPx.y, uCanvasSize.y - canvasPx.y)) * uZoom;
    if (edgeDist < 1.0) {
        finalRgb = mix(vec3(0.24, 0.24, 0.27), finalRgb, edgeDist);
    }

    fragColor = vec4(finalRgb, 1.0);
}
)";

// Stroke cursor preview ring shader (drawn lightly on screen while adjusting/painting)
inline const char* kCursorFrag = R"(#version 300 es
precision highp float;
in vec2 vUv;
uniform vec2 uViewportSize;
uniform vec2 uCursorPos; // top-left screen pixels
uniform float uCursorRadius;
uniform vec3 uCursorColor;
uniform float uCursorAlpha;
out vec4 fragColor;
void main() {
    vec2 screenPx = vec2(vUv.x * uViewportSize.x, (1.0 - vUv.y) * uViewportSize.y);
    float d = length(screenPx - uCursorPos);
    float ring = abs(d - uCursorRadius);
    float a = (1.0 - smoothstep(0.6, 1.8, ring)) * uCursorAlpha;
    if (a < 0.005) discard;
    fragColor = vec4(uCursorColor, a);
}
)";

} // namespace shaders
} // namespace chroma
