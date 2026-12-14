import Foundation
import simd

struct LiquidBubble: Identifiable {
    let id: UInt64
    /// Position in normalized vessel space: x in [-halfW, halfW], y in [-halfH, halfH]
    var position: SIMD2<Float>
    var velocity: SIMD2<Float>
    var radius: Float
    /// 0..1 lifecycle progress (used in flat mode for expansion/burst)
    var age: Float
    var maxAge: Float
    var wobblePhase: Float
    /// 1.0 = vertical rising bubble, 0.0 = flat surface expanding bubble (blended continuously)
    var opacity: Float
}

struct SurfaceRipple {
    var center: SIMD2<Float>
    var radius: Float
    var maxRadius: Float
    var alpha: Float
}

enum BubbleEvent {
    case chargingConnected
    case chargingDisconnected
    case subtlePop
}

/// Manages orientation-dependent bubbles, charging eruption, unplugging farewell,
/// and lava-lamp merge/divide behavior.
///
/// STRICT RULE: Sustained bubbling is permitted ONLY when `chargingState.isActivelyCharging` is true.
final class BubbleEngine {
    private(set) var bubbles: [LiquidBubble] = []
    private(set) var ripples: [SurfaceRipple] = []

    private var nextID: UInt64 = 1
    private var prevChargingState: ChargingState = .unplugged
    private var spawnAccumulator: Float = 0
    private var farewellRemaining: Float = 0
    private var eruptionRemaining: Float = 0
    private var hasInitializedState = false

    let maxBubbles = 48
    let maxRipples = 18

    /// Updates charging state and triggers one-time eruption or farewell animations.
    func updateChargingState(_ newState: ChargingState) -> BubbleEvent? {
        if !hasInitializedState {
            hasInitializedState = true
            prevChargingState = newState
            if newState.isActivelyCharging {
                // Start calm sustained bubbling without big eruption on cold launch
                eruptionRemaining = 0.4
            }
            return nil
        }

        guard newState != prevChargingState else { return nil }
        let oldState = prevChargingState
        prevChargingState = newState

        // Transition into active charging -> playful eruption from charging port
        if newState.isActivelyCharging && !oldState.isActivelyCharging {
            eruptionRemaining = 1.4
            farewellRemaining = 0
            spawnEruptionBurst()
            return .chargingConnected
        }

        // Transition from connected/charging to unplugged -> brief farewell flurry
        if newState == .unplugged && oldState.isExternalPowerConnected {
            farewellRemaining = 1.1
            eruptionRemaining = 0
            spawnFarewellFlurry()
            return .chargingDisconnected
        }

        // Connected but full or not charging: stop spawning immediately
        if !newState.isActivelyCharging {
            eruptionRemaining = 0
        }
        return nil
    }

    func step(
        dt: Float,
        chargingState: ChargingState,
        liquidState: LiquidRenderState,
        volumeSolver: VolumeSolver,
        viscosity: Float,
        bubbleDensity: Float,
        bubbleSize: Float,
        reduceMotion: Bool
    ) -> BubbleEvent? {
        let clampedDt = max(1.0 / 240.0, min(1.0 / 20.0, dt))
        var emittedEvent = updateChargingState(chargingState)

        if reduceMotion {
            bubbles.removeAll()
            ripples.removeAll()
            farewellRemaining = 0
            eruptionRemaining = 0
            return emittedEvent
        }

        if eruptionRemaining > 0 {
            eruptionRemaining = max(0, eruptionRemaining - clampedDt)
        }
        if farewellRemaining > 0 {
            farewellRemaining = max(0, farewellRemaining - clampedDt)
        }

        let isActivelyCharging = chargingState.isActivelyCharging
        let canSpawnSustained = isActivelyCharging && liquidState.fillFraction > 0.02

        // Spawn sustained bubbles ONLY when actively charging
        if canSpawnSustained {
            let densityRate = 2.0 + bubbleDensity * 14.0
            let eruptionBoost: Float = eruptionRemaining > 0 ? 18.0 : 0.0
            let rate = (densityRate + eruptionBoost) * (1.0 - 0.45 * viscosity)
            spawnAccumulator += clampedDt * rate

            let adaptiveCap = Int(Float(maxBubbles) * (0.35 + 0.65 * bubbleDensity))
            while spawnAccumulator >= 1.0 && bubbles.count < adaptiveCap {
                spawnAccumulator -= 1.0
                spawnBubble(
                    liquidState: liquidState,
                    volumeSolver: volumeSolver,
                    bubbleSize: bubbleSize,
                    fromPort: eruptionRemaining > 0
                )
            }
        } else {
            spawnAccumulator = 0
        }

        // If not actively charging and farewell is over, clear any leftover bubbles cleanly
        if !isActivelyCharging && farewellRemaining <= 0 && !bubbles.isEmpty {
            for i in bubbles.indices {
                bubbles[i].opacity -= clampedDt * 4.0
            }
            bubbles.removeAll { $0.opacity <= 0.02 }
        }

        // Advance bubbles
        let riseSpeedBase = (0.28 + 0.22 * (1.0 - viscosity))
        let upDir = -liquidState.downDirection
        let flatness = liquidState.flatness

        var indicesToRemove: [Int] = []
        for i in bubbles.indices {
            bubbles[i].age += clampedDt
            bubbles[i].wobblePhase += clampedDt * (4.5 - 2.5 * viscosity)

            // Vertical motion (attenuated by flatness)
            let verticalWeight = 1.0 - flatness
            let wobble = sin(bubbles[i].wobblePhase) * 0.06 * (1.0 - 0.6 * viscosity)
            let perp = SIMD2<Float>(-upDir.y, upDir.x)
            let targetVel = upDir * (riseSpeedBase * (0.7 + bubbles[i].radius * 12.0)) + perp * wobble

            bubbles[i].velocity += (targetVel - bubbles[i].velocity) * min(1, clampedDt * 5.0)
            bubbles[i].position += bubbles[i].velocity * clampedDt * (0.15 + 0.85 * verticalWeight)

            // Flat mode: expand gently & burst with circular ripple
            if flatness > 0.2 {
                bubbles[i].radius += clampedDt * 0.008 * flatness * (1.0 - 0.5 * viscosity)
            }

            // Check if bubble reached surface or aged out or left vessel
            let proj = simd_dot(bubbles[i].position, liquidState.downDirection)
            let outsideVessel = volumeSolver.signedDistance(x: bubbles[i].position.x, y: bubbles[i].position.y) > -bubbles[i].radius * 0.5
            let reachedSurface = proj < liquidState.planeOffset + bubbles[i].radius * 0.5
            let agedOut = bubbles[i].age >= bubbles[i].maxAge

            if (verticalWeight > 0.3 && reachedSurface) || outsideVessel || agedOut {
                // Spawn surface ripple when flat or reaching surface
                if flatness > 0.25 && ripples.count < maxRipples {
                    ripples.append(SurfaceRipple(
                        center: bubbles[i].position,
                        radius: bubbles[i].radius * 0.8,
                        maxRadius: bubbles[i].radius * (3.2 + 2.5 * flatness),
                        alpha: 0.65 * flatness
                    ))
                    if emittedEvent == nil && isActivelyCharging && Float.random(in: 0...1) < 0.14 {
                        emittedEvent = .subtlePop
                    }
                }
                indicesToRemove.append(i)
            }
        }

        for idx in indicesToRemove.reversed() {
            bubbles.remove(at: idx)
        }

        // Lava-lamp merge and divide (only when actively charging)
        if isActivelyCharging && bubbles.count >= 2 {
            performLavaLampMergeAndDivide(viscosity: viscosity, bubbleSize: bubbleSize)
        }

        // Advance ripples
        for i in ripples.indices {
            ripples[i].radius += clampedDt * (0.14 + 0.08 * (1.0 - viscosity))
            ripples[i].alpha -= clampedDt * 0.85
        }
        ripples.removeAll { $0.alpha <= 0.01 || $0.radius >= $0.maxRadius }

        return emittedEvent
    }

    private func spawnEruptionBurst() {
        let count = 16
        for i in 0..<count {
            let spreadX = Float.random(in: -0.14...0.14)
            let y = -0.66 + Float.random(in: 0...0.08)
            let b = LiquidBubble(
                id: nextBubbleID(),
                position: SIMD2<Float>(spreadX, y),
                velocity: SIMD2<Float>(spreadX * 1.4, Float.random(in: 0.35...0.75)),
                radius: Float.random(in: 0.014...0.036),
                age: 0,
                maxAge: Float.random(in: 1.2...2.2),
                wobblePhase: Float(i) * 0.7,
                opacity: 1.0
            )
            bubbles.append(b)
        }
    }

    private func spawnFarewellFlurry() {
        let count = 12
        for i in 0..<count {
            let x = Float.random(in: -0.32...0.32)
            let y = Float.random(in: -0.55...0.20)
            let b = LiquidBubble(
                id: nextBubbleID(),
                position: SIMD2<Float>(x, y),
                velocity: SIMD2<Float>(Float.random(in: -0.06...0.06), Float.random(in: 0.25...0.55)),
                radius: Float.random(in: 0.012...0.028),
                age: 0,
                maxAge: Float.random(in: 0.65...1.05),
                wobblePhase: Float(i) * 0.9,
                opacity: 0.95
            )
            bubbles.append(b)
        }
    }

    private func spawnBubble(
        liquidState: LiquidRenderState,
        volumeSolver: VolumeSolver,
        bubbleSize: Float,
        fromPort: Bool
    ) {
        let baseR = 0.010 + bubbleSize * 0.024
        let r = baseR * Float.random(in: 0.65...1.35)

        let pos: SIMD2<Float>
        if fromPort {
            pos = SIMD2<Float>(Float.random(in: -0.10...0.10), -volumeSolver.halfHeight + 0.05)
        } else if liquidState.flatness > 0.6 {
            // Flat mode: emerge across the liquid cross-section
            pos = SIMD2<Float>(
                Float.random(in: -(volumeSolver.halfWidth - 0.05)...(volumeSolver.halfWidth - 0.05)),
                Float.random(in: -(volumeSolver.halfHeight - 0.05)...(volumeSolver.halfHeight - 0.05))
            )
        } else {
            // Vertical/tilted: spawn near the gravity-bottom of the liquid
            let x = Float.random(in: -(volumeSolver.halfWidth - 0.04)...(volumeSolver.halfWidth - 0.04))
            let y = Float.random(in: -(volumeSolver.halfHeight - 0.04)...(volumeSolver.halfHeight - 0.04))
            let candidate = SIMD2<Float>(x, y)
            let proj = simd_dot(candidate, liquidState.downDirection)
            if proj < liquidState.planeOffset + 0.04 {
                // Push toward bottom along downDirection
                pos = candidate + liquidState.downDirection * (liquidState.planeOffset - proj + 0.14)
            } else {
                pos = candidate
            }
        }

        guard volumeSolver.signedDistance(x: pos.x, y: pos.y) < -r else { return }

        bubbles.append(LiquidBubble(
            id: nextBubbleID(),
            position: pos,
            velocity: SIMD2<Float>(0, 0.08),
            radius: r,
            age: 0,
            maxAge: Float.random(in: 1.5...3.4),
            wobblePhase: Float.random(in: 0...(Float.pi * 2)),
            opacity: 1.0
        ))
    }

    private func performLavaLampMergeAndDivide(viscosity: Float, bubbleSize: Float) {
        let mergeDistFactor: Float = 1.15
        var merged = false

        // Merge: check a small subset to keep O(N) light
        outer: for i in 0..<(bubbles.count - 1) {
            for j in (i + 1)..<bubbles.count {
                let d = simd_distance(bubbles[i].position, bubbles[j].position)
                let threshold = (bubbles[i].radius + bubbles[j].radius) * mergeDistFactor
                if d < threshold && bubbles[i].radius < 0.055 && bubbles[j].radius < 0.055 {
                    let r1 = bubbles[i].radius
                    let r2 = bubbles[j].radius
                    let combinedR = sqrt(r1 * r1 + r2 * r2)
                    bubbles[i].radius = min(0.06, combinedR)
                    bubbles[i].position = (bubbles[i].position * r1 + bubbles[j].position * r2) / (r1 + r2)
                    bubbles.remove(at: j)
                    merged = true
                    break outer
                }
            }
        }

        // Divide: occasionally split an oversized bubble
        if !merged && bubbles.count < maxBubbles - 1 {
            let splitThreshold = 0.036 + bubbleSize * 0.016
            if let idx = bubbles.firstIndex(where: { $0.radius > splitThreshold && $0.age > 0.45 }) {
                let splitChance = 0.025 * (1.0 - 0.5 * viscosity)
                if Float.random(in: 0...1) < splitChance {
                    let parent = bubbles[idx]
                    let childR = parent.radius * 0.707
                    let offset = SIMD2<Float>(childR * 0.85, 0)
                    bubbles[idx].radius = childR
                    bubbles[idx].position = parent.position - offset
                    bubbles.append(LiquidBubble(
                        id: nextBubbleID(),
                        position: parent.position + offset,
                        velocity: parent.velocity + SIMD2<Float>(0.03, 0.02),
                        radius: childR,
                        age: 0.1,
                        maxAge: parent.maxAge,
                        wobblePhase: parent.wobblePhase + 1.5,
                        opacity: parent.opacity
                    ))
                }
            }
        }
    }

    private func nextBubbleID() -> UInt64 {
        defer { nextID += 1 }
        return nextID
    }
}
