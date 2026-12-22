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
        color = 0xFF5CFF3D.toInt()
        setShadowLayer(6f * dp, 0f, 0f, 0xFF2CFF5A.toInt())
    }
    private val fill = Paint().apply { color = Color.BLACK }
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * dp
        color = 0xFF2CFF5A.toInt()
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
                rain.color = if (i == 0) 0xFFCCFFCC.toInt() else Color.argb(220 - i * 45, 40, 255, 80)
                canvas.drawText((seed * (i + 3) % 11 % 2).toString(), x, b.top + head - i * cell, rain)
            }
        }
        val baseline = b.exactCenterY() - (time.ascent() + time.descent()) / 2f
        canvas.drawText(s, b.exactCenterX(), baseline, time)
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
    val s = MaterialSwitch(this)
    s.text = "Estilo Matrix"
    s.setTextColor(0xFF5CFF3D.toInt())
    s.setBackgroundColor(Color.BLACK)
    val p = (12 * resources.displayMetrics.density).toInt()
    s.setPadding(p, p, p, p)
    s.isChecked = prefs.getString("clock_style", "retro") == "matrix"
    s.setOnCheckedChangeListener { _, on ->
        if (on) ElectricFlicker.trigger(this)
        prefs.edit().putString("clock_style", if (on) "matrix" else "retro").apply()
    }
    root.addView(s)
}
