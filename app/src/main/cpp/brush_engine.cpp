#include "brush_engine.h"

#include <algorithm>
#include <cmath>
#include <cstdint>

namespace chroma {

namespace {

constexpr int kTipRes = 256;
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
    glGenTextures(4, m_tipTextures.data());
    generateTipTexture(TipShape::HardRound, m_tipTextures[0]);
    generateTipTexture(TipShape::Textured, m_tipTextures[1]);
    generateTipTexture(TipShape::Irregular, m_tipTextures[2]);
    generateTipTexture(TipShape::Bristle, m_tipTextures[3]);
}

void BrushEngine::releaseTextures() {
    if (m_tipTextures[0] != 0) {
        glDeleteTextures(4, m_tipTextures.data());
        m_tipTextures.fill(0);
    }
}

GLuint BrushEngine::tipTexture(TipShape shape) const {
    int idx = std::clamp(static_cast<int>(shape), 0, 3);
    return m_tipTextures[idx];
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
                case TipShape::HardRound: {
                    a = 1.0f - smoothstep(0.90f, 1.0f, dist);
                    break;
                }
                case TipShape::Textured: {
                    // Dry charcoal / paper grain tip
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

StampPoint BrushEngine::makeStamp(float x, float y, float pressure, float tilt,
                                  float orientation, float angle,
                                  const BrushParams& params) {
    uint32_t idx = m_stampIndex++;
    float rScatter = hash2D(static_cast<int>(idx), 17, 911u) * 2.0f - 1.0f;
    float rSize = hash2D(static_cast<int>(idx), 31, 977u);
    float rAngle = hash2D(static_cast<int>(idx), 53, 1031u) * 2.0f - 1.0f;

    float p = std::clamp(pressure, 0.05f, 1.0f);
    float tiltNorm = std::clamp(tilt / kHalfPi, 0.0f, 1.0f);
    // Natural stylus tilt shading: widens stroke slightly & softens density at steep tilt
    float tiltSizeBoost = (params.tipShape == TipShape::HardRound)
        ? (1.0f + tiltNorm * 0.25f)
        : (1.0f + tiltNorm * 0.65f);
    float tiltAlphaScale = 1.0f - tiltNorm * 0.28f;

    float sizeFactor = 0.18f + 0.82f * p;
    float alphaFactor = 1.0f;

    if (params.pressureMode == PressureMode::FlowAndSize) {
        sizeFactor = 0.22f + 0.78f * p;
        // Soft natural buildup response to pen pressure
        alphaFactor = std::pow(p, 0.85f);
    }

    float sizeJit = std::clamp(params.sizeJitter, 0.0f, 1.0f);
    float jitterScale = 1.0f - sizeJit * 0.72f * rSize;
    float stampSize = std::max(1.5f, params.size * sizeFactor * tiltSizeBoost * jitterScale);
    // Use Flow (not Opacity!) per stamp; Opacity is applied once across the entire stroke FBO.
    float stampAlpha = std::clamp(params.flow * alphaFactor * tiltAlphaScale, 0.008f, 1.0f);

    float finalAngle = params.followDirection ? angle : 0.0f;
    // Blend toward physical stylus azimuth/orientation when tilted
    if (tiltNorm > 0.12f) {
        float tiltBlend = std::clamp((tiltNorm - 0.12f) * 1.4f, 0.0f, 0.75f);
        finalAngle = lerpAngle(finalAngle, orientation - kHalfPi, tiltBlend);
    }

    float angJit = std::clamp(params.angleJitter, 0.0f, 1.0f);
    if (angJit > 0.001f) {
        finalAngle += rAngle * kPi * angJit;
    } else if (params.tipShape == TipShape::Irregular) {
        finalAngle += std::sin(x * 0.13f + y * 0.17f) * kPi * 0.25f;
    }

    float scatterAmt = std::clamp(params.scatter, 0.0f, 1.0f);
    float sx = x;
    float sy = y;
    if (scatterAmt > 0.001f) {
        float perpX = -std::sin(angle);
        float perpY = std::cos(angle);
        float offset = rScatter * params.size * 1.15f * scatterAmt;
        sx += perpX * offset;
        sy += perpY * offset;
    }

    return {sx, sy, stampSize, stampAlpha, finalAngle, tiltNorm};
}

void BrushEngine::beginStroke(float x, float y, float pressure, float tilt, float orientation,
                              const BrushParams& params) {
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
    m_lastAngle = 0.0f;
}

void BrushEngine::appendInterpolated(const RawPoint& target, const BrushParams& params,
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

    float spacingFrac = std::clamp(params.spacing, 0.01f, 0.15f);
    float baseStep = std::max(0.8f, params.size * spacingFrac);
    float cursor = baseStep - m_distAccum;

    while (cursor <= segLen) {
        float t = std::clamp(cursor / segLen, 0.0f, 1.0f);
        float px = m_lastEmitted.x + dx * t;
        float py = m_lastEmitted.y + dy * t;
        float pp = m_lastEmitted.pressure + (target.pressure - m_lastEmitted.pressure) * t;
        float pt = m_lastEmitted.tilt + (target.tilt - m_lastEmitted.tilt) * t;
        float po = lerpAngle(m_lastEmitted.orientation, target.orientation, t);
        outStamps.push_back(makeStamp(px, py, pp, pt, po, m_lastAngle, params));
        cursor += baseStep;
    }

    m_distAccum = segLen - (cursor - baseStep);
    m_lastEmitted = target;
}

std::vector<StampPoint> BrushEngine::moveStroke(float x, float y, float pressure, float tilt,
                                                float orientation, const BrushParams& params) {
    std::vector<StampPoint> stamps;
    if (!m_active) return stamps;

    float p = std::clamp(pressure, 0.05f, 1.0f);
    float tVal = std::clamp(tilt, 0.0f, kHalfPi);
    RawPoint raw{x, y, p, tVal, orientation};
    m_lastRaw = raw;

    // Emit initial dab on very first motion so short strokes never feel delayed
    if (!m_didMove) {
        m_didMove = true;
        stamps.push_back(makeStamp(m_stabilized.x, m_stabilized.y, m_stabilized.pressure,
                                   m_stabilized.tilt, m_stabilized.orientation,
                                   m_lastAngle, params));
    }

    // Streamline EMA stabilization:
    // Off (0.0) -> immediate 1.0 tracking; High (1.0) -> silky 0.12 glide
    float stab = std::clamp(params.stabilization, 0.0f, 1.0f);
    float follow = 1.0f - stab * stab * 0.88f;
    float pFollow = 1.0f - stab * 0.50f;

    m_prevStabilized = m_stabilized;
    m_stabilized.x += (raw.x - m_stabilized.x) * follow;
    m_stabilized.y += (raw.y - m_stabilized.y) * follow;
    m_stabilized.pressure += (raw.pressure - m_stabilized.pressure) * pFollow;
    m_stabilized.tilt += (raw.tilt - m_stabilized.tilt) * pFollow;
    m_stabilized.orientation = lerpAngle(m_stabilized.orientation, raw.orientation, pFollow);

    // Monotonic quadratic Bezier midpoint smoothing (zero backtracking or overshoot)
    RawPoint mid{
        (m_prevStabilized.x + m_stabilized.x) * 0.5f,
        (m_prevStabilized.y + m_stabilized.y) * 0.5f,
        (m_prevStabilized.pressure + m_stabilized.pressure) * 0.5f,
        (m_prevStabilized.tilt + m_stabilized.tilt) * 0.5f,
        lerpAngle(m_prevStabilized.orientation, m_stabilized.orientation, 0.5f)
    };

    if (stab <= 0.02f) {
        appendInterpolated(m_stabilized, params, stamps);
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
            appendInterpolated(interp, params, stamps);
        }
    }
    m_prevMid = mid;

    return stamps;
}

std::vector<StampPoint> BrushEngine::endStroke(const BrushParams& params) {
    std::vector<StampPoint> stamps;
    if (!m_active) return stamps;

    if (!m_didMove) {
        stamps.push_back(makeStamp(m_stabilized.x, m_stabilized.y, m_stabilized.pressure,
                                   m_stabilized.tilt, m_stabilized.orientation,
                                   m_lastAngle, params));
    } else {
        appendInterpolated(m_stabilized, params, stamps);
        float catchup = 1.0f - std::clamp(params.stabilization, 0.0f, 1.0f) * 0.25f;
        RawPoint tail{
            m_stabilized.x + (m_lastRaw.x - m_stabilized.x) * catchup,
            m_stabilized.y + (m_lastRaw.y - m_stabilized.y) * catchup,
            m_lastRaw.pressure,
            m_lastRaw.tilt,
            m_lastRaw.orientation
        };
        appendInterpolated(tail, params, stamps);
    }

    m_active = false;
    m_didMove = false;
    return stamps;
}

} // namespace chroma
