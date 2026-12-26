#pragma once

#include <cstdint>

namespace chroma {

struct RGB {
    float r = 0.0f;
    float g = 0.0f;
    float b = 0.0f;
};

struct OKLab {
    float L = 0.0f; // 0..1
    float a = 0.0f; // ~ -0.4..0.4
    float b = 0.0f; // ~ -0.4..0.4
};

struct OKLCH {
    float L = 0.0f; // 0..1
    float C = 0.0f; // 0..0.4
    float h = 0.0f; // 0..360 degrees
};

constexpr float kMaxChroma = 0.37f;
constexpr float kMaxAB = 0.37f;

float srgbToLinear(float c);
float linearToSrgb(float c);

bool isLinearInSrgb(RGB c);
bool isOklabInSrgbGamut(OKLab c);
bool isOklchInSrgbGamut(OKLCH c);
float maxChromaInSrgb(float L, float hDeg);
// axis: 1 = solve [minA, maxA] for (L, fixedB); 2 = solve [minB, maxB] for (L, fixedA)
void getOklabAxisRange(float L, float fixedVal, int axis, float& outMin, float& outMax);

OKLab linearSrgbToOklab(RGB c);
RGB oklabToLinearSrgb(OKLab c);

OKLab srgbToOklab(RGB c);
RGB oklabToSrgb(OKLab c, bool gamutMap = true);

OKLCH oklabToOklch(OKLab c);
OKLab oklchToOklab(OKLCH c);

RGB oklchToSrgb(OKLCH c, bool gamutMap = true);
OKLCH srgbToOklch(RGB c);

// Perceptual color mixing in OKLab space (zero JNI overhead per stamp/pixel)
OKLab mixOklab(OKLab a, OKLab b, float t);
RGB mixSrgbInOklab(RGB a, RGB b, float t, bool gamutMap = true);

uint32_t srgbToArgb8888(RGB c, float a = 1.0f);
uint32_t srgbToRgbaBytes(RGB c, float a = 1.0f); // little-endian RGBA byte order for Android Bitmap
RGB argb8888ToSrgb(uint32_t argb);
bool parseHexColor(const char* raw, uint32_t& outArgb);

// Native color-picker pixel buffer generation (writes packed RGBA8888 top-down)
void renderOklchPlaneRgba(int width, int height, float hueDeg, bool dimOutOfGamut,
                          uint8_t* outRgba, int strideBytes);
void renderOklabPlaneRgba(int width, int height, float lightness, bool dimOutOfGamut,
                          uint8_t* outRgba, int strideBytes);

// Channel gradient stop generators (ARGB8888)
// mode: 0 = L, 1 = C, 2 = H
void renderOklchGradientStops(int mode, float L, float C, float hDeg,
                              int count, uint32_t* outArgb);
// mode: 0 = L, 1 = a, 2 = b
void renderOklabGradientStops(int mode, float L, float a, float b,
                              int count, uint32_t* outArgb);

} // namespace chroma
