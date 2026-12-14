import Foundation
import simd

struct LiquidRenderState {
    /// Normalized 2D gravity/slosh direction in vessel space (points "down").
    var downDirection: SIMD2<Float>
    /// Exact plane offset along `downDirection` preserving constant volume.
    var planeOffset: Float
    /// 0.0 = side view (portrait/tilted), 1.0 = top-down simmering pot (flat).
    var flatness: Float
    /// Current wave amplitude in vessel units.
    var waveAmplitude: Float
    /// Current wave phase in radians.
    var wavePhase: Float
    /// Current battery fill fraction [0, 1].
    var fillFraction: Float
    /// Normalized 2D tilt vector for 2.5D top-down parallax.
    var tiltParallax: SIMD2<Float>
}

/// Simulates gravity-driven liquid sloshing, inertia, damping, and 2.5D orientation blending.
final class LiquidSimulation {
    let volumeSolver: VolumeSolver

    // Spring-damper state for the effective gravity/slosh direction
    private var sloshVec = SIMD2<Float>(0, -1)
    private var sloshVel = SIMD2<Float>(0, 0)
    private var prevGravity2D = SIMD2<Float>(0, -1)

    private var smoothedFlatness: Float = 0
    private var waveAmp: Float = 0
    private var wavePhase: Float = 0
    private var smoothedFill: Float = 0.5

    init(halfWidth: Float = 0.42, halfHeight: Float = 0.72, cornerRadius: Float = 0.11) {
        self.volumeSolver = VolumeSolver(
            halfWidth: halfWidth,
            halfHeight: halfHeight,
            cornerRadius: cornerRadius
        )
    }

    func reset(fillFraction: Float) {
        sloshVec = SIMD2<Float>(0, -1)
        sloshVel = .zero
        prevGravity2D = SIMD2<Float>(0, -1)
        smoothedFlatness = 0
        waveAmp = 0
        wavePhase = 0
        smoothedFill = max(0, min(1, fillFraction))
    }

    /// Advances the liquid physics by `dt` seconds.
    /// - Parameters:
    ///   - gravity: Normalized 3D gravity vector in screen space (x: right, y: up, z: out of screen).
    ///   - userAccel: Linear acceleration in G's (from motion sensor) to excite sloshing.
    ///   - fillFraction: Actual battery level in [0, 1].
    ///   - viscosity: [0, 1] where 0 = watery, 1 = thick syrup.
    ///   - waveIntensity: [0, 1] multiplier for wave amplitude.
    ///   - reduceMotion: Accessibility flag; disables sloshing and waves when true.
    func step(
        dt: Float,
        gravity: SIMD3<Float>,
        userAccel: SIMD3<Float>,
        fillFraction: Float,
        viscosity: Float,
        waveIntensity: Float,
        reduceMotion: Bool
    ) -> LiquidRenderState {
        let clampedDt = max(1.0 / 240.0, min(1.0 / 20.0, dt))
        let targetFill = max(0, min(1, fillFraction))
        smoothedFill += (targetFill - smoothedFill) * min(1, clampedDt * 8.0)

        if reduceMotion {
            sloshVec = SIMD2<Float>(0, -1)
            sloshVel = .zero
            smoothedFlatness = 0
            waveAmp = 0
            let offset = volumeSolver.solvePlaneOffset(
                fillFraction: smoothedFill,
                downX: 0,
                downY: -1
            )
            return LiquidRenderState(
                downDirection: SIMD2<Float>(0, -1),
                planeOffset: offset,
                flatness: 0,
                waveAmplitude: 0,
                wavePhase: 0,
                fillFraction: smoothedFill,
                tiltParallax: .zero
            )
        }

        // Normalize 3D gravity
        let gLen = max(0.0001, simd_length(gravity))
        let gNorm = gravity / gLen

        // Flatness: 0 when upright/tilted, 1 when flat screen-up (or screen-down)
        let absGz = min(1.0, abs(gNorm.z))
        let rawFlatness = smoothstep(edge0: 0.52, edge1: 0.94, x: absGz)
        let flatRate = mix(a: 7.5, b: 3.2, t: viscosity)
        smoothedFlatness += (rawFlatness - smoothedFlatness) * min(1, clampedDt * flatRate)

        // In-plane gravity target
        let g2D = SIMD2<Float>(gNorm.x, gNorm.y)
        let g2DLen = simd_length(g2D)
        let targetDown: SIMD2<Float>
        if g2DLen > 0.08 {
            targetDown = g2D / g2DLen
        } else {
            // Near-flat: keep previous in-plane direction smoothly
            targetDown = sloshVec
        }

        // Viscosity governs spring stiffness and damping
        let stiffness = mix(a: 42.0, b: 14.0, t: viscosity)
        let damping = mix(a: 3.8, b: 9.5, t: viscosity)

        // Lateral acceleration excites slosh
        let lateralImpulse = SIMD2<Float>(-userAccel.x, -userAccel.y) * mix(a: 18.0, b: 6.0, t: viscosity)
        let springForce = (targetDown - sloshVec) * stiffness
        let accel = springForce + lateralImpulse - sloshVel * damping

        sloshVel += accel * clampedDt
        sloshVec += sloshVel * clampedDt

        let sLen = simd_length(sloshVec)
        if sLen > 0.0001 {
            sloshVec /= sLen
        } else {
            sloshVec = SIMD2<Float>(0, -1)
        }

        // Excite surface waves from gravity change + slosh velocity + user accel
        let gravityDelta = simd_length(g2D - prevGravity2D) / clampedDt
        prevGravity2D = g2D
        let motionEnergy = simd_length(sloshVel) * 0.45 + simd_length(SIMD2<Float>(userAccel.x, userAccel.y)) * 0.65 + gravityDelta * 0.12
        let targetWave = min(0.065, motionEnergy * 0.018 * (0.25 + 1.15 * waveIntensity) * (1.0 - 0.55 * viscosity))
        let waveAttack = min(1.0, clampedDt * 10.0)
        let waveDecay = exp(-clampedDt * mix(a: 1.6, b: 4.5, t: viscosity))
        waveAmp = max(targetWave * waveAttack + waveAmp * (1 - waveAttack), waveAmp * waveDecay)

        // Gentle baseline simmer when flat
        let flatSimmer = smoothedFlatness * 0.008 * (0.3 + 0.7 * waveIntensity)
        let effectiveWave = max(waveAmp, flatSimmer)

        let waveSpeed = mix(a: 6.8, b: 2.6, t: viscosity)
        wavePhase += clampedDt * waveSpeed
        if wavePhase > Float.pi * 200 {
            wavePhase.formTruncatingRemainder(dividingBy: Float.pi * 2)
        }

        let offset = volumeSolver.solvePlaneOffset(
            fillFraction: smoothedFill,
            downX: sloshVec.x,
            downY: sloshVec.y
        )

        return LiquidRenderState(
            downDirection: sloshVec,
            planeOffset: offset,
            flatness: smoothedFlatness,
            waveAmplitude: effectiveWave,
            wavePhase: wavePhase,
            fillFraction: smoothedFill,
            tiltParallax: SIMD2<Float>(gNorm.x, gNorm.y)
        )
    }

    private func smoothstep(edge0: Float, edge1: Float, x: Float) -> Float {
        let t = max(0, min(1, (x - edge0) / (edge1 - edge0)))
        return t * t * (3 - 2 * t)
    }

    private func mix(a: Float, b: Float, t: Float) -> Float {
        a + (b - a) * t
    }
}
