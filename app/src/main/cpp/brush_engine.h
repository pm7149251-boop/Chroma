#pragma once

#include <GLES3/gl3.h>
#include <array>
#include <cstdint>
#include <vector>

namespace chroma {

enum class TipShape : int {
    Round = 0,       // Clean round / oval / calligraphy chisel (respects roundness)
    Flat = 1,        // Squared bevel flat brush (oil, gouache, acrylic, stylized)
    Textured = 2,    // Dry charcoal / pastel tooth
    Irregular = 3,   // Organic painterly lobe dab
    Bristle = 4,     // Multi-fiber hog-hair tuft
    Watercolor = 5,  // Feathered wash dab with organic bloom lobes
    DryRake = 6,     // Sparse split dry-brush streaks
    Atmospheric = 7  // Soft speckled mist / cloud stipple
};

enum class GrainMode : int {
    Paper = 0,   // Cold-press watercolor / sketching paper tooth
    Canvas = 1,  // Woven linen artist canvas warp & weft
    Stipple = 2  // Fine mineral / dry-media grit
};

enum class PressureMode : int {
    SizeOnly = 0,
    FlowAndSize = 1
};

struct BrushParams {
    TipShape tipShape = TipShape::Round;
    float size = 18.0f;            // diameter (screen px if scaleWithZoom, canvas px otherwise)
    bool scaleWithZoom = true;     // dynamic brush zoom scale (consistent touch size across zoom)
    float flow = 0.85f;            // 0..1 per-stamp buildup
    float opacity = 1.0f;          // 0..1 max stroke opacity multiplier
    float spacing = 0.025f;        // fraction of diameter (0.01 .. 0.80)
    float hardness = 0.9f;         // 0..1
    float roundness = 1.0f;        // 0.15..1.0 tip aspect ratio (flat/chisel/calligraphy)
    float stabilization = 0.55f;   // 0..1 streamline smoothing
    PressureMode pressureMode = PressureMode::SizeOnly;

    // Canvas-space paper/linen grain
    GrainMode grainMode = GrainMode::Paper;
    float grainStrength = 0.0f;    // 0..1
    float grainScale = 1.0f;       // 0.4..3.0

    // Touch-first expressiveness & dynamics
    float taper = 0.0f;            // 0..1 smooth start/end stroke taper
    float velocityDynamics = 0.0f; // -1..1 (-: thin/dry when fast, +: wider expressive wash when fast)
    float scatter = 0.0f;          // 0..1 perpendicular stamp offset
    float sizeJitter = 0.0f;       // 0..1 per-stamp size randomness
    float angleJitter = 0.0f;      // 0..1 per-stamp angle randomness
    float colorJitter = 0.0f;      // 0..1 subtle per-stamp OKLab hue/lightness shift
    bool followDirection = false;

    // Wet paint & tactile impasto physics (brush only)
    bool wetMixEnabled = false;
    float wetMixStrength = 0.0f;    // 0..1
    float wetViscosity = 0.45f;     // 0..1 (low = fluid watercolor, high = thick oil/impasto)
    float pigmentDiffusion = 0.35f; // 0..1 (wet-edge spread & capillary bleed)
    float wetEdge = 0.0f;           // 0..1 continuous stroke-level watercolor edge pooling
    float impasto = 0.0f;           // 0..1 continuous 3D bevel ridge & studio specular highlight
};

struct StampPoint {
    float x = 0.0f;
    float y = 0.0f;
    float size = 10.0f;
    float alpha = 1.0f;
    float angle = 0.0f;
    float roundness = 1.0f;
    float tilt = 0.0f;
    float grainBoost = 0.0f; // extra dry-brush grain breakup at high speed (0..0.65)
    float lightShift = 0.0f; // subtle OKLab lightness shift
    float hueShift = 0.0f;   // subtle OKLab hue angle shift (radians)
};

class BrushEngine {
public:
    static constexpr int kTipCount = 8;
    static constexpr int kGrainCount = 3;

    BrushEngine();
    ~BrushEngine();

    void initTextures();
    void releaseTextures();

    GLuint tipTexture(TipShape shape) const;
    GLuint grainTexture(GrainMode mode) const;

    void beginStroke(float x, float y, float pressure, float tilt, float orientation,
                     int64_t timeMs, float zoom, const BrushParams& params);
    std::vector<StampPoint> moveStroke(float x, float y, float pressure, float tilt,
                                       float orientation, int64_t timeMs, float zoom,
                                       const BrushParams& params);
    std::vector<StampPoint> endStroke(float zoom, const BrushParams& params);

private:
    struct RawPoint {
        float x = 0.0f;
        float y = 0.0f;
        float pressure = 1.0f;
        float tilt = 0.0f;
        float orientation = 0.0f;
    };

    void generateTipTexture(TipShape shape, GLuint texId);
    void generateGrainTexture(GrainMode mode, GLuint texId);
    void appendInterpolated(const RawPoint& target, float taperEndScale,
                            const BrushParams& params,
                            std::vector<StampPoint>& outStamps);
    StampPoint makeStamp(float x, float y, float pressure, float tilt,
                         float orientation, float angle, float taperFactor,
                         const BrushParams& params);

    std::array<GLuint, kTipCount> m_tipTextures{};
    std::array<GLuint, kGrainCount> m_grainTextures{};
    bool m_active = false;
    bool m_didMove = false;
    bool m_angleInitialized = false;
    RawPoint m_stabilized{};
    RawPoint m_prevStabilized{};
    RawPoint m_prevMid{};
    RawPoint m_lastRaw{};
    RawPoint m_lastEmitted{};
    float m_distAccum = 0.0f;
    float m_totalLength = 0.0f;
    float m_lastAngle = 0.0f;
    float m_normSpeed = 0.0f; // smoothed 0..1 screen velocity
    int64_t m_lastTimeMs = 0;
    uint32_t m_stampIndex = 0;
};

} // namespace chroma
