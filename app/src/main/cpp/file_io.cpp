#include "file_io.h"

#include <zlib.h>
#include <algorithm>
#include <cmath>
#include <cstdio>
#include <cstring>

namespace chroma {

namespace {

// ---------- Endian helpers ----------

inline void putU16BE(std::vector<uint8_t>& out, uint16_t v) {
    out.push_back(static_cast<uint8_t>((v >> 8) & 0xFF));
    out.push_back(static_cast<uint8_t>(v & 0xFF));
}

inline void putU32BE(std::vector<uint8_t>& out, uint32_t v) {
    out.push_back(static_cast<uint8_t>((v >> 24) & 0xFF));
    out.push_back(static_cast<uint8_t>((v >> 16) & 0xFF));
    out.push_back(static_cast<uint8_t>((v >> 8) & 0xFF));
    out.push_back(static_cast<uint8_t>(v & 0xFF));
}

inline void putI16BE(std::vector<uint8_t>& out, int16_t v) {
    putU16BE(out, static_cast<uint16_t>(v));
}

inline void putI32BE(std::vector<uint8_t>& out, int32_t v) {
    putU32BE(out, static_cast<uint32_t>(v));
}

inline void putU32LE(std::vector<uint8_t>& out, uint32_t v) {
    out.push_back(static_cast<uint8_t>(v & 0xFF));
    out.push_back(static_cast<uint8_t>((v >> 8) & 0xFF));
    out.push_back(static_cast<uint8_t>((v >> 16) & 0xFF));
    out.push_back(static_cast<uint8_t>((v >> 24) & 0xFF));
}

inline void putF32LE(std::vector<uint8_t>& out, float f) {
    uint32_t bits = 0;
    std::memcpy(&bits, &f, sizeof(bits));
    putU32LE(out, bits);
}

inline bool readU8(const uint8_t* data, size_t size, size_t& pos, uint8_t& out) {
    if (pos + 1 > size) return false;
    out = data[pos++];
    return true;
}

inline bool readU32LE(const uint8_t* data, size_t size, size_t& pos, uint32_t& out) {
    if (pos + 4 > size) return false;
    out = static_cast<uint32_t>(data[pos]) |
          (static_cast<uint32_t>(data[pos + 1]) << 8) |
          (static_cast<uint32_t>(data[pos + 2]) << 16) |
          (static_cast<uint32_t>(data[pos + 3]) << 24);
    pos += 4;
    return true;
}

inline bool readF32LE(const uint8_t* data, size_t size, size_t& pos, float& out) {
    uint32_t bits = 0;
    if (!readU32LE(data, size, pos, bits)) return false;
    std::memcpy(&out, &bits, sizeof(out));
    return true;
}

inline bool writeFileAtomic(const std::string& path, const uint8_t* data, size_t size) {
    std::string tmp = path + ".tmp";
    std::FILE* fp = std::fopen(tmp.c_str(), "wb");
    if (!fp) return false;
    bool ok = (size == 0) || (std::fwrite(data, 1, size, fp) == size);
    if (std::fclose(fp) != 0) ok = false;
    if (!ok) {
        std::remove(tmp.c_str());
        return false;
    }
    std::rename(tmp.c_str(), path.c_str());
    return true;
}

inline bool writeFileAtomic(const std::string& path, const std::vector<uint8_t>& buf) {
    return writeFileAtomic(path, buf.data(), buf.size());
}

inline bool readAllBytes(const std::string& path, std::vector<uint8_t>& out) {
    std::FILE* fp = std::fopen(path.c_str(), "rb");
    if (!fp) return false;
    if (std::fseek(fp, 0, SEEK_END) != 0) {
        std::fclose(fp);
        return false;
    }
    long len = std::ftell(fp);
    if (len <= 0) {
        std::fclose(fp);
        return false;
    }
    std::fseek(fp, 0, SEEK_SET);
    out.resize(static_cast<size_t>(len));
    size_t readN = std::fread(out.data(), 1, out.size(), fp);
    std::fclose(fp);
    return readN == out.size();
}

// ---------- W3C Porter-Duff Blend Modes (matching shaders.h) ----------

inline float overlayCh(float b, float s) {
    return (b <= 0.5f) ? (2.0f * b * s) : (1.0f - 2.0f * (1.0f - b) * (1.0f - s));
}

inline float softLightCh(float b, float s) {
    if (s <= 0.5f) {
        return b - (1.0f - 2.0f * s) * b * (1.0f - b);
    }
    float d = (b <= 0.25f) ? (((16.0f * b - 12.0f) * b + 4.0f) * b) : std::sqrt(b);
    return b + (2.0f * s - 1.0f) * (d - b);
}

inline float blendChannel(float b, float s, int mode) {
    switch (mode) {
        case 1: return b * s;                                         // Multiply
        case 2: return b + s - b * s;                                 // Screen
        case 3: return overlayCh(b, s);                               // Overlay
        case 4: return std::min(b, s);                                // Darken
        case 5: return std::max(b, s);                                // Lighten
        case 6: return (b <= 0.0f) ? 0.0f : ((s >= 1.0f) ? 1.0f : std::min(1.0f, b / (1.0f - s))); // Color Dodge
        case 7: return (b >= 1.0f) ? 1.0f : ((s <= 0.0f) ? 0.0f : 1.0f - std::min(1.0f, (1.0f - b) / s)); // Color Burn
        case 8: return overlayCh(s, b);                               // Hard Light
        case 9: return softLightCh(b, s);                             // Soft Light
        case 10: return std::fabs(b - s);                             // Difference
        case 11: return b + s - 2.0f * b * s;                         // Exclusion
        default: return s;                                            // Normal
    }
}

// ---------- PNG Chunk helper ----------

inline void appendPngChunk(std::vector<uint8_t>& out, const char type[4],
                           const uint8_t* data, size_t len) {
    putU32BE(out, static_cast<uint32_t>(len));
    size_t crcStart = out.size();
    out.insert(out.end(), type, type + 4);
    if (len > 0 && data) {
        out.insert(out.end(), data, data + len);
    }
    uLong crc = crc32(0L, Z_NULL, 0);
    crc = crc32(crc, out.data() + crcStart, static_cast<uInt>(4 + len));
    putU32BE(out, static_cast<uint32_t>(crc));
}

// ---------- PSD Helpers ----------

const char* psdBlendKey(int mode) {
    switch (mode) {
        case 1: return "mul ";
        case 2: return "scrn";
        case 3: return "over";
        case 4: return "dark";
        case 5: return "lite";
        case 6: return "div ";
        case 7: return "idiv";
        case 8: return "hLit";
        case 9: return "sLit";
        case 10: return "diff";
        case 11: return "smud"; // Exclusion
        default: return "norm";
    }
}

// PackBits RLE encoder for a single PSD scanline
void encodePackBitsRow(const uint8_t* src, int len, std::vector<uint8_t>& out) {
    int i = 0;
    while (i < len) {
        // Look for a run of >= 3 identical bytes
        int run = 1;
        while (i + run < len && run < 128 && src[i + run] == src[i]) {
            ++run;
        }
        if (run >= 3) {
            out.push_back(static_cast<uint8_t>(257 - run)); // -(run - 1) in two's complement
            out.push_back(src[i]);
            i += run;
            continue;
        }
        // Literal sequence until next run of >= 3 or limit 128
        int litStart = i;
        while (i < len && (i - litStart) < 128) {
            int ahead = 1;
            while (i + ahead < len && ahead < 3 && src[i + ahead] == src[i]) {
                ++ahead;
            }
            if (ahead >= 3) break;
            ++i;
        }
        int litLen = i - litStart;
        out.push_back(static_cast<uint8_t>(litLen - 1));
        out.insert(out.end(), src + litStart, src + i);
    }
}

std::vector<uint8_t> compressChannelRle(const std::vector<uint8_t>& plane, int width, int height) {
    std::vector<uint8_t> result;
    result.reserve(plane.size() / 2 + static_cast<size_t>(height) * 4);
    putU16BE(result, 1); // compression = RLE (PackBits)
    size_t rowLengthsOffset = result.size();
    result.resize(rowLengthsOffset + static_cast<size_t>(height) * 2, 0);

    std::vector<uint8_t> rowBuf;
    for (int y = 0; y < height; ++y) {
        rowBuf.clear();
        encodePackBitsRow(plane.data() + static_cast<size_t>(y) * static_cast<size_t>(width),
                          width, rowBuf);
        uint16_t rLen = static_cast<uint16_t>(rowBuf.size());
        result[rowLengthsOffset + y * 2] = static_cast<uint8_t>((rLen >> 8) & 0xFF);
        result[rowLengthsOffset + y * 2 + 1] = static_cast<uint8_t>(rLen & 0xFF);
        result.insert(result.end(), rowBuf.begin(), rowBuf.end());
    }
    return result;
}

} // namespace

// ---------- Pure C++ Layer Compositor ----------

std::vector<uint8_t> compositeLayersCpuRgbaTopDown(const SerializedDocument& doc) {
    const int w = doc.width;
    const int h = doc.height;
    if (w <= 0 || h <= 0) return {};

    const size_t totalPx = static_cast<size_t>(w) * static_cast<size_t>(h);
    std::vector<float> acc(totalPx * 4, 0.0f); // premultiplied bottom-up RGBA

    for (const auto& layer : doc.layers) {
        if (!layer.visible || layer.opacity <= 0.001f) continue;
        if (layer.premulRgbaBottomUp.size() != totalPx * 4) continue;
        const float op = std::clamp(layer.opacity, 0.0f, 1.0f);
        const int mode = layer.blendMode;
        const uint8_t* srcBytes = layer.premulRgbaBottomUp.data();

        for (size_t i = 0; i < totalPx; ++i) {
            float sa = (srcBytes[i * 4 + 3] / 255.0f) * op;
            if (sa <= 0.0001f) continue;
            float sr = (srcBytes[i * 4 + 0] / 255.0f) * op;
            float sg = (srcBytes[i * 4 + 1] / 255.0f) * op;
            float sb = (srcBytes[i * 4 + 2] / 255.0f) * op;

            float dr = acc[i * 4 + 0];
            float dg = acc[i * 4 + 1];
            float db = acc[i * 4 + 2];
            float da = acc[i * 4 + 3];

            if (mode == 0 || da <= 0.0001f) {
                acc[i * 4 + 0] = sr + dr * (1.0f - sa);
                acc[i * 4 + 1] = sg + dg * (1.0f - sa);
                acc[i * 4 + 2] = sb + db * (1.0f - sa);
                acc[i * 4 + 3] = sa + da * (1.0f - sa);
            } else {
                float cbr = std::clamp(dr / da, 0.0f, 1.0f);
                float cbg = std::clamp(dg / da, 0.0f, 1.0f);
                float cbb = std::clamp(db / da, 0.0f, 1.0f);
                float csr = std::clamp(sr / sa, 0.0f, 1.0f);
                float csg = std::clamp(sg / sa, 0.0f, 1.0f);
                float csb = std::clamp(sb / sa, 0.0f, 1.0f);

                float br = std::clamp(blendChannel(cbr, csr, mode), 0.0f, 1.0f);
                float bg = std::clamp(blendChannel(cbg, csg, mode), 0.0f, 1.0f);
                float bb = std::clamp(blendChannel(cbb, csb, mode), 0.0f, 1.0f);

                float daSa = da * sa;
                acc[i * 4 + 0] = (1.0f - da) * sr + (1.0f - sa) * dr + daSa * br;
                acc[i * 4 + 1] = (1.0f - da) * sg + (1.0f - sa) * dg + daSa * bg;
                acc[i * 4 + 2] = (1.0f - da) * sb + (1.0f - sa) * db + daSa * bb;
                acc[i * 4 + 3] = sa + da * (1.0f - sa);
            }
        }
    }

    // Flip bottom-up -> top-down and convert to straight RGBA over bg if opaque
    std::vector<uint8_t> out(totalPx * 4, 0);
    const float bgR = doc.bgR / 255.0f;
    const float bgG = doc.bgG / 255.0f;
    const float bgB = doc.bgB / 255.0f;

    for (int y = 0; y < h; ++y) {
        int glY = h - 1 - y;
        for (int x = 0; x < w; ++x) {
            size_t si = (static_cast<size_t>(glY) * static_cast<size_t>(w) + static_cast<size_t>(x)) * 4;
            size_t di = (static_cast<size_t>(y) * static_cast<size_t>(w) + static_cast<size_t>(x)) * 4;
            float r = acc[si + 0];
            float g = acc[si + 1];
            float b = acc[si + 2];
            float a = std::clamp(acc[si + 3], 0.0f, 1.0f);

            if (!doc.bgTransparent) {
                r = r + bgR * (1.0f - a);
                g = g + bgG * (1.0f - a);
                b = b + bgB * (1.0f - a);
                a = 1.0f;
            } else if (a > 0.001f) {
                r /= a;
                g /= a;
                b /= a;
            }

            out[di + 0] = static_cast<uint8_t>(std::clamp(std::lround(r * 255.0f), 0L, 255L));
            out[di + 1] = static_cast<uint8_t>(std::clamp(std::lround(g * 255.0f), 0L, 255L));
            out[di + 2] = static_cast<uint8_t>(std::clamp(std::lround(b * 255.0f), 0L, 255L));
            out[di + 3] = static_cast<uint8_t>(std::clamp(std::lround(a * 255.0f), 0L, 255L));
        }
    }
    return out;
}

// ---------- Custom .chroma Layered Project Format (CHRM v1) ----------

bool saveChromaProject(const std::string& path, const SerializedDocument& doc) {
    if (doc.width <= 0 || doc.height <= 0 || doc.layers.empty()) return false;
    std::vector<uint8_t> out;
    out.reserve(64 + doc.layers.size() * 64);

    // Header: Magic "CHRM", version=1, width, height, bgTransparent, bgRGB, activeLayerId, layerCount
    out.push_back('C');
    out.push_back('H');
    out.push_back('R');
    out.push_back('M');
    putU32LE(out, 1u);
    putU32LE(out, static_cast<uint32_t>(doc.width));
    putU32LE(out, static_cast<uint32_t>(doc.height));
    out.push_back(doc.bgTransparent ? 1 : 0);
    out.push_back(doc.bgR);
    out.push_back(doc.bgG);
    out.push_back(doc.bgB);
    putU32LE(out, static_cast<uint32_t>(doc.activeLayerId));
    putU32LE(out, static_cast<uint32_t>(doc.layers.size()));

    const size_t expectedBytes = static_cast<size_t>(doc.width) * static_cast<size_t>(doc.height) * 4;
    std::vector<uint8_t> compBuf;

    for (const auto& l : doc.layers) {
        if (l.premulRgbaBottomUp.size() != expectedBytes) return false;

        putU32LE(out, static_cast<uint32_t>(l.id));
        uint32_t nameLen = static_cast<uint32_t>(std::min<size_t>(l.name.size(), 1024));
        putU32LE(out, nameLen);
        if (nameLen > 0) {
            out.insert(out.end(), l.name.data(), l.name.data() + nameLen);
        }
        out.push_back(l.visible ? 1 : 0);
        putF32LE(out, l.opacity);
        putU32LE(out, static_cast<uint32_t>(l.blendMode));

        uLongf bound = compressBound(static_cast<uLong>(expectedBytes));
        compBuf.resize(bound);
        int zres = compress2(compBuf.data(), &bound,
                             l.premulRgbaBottomUp.data(),
                             static_cast<uLong>(expectedBytes),
                             1 /* fast lossless deflate */);
        if (zres != Z_OK) return false;
        putU32LE(out, static_cast<uint32_t>(bound));
        out.insert(out.end(), compBuf.data(), compBuf.data() + bound);
    }

    return writeFileAtomic(path, out);
}

bool loadChromaProject(const std::string& path, SerializedDocument& outDoc) {
    std::vector<uint8_t> data;
    if (!readAllBytes(path, data)) return false;
    size_t pos = 0;
    const size_t size = data.size();

    if (size < 24) return false;
    if (data[0] != 'C' || data[1] != 'H' || data[2] != 'R' || data[3] != 'M') return false;
    pos = 4;

    uint32_t version = 0, w = 0, h = 0, activeId = 1, layerCount = 0;
    uint8_t bgTrans = 0, bgR = 255, bgG = 255, bgB = 255;
    if (!readU32LE(data.data(), size, pos, version) || version != 1u) return false;
    if (!readU32LE(data.data(), size, pos, w) ||
        !readU32LE(data.data(), size, pos, h)) return false;
    if (w < 64 || w > 4096 || h < 64 || h > 4096) return false;
    if (!readU8(data.data(), size, pos, bgTrans) ||
        !readU8(data.data(), size, pos, bgR) ||
        !readU8(data.data(), size, pos, bgG) ||
        !readU8(data.data(), size, pos, bgB)) return false;
    if (!readU32LE(data.data(), size, pos, activeId) ||
        !readU32LE(data.data(), size, pos, layerCount)) return false;
    if (layerCount == 0 || layerCount > 32) return false;

    SerializedDocument doc;
    doc.width = static_cast<int>(w);
    doc.height = static_cast<int>(h);
    doc.bgTransparent = (bgTrans != 0);
    doc.bgR = bgR;
    doc.bgG = bgG;
    doc.bgB = bgB;
    doc.activeLayerId = static_cast<int>(activeId);
    doc.layers.reserve(layerCount);

    const size_t expectedBytes = static_cast<size_t>(w) * static_cast<size_t>(h) * 4;
    for (uint32_t i = 0; i < layerCount; ++i) {
        uint32_t id = 0, nameLen = 0, blend = 0, compLen = 0;
        uint8_t vis = 1;
        float opacity = 1.0f;

        if (!readU32LE(data.data(), size, pos, id) ||
            !readU32LE(data.data(), size, pos, nameLen)) return false;
        if (nameLen > 1024 || pos + nameLen > size) return false;
        std::string name(reinterpret_cast<const char*>(data.data() + pos), nameLen);
        pos += nameLen;

        if (!readU8(data.data(), size, pos, vis) ||
            !readF32LE(data.data(), size, pos, opacity) ||
            !readU32LE(data.data(), size, pos, blend) ||
            !readU32LE(data.data(), size, pos, compLen)) return false;
        if (pos + compLen > size) return false;

        SerializedLayer layer;
        layer.id = static_cast<int>(id);
        layer.name = std::move(name);
        layer.visible = (vis != 0);
        layer.opacity = std::clamp(opacity, 0.0f, 1.0f);
        layer.blendMode = std::clamp(static_cast<int>(blend), 0, 11);
        layer.premulRgbaBottomUp.resize(expectedBytes);

        uLongf destLen = static_cast<uLongf>(expectedBytes);
        int zres = uncompress(layer.premulRgbaBottomUp.data(), &destLen,
                              data.data() + pos, static_cast<uLong>(compLen));
        if (zres != Z_OK || destLen != static_cast<uLongf>(expectedBytes)) return false;
        pos += compLen;
        doc.layers.push_back(std::move(layer));
    }

    outDoc = std::move(doc);
    return true;
}

// ---------- Native C++ PNG Encoder (zlib + Sub filter + CRC32) ----------

bool writePngFile(const std::string& path, int width, int height,
                  const uint8_t* straightRgbaTopDown) {
    if (width <= 0 || height <= 0 || !straightRgbaTopDown) return false;

    const size_t rowBytes = static_cast<size_t>(width) * 4;
    const size_t rawSize = static_cast<size_t>(height) * (1 + rowBytes);
    std::vector<uint8_t> filtered(rawSize);

    for (int y = 0; y < height; ++y) {
        const uint8_t* src = straightRgbaTopDown + static_cast<size_t>(y) * rowBytes;
        uint8_t* dst = filtered.data() + static_cast<size_t>(y) * (1 + rowBytes);
        dst[0] = 1; // Sub filter (type 1): great compression on flat painted areas
        for (size_t x = 0; x < rowBytes; ++x) {
            uint8_t left = (x >= 4) ? src[x - 4] : 0;
            dst[1 + x] = static_cast<uint8_t>(src[x] - left);
        }
    }

    uLongf zLen = compressBound(static_cast<uLong>(filtered.size()));
    std::vector<uint8_t> compressed(zLen);
    if (compress2(compressed.data(), &zLen, filtered.data(),
                  static_cast<uLong>(filtered.size()), 1) != Z_OK) {
        return false;
    }

    std::vector<uint8_t> png;
    png.reserve(64 + zLen);

    static const uint8_t kSig[8] = {137, 80, 78, 71, 13, 10, 26, 10};
    png.insert(png.end(), kSig, kSig + 8);

    std::vector<uint8_t> ihdr;
    putU32BE(ihdr, static_cast<uint32_t>(width));
    putU32BE(ihdr, static_cast<uint32_t>(height));
    ihdr.push_back(8); // bit depth
    ihdr.push_back(6); // RGBA color type
    ihdr.push_back(0); // compression deflate
    ihdr.push_back(0); // filter
    ihdr.push_back(0); // interlace none
    appendPngChunk(png, "IHDR", ihdr.data(), ihdr.size());
    appendPngChunk(png, "IDAT", compressed.data(), zLen);
    appendPngChunk(png, "IEND", nullptr, 0);

    return writeFileAtomic(path, png);
}

// ---------- Native C++ Thumbnail Generator ----------

bool writeThumbnailPngFile(const std::string& path, int srcW, int srcH,
                           const uint8_t* straightRgbaTopDown, int maxSide) {
    if (srcW <= 0 || srcH <= 0 || !straightRgbaTopDown || maxSide <= 1) return false;
    float scale = std::min(1.0f, static_cast<float>(maxSide) / static_cast<float>(std::max(srcW, srcH)));
    int tw = std::max(1, static_cast<int>(std::lround(srcW * scale)));
    int th = std::max(1, static_cast<int>(std::lround(srcH * scale)));

    if (tw == srcW && th == srcH) {
        return writePngFile(path, srcW, srcH, straightRgbaTopDown);
    }

    std::vector<uint8_t> thumb(static_cast<size_t>(tw) * static_cast<size_t>(th) * 4);
    float scaleX = static_cast<float>(srcW) / static_cast<float>(tw);
    float scaleY = static_cast<float>(srcH) / static_cast<float>(th);

    for (int y = 0; y < th; ++y) {
        int y0 = std::clamp(static_cast<int>(y * scaleY), 0, srcH - 1);
        int y1 = std::clamp(static_cast<int>((y + 1) * scaleY), y0 + 1, srcH);
        for (int x = 0; x < tw; ++x) {
            int x0 = std::clamp(static_cast<int>(x * scaleX), 0, srcW - 1);
            int x1 = std::clamp(static_cast<int>((x + 1) * scaleX), x0 + 1, srcW);
            uint32_t r = 0, g = 0, b = 0, a = 0, cnt = 0;
            for (int sy = y0; sy < y1; ++sy) {
                const uint8_t* row = straightRgbaTopDown + static_cast<size_t>(sy) * static_cast<size_t>(srcW) * 4;
                for (int sx = x0; sx < x1; ++sx) {
                    const uint8_t* px = row + sx * 4;
                    r += px[0];
                    g += px[1];
                    b += px[2];
                    a += px[3];
                    ++cnt;
                }
            }
            if (cnt == 0) cnt = 1;
            uint8_t* dst = thumb.data() + (static_cast<size_t>(y) * static_cast<size_t>(tw) + static_cast<size_t>(x)) * 4;
            dst[0] = static_cast<uint8_t>(r / cnt);
            dst[1] = static_cast<uint8_t>(g / cnt);
            dst[2] = static_cast<uint8_t>(b / cnt);
            dst[3] = static_cast<uint8_t>(a / cnt);
        }
    }

    return writePngFile(path, tw, th, thumb.data());
}

// ---------- Adobe Photoshop PSD (v1, 8-bit Layered RGB/RGBA) Exporter ----------

bool writePsdFile(const std::string& path, const SerializedDocument& doc) {
    const int w = doc.width;
    const int h = doc.height;
    if (w <= 0 || h <= 0 || doc.layers.empty()) return false;

    const size_t totalPx = static_cast<size_t>(w) * static_cast<size_t>(h);
    std::vector<uint8_t> merged = compositeLayersCpuRgbaTopDown(doc);
    if (merged.size() != totalPx * 4) return false;

    std::vector<uint8_t> psd;
    // 1. File Header (26 bytes)
    psd.push_back('8'); psd.push_back('B'); psd.push_back('P'); psd.push_back('S');
    putU16BE(psd, 1);                      // Version 1 (PSD)
    for (int i = 0; i < 6; ++i) psd.push_back(0); // Reserved
    putU16BE(psd, doc.bgTransparent ? 4 : 3); // Channels for merged image
    putU32BE(psd, static_cast<uint32_t>(h));
    putU32BE(psd, static_cast<uint32_t>(w));
    putU16BE(psd, 8);                      // 8 bits per channel
    putU16BE(psd, 3);                      // RGB color mode

    // 2. Color Mode Data (empty)
    putU32BE(psd, 0);

    // 3. Image Resources (empty)
    putU32BE(psd, 0);

    // 4. Layer and Mask Information Section
    std::vector<uint8_t> layerInfo;
    putI16BE(layerInfo, static_cast<int16_t>(doc.layers.size()));

    // Pre-compress per-layer channel data (channels: A(-1), R(0), G(1), B(2))
    struct CompressedLayerChannels {
        std::vector<uint8_t> a;
        std::vector<uint8_t> r;
        std::vector<uint8_t> g;
        std::vector<uint8_t> b;
    };
    std::vector<CompressedLayerChannels> layerChans;
    layerChans.reserve(doc.layers.size());

    std::vector<uint8_t> planeA(totalPx), planeR(totalPx), planeG(totalPx), planeB(totalPx);

    // PSD stores layers bottom-to-top (matches doc.layers order!)
    for (const auto& layer : doc.layers) {
        if (layer.premulRgbaBottomUp.size() != totalPx * 4) return false;

        // Flip GL bottom-up premultiplied RGBA -> PSD top-down straight planar A,R,G,B
        for (int y = 0; y < h; ++y) {
            int glY = h - 1 - y;
            const uint8_t* srcRow = layer.premulRgbaBottomUp.data() + static_cast<size_t>(glY) * static_cast<size_t>(w) * 4;
            size_t rowOff = static_cast<size_t>(y) * static_cast<size_t>(w);
            for (int x = 0; x < w; ++x) {
                const uint8_t* p = srcRow + x * 4;
                uint8_t a = p[3];
                planeA[rowOff + x] = a;
                if (a > 0 && a < 255) {
                    float inv = 255.0f / static_cast<float>(a);
                    planeR[rowOff + x] = static_cast<uint8_t>(std::clamp(std::lround(p[0] * inv), 0L, 255L));
                    planeG[rowOff + x] = static_cast<uint8_t>(std::clamp(std::lround(p[1] * inv), 0L, 255L));
                    planeB[rowOff + x] = static_cast<uint8_t>(std::clamp(std::lround(p[2] * inv), 0L, 255L));
                } else {
                    planeR[rowOff + x] = p[0];
                    planeG[rowOff + x] = p[1];
                    planeB[rowOff + x] = p[2];
                }
            }
        }

        CompressedLayerChannels clc;
        clc.a = compressChannelRle(planeA, w, h);
        clc.r = compressChannelRle(planeR, w, h);
        clc.g = compressChannelRle(planeG, w, h);
        clc.b = compressChannelRle(planeB, w, h);

        // Layer record
        putI32BE(layerInfo, 0); // top
        putI32BE(layerInfo, 0); // left
        putI32BE(layerInfo, h); // bottom
        putI32BE(layerInfo, w); // right
        putU16BE(layerInfo, 4); // 4 channels: -1(A), 0(R), 1(G), 2(B)

        putI16BE(layerInfo, -1); putU32BE(layerInfo, static_cast<uint32_t>(clc.a.size()));
        putI16BE(layerInfo, 0);  putU32BE(layerInfo, static_cast<uint32_t>(clc.r.size()));
        putI16BE(layerInfo, 1);  putU32BE(layerInfo, static_cast<uint32_t>(clc.g.size()));
        putI16BE(layerInfo, 2);  putU32BE(layerInfo, static_cast<uint32_t>(clc.b.size()));

        layerInfo.push_back('8'); layerInfo.push_back('B'); layerInfo.push_back('I'); layerInfo.push_back('M');
        const char* bkey = psdBlendKey(layer.blendMode);
        layerInfo.insert(layerInfo.end(), bkey, bkey + 4);
        layerInfo.push_back(static_cast<uint8_t>(std::clamp(std::lround(layer.opacity * 255.0f), 0L, 255L)));
        layerInfo.push_back(0); // clipping base
        // Flags: bit 1 (0x02) = invisible
        layerInfo.push_back(layer.visible ? 0x00 : 0x02);
        layerInfo.push_back(0); // filler

        // Extra data field: layer mask (0) + blending ranges (0) + Pascal name padded to 4 bytes
        std::vector<uint8_t> extra;
        putU32BE(extra, 0); // mask data len
        putU32BE(extra, 0); // blending ranges len
        size_t rawNameLen = std::min<size_t>(layer.name.size(), 255);
        extra.push_back(static_cast<uint8_t>(rawNameLen));
        if (rawNameLen > 0) extra.insert(extra.end(), layer.name.data(), layer.name.data() + rawNameLen);
        size_t nameFieldLen = 1 + rawNameLen;
        size_t paddedNameLen = (nameFieldLen + 3) & ~static_cast<size_t>(3);
        while (nameFieldLen < paddedNameLen) {
            extra.push_back(0);
            ++nameFieldLen;
        }
        putU32BE(layerInfo, static_cast<uint32_t>(extra.size()));
        layerInfo.insert(layerInfo.end(), extra.begin(), extra.end());

        layerChans.push_back(std::move(clc));
    }

    // Channel image data for every layer
    for (const auto& clc : layerChans) {
        layerInfo.insert(layerInfo.end(), clc.a.begin(), clc.a.end());
        layerInfo.insert(layerInfo.end(), clc.r.begin(), clc.r.end());
        layerInfo.insert(layerInfo.end(), clc.g.begin(), clc.g.end());
        layerInfo.insert(layerInfo.end(), clc.b.begin(), clc.b.end());
    }

    if (layerInfo.size() & 1u) layerInfo.push_back(0); // word align

    std::vector<uint8_t> layerAndMask;
    putU32BE(layerAndMask, static_cast<uint32_t>(layerInfo.size()));
    layerAndMask.insert(layerAndMask.end(), layerInfo.begin(), layerInfo.end());
    putU32BE(layerAndMask, 0); // global layer mask info len

    putU32BE(psd, static_cast<uint32_t>(layerAndMask.size()));
    psd.insert(psd.end(), layerAndMask.begin(), layerAndMask.end());

    // 5. Merged Image Data (RLE PackBits planar R, G, B [, A])
    int mergedChans = doc.bgTransparent ? 4 : 3;
    std::vector<std::vector<uint8_t>> mPlanes(mergedChans, std::vector<uint8_t>(totalPx));
    for (size_t i = 0; i < totalPx; ++i) {
        mPlanes[0][i] = merged[i * 4 + 0];
        mPlanes[1][i] = merged[i * 4 + 1];
        mPlanes[2][i] = merged[i * 4 + 2];
        if (mergedChans == 4) mPlanes[3][i] = merged[i * 4 + 3];
    }

    putU16BE(psd, 1); // RLE PackBits
    size_t mRowTablePos = psd.size();
    psd.resize(mRowTablePos + static_cast<size_t>(mergedChans) * static_cast<size_t>(h) * 2, 0);
    std::vector<uint8_t> rowBuf;
    for (int ch = 0; ch < mergedChans; ++ch) {
        for (int y = 0; y < h; ++y) {
            rowBuf.clear();
            encodePackBitsRow(mPlanes[ch].data() + static_cast<size_t>(y) * static_cast<size_t>(w), w, rowBuf);
            uint16_t rLen = static_cast<uint16_t>(rowBuf.size());
            size_t idx = mRowTablePos + (static_cast<size_t>(ch) * static_cast<size_t>(h) + static_cast<size_t>(y)) * 2;
            psd[idx] = static_cast<uint8_t>((rLen >> 8) & 0xFF);
            psd[idx + 1] = static_cast<uint8_t>(rLen & 0xFF);
            psd.insert(psd.end(), rowBuf.begin(), rowBuf.end());
        }
    }

    return writeFileAtomic(path, psd);
}

} // namespace chroma
