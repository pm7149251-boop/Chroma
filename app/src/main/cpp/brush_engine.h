#pragma once

#include <GLES3/gl3.h>
#include <array>
#include <vector>

namespace chroma {

enum class TipShape : int {
    HardRound = 0,
    Textured = 1,
    Irregular = 2,
    Bristle = 3
};

enum class PressureMode : int {
    SizeOnly = 0,
    FlowAndSize = 1
};

struct BrushParams {
    TipShape tipShape = TipShape::HardRound;
    float size = 18.0f;           // diameter in canvas pixels
    float flow = 0.85f;           // 0..1 per stamp opacity
    float opacity = 1.0f;         // 0..1 max stroke opacity multiplier
    float spacing = 0.025f;       // fraction of diameter (0.01 .. 0.15)
    float hardness = 0.9f;        // 0..1
    float stabilization = 0.55f;  // 0..1
    PressureMode pressureMode = PressureMode::SizeOnly;
    bool wetMixEnabled = false;
    float wetMixStrength = 0.0f;    // 0..1
    float wetViscosity = 0.45f;     // 0..1 (low = fluid watercolor, high = thick oil/impasto)
    float pigmentDiffusion = 0.35f; // 0..1 (wet-edge spread & capillary bleed)
    float scatter = 0.0f;           // 0..1 perpendicular stamp offset
    float sizeJitter = 0.0f;        // 0..1 per-stamp size randomness
    float angleJitter = 0.0f;       // 0..1 per-stamp angle randomness
    bool followDirection = false;
};

struct StampPoint {
    float x = 0.0f;
    float y = 0.0f;
    float size = 10.0f;
    float alpha = 1.0f;
    float angle = 0.0f;
    float tilt = 0.0f;
};

class BrushEngine {
public:
    BrushEngine();
    ~BrushEngine();

    void initTextures();
    void releaseTextures();

    GLuint tipTexture(TipShape shape) const;

    void beginStroke(float x, float y, float pressure, float tilt, float orientation,
                     const BrushParams& params);
    std::vector<StampPoint> moveStroke(float x, float y, float pressure, float tilt,
                                       float orientation, const BrushParams& params);
    std::vector<StampPoint> endStroke(const BrushParams& params);

private:
    struct RawPoint {
        float x = 0.0f;
        float y = 0.0f;
        float pressure = 1.0f;
        float tilt = 0.0f;
        float orientation = 0.0f;
    };

    void generateTipTexture(TipShape shape, GLuint texId);
    void appendInterpolated(const RawPoint& target, const BrushParams& params,
                            std::vector<StampPoint>& outStamps);
    StampPoint makeStamp(float x, float y, float pressure, float tilt,
                         float orientation, float angle, const BrushParams& params);

    std::array<GLuint, 4> m_tipTextures{0, 0, 0, 0};
    bool m_active = false;
    bool m_didMove = false;
    bool m_angleInitialized = false;
    RawPoint m_stabilized{};
    RawPoint m_prevStabilized{};
    RawPoint m_prevMid{};
    RawPoint m_lastRaw{};
    RawPoint m_lastEmitted{};
    float m_distAccum = 0.0f;
    float m_lastAngle = 0.0f;
    uint32_t m_stampIndex = 0;
};

} // namespace chroma
