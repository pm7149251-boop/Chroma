#include "engine.h"
#include "shaders.h"

#include <android/log.h>
#include <algorithm>
#include <cmath>
#include <cstring>

#define LOG_TAG "ChromaEngine"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

namespace chroma {

ChromaEngine::ChromaEngine() {
    m_brushParams.tipShape = TipShape::Round;
    m_brushParams.size = 18.0f;
    m_brushParams.scaleWithZoom = true;
    m_brushParams.flow = 0.90f;
    m_brushParams.opacity = 1.0f;
    m_brushParams.spacing = 0.025f;
    m_brushParams.hardness = 0.92f;
    m_brushParams.roundness = 1.0f;
    m_brushParams.stabilization = 0.55f;
    m_brushParams.pressureMode = PressureMode::SizeOnly;
    m_brushParams.grainMode = GrainMode::Paper;
    m_brushParams.grainStrength = 0.0f;
    m_brushParams.grainScale = 1.0f;
    m_brushParams.taper = 0.55f;
    m_brushParams.velocityDynamics = -0.35f;
    m_brushParams.scatter = 0.0f;
    m_brushParams.sizeJitter = 0.0f;
    m_brushParams.angleJitter = 0.0f;
    m_brushParams.colorJitter = 0.0f;
    m_brushParams.followDirection = false;
    m_brushParams.wetMixEnabled = false;
    m_brushParams.wetMixStrength = 0.0f;
    m_brushParams.wetViscosity = 0.45f;
    m_brushParams.pigmentDiffusion = 0.35f;
    m_brushParams.wetEdge = 0.0f;
    m_brushParams.impasto = 0.0f;

    m_eraserParams.tipShape = TipShape::Round;
    m_eraserParams.size = 36.0f;
    m_eraserParams.scaleWithZoom = true;
    m_eraserParams.flow = 0.95f;
    m_eraserParams.opacity = 1.0f;
    m_eraserParams.spacing = 0.03f;
    m_eraserParams.hardness = 0.90f;
    m_eraserParams.roundness = 1.0f;
    m_eraserParams.stabilization = 0.40f;
    m_eraserParams.pressureMode = PressureMode::SizeOnly;
    m_eraserParams.grainMode = GrainMode::Paper;
    m_eraserParams.grainStrength = 0.0f;
    m_eraserParams.grainScale = 1.0f;
    m_eraserParams.taper = 0.0f;
    m_eraserParams.velocityDynamics = 0.0f;
    m_eraserParams.scatter = 0.0f;
    m_eraserParams.sizeJitter = 0.0f;
    m_eraserParams.angleJitter = 0.0f;
    m_eraserParams.colorJitter = 0.0f;
    m_eraserParams.followDirection = false;
    m_eraserParams.wetMixEnabled = false;
    m_eraserParams.wetMixStrength = 0.0f;
    m_eraserParams.wetViscosity = 0.45f;
    m_eraserParams.pigmentDiffusion = 0.35f;
    m_eraserParams.wetEdge = 0.0f;
    m_eraserParams.impasto = 0.0f;

    m_brushOklab = srgbToOklab(m_brushColor);
}

BrushParams ChromaEngine::effectiveBrushParams(const BrushParams& p) const {
    BrushParams eff = p;
    if (p.scaleWithZoom) {
        eff.size = std::clamp(p.size / std::max(0.15f, m_zoom), 1.5f, 420.0f);
    } else {
        eff.size = std::clamp(p.size, 1.5f, 420.0f);
    }
    return eff;
}

ChromaEngine::~ChromaEngine() = default;

GLuint ChromaEngine::compileShader(GLenum type, const char* src) {
    GLuint s = glCreateShader(type);
    glShaderSource(s, 1, &src, nullptr);
    glCompileShader(s);
    GLint ok = 0;
    glGetShaderiv(s, GL_COMPILE_STATUS, &ok);
    if (!ok) {
        char log[1024];
        glGetShaderInfoLog(s, sizeof(log), nullptr, log);
        LOGE("Shader compile failed: %s", log);
        glDeleteShader(s);
        return 0;
    }
    return s;
}

GLuint ChromaEngine::createProgram(const char* vertSrc, const char* fragSrc) {
    GLuint vs = compileShader(GL_VERTEX_SHADER, vertSrc);
    GLuint fs = compileShader(GL_FRAGMENT_SHADER, fragSrc);
    if (!vs || !fs) {
        if (vs) glDeleteShader(vs);
        if (fs) glDeleteShader(fs);
        return 0;
    }
    GLuint p = glCreateProgram();
    glAttachShader(p, vs);
    glAttachShader(p, fs);
    glLinkProgram(p);
    GLint ok = 0;
    glGetProgramiv(p, GL_LINK_STATUS, &ok);
    glDeleteShader(vs);
    glDeleteShader(fs);
    if (!ok) {
        char log[1024];
        glGetProgramInfoLog(p, sizeof(log), nullptr, log);
        LOGE("Program link failed: %s", log);
        glDeleteProgram(p);
        return 0;
    }
    return p;
}

void ChromaEngine::initPrograms() {
    m_progBrush = createProgram(shaders::kStampVert, shaders::kBrushStampFrag);
    m_progWetMix = createProgram(shaders::kStampVert, shaders::kWetMixStampFrag);
    m_progErase = createProgram(shaders::kStampVert, shaders::kEraseStampFrag);
    m_progComposite = createProgram(shaders::kQuadVert, shaders::kCompositeFrag);
    m_progCopy = createProgram(shaders::kQuadVert, shaders::kCopyFrag);
    m_progStrokeComposite = createProgram(shaders::kQuadVert, shaders::kStrokeCompositeFrag);
    m_progDisplay = createProgram(shaders::kQuadVert, shaders::kDisplayFrag);
    m_progCursor = createProgram(shaders::kQuadVert, shaders::kCursorFrag);
}

void ChromaEngine::destroyPrograms() {
    auto del = [](GLuint& p) { if (p) { glDeleteProgram(p); p = 0; } };
    del(m_progBrush);
    del(m_progWetMix);
    del(m_progErase);
    del(m_progComposite);
    del(m_progCopy);
    del(m_progStrokeComposite);
    del(m_progDisplay);
    del(m_progCursor);
}

void ChromaEngine::initGeometry() {
    const float quadVerts[] = {
        -1.0f, -1.0f, 0.0f, 0.0f,
         1.0f, -1.0f, 1.0f, 0.0f,
        -1.0f,  1.0f, 0.0f, 1.0f,
         1.0f,  1.0f, 1.0f, 1.0f,
    };
    glGenVertexArrays(1, &m_quadVao);
    glGenBuffers(1, &m_quadVbo);
    glBindVertexArray(m_quadVao);
    glBindBuffer(GL_ARRAY_BUFFER, m_quadVbo);
    glBufferData(GL_ARRAY_BUFFER, sizeof(quadVerts), quadVerts, GL_STATIC_DRAW);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), nullptr);
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), reinterpret_cast<void*>(2 * sizeof(float)));

    const float stampVerts[] = {
        -0.5f, -0.5f, 0.0f, 0.0f,
         0.5f, -0.5f, 1.0f, 0.0f,
        -0.5f,  0.5f, 0.0f, 1.0f,
         0.5f,  0.5f, 1.0f, 1.0f,
    };
    glGenVertexArrays(1, &m_stampVao);
    glGenBuffers(1, &m_stampVbo);
    glBindVertexArray(m_stampVao);
    glBindBuffer(GL_ARRAY_BUFFER, m_stampVbo);
    glBufferData(GL_ARRAY_BUFFER, sizeof(stampVerts), stampVerts, GL_STATIC_DRAW);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), nullptr);
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), reinterpret_cast<void*>(2 * sizeof(float)));
    glBindVertexArray(0);
}

void ChromaEngine::destroyGeometry() {
    if (m_quadVao) { glDeleteVertexArrays(1, &m_quadVao); m_quadVao = 0; }
    if (m_quadVbo) { glDeleteBuffers(1, &m_quadVbo); m_quadVbo = 0; }
    if (m_stampVao) { glDeleteVertexArrays(1, &m_stampVao); m_stampVao = 0; }
    if (m_stampVbo) { glDeleteBuffers(1, &m_stampVbo); m_stampVbo = 0; }
}

void ChromaEngine::createTextureAndFbo(int w, int h, GLuint& tex, GLuint& fbo) {
    glGenTextures(1, &tex);
    glBindTexture(GL_TEXTURE_2D, tex);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, nullptr);

    glGenFramebuffers(1, &fbo);
    glBindFramebuffer(GL_FRAMEBUFFER, fbo);
    glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, tex, 0);
    glClearColor(0.0f, 0.0f, 0.0f, 0.0f);
    glClear(GL_COLOR_BUFFER_BIT);
    glBindFramebuffer(GL_FRAMEBUFFER, 0);
    glBindTexture(GL_TEXTURE_2D, 0);
}

void ChromaEngine::destroyTextureAndFbo(GLuint& tex, GLuint& fbo) {
    if (fbo) { glDeleteFramebuffers(1, &fbo); fbo = 0; }
    if (tex) { glDeleteTextures(1, &tex); tex = 0; }
}

void ChromaEngine::clearFbo(GLuint fbo, float r, float g, float b, float a) {
    glBindFramebuffer(GL_FRAMEBUFFER, fbo);
    glDisable(GL_BLEND);
    glClearColor(r, g, b, a);
    glClear(GL_COLOR_BUFFER_BIT);
    glBindFramebuffer(GL_FRAMEBUFFER, 0);
}

void ChromaEngine::copyTextureToFbo(GLuint srcTex, GLuint dstFbo) {
    glBindFramebuffer(GL_FRAMEBUFFER, dstFbo);
    glViewport(0, 0, m_canvasW, m_canvasH);
    glDisable(GL_BLEND);
    glUseProgram(m_progCopy);
    glActiveTexture(GL_TEXTURE0);
    glBindTexture(GL_TEXTURE_2D, srcTex);
    glUniform1i(glGetUniformLocation(m_progCopy, "uTex"), 0);
    glBindVertexArray(m_quadVao);
    glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
    glBindVertexArray(0);
    glBindFramebuffer(GL_FRAMEBUFFER, 0);
}

void ChromaEngine::destroyCanvasInternal() {
    for (auto& layer : m_layers) {
        destroyTextureAndFbo(layer.tex, layer.fbo);
    }
    m_layers.clear();
    destroyTextureAndFbo(m_compTex[0], m_compFbo[0]);
    destroyTextureAndFbo(m_compTex[1], m_compFbo[1]);
    destroyTextureAndFbo(m_snapshotTex, m_snapshotFbo);
    destroyTextureAndFbo(m_preStrokeTex, m_preStrokeFbo);
    destroyTextureAndFbo(m_strokeTex, m_strokeFbo);
    m_undoStack.clear();
    m_redoStack.clear();
    m_undoBytesUsed = 0;
    m_dirtyTileFlags.clear();
    m_tileCols = 0;
    m_tileRows = 0;
}

void ChromaEngine::createCanvasInternal(int w, int h) {
    destroyCanvasInternal();
    m_canvasW = std::clamp(w, 128, std::min(m_maxTexSize, 4096));
    m_canvasH = std::clamp(h, 128, std::min(m_maxTexSize, 4096));

    m_tileCols = (m_canvasW + kTileSize - 1) / kTileSize;
    m_tileRows = (m_canvasH + kTileSize - 1) / kTileSize;
    m_dirtyTileFlags.assign(static_cast<size_t>(m_tileCols) * static_cast<size_t>(m_tileRows), 0);

    createTextureAndFbo(m_canvasW, m_canvasH, m_compTex[0], m_compFbo[0]);
    createTextureAndFbo(m_canvasW, m_canvasH, m_compTex[1], m_compFbo[1]);
    createTextureAndFbo(m_canvasW, m_canvasH, m_snapshotTex, m_snapshotFbo);
    createTextureAndFbo(m_canvasW, m_canvasH, m_preStrokeTex, m_preStrokeFbo);
    createTextureAndFbo(m_canvasW, m_canvasH, m_strokeTex, m_strokeFbo);

    m_nextLayerId = 1;
    Layer base;
    base.id = m_nextLayerId++;
    base.name = "Layer 1";
    base.visible = true;
    base.opacity = 1.0f;
    base.blendMode = 0;
    createTextureAndFbo(m_canvasW, m_canvasH, base.tex, base.fbo);
    m_layers.push_back(base);
    m_activeLayerId = base.id;

    m_compositeDirty = true;
    m_layerThumbsDirty = true;
    m_needsInitialFit = true;
    fitToView();
    publishStateSnapshot();
}

void ChromaEngine::onSurfaceCreated() {
    glGetIntegerv(GL_MAX_TEXTURE_SIZE, &m_maxTexSize);
    glDisable(GL_DEPTH_TEST);
    glDisable(GL_CULL_FACE);

    initPrograms();
    initGeometry();
    m_brushEngine.initTextures();
    createTextureAndFbo(kLayerThumbSize, kLayerThumbSize, m_thumbTex, m_thumbFbo);
    m_glReady = true;

    createCanvasInternal(m_canvasW, m_canvasH);
    LOGI("ChromaEngine GL ready (maxTex=%d, tile=%d)", m_maxTexSize, kTileSize);
}

void ChromaEngine::onSurfaceChanged(int width, int height) {
    m_viewportW = std::max(1, width);
    m_viewportH = std::max(1, height);
    glViewport(0, 0, m_viewportW, m_viewportH);
    if (m_needsInitialFit) {
        fitToView();
        m_needsInitialFit = false;
    }
    publishStateSnapshot();
}

void ChromaEngine::releaseGL() {
    if (!m_glReady) return;
    destroyCanvasInternal();
    destroyTextureAndFbo(m_thumbTex, m_thumbFbo);
    m_brushEngine.releaseTextures();
    destroyGeometry();
    destroyPrograms();
    m_glReady = false;
}

ChromaEngine::Layer* ChromaEngine::findLayer(int id) {
    for (auto& l : m_layers) {
        if (l.id == id) return &l;
    }
    return nullptr;
}

int ChromaEngine::findLayerIndex(int id) const {
    for (size_t i = 0; i < m_layers.size(); ++i) {
        if (m_layers[i].id == id) return static_cast<int>(i);
    }
    return -1;
}

void ChromaEngine::screenToCanvas(float sx, float sy, float& cx, float& cy) const {
    float viewCenterX = static_cast<float>(m_viewportW) * 0.5f;
    float viewCenterY = static_cast<float>(m_viewportH) * 0.5f;
    float dx = sx - viewCenterX - m_panX;
    float dy = sy - viewCenterY - m_panY;
    float cs = std::cos(-m_rotation);
    float sn = std::sin(-m_rotation);
    float ux = dx * cs - dy * sn;
    float uy = dx * sn + dy * cs;
    cx = ux / m_zoom + static_cast<float>(m_canvasW) * 0.5f;
    cy = uy / m_zoom + static_cast<float>(m_canvasH) * 0.5f;
}

void ChromaEngine::markDirtyTiles(int topLeftMinX, int topLeftMinY,
                                  int topLeftMaxX, int topLeftMaxY) {
    if (m_tileCols <= 0 || m_tileRows <= 0) return;
    int x0 = std::clamp(topLeftMinX, 0, m_canvasW - 1);
    int x1 = std::clamp(topLeftMaxX, 0, m_canvasW - 1);
    int y0 = std::clamp(topLeftMinY, 0, m_canvasH - 1);
    int y1 = std::clamp(topLeftMaxY, 0, m_canvasH - 1);
    if (x1 < x0 || y1 < y0) return;

    int tx0 = x0 / kTileSize;
    int tx1 = x1 / kTileSize;
    int ty0 = y0 / kTileSize;
    int ty1 = y1 / kTileSize;

    for (int ty = ty0; ty <= ty1; ++ty) {
        for (int tx = tx0; tx <= tx1; ++tx) {
            m_dirtyTileFlags[static_cast<size_t>(ty) * static_cast<size_t>(m_tileCols) + static_cast<size_t>(tx)] = 1;
        }
    }
}

void ChromaEngine::flushCommands() {
    std::vector<std::function<void()>> batch;
    {
        std::lock_guard<std::mutex> lock(m_cmdMutex);
        if (m_commands.empty()) return;
        batch.swap(m_commands);
    }
    for (auto& cmd : batch) {
        cmd();
    }
}

void ChromaEngine::compositeLayers() {
    int readIdx = 0;
    int writeIdx = 1;
    clearFbo(m_compFbo[readIdx], 0.0f, 0.0f, 0.0f, 0.0f);

    glViewport(0, 0, m_canvasW, m_canvasH);
    glDisable(GL_BLEND);
    glUseProgram(m_progComposite);
    glBindVertexArray(m_quadVao);

    GLint locBottom = glGetUniformLocation(m_progComposite, "uBottomTex");
    GLint locTop = glGetUniformLocation(m_progComposite, "uTopTex");
    GLint locOpacity = glGetUniformLocation(m_progComposite, "uOpacity");
    GLint locBlend = glGetUniformLocation(m_progComposite, "uBlendMode");

    for (const auto& layer : m_layers) {
        if (!layer.visible || layer.opacity <= 0.001f) continue;

        glBindFramebuffer(GL_FRAMEBUFFER, m_compFbo[writeIdx]);
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, m_compTex[readIdx]);
        glUniform1i(locBottom, 0);

        glActiveTexture(GL_TEXTURE1);
        glBindTexture(GL_TEXTURE_2D, layer.tex);
        glUniform1i(locTop, 1);

        glUniform1f(locOpacity, layer.opacity);
        glUniform1i(locBlend, layer.blendMode);

        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
        std::swap(readIdx, writeIdx);
    }

    glBindVertexArray(0);
    glBindFramebuffer(GL_FRAMEBUFFER, 0);
    m_finalCompIdx = readIdx;
    m_compositeDirty = false;
}

void ChromaEngine::renderCursorOverlay() {
    if (!m_cursorVisible) return;
    if (m_tool != ToolType::Brush && m_tool != ToolType::Eraser) return;

    const BrushParams& p = (m_tool == ToolType::Eraser) ? m_eraserParams : m_brushParams;
    float radiusScreen = p.scaleWithZoom
        ? std::max(3.0f, p.size * 0.5f)
        : std::max(3.0f, p.size * 0.5f * m_zoom);

    glEnable(GL_BLEND);
    glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
    glUseProgram(m_progCursor);
    glUniform2f(glGetUniformLocation(m_progCursor, "uViewportSize"),
                static_cast<float>(m_viewportW), static_cast<float>(m_viewportH));
    glUniform2f(glGetUniformLocation(m_progCursor, "uCursorPos"), m_cursorScreenX, m_cursorScreenY);
    glUniform1f(glGetUniformLocation(m_progCursor, "uCursorRadius"), radiusScreen);
    glUniform3f(glGetUniformLocation(m_progCursor, "uCursorColor"), 0.95f, 0.95f, 0.98f);
    glUniform1f(glGetUniformLocation(m_progCursor, "uCursorAlpha"), 0.72f);

    glBindVertexArray(m_quadVao);
    glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
    glBindVertexArray(0);
    glDisable(GL_BLEND);
}

SerializedDocument ChromaEngine::captureSerializedDocument() {
    SerializedDocument doc;
    doc.width = m_canvasW;
    doc.height = m_canvasH;
    doc.bgTransparent = m_bgTransparent;
    doc.bgR = static_cast<uint8_t>(std::clamp(std::lround(m_bgColor.r * 255.0f), 0L, 255L));
    doc.bgG = static_cast<uint8_t>(std::clamp(std::lround(m_bgColor.g * 255.0f), 0L, 255L));
    doc.bgB = static_cast<uint8_t>(std::clamp(std::lround(m_bgColor.b * 255.0f), 0L, 255L));
    doc.activeLayerId = m_activeLayerId;
    doc.layers.reserve(m_layers.size());

    const size_t bytes = static_cast<size_t>(m_canvasW) * static_cast<size_t>(m_canvasH) * 4;
    glPixelStorei(GL_PACK_ALIGNMENT, 1);
    for (const auto& l : m_layers) {
        SerializedLayer sl;
        sl.id = l.id;
        sl.name = l.name;
        sl.visible = l.visible;
        sl.opacity = l.opacity;
        sl.blendMode = l.blendMode;
        sl.premulRgbaBottomUp.resize(bytes);
        glBindFramebuffer(GL_FRAMEBUFFER, l.fbo);
        glReadPixels(0, 0, m_canvasW, m_canvasH, GL_RGBA, GL_UNSIGNED_BYTE, sl.premulRgbaBottomUp.data());
        doc.layers.push_back(std::move(sl));
    }
    glBindFramebuffer(GL_FRAMEBUFFER, 0);
    return doc;
}

void ChromaEngine::onDrawFrame() {
    if (!m_glReady) return;
    flushCommands();

    if (m_compositeDirty) {
        compositeLayers();
    }

    if (m_layerThumbsDirty && !m_strokeActive) {
        refreshLayerThumbnails();
    }

    // Handle pending flattened RGBA export on GL thread
    {
        bool shouldExport = false;
        bool shouldCaptureDoc = false;
        {
            std::lock_guard<std::mutex> lock(m_exportMutex);
            shouldExport = m_exportPending;
            shouldCaptureDoc = m_docCapturePending;
        }
        if (shouldExport) {
            std::vector<uint8_t> rgba(static_cast<size_t>(m_canvasW) * static_cast<size_t>(m_canvasH) * 4);
            glBindFramebuffer(GL_FRAMEBUFFER, m_compFbo[m_finalCompIdx]);
            glPixelStorei(GL_PACK_ALIGNMENT, 1);
            glReadPixels(0, 0, m_canvasW, m_canvasH, GL_RGBA, GL_UNSIGNED_BYTE, rgba.data());
            glBindFramebuffer(GL_FRAMEBUFFER, 0);

            uint8_t bgR = static_cast<uint8_t>(std::clamp(m_bgColor.r * 255.0f, 0.0f, 255.0f));
            uint8_t bgG = static_cast<uint8_t>(std::clamp(m_bgColor.g * 255.0f, 0.0f, 255.0f));
            uint8_t bgB = static_cast<uint8_t>(std::clamp(m_bgColor.b * 255.0f, 0.0f, 255.0f));

            const size_t totalPx = static_cast<size_t>(m_canvasW) * static_cast<size_t>(m_canvasH);
            for (size_t i = 0; i < totalPx; ++i) {
                uint8_t* px = &rgba[i * 4];
                if (!m_bgTransparent) {
                    float a = px[3] / 255.0f;
                    px[0] = static_cast<uint8_t>(std::clamp(px[0] + bgR * (1.0f - a), 0.0f, 255.0f));
                    px[1] = static_cast<uint8_t>(std::clamp(px[1] + bgG * (1.0f - a), 0.0f, 255.0f));
                    px[2] = static_cast<uint8_t>(std::clamp(px[2] + bgB * (1.0f - a), 0.0f, 255.0f));
                    px[3] = 255;
                } else if (px[3] > 0 && px[3] < 255) {
                    float invA = 255.0f / px[3];
                    px[0] = static_cast<uint8_t>(std::clamp(px[0] * invA, 0.0f, 255.0f));
                    px[1] = static_cast<uint8_t>(std::clamp(px[1] * invA, 0.0f, 255.0f));
                    px[2] = static_cast<uint8_t>(std::clamp(px[2] * invA, 0.0f, 255.0f));
                }
            }

            std::lock_guard<std::mutex> lock(m_exportMutex);
            m_exportW = m_canvasW;
            m_exportH = m_canvasH;
            m_exportBuffer.swap(rgba);
            m_exportPending = false;
        }
        if (shouldCaptureDoc) {
            SerializedDocument doc = captureSerializedDocument();
            std::lock_guard<std::mutex> lock(m_exportMutex);
            m_capturedDoc = std::move(doc);
            m_docCapturePending = false;
            m_docCaptureReady = true;
        }
    }

    // Draw viewport
    glBindFramebuffer(GL_FRAMEBUFFER, 0);
    glViewport(0, 0, m_viewportW, m_viewportH);
    glDisable(GL_BLEND);
    glClearColor(0.078f, 0.078f, 0.086f, 1.0f);
    glClear(GL_COLOR_BUFFER_BIT);

    glUseProgram(m_progDisplay);
    glActiveTexture(GL_TEXTURE0);
    glBindTexture(GL_TEXTURE_2D, m_compTex[m_finalCompIdx]);
    glUniform1i(glGetUniformLocation(m_progDisplay, "uCanvasTex"), 0);
    glUniform2f(glGetUniformLocation(m_progDisplay, "uViewportSize"),
                static_cast<float>(m_viewportW), static_cast<float>(m_viewportH));
    glUniform2f(glGetUniformLocation(m_progDisplay, "uCanvasSize"),
                static_cast<float>(m_canvasW), static_cast<float>(m_canvasH));
    glUniform2f(glGetUniformLocation(m_progDisplay, "uPan"), m_panX, m_panY);
    glUniform1f(glGetUniformLocation(m_progDisplay, "uZoom"), m_zoom);
    glUniform1f(glGetUniformLocation(m_progDisplay, "uRotation"), m_rotation);
    glUniform1i(glGetUniformLocation(m_progDisplay, "uShowBgChecker"), m_bgTransparent ? 1 : 0);
    glUniform3f(glGetUniformLocation(m_progDisplay, "uBgColor"), m_bgColor.r, m_bgColor.g, m_bgColor.b);

    glBindVertexArray(m_quadVao);
    glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
    glBindVertexArray(0);

    renderCursorOverlay();
}

void ChromaEngine::compositeStrokeToLayer(Layer* layer, int mode, float opacity,
                                          float wetEdge, float impasto,
                                          int minX, int minY, int maxX, int maxY) {
    int x0 = std::clamp(minX, 0, m_canvasW - 1);
    int x1 = std::clamp(maxX, 0, m_canvasW - 1);
    int y0 = std::clamp(minY, 0, m_canvasH - 1);
    int y1 = std::clamp(maxY, 0, m_canvasH - 1);
    if (x1 < x0 || y1 < y0) return;

    int glY = m_canvasH - 1 - y1;
    int rw = x1 - x0 + 1;
    int rh = y1 - y0 + 1;

    glBindFramebuffer(GL_FRAMEBUFFER, layer->fbo);
    glViewport(0, 0, m_canvasW, m_canvasH);
    glDisable(GL_BLEND);
    glEnable(GL_SCISSOR_TEST);
    glScissor(x0, glY, rw, rh);

    glUseProgram(m_progStrokeComposite);
    glActiveTexture(GL_TEXTURE0);
    glBindTexture(GL_TEXTURE_2D, m_preStrokeTex);
    glUniform1i(glGetUniformLocation(m_progStrokeComposite, "uPreStrokeTex"), 0);
    glActiveTexture(GL_TEXTURE1);
    glBindTexture(GL_TEXTURE_2D, m_strokeTex);
    glUniform1i(glGetUniformLocation(m_progStrokeComposite, "uStrokeTex"), 1);
    glUniform2f(glGetUniformLocation(m_progStrokeComposite, "uCanvasSize"),
                static_cast<float>(m_canvasW), static_cast<float>(m_canvasH));
    glUniform1f(glGetUniformLocation(m_progStrokeComposite, "uOpacity"), std::clamp(opacity, 0.0f, 1.0f));
    glUniform1f(glGetUniformLocation(m_progStrokeComposite, "uWetEdge"), std::clamp(wetEdge, 0.0f, 1.0f));
    glUniform1f(glGetUniformLocation(m_progStrokeComposite, "uImpasto"), std::clamp(impasto, 0.0f, 1.0f));
    glUniform1i(glGetUniformLocation(m_progStrokeComposite, "uMode"), mode);

    glBindVertexArray(m_quadVao);
    glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
    glBindVertexArray(0);
    glDisable(GL_SCISSOR_TEST);
    glBindFramebuffer(GL_FRAMEBUFFER, 0);
}

void ChromaEngine::executeDrawStamps(const std::vector<StampPoint>& stamps, bool isEraser) {
    if (stamps.empty()) return;
    Layer* layer = findLayer(m_strokeLayerId);
    if (!layer || !layer->visible) return;

    const BrushParams& params = isEraser ? m_eraserParams : m_brushParams;
    GLuint tipTex = m_brushEngine.tipTexture(params.tipShape);
    GLuint grainTex = m_brushEngine.grainTexture(params.grainMode);
    bool useWetMix = (!isEraser && params.wetMixEnabled && params.wetMixStrength > 0.01f);
    int reliefPad = (!isEraser && (params.wetEdge > 0.01f || params.impasto > 0.01f)) ? 8 : 3;

    int batchMinX = m_canvasW;
    int batchMinY = m_canvasH;
    int batchMaxX = -1;
    int batchMaxY = -1;

    glBindFramebuffer(GL_FRAMEBUFFER, m_strokeFbo);
    glViewport(0, 0, m_canvasW, m_canvasH);
    glBindVertexArray(m_stampVao);

    int compositeMode = 0;

    if (isEraser) {
        compositeMode = 1;
        glEnable(GL_BLEND);
        glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        glUseProgram(m_progErase);
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, tipTex);
        glUniform1i(glGetUniformLocation(m_progErase, "uTipTex"), 0);
        glActiveTexture(GL_TEXTURE1);
        glBindTexture(GL_TEXTURE_2D, grainTex);
        glUniform1i(glGetUniformLocation(m_progErase, "uGrainTex"), 1);
        glUniform2f(glGetUniformLocation(m_progErase, "uCanvasSize"),
                    static_cast<float>(m_canvasW), static_cast<float>(m_canvasH));
        glUniform1f(glGetUniformLocation(m_progErase, "uHardness"), params.hardness);
        glUniform1f(glGetUniformLocation(m_progErase, "uGrainScale"), params.grainScale);
        glUniform1i(glGetUniformLocation(m_progErase, "uTipShape"), static_cast<int>(params.tipShape));

        GLint locCenter = glGetUniformLocation(m_progErase, "uCenter");
        GLint locSize = glGetUniformLocation(m_progErase, "uSize");
        GLint locAngle = glGetUniformLocation(m_progErase, "uAngle");
        GLint locRound = glGetUniformLocation(m_progErase, "uRoundness");
        GLint locAlpha = glGetUniformLocation(m_progErase, "uAlpha");
        GLint locGrainStr = glGetUniformLocation(m_progErase, "uGrainStrength");

        for (const auto& s : stamps) {
            glUniform2f(locCenter, s.x, s.y);
            glUniform1f(locSize, s.size);
            glUniform1f(locAngle, s.angle);
            glUniform1f(locRound, s.roundness);
            glUniform1f(locAlpha, s.alpha);
            glUniform1f(locGrainStr, std::clamp(params.grainStrength + s.grainBoost, 0.0f, 1.0f));
            glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);

            int pad = static_cast<int>(std::ceil(s.size * 0.78f)) + reliefPad;
            int minX = static_cast<int>(std::floor(s.x)) - pad;
            int minY = static_cast<int>(std::floor(s.y)) - pad;
            int maxX = static_cast<int>(std::ceil(s.x)) + pad;
            int maxY = static_cast<int>(std::ceil(s.y)) + pad;
            markDirtyTiles(minX, minY, maxX, maxY);
            batchMinX = std::min(batchMinX, minX);
            batchMinY = std::min(batchMinY, minY);
            batchMaxX = std::max(batchMaxX, maxX);
            batchMaxY = std::max(batchMaxY, maxY);
            m_dirtyMinX = std::min(m_dirtyMinX, minX);
            m_dirtyMinY = std::min(m_dirtyMinY, minY);
            m_dirtyMaxX = std::max(m_dirtyMaxX, maxX);
            m_dirtyMaxY = std::max(m_dirtyMaxY, maxY);
        }
    } else if (useWetMix) {
        compositeMode = 2;
        glDisable(GL_BLEND);
        glUseProgram(m_progWetMix);
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, tipTex);
        glUniform1i(glGetUniformLocation(m_progWetMix, "uTipTex"), 0);
        glActiveTexture(GL_TEXTURE1);
        glBindTexture(GL_TEXTURE_2D, m_snapshotTex);
        glUniform1i(glGetUniformLocation(m_progWetMix, "uLayerSnapshot"), 1);
        glActiveTexture(GL_TEXTURE2);
        glBindTexture(GL_TEXTURE_2D, grainTex);
        glUniform1i(glGetUniformLocation(m_progWetMix, "uGrainTex"), 2);

        glUniform2f(glGetUniformLocation(m_progWetMix, "uCanvasSize"),
                    static_cast<float>(m_canvasW), static_cast<float>(m_canvasH));
        float visc = std::clamp(params.wetViscosity, 0.0f, 1.0f);
        float diff = std::clamp(params.pigmentDiffusion, 0.0f, 1.0f);
        glUniform1f(glGetUniformLocation(m_progWetMix, "uHardness"), params.hardness);
        glUniform1f(glGetUniformLocation(m_progWetMix, "uWetMix"), params.wetMixStrength);
        glUniform1f(glGetUniformLocation(m_progWetMix, "uViscosity"), visc);
        glUniform1f(glGetUniformLocation(m_progWetMix, "uDiffusion"), diff);
        glUniform1f(glGetUniformLocation(m_progWetMix, "uGrainScale"), params.grainScale);
        glUniform1i(glGetUniformLocation(m_progWetMix, "uTipShape"), static_cast<int>(params.tipShape));

        GLint locColor = glGetUniformLocation(m_progWetMix, "uColorSrgb");
        GLint locCenter = glGetUniformLocation(m_progWetMix, "uCenter");
        GLint locSize = glGetUniformLocation(m_progWetMix, "uSize");
        GLint locAngle = glGetUniformLocation(m_progWetMix, "uAngle");
        GLint locRound = glGetUniformLocation(m_progWetMix, "uRoundness");
        GLint locAlpha = glGetUniformLocation(m_progWetMix, "uAlpha");
        GLint locGrainStr = glGetUniformLocation(m_progWetMix, "uGrainStrength");
        GLint locCarry = glGetUniformLocation(m_progWetMix, "uCarryOklab");
        GLint locCarryA = glGetUniformLocation(m_progWetMix, "uCarryAlpha");

        glUniform3f(locColor, m_brushColor.r, m_brushColor.g, m_brushColor.b);
        bool hasColorJitter = params.colorJitter > 0.005f;

        for (const auto& s : stamps) {
            // Throttle GPU readback to avoid pipeline stalls on tightly spaced touch stamps
            float distSinceSample = std::hypot(s.x - m_lastWetSampleX, s.y - m_lastWetSampleY);
            float sampleStride = std::max(3.0f, s.size * 0.14f);
            if (distSinceSample >= sampleStride) {
                m_lastWetSampleX = s.x;
                m_lastWetSampleY = s.y;
                int sampleX = std::clamp(static_cast<int>(std::lround(s.x)), 0, m_canvasW - 1);
                int sampleY = std::clamp(m_canvasH - 1 - static_cast<int>(std::lround(s.y)), 0, m_canvasH - 1);
                uint8_t px[4] = {0, 0, 0, 0};
                glReadPixels(sampleX, sampleY, 1, 1, GL_RGBA, GL_UNSIGNED_BYTE, px);
                if (px[3] > 2) {
                    float a = px[3] / 255.0f;
                    RGB sampled{
                        std::clamp((px[0] / 255.0f) / a, 0.0f, 1.0f),
                        std::clamp((px[1] / 255.0f) / a, 0.0f, 1.0f),
                        std::clamp((px[2] / 255.0f) / a, 0.0f, 1.0f)
                    };
                    OKLab lab = srgbToOklab(sampled);
                    float viscPickup = 0.65f + 0.55f * visc;
                    float pickup = std::clamp(params.wetMixStrength * 0.36f * viscPickup, 0.04f, 0.55f) * a;
                    m_carryOklab = mixOklab(m_carryOklab, lab, pickup);
                    m_carryAlpha = std::min(1.0f, m_carryAlpha + pickup * (0.68f + 0.28f * visc));
                } else {
                    float recharge = (1.0f - params.wetMixStrength) * (0.20f - 0.14f * visc);
                    m_carryOklab = mixOklab(m_carryOklab, m_brushOklab, std::max(0.0f, recharge));
                    float decay = std::clamp(0.90f + visc * 0.085f - diff * 0.025f, 0.86f, 0.99f);
                    m_carryAlpha *= decay;
                }
            }

            if (hasColorJitter) {
                float cs = std::cos(s.hueShift);
                float sn = std::sin(s.hueShift);
                OKLab jl{
                    std::clamp(m_brushOklab.L + s.lightShift, 0.02f, 0.98f),
                    m_brushOklab.a * cs - m_brushOklab.b * sn,
                    m_brushOklab.a * sn + m_brushOklab.b * cs
                };
                RGB jRgb = oklabToSrgb(jl, true);
                glUniform3f(locColor, jRgb.r, jRgb.g, jRgb.b);
            }

            glUniform3f(locCarry, m_carryOklab.L, m_carryOklab.a, m_carryOklab.b);
            glUniform1f(locCarryA, m_carryAlpha);
            glUniform2f(locCenter, s.x, s.y);
            glUniform1f(locSize, s.size);
            glUniform1f(locAngle, s.angle);
            glUniform1f(locRound, s.roundness);
            glUniform1f(locAlpha, s.alpha);
            glUniform1f(locGrainStr, std::clamp(params.grainStrength + s.grainBoost, 0.0f, 1.0f));
            glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);

            int pad = static_cast<int>(std::ceil(s.size * (0.78f + diff * 0.18f))) + reliefPad;
            int minX = std::clamp(static_cast<int>(std::floor(s.x)) - pad, 0, m_canvasW - 1);
            int maxX = std::clamp(static_cast<int>(std::ceil(s.x)) + pad, 0, m_canvasW - 1);
            int glMinY = std::clamp(m_canvasH - 1 - (static_cast<int>(std::ceil(s.y)) + pad), 0, m_canvasH - 1);
            int glMaxY = std::clamp(m_canvasH - 1 - (static_cast<int>(std::floor(s.y)) - pad), 0, m_canvasH - 1);
            int rw = maxX - minX + 1;
            int rh = glMaxY - glMinY + 1;
            if (rw > 0 && rh > 0) {
                glBindTexture(GL_TEXTURE_2D, m_snapshotTex);
                glCopyTexSubImage2D(GL_TEXTURE_2D, 0, minX, glMinY, minX, glMinY, rw, rh);
            }

            int rawMinX = static_cast<int>(std::floor(s.x)) - pad;
            int rawMinY = static_cast<int>(std::floor(s.y)) - pad;
            int rawMaxX = static_cast<int>(std::ceil(s.x)) + pad;
            int rawMaxY = static_cast<int>(std::ceil(s.y)) + pad;
            markDirtyTiles(rawMinX, rawMinY, rawMaxX, rawMaxY);
            batchMinX = std::min(batchMinX, rawMinX);
            batchMinY = std::min(batchMinY, rawMinY);
            batchMaxX = std::max(batchMaxX, rawMaxX);
            batchMaxY = std::max(batchMaxY, rawMaxY);
            m_dirtyMinX = std::min(m_dirtyMinX, rawMinX);
            m_dirtyMinY = std::min(m_dirtyMinY, rawMinY);
            m_dirtyMaxX = std::max(m_dirtyMaxX, rawMaxX);
            m_dirtyMaxY = std::max(m_dirtyMaxY, rawMaxY);
        }
    } else {
        compositeMode = 0;
        glEnable(GL_BLEND);
        glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        glUseProgram(m_progBrush);
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, tipTex);
        glUniform1i(glGetUniformLocation(m_progBrush, "uTipTex"), 0);
        glActiveTexture(GL_TEXTURE1);
        glBindTexture(GL_TEXTURE_2D, grainTex);
        glUniform1i(glGetUniformLocation(m_progBrush, "uGrainTex"), 1);

        glUniform2f(glGetUniformLocation(m_progBrush, "uCanvasSize"),
                    static_cast<float>(m_canvasW), static_cast<float>(m_canvasH));
        glUniform1f(glGetUniformLocation(m_progBrush, "uHardness"), params.hardness);
        glUniform1f(glGetUniformLocation(m_progBrush, "uGrainScale"), params.grainScale);
        glUniform1i(glGetUniformLocation(m_progBrush, "uTipShape"), static_cast<int>(params.tipShape));

        GLint locColor = glGetUniformLocation(m_progBrush, "uColorSrgb");
        GLint locCenter = glGetUniformLocation(m_progBrush, "uCenter");
        GLint locSize = glGetUniformLocation(m_progBrush, "uSize");
        GLint locAngle = glGetUniformLocation(m_progBrush, "uAngle");
        GLint locRound = glGetUniformLocation(m_progBrush, "uRoundness");
        GLint locAlpha = glGetUniformLocation(m_progBrush, "uAlpha");
        GLint locGrainStr = glGetUniformLocation(m_progBrush, "uGrainStrength");

        glUniform3f(locColor, m_brushColor.r, m_brushColor.g, m_brushColor.b);
        bool hasColorJitter = params.colorJitter > 0.005f;

        for (const auto& s : stamps) {
            if (hasColorJitter) {
                float cs = std::cos(s.hueShift);
                float sn = std::sin(s.hueShift);
                OKLab jl{
                    std::clamp(m_brushOklab.L + s.lightShift, 0.02f, 0.98f),
                    m_brushOklab.a * cs - m_brushOklab.b * sn,
                    m_brushOklab.a * sn + m_brushOklab.b * cs
                };
                RGB jRgb = oklabToSrgb(jl, true);
                glUniform3f(locColor, jRgb.r, jRgb.g, jRgb.b);
            }

            glUniform2f(locCenter, s.x, s.y);
            glUniform1f(locSize, s.size);
            glUniform1f(locAngle, s.angle);
            glUniform1f(locRound, s.roundness);
            glUniform1f(locAlpha, s.alpha);
            glUniform1f(locGrainStr, std::clamp(params.grainStrength + s.grainBoost, 0.0f, 1.0f));
            glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);

            int pad = static_cast<int>(std::ceil(s.size * 0.78f)) + reliefPad;
            int minX = static_cast<int>(std::floor(s.x)) - pad;
            int minY = static_cast<int>(std::floor(s.y)) - pad;
            int maxX = static_cast<int>(std::ceil(s.x)) + pad;
            int maxY = static_cast<int>(std::ceil(s.y)) + pad;
            markDirtyTiles(minX, minY, maxX, maxY);
            batchMinX = std::min(batchMinX, minX);
            batchMinY = std::min(batchMinY, minY);
            batchMaxX = std::max(batchMaxX, maxX);
            batchMaxY = std::max(batchMaxY, maxY);
            m_dirtyMinX = std::min(m_dirtyMinX, minX);
            m_dirtyMinY = std::min(m_dirtyMinY, minY);
            m_dirtyMaxX = std::max(m_dirtyMaxX, maxX);
            m_dirtyMaxY = std::max(m_dirtyMaxY, maxY);
        }
    }

    glDisable(GL_BLEND);
    glBindVertexArray(0);
    glBindFramebuffer(GL_FRAMEBUFFER, 0);

    compositeStrokeToLayer(
        layer, compositeMode, params.opacity,
        isEraser ? 0.0f : params.wetEdge,
        isEraser ? 0.0f : params.impasto,
        batchMinX, batchMinY, batchMaxX, batchMaxY
    );
    m_compositeDirty = true;
}

// Sparse 128x128 tile-diff capture: only reads tiles touched by the stroke!
void ChromaEngine::finalizeStrokeUndo() {
    Layer* layer = findLayer(m_strokeLayerId);
    if (!layer || m_dirtyTileFlags.empty()) return;

    UndoEntry entry;
    entry.kind = UndoEntry::Kind::Tiles;
    entry.layerId = layer->id;

    glPixelStorei(GL_PACK_ALIGNMENT, 1);

    for (int ty = 0; ty < m_tileRows; ++ty) {
        for (int tx = 0; tx < m_tileCols; ++tx) {
            size_t idx = static_cast<size_t>(ty) * static_cast<size_t>(m_tileCols) + static_cast<size_t>(tx);
            if (!m_dirtyTileFlags[idx]) continue;

            int x0 = tx * kTileSize;
            int y0 = ty * kTileSize;
            int x1 = std::min(x0 + kTileSize, m_canvasW);
            int y1 = std::min(y0 + kTileSize, m_canvasH);
            int tw = x1 - x0;
            int th = y1 - y0;
            int glY = m_canvasH - y1;
            size_t bytes = static_cast<size_t>(tw) * static_cast<size_t>(th) * 4;

            TileDiff td;
            td.x = x0;
            td.y = glY;
            td.w = tw;
            td.h = th;
            td.beforePixels.resize(bytes);
            td.afterPixels.resize(bytes);

            glBindFramebuffer(GL_FRAMEBUFFER, m_preStrokeFbo);
            glReadPixels(x0, glY, tw, th, GL_RGBA, GL_UNSIGNED_BYTE, td.beforePixels.data());
            glBindFramebuffer(GL_FRAMEBUFFER, layer->fbo);
            glReadPixels(x0, glY, tw, th, GL_RGBA, GL_UNSIGNED_BYTE, td.afterPixels.data());

            // Skip unchanged tiles cleanly
            if (std::memcmp(td.beforePixels.data(), td.afterPixels.data(), bytes) != 0) {
                entry.tiles.push_back(std::move(td));
            }
        }
    }
    glBindFramebuffer(GL_FRAMEBUFFER, 0);
    std::fill(m_dirtyTileFlags.begin(), m_dirtyTileFlags.end(), 0);

    if (!entry.tiles.empty()) {
        m_layerThumbsDirty = true;
        pushUndoEntry(std::move(entry));
    }
}

size_t ChromaEngine::computeEntryBytes(const UndoEntry& entry) const {
    size_t total = 0;
    for (const auto& t : entry.tiles) {
        total += t.beforePixels.size() + t.afterPixels.size();
    }
    for (const auto& s : entry.docBefore) total += s.fullPixels.size();
    for (const auto& s : entry.docAfter) total += s.fullPixels.size();
    return total;
}

void ChromaEngine::pushUndoEntry(UndoEntry&& entry) {
    entry.byteCost = computeEntryBytes(entry);
    m_undoBytesUsed += entry.byteCost;
    m_undoStack.push_back(std::move(entry));

    while (m_undoStack.size() > kMaxUndoSteps ||
           (m_undoBytesUsed > kMaxUndoBytes && m_undoStack.size() > 1)) {
        m_undoBytesUsed -= m_undoStack.front().byteCost;
        m_undoStack.pop_front();
    }
    m_redoStack.clear();
    publishStateSnapshot();
}

void ChromaEngine::applyTileDiffs(Layer* layer, const std::vector<TileDiff>& tiles, bool useAfter) {
    if (!layer) return;
    glBindTexture(GL_TEXTURE_2D, layer->tex);
    glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
    for (const auto& td : tiles) {
        const uint8_t* ptr = useAfter ? td.afterPixels.data() : td.beforePixels.data();
        glTexSubImage2D(GL_TEXTURE_2D, 0, td.x, td.y, td.w, td.h,
                        GL_RGBA, GL_UNSIGNED_BYTE, ptr);
    }
    glBindTexture(GL_TEXTURE_2D, 0);
    m_compositeDirty = true;
    m_layerThumbsDirty = true;
}

void ChromaEngine::applyLayerOrder(const std::vector<int>& order) {
    std::vector<Layer> reordered;
    reordered.reserve(m_layers.size());
    for (int id : order) {
        Layer* found = findLayer(id);
        if (found) reordered.push_back(*found);
    }
    if (reordered.size() == m_layers.size()) {
        m_layers = std::move(reordered);
        m_compositeDirty = true;
    }
}

std::vector<ChromaEngine::LayerSnap> ChromaEngine::captureDocSnapshot() {
    std::vector<LayerSnap> snaps;
    snaps.reserve(m_layers.size());
    size_t bytes = static_cast<size_t>(m_canvasW) * static_cast<size_t>(m_canvasH) * 4;
    glPixelStorei(GL_PACK_ALIGNMENT, 1);
    for (const auto& l : m_layers) {
        LayerSnap s;
        s.id = l.id;
        s.name = l.name;
        s.visible = l.visible;
        s.opacity = l.opacity;
        s.blendMode = l.blendMode;
        s.fullPixels.resize(bytes);
        glBindFramebuffer(GL_FRAMEBUFFER, l.fbo);
        glReadPixels(0, 0, m_canvasW, m_canvasH, GL_RGBA, GL_UNSIGNED_BYTE, s.fullPixels.data());
        snaps.push_back(std::move(s));
    }
    glBindFramebuffer(GL_FRAMEBUFFER, 0);
    return snaps;
}

void ChromaEngine::beginStructuralUndo(UndoEntry& entry) {
    entry.kind = UndoEntry::Kind::Structural;
    entry.docBefore = captureDocSnapshot();
    entry.activeBefore = m_activeLayerId;
}

void ChromaEngine::finishStructuralUndo(UndoEntry&& entry) {
    entry.docAfter = captureDocSnapshot();
    entry.activeAfter = m_activeLayerId;
    pushUndoEntry(std::move(entry));
}

void ChromaEngine::applyLayerSnapList(const std::vector<LayerSnap>& snaps, int activeId) {
    for (auto& l : m_layers) {
        destroyTextureAndFbo(l.tex, l.fbo);
    }
    m_layers.clear();
    glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
    for (const auto& s : snaps) {
        Layer l;
        l.id = s.id;
        l.name = s.name;
        l.visible = s.visible;
        l.opacity = s.opacity;
        l.blendMode = s.blendMode;
        createTextureAndFbo(m_canvasW, m_canvasH, l.tex, l.fbo);
        glBindTexture(GL_TEXTURE_2D, l.tex);
        glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, m_canvasW, m_canvasH,
                        GL_RGBA, GL_UNSIGNED_BYTE, s.fullPixels.data());
        glBindTexture(GL_TEXTURE_2D, 0);
        m_layers.push_back(l);
        if (l.id >= m_nextLayerId) m_nextLayerId = l.id + 1;
    }
    m_activeLayerId = activeId;
    if (!findLayer(m_activeLayerId) && !m_layers.empty()) {
        m_activeLayerId = m_layers.back().id;
    }
    m_compositeDirty = true;
    m_layerThumbsDirty = true;
    publishStateSnapshot();
}

void ChromaEngine::handleStrokeDown(float sx, float sy, float pressure,
                                    float tilt, float orientation, int64_t timeMs) {
    m_cursorScreenX = sx;
    m_cursorScreenY = sy;
    m_cursorVisible = true;

    if (m_tool == ToolType::Eyedropper) {
        pickColorAt(sx, sy);
        return;
    }
    if (m_tool == ToolType::Pan) {
        m_lastPanX = sx;
        m_lastPanY = sy;
        return;
    }

    Layer* layer = findLayer(m_activeLayerId);
    if (!layer || !layer->visible) return;

    float cx = 0.0f, cy = 0.0f;
    screenToCanvas(sx, sy, cx, cy);

    copyTextureToFbo(layer->tex, m_preStrokeFbo);

    m_strokeIsEraser = (m_tool == ToolType::Eraser);
    m_strokeLayerId = layer->id;
    m_strokeActive = true;

    const BrushParams& rawParams = m_strokeIsEraser ? m_eraserParams : m_brushParams;
    BrushParams params = effectiveBrushParams(rawParams);
    if (!m_strokeIsEraser && params.wetMixEnabled && params.wetMixStrength > 0.01f) {
        copyTextureToFbo(layer->tex, m_snapshotFbo);
        copyTextureToFbo(layer->tex, m_strokeFbo);
        m_carryOklab = m_brushOklab;
        m_carryAlpha = 0.0f;
        m_lastWetSampleX = -10000.0f;
        m_lastWetSampleY = -10000.0f;
    } else {
        clearFbo(m_strokeFbo, 0.0f, 0.0f, 0.0f, 0.0f);
    }

    std::fill(m_dirtyTileFlags.begin(), m_dirtyTileFlags.end(), 0);
    m_dirtyMinX = m_canvasW;
    m_dirtyMinY = m_canvasH;
    m_dirtyMaxX = -1;
    m_dirtyMaxY = -1;

    m_brushEngine.beginStroke(cx, cy, pressure, tilt, orientation, timeMs, m_zoom, params);
}

void ChromaEngine::handleStrokeMove(float sx, float sy, float pressure,
                                    float tilt, float orientation, int64_t timeMs) {
    m_cursorScreenX = sx;
    m_cursorScreenY = sy;

    if (m_tool == ToolType::Eyedropper) {
        pickColorAt(sx, sy);
        return;
    }
    if (m_tool == ToolType::Pan) {
        m_panX += (sx - m_lastPanX);
        m_panY += (sy - m_lastPanY);
        m_lastPanX = sx;
        m_lastPanY = sy;
        publishStateSnapshot();
        return;
    }

    if (!m_strokeActive) return;

    float cx = 0.0f, cy = 0.0f;
    screenToCanvas(sx, sy, cx, cy);
    const BrushParams& rawParams = m_strokeIsEraser ? m_eraserParams : m_brushParams;
    BrushParams params = effectiveBrushParams(rawParams);
    auto stamps = m_brushEngine.moveStroke(cx, cy, pressure, tilt, orientation, timeMs, m_zoom, params);
    executeDrawStamps(stamps, m_strokeIsEraser);
}

void ChromaEngine::handleStrokeUp(float sx, float sy) {
    m_cursorScreenX = sx;
    m_cursorScreenY = sy;
    m_cursorVisible = false;

    if (m_tool == ToolType::Eyedropper) {
        std::lock_guard<std::mutex> lock(m_pickMutex);
        m_loupeActive = false;
        bumpVersion();
        return;
    }

    if (!m_strokeActive) return;
    const BrushParams& rawParams = m_strokeIsEraser ? m_eraserParams : m_brushParams;
    BrushParams params = effectiveBrushParams(rawParams);
    auto stamps = m_brushEngine.endStroke(m_zoom, params);
    executeDrawStamps(stamps, m_strokeIsEraser);
    m_strokeActive = false;
    finalizeStrokeUndo();
}

void ChromaEngine::handleStrokeCancel() {
    m_cursorVisible = false;
    m_tempEyedropperActive = false;
    {
        std::lock_guard<std::mutex> lock(m_pickMutex);
        if (m_loupeActive) {
            m_loupeActive = false;
            bumpVersion();
        }
    }
    if (!m_strokeActive) return;
    Layer* layer = findLayer(m_strokeLayerId);
    if (layer) {
        copyTextureToFbo(m_preStrokeTex, layer->fbo);
        m_compositeDirty = true;
    }
    std::fill(m_dirtyTileFlags.begin(), m_dirtyTileFlags.end(), 0);
    m_strokeActive = false;
}

// Single glReadPixels block instead of 121 GPU stalls!
void ChromaEngine::pickColorAt(float screenX, float screenY) {
    if (m_compositeDirty) compositeLayers();
    float cx = 0.0f, cy = 0.0f;
    screenToCanvas(screenX, screenY, cx, cy);

    int centerX = static_cast<int>(std::floor(cx));
    int centerY = static_cast<int>(std::floor(cy));
    constexpr int half = kLoupeSize / 2;

    std::vector<uint32_t> grid(kLoupeSize * kLoupeSize, 0xFF141416u);
    int rx0 = std::max(0, centerX - half);
    int ry0 = std::max(0, centerY - half);
    int rx1 = std::min(m_canvasW - 1, centerX + half);
    int ry1 = std::min(m_canvasH - 1, centerY + half);

    RGB centerSrgb = m_bgColor;
    bool centerInside = (centerX >= 0 && centerX < m_canvasW && centerY >= 0 && centerY < m_canvasH);

    if (rx1 >= rx0 && ry1 >= ry0) {
        int rw = rx1 - rx0 + 1;
        int rh = ry1 - ry0 + 1;
        int glY0 = m_canvasH - 1 - ry1;
        std::vector<uint8_t> block(static_cast<size_t>(rw) * static_cast<size_t>(rh) * 4);

        glBindFramebuffer(GL_FRAMEBUFFER, m_compFbo[m_finalCompIdx]);
        glPixelStorei(GL_PACK_ALIGNMENT, 1);
        glReadPixels(rx0, glY0, rw, rh, GL_RGBA, GL_UNSIGNED_BYTE, block.data());
        glBindFramebuffer(GL_FRAMEBUFFER, 0);

        for (int dy = -half; dy <= half; ++dy) {
            int py = centerY + dy;
            if (py < ry0 || py > ry1) continue;
            int glRow = ry1 - py;
            for (int dx = -half; dx <= half; ++dx) {
                int px = centerX + dx;
                if (px < rx0 || px > rx1) continue;
                int col = px - rx0;
                const uint8_t* p = block.data() + (static_cast<size_t>(glRow) * static_cast<size_t>(rw) + static_cast<size_t>(col)) * 4;
                float a = p[3] / 255.0f;
                float r, g, b;
                if (m_bgTransparent) {
                    bool checker = (((px / 16) + (py / 16)) % 2) == 0;
                    float bg = checker ? 0.76f : 0.88f;
                    r = std::clamp(p[0] / 255.0f + bg * (1.0f - a), 0.0f, 1.0f);
                    g = std::clamp(p[1] / 255.0f + bg * (1.0f - a), 0.0f, 1.0f);
                    b = std::clamp(p[2] / 255.0f + bg * (1.0f - a), 0.0f, 1.0f);
                } else {
                    r = std::clamp(p[0] / 255.0f + m_bgColor.r * (1.0f - a), 0.0f, 1.0f);
                    g = std::clamp(p[1] / 255.0f + m_bgColor.g * (1.0f - a), 0.0f, 1.0f);
                    b = std::clamp(p[2] / 255.0f + m_bgColor.b * (1.0f - a), 0.0f, 1.0f);
                }
                int idx = (dy + half) * kLoupeSize + (dx + half);
                grid[idx] = srgbToArgb8888({r, g, b}, 1.0f);
                if (dx == 0 && dy == 0) {
                    if (m_bgTransparent) {
                        centerSrgb = (a > 0.004f)
                            ? RGB{std::clamp((p[0] / 255.0f) / a, 0.0f, 1.0f),
                                  std::clamp((p[1] / 255.0f) / a, 0.0f, 1.0f),
                                  std::clamp((p[2] / 255.0f) / a, 0.0f, 1.0f)}
                            : RGB{1.0f, 1.0f, 1.0f};
                    } else {
                        centerSrgb = {r, g, b};
                    }
                }
            }
        }
    }

    if (centerInside) {
        m_brushColor = centerSrgb;
        m_brushOklab = srgbToOklab(centerSrgb);
    }

    std::lock_guard<std::mutex> lock(m_pickMutex);
    m_loupeActive = true;
    m_loupeScreenX = screenX;
    m_loupeScreenY = screenY;
    m_loupePixels = std::move(grid);
    if (centerInside) {
        m_loupeCenterArgb = srgbToArgb8888(centerSrgb, 1.0f);
        m_pickedSrgb = centerSrgb;
        m_pickedLab = m_brushOklab;
        m_pickedLch = oklabToOklch(m_brushOklab);
        m_hasPickedColor = true;
    }
    bumpVersion();
}

void ChromaEngine::refreshLayerThumbnails() {
    if (!m_thumbFbo || m_layers.empty()) {
        m_layerThumbsDirty = false;
        return;
    }
    constexpr int kS = kLayerThumbSize;
    std::vector<uint8_t> rgba(static_cast<size_t>(kS) * static_cast<size_t>(kS) * 4);
    std::unordered_map<int, std::vector<uint32_t>> nextThumbs;
    nextThumbs.reserve(m_layers.size());

    glBindFramebuffer(GL_FRAMEBUFFER, m_thumbFbo);
    glViewport(0, 0, kS, kS);
    glDisable(GL_BLEND);
    glUseProgram(m_progCopy);
    glUniform1i(glGetUniformLocation(m_progCopy, "uTex"), 0);
    glActiveTexture(GL_TEXTURE0);
    glBindVertexArray(m_quadVao);
    glPixelStorei(GL_PACK_ALIGNMENT, 1);

    for (const auto& layer : m_layers) {
        glClearColor(0.0f, 0.0f, 0.0f, 0.0f);
        glClear(GL_COLOR_BUFFER_BIT);
        glBindTexture(GL_TEXTURE_2D, layer.tex);
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
        glReadPixels(0, 0, kS, kS, GL_RGBA, GL_UNSIGNED_BYTE, rgba.data());

        std::vector<uint32_t> argb(static_cast<size_t>(kS) * static_cast<size_t>(kS));
        for (int y = 0; y < kS; ++y) {
            int srcY = kS - 1 - y; // flip GL bottom-left to Android top-left
            for (int x = 0; x < kS; ++x) {
                const uint8_t* p = rgba.data() + (static_cast<size_t>(srcY) * kS + x) * 4;
                uint32_t a = p[3];
                uint32_t r = 0, g = 0, b = 0;
                if (a > 0) {
                    r = std::min(255u, (static_cast<uint32_t>(p[0]) * 255u + a / 2) / a);
                    g = std::min(255u, (static_cast<uint32_t>(p[1]) * 255u + a / 2) / a);
                    b = std::min(255u, (static_cast<uint32_t>(p[2]) * 255u + a / 2) / a);
                }
                argb[static_cast<size_t>(y) * kS + x] = (a << 24) | (r << 16) | (g << 8) | b;
            }
        }
        nextThumbs.emplace(layer.id, std::move(argb));
    }

    glBindVertexArray(0);
    glBindTexture(GL_TEXTURE_2D, 0);
    glBindFramebuffer(GL_FRAMEBUFFER, 0);

    {
        std::lock_guard<std::mutex> lock(m_thumbMutex);
        m_layerThumbs = std::move(nextThumbs);
        m_layerThumbsVersion++;
    }
    m_layerThumbsDirty = false;
    bumpVersion();
}

uint64_t ChromaEngine::layerThumbVersion() const {
    std::lock_guard<std::mutex> lock(m_thumbMutex);
    return m_layerThumbsVersion;
}

bool ChromaEngine::getLayerThumb(int layerId, std::vector<uint32_t>& outArgb) const {
    std::lock_guard<std::mutex> lock(m_thumbMutex);
    auto it = m_layerThumbs.find(layerId);
    if (it == m_layerThumbs.end() || it->second.empty()) return false;
    outArgb = it->second;
    return true;
}

void ChromaEngine::publishStateSnapshot() {
    EngineStateSnapshot s;
    s.canvasWidth = m_canvasW;
    s.canvasHeight = m_canvasH;
    s.activeLayerId = m_activeLayerId;
    s.canUndo = !m_undoStack.empty();
    s.canRedo = !m_redoStack.empty();
    s.zoom = m_zoom;
    s.panX = m_panX;
    s.panY = m_panY;
    s.rotation = m_rotation;
    s.bgTransparent = m_bgTransparent;
    s.bgColorArgb = srgbToArgb8888(m_bgColor, 1.0f);
    s.layers.reserve(m_layers.size());
    for (const auto& l : m_layers) {
        s.layers.push_back({l.id, l.name, l.visible, l.opacity, l.blendMode});
    }

    std::lock_guard<std::mutex> lock(m_stateMutex);
    m_snapshot = std::move(s);
    m_stateVersion++;
}

void ChromaEngine::bumpVersion() {
    std::lock_guard<std::mutex> lock(m_stateMutex);
    m_stateVersion++;
}

EngineStateSnapshot ChromaEngine::getStateSnapshot() const {
    std::lock_guard<std::mutex> lock(m_stateMutex);
    return m_snapshot;
}

uint64_t ChromaEngine::stateVersion() const {
    std::lock_guard<std::mutex> lock(m_stateMutex);
    return m_stateVersion;
}

bool ChromaEngine::consumePickedColor(RGB& outSrgb, OKLab& outLab, OKLCH& outLch) {
    std::lock_guard<std::mutex> lock(m_pickMutex);
    if (!m_hasPickedColor) return false;
    outSrgb = m_pickedSrgb;
    outLab = m_pickedLab;
    outLch = m_pickedLch;
    m_hasPickedColor = false;
    return true;
}

bool ChromaEngine::getLoupeSnapshot(bool& outActive, float& outX, float& outY,
                                    uint32_t& outCenterArgb, std::vector<uint32_t>& outPixels) {
    std::lock_guard<std::mutex> lock(m_pickMutex);
    outActive = m_loupeActive;
    outX = m_loupeScreenX;
    outY = m_loupeScreenY;
    outCenterArgb = m_loupeCenterArgb;
    outPixels = m_loupePixels;
    return m_loupeActive && (m_loupePixels.size() == kLoupeSize * kLoupeSize);
}

bool ChromaEngine::exportCanvasRgba(int& outW, int& outH, std::vector<uint8_t>& outRgba) {
    std::lock_guard<std::mutex> lock(m_exportMutex);
    if (m_exportBuffer.empty()) {
        m_exportPending = true;
        return false;
    }
    outW = m_exportW;
    outH = m_exportH;
    outRgba.swap(m_exportBuffer);
    return true;
}

bool ChromaEngine::requestDocumentCapture(SerializedDocument& outDoc) {
    std::lock_guard<std::mutex> lock(m_exportMutex);
    if (m_docCaptureReady) {
        outDoc = std::move(m_capturedDoc);
        m_docCaptureReady = false;
        return true;
    }
    m_docCapturePending = true;
    return false;
}

// ---------- Thread-safe Public Command Wrappers ----------

void ChromaEngine::newCanvas(int width, int height) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, width, height]() {
        createCanvasInternal(width, height);
    });
}

void ChromaEngine::loadCanvasFromRgba(int width, int height, bool bgTransparent,
                                      std::vector<uint8_t> rgba) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, width, height, bgTransparent, data = std::move(rgba)]() mutable {
        m_bgTransparent = bgTransparent;
        createCanvasInternal(width, height);
        if (!m_layers.empty() && data.size() == static_cast<size_t>(width) * static_cast<size_t>(height) * 4) {
            const size_t rowBytes = static_cast<size_t>(width) * 4;
            std::vector<uint8_t> flipped(data.size());
            for (int y = 0; y < height; ++y) {
                const uint8_t* srcRow = data.data() + static_cast<size_t>(height - 1 - y) * rowBytes;
                uint8_t* dstRow = flipped.data() + static_cast<size_t>(y) * rowBytes;
                for (int x = 0; x < width; ++x) {
                    const uint8_t* s = srcRow + x * 4;
                    uint8_t* d = dstRow + x * 4;
                    float a = s[3] / 255.0f;
                    d[0] = static_cast<uint8_t>(std::clamp(s[0] * a, 0.0f, 255.0f));
                    d[1] = static_cast<uint8_t>(std::clamp(s[1] * a, 0.0f, 255.0f));
                    d[2] = static_cast<uint8_t>(std::clamp(s[2] * a, 0.0f, 255.0f));
                    d[3] = s[3];
                }
            }
            glBindTexture(GL_TEXTURE_2D, m_layers[0].tex);
            glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
            glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, m_canvasW, m_canvasH,
                            GL_RGBA, GL_UNSIGNED_BYTE, flipped.data());
            glBindTexture(GL_TEXTURE_2D, 0);
            m_compositeDirty = true;
            m_layerThumbsDirty = true;
            publishStateSnapshot();
        }
    });
}

void ChromaEngine::loadProjectDocument(SerializedDocument doc) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, doc = std::move(doc)]() mutable {
        if (doc.width <= 0 || doc.height <= 0 || doc.layers.empty()) return;
        destroyCanvasInternal();
        m_canvasW = std::clamp(doc.width, 128, std::min(m_maxTexSize, 4096));
        m_canvasH = std::clamp(doc.height, 128, std::min(m_maxTexSize, 4096));
        m_bgTransparent = doc.bgTransparent;
        m_bgColor = {doc.bgR / 255.0f, doc.bgG / 255.0f, doc.bgB / 255.0f};

        m_tileCols = (m_canvasW + kTileSize - 1) / kTileSize;
        m_tileRows = (m_canvasH + kTileSize - 1) / kTileSize;
        m_dirtyTileFlags.assign(static_cast<size_t>(m_tileCols) * static_cast<size_t>(m_tileRows), 0);

        createTextureAndFbo(m_canvasW, m_canvasH, m_compTex[0], m_compFbo[0]);
        createTextureAndFbo(m_canvasW, m_canvasH, m_compTex[1], m_compFbo[1]);
        createTextureAndFbo(m_canvasW, m_canvasH, m_snapshotTex, m_snapshotFbo);
        createTextureAndFbo(m_canvasW, m_canvasH, m_preStrokeTex, m_preStrokeFbo);
        createTextureAndFbo(m_canvasW, m_canvasH, m_strokeTex, m_strokeFbo);

        m_nextLayerId = 1;
        const size_t expectedBytes = static_cast<size_t>(m_canvasW) * static_cast<size_t>(m_canvasH) * 4;
        glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
        for (const auto& sl : doc.layers) {
            Layer l;
            l.id = sl.id;
            l.name = sl.name;
            l.visible = sl.visible;
            l.opacity = sl.opacity;
            l.blendMode = sl.blendMode;
            createTextureAndFbo(m_canvasW, m_canvasH, l.tex, l.fbo);
            if (sl.premulRgbaBottomUp.size() == expectedBytes) {
                glBindTexture(GL_TEXTURE_2D, l.tex);
                glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, m_canvasW, m_canvasH,
                                GL_RGBA, GL_UNSIGNED_BYTE, sl.premulRgbaBottomUp.data());
                glBindTexture(GL_TEXTURE_2D, 0);
            }
            m_layers.push_back(l);
            if (l.id >= m_nextLayerId) m_nextLayerId = l.id + 1;
        }
        m_activeLayerId = findLayer(doc.activeLayerId) ? doc.activeLayerId : m_layers.back().id;
        m_compositeDirty = true;
        m_layerThumbsDirty = true;
        m_needsInitialFit = true;
        fitToView();
        publishStateSnapshot();
    });
}

void ChromaEngine::setTool(ToolType tool) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, tool]() {
        if (m_strokeActive) handleStrokeCancel();
        m_tool = tool;
    });
}

void ChromaEngine::setBrushColorSrgb(float r, float g, float b) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, r, g, b]() {
        m_brushColor = {std::clamp(r, 0.0f, 1.0f),
                        std::clamp(g, 0.0f, 1.0f),
                        std::clamp(b, 0.0f, 1.0f)};
        m_brushOklab = srgbToOklab(m_brushColor);
    });
}

void ChromaEngine::setBrushParams(const BrushParams& params) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, params]() {
        m_brushParams = params;
    });
}

void ChromaEngine::setEraserParams(const BrushParams& params) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, params]() {
        m_eraserParams = params;
    });
}

void ChromaEngine::setBackground(bool transparent, float r, float g, float b) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, transparent, r, g, b]() {
        m_bgTransparent = transparent;
        m_bgColor = {std::clamp(r, 0.0f, 1.0f),
                     std::clamp(g, 0.0f, 1.0f),
                     std::clamp(b, 0.0f, 1.0f)};
        publishStateSnapshot();
    });
}

void ChromaEngine::pointerDown(float screenX, float screenY, float pressure,
                               float tilt, float orientation, int64_t timeMs) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, screenX, screenY, pressure, tilt, orientation, timeMs]() {
        handleStrokeDown(screenX, screenY, pressure, tilt, orientation, timeMs);
    });
}

void ChromaEngine::pointerMove(float screenX, float screenY, float pressure,
                               float tilt, float orientation, int64_t timeMs) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, screenX, screenY, pressure, tilt, orientation, timeMs]() {
        handleStrokeMove(screenX, screenY, pressure, tilt, orientation, timeMs);
    });
}

void ChromaEngine::pointerUp(float screenX, float screenY) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, screenX, screenY]() {
        handleStrokeUp(screenX, screenY);
    });
}

void ChromaEngine::pointerCancel() {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this]() {
        handleStrokeCancel();
    });
}

void ChromaEngine::beginTempEyedropper(float screenX, float screenY) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, screenX, screenY]() {
        if (m_strokeActive) {
            Layer* layer = findLayer(m_strokeLayerId);
            if (layer) {
                copyTextureToFbo(m_preStrokeTex, layer->fbo);
                m_compositeDirty = true;
            }
            std::fill(m_dirtyTileFlags.begin(), m_dirtyTileFlags.end(), 0);
            m_strokeActive = false;
        }
        m_cursorVisible = false;
        m_tempEyedropperActive = true;
        pickColorAt(screenX, screenY);
    });
}

void ChromaEngine::moveTempEyedropper(float screenX, float screenY) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, screenX, screenY]() {
        if (!m_tempEyedropperActive) return;
        pickColorAt(screenX, screenY);
    });
}

void ChromaEngine::endTempEyedropper() {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this]() {
        m_tempEyedropperActive = false;
        std::lock_guard<std::mutex> pickLock(m_pickMutex);
        m_loupeActive = false;
        bumpVersion();
    });
}

void ChromaEngine::panBy(float dx, float dy) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, dx, dy]() {
        m_panX += dx;
        m_panY += dy;
        publishStateSnapshot();
    });
}

void ChromaEngine::zoomAt(float scaleFactor, float pivotScreenX, float pivotScreenY) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, scaleFactor, pivotScreenX, pivotScreenY]() {
        float newZoom = std::clamp(m_zoom * scaleFactor, 0.15f, 12.0f);
        float actualFactor = newZoom / m_zoom;
        float vx = static_cast<float>(m_viewportW) * 0.5f;
        float vy = static_cast<float>(m_viewportH) * 0.5f;
        m_panX = (pivotScreenX - vx) - ((pivotScreenX - vx) - m_panX) * actualFactor;
        m_panY = (pivotScreenY - vy) - ((pivotScreenY - vy) - m_panY) * actualFactor;
        m_zoom = newZoom;
        publishStateSnapshot();
    });
}

void ChromaEngine::rotateBy(float deltaRad, float pivotScreenX, float pivotScreenY) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, deltaRad, pivotScreenX, pivotScreenY]() {
        constexpr float kPi = 3.14159265358979323846f;
        float vx = static_cast<float>(m_viewportW) * 0.5f;
        float vy = static_cast<float>(m_viewportH) * 0.5f;
        float rx = (pivotScreenX - vx) - m_panX;
        float ry = (pivotScreenY - vy) - m_panY;
        float cs = std::cos(deltaRad);
        float sn = std::sin(deltaRad);
        float rotX = rx * cs - ry * sn;
        float rotY = rx * sn + ry * cs;
        m_panX = (pivotScreenX - vx) - rotX;
        m_panY = (pivotScreenY - vy) - rotY;
        float next = std::fmod(m_rotation + deltaRad, 2.0f * kPi);
        if (next > kPi) next -= 2.0f * kPi;
        if (next < -kPi) next += 2.0f * kPi;
        m_rotation = next;
        publishStateSnapshot();
    });
}

void ChromaEngine::setRotation(float angleRad) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, angleRad]() {
        constexpr float kPi = 3.14159265358979323846f;
        float next = std::fmod(angleRad, 2.0f * kPi);
        if (next > kPi) next -= 2.0f * kPi;
        if (next < -kPi) next += 2.0f * kPi;
        m_rotation = next;
        publishStateSnapshot();
    });
}

void ChromaEngine::resetRotation() {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this]() {
        float cs = std::cos(-m_rotation);
        float sn = std::sin(-m_rotation);
        float px = m_panX * cs - m_panY * sn;
        float py = m_panX * sn + m_panY * cs;
        m_panX = px;
        m_panY = py;
        m_rotation = 0.0f;
        publishStateSnapshot();
    });
}

void ChromaEngine::fitToView() {
    float padW = std::max(64.0f, static_cast<float>(m_viewportW) - 48.0f);
    float padH = std::max(64.0f, static_cast<float>(m_viewportH) - 180.0f);
    float zx = padW / static_cast<float>(m_canvasW);
    float zy = padH / static_cast<float>(m_canvasH);
    m_zoom = std::clamp(std::min(zx, zy), 0.15f, 4.0f);
    m_panX = 0.0f;
    m_panY = 0.0f;
    m_rotation = 0.0f;
    publishStateSnapshot();
}

void ChromaEngine::setZoom(float zoom) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, zoom]() {
        m_zoom = std::clamp(zoom, 0.15f, 12.0f);
        publishStateSnapshot();
    });
}

void ChromaEngine::undo() {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this]() {
        if (m_undoStack.empty()) return;
        UndoEntry entry = std::move(m_undoStack.back());
        m_undoStack.pop_back();
        m_undoBytesUsed -= entry.byteCost;

        if (entry.kind == UndoEntry::Kind::Tiles) {
            applyTileDiffs(findLayer(entry.layerId), entry.tiles, false);
        } else if (entry.kind == UndoEntry::Kind::Reorder) {
            applyLayerOrder(entry.orderBefore);
        } else {
            applyLayerSnapList(entry.docBefore, entry.activeBefore);
        }

        m_redoStack.push_back(std::move(entry));
        publishStateSnapshot();
    });
}

void ChromaEngine::redo() {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this]() {
        if (m_redoStack.empty()) return;
        UndoEntry entry = std::move(m_redoStack.back());
        m_redoStack.pop_back();

        if (entry.kind == UndoEntry::Kind::Tiles) {
            applyTileDiffs(findLayer(entry.layerId), entry.tiles, true);
        } else if (entry.kind == UndoEntry::Kind::Reorder) {
            applyLayerOrder(entry.orderAfter);
        } else {
            applyLayerSnapList(entry.docAfter, entry.activeAfter);
        }

        m_undoBytesUsed += entry.byteCost;
        m_undoStack.push_back(std::move(entry));
        publishStateSnapshot();
    });
}

void ChromaEngine::addLayer(const std::string& name) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, name]() {
        if (m_layers.size() >= 16) return;
        UndoEntry u;
        beginStructuralUndo(u);

        Layer l;
        l.id = m_nextLayerId++;
        l.name = name.empty() ? ("Layer " + std::to_string(l.id)) : name;
        l.visible = true;
        l.opacity = 1.0f;
        l.blendMode = 0;
        createTextureAndFbo(m_canvasW, m_canvasH, l.tex, l.fbo);

        int idx = findLayerIndex(m_activeLayerId);
        if (idx >= 0 && idx < static_cast<int>(m_layers.size())) {
            m_layers.insert(m_layers.begin() + idx + 1, l);
        } else {
            m_layers.push_back(l);
        }
        m_activeLayerId = l.id;
        m_compositeDirty = true;
        m_layerThumbsDirty = true;
        finishStructuralUndo(std::move(u));
    });
}

void ChromaEngine::duplicateLayer(int layerId) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, layerId]() {
        if (m_layers.size() >= 16) return;
        int idx = findLayerIndex(layerId);
        if (idx < 0) return;
        UndoEntry u;
        beginStructuralUndo(u);

        Layer copy;
        copy.id = m_nextLayerId++;
        copy.name = m_layers[idx].name + " Copy";
        copy.visible = m_layers[idx].visible;
        copy.opacity = m_layers[idx].opacity;
        copy.blendMode = m_layers[idx].blendMode;
        createTextureAndFbo(m_canvasW, m_canvasH, copy.tex, copy.fbo);
        copyTextureToFbo(m_layers[idx].tex, copy.fbo);

        m_layers.insert(m_layers.begin() + idx + 1, copy);
        m_activeLayerId = copy.id;
        m_compositeDirty = true;
        m_layerThumbsDirty = true;
        finishStructuralUndo(std::move(u));
    });
}

void ChromaEngine::deleteLayer(int layerId) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, layerId]() {
        if (m_layers.size() <= 1) return;
        int idx = findLayerIndex(layerId);
        if (idx < 0) return;
        UndoEntry u;
        beginStructuralUndo(u);

        destroyTextureAndFbo(m_layers[idx].tex, m_layers[idx].fbo);
        m_layers.erase(m_layers.begin() + idx);
        int newIdx = std::clamp(idx - 1, 0, static_cast<int>(m_layers.size()) - 1);
        m_activeLayerId = m_layers[newIdx].id;
        m_compositeDirty = true;
        m_layerThumbsDirty = true;
        finishStructuralUndo(std::move(u));
    });
}

void ChromaEngine::selectLayer(int layerId) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, layerId]() {
        if (findLayer(layerId)) {
            m_activeLayerId = layerId;
            publishStateSnapshot();
        }
    });
}

// Zero-pixel-copy undoable layer reordering!
void ChromaEngine::moveLayerUp(int layerId) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, layerId]() {
        int idx = findLayerIndex(layerId);
        if (idx < 0 || idx + 1 >= static_cast<int>(m_layers.size())) return;
        UndoEntry u;
        u.kind = UndoEntry::Kind::Reorder;
        for (const auto& l : m_layers) u.orderBefore.push_back(l.id);
        std::swap(m_layers[idx], m_layers[idx + 1]);
        for (const auto& l : m_layers) u.orderAfter.push_back(l.id);
        m_compositeDirty = true;
        pushUndoEntry(std::move(u));
    });
}

void ChromaEngine::moveLayerDown(int layerId) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, layerId]() {
        int idx = findLayerIndex(layerId);
        if (idx <= 0) return;
        UndoEntry u;
        u.kind = UndoEntry::Kind::Reorder;
        for (const auto& l : m_layers) u.orderBefore.push_back(l.id);
        std::swap(m_layers[idx], m_layers[idx - 1]);
        for (const auto& l : m_layers) u.orderAfter.push_back(l.id);
        m_compositeDirty = true;
        pushUndoEntry(std::move(u));
    });
}

void ChromaEngine::moveLayerToIndex(int layerId, int targetIndex) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, layerId, targetIndex]() {
        int idx = findLayerIndex(layerId);
        if (idx < 0 || m_layers.size() <= 1) return;
        int clamped = std::clamp(targetIndex, 0, static_cast<int>(m_layers.size()) - 1);
        if (idx == clamped) return;
        UndoEntry u;
        u.kind = UndoEntry::Kind::Reorder;
        for (const auto& l : m_layers) u.orderBefore.push_back(l.id);
        Layer moved = m_layers[idx];
        m_layers.erase(m_layers.begin() + idx);
        m_layers.insert(m_layers.begin() + clamped, moved);
        for (const auto& l : m_layers) u.orderAfter.push_back(l.id);
        m_compositeDirty = true;
        pushUndoEntry(std::move(u));
    });
}

void ChromaEngine::setLayerVisibility(int layerId, bool visible) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, layerId, visible]() {
        Layer* l = findLayer(layerId);
        if (!l || l->visible == visible) return;
        l->visible = visible;
        m_compositeDirty = true;
        publishStateSnapshot();
    });
}

void ChromaEngine::setLayerOpacity(int layerId, float opacity) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, layerId, opacity]() {
        Layer* l = findLayer(layerId);
        if (!l) return;
        l->opacity = std::clamp(opacity, 0.0f, 1.0f);
        m_compositeDirty = true;
        publishStateSnapshot();
    });
}

void ChromaEngine::setLayerBlendMode(int layerId, int blendMode) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, layerId, blendMode]() {
        Layer* l = findLayer(layerId);
        if (!l) return;
        l->blendMode = std::clamp(blendMode, 0, 11);
        m_compositeDirty = true;
        publishStateSnapshot();
    });
}

void ChromaEngine::renameLayer(int layerId, const std::string& name) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, layerId, name]() {
        Layer* l = findLayer(layerId);
        if (!l) return;
        if (!name.empty()) {
            l->name = name;
            publishStateSnapshot();
        }
    });
}

// Sparse non-empty tile undo for Clear Layer!
void ChromaEngine::clearLayer(int layerId) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, layerId]() {
        Layer* l = findLayer(layerId);
        if (!l) return;

        UndoEntry entry;
        entry.kind = UndoEntry::Kind::Tiles;
        entry.layerId = l->id;

        glPixelStorei(GL_PACK_ALIGNMENT, 1);
        glBindFramebuffer(GL_FRAMEBUFFER, l->fbo);
        for (int ty = 0; ty < m_tileRows; ++ty) {
            for (int tx = 0; tx < m_tileCols; ++tx) {
                int x0 = tx * kTileSize;
                int y0 = ty * kTileSize;
                int tw = std::min(x0 + kTileSize, m_canvasW) - x0;
                int th = std::min(y0 + kTileSize, m_canvasH) - y0;
                int glY = m_canvasH - (y0 + th);
                size_t bytes = static_cast<size_t>(tw) * static_cast<size_t>(th) * 4;
                std::vector<uint8_t> before(bytes);
                glReadPixels(x0, glY, tw, th, GL_RGBA, GL_UNSIGNED_BYTE, before.data());

                bool hasInk = false;
                for (size_t i = 3; i < bytes; i += 4) {
                    if (before[i] != 0) { hasInk = true; break; }
                }
                if (hasInk) {
                    TileDiff td;
                    td.x = x0;
                    td.y = glY;
                    td.w = tw;
                    td.h = th;
                    td.beforePixels = std::move(before);
                    td.afterPixels.assign(bytes, 0);
                    entry.tiles.push_back(std::move(td));
                }
            }
        }
        glBindFramebuffer(GL_FRAMEBUFFER, 0);

        clearFbo(l->fbo, 0.0f, 0.0f, 0.0f, 0.0f);
        m_compositeDirty = true;
        m_layerThumbsDirty = true;
        if (!entry.tiles.empty()) {
            pushUndoEntry(std::move(entry));
        } else {
            publishStateSnapshot();
        }
    });
}

void ChromaEngine::mergeLayerDown(int layerId) {
    std::lock_guard<std::mutex> lock(m_cmdMutex);
    m_commands.emplace_back([this, layerId]() {
        int idx = findLayerIndex(layerId);
        if (idx <= 0) return;
        UndoEntry u;
        beginStructuralUndo(u);

        Layer& top = m_layers[idx];
        Layer& bottom = m_layers[idx - 1];

        glBindFramebuffer(GL_FRAMEBUFFER, m_snapshotFbo);
        glViewport(0, 0, m_canvasW, m_canvasH);
        glDisable(GL_BLEND);
        glUseProgram(m_progComposite);
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, bottom.tex);
        glUniform1i(glGetUniformLocation(m_progComposite, "uBottomTex"), 0);
        glActiveTexture(GL_TEXTURE1);
        glBindTexture(GL_TEXTURE_2D, top.tex);
        glUniform1i(glGetUniformLocation(m_progComposite, "uTopTex"), 1);
        glUniform1f(glGetUniformLocation(m_progComposite, "uOpacity"), top.opacity);
        glUniform1i(glGetUniformLocation(m_progComposite, "uBlendMode"), top.blendMode);
        glBindVertexArray(m_quadVao);
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
        glBindVertexArray(0);
        copyTextureToFbo(m_snapshotTex, bottom.fbo);

        destroyTextureAndFbo(top.tex, top.fbo);
        m_layers.erase(m_layers.begin() + idx);
        m_activeLayerId = bottom.id;
        m_compositeDirty = true;
        m_layerThumbsDirty = true;
        finishStructuralUndo(std::move(u));
    });
}

} // namespace chroma
