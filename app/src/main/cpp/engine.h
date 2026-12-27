#pragma once

#include "brush_engine.h"
#include "color_oklab.h"
#include "file_io.h"

#include <GLES3/gl3.h>
#include <cstdint>
#include <deque>
#include <functional>
#include <mutex>
#include <string>
#include <unordered_map>
#include <vector>

namespace chroma {

enum class ToolType : int {
    Brush = 0,
    Eraser = 1,
    Eyedropper = 2,
    Pan = 3
};

enum class BlendMode : int {
    Normal = 0,
    Multiply = 1,
    Screen = 2,
    Overlay = 3,
    Darken = 4,
    Lighten = 5,
    ColorDodge = 6,
    ColorBurn = 7,
    HardLight = 8,
    SoftLight = 9,
    Difference = 10,
    Exclusion = 11
};

struct LayerInfo {
    int id = 0;
    std::string name;
    bool visible = true;
    float opacity = 1.0f;
    int blendMode = 0;
};

struct EngineStateSnapshot {
    int canvasWidth = 1080;
    int canvasHeight = 1440;
    int activeLayerId = 1;
    bool canUndo = false;
    bool canRedo = false;
    float zoom = 1.0f;
    float panX = 0.0f;
    float panY = 0.0f;
    float rotation = 0.0f;
    bool bgTransparent = false;
    uint32_t bgColorArgb = 0xFFFFFFFFu;
    std::vector<LayerInfo> layers;
};

class ChromaEngine {
public:
    ChromaEngine();
    ~ChromaEngine();

    // GL lifecycle (called on GL thread)
    void onSurfaceCreated();
    void onSurfaceChanged(int width, int height);
    void onDrawFrame();
    void releaseGL();

    // Queue commands from any thread (executed safely on GL thread)
    void newCanvas(int width, int height);
    void loadCanvasFromRgba(int width, int height, bool bgTransparent, std::vector<uint8_t> rgba);
    void loadProjectDocument(SerializedDocument doc);
    void setTool(ToolType tool);
    void setBrushColorSrgb(float r, float g, float b);
    void setBrushParams(const BrushParams& params);
    void setEraserParams(const BrushParams& params);
    void setBackground(bool transparent, float r, float g, float b);

    // Touch input (screen top-left coordinates, with stylus tilt, orientation & event time)
    void pointerDown(float screenX, float screenY, float pressure,
                     float tilt = 0.0f, float orientation = 0.0f, int64_t timeMs = 0);
    void pointerMove(float screenX, float screenY, float pressure,
                     float tilt = 0.0f, float orientation = 0.0f, int64_t timeMs = 0);
    void pointerUp(float screenX, float screenY);
    void pointerCancel();
    void beginTempEyedropper(float screenX, float screenY);
    void moveTempEyedropper(float screenX, float screenY);
    void endTempEyedropper();

    // Viewport navigation
    void panBy(float dx, float dy);
    void zoomAt(float scaleFactor, float pivotScreenX, float pivotScreenY);
    void rotateBy(float deltaRad, float pivotScreenX, float pivotScreenY);
    void setRotation(float angleRad);
    void resetRotation();
    void fitToView();
    void setZoom(float zoom);

    // Undo / Redo (sparse tile-diff & command history in C++ memory)
    void undo();
    void redo();

    // Layers management
    void addLayer(const std::string& name);
    void duplicateLayer(int layerId);
    void deleteLayer(int layerId);
    void selectLayer(int layerId);
    void moveLayerUp(int layerId);
    void moveLayerDown(int layerId);
    void moveLayerToIndex(int layerId, int targetIndex);
    void setLayerVisibility(int layerId, bool visible);
    void setLayerOpacity(int layerId, float opacity);
    void setLayerBlendMode(int layerId, int blendMode);
    void renameLayer(int layerId, const std::string& name);
    void clearLayer(int layerId);
    void mergeLayerDown(int layerId);

    // Synchronous queries & native serialization handshakes
    EngineStateSnapshot getStateSnapshot() const;
    bool consumePickedColor(RGB& outSrgb, OKLab& outLab, OKLCH& outLch);
    bool getLoupeSnapshot(bool& outActive, float& outX, float& outY,
                          uint32_t& outCenterArgb, std::vector<uint32_t>& outPixels);
    bool exportCanvasRgba(int& outW, int& outH, std::vector<uint8_t>& outRgba);
    bool requestDocumentCapture(SerializedDocument& outDoc);
    uint64_t layerThumbVersion() const;
    bool getLayerThumb(int layerId, std::vector<uint32_t>& outArgb) const;

    // Lightweight version counter for Compose state polling
    uint64_t stateVersion() const;

private:
    static constexpr int kTileSize = 128;
    static constexpr int kLayerThumbSize = 48;
    static constexpr size_t kMaxUndoSteps = 40;
    static constexpr size_t kMaxUndoBytes = 96u * 1024u * 1024u;

    struct Layer {
        int id = 0;
        std::string name;
        bool visible = true;
        float opacity = 1.0f;
        int blendMode = 0;
        GLuint tex = 0;
        GLuint fbo = 0;
    };

    struct TileDiff {
        int x = 0; // GL bottom-left pixel origin
        int y = 0;
        int w = 0;
        int h = 0;
        std::vector<uint8_t> beforePixels;
        std::vector<uint8_t> afterPixels;
    };

    struct LayerSnap {
        int id = 0;
        std::string name;
        bool visible = true;
        float opacity = 1.0f;
        int blendMode = 0;
        std::vector<uint8_t> fullPixels;
    };

    struct UndoEntry {
        enum class Kind { Tiles, Reorder, Structural };
        Kind kind = Kind::Tiles;
        int layerId = 0;
        std::vector<TileDiff> tiles;
        // For zero-pixel-copy layer reordering
        std::vector<int> orderBefore;
        std::vector<int> orderAfter;
        // For structural layer changes
        std::vector<LayerSnap> docBefore;
        std::vector<LayerSnap> docAfter;
        int activeBefore = 0;
        int activeAfter = 0;
        size_t byteCost = 0;
    };

    // GL helpers
    GLuint compileShader(GLenum type, const char* src);
    GLuint createProgram(const char* vertSrc, const char* fragSrc);
    void createTextureAndFbo(int w, int h, GLuint& tex, GLuint& fbo);
    void destroyTextureAndFbo(GLuint& tex, GLuint& fbo);
    void clearFbo(GLuint fbo, float r, float g, float b, float a);
    void copyTextureToFbo(GLuint srcTex, GLuint dstFbo);

    void createCanvasInternal(int w, int h);
    void destroyCanvasInternal();
    void initPrograms();
    void destroyPrograms();
    void initGeometry();
    void destroyGeometry();

    Layer* findLayer(int id);
    int findLayerIndex(int id) const;
    void compositeLayers();
    void renderCursorOverlay();
    void screenToCanvas(float sx, float sy, float& cx, float& cy) const;

    void markDirtyTiles(int topLeftMinX, int topLeftMinY, int topLeftMaxX, int topLeftMaxY);
    void flushCommands();
    BrushParams effectiveBrushParams(const BrushParams& p) const;
    void compositeStrokeToLayer(Layer* layer, int mode, float opacity,
                                float wetEdge, float impasto,
                                int minX, int minY, int maxX, int maxY);
    void executeDrawStamps(const std::vector<StampPoint>& stamps, bool isEraser);
    void finalizeStrokeUndo();
    size_t computeEntryBytes(const UndoEntry& entry) const;
    void pushUndoEntry(UndoEntry&& entry);
    void applyTileDiffs(Layer* layer, const std::vector<TileDiff>& tiles, bool useAfter);
    void applyLayerOrder(const std::vector<int>& order);
    void applyLayerSnapList(const std::vector<LayerSnap>& snaps, int activeId);
    std::vector<LayerSnap> captureDocSnapshot();
    SerializedDocument captureSerializedDocument();
    void beginStructuralUndo(UndoEntry& entry);
    void finishStructuralUndo(UndoEntry&& entry);
    void pickColorAt(float screenX, float screenY);
    void refreshLayerThumbnails();
    void publishStateSnapshot();

    void handleStrokeDown(float sx, float sy, float pressure, float tilt, float orientation, int64_t timeMs);
    void handleStrokeMove(float sx, float sy, float pressure, float tilt, float orientation, int64_t timeMs);
    void handleStrokeUp(float sx, float sy);
    void handleStrokeCancel();

    void bumpVersion();

    // Command queue executed on GL thread
    std::mutex m_cmdMutex;
    std::vector<std::function<void()>> m_commands;

    // Export / Serialization handshakes (GL thread produces, IO thread consumes)
    std::mutex m_exportMutex;
    bool m_exportPending = false;
    std::vector<uint8_t> m_exportBuffer;
    int m_exportW = 0;
    int m_exportH = 0;

    bool m_docCapturePending = false;
    bool m_docCaptureReady = false;
    SerializedDocument m_capturedDoc;

    // Thread-safe read snapshot
    mutable std::mutex m_stateMutex;
    EngineStateSnapshot m_snapshot;
    uint64_t m_stateVersion = 1;

    // Picked eyedropper color & zoomed loupe handshake
    static constexpr int kLoupeSize = 11;
    mutable std::mutex m_pickMutex;
    bool m_hasPickedColor = false;
    RGB m_pickedSrgb{};
    OKLab m_pickedLab{};
    OKLCH m_pickedLch{};
    bool m_loupeActive = false;
    float m_loupeScreenX = 0.0f;
    float m_loupeScreenY = 0.0f;
    uint32_t m_loupeCenterArgb = 0xFFFFFFFFu;
    std::vector<uint32_t> m_loupePixels;

    // GL state (GL thread only)
    bool m_glReady = false;
    int m_viewportW = 1;
    int m_viewportH = 1;
    int m_canvasW = 1080;
    int m_canvasH = 1440;
    int m_maxTexSize = 4096;

    // Tile grid metadata
    int m_tileCols = 0;
    int m_tileRows = 0;
    std::vector<uint8_t> m_dirtyTileFlags;

    // Shaders
    GLuint m_progBrush = 0;
    GLuint m_progWetMix = 0;
    GLuint m_progErase = 0;
    GLuint m_progComposite = 0;
    GLuint m_progCopy = 0;
    GLuint m_progStrokeComposite = 0;
    GLuint m_progDisplay = 0;
    GLuint m_progCursor = 0;

    // Geometry
    GLuint m_quadVao = 0;
    GLuint m_quadVbo = 0;
    GLuint m_stampVao = 0;
    GLuint m_stampVbo = 0;

    // Composite ping-pong & stroke buffers
    GLuint m_compTex[2] = {0, 0};
    GLuint m_compFbo[2] = {0, 0};
    int m_finalCompIdx = 0;

    GLuint m_snapshotTex = 0;
    GLuint m_snapshotFbo = 0;
    GLuint m_preStrokeTex = 0;
    GLuint m_preStrokeFbo = 0;
    GLuint m_strokeTex = 0;
    GLuint m_strokeFbo = 0;
    GLuint m_thumbTex = 0;
    GLuint m_thumbFbo = 0;
    bool m_compositeDirty = true;
    bool m_layerThumbsDirty = true;

    mutable std::mutex m_thumbMutex;
    std::unordered_map<int, std::vector<uint32_t>> m_layerThumbs;
    uint64_t m_layerThumbsVersion = 0;

    // Document layers
    std::vector<Layer> m_layers;
    int m_nextLayerId = 1;
    int m_activeLayerId = 1;
    bool m_bgTransparent = false;
    RGB m_bgColor{1.0f, 1.0f, 1.0f};

    // Undo / Redo stacks (C++ heap only, memory-capped)
    std::deque<UndoEntry> m_undoStack;
    std::deque<UndoEntry> m_redoStack;
    size_t m_undoBytesUsed = 0;

    // Active tool & brush settings
    ToolType m_tool = ToolType::Brush;
    RGB m_brushColor{0.10f, 0.10f, 0.12f};
    OKLab m_brushOklab{0.17f, 0.0f, 0.0f};
    BrushParams m_brushParams;
    BrushParams m_eraserParams;
    BrushEngine m_brushEngine;

    // Active stroke tracking
    bool m_strokeActive = false;
    bool m_strokeIsEraser = false;
    int m_strokeLayerId = 0;
    int m_dirtyMinX = 0;
    int m_dirtyMinY = 0;
    int m_dirtyMaxX = 0;
    int m_dirtyMaxY = 0;
    OKLab m_carryOklab{};
    float m_carryAlpha = 0.0f;
    float m_lastWetSampleX = -10000.0f;
    float m_lastWetSampleY = -10000.0f;

    // Viewport transform
    float m_zoom = 1.0f;
    float m_panX = 0.0f;
    float m_panY = 0.0f;
    float m_rotation = 0.0f; // radians
    bool m_needsInitialFit = true;

    // Temporary hold-to-dropper state (does not change m_tool)
    bool m_tempEyedropperActive = false;

    // Pointer cursor overlay state
    bool m_cursorVisible = false;
    float m_cursorScreenX = 0.0f;
    float m_cursorScreenY = 0.0f;
    float m_lastPanX = 0.0f;
    float m_lastPanY = 0.0f;
};

} // namespace chroma
