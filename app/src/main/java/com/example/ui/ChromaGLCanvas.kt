package com.example.ui

import android.annotation.SuppressLint
import android.opengl.GLSurfaceView
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.engine.NativeEngine
import com.example.model.ToolType
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

@SuppressLint("ClickableViewAccessibility")
@Composable
fun ChromaGLCanvas(
    viewModel: CanvasViewModel,
    onStrokeCommitted: () -> Unit,
    onActiveStrokePointer: (Offset?) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val latestStrokeCommitted by rememberUpdatedState(onStrokeCommitted)
    val latestActiveStrokePointer by rememberUpdatedState(onActiveStrokePointer)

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

            val handler = Handler(Looper.getMainLooper())
            val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
            val longPressTimeoutMs = 380L

            var multiTouchActive = false
            var maxPointers = 0
            var gestureDownTime = 0L
            var totalGestureMove = 0f
            var prevMidX = 0f
            var prevMidY = 0f
            var prevDist = 0f
            var prevAngle = 0f

            var downX = 0f
            var downY = 0f
            var lastX = 0f
            var lastY = 0f
            var tempDropperActive = false
            var regularDropperActive = false

            val longPressRunnable = Runnable {
                if (!multiTouchActive &&
                    !tempDropperActive &&
                    viewModel.uiState.value.tool == ToolType.BRUSH
                ) {
                    tempDropperActive = true
                    latestActiveStrokePointer(null)
                    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    viewModel.beginDropperDrag()
                    NativeEngine.beginTempEyedropper(lastX, lastY)
                    requestRender()
                }
            }

            fun cancelPendingLongPress() {
                handler.removeCallbacks(longPressRunnable)
            }

            setOnTouchListener { _, event ->
                val action = event.actionMasked
                val pointerCount = event.pointerCount

                when (action) {
                    MotionEvent.ACTION_DOWN -> {
                        cancelPendingLongPress()
                        multiTouchActive = false
                        tempDropperActive = false
                        maxPointers = 1
                        gestureDownTime = event.eventTime
                        totalGestureMove = 0f
                        downX = event.getX(0)
                        downY = event.getY(0)
                        lastX = downX
                        lastY = downY

                        val currentTool = viewModel.uiState.value.tool
                        regularDropperActive = (currentTool == ToolType.EYEDROPPER)
                        val isDrawingTool = currentTool == ToolType.BRUSH || currentTool == ToolType.ERASER
                        if (regularDropperActive) {
                            viewModel.beginDropperDrag()
                            latestActiveStrokePointer(null)
                        } else if (isDrawingTool) {
                            latestActiveStrokePointer(Offset(downX, downY))
                            if (currentTool == ToolType.BRUSH) {
                                handler.postDelayed(longPressRunnable, longPressTimeoutMs)
                            }
                        } else {
                            latestActiveStrokePointer(null)
                        }

                        val p = normalizePressure(event, 0)
                        NativeEngine.pointerDown(
                            downX,
                            downY,
                            p,
                            stylusAxisValue(event, MotionEvent.AXIS_TILT, 0),
                            stylusAxisValue(event, MotionEvent.AXIS_ORIENTATION, 0),
                            event.eventTime,
                        )
                        requestRender()
                    }

                    MotionEvent.ACTION_POINTER_DOWN -> {
                        cancelPendingLongPress()
                        latestActiveStrokePointer(null)
                        maxPointers = maxOf(maxPointers, pointerCount)
                        if (tempDropperActive) {
                            NativeEngine.endTempEyedropper()
                            viewModel.endDropperDrag()
                            tempDropperActive = false
                        }
                        if (regularDropperActive) {
                            viewModel.endDropperDrag()
                            regularDropperActive = false
                        }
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
                            prevAngle = atan2(y1 - y0, x1 - x0)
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
                            val angle = atan2(y1 - y0, x1 - x0)

                            val dx = midX - prevMidX
                            val dy = midY - prevMidY
                            totalGestureMove += hypot(dx, dy)

                            if (prevDist > 1f) {
                                val scale = dist / prevDist
                                if (scale in 0.7f..1.4f && abs(scale - 1f) > 0.002f) {
                                    NativeEngine.zoomAt(scale, midX, midY)
                                }
                                var deltaAngle = angle - prevAngle
                                while (deltaAngle > Math.PI) deltaAngle -= (2.0 * Math.PI).toFloat()
                                while (deltaAngle < -Math.PI) deltaAngle += (2.0 * Math.PI).toFloat()
                                if (abs(deltaAngle) > 0.002f && abs(deltaAngle) < 0.75f) {
                                    NativeEngine.rotateBy(deltaAngle, midX, midY)
                                }
                            }
                            NativeEngine.panBy(dx, dy)

                            prevMidX = midX
                            prevMidY = midY
                            prevDist = dist
                            prevAngle = angle
                            requestRender()
                        } else if (!multiTouchActive && pointerCount == 1) {
                            val x = event.getX(0)
                            val y = event.getY(0)
                            lastX = x
                            lastY = y

                            if (tempDropperActive) {
                                NativeEngine.moveTempEyedropper(x, y)
                                requestRender()
                            } else {
                                val currentTool = viewModel.uiState.value.tool
                                if (currentTool == ToolType.BRUSH || currentTool == ToolType.ERASER) {
                                    latestActiveStrokePointer(Offset(x, y))
                                } else {
                                    latestActiveStrokePointer(null)
                                }
                                if (hypot(x - downX, y - downY) > touchSlop) {
                                    cancelPendingLongPress()
                                }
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
                                        event.getHistoricalEventTime(h),
                                    )
                                }
                                val p = normalizePressure(event, 0)
                                NativeEngine.pointerMove(
                                    x,
                                    y,
                                    p,
                                    stylusAxisValue(event, MotionEvent.AXIS_TILT, 0),
                                    stylusAxisValue(event, MotionEvent.AXIS_ORIENTATION, 0),
                                    event.eventTime,
                                )
                                requestRender()
                            }
                        }
                    }

                    MotionEvent.ACTION_POINTER_UP -> {
                        if (pointerCount == 2 && maxPointers == 2) {
                            prevDist = 0f
                        }
                    }

                    MotionEvent.ACTION_UP -> {
                        cancelPendingLongPress()
                        latestActiveStrokePointer(null)
                        val elapsed = event.eventTime - gestureDownTime
                        if (tempDropperActive) {
                            NativeEngine.endTempEyedropper()
                            viewModel.endDropperDrag()
                            tempDropperActive = false
                        } else if (multiTouchActive) {
                            // Quick 2-finger tap -> Undo; 3-finger tap -> Redo
                            if (elapsed < 260L && totalGestureMove < 28f) {
                                when (maxPointers) {
                                    2 -> NativeEngine.undo()
                                    3 -> NativeEngine.redo()
                                }
                            }
                        } else {
                            NativeEngine.pointerUp(event.getX(0), event.getY(0))
                            if (regularDropperActive) {
                                viewModel.endDropperDrag()
                                regularDropperActive = false
                            } else {
                                latestStrokeCommitted()
                            }
                        }
                        multiTouchActive = false
                        maxPointers = 0
                        requestRender()
                    }

                    MotionEvent.ACTION_CANCEL -> {
                        cancelPendingLongPress()
                        latestActiveStrokePointer(null)
                        if (tempDropperActive) {
                            NativeEngine.endTempEyedropper()
                            viewModel.endDropperDrag()
                            tempDropperActive = false
                        }
                        if (regularDropperActive) {
                            viewModel.endDropperDrag()
                            regularDropperActive = false
                        }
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
