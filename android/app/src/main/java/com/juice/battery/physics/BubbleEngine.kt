package com.juice.battery.physics

import com.juice.battery.sensors.ChargingState
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class LiquidBubble(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var radius: Float,
    var age: Float,
    val maxAge: Float,
    var wobblePhase: Float,
    var opacity: Float
)

data class SurfaceRipple(
    val centerX: Float,
    val centerY: Float,
    var radius: Float,
    val maxRadius: Float,
    var alpha: Float
)

enum class BubbleEvent {
    CHARGING_CONNECTED,
    CHARGING_DISCONNECTED,
    SUBTLE_POP
}

class BubbleEngine {
    val bubbles = mutableListOf<LiquidBubble>()
    val ripples = mutableListOf<SurfaceRipple>()

    private var prevChargingState = ChargingState.UNPLUGGED
    private var hasInitializedState = false
    private var spawnAccumulator = 0f
    private var eruptionRemaining = 0f
    private var farewellRemaining = 0f

    val maxBubbles = 48
    val maxRipples = 18

    fun updateChargingState(newState: ChargingState): BubbleEvent? {
        if (!hasInitializedState) {
            hasInitializedState = true
            prevChargingState = newState
            if (newState.isActivelyCharging) {
                eruptionRemaining = 0.4f
            }
            return null
        }
        if (newState == prevChargingState) return null
        val oldState = prevChargingState
        prevChargingState = newState

        if (newState.isActivelyCharging && !oldState.isActivelyCharging) {
            eruptionRemaining = 1.4f
            farewellRemaining = 0f
            spawnEruptionBurst()
            return BubbleEvent.CHARGING_CONNECTED
        }

        if (newState == ChargingState.UNPLUGGED && oldState.isExternalPowerConnected) {
            farewellRemaining = 1.1f
            eruptionRemaining = 0f
            spawnFarewellFlurry()
            return BubbleEvent.CHARGING_DISCONNECTED
        }

        if (!newState.isActivelyCharging) {
            eruptionRemaining = 0f
        }
        return null
    }

    fun step(
        dt: Float,
        chargingState: ChargingState,
        liquidState: LiquidRenderState,
        volumeSolver: VolumeSolver,
        viscosity: Float,
        bubbleDensity: Float,
        bubbleSize: Float,
        reduceMotion: Boolean
    ): BubbleEvent? {
        val clampedDt = dt.coerceIn(1f / 240f, 1f / 20f)
        var emittedEvent = updateChargingState(chargingState)

        if (reduceMotion) {
            bubbles.clear()
            ripples.clear()
            eruptionRemaining = 0f
            farewellRemaining = 0f
            return emittedEvent
        }

        if (eruptionRemaining > 0f) eruptionRemaining = max(0f, eruptionRemaining - clampedDt)
        if (farewellRemaining > 0f) farewellRemaining = max(0f, farewellRemaining - clampedDt)

        val isActivelyCharging = chargingState.isActivelyCharging
        val canSpawnSustained = isActivelyCharging && liquidState.fillFraction > 0.02f

        if (canSpawnSustained) {
            val densityRate = 2f + bubbleDensity * 14f
            val eruptionBoost = if (eruptionRemaining > 0f) 18f else 0f
            val rate = (densityRate + eruptionBoost) * (1f - 0.45f * viscosity)
            spawnAccumulator += clampedDt * rate

            val adaptiveCap = (maxBubbles * (0.35f + 0.65f * bubbleDensity)).toInt()
            while (spawnAccumulator >= 1f && bubbles.size < adaptiveCap) {
                spawnAccumulator -= 1f
                spawnBubble(liquidState, volumeSolver, bubbleSize, eruptionRemaining > 0f)
            }
        } else {
            spawnAccumulator = 0f
        }

        if (!isActivelyCharging && farewellRemaining <= 0f && bubbles.isNotEmpty()) {
            val it = bubbles.iterator()
            while (it.hasNext()) {
                val b = it.next()
                b.opacity -= clampedDt * 4f
                if (b.opacity <= 0.02f) it.remove()
            }
        }

        val riseSpeedBase = 0.28f + 0.22f * (1f - viscosity)
        val upX = -liquidState.downX
        val upY = -liquidState.downY
        val flatness = liquidState.flatness
        val verticalWeight = 1f - flatness

        val toRemove = mutableListOf<Int>()
        for (i in bubbles.indices) {
            val b = bubbles[i]
            b.age += clampedDt
            b.wobblePhase += clampedDt * (4.5f - 2.5f * viscosity)

            val wobble = sin(b.wobblePhase) * 0.06f * (1f - 0.6f * viscosity)
            val perpX = -upY
            val perpY = upX
            val speed = riseSpeedBase * (0.7f + b.radius * 12f)
            val targetVx = upX * speed + perpX * wobble
            val targetVy = upY * speed + perpY * wobble

            val lerp = min(1f, clampedDt * 5f)
            b.vx += (targetVx - b.vx) * lerp
            b.vy += (targetVy - b.vy) * lerp
            val moveScale = clampedDt * (0.15f + 0.85f * verticalWeight)
            b.x += b.vx * moveScale
            b.y += b.vy * moveScale

            if (flatness > 0.2f) {
                b.radius += clampedDt * 0.008f * flatness * (1f - 0.5f * viscosity)
            }

            val proj = b.x * liquidState.downX + b.y * liquidState.downY
            val outsideVessel = volumeSolver.signedDistance(b.x, b.y) > -b.radius * 0.5f
            val reachedSurface = proj < liquidState.planeOffset + b.radius * 0.5f
            val agedOut = b.age >= b.maxAge

            if ((verticalWeight > 0.3f && reachedSurface) || outsideVessel || agedOut) {
                if (flatness > 0.25f && ripples.size < maxRipples) {
                    ripples.add(
                        SurfaceRipple(
                            centerX = b.x,
                            centerY = b.y,
                            radius = b.radius * 0.8f,
                            maxRadius = b.radius * (3.2f + 2.5f * flatness),
                            alpha = 0.65f * flatness
                        )
                    )
                    if (emittedEvent == null && isActivelyCharging && Random.nextFloat() < 0.14f) {
                        emittedEvent = BubbleEvent.SUBTLE_POP
                    }
                }
                toRemove.add(i)
            }
        }

        for (idx in toRemove.asReversed()) {
            bubbles.removeAt(idx)
        }

        if (isActivelyCharging && bubbles.size >= 2) {
            performLavaLampMergeAndDivide(viscosity, bubbleSize)
        }

        val rippleIt = ripples.iterator()
        while (rippleIt.hasNext()) {
            val r = rippleIt.next()
            r.radius += clampedDt * (0.14f + 0.08f * (1f - viscosity))
            r.alpha -= clampedDt * 0.85f
            if (r.alpha <= 0.01f || r.radius >= r.maxRadius) {
                rippleIt.remove()
            }
        }

        return emittedEvent
    }

    private fun spawnEruptionBurst() {
        for (i in 0 until 16) {
            val spreadX = Random.nextFloat() * 0.28f - 0.14f
            val y = -0.66f + Random.nextFloat() * 0.08f
            bubbles.add(
                LiquidBubble(
                    x = spreadX,
                    y = y,
                    vx = spreadX * 1.4f,
                    vy = 0.35f + Random.nextFloat() * 0.40f,
                    radius = 0.014f + Random.nextFloat() * 0.022f,
                    age = 0f,
                    maxAge = 1.2f + Random.nextFloat() * 1.0f,
                    wobblePhase = i * 0.7f,
                    opacity = 1f
                )
            )
        }
    }

    private fun spawnFarewellFlurry() {
        for (i in 0 until 12) {
            val x = Random.nextFloat() * 0.64f - 0.32f
            val y = Random.nextFloat() * 0.75f - 0.55f
            bubbles.add(
                LiquidBubble(
                    x = x,
                    y = y,
                    vx = Random.nextFloat() * 0.12f - 0.06f,
                    vy = 0.25f + Random.nextFloat() * 0.30f,
                    radius = 0.012f + Random.nextFloat() * 0.016f,
                    age = 0f,
                    maxAge = 0.65f + Random.nextFloat() * 0.40f,
                    wobblePhase = i * 0.9f,
                    opacity = 0.95f
                )
            )
        }
    }

    private fun spawnBubble(
        liquidState: LiquidRenderState,
        volumeSolver: VolumeSolver,
        bubbleSize: Float,
        fromPort: Boolean
    ) {
        val baseR = 0.010f + bubbleSize * 0.024f
        val r = baseR * (0.65f + Random.nextFloat() * 0.70f)

        var x: Float
        var y: Float
        if (fromPort) {
            x = Random.nextFloat() * 0.20f - 0.10f
            y = -volumeSolver.halfHeight + 0.05f
        } else if (liquidState.flatness > 0.6f) {
            x = (Random.nextFloat() * 2f - 1f) * (volumeSolver.halfWidth - 0.05f)
            y = (Random.nextFloat() * 2f - 1f) * (volumeSolver.halfHeight - 0.05f)
        } else {
            x = (Random.nextFloat() * 2f - 1f) * (volumeSolver.halfWidth - 0.04f)
            y = (Random.nextFloat() * 2f - 1f) * (volumeSolver.halfHeight - 0.04f)
            val proj = x * liquidState.downX + y * liquidState.downY
            if (proj < liquidState.planeOffset + 0.04f) {
                val shift = liquidState.planeOffset - proj + 0.14f
                x += liquidState.downX * shift
                y += liquidState.downY * shift
            }
        }

        if (volumeSolver.signedDistance(x, y) >= -r) return

        bubbles.add(
            LiquidBubble(
                x = x,
                y = y,
                vx = 0f,
                vy = 0.08f,
                radius = r,
                age = 0f,
                maxAge = 1.5f + Random.nextFloat() * 1.9f,
                wobblePhase = Random.nextFloat() * (PI * 2.0).toFloat(),
                opacity = 1f
            )
        )
    }

    private fun performLavaLampMergeAndDivide(viscosity: Float, bubbleSize: Float) {
        val mergeDistFactor = 1.15f
        var merged = false
        outer@ for (i in 0 until bubbles.size - 1) {
            for (j in i + 1 until bubbles.size) {
                val b1 = bubbles[i]
                val b2 = bubbles[j]
                val d = hypot(b1.x - b2.x, b1.y - b2.y)
                if (d < (b1.radius + b2.radius) * mergeDistFactor && b1.radius < 0.055f && b2.radius < 0.055f) {
                    val r1 = b1.radius
                    val r2 = b2.radius
                    b1.radius = min(0.06f, sqrt(r1 * r1 + r2 * r2))
                    b1.x = (b1.x * r1 + b2.x * r2) / (r1 + r2)
                    b1.y = (b1.y * r1 + b2.y * r2) / (r1 + r2)
                    bubbles.removeAt(j)
                    merged = true
                    break@outer
                }
            }
        }

        if (!merged && bubbles.size < maxBubbles - 1) {
            val splitThreshold = 0.036f + bubbleSize * 0.016f
            val parent = bubbles.firstOrNull { it.radius > splitThreshold && it.age > 0.45f }
            if (parent != null && Random.nextFloat() < 0.025f * (1f - 0.5f * viscosity)) {
                val childR = parent.radius * 0.707f
                val offset = childR * 0.85f
                parent.radius = childR
                parent.x -= offset
                bubbles.add(
                    LiquidBubble(
                        x = parent.x + offset * 2f,
                        y = parent.y,
                        vx = parent.vx + 0.03f,
                        vy = parent.vy + 0.02f,
                        radius = childR,
                        age = 0.1f,
                        maxAge = parent.maxAge,
                        wobblePhase = parent.wobblePhase + 1.5f,
                        opacity = parent.opacity
                    )
                )
            }
        }
    }
}
