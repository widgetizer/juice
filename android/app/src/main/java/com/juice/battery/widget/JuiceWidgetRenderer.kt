package com.juice.battery.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader

object JuiceWidgetRenderer {
    /**
     * Renders a horizontal 2x1 transparent glass battery vessel with liquid filling left-to-right.
     */
    fun renderHorizontalVessel(
        widthPx: Int,
        heightPx: Int,
        fillFraction: Float,
        liquidColorArgb: Int
    ): Bitmap {
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        val pad = 4f
        val capW = w * 0.045f
        val capH = h * 0.34f
        val capTop = (h - capH) * 0.5f

        // Terminal cap on right side
        val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(145, 225, 235, 248)
        }
        canvas.drawRoundRect(
            RectF(w - pad - capW, capTop, w - pad, capTop + capH),
            6f,
            6f,
            capPaint
        )

        val bodyRight = w - pad - capW - 4f
        val bodyRect = RectF(pad, pad, bodyRight, h - pad)
        val corner = h * 0.24f

        // Subtle translucent glass interior
        val cavityPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(48, 16, 22, 34)
        }
        canvas.drawRoundRect(bodyRect, corner, corner, cavityPaint)

        val clamped = fillFraction.coerceIn(0f, 1f)
        if (clamped > 0.01f) {
            val innerRect = RectF(
                bodyRect.left + 4f,
                bodyRect.top + 4f,
                bodyRect.right - 4f,
                bodyRect.bottom - 4f
            )
            val clipPath = Path().apply {
                addRoundRect(innerRect, corner * 0.85f, corner * 0.85f, Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(clipPath)

            val fillRight = innerRect.left + innerRect.width() * clamped
            val darkColor = Color.rgb(
                (Color.red(liquidColorArgb) * 0.55f).toInt(),
                (Color.green(liquidColorArgb) * 0.55f).toInt(),
                (Color.blue(liquidColorArgb) * 0.55f).toInt()
            )
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    innerRect.left, 0f, fillRight, 0f,
                    darkColor, liquidColorArgb, Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(innerRect.left, innerRect.top, fillRight, innerRect.bottom, fillPaint)

            // Meniscus highlight along the liquid edge
            val meniscusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(175, 255, 255, 255)
                strokeWidth = 3f
            }
            canvas.drawLine(fillRight, innerRect.top, fillRight, innerRect.bottom, meniscusPaint)
            canvas.restore()
        }

        // Top glass specular reflection streak
        val streakY = bodyRect.top + bodyRect.height() * 0.22f
        val streakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(52, 255, 255, 255)
            strokeWidth = 4f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(bodyRect.left + 18f, streakY, bodyRect.right - 18f, streakY, streakPaint)

        // Crisp outer glass rim
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.argb(165, 225, 236, 250)
        }
        canvas.drawRoundRect(bodyRect, corner, corner, rimPaint)

        return bmp
    }
}
