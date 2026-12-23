package com.zariep.opennavbar

import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.SystemClock
import androidx.preference.PreferenceManager
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class SkyClockDrawable(context: Context) : Drawable() {
    private val dp = context.resources.displayMetrics.density
    private val prefs = PreferenceManager.getDefaultSharedPreferences(context)
    private val app = context.applicationContext
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sky = Paint()
    private val time = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val timeColor = prefs.getInt("sky_time_color", Color.WHITE)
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
        Weather.refresh(app)
        val weather = prefs.getBoolean("weather_enabled", false)
        val scene = if (weather) prefs.getString("weather_scene", "sunny") else "sunny"
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val auto = if (hour in 7..18) "day" else if (hour in 19..20) "sunset" else "night"
        val phase = if (weather) prefs.getString("weather_phase", auto) else auto
        val grey = scene == "cloudy" || scene == "rain"
        val night = phase == "night"
        val top = if (night) 0xFF050A24.toInt() else if (grey) 0xFF3A4654.toInt() else if (phase == "sunset") 0xFF3B1D6E.toInt() else 0xFF0B4FA8.toInt()
        val low = if (night) 0xFF17285C.toInt() else if (grey) 0xFF6C7A89.toInt() else if (phase == "sunset") 0xFFFF7A2F.toInt() else 0xFF5FB4F2.toInt()
        val ms = SystemClock.uptimeMillis()
        canvas.save()
        canvas.clipRect(b)
        sky.shader = LinearGradient(0f, b.top.toFloat(), 0f, b.bottom.toFloat(), top, low, Shader.TileMode.CLAMP)
        canvas.drawRect(b, sky)
        val sx = b.left + w * 0.2f
        val cy = b.exactCenterY()
        if (night) {
            p.color = Color.WHITE
            for (i in 0 until 24) {
                p.alpha = if ((ms / 500L + i) % 5L == 0L) 90 else 230
                canvas.drawCircle(b.left + (i * 41 % 100) / 100f * w, b.top + (i * 67 % 90) / 100f * h, 0.8f * dp, p)
            }
            p.color = 0xFFF4F1D0.toInt()
            canvas.drawCircle(sx, cy, h * 0.27f, p)
            p.color = top
            canvas.drawCircle(sx + h * 0.14f, cy - h * 0.08f, h * 0.23f, p)
        } else if (scene != "rain") {
            val y = if (phase == "sunset") b.top + h * 0.7f else cy
            p.color = 0xFFFFC928.toInt()
            p.strokeWidth = 2f * dp
            p.strokeCap = Paint.Cap.ROUND
            canvas.save()
            canvas.rotate((ms % 4000L) / 4000f * 45f, sx, y)
            for (i in 0 until 8) {
                canvas.drawLine(sx, y - h * 0.3f, sx, y - h * 0.44f, p)
                canvas.rotate(45f, sx, y)
            }
            canvas.restore()
            canvas.drawCircle(sx, y, h * 0.23f, p)
        }
        p.color = if (grey) 0xFFCBD2DA.toInt() else if (night) 0xFF7D8BB5.toInt() else Color.WHITE
        p.alpha = if (grey) 235 else 205
        val count = if (grey) 7 else 4
        val cw = h * 1.9f
        for (i in 0 until count) {
            val t = ((ms % 24000L) / 24000f + i.toFloat() / count) % 1f
            val x = b.left - cw + t * (w + cw)
            val base = b.top + h * (0.62f + (i % 3) * 0.14f)
            canvas.drawCircle(x + cw * 0.3f, base, h * 0.2f, p)
            canvas.drawCircle(x + cw * 0.5f, base - h * 0.12f, h * 0.28f, p)
            canvas.drawCircle(x + cw * 0.72f, base, h * 0.22f, p)
            canvas.drawRoundRect(x + cw * 0.1f, base, x + cw * 0.95f, base + h * 0.22f, h * 0.11f, h * 0.11f, p)
        }
        if (scene == "rain") {
            p.color = 0xFF9FD4FF.toInt()
            p.strokeWidth = 1.2f * dp
            val fall = (ms % 800L) / 800f
            for (i in 0 until 36) {
                val x = b.left + (i * 37 % 100) / 100f * w
                val y = b.top + ((fall + (i * 53 % 100) / 100f) % 1f) * h
                canvas.drawLine(x, y, x - h * 0.05f, y + h * 0.18f, p)
            }
        }
        time.textSize = h * 0.68f
        val s = fmt.format(Date())
        val base = cy - (time.ascent() + time.descent()) / 2f
        time.color = 0x99000000.toInt()
        if (!SinHora.activo) canvas.drawText(s, b.exactCenterX() + dp, base + dp, time)
        time.color = timeColor
        if (!SinHora.activo) canvas.drawText(s, b.exactCenterX(), base, time)
        val temp = if (weather) prefs.getString("weather_temp", null) else null
        if (temp != null) {
            time.textSize = h * 0.42f
            time.color = Color.WHITE
            canvas.drawText(temp, b.left + w * 0.84f, cy - (time.ascent() + time.descent()) / 2f, time)
        }
        canvas.restore()
        if (!armed && callback != null) {
            armed = true
            scheduleSelf(tick, SystemClock.uptimeMillis() + 50L)
        }
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(cf: ColorFilter?) {}
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
