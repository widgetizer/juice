package com.juice.battery.rendering

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import com.juice.battery.audio.JuiceAudioEngine
import com.juice.battery.physics.BubbleEngine
import com.juice.battery.physics.BubbleEvent
import com.juice.battery.physics.LiquidSimulation
import com.juice.battery.prefs.JuicePreferences
import com.juice.battery.sensors.BatterySnapshot
import com.juice.battery.sensors.MotionService
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class LiquidGLRenderer(
    private val motionService: MotionService,
    private val audioEngine: JuiceAudioEngine,
    private val preferencesProvider: () -> JuicePreferences,
    private val batteryProvider: () -> BatterySnapshot,
    private val reduceMotionProvider: () -> Boolean
) : GLSurfaceView.Renderer {

    private val liquidSim = LiquidSimulation()
    private val bubbleEngine = BubbleEngine()
    private var lastNs = System.nanoTime()

    private var program = 0
    private var width = 1
    private var height = 1

    private val quadCoords = floatArrayOf(
        -1f, -1f,
         1f, -1f,
        -1f,  1f,
         1f,  1f
    )
    private val vertexBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(quadCoords.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .put(quadCoords)
        .apply { position(0) }

    private val bubbleUniformArray = FloatArray(48 * 4)
    private val rippleUniformArray = FloatArray(18 * 4)

    // Uniform locations
    private var uResolution = -1
    private var uDownDir = -1
    private var uTiltParallax = -1
    private var uLiquidColor = -1
    private var uPlaneOffset = -1
    private var uFlatness = -1
    private var uWaveAmplitude = -1
    private var uWavePhase = -1
    private var uFillFraction = -1
    private var uVesselHalfW = -1
    private var uVesselHalfH = -1
    private var uVesselRadius = -1
    private var uBubbleCount = -1
    private var uRippleCount = -1
    private var uBubbles = -1
    private var uRipples = -1
    private var aPosition = -1

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, LiquidShaders.VERTEX_SHADER)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, LiquidShaders.FRAGMENT_SHADER)
        program = GLES20.glCreateProgram().also { prog ->
            GLES20.glAttachShader(prog, vs)
            GLES20.glAttachShader(prog, fs)
            GLES20.glLinkProgram(prog)
        }
        aPosition = GLES20.glGetAttribLocation(program, "a_position")
        uResolution = GLES20.glGetUniformLocation(program, "u_resolution")
        uDownDir = GLES20.glGetUniformLocation(program, "u_downDir")
        uTiltParallax = GLES20.glGetUniformLocation(program, "u_tiltParallax")
        uLiquidColor = GLES20.glGetUniformLocation(program, "u_liquidColor")
        uPlaneOffset = GLES20.glGetUniformLocation(program, "u_planeOffset")
        uFlatness = GLES20.glGetUniformLocation(program, "u_flatness")
        uWaveAmplitude = GLES20.glGetUniformLocation(program, "u_waveAmplitude")
        uWavePhase = GLES20.glGetUniformLocation(program, "u_wavePhase")
        uFillFraction = GLES20.glGetUniformLocation(program, "u_fillFraction")
        uVesselHalfW = GLES20.glGetUniformLocation(program, "u_vesselHalfW")
        uVesselHalfH = GLES20.glGetUniformLocation(program, "u_vesselHalfH")
        uVesselRadius = GLES20.glGetUniformLocation(program, "u_vesselRadius")
        uBubbleCount = GLES20.glGetUniformLocation(program, "u_bubbleCount")
        uRippleCount = GLES20.glGetUniformLocation(program, "u_rippleCount")
        uBubbles = GLES20.glGetUniformLocation(program, "u_bubbles")
        uRipples = GLES20.glGetUniformLocation(program, "u_ripples")

        liquidSim.reset(batteryProvider().level)
        lastNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        width = w.coerceAtLeast(1)
        height = h.coerceAtLeast(1)
        GLES20.glViewport(0, 0, width, height)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = (now - lastNs) / 1_000_000_000f
        lastNs = now

        val prefs = preferencesProvider()
        val snap = batteryProvider()
        val reduceMotion = reduceMotionProvider()

        val liquidState = liquidSim.step(
            dt = dt,
            gravityX = motionService.gravityX,
            gravityY = motionService.gravityY,
            gravityZ = motionService.gravityZ,
            userAccelX = motionService.userAccelX,
            userAccelY = motionService.userAccelY,
            fillFraction = snap.level,
            viscosity = prefs.viscosity,
            waveIntensity = prefs.waveIntensity,
            reduceMotion = reduceMotion
        )

        val event = bubbleEngine.step(
            dt = dt,
            chargingState = snap.chargingState,
            liquidState = liquidState,
            volumeSolver = liquidSim.volumeSolver,
            viscosity = prefs.viscosity,
            bubbleDensity = prefs.bubbleDensity,
            bubbleSize = prefs.bubbleSize,
            reduceMotion = reduceMotion
        )

        when (event) {
            BubbleEvent.CHARGING_CONNECTED -> audioEngine.playConnectEruption(prefs.audioEnabled)
            BubbleEvent.CHARGING_DISCONNECTED -> audioEngine.playDisconnectBloop(prefs.audioEnabled)
            BubbleEvent.SUBTLE_POP -> audioEngine.playDelicateBubble(prefs.audioEnabled)
            null -> Unit
        }

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glUseProgram(program)

        GLES20.glUniform2f(uResolution, width.toFloat(), height.toFloat())
        GLES20.glUniform2f(uDownDir, liquidState.downX, liquidState.downY)
        GLES20.glUniform2f(uTiltParallax, liquidState.tiltParallaxX, liquidState.tiltParallaxY)
        GLES20.glUniform3f(uLiquidColor, prefs.red, prefs.green, prefs.blue)
        GLES20.glUniform1f(uPlaneOffset, liquidState.planeOffset)
        GLES20.glUniform1f(uFlatness, liquidState.flatness)
        GLES20.glUniform1f(uWaveAmplitude, liquidState.waveAmplitude)
        GLES20.glUniform1f(uWavePhase, liquidState.wavePhase)
        GLES20.glUniform1f(uFillFraction, liquidState.fillFraction)
        GLES20.glUniform1f(uVesselHalfW, liquidSim.volumeSolver.halfWidth)
        GLES20.glUniform1f(uVesselHalfH, liquidSim.volumeSolver.halfHeight)
        GLES20.glUniform1f(uVesselRadius, liquidSim.volumeSolver.cornerRadius)

        val bCount = bubbleEngine.bubbles.size.coerceAtMost(48)
        GLES20.glUniform1i(uBubbleCount, bCount)
        for (i in 0 until bCount) {
            val b = bubbleEngine.bubbles[i]
            val idx = i * 4
            bubbleUniformArray[idx] = b.x
            bubbleUniformArray[idx + 1] = b.y
            bubbleUniformArray[idx + 2] = b.radius
            bubbleUniformArray[idx + 3] = b.opacity
        }
        if (bCount > 0) {
            GLES20.glUniform4fv(uBubbles, bCount, bubbleUniformArray, 0)
        }

        val rCount = bubbleEngine.ripples.size.coerceAtMost(18)
        GLES20.glUniform1i(uRippleCount, rCount)
        for (i in 0 until rCount) {
            val r = bubbleEngine.ripples[i]
            val idx = i * 4
            rippleUniformArray[idx] = r.centerX
            rippleUniformArray[idx + 1] = r.centerY
            rippleUniformArray[idx + 2] = r.radius
            rippleUniformArray[idx + 3] = r.alpha
        }
        if (rCount > 0) {
            GLES20.glUniform4fv(uRipples, rCount, rippleUniformArray, 0)
        }

        GLES20.glEnableVertexAttribArray(aPosition)
        GLES20.glVertexAttribPointer(aPosition, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(aPosition)
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        return shader
    }
}
