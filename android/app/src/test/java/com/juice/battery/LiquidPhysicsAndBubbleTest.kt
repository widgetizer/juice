package com.juice.battery

import com.juice.battery.physics.BubbleEngine
import com.juice.battery.physics.BubbleEvent
import com.juice.battery.physics.LiquidRenderState
import com.juice.battery.physics.LiquidSimulation
import com.juice.battery.physics.VolumeSolver
import com.juice.battery.sensors.ChargingState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class LiquidPhysicsAndBubbleTest {

    @Test
    fun volumeSolverMaintainsConstantVolumeAcrossAngles() {
        val solver = VolumeSolver(halfWidth = 0.42f, halfHeight = 0.72f, cornerRadius = 0.11f)
        val fill = 0.58f
        val angles = floatArrayOf(0f, 0.4f, 0.9f, (PI / 2.0).toFloat(), 2.2f, PI.toFloat())

        for (angle in angles) {
            val downX = sin(angle)
            val downY = -cos(angle)
            val offset = solver.solvePlaneOffset(fill, downX, downY)

            val cols = 48
            val rows = 64
            var inside = 0
            var submerged = 0
            for (r in 0 until rows) {
                val y = -solver.halfHeight + (r + 0.5f) * (2f * solver.halfHeight / rows)
                for (c in 0 until cols) {
                    val x = -solver.halfWidth + (c + 0.5f) * (2f * solver.halfWidth / cols)
                    if (solver.signedDistance(x, y) <= 0f) {
                        inside++
                        if (x * downX + y * downY >= offset) {
                            submerged++
                        }
                    }
                }
            }
            val measured = submerged.toFloat() / inside.toFloat()
            assertEquals("Volume drifted at angle $angle", fill, measured, 0.025f)
        }
    }

    @Test
    fun liquidSimulationFlatnessAndReduceMotion() {
        val sim = LiquidSimulation()
        sim.reset(0.65f)

        var state = sim.step(0.016f, 0f, 0f, -1f, 0f, 0f, 0.65f, 0.2f, 0.8f, false)
        repeat(120) {
            state = sim.step(0.016f, 0f, 0f, -1f, 0f, 0f, 0.65f, 0.2f, 0.8f, false)
        }
        assertTrue(state.flatness > 0.95f)

        val reduced = sim.step(0.016f, 0.5f, 0.2f, -0.8f, 1f, 1f, 0.65f, 0.2f, 0.8f, true)
        assertEquals(0f, reduced.flatness, 0.0001f)
        assertEquals(0f, reduced.waveAmplitude, 0.0001f)
        assertEquals(-1f, reduced.downY, 0.001f)
    }

    @Test
    fun bubblesOnlySustainedDuringActiveCharging() {
        val sim = LiquidSimulation()
        val engine = BubbleEngine()
        val upright = LiquidRenderState(
            downX = 0f,
            downY = -1f,
            planeOffset = 0f,
            flatness = 0f,
            waveAmplitude = 0.01f,
            wavePhase = 0f,
            fillFraction = 0.70f,
            tiltParallaxX = 0f,
            tiltParallaxY = 0f
        )

        repeat(30) {
            engine.step(0.016f, ChargingState.UNPLUGGED, upright, sim.volumeSolver, 0.3f, 0.8f, 0.5f, false)
        }
        assertTrue(engine.bubbles.isEmpty())

        repeat(30) {
            engine.step(0.016f, ChargingState.CONNECTED_FULL, upright, sim.volumeSolver, 0.3f, 0.8f, 0.5f, false)
        }
        assertTrue(engine.bubbles.isEmpty())

        repeat(30) {
            engine.step(0.016f, ChargingState.CONNECTED_NOT_CHARGING, upright, sim.volumeSolver, 0.3f, 0.8f, 0.5f, false)
        }
        assertTrue(engine.bubbles.isEmpty())

        val connectEvent = engine.step(0.016f, ChargingState.ACTIVELY_CHARGING, upright, sim.volumeSolver, 0.3f, 0.8f, 0.5f, false)
        assertEquals(BubbleEvent.CHARGING_CONNECTED, connectEvent)
        assertFalse(engine.bubbles.isEmpty())

        val disconnectEvent = engine.step(0.016f, ChargingState.UNPLUGGED, upright, sim.volumeSolver, 0.3f, 0.8f, 0.5f, false)
        assertEquals(BubbleEvent.CHARGING_DISCONNECTED, disconnectEvent)
        assertFalse(engine.bubbles.isEmpty())

        repeat(130) {
            engine.step(0.016f, ChargingState.UNPLUGGED, upright, sim.volumeSolver, 0.3f, 0.8f, 0.5f, false)
        }
        assertTrue(engine.bubbles.isEmpty())
    }
}
