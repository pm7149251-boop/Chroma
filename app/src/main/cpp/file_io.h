#pragma once

#include <cstdint>
#include <string>
#include <vector>

namespace chroma {

struct SerializedLayer {
    int id = 0;
    std::string name;
    bool visible = true;
    float opacity = 1.0f;
    int blendMode = 0; // 0..11 matching BlendMode enum
    // Premultiplied RGBA pixels in OpenGL bottom-up order (w * h * 4 bytes)
    std::vector<uint8_t> premulRgbaBottomUp;
};

struct SerializedDocument {
    int width = 0;
    int height = 0;
    bool bgTransparent = false;
    uint8_t bgR = 255;
    uint8_t bgG = 255;
    uint8_t bgB = 255;
    int activeLayerId = 1;
    std::vector<SerializedLayer> layers;
};

// Pure C++ W3C Porter-Duff layer compositing (supports all 12 blend modes).
// Output is straight (non-premultiplied) RGBA top-down (width * height * 4 bytes).
std::vector<uint8_t> compositeLayersCpuRgbaTopDown(const SerializedDocument& doc);

// Custom layered binary project format (.chroma, magic "CHRM", zlib-compressed layers).
bool saveChromaProject(const std::string& path, const SerializedDocument& doc);
bool loadChromaProject(const std::string& path, SerializedDocument& outDoc);

// Lossless standard PNG encoder (zlib + CRC32 + Sub row filter) from straight top-down RGBA.
bool writePngFile(const std::string& path, int width, int height, const uint8_t* straightRgbaTopDown);

// Fast box/bilinear thumbnail downsampler written directly as PNG in C++.
bool writeThumbnailPngFile(const std::string& path, int srcW, int srcH,
                           const uint8_t* straightRgbaTopDown, int maxSide = 480);

// Adobe Photoshop PSD (v1, 8-bit RGB/RGBA) exporter with intact layers, names, opacity,
// visibility, blend modes, PackBits RLE channel compression, and merged preview image.
bool writePsdFile(const std::string& path, const SerializedDocument& doc);

} // namespace chroma
