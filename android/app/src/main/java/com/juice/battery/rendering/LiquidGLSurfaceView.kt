package com.juice.battery.rendering

import android.content.Context
import android.opengl.GLSurfaceView

class LiquidGLSurfaceView(
    context: Context,
    renderer: LiquidGLRenderer
) : GLSurfaceView(context) {
    init {
        setEGLContextClientVersion(2)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }
}
