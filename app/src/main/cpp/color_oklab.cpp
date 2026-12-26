#include "color_oklab.h"

#include <algorithm>
#include <cctype>
#include <cmath>
#include <cstring>

namespace chroma {

namespace {
constexpr float kPi = 3.14159265358979323846f;
constexpr float kRadToDeg = 180.0f / kPi;
constexpr float kDegToRad = kPi / 180.0f;

inline RGB clamp01(RGB c) {
    return {
        std::clamp(c.r, 0.0f, 1.0f),
        std::clamp(c.g, 0.0f, 1.0f),
        std::clamp(c.b, 0.0f, 1.0f)
    };
}

inline uint8_t toByte(float v) {
    return static_cast<uint8_t>(std::clamp(std::lround(v * 255.0f), 0L, 255L));
}

inline int hexDigit(char ch) {
    if (ch >= '0' && ch <= '9') return ch - '0';
    if (ch >= 'a' && ch <= 'f') return 10 + (ch - 'a');
    if (ch >= 'A' && ch <= 'F') return 10 + (ch - 'A');
    return -1;
}

inline void writeRgbaPx(uint8_t* dst, RGB srgb, uint8_t a = 255) {
    dst[0] = toByte(srgb.r);
    dst[1] = toByte(srgb.g);
    dst[2] = toByte(srgb.b);
    dst[3] = a;
}

} // namespace

float srgbToLinear(float c) {
    c = std::clamp(c, 0.0f, 1.0f);
    if (c <= 0.04045f) return c / 12.92f;
    return std::pow((c + 0.055f) / 1.055f, 2.4f);
}

float linearToSrgb(float c) {
    c = std::clamp(c, 0.0f, 1.0f);
    if (c <= 0.0031308f) return c * 12.92f;
    return 1.055f * std::pow(c, 1.0f / 2.4f) - 0.055f;
}

bool isLinearInSrgb(RGB c) {
    return c.r >= -0.0005f && c.r <= 1.0005f &&
           c.g >= -0.0005f && c.g <= 1.0005f &&
           c.b >= -0.0005f && c.b <= 1.0005f;
}

// Björn Ottosson OKLab matrices
OKLab linearSrgbToOklab(RGB c) {
    float l = 0.4122214708f * c.r + 0.5363325363f * c.g + 0.0514459929f * c.b;
    float m = 0.2119034982f * c.r + 0.6806995451f * c.g + 0.1073969566f * c.b;
    float s = 0.0883024619f * c.r + 0.2817188376f * c.g + 0.6299787005f * c.b;

    float l_ = std::cbrt(l);
    float m_ = std::cbrt(m);
    float s_ = std::cbrt(s);

    return {
        0.2104542553f * l_ + 0.7936177850f * m_ - 0.0040720468f * s_,
        1.9779984951f * l_ - 2.4285922050f * m_ + 0.4505937099f * s_,
        0.0259040371f * l_ + 0.7827717662f * m_ - 0.8086757660f * s_,
    };
}

RGB oklabToLinearSrgb(OKLab c) {
    float l_ = c.L + 0.3963377774f * c.a + 0.2158037573f * c.b;
    float m_ = c.L - 0.1055613458f * c.a - 0.0638541728f * c.b;
    float s_ = c.L - 0.0894841775f * c.a - 1.2914855480f * c.b;

    float l = l_ * l_ * l_;
    float m = m_ * m_ * m_;
    float s = s_ * s_ * s_;

    return {
        +4.0767416621f * l - 3.3077115913f * m + 0.2309699292f * s,
        -1.2684380046f * l + 2.6097574011f * m - 0.3413193965f * s,
        -0.0041960863f * l - 0.7034186147f * m + 1.7076147010f * s,
    };
}

bool isOklabInSrgbGamut(OKLab c) {
    float cl = std::clamp(c.L, 0.0f, 1.0f);
    if (cl <= 0.0f || cl >= 1.0f) return true;
    return isLinearInSrgb(oklabToLinearSrgb({cl, c.a, c.b}));
}

bool isOklchInSrgbGamut(OKLCH c) {
    return isOklabInSrgbGamut(oklchToOklab(c));
}

float maxChromaInSrgb(float L, float hDeg) {
    float cl = std::clamp(L, 0.0f, 1.0f);
    if (cl <= 0.0f || cl >= 1.0f) return 0.0f;
    float rad = hDeg * kDegToRad;
    float cosH = std::cos(rad);
    float sinH = std::sin(rad);
    float lo = 0.0f;
    float hi = kMaxChroma;
    for (int i = 0; i < 14; ++i) {
        float mid = 0.5f * (lo + hi);
        if (isLinearInSrgb(oklabToLinearSrgb({cl, mid * cosH, mid * sinH}))) {
            lo = mid;
        } else {
            hi = mid;
        }
    }
    return lo;
}

void getOklabAxisRange(float L, float fixedVal, int axis, float& outMin, float& outMax) {
    float cl = std::clamp(L, 0.0f, 1.0f);
    if (cl <= 0.0f || cl >= 1.0f) {
        outMin = 0.0f;
        outMax = 0.0f;
        return;
    }
    auto inGamut = [&](float v) {
        OKLab lab = (axis == 1) ? OKLab{cl, v, fixedVal} : OKLab{cl, fixedVal, v};
        return isLinearInSrgb(oklabToLinearSrgb(lab));
    };

    constexpr int kSamples = 64;
    float firstValid = 0.0f;
    float lastValid = 0.0f;
    bool found = false;
    float step = (kMaxAB * 2.0f) / static_cast<float>(kSamples);

    for (int i = 0; i <= kSamples; ++i) {
        float v = -kMaxAB + static_cast<float>(i) * step;
        if (inGamut(v)) {
            if (!found) {
                firstValid = v;
                found = true;
            }
            lastValid = v;
        }
    }

    if (!found) {
        outMin = 0.0f;
        outMax = 0.0f;
        return;
    }

    // Refine left edge
    float lo = std::max(-kMaxAB, firstValid - step);
    float hi = firstValid;
    for (int i = 0; i < 12; ++i) {
        float mid = 0.5f * (lo + hi);
        if (inGamut(mid)) hi = mid; else lo = mid;
    }
    outMin = hi;

    // Refine right edge
    lo = lastValid;
    hi = std::min(kMaxAB, lastValid + step);
    for (int i = 0; i < 12; ++i) {
        float mid = 0.5f * (lo + hi);
        if (inGamut(mid)) lo = mid; else hi = mid;
    }
    outMax = lo;
}

OKLab srgbToOklab(RGB c) {
    return linearSrgbToOklab({srgbToLinear(c.r), srgbToLinear(c.g), srgbToLinear(c.b)});
}

RGB oklabToSrgb(OKLab c, bool gamutMap) {
    float L = std::clamp(c.L, 0.0f, 1.0f);
    if (L <= 0.0f) return {0.0f, 0.0f, 0.0f};
    if (L >= 1.0f) return {1.0f, 1.0f, 1.0f};

    RGB lin = oklabToLinearSrgb({L, c.a, c.b});
    if (gamutMap && !isLinearInSrgb(lin)) {
        // Binary search chroma reduction preserving L and hue angle
        float lo = 0.0f;
        float hi = 1.0f;
        for (int i = 0; i < 14; ++i) {
            float mid = 0.5f * (lo + hi);
            if (isLinearInSrgb(oklabToLinearSrgb({L, c.a * mid, c.b * mid}))) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        lin = oklabToLinearSrgb({L, c.a * lo, c.b * lo});
    }
    lin = clamp01(lin);
    return {linearToSrgb(lin.r), linearToSrgb(lin.g), linearToSrgb(lin.b)};
}

OKLCH oklabToOklch(OKLab c) {
    float C = std::sqrt(c.a * c.a + c.b * c.b);
    float h = 0.0f;
    if (C > 1e-6f) {
        h = std::atan2(c.b, c.a) * kRadToDeg;
        if (h < 0.0f) h += 360.0f;
    }
    return {std::clamp(c.L, 0.0f, 1.0f), C, h};
}

OKLab oklchToOklab(OKLCH c) {
    float rad = c.h * kDegToRad;
    float C = std::max(0.0f, c.C);
    return {std::clamp(c.L, 0.0f, 1.0f), C * std::cos(rad), C * std::sin(rad)};
}

RGB oklchToSrgb(OKLCH c, bool gamutMap) {
    return oklabToSrgb(oklchToOklab(c), gamutMap);
}

OKLCH srgbToOklch(RGB c) {
    return oklabToOklch(srgbToOklab(c));
}

OKLab mixOklab(OKLab a, OKLab b, float t) {
    float k = std::clamp(t, 0.0f, 1.0f);
    return {
        a.L + (b.L - a.L) * k,
        a.a + (b.a - a.a) * k,
        a.b + (b.b - a.b) * k,
    };
}

RGB mixSrgbInOklab(RGB a, RGB b, float t, bool gamutMap) {
    return oklabToSrgb(mixOklab(srgbToOklab(a), srgbToOklab(b), t), gamutMap);
}

uint32_t srgbToArgb8888(RGB c, float a) {
    return (static_cast<uint32_t>(toByte(a)) << 24) |
           (static_cast<uint32_t>(toByte(c.r)) << 16) |
           (static_cast<uint32_t>(toByte(c.g)) << 8) |
           static_cast<uint32_t>(toByte(c.b));
}

uint32_t srgbToRgbaBytes(RGB c, float a) {
    return (static_cast<uint32_t>(toByte(a)) << 24) |
           (static_cast<uint32_t>(toByte(c.b)) << 16) |
           (static_cast<uint32_t>(toByte(c.g)) << 8) |
           static_cast<uint32_t>(toByte(c.r));
}

RGB argb8888ToSrgb(uint32_t argb) {
    return {
        static_cast<float>((argb >> 16) & 0xFF) / 255.0f,
        static_cast<float>((argb >> 8) & 0xFF) / 255.0f,
        static_cast<float>(argb & 0xFF) / 255.0f,
    };
}

bool parseHexColor(const char* raw, uint32_t& outArgb) {
    if (!raw) return false;
    while (*raw && std::isspace(static_cast<unsigned char>(*raw))) ++raw;
    if (*raw == '#') ++raw;

    char clean[8] = {};
    int len = 0;
    while (raw[len] && !std::isspace(static_cast<unsigned char>(raw[len]))) {
        if (len >= 6) return false;
        if (hexDigit(raw[len]) < 0) return false;
        clean[len] = raw[len];
        ++len;
    }

    if (len == 3) {
        int r = hexDigit(clean[0]);
        int g = hexDigit(clean[1]);
        int b = hexDigit(clean[2]);
        outArgb = 0xFF000000u |
                  static_cast<uint32_t>((r * 17) << 16) |
                  static_cast<uint32_t>((g * 17) << 8) |
                  static_cast<uint32_t>(b * 17);
        return true;
    }
    if (len == 6) {
        uint32_t v = 0;
        for (int i = 0; i < 6; ++i) {
            v = (v << 4) | static_cast<uint32_t>(hexDigit(clean[i]));
        }
        outArgb = 0xFF000000u | v;
        return true;
    }
    return false;
}

void renderOklchPlaneRgba(int width, int height, float hueDeg, bool dimOutOfGamut,
                          uint8_t* outRgba, int strideBytes) {
    if (!outRgba || width <= 1 || height <= 1) return;
    float rad = hueDeg * kDegToRad;
    float cosH = std::cos(rad);
    float sinH = std::sin(rad);
    const float invW = 1.0f / static_cast<float>(width - 1);
    const float invH = 1.0f / static_cast<float>(height - 1);

    for (int y = 0; y < height; ++y) {
        float L = 1.0f - static_cast<float>(y) * invH;
        uint8_t* row = outRgba + static_cast<size_t>(y) * static_cast<size_t>(strideBytes);
        for (int x = 0; x < width; ++x) {
            float C = static_cast<float>(x) * invW * kMaxChroma;
            float a = C * cosH;
            float b = C * sinH;
            RGB lin = oklabToLinearSrgb({L, a, b});
            uint8_t* px = row + x * 4;
            if (dimOutOfGamut && !isLinearInSrgb(lin)) {
                px[0] = 0x1A;
                px[1] = 0x1A;
                px[2] = 0x1E;
                px[3] = 0xFF;
            } else {
                RGB srgb = isLinearInSrgb(lin)
                    ? RGB{linearToSrgb(lin.r), linearToSrgb(lin.g), linearToSrgb(lin.b)}
                    : oklabToSrgb({L, a, b}, true);
                writeRgbaPx(px, srgb, 255);
            }
        }
    }
}

void renderOklabPlaneRgba(int width, int height, float lightness, bool dimOutOfGamut,
                          uint8_t* outRgba, int strideBytes) {
    if (!outRgba || width <= 1 || height <= 1) return;
    float L = std::clamp(lightness, 0.0f, 1.0f);
    const float invW = 1.0f / static_cast<float>(width - 1);
    const float invH = 1.0f / static_cast<float>(height - 1);

    for (int y = 0; y < height; ++y) {
        float b = kMaxAB - static_cast<float>(y) * invH * (kMaxAB * 2.0f);
        uint8_t* row = outRgba + static_cast<size_t>(y) * static_cast<size_t>(strideBytes);
        for (int x = 0; x < width; ++x) {
            float a = -kMaxAB + static_cast<float>(x) * invW * (kMaxAB * 2.0f);
            RGB lin = oklabToLinearSrgb({L, a, b});
            uint8_t* px = row + x * 4;
            if (dimOutOfGamut && !isLinearInSrgb(lin)) {
                px[0] = 0x1A;
                px[1] = 0x1A;
                px[2] = 0x1E;
                px[3] = 0xFF;
            } else {
                RGB srgb = isLinearInSrgb(lin)
                    ? RGB{linearToSrgb(lin.r), linearToSrgb(lin.g), linearToSrgb(lin.b)}
                    : oklabToSrgb({L, a, b}, true);
                writeRgbaPx(px, srgb, 255);
            }
        }
    }
}

void renderOklchGradientStops(int mode, float L, float C, float hDeg,
                              int count, uint32_t* outArgb) {
    if (!outArgb || count <= 1) return;
    const float denom = static_cast<float>(count - 1);
    const float maxC = (mode == 1) ? maxChromaInSrgb(L, hDeg) : kMaxChroma;
    for (int i = 0; i < count; ++i) {
        float t = static_cast<float>(i) / denom;
        RGB srgb;
        if (mode == 0) {
            srgb = oklchToSrgb({t, C, hDeg}, true);
        } else if (mode == 1) {
            srgb = oklchToSrgb({L, t * maxC, hDeg}, true);
        } else {
            float sampleC = std::max(C, 0.14f);
            float sampleL = std::clamp(L, 0.45f, 0.85f);
            srgb = oklchToSrgb({sampleL, sampleC, t * 360.0f}, true);
        }
        outArgb[i] = srgbToArgb8888(srgb, 1.0f);
    }
}

void renderOklabGradientStops(int mode, float L, float a, float b,
                              int count, uint32_t* outArgb) {
    if (!outArgb || count <= 1) return;
    const float denom = static_cast<float>(count - 1);
    float minAxis = -kMaxAB;
    float maxAxis = kMaxAB;
    if (mode == 1) {
        getOklabAxisRange(L, b, 1, minAxis, maxAxis);
    } else if (mode == 2) {
        getOklabAxisRange(L, a, 2, minAxis, maxAxis);
    }
    const float span = maxAxis - minAxis;
    for (int i = 0; i < count; ++i) {
        float t = static_cast<float>(i) / denom;
        RGB srgb;
        if (mode == 0) {
            srgb = oklabToSrgb({t, a, b}, true);
        } else if (mode == 1) {
            srgb = oklabToSrgb({L, minAxis + t * span, b}, true);
        } else {
            srgb = oklabToSrgb({L, a, minAxis + t * span}, true);
        }
        outArgb[i] = srgbToArgb8888(srgb, 1.0f);
    }
}

} // namespace chroma
