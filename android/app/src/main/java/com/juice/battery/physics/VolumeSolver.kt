package com.juice.battery.physics

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Computes the exact signed plane offset along (downX, downY) so that the submerged
 * area inside a rounded-rectangle vessel equals fillFraction * totalArea.
 */
class VolumeSolver(
    val halfWidth: Float = 0.42f,
    val halfHeight: Float = 0.72f,
    val cornerRadius: Float = 0.11f
) {
    fun signedDistance(x: Float, y: Float): Float {
        val qx = abs(x) - (halfWidth - cornerRadius)
        val qy = abs(y) - (halfHeight - cornerRadius)
        val outX = max(qx, 0f)
        val outY = max(qy, 0f)
        return hypot(outX, outY) + min(max(qx, qy), 0f) - cornerRadius
    }

    fun solvePlaneOffset(fillFraction: Float, downX: Float, downY: Float): Float {
        val clampedFill = fillFraction.coerceIn(0f, 1f)
        val maxProj = abs(downX) * halfWidth + abs(downY) * halfHeight
        if (clampedFill <= 0.0001f) return maxProj + 0.02f
        if (clampedFill >= 0.9999f) return -maxProj - 0.02f

        val cols = 16
        val rows = 24
        val dx = (2f * halfWidth) / cols
        val dy = (2f * halfHeight) / rows

        var insideCount = 0
        for (r in 0 until rows) {
            val y = -halfHeight + (r + 0.5f) * dy
            for (c in 0 until cols) {
                val x = -halfWidth + (c + 0.5f) * dx
                if (signedDistance(x, y) <= 0f) {
                    insideCount++
                }
            }
        }
        if (insideCount == 0) return 0f
        val targetCount = clampedFill * insideCount

        var lo = -maxProj
        var hi = maxProj
        for (iter in 0 until 12) {
            val mid = 0.5f * (lo + hi)
            var submerged = 0
            for (r in 0 until rows) {
                val y = -halfHeight + (r + 0.5f) * dy
                for (c in 0 until cols) {
                    val x = -halfWidth + (c + 0.5f) * dx
                    if (signedDistance(x, y) <= 0f) {
                        val proj = x * downX + y * downY
                        if (proj >= mid) {
                            submerged++
                        }
                    }
                }
            }
            if (submerged > targetCount) {
                lo = mid
            } else {
                hi = mid
            }
        }
        return 0.5f * (lo + hi)
    }
}
