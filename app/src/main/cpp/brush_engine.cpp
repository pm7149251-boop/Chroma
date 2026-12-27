#include "brush_engine.h"

#include <algorithm>
#include <cmath>
#include <cstdint>

namespace chroma {

namespace {

constexpr int kTipRes = 256;
constexpr int kGrainRes = 256;
constexpr float kPi = 3.14159265358979323846f;
constexpr float kHalfPi = kPi * 0.5f;

inline float hash2D(int x, int y, uint32_t seed) {
    uint32_t h = static_cast<uint32_t>(x) * 374761393u +
                 static_cast<uint32_t>(y) * 668265263u +
                 seed * 2246822519u;
    h = (h ^ (h >> 13u)) * 1274126177u;
    h = h ^ (h >> 16u);
    return static_cast<float>(h & 0xFFFFu) / 65535.0f;
}

inline int wrapCoord(int v, int period) {
    int r = v % period;
    return (r < 0) ? (r + period) : r;
}

inline float smoothstep(float edge0, float edge1, float x) {
    float t = std::clamp((x - edge0) / (edge1 - edge0), 0.0f, 1.0f);
    return t * t * (3.0f - 2.0f * t);
}

inline float lerpAngle(float a, float b, float t) {
    float diff = b - a;
    while (diff > kPi) diff -= 2.0f * kPi;
    while (diff < -kPi) diff += 2.0f * kPi;
    return a + diff * t;
}

float valueNoise(float x, float y, uint32_t seed) {
    int xi = static_cast<int>(std::floor(x));
    int yi = static_cast<int>(std::floor(y));
    float xf = x - static_cast<float>(xi);
    float yf = y - static_cast<float>(yi);
    float u = xf * xf * (3.0f - 2.0f * xf);
    float v = yf * yf * (3.0f - 2.0f * yf);

    float a = hash2D(xi, yi, seed);
    float b = hash2D(xi + 1, yi, seed);
    float c = hash2D(xi, yi + 1, seed);
    float d = hash2D(xi + 1, yi + 1, seed);

    return a + (b - a) * u + (c - a) * v + (a - b - c + d) * u * v;
}

// Tileable periodic value noise with integer period for seamless canvas-space grain
float periodicValueNoise(float u, float v, int period, uint32_t seed) {
    float x = u * static_cast<float>(period);
    float y = v * static_cast<float>(period);
    int xi = static_cast<int>(std::floor(x));
    int yi = static_cast<int>(std::floor(y));
    float xf = x - static_cast<float>(xi);
    float yf = y - static_cast<float>(yi);
    float sx = xf * xf * (3.0f - 2.0f * xf);
    float sy = yf * yf * (3.0f - 2.0f * yf);

    int x0 = wrapCoord(xi, period);
    int x1 = wrapCoord(xi + 1, period);
    int y0 = wrapCoord(yi, period);
    int y1 = wrapCoord(yi + 1, period);

    float a = hash2D(x0, y0, seed);
    float b = hash2D(x1, y0, seed);
    float c = hash2D(x0, y1, seed);
    float d = hash2D(x1, y1, seed);

    return a + (b - a) * sx + (c - a) * sy + (a - b - c + d) * sx * sy;
}

float periodicFbm(float u, float v, int basePeriod, uint32_t seed, int octaves = 4) {
    float sum = 0.0f;
    float amp = 0.5f;
    int period = basePeriod;
    float norm = 0.0f;
    for (int i = 0; i < octaves; ++i) {
        sum += amp * periodicValueNoise(u, v, period, seed + static_cast<uint32_t>(i) * 137u);
        norm += amp;
        amp *= 0.5f;
        period *= 2;
    }
    return (norm > 0.0f) ? (sum / norm) : 0.0f;
}

float fbm(float x, float y, uint32_t seed, int octaves = 4) {
    float sum = 0.0f;
    float amp = 0.5f;
    float freq = 1.0f;
    float norm = 0.0f;
    for (int i = 0; i < octaves; ++i) {
        sum += amp * valueNoise(x * freq, y * freq, seed + static_cast<uint32_t>(i) * 101u);
        norm += amp;
        amp *= 0.5f;
        freq *= 2.07f;
    }
    return (norm > 0.0f) ? (sum / norm) : 0.0f;
}

} // namespace

BrushEngine::BrushEngine() = default;
BrushEngine::~BrushEngine() = default;

void BrushEngine::initTextures() {
    releaseTextures();
    glGenTextures(kTipCount, m_tipTextures.data());
    for (int i = 0; i < kTipCount; ++i) {
        generateTipTexture(static_cast<TipShape>(i), m_tipTextures[i]);
    }
    glGenTextures(kGrainCount, m_grainTextures.data());
    for (int i = 0; i < kGrainCount; ++i) {
        generateGrainTexture(static_cast<GrainMode>(i), m_grainTextures[i]);
    }
}

void BrushEngine::releaseTextures() {
    if (m_tipTextures[0] != 0) {
        glDeleteTextures(kTipCount, m_tipTextures.data());
        m_tipTextures.fill(0);
    }
    if (m_grainTextures[0] != 0) {
        glDeleteTextures(kGrainCount, m_grainTextures.data());
        m_grainTextures.fill(0);
    }
}

GLuint BrushEngine::tipTexture(TipShape shape) const {
    int idx = std::clamp(static_cast<int>(shape), 0, kTipCount - 1);
    return m_tipTextures[idx];
}

GLuint BrushEngine::grainTexture(GrainMode mode) const {
    int idx = std::clamp(static_cast<int>(mode), 0, kGrainCount - 1);
    return m_grainTextures[idx];
}

void BrushEngine::generateTipTexture(TipShape shape, GLuint texId) {
    std::vector<uint8_t> data(kTipRes * kTipRes, 0);

    for (int y = 0; y < kTipRes; ++y) {
        for (int x = 0; x < kTipRes; ++x) {
            float u = (static_cast<float>(x) + 0.5f) / static_cast<float>(kTipRes);
            float v = (static_cast<float>(y) + 0.5f) / static_cast<float>(kTipRes);
            float dx = (u - 0.5f) * 2.0f;
            float dy = (v - 0.5f) * 2.0f;
            float dist = std::sqrt(dx * dx + dy * dy);
            float a = 0.0f;

            switch (shape) {
                case TipShape::Round: {
                    a = 1.0f - smoothstep(0.90f, 1.0f, dist);
                    break;
                }
                case TipShape::Flat: {
                    // Beveled squared flat brush for acrylic, gouache, stylized & oil planes
                    float rx = std::max(0.0f, std::abs(dx) - 0.72f);
                    float ry = std::max(0.0f, std::abs(dy) - 0.72f);
                    float rDist = std::sqrt(rx * rx + ry * ry);
                    float mask = 1.0f - smoothstep(0.10f, 0.22f, rDist);
                    // Subtle lengthwise bristle streaks inside flat nib
                    float fiber = 0.84f + 0.16f * fbm(u * 4.0f, v * 34.0f, 61u, 3);
                    float edgeWear = 0.90f + 0.10f * valueNoise(u * 18.0f, v * 18.0f, 89u);
                    a = std::clamp(mask * fiber * edgeWear, 0.0f, 1.0f);
                    break;
                }
                case TipShape::Textured: {
                    // Dry charcoal / pastel tooth
                    float radial = 1.0f - smoothstep(0.18f, 0.96f, dist);
                    float grain = fbm(u * 14.0f, v * 14.0f, 17u, 4);
                    float fine = valueNoise(u * 42.0f, v * 42.0f, 73u);
                    float tooth = grain * 0.65f + fine * 0.35f;
                    a = radial * smoothstep(0.22f, 0.78f, tooth + radial * 0.25f);
                    break;
                }
                case TipShape::Irregular: {
                    // Painterly irregular gouache dab with organic lobes
                    float angle = std::atan2(dy, dx);
                    float wobble = 0.72f +
                        0.12f * std::sin(angle * 3.0f + 0.6f) +
                        0.08f * std::cos(angle * 5.0f - 1.1f) +
                        0.06f * std::sin(angle * 7.0f + 2.3f);
                    float n = fbm(u * 9.0f, v * 9.0f, 131u, 4);
                    float edge = wobble + (n - 0.5f) * 0.28f;
                    float shapeMask = 1.0f - smoothstep(edge - 0.14f, edge + 0.04f, dist);
                    float internalTex = 0.70f + 0.30f * fbm(u * 18.0f, v * 18.0f, 211u, 3);
                    a = shapeMask * internalTex;
                    break;
                }
                case TipShape::Bristle: {
                    // Multi-fiber oval oil/acrylic bristle tuft oriented along +X
                    float ex = dx / 0.88f;
                    float ey = dy / 0.62f;
                    float ellDist = std::sqrt(ex * ex + ey * ey);
                    float envelope = 1.0f - smoothstep(0.55f, 1.0f, ellDist);
                    float strands = 0.0f;
                    constexpr int kCount = 26;
                    for (int i = 0; i < kCount; ++i) {
                        float t = (static_cast<float>(i) + 0.5f) / static_cast<float>(kCount);
                        float cy = (t - 0.5f) * 1.15f + (hash2D(i, 3, 409u) - 0.5f) * 0.06f;
                        float cx = (hash2D(i, 7, 409u) - 0.5f) * 0.35f;
                        float rx = 0.42f + hash2D(i, 11, 409u) * 0.42f;
                        float ry = 0.042f + hash2D(i, 13, 409u) * 0.055f;
                        float sx = (dx - cx) / rx;
                        float sy = (dy - cy) / ry;
                        float d = std::sqrt(sx * sx + sy * sy);
                        float w = 0.55f + hash2D(i, 19, 409u) * 0.45f;
                        float dot = (1.0f - smoothstep(0.25f, 1.0f, d)) * w;
                        strands = std::max(strands, dot);
                    }
                    float tipNoise = 0.82f + 0.18f * valueNoise(u * 28.0f, v * 10.0f, 503u);
                    a = std::clamp(strands * envelope * tipNoise, 0.0f, 1.0f);
                    break;
                }
                case TipShape::Watercolor: {
                    // Feathered organic watercolor bloom dab (soft center, irregular cloud perimeter)
                    float angle = std::atan2(dy, dx);
                    float lobe = 0.76f +
                        0.11f * std::sin(angle * 4.0f + 0.9f) +
                        0.07f * std::cos(angle * 6.0f - 0.4f);
                    float warp = fbm(u * 7.0f, v * 7.0f, 613u, 4);
                    float edge = lobe + (warp - 0.5f) * 0.34f;
                    float mask = 1.0f - smoothstep(edge - 0.32f, edge + 0.05f, dist);
                    float cloud = 0.62f + 0.38f * fbm(u * 12.0f, v * 12.0f, 719u, 3);
                    // Gentle soft interior bloom lift without hard stamp rings
                    float softRim = 1.0f + 0.16f * smoothstep(0.35f, edge * 0.85f, dist) *
                                    (1.0f - smoothstep(edge * 0.85f, edge + 0.04f, dist));
                    a = std::clamp(mask * cloud * softRim, 0.0f, 1.0f);
                    break;
                }
                case TipShape::DryRake: {
                    // Sparse split dry-brush streaks for hair, foliage, scumbling, textured dry media
                    float envelope = 1.0f - smoothstep(0.42f, 0.98f, dist);
                    float streaks = 0.0f;
                    constexpr int kTufts = 14;
                    for (int i = 0; i < kTufts; ++i) {
                        float cy = (hash2D(i, 5, 823u) - 0.5f) * 1.48f;
                        float cx = (hash2D(i, 9, 823u) - 0.5f) * 0.55f;
                        float rx = 0.38f + hash2D(i, 17, 823u) * 0.36f;
                        float ry = 0.025f + hash2D(i, 23, 823u) * 0.058f;
                        float sx = (dx - cx) / rx;
                        float sy = (dy - cy) / ry;
                        float d = std::sqrt(sx * sx + sy * sy);
                        float w = 0.50f + hash2D(i, 29, 823u) * 0.50f;
                        float tuft = (1.0f - smoothstep(0.15f, 1.0f, d)) * w;
                        streaks = std::max(streaks, tuft);
                    }
                    float dryGap = smoothstep(0.28f, 0.72f, valueNoise(u * 26.0f, v * 16.0f, 881u));
                    a = std::clamp(streaks * envelope * (0.45f + 0.55f * dryGap), 0.0f, 1.0f);
                    break;
                }
                case TipShape::Atmospheric: {
                    // Soft speckled mist / cloud stipple for atmospheric washes & soft illustration
                    float radial = 1.0f - smoothstep(0.05f, 0.98f, dist);
                    float falloff = radial * radial;
                    float mist = fbm(u * 6.0f, v * 6.0f, 947u, 3);
                    float speckle = 0.0f;
                    constexpr int kDots = 34;
                    for (int i = 0; i < kDots; ++i) {
                        float px = (hash2D(i, 1, 991u) - 0.5f) * 1.55f;
                        float py = (hash2D(i, 2, 991u) - 0.5f) * 1.55f;
                        float rad = 0.055f + hash2D(i, 3, 991u) * 0.14f;
                        float d = std::hypot(dx - px, dy - py) / rad;
                        float dot = (1.0f - smoothstep(0.0f, 1.0f, d)) * (0.45f + 0.55f * hash2D(i, 4, 991u));
                        speckle = std::max(speckle, dot);
                    }
                    a = std::clamp(falloff * (mist * 0.65f + speckle * 0.72f), 0.0f, 1.0f);
                    break;
                }
            }

            data[y * kTipRes + x] = static_cast<uint8_t>(std::clamp(a * 255.0f, 0.0f, 255.0f));
        }
    }

    glBindTexture(GL_TEXTURE_2D, texId);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_R8, kTipRes, kTipRes, 0, GL_RED, GL_UNSIGNED_BYTE, data.data());
    glGenerateMipmap(GL_TEXTURE_2D);
    glPixelStorei(GL_UNPACK_ALIGNMENT, 4);
    glBindTexture(GL_TEXTURE_2D, 0);
}

void BrushEngine::generateGrainTexture(GrainMode mode, GLuint texId) {
    std::vector<uint8_t> data(kGrainRes * kGrainRes, 255);

    for (int y = 0; y < kGrainRes; ++y) {
        for (int x = 0; x < kGrainRes; ++x) {
            float u = (static_cast<float>(x) + 0.5f) / static_cast<float>(kGrainRes);
            float v = (static_cast<float>(y) + 0.5f) / static_cast<float>(kGrainRes);
            float g = 1.0f;

            switch (mode) {
                case GrainMode::Paper: {
                    // Cold-press watercolor / drawing paper tooth (organic periodic hills & valleys)
                    float coarse = periodicFbm(u, v, 10, 1103u, 4);
                    float fine = periodicFbm(u, v, 32, 1217u, 3);
                    float pit = periodicValueNoise(u, v, 64, 1301u);
                    float raw = coarse * 0.50f + fine * 0.34f + pit * 0.16f;
                    g = smoothstep(0.18f, 0.86f, raw);
                    break;
                }
                case GrainMode::Canvas: {
                    // Woven artist linen canvas (warp + weft threads with natural slub variation)
                    float warpPhase = u * 22.0f * 2.0f * kPi;
                    float weftPhase = v * 22.0f * 2.0f * kPi;
                    float slubX = periodicFbm(u, v, 8, 1429u, 3);
                    float warp = 0.5f + 0.5f * std::sin(warpPhase + slubX * 0.9f);
                    float weft = 0.5f + 0.5f * std::sin(weftPhase + (1.0f - slubX) * 0.9f);
                    // Alternating over/under weave modulation
                    float cellX = std::floor(u * 22.0f);
                    float cellY = std::floor(v * 22.0f);
                    float parity = std::fmod(cellX + cellY, 2.0f);
                    float weave = (parity < 0.5f) ? (warp * 0.72f + weft * 0.28f) : (weft * 0.72f + warp * 0.28f);
                    float tooth = periodicFbm(u, v, 28, 1511u, 3);
                    g = std::clamp(weave * 0.68f + tooth * 0.32f, 0.0f, 1.0f);
                    g = smoothstep(0.14f, 0.92f, g);
                    break;
                }
                case GrainMode::Stipple: {
                    // Fine mineral / dry-media grit
                    float fine = periodicValueNoise(u, v, 48, 1609u);
                    float finer = periodicValueNoise(u, v, 96, 1721u);
                    float clumping = periodicFbm(u, v, 14, 1847u, 3);
                    float raw = finer * 0.45f + fine * 0.30f + clumping * 0.25f;
                    g = smoothstep(0.28f, 0.76f, raw);
                    break;
                }
            }

            data[y * kGrainRes + x] = static_cast<uint8_t>(std::clamp(g * 255.0f, 0.0f, 255.0f));
        }
    }

    glBindTexture(GL_TEXTURE_2D, texId);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_REPEAT);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_REPEAT);
    glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_R8, kGrainRes, kGrainRes, 0, GL_RED, GL_UNSIGNED_BYTE, data.data());
    glGenerateMipmap(GL_TEXTURE_2D);
    glPixelStorei(GL_UNPACK_ALIGNMENT, 4);
    glBindTexture(GL_TEXTURE_2D, 0);
}

StampPoint BrushEngine::makeStamp(float x, float y, float pressure, float tilt,
                                  float orientation, float angle, float taperFactor,
                                  const BrushParams& params) {
    uint32_t idx = m_stampIndex++;
    float rScatter = hash2D(static_cast<int>(idx), 17, 911u) * 2.0f - 1.0f;
    float rSize = hash2D(static_cast<int>(idx), 31, 977u);
    float rAngle = hash2D(static_cast<int>(idx), 53, 1031u) * 2.0f - 1.0f;
    float rLight = hash2D(static_cast<int>(idx), 71, 1093u) * 2.0f - 1.0f;
    float rHue = hash2D(static_cast<int>(idx), 83, 1151u) * 2.0f - 1.0f;

    float p = std::clamp(pressure, 0.05f, 1.0f);
    float tiltNorm = std::clamp(tilt / kHalfPi, 0.0f, 1.0f);
    float tiltSizeBoost = (params.tipShape == TipShape::Round)
        ? (1.0f + tiltNorm * 0.25f)
        : (1.0f + tiltNorm * 0.65f);
    float tiltAlphaScale = 1.0f - tiltNorm * 0.28f;

    float sizeFactor = 0.18f + 0.82f * p;
    float alphaFactor = 1.0f;
    if (params.pressureMode == PressureMode::FlowAndSize) {
        sizeFactor = 0.22f + 0.78f * p;
        alphaFactor = std::pow(p, 0.85f);
    }

    // Touch-first velocity dynamics: works naturally with finger input where pressure == 1.0
    float velDyn = std::clamp(params.velocityDynamics, -1.0f, 1.0f);
    float velSizeScale = 1.0f;
    float velAlphaScale = 1.0f;
    float grainBoost = 0.0f;
    if (std::abs(velDyn) > 0.005f) {
        // Negative velocityDynamics = ink/dry media (faster -> thinner, lighter, drier skip)
        // Positive velocityDynamics = loose/wash (faster -> wider, expressive stroke)
        velSizeScale = std::clamp(1.0f + velDyn * m_normSpeed * 0.58f, 0.36f, 1.65f);
        if (velDyn < 0.0f) {
            velAlphaScale = std::clamp(1.0f + velDyn * m_normSpeed * 0.36f, 0.55f, 1.0f);
            grainBoost = std::clamp((-velDyn) * m_normSpeed * 0.55f, 0.0f, 0.55f);
        } else {
            velAlphaScale = std::clamp(1.0f - velDyn * m_normSpeed * 0.20f, 0.75f, 1.0f);
        }
    }

    // Natural start/end stroke taper
    float taperAmt = std::clamp(params.taper, 0.0f, 1.0f);
    float taperSize = 1.0f - taperAmt * (1.0f - taperFactor) * 0.78f;
    float taperAlpha = 1.0f - taperAmt * (1.0f - taperFactor) * 0.42f;

    float sizeJit = std::clamp(params.sizeJitter, 0.0f, 1.0f);
    float jitterScale = 1.0f - sizeJit * 0.72f * rSize;
    float stampSize = std::max(1.5f,
        params.size * sizeFactor * tiltSizeBoost * velSizeScale * taperSize * jitterScale);
    // Flow per stamp; Opacity is applied once across the entire stroke FBO.
    float stampAlpha = std::clamp(
        params.flow * alphaFactor * tiltAlphaScale * velAlphaScale * taperAlpha,
        0.008f, 1.0f);

    float finalAngle = params.followDirection ? angle : 0.0f;
    if (tiltNorm > 0.12f) {
        float tiltBlend = std::clamp((tiltNorm - 0.12f) * 1.4f, 0.0f, 0.75f);
        finalAngle = lerpAngle(finalAngle, orientation - kHalfPi, tiltBlend);
    }

    float angJit = std::clamp(params.angleJitter, 0.0f, 1.0f);
    if (angJit > 0.001f) {
        finalAngle += rAngle * kPi * angJit;
    } else if (params.tipShape == TipShape::Irregular || params.tipShape == TipShape::Watercolor) {
        finalAngle += std::sin(x * 0.13f + y * 0.17f) * kPi * 0.25f;
    }

    float scatterAmt = std::clamp(params.scatter, 0.0f, 1.0f);
    float sx = x;
    float sy = y;
    if (scatterAmt > 0.001f) {
        float perpX = -std::sin(angle);
        float perpY = std::cos(angle);
        float offset = rScatter * params.size * 1.25f * scatterAmt;
        sx += perpX * offset;
        sy += perpY * offset;
    }

    float colJit = std::clamp(params.colorJitter, 0.0f, 1.0f);
    float lightShift = rLight * colJit * 0.10f;
    float hueShift = rHue * colJit * 0.38f; // radians in OKLab a/b plane

    float roundness = std::clamp(params.roundness, 0.15f, 1.0f);
    return {sx, sy, stampSize, stampAlpha, finalAngle, roundness, tiltNorm,
            grainBoost, lightShift, hueShift};
}

void BrushEngine::beginStroke(float x, float y, float pressure, float tilt, float orientation,
                              int64_t timeMs, float zoom, const BrushParams& params) {
    (void)zoom;
    (void)params;
    m_active = true;
    m_didMove = false;
    m_angleInitialized = false;
    m_stampIndex = 0;
    float p = std::clamp(pressure, 0.05f, 1.0f);
    float t = std::clamp(tilt, 0.0f, kHalfPi);
    m_stabilized = {x, y, p, t, orientation};
    m_prevStabilized = m_stabilized;
    m_prevMid = m_stabilized;
    m_lastRaw = m_stabilized;
    m_lastEmitted = m_stabilized;
    m_distAccum = 0.0f;
    m_totalLength = 0.0f;
    m_lastAngle = 0.0f;
    m_normSpeed = 0.0f;
    m_lastTimeMs = timeMs;
}

void BrushEngine::appendInterpolated(const RawPoint& target, float taperEndScale,
                                     const BrushParams& params,
                                     std::vector<StampPoint>& outStamps) {
    float dx = target.x - m_lastEmitted.x;
    float dy = target.y - m_lastEmitted.y;
    float segLen = std::sqrt(dx * dx + dy * dy);
    if (segLen < 0.01f) return;

    float angle = std::atan2(dy, dx);
    if (segLen > 0.35f) {
        if (!m_angleInitialized) {
            m_lastAngle = angle;
            m_angleInitialized = true;
        } else {
            m_lastAngle = lerpAngle(m_lastAngle, angle, 0.45f);
        }
    }

    float spacingFrac = std::clamp(params.spacing, 0.01f, 0.80f);
    float baseStep = std::max(0.8f, params.size * spacingFrac);
    float startRampLen = std::max(14.0f, params.size * 2.2f);
    float cursor = baseStep - m_distAccum;

    while (cursor <= segLen) {
        float t = std::clamp(cursor / segLen, 0.0f, 1.0f);
        float px = m_lastEmitted.x + dx * t;
        float py = m_lastEmitted.y + dy * t;
        float pp = m_lastEmitted.pressure + (target.pressure - m_lastEmitted.pressure) * t;
        float pt = m_lastEmitted.tilt + (target.tilt - m_lastEmitted.tilt) * t;
        float po = lerpAngle(m_lastEmitted.orientation, target.orientation, t);

        float distSoFar = m_totalLength + cursor;
        float startTaper = smoothstep(0.0f, startRampLen, distSoFar);
        float endTaper = (taperEndScale < 1.0f) ? (1.0f - (1.0f - taperEndScale) * t) : 1.0f;
        float taperFactor = std::min(startTaper, endTaper);

        outStamps.push_back(makeStamp(px, py, pp, pt, po, m_lastAngle, taperFactor, params));
        cursor += baseStep;
    }

    m_totalLength += segLen;
    m_distAccum = segLen - (cursor - baseStep);
    m_lastEmitted = target;
}

std::vector<StampPoint> BrushEngine::moveStroke(float x, float y, float pressure, float tilt,
                                                float orientation, int64_t timeMs, float zoom,
                                                const BrushParams& params) {
    std::vector<StampPoint> stamps;
    if (!m_active) return stamps;

    float p = std::clamp(pressure, 0.05f, 1.0f);
    float tVal = std::clamp(tilt, 0.0f, kHalfPi);
    RawPoint raw{x, y, p, tVal, orientation};

    // Track screen-normalized pointer speed for consistent velocity response across zoom levels
    float dtSec = (m_lastTimeMs > 0 && timeMs > m_lastTimeMs)
        ? std::clamp(static_cast<float>(timeMs - m_lastTimeMs) * 0.001f, 0.002f, 0.12f)
        : 0.016f;
    m_lastTimeMs = timeMs;
    float rawMovePx = std::hypot(raw.x - m_lastRaw.x, raw.y - m_lastRaw.y) * std::max(0.15f, zoom);
    float instantSpeed = std::clamp((rawMovePx / dtSec) / 1600.0f, 0.0f, 1.0f);
    m_normSpeed += (instantSpeed - m_normSpeed) * 0.28f;

    m_lastRaw = raw;

    // Emit initial dab on very first motion so short strokes feel immediate
    if (!m_didMove) {
        m_didMove = true;
        float initialTaper = (params.taper > 0.01f) ? 0.20f : 1.0f;
        stamps.push_back(makeStamp(m_stabilized.x, m_stabilized.y, m_stabilized.pressure,
                                   m_stabilized.tilt, m_stabilized.orientation,
                                   m_lastAngle, initialTaper, params));
    }

    float stab = std::clamp(params.stabilization, 0.0f, 1.0f);
    float follow = 1.0f - stab * stab * 0.88f;
    float pFollow = 1.0f - stab * 0.50f;

    m_prevStabilized = m_stabilized;
    m_stabilized.x += (raw.x - m_stabilized.x) * follow;
    m_stabilized.y += (raw.y - m_stabilized.y) * follow;
    m_stabilized.pressure += (raw.pressure - m_stabilized.pressure) * pFollow;
    m_stabilized.tilt += (raw.tilt - m_stabilized.tilt) * pFollow;
    m_stabilized.orientation = lerpAngle(m_stabilized.orientation, raw.orientation, pFollow);

    RawPoint mid{
        (m_prevStabilized.x + m_stabilized.x) * 0.5f,
        (m_prevStabilized.y + m_stabilized.y) * 0.5f,
        (m_prevStabilized.pressure + m_stabilized.pressure) * 0.5f,
        (m_prevStabilized.tilt + m_stabilized.tilt) * 0.5f,
        lerpAngle(m_prevStabilized.orientation, m_stabilized.orientation, 0.5f)
    };

    if (stab <= 0.02f) {
        appendInterpolated(m_stabilized, 1.0f, params, stamps);
    } else {
        float dist = std::hypot(mid.x - m_prevMid.x, mid.y - m_prevMid.y);
        int subdivs = std::clamp(static_cast<int>(dist / 3.0f), 2, 10);
        for (int i = 1; i <= subdivs; ++i) {
            float u = static_cast<float>(i) / static_cast<float>(subdivs);
            float iu = 1.0f - u;
            RawPoint interp{
                iu * iu * m_prevMid.x + 2.0f * iu * u * m_prevStabilized.x + u * u * mid.x,
                iu * iu * m_prevMid.y + 2.0f * iu * u * m_prevStabilized.y + u * u * mid.y,
                std::clamp(iu * iu * m_prevMid.pressure + 2.0f * iu * u * m_prevStabilized.pressure + u * u * mid.pressure, 0.05f, 1.0f),
                std::clamp(iu * iu * m_prevMid.tilt + 2.0f * iu * u * m_prevStabilized.tilt + u * u * mid.tilt, 0.0f, kHalfPi),
                lerpAngle(m_prevMid.orientation, mid.orientation, u)
            };
            appendInterpolated(interp, 1.0f, params, stamps);
        }
    }
    m_prevMid = mid;

    return stamps;
}

std::vector<StampPoint> BrushEngine::endStroke(float zoom, const BrushParams& params) {
    (void)zoom;
    std::vector<StampPoint> stamps;
    if (!m_active) return stamps;

    if (!m_didMove) {
        stamps.push_back(makeStamp(m_stabilized.x, m_stabilized.y, m_stabilized.pressure,
                                   m_stabilized.tilt, m_stabilized.orientation,
                                   m_lastAngle, 1.0f, params));
    } else {
        float endScale = (params.taper > 0.01f) ? (1.0f - params.taper * 0.72f) : 1.0f;
        appendInterpolated(m_stabilized, endScale, params, stamps);
        float catchup = 1.0f - std::clamp(params.stabilization, 0.0f, 1.0f) * 0.25f;
        RawPoint tail{
            m_stabilized.x + (m_lastRaw.x - m_stabilized.x) * catchup,
            m_stabilized.y + (m_lastRaw.y - m_stabilized.y) * catchup,
            m_lastRaw.pressure,
            m_lastRaw.tilt,
            m_lastRaw.orientation
        };
        float tailScale = (params.taper > 0.01f) ? 0.08f : 1.0f;
        appendInterpolated(tail, tailScale, params, stamps);
    }

    m_active = false;
    m_didMove = false;
    return stamps;
}

} // namespace chroma
