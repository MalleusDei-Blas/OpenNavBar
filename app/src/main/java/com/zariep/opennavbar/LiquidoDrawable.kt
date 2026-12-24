package com.zariep.opennavbar

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.BatteryManager
import android.os.SystemClock
import androidx.preference.PreferenceManager
import kotlin.math.sin

class LiquidoDrawable(context: Context, private val clave: String) : Drawable() {
	private val app = context.applicationContext
	private val prefs = PreferenceManager.getDefaultSharedPreferences(app)
	private val p = Paint(Paint.ANTI_ALIAS_FLAG)
	private val forma = Path()
	private val borde = Path()
	private var nivel = 0f
	private var enchufado = false
	private var leido = 0L
	private val tick = Runnable { invalidateSelf() }

	private fun leer(ahora: Long) {
		if (leido != 0L && ahora - leido < 1500L) return
		leido = ahora
		val b = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return
		enchufado = b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
		nivel = b.getIntExtra(BatteryManager.EXTRA_LEVEL, 0).toFloat() / maxOf(1, b.getIntExtra(BatteryManager.EXTRA_SCALE, 100))
	}

	private fun repetir(ms: Long) {
		unscheduleSelf(tick)
		scheduleSelf(tick, SystemClock.uptimeMillis() + ms)
	}

	override fun draw(canvas: Canvas) {
		val ahora = SystemClock.uptimeMillis()
		leer(ahora)
		if (!prefs.getBoolean(clave, false) || !enchufado) {
			repetir(2000L)
			return
		}
		val b = bounds
		val w = b.width().toFloat()
		val h = b.height().toFloat()
		if (w <= 0f || h <= 0f) return
		val t = ahora / 1000f
		val frente = b.left + w * nivel
		val ola = h * 0.18f
		forma.reset()
		borde.reset()
		forma.moveTo(b.left.toFloat(), b.top.toFloat())
		for (i in 0..16) {
			val y = b.top + h * i / 16f
			val x = frente + sin(i / 16f * 6.28f + t * 3f) * ola
			forma.lineTo(x, y)
			if (i == 0) borde.moveTo(x, y) else borde.lineTo(x, y)
		}
		forma.lineTo(b.left.toFloat(), b.bottom.toFloat())
		forma.close()
		canvas.save()
		canvas.clipRect(b)
		p.style = Paint.Style.FILL
		p.color = 0x4040D8FF
		canvas.drawPath(forma, p)
		p.color = 0x30FFFFFF
		canvas.drawRect(b.left.toFloat(), b.top + h * 0.1f, frente - ola, b.top + h * 0.25f, p)
		p.color = 0x70FFFFFF
		for (i in 0 until 10) {
			val x = b.left + (i * 37 % 100) / 100f * w * nivel
			val sube = (t * (0.3f + i % 3 * 0.15f) + i * 0.27f) % 1f
			canvas.drawCircle(x, b.bottom - sube * h, h * (0.03f + i % 3 * 0.015f), p)
		}
		p.style = Paint.Style.STROKE
		p.strokeWidth = maxOf(2f, h * 0.05f)
		p.color = 0xC0E0FAFF.toInt()
		canvas.drawPath(borde, p)
		canvas.restore()
		repetir(40L)
	}

	override fun setAlpha(alpha: Int) {}
	override fun setColorFilter(filtro: ColorFilter?) {}
	override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
