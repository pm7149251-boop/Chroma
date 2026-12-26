package com.example.ui

import android.annotation.SuppressLint
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.engine.NativeEngine
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.hypot

@SuppressLint("ClickableViewAccessibility")
@Composable
fun ChromaGLCanvas(
    viewModel: CanvasViewModel,
    onStrokeCommitted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    val glView = remember {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(3)
            preserveEGLContextOnPause = true
            setEGLConfigChooser(8, 8, 8, 8, 0, 0)
            setRenderer(object : GLSurfaceView.Renderer {
                override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                    NativeEngine.onSurfaceCreated()
                    viewModel.onGlSurfaceReady()
                    post { viewModel.syncFromEngine() }
                }

                override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
                    NativeEngine.onSurfaceChanged(width, height)
                    post { viewModel.syncFromEngine() }
                }

                override fun onDrawFrame(gl: GL10?) {
                    NativeEngine.onDrawFrame()
                    post { viewModel.syncFromEngine() }
                }
            })
            renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY

            var multiTouchActive = false
            var maxPointers = 0
            var gestureDownTime = 0L
            var totalGestureMove = 0f
            var prevMidX = 0f
            var prevMidY = 0f
            var prevDist = 0f

            setOnTouchListener { _, event ->
                val action = event.actionMasked
                val pointerCount = event.pointerCount

                when (action) {
                    MotionEvent.ACTION_DOWN -> {
                        multiTouchActive = false
                        maxPointers = 1
                        gestureDownTime = event.eventTime
                        totalGestureMove = 0f
                        val p = normalizePressure(event, 0)
                        NativeEngine.pointerDown(
                            event.getX(0),
                            event.getY(0),
                            p,
                            stylusAxisValue(event, MotionEvent.AXIS_TILT, 0),
                            stylusAxisValue(event, MotionEvent.AXIS_ORIENTATION, 0),
                        )
                        requestRender()
                    }

                    MotionEvent.ACTION_POINTER_DOWN -> {
                        maxPointers = maxOf(maxPointers, pointerCount)
                        if (!multiTouchActive) {
                            multiTouchActive = true
                            NativeEngine.pointerCancel()
                        }
                        if (pointerCount >= 2) {
                            val x0 = event.getX(0)
                            val y0 = event.getY(0)
                            val x1 = event.getX(1)
                            val y1 = event.getY(1)
                            prevMidX = (x0 + x1) * 0.5f
                            prevMidY = (y0 + y1) * 0.5f
                            prevDist = hypot(x1 - x0, y1 - y0).coerceAtLeast(1f)
                        }
                        requestRender()
                    }

                    MotionEvent.ACTION_MOVE -> {
                        if (multiTouchActive && pointerCount >= 2) {
                            val x0 = event.getX(0)
                            val y0 = event.getY(0)
                            val x1 = event.getX(1)
                            val y1 = event.getY(1)
                            val midX = (x0 + x1) * 0.5f
                            val midY = (y0 + y1) * 0.5f
                            val dist = hypot(x1 - x0, y1 - y0).coerceAtLeast(1f)

                            val dx = midX - prevMidX
                            val dy = midY - prevMidY
                            totalGestureMove += hypot(dx, dy)

                            if (prevDist > 1f) {
                                val scale = dist / prevDist
                                if (scale in 0.7f..1.4f && kotlin.math.abs(scale - 1f) > 0.002f) {
                                    NativeEngine.zoomAt(scale, midX, midY)
                                }
                            }
                            NativeEngine.panBy(dx, dy)

                            prevMidX = midX
                            prevMidY = midY
                            prevDist = dist
                            requestRender()
                        } else if (!multiTouchActive && pointerCount == 1) {
                            // Process historical batched points for ultra-smooth curves
                            val histSize = event.historySize
                            for (h in 0 until histSize) {
                                val hp = normalizeHistoricalPressure(event, 0, h)
                                NativeEngine.pointerMove(
                                    event.getHistoricalX(0, h),
                                    event.getHistoricalY(0, h),
                                    hp,
                                    historicalStylusAxisValue(event, MotionEvent.AXIS_TILT, 0, h),
                                    historicalStylusAxisValue(event, MotionEvent.AXIS_ORIENTATION, 0, h),
                                )
                            }
                            val p = normalizePressure(event, 0)
                            NativeEngine.pointerMove(
                                event.getX(0),
                                event.getY(0),
                                p,
                                stylusAxisValue(event, MotionEvent.AXIS_TILT, 0),
                                stylusAxisValue(event, MotionEvent.AXIS_ORIENTATION, 0),
                            )
                            requestRender()
                        }
                    }

                    MotionEvent.ACTION_POINTER_UP -> {
                        if (pointerCount == 2 && maxPointers == 2) {
                            prevDist = 0f
                        }
                    }

                    MotionEvent.ACTION_UP -> {
                        val elapsed = event.eventTime - gestureDownTime
                        if (multiTouchActive) {
                            // Quick 2-finger tap -> Undo; 3-finger tap -> Redo
                            if (elapsed < 260L && totalGestureMove < 28f) {
                                when (maxPointers) {
                                    2 -> NativeEngine.undo()
                                    3 -> NativeEngine.redo()
                                }
                            }
                        } else {
                            NativeEngine.pointerUp(event.getX(0), event.getY(0))
                            onStrokeCommitted()
                        }
                        multiTouchActive = false
                        maxPointers = 0
                        requestRender()
                    }

                    MotionEvent.ACTION_CANCEL -> {
                        NativeEngine.pointerCancel()
                        multiTouchActive = false
                        maxPointers = 0
                        requestRender()
                    }
                }
                true
            }
        }
    }

    DisposableEffect(glView, viewModel) {
        viewModel.attachRenderRequester { glView.requestRender() }
        onDispose {
            viewModel.detachRenderRequester()
            glView.onPause()
        }
    }

    AndroidView(
        factory = { glView },
        modifier = modifier,
    )
}

private fun normalizePressure(event: MotionEvent, pointerIndex: Int): Float {
    val tool = event.getToolType(pointerIndex)
    val raw = event.getPressure(pointerIndex)
    return if (tool == MotionEvent.TOOL_TYPE_STYLUS || tool == MotionEvent.TOOL_TYPE_ERASER) {
        raw.coerceIn(0.05f, 1.0f)
    } else {
        1.0f
    }
}

private fun normalizeHistoricalPressure(event: MotionEvent, pointerIndex: Int, pos: Int): Float {
    val tool = event.getToolType(pointerIndex)
    val raw = event.getHistoricalPressure(pointerIndex, pos)
    return if (tool == MotionEvent.TOOL_TYPE_STYLUS || tool == MotionEvent.TOOL_TYPE_ERASER) {
        raw.coerceIn(0.05f, 1.0f)
    } else {
        1.0f
    }
}

private fun stylusAxisValue(event: MotionEvent, axis: Int, pointerIndex: Int): Float {
    val tool = event.getToolType(pointerIndex)
    return if (tool == MotionEvent.TOOL_TYPE_STYLUS || tool == MotionEvent.TOOL_TYPE_ERASER) {
        event.getAxisValue(axis, pointerIndex)
    } else {
        0f
    }
}

private fun historicalStylusAxisValue(event: MotionEvent, axis: Int, pointerIndex: Int, pos: Int): Float {
    val tool = event.getToolType(pointerIndex)
    return if (tool == MotionEvent.TOOL_TYPE_STYLUS || tool == MotionEvent.TOOL_TYPE_ERASER) {
        event.getHistoricalAxisValue(axis, pointerIndex, pos)
    } else {
        0f
    }
}
