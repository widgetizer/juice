import XCTest
import simd
@testable import JUICE

final class LiquidPhysicsAndBubbleTests: XCTestCase {
    func testVolumeSolverMaintainsConstantVolumeAcrossAngles() {
        let solver = VolumeSolver(halfWidth: 0.42, halfHeight: 0.72, cornerRadius: 0.11)
        let fill: Float = 0.58

        let angles: [Float] = [0, 0.4, 0.9, Float.pi / 2, 2.2, Float.pi]
        for angle in angles {
            let downX = sin(angle)
            let downY = -cos(angle)
            let offset = solver.solvePlaneOffset(fillFraction: fill, downX: downX, downY: downY)

            // Verify actual submerged area fraction via high-res grid
            let cols = 48
            let rows = 64
            var inside = 0
            var submerged = 0
            for r in 0..<rows {
                let y = -solver.halfHeight + (Float(r) + 0.5) * (2 * solver.halfHeight / Float(rows))
                for c in 0..<cols {
                    let x = -solver.halfWidth + (Float(c) + 0.5) * (2 * solver.halfWidth / Float(cols))
                    if solver.signedDistance(x: x, y: y) <= 0 {
                        inside += 1
                        if (x * downX + y * downY) >= offset {
                            submerged += 1
                        }
                    }
                }
            }
            let measuredFill = Float(submerged) / Float(inside)
            XCTAssertEqual(measuredFill, fill, accuracy: 0.025, "Volume drifted at angle \(angle)")
        }
    }

    func testLiquidSimulationFlatnessAndReduceMotion() {
        let sim = LiquidSimulation()
        sim.reset(fillFraction: 0.65)

        // Step toward flat screen-up orientation
        var state = sim.step(
            dt: 0.016,
            gravity: SIMD3<Float>(0, 0, -1),
            userAccel: .zero,
            fillFraction: 0.65,
            viscosity: 0.2,
            waveIntensity: 0.8,
            reduceMotion: false
        )
        for _ in 0..<120 {
            state = sim.step(
                dt: 0.016,
                gravity: SIMD3<Float>(0, 0, -1),
                userAccel: .zero,
                fillFraction: 0.65,
                viscosity: 0.2,
                waveIntensity: 0.8,
                reduceMotion: false
            )
        }
        XCTAssertGreaterThan(state.flatness, 0.95)

        // Reduce motion snaps to upright and zeros waves
        let reduced = sim.step(
            dt: 0.016,
            gravity: SIMD3<Float>(0.5, 0.2, -0.8),
            userAccel: SIMD3<Float>(1, 1, 0),
            fillFraction: 0.65,
            viscosity: 0.2,
            waveIntensity: 0.8,
            reduceMotion: true
        )
        XCTAssertEqual(reduced.flatness, 0)
        XCTAssertEqual(reduced.waveAmplitude, 0)
        XCTAssertEqual(reduced.downDirection.y, -1, accuracy: 0.001)
    }

    func testBubblesOnlySustainedDuringActiveCharging() {
        let sim = LiquidSimulation()
        let engine = BubbleEngine()
        let upright = LiquidRenderState(
            downDirection: SIMD2<Float>(0, -1),
            planeOffset: 0.0,
            flatness: 0.0,
            waveAmplitude: 0.01,
            wavePhase: 0,
            fillFraction: 0.70,
            tiltParallax: .zero
        )

        // Unplugged -> 0 bubbles
        for _ in 0..<30 {
            _ = engine.step(
                dt: 0.016,
                chargingState: .unplugged,
                liquidState: upright,
                volumeSolver: sim.volumeSolver,
                viscosity: 0.3,
                bubbleDensity: 0.8,
                bubbleSize: 0.5,
                reduceMotion: false
            )
        }
        XCTAssertTrue(engine.bubbles.isEmpty)

        // Connected but full -> 0 bubbles
        for _ in 0..<30 {
            _ = engine.step(
                dt: 0.016,
                chargingState: .connectedFull,
                liquidState: upright,
                volumeSolver: sim.volumeSolver,
                viscosity: 0.3,
                bubbleDensity: 0.8,
                bubbleSize: 0.5,
                reduceMotion: false
            )
        }
        XCTAssertTrue(engine.bubbles.isEmpty)

        // Connected not charging -> 0 bubbles
        for _ in 0..<30 {
            _ = engine.step(
                dt: 0.016,
                chargingState: .connectedNotCharging,
                liquidState: upright,
                volumeSolver: sim.volumeSolver,
                viscosity: 0.3,
                bubbleDensity: 0.8,
                bubbleSize: 0.5,
                reduceMotion: false
            )
        }
        XCTAssertTrue(engine.bubbles.isEmpty)

        // Actively charging -> eruption + sustained bubbles
        let connectEvent = engine.step(
            dt: 0.016,
            chargingState: .activelyCharging,
            liquidState: upright,
            volumeSolver: sim.volumeSolver,
            viscosity: 0.3,
            bubbleDensity: 0.8,
            bubbleSize: 0.5,
            reduceMotion: false
        )
        XCTAssertEqual(connectEvent, .chargingConnected)
        XCTAssertFalse(engine.bubbles.isEmpty)

        // Unplugging -> farewell flurry event, then returns to tranquility
        let disconnectEvent = engine.step(
            dt: 0.016,
            chargingState: .unplugged,
            liquidState: upright,
            volumeSolver: sim.volumeSolver,
            viscosity: 0.3,
            bubbleDensity: 0.8,
            bubbleSize: 0.5,
            reduceMotion: false
        )
        XCTAssertEqual(disconnectEvent, .chargingDisconnected)
        XCTAssertFalse(engine.bubbles.isEmpty, "Farewell flurry should briefly show bubbles")

        // After 2 seconds unplugged, must return to complete tranquility
        for _ in 0..<130 {
            _ = engine.step(
                dt: 0.016,
                chargingState: .unplugged,
                liquidState: upright,
                volumeSolver: sim.volumeSolver,
                viscosity: 0.3,
                bubbleDensity: 0.8,
                bubbleSize: 0.5,
                reduceMotion: false
            )
        }
        XCTAssertTrue(engine.bubbles.isEmpty, "Must return to tranquility after farewell")
    }
}
