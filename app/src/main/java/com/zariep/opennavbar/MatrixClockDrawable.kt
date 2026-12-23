package com.zariep.opennavbar

import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.PreferenceManager
import com.google.android.material.materialswitch.MaterialSwitch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class MatrixClockDrawable(context: Context) : Drawable() {
    private val dp = context.resources.displayMetrics.density
    private val rain = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.MONOSPACE
        textAlign = Paint.Align.CENTER
    }
    private val time = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
        color = PreferenceManager.getDefaultSharedPreferences(context).getInt("matrix_time_color", 0xFF5CFF3D.toInt())
        setShadowLayer(6f * dp, 0f, 0f, color)
    }
    private val fill = Paint().apply { color = Color.BLACK }
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * dp
        color = time.color
    }
    private val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    private var armed = false
    private val rainColor = PreferenceManager.getDefaultSharedPreferences(context).getInt("matrix_rain_color", 0xFF28FF50.toInt())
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
        val cell = h / 4f
        val n = 5
        rain.textSize = cell
        time.textSize = h * 0.62f
        val s = fmt.format(Date())
        val clear = time.measureText(s) / 2f + cell
        val cols = (w / (cell * 1.1f)).toInt()
        val t = (SystemClock.uptimeMillis() % 4000L) / 4000f
        for (c in 0 until cols) {
            val x = b.left + (c + 0.5f) * w / cols
            if (abs(x - b.exactCenterX()) < clear) continue
            val seed = (c * 73 + 29) % 97
            val speed = 1 + seed % 2
            val head = ((t * speed + seed / 97f) % 1f) * (h + n * cell)
            for (i in 0 until n) {
                rain.color = if (i == 0) rainColor else (rainColor and 0x00FFFFFF) or ((220 - i * 45) shl 24)
                canvas.drawText((seed * (i + 3) % 11 % 2).toString(), x, b.top + head - i * cell, rain)
            }
        }
        val baseline = b.exactCenterY() - (time.ascent() + time.descent()) / 2f
        if (!SinHora.activo) canvas.drawText(s, b.exactCenterX(), baseline, time)
        val m = 2f * dp
        canvas.drawRoundRect(b.left + m, b.top + m, b.right - m, b.bottom - m, 10f * dp, 10f * dp, border)
        canvas.restore()
        if (armed == false && callback != null) {
            armed = true
            scheduleSelf(tick, SystemClock.uptimeMillis() + 50L)
        }
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(cf: ColorFilter?) {}
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

fun AppCompatActivity.addMatrixSwitch(root: LinearLayout) {
    val prefs = PreferenceManager.getDefaultSharedPreferences(this)
    val group = android.widget.RadioGroup(this)
    group.setBackgroundColor(Color.BLACK)
    val p = (12 * resources.displayMetrics.density).toInt()
    group.setPadding(p, p, p, p)
    val current = prefs.getString("clock_style", "retro")
    val keys = HashMap<Int, String>()
    for ((key, label) in listOf("retro" to "Retro", "matrix" to "Matrix", "gold" to "Dorado", "eq" to "Ecualizador", "sky" to "Cielo")) {
        val r = android.widget.RadioButton(this)
        r.id = android.view.View.generateViewId()
        r.text = label
        r.setTextColor(Color.WHITE)
        keys[r.id] = key
        group.addView(r)
        if (key == current) group.check(r.id)
    }
    group.setOnCheckedChangeListener { _, id ->
        ElectricFlicker.trigger(this)
        prefs.edit().putString("clock_style", keys[id] ?: "retro").apply()
    }
    root.addView(group)
}
