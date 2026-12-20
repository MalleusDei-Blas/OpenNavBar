package com.zariep.opennavbar

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.BatteryManager
import android.view.View
import androidx.core.content.res.ResourcesCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ClockView(context: Context, private val showInfo: Boolean) : View(context) {

    private val timePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val infoPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linePaint = Paint()
    private val timeFmt = SimpleDateFormat("HH mm", Locale.getDefault())
    private val dateFmt = SimpleDateFormat("dd/MM/yy EEEE", Locale("es"))
    private var timeText = ""
    private var infoText = ""
    private var battery = -1

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            if (i != null && i.action == Intent.ACTION_BATTERY_CHANGED) {
                val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                if (level >= 0 && scale > 0) battery = level * 100 / scale
            }
            refresh()
        }
    }

    init {
        val face = try {
            ResourcesCompat.getFont(context, R.font.clock_font)
        } catch (e: Exception) {
            null
        }
        val tf = face ?: Typeface.DEFAULT_BOLD
        timePaint.typeface = tf
        infoPaint.typeface = tf
        timePaint.color = Color.rgb(0, 229, 255)
        infoPaint.color = Color.rgb(0, 229, 255)
        timePaint.textAlign = Paint.Align.CENTER
        infoPaint.textAlign = Paint.Align.CENTER
        linePaint.color = Color.argb(210, 0, 0, 0)
        refresh()
    }

    private fun refresh() {
        val now = Date()
        timeText = timeFmt.format(now)
        infoText = dateFmt.format(now) + if (battery >= 0) "  $battery%" else ""
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        context.registerReceiver(receiver, filter)
        refresh()
    }

    override fun onDetachedFromWindow() {
        try {
            context.unregisterReceiver(receiver)
        } catch (e: Exception) {
        }
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        var ts = if (showInfo) h * 0.56f else h * 0.72f
        timePaint.textSize = ts
        while (timePaint.measureText(timeText) > w * 0.94f && ts > 8f) {
            ts -= 1f
            timePaint.textSize = ts
        }
        var infoSize = ts * 0.34f
        infoPaint.textSize = infoSize
        while (showInfo && infoPaint.measureText(infoText) > w * 0.96f && infoSize > 6f) {
            infoSize -= 0.5f
            infoPaint.textSize = infoSize
        }
        val fm = timePaint.fontMetrics
        val infoH = if (showInfo) infoSize * 1.3f else 0f
        val total = infoH + (fm.descent - fm.ascent)
        val top = (h - total) / 2f
        if (showInfo) canvas.drawText(infoText, w / 2f, top + infoSize, infoPaint)
        val baseline = top + infoH - fm.ascent
        canvas.drawText(timeText, w / 2f, baseline, timePaint)
        val th = maxOf(1.5f, h * 0.022f)
        val mid = baseline - ts * 0.33f
        canvas.drawRect(w * 0.03f, mid - th / 2f, w * 0.97f, mid + th / 2f, linePaint)
    }
}
