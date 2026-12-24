package com.zariep.opennavbar

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.*
import android.os.*
import android.view.*
import androidx.preference.PreferenceManager
import kotlin.math.*

object Pecera {
	private var ctx: Context? = null
	private val vistas = HashMap<Boolean, Nado>()
	private val handler = Handler(Looper.getMainLooper())
	private val tarea = Runnable { actualizar() }
	private var oculta = false
	private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
		handler.removeCallbacks(tarea)
		handler.postDelayed(tarea, 300)
	}

	fun start(c: Context) {
		for (v in vistas.values) quitar(v)
		vistas.clear()
		ctx = c
		PreferenceManager.getDefaultSharedPreferences(c).registerOnSharedPreferenceChangeListener(listener)
		handler.removeCallbacks(tarea)
		handler.postDelayed(tarea, 2000)
	}

	fun ocultar(si: Boolean) {
		oculta = si
		for (v in vistas.values) v.visibility = if (si) View.INVISIBLE else View.VISIBLE
	}

	private fun quitar(v: View) {
		try { (ctx?.getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(v) } catch (e: Exception) {}
	}

	private fun medida(c: Context, nombre: String): Int {
		val id = c.resources.getIdentifier(nombre, "dimen", "android")
		return if (id > 0) c.resources.getDimensionPixelSize(id) else (40 * c.resources.displayMetrics.density).toInt()
	}

	private fun actualizar() {
		val c = ctx ?: return
		val prefs = PreferenceManager.getDefaultSharedPreferences(c)
		val wm = c.getSystemService(Context.WINDOW_SERVICE) as WindowManager
		val d = c.resources.displayMetrics.density
		for (arriba in listOf(true, false)) {
			val lado = if (arriba) "top" else "bottom"
			if (!prefs.getBoolean("pecera_$lado", false) && !prefs.getBoolean("liquid_$lado", false)) {
				vistas.remove(arriba)?.let { quitar(it) }
				continue
			}
			val barra = if (arriba) medida(c, "status_bar_height") * prefs.getInt("top_bar_size", 100) / 100 else medida(c, "navigation_bar_height")
			val alto = barra + ((prefs.getInt("pecera_altura", 60) + 16) * d).toInt()
			val lp = WindowManager.LayoutParams(
				WindowManager.LayoutParams.MATCH_PARENT, alto,
				WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
				WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
					WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
				PixelFormat.TRANSLUCENT)
			lp.gravity = if (arriba) Gravity.TOP else Gravity.BOTTOM
			if (Build.VERSION.SDK_INT >= 30) lp.fitInsetsTypes = 0
			if (Build.VERSION.SDK_INT >= 28) lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
			try {
				val vieja = vistas[arriba]
				if (vieja == null) {
					val v = Nado(c, prefs, arriba)
					v.barra = barra
					v.visibility = if (oculta) View.INVISIBLE else View.VISIBLE
					wm.addView(v, lp)
					vistas[arriba] = v
				} else {
					vieja.barra = barra
					wm.updateViewLayout(vieja, lp)
					vieja.invalidate()
				}
			} catch (e: Exception) {}
		}
	}
}

private class Nado(context: Context, private val prefs: SharedPreferences, private val arriba: Boolean) : View(context) {
	var barra = 0
	private val p = Paint(Paint.ANTI_ALIAS_FLAG)
	private var enchufado = false
	private var nivel = 0f
	private var leido = 0L
	private val colores = intArrayOf(0xFFFF8A30.toInt(), 0xFFFFD740.toInt(), 0xFF40E0FF.toInt(), 0xFFFF5C93.toInt(), 0xFF7CFF6B.toInt())

	private fun leer(ahora: Long) {
		if (leido != 0L && ahora - leido < 1500L) return
		leido = ahora
		val b = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return
		enchufado = b.getIntExtra("plugged", 0) != 0
		nivel = b.getIntExtra("level", 0).toFloat() / maxOf(1, b.getIntExtra("scale", 100))
	}

	override fun onDraw(canvas: Canvas) {
		val ahora = SystemClock.uptimeMillis()
		leer(ahora)
		val lado = if (arriba) "top" else "bottom"
		val peces = prefs.getBoolean("pecera_$lado", false)
		val carga = prefs.getBoolean("liquid_$lado", false) && enchufado
		if ((!peces && !carga) || resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
			postInvalidateDelayed(2000L)
			return
		}
		val d = resources.displayMetrics.density
		val w = width.toFloat()
		val dir = if (arriba) 1f else -1f
		val medio = if (arriba) barra / 2f else height - barra / 2f
		val salto = barra / 2f + prefs.getInt("pecera_altura", 60) * d
		val t = (ahora % 3600000L) / 1000f
		burbujas(canvas, t, if (carga) w * nivel else w, medio, dir, salto, d)
		if (peces) for (i in 0 until 5) pez(canvas, i, t, w, medio, dir, salto, d)
		postInvalidateDelayed(33L)
	}

	private fun burbujas(canvas: Canvas, t: Float, ancho: Float, medio: Float, dir: Float, salto: Float, d: Float) {
		for (i in 0 until 14) {
			val vida = 1.6f + i % 4 * 0.4f
			val f = (t / vida + i * 0.137f) % 1f
			val x = (i * 37 % 100) / 100f * ancho + sin(t * 3f + i) * 4f * d
			val y = medio + dir * minOf(f / 0.85f, 1f) * salto * (0.5f + i % 3 * 0.25f)
			val r = (2f + i % 3) * d
			p.style = Paint.Style.STROKE
			p.strokeWidth = 1.2f * d
			p.color = 0xFFBFF4FF.toInt()
			if (f < 0.85f) {
				canvas.drawCircle(x, y, r, p)
				p.style = Paint.Style.FILL
				canvas.drawCircle(x - r * 0.3f, y - r * 0.3f, r * 0.25f, p)
			} else {
				val k = (f - 0.85f) / 0.15f
				p.alpha = (255 * (1f - k)).toInt()
				for (j in 0 until 6) {
					val a = j * PI.toFloat() / 3f
					canvas.drawLine(x + cos(a) * r * (1f + k), y + sin(a) * r * (1f + k), x + cos(a) * r * (1.6f + 1.6f * k), y + sin(a) * r * (1.6f + 1.6f * k), p)
				}
			}
		}
	}

	private fun pez(canvas: Canvas, i: Int, t: Float, w: Float, medio: Float, dir: Float, salto: Float, d: Float) {
		val vel = (28f + i * 9f) * d
		val x = (t * vel + i * w / 5f) % (w + 40f * d) - 20f * d
		val ciclo = (t + i * 1.7f) % (5f + i)
		var y = medio + sin(t * 2f + i) * barra * 0.12f
		var giro = 0f
		if (ciclo < 1.4f) {
			val k = ciclo / 1.4f
			y += dir * sin(PI.toFloat() * k) * salto
			val vy = dir * cos(PI.toFloat() * k) * PI.toFloat() / 1.4f * salto
			giro = atan2(vy, vel) * 180f / PI.toFloat()
		}
		canvas.save()
		canvas.translate(x, y)
		canvas.rotate(giro)
		p.style = Paint.Style.FILL
		p.color = colores[i]
		canvas.drawOval(-9f * d, -5f * d, 9f * d, 5f * d, p)
		val cola = Path()
		val mueve = sin(t * 12f + i) * 2f * d
		cola.moveTo(-7f * d, 0f)
		cola.lineTo(-15f * d, -5f * d + mueve)
		cola.lineTo(-15f * d, 5f * d + mueve)
		cola.close()
		canvas.drawPath(cola, p)
		p.color = Color.WHITE
		canvas.drawCircle(5f * d, -1.5f * d, 1.8f * d, p)
		p.color = Color.BLACK
		canvas.drawCircle(5.5f * d, -1.5f * d, 0.9f * d, p)
		canvas.restore()
	}
}
