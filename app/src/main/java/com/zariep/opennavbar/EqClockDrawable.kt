package com.zariep.opennavbar

import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.SystemClock
import androidx.preference.PreferenceManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class EqClockDrawable(context: Context) : Drawable() {
    private val appContext = context.applicationContext
    private val dp = context.resources.displayMetrics.density
    private val time = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
        color = PreferenceManager.getDefaultSharedPreferences(context).getInt("eq_time_color", Color.WHITE)
    }
    private val fill = Paint().apply { color = Color.BLACK }
    private val bar = Paint()
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * dp
        color = 0xFF7C6CFF.toInt()
    }
    private val colors = IntArray(AudioLevels.BANDS * 2) {
        Color.HSVToColor(floatArrayOf((270f - it * 330f / (AudioLevels.BANDS * 2) + 360f) % 360f, 1f, 1f))
    }
    private val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    private var armed = false
    private val tick = Runnable {
        armed = false
        invalidateSelf()
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        if (w <= 0f || h <= 0f) return
        AudioLevels.poll(appContext)
        canvas.drawRect(b, fill)
        time.textSize = h * 0.68f
        val s = fmt.format(Date())
        val half = time.measureText(s) / 2f + h * 0.3f
        val margin = 8f * dp
        val zone = w / 2f - half - margin
        val n = AudioLevels.BANDS
        val slot = zone / n
        val bottom = b.bottom - h * 0.18f
        for (i in 0 until n) {
            val bh = h * 0.08f + h * 0.55f * AudioLevels.levels[i]
            val left = b.left + margin + slot * i
            bar.color = colors[i]
            canvas.drawRect(left, bottom - bh, left + slot * 0.65f, bottom, bar)
            val right = b.right - margin - slot * i
            bar.color = colors[n * 2 - 1 - i]
            canvas.drawRect(right - slot * 0.65f, bottom - bh, right, bottom, bar)
        }
        if (!SinHora.activo) canvas.drawText(s, b.exactCenterX(), b.exactCenterY() - (time.ascent() + time.descent()) / 2f, time)
        val m = 2f * dp
        canvas.drawRoundRect(b.left + m, b.top + m, b.right - m, b.bottom - m, 10f * dp, 10f * dp, border)
        if (!armed && callback != null) {
            armed = true
            scheduleSelf(tick, SystemClock.uptimeMillis() + if (AudioLevels.idleFrames > 25) 250L else 40L)
        }
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(cf: ColorFilter?) {}
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
