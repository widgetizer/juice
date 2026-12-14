package com.juice.battery.physics

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class LiquidRenderState(
    val downX: Float,
    val downY: Float,
    val planeOffset: Float,
    val flatness: Float,
    val waveAmplitude: Float,
    val wavePhase: Float,
    val fillFraction: Float,
    val tiltParallaxX: Float,
    val tiltParallaxY: Float
)

class LiquidSimulation(
    val volumeSolver: VolumeSolver = VolumeSolver()
) {
    private var sloshX = 0f
    private var sloshY = -1f
    private var sloshVelX = 0f
    private var sloshVelY = 0f
    private var prevG2DX = 0f
    private var prevG2DY = -1f

    private var smoothedFlatness = 0f
    private var waveAmp = 0f
    private var wavePhase = 0f
    private var smoothedFill = 0.5f

    fun reset(fillFraction: Float) {
        sloshX = 0f
        sloshY = -1f
        sloshVelX = 0f
        sloshVelY = 0f
        prevG2DX = 0f
        prevG2DY = -1f
        smoothedFlatness = 0f
        waveAmp = 0f
        wavePhase = 0f
        smoothedFill = fillFraction.coerceIn(0f, 1f)
    }

    fun step(
        dt: Float,
        gravityX: Float,
        gravityY: Float,
        gravityZ: Float,
        userAccelX: Float,
        userAccelY: Float,
        fillFraction: Float,
        viscosity: Float,
        waveIntensity: Float,
        reduceMotion: Boolean
    ): LiquidRenderState {
        val clampedDt = dt.coerceIn(1f / 240f, 1f / 20f)
        val targetFill = fillFraction.coerceIn(0f, 1f)
        smoothedFill += (targetFill - smoothedFill) * min(1f, clampedDt * 8f)

        if (reduceMotion) {
            sloshX = 0f
            sloshY = -1f
            sloshVelX = 0f
            sloshVelY = 0f
            smoothedFlatness = 0f
            waveAmp = 0f
            val offset = volumeSolver.solvePlaneOffset(smoothedFill, 0f, -1f)
            return LiquidRenderState(
                downX = 0f,
                downY = -1f,
                planeOffset = offset,
                flatness = 0f,
                waveAmplitude = 0f,
                wavePhase = 0f,
                fillFraction = smoothedFill,
                tiltParallaxX = 0f,
                tiltParallaxY = 0f
            )
        }

        val gLen = max(0.0001f, sqrt(gravityX * gravityX + gravityY * gravityY + gravityZ * gravityZ))
        val gx = gravityX / gLen
        val gy = gravityY / gLen
        val gz = gravityZ / gLen

        val absGz = min(1f, abs(gz))
        val rawFlatness = smoothstep(0.52f, 0.94f, absGz)
        val flatRate = mix(7.5f, 3.2f, viscosity)
        smoothedFlatness += (rawFlatness - smoothedFlatness) * min(1f, clampedDt * flatRate)

        val g2DLen = hypot(gx, gy)
        val targetDownX: Float
        val targetDownY: Float
        if (g2DLen > 0.08f) {
            targetDownX = gx / g2DLen
            targetDownY = gy / g2DLen
        } else {
            targetDownX = sloshX
            targetDownY = sloshY
        }

        val stiffness = mix(42f, 14f, viscosity)
        val damping = mix(3.8f, 9.5f, viscosity)
        val accelGain = mix(18f, 6f, viscosity)

        val ax = (targetDownX - sloshX) * stiffness - userAccelX * accelGain - sloshVelX * damping
        val ay = (targetDownY - sloshY) * stiffness - userAccelY * accelGain - sloshVelY * damping

        sloshVelX += ax * clampedDt
        sloshVelY += ay * clampedDt
        sloshX += sloshVelX * clampedDt
        sloshY += sloshVelY * clampedDt

        val sLen = hypot(sloshX, sloshY)
        if (sLen > 0.0001f) {
            sloshX /= sLen
            sloshY /= sLen
        } else {
            sloshX = 0f
            sloshY = -1f
        }

        val gravityDelta = hypot(gx - prevG2DX, gy - prevG2DY) / clampedDt
        prevG2DX = gx
        prevG2DY = gy

        val motionEnergy = hypot(sloshVelX, sloshVelY) * 0.45f +
            hypot(userAccelX, userAccelY) * 0.65f +
            gravityDelta * 0.12f
        val targetWave = min(
            0.065f,
            motionEnergy * 0.018f * (0.25f + 1.15f * waveIntensity) * (1f - 0.55f * viscosity)
        )
        val waveAttack = min(1f, clampedDt * 10f)
        val waveDecay = exp(-clampedDt * mix(1.6f, 4.5f, viscosity))
        waveAmp = max(targetWave * waveAttack + waveAmp * (1f - waveAttack), waveAmp * waveDecay)

        val flatSimmer = smoothedFlatness * 0.008f * (0.3f + 0.7f * waveIntensity)
        val effectiveWave = max(waveAmp, flatSimmer)

        val waveSpeed = mix(6.8f, 2.6f, viscosity)
        wavePhase += clampedDt * waveSpeed
        if (wavePhase > (PI * 200.0).toFloat()) {
            wavePhase %= (PI * 2.0).toFloat()
        }

        val offset = volumeSolver.solvePlaneOffset(smoothedFill, sloshX, sloshY)

        return LiquidRenderState(
            downX = sloshX,
            downY = sloshY,
            planeOffset = offset,
            flatness = smoothedFlatness,
            waveAmplitude = effectiveWave,
            wavePhase = wavePhase,
            fillFraction = smoothedFill,
            tiltParallaxX = gx,
            tiltParallaxY = gy
        )
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
