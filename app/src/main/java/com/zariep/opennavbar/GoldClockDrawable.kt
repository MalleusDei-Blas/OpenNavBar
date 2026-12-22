package com.zariep.opennavbar

import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.SystemClock
import androidx.preference.PreferenceManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

class GoldClockDrawable(context: Context) : Drawable() {
    private val dp = context.resources.displayMetrics.density
    private val prefs = PreferenceManager.getDefaultSharedPreferences(context)
    private val rays = prefs.getInt("gold_ray_color", 0xFFFFC34D.toInt())
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f * dp
        color = (rays and 0x00FFFFFF) or 0x55000000
    }
    private val thin = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.3f * dp
        color = rays
    }
    private val time = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
        color = prefs.getInt("gold_time_color", 0xFFFFC34D.toInt())
    }
    private val fill = Paint().apply { color = Color.BLACK }
    private val path = Path()
    private val jag = floatArrayOf(0.22f, -0.05f, 0.12f, -0.2f, 0.03f, -0.1f, 0.18f, 0f, -0.14f, 0.08f, 0f)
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
        canvas.drawRect(b, fill)
        canvas.save()
        canvas.clipRect(b)
        val t = (SystemClock.uptimeMillis() % 4000L) / 4000.0
        val phase = (sin(2 * PI * t) * 2 * PI).toFloat()
        val cy = b.exactCenterY()
        fun wave(x: Float) = sin(x / (h * 1.6f) * 2f * PI.toFloat() + phase) * h * 0.09f
        time.textSize = h * 0.68f
        val s = fmt.format(Date())
        val half = time.measureText(s) / 2f + h * 0.3f
        val zone = w * 0.2f
        path.reset()
        for (side in 0..1) {
            val edge = if (side == 0) b.left.toFloat() else b.right.toFloat()
            val dir = if (side == 0) 1f else -1f
            for (i in jag.indices) {
                val x = edge + dir * zone * i / 10f
                val y = cy + jag[i] * h + wave(x)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                if (i == 3 || i == 7) {
                    val up = if (i == 3) 1f else -1f
                    path.lineTo(x + dir * zone * 0.07f, y + up * h * 0.18f)
                    path.lineTo(x + dir * zone * 0.15f, y + up * h * 0.3f)
                    path.moveTo(x, y)
                }
            }
            var x = edge + dir * zone * 1.15f
            val end = b.exactCenterX() - dir * half
            path.moveTo(x, cy + wave(x) * 0.5f)
            while ((end - x) * dir > 0f) {
                x += dir * 4f * dp
                if ((end - x) * dir < 0f) x = end
                path.lineTo(x, cy + wave(x) * 0.5f)
            }
        }
        canvas.drawPath(path, glow)
        canvas.drawPath(path, thin)
        canvas.drawText(s, b.exactCenterX(), cy - (time.ascent() + time.descent()) / 2f, time)
        val m = 2f * dp
        canvas.drawRoundRect(b.left + m, b.top + m, b.right - m, b.bottom - m, 10f * dp, 10f * dp, thin)
        canvas.restore()
        if (!armed && callback != null) {
            armed = true
            scheduleSelf(tick, SystemClock.uptimeMillis() + 40L)
        }
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(cf: ColorFilter?) {}
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
