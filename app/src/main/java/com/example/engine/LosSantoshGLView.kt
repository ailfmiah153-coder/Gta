package com.example.engine

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import kotlin.math.PI

@SuppressLint("ViewConstructor")
class LosSantoshGLView(
    context: Context,
    private val simulation: WorldSimulation,
    inputProvider: () -> ControlInput,
    onHudSnapshot: (com.example.data.HudSnapshot) -> Unit
) : GLSurfaceView(context) {

    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private val renderer: GlRenderer3D

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        preserveEGLContextOnPause = true
        renderer = GlRenderer3D(simulation, inputProvider, onHudSnapshot)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun captureSnapmaticPhoto(onCaptured: (android.graphics.Bitmap) -> Unit) {
        renderer.requestSnapCapture(onCaptured)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastTouchX = event.x
                lastTouchY = event.y
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - lastTouchX
                val dy = event.y - lastTouchY
                lastTouchX = event.x
                lastTouchY = event.y
                synchronized(simulation.stateLock) {
                    simulation.cameraYawOffset = (simulation.cameraYawOffset - dx * 0.0055f) % (2f * PI.toFloat())
                    simulation.cameraPitch = (simulation.cameraPitch + dy * 0.0035f).coerceIn(0.08f, 0.85f)
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
