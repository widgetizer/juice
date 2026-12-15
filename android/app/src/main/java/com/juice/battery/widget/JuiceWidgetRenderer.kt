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
    fun renderBatteryVessel(
        widthPx: Int,
        heightPx: Int,
        fillFraction: Float,
        liquidColorArgb: Int
    ): Bitmap {
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        val capH = h * 0.07f
        val capW = w * 0.36f
        val capLeft = (w - capW) * 0.5f

        val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(130, 220, 230, 245)
        }
        canvas.drawRoundRect(RectF(capLeft, 0f, capLeft + capW, capH), 6f, 6f, capPaint)

        val bodyTop = capH + 4f
        val bodyRect = RectF(4f, bodyTop, w - 4f, h - 4f)
        val corner = w * 0.22f

        val cavityPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(35, 255, 255, 255)
        }
        canvas.drawRoundRect(bodyRect, corner, corner, cavityPaint)

        val clamped = fillFraction.coerceIn(0f, 1f)
        if (clamped > 0.01f) {
            val innerRect = RectF(bodyRect.left + 4f, bodyRect.top + 4f, bodyRect.right - 4f, bodyRect.bottom - 4f)
            val clipPath = Path().apply {
                addRoundRect(innerRect, corner * 0.85f, corner * 0.85f, Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(clipPath)

            val fillTop = innerRect.bottom - innerRect.height() * clamped
            val darkColor = Color.rgb(
                (Color.red(liquidColorArgb) * 0.55f).toInt(),
                (Color.green(liquidColorArgb) * 0.55f).toInt(),
                (Color.blue(liquidColorArgb) * 0.55f).toInt()
            )
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, fillTop, 0f, innerRect.bottom,
                    liquidColorArgb, darkColor, Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(innerRect.left, fillTop, innerRect.right, innerRect.bottom, fillPaint)

            // Meniscus highlight at liquid surface
            val meniscusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(170, 255, 255, 255)
                strokeWidth = 3f
            }
            canvas.drawLine(innerRect.left, fillTop, innerRect.right, fillTop, meniscusPaint)
            canvas.restore()
        }

        // Subtle left glass specular reflection streak
        val streakX = bodyRect.left + bodyRect.width() * 0.22f
        val streakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(45, 255, 255, 255)
            strokeWidth = 4f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(streakX, bodyRect.top + 14f, streakX, bodyRect.bottom - 14f, streakPaint)

        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.argb(145, 220, 232, 248)
        }
        canvas.drawRoundRect(bodyRect, corner, corner, rimPaint)

        return bmp
    }
}
