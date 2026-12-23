package com.zariep.opennavbar

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.SystemClock
import androidx.core.content.res.ResourcesCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ClockDrawable(context: Context) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint()
    private val fmt = SimpleDateFormat("HHmm", Locale.getDefault())
    private val xs = floatArrayOf(0.12f, 0.30f, 0.70f, 0.88f)
    private val box = Rect()
    private var armed = false
    private val tick = Runnable {
        armed = false
        invalidateSelf()
    }

    init {
        val face = try {
            ResourcesCompat.getFont(context, R.font.clock_font)
        } catch (e: Exception) {
            null
        }
        paint.typeface = face ?: Typeface.DEFAULT_BOLD
        paint.color = 0xFF00E5FF.toInt()
        paint.textAlign = Paint.Align.CENTER
        line.color = 0xD2000000.toInt()
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        if (w <= 0f || h <= 0f) return
        val s = fmt.format(Date())
        paint.textSize = h * 0.9f
        paint.getTextBounds("0", 0, 1, box)
        val cy = b.top + h / 2f
        val baseline = cy - (box.top + box.bottom) / 2f
        val half = paint.measureText("0") * 0.6f
        val th = maxOf(1.5f, h * 0.025f)
        for (i in 0 until 4) {
            val x = b.left + w * xs[i]
            if (!SinHora.activo) if (!SinHora.activo) canvas.drawText(s[i].toString(), x, baseline, paint)
            canvas.drawRect(x - half, cy - th / 2f, x + half, cy + th / 2f, line)
        }
        if (!armed && callback != null) {
            armed = true
            val wait = 60000L - System.currentTimeMillis() % 60000L + 50L
            scheduleSelf(tick, SystemClock.uptimeMillis() + wait)
        }
    }

    override fun setAlpha(alpha: Int) {}

    override fun setColorFilter(cf: ColorFilter?) {}

    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
