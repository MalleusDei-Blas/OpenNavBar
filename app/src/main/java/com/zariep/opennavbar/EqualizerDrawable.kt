package com.zariep.opennavbar

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.SystemClock
import kotlin.math.max

class EqualizerDrawable(context: Context) : Drawable() {
    private val appContext = context.applicationContext
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var armed = false
    private val tick = Runnable {
        armed = false
        invalidateSelf()
    }

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        paint.shader = LinearGradient(
            bounds.left.toFloat(), 0f, bounds.right.toFloat(), 0f,
            0xFF00E5FF.toInt(), 0xFFB388FF.toInt(), Shader.TileMode.CLAMP
        )
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        if (w <= 0f || h <= 0f) return
        AudioLevels.poll(appContext)
        val n = AudioLevels.BANDS
        val slot = w / n
        val gap = slot * 0.3f
        val barW = slot - gap
        val minH = max(2f, h * 0.05f)
        val maxH = h * 0.92f
        val r = barW / 2f
        for (i in 0 until n) {
            val bh = minH + (maxH - minH) * AudioLevels.levels[i]
            val left = b.left + slot * i + gap / 2f
            rect.set(left, b.bottom - bh, left + barW, b.bottom.toFloat())
            canvas.drawRoundRect(rect, r, r, paint)
        }
        if (!armed && callback != null) {
            armed = true
            val delay = if (AudioLevels.idleFrames > 25) 250L else 40L
            scheduleSelf(tick, SystemClock.uptimeMillis() + delay)
        }
    }

    override fun setAlpha(alpha: Int) {}

    override fun setColorFilter(cf: ColorFilter?) {}

    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
