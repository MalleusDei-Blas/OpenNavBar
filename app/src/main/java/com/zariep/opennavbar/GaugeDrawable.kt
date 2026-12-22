package com.zariep.opennavbar

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.BatteryManager
import android.os.SystemClock
import android.widget.LinearLayout
import androidx.preference.PreferenceManager
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch

private const val RING = "gauge_ring_color"
private const val TEXT = "gauge_text_color"
private const val RING_DEF = 0xFF39FF14.toInt()

class GaugeDrawable(private val context: Context, prefs: SharedPreferences) : Drawable() {
    private val ringColor = prefs.getInt(RING, RING_DEF)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = prefs.getInt(TEXT, Color.WHITE)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val tick = Runnable { invalidateSelf() }
    private var last = 0L
    private var bat = 0
    private var temp = 0
    private var ram = 0

    private fun read() {
        val now = SystemClock.uptimeMillis()
        if (last != 0L && now - last < 2000) return
        last = now
        val i = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if (i != null) {
            bat = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 /
                maxOf(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100))
            temp = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10
        }
        val m = ActivityManager.MemoryInfo()
        (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(m)
        if (m.totalMem > 0) ram = ((m.totalMem - m.availMem) * 100 / m.totalMem).toInt()
    }

    override fun draw(canvas: Canvas) {
        read()
        val b = bounds
        val d = minOf(b.height() * 0.9f, b.width() / 4f)
        one(canvas, b.left + b.width() / 6f, d, bat / 100f, "$bat%", "BAT")
        one(canvas, b.exactCenterX(), d, ram / 100f, "$ram%", "RAM")
        one(canvas, b.left + b.width() * 5 / 6f, d, temp / 60f, "$temp°", "TEMP")
        unscheduleSelf(tick)
        scheduleSelf(tick, SystemClock.uptimeMillis() + 2000)
    }

    private fun one(c: Canvas, x: Float, d: Float, f: Float, value: String, name: String) {
        val y = bounds.exactCenterY()
        ring.strokeWidth = d * 0.09f
        val r = d / 2 - ring.strokeWidth / 2
        val box = RectF(x - r, y - r, x + r, y + r)
        ring.color = ringColor
        ring.alpha = 60
        c.drawArc(box, 135f, 270f, false, ring)
        ring.color = ringColor
        c.drawArc(box, 135f, 270f * f.coerceIn(0f, 1f), false, ring)
        txt.textSize = d * 0.3f
        c.drawText(value, x, y + d * 0.08f, txt)
        txt.textSize = d * 0.17f
        c.drawText(name, x, y + d * 0.32f, txt)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

fun AnimatedBackgroundActivity.addGaugeSwitch(root: LinearLayout) {
    val prefs = PreferenceManager.getDefaultSharedPreferences(this)
    root.addView(MaterialSwitch(this).apply {
        text = "Medidores (reemplazan al reloj)"
        isChecked = prefs.getBoolean("gauges_enabled", false)
        setOnCheckedChangeListener { _, on -> ElectricFlicker.trigger(this@addGaugeSwitch); prefs.edit().putBoolean("gauges_enabled", on).apply() }
    })
    fun colorButton(label: String, key: String, def: Int) {
        root.addView(MaterialButton(this).apply {
            text = label
            setOnClickListener {
                ColorPickerDialog(this@addGaugeSwitch, prefs.getInt(key, def)) { color ->
                    prefs.edit().putInt(key, color).apply()
                }.show()
            }
        })
    }
    colorButton("Color del medidor", RING, RING_DEF)
    colorButton("Color de los números", TEXT, Color.WHITE)
}
