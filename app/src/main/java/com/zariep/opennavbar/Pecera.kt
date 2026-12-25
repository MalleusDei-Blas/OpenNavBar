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
		if (peces) for (i in 0 until 8) pez(canvas, i, t, w, medio, dir, salto, d)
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
		val medusa = i == 5 || i == 6
		val vel = (if (medusa) 12f + i else 22f + (i * 13) % 40) * d
		val x = (t * vel + i * w / 8f) % (w + 60f * d) - 30f * d
		val ciclo = (t + i * 1.7f) % (6f + i)
		var y = medio + sin(t * 2f + i) * barra * 0.12f
		var giro = 0f
		var k = 0f
		if (ciclo < 1.6f) {
			k = sin(PI.toFloat() * ciclo / 1.6f)
			y += dir * k * salto
			if (i < 4) giro = atan2(dir * cos(PI.toFloat() * ciclo / 1.6f) * PI.toFloat() / 1.6f * salto, vel) * 180f / PI.toFloat()
		}
		val mueve = sin(t * 12f + i) * 2f
		canvas.save()
		canvas.translate(x, y)
		canvas.rotate(giro)
		canvas.scale(d, d)
		p.style = Paint.Style.FILL
		p.strokeCap = Paint.Cap.ROUND
		when (i) {
			0 -> {
				triangulo(canvas, -8f, 0f, -16f, -6f + mueve, -16f, 6f + mueve, 0xFFFF7A1A.toInt())
				ovalo(canvas, -11f, -6.5f, 11f, 6.5f, 0xFFFF7A1A.toInt())
				ovalo(canvas, 2.5f, -6f, 5.5f, 6f, Color.WHITE)
				ovalo(canvas, -4f, -6.5f, -0.5f, 6.5f, Color.WHITE)
				ovalo(canvas, -9f, -3.5f, -7f, 3.5f, Color.WHITE)
				ojo(canvas, 7.5f, -1.5f)
			}
			1 -> {
				triangulo(canvas, -8f, 0f, -16f, -6f + mueve, -16f, 6f + mueve, 0xFFFFD600.toInt())
				ovalo(canvas, -11f, -7f, 11f, 7f, 0xFF1565FF.toInt())
				ovalo(canvas, -7f, -5f, 3f, 0f, 0xFF0A1550.toInt())
				triangulo(canvas, 0f, 1f, -6f, 5f, 2f, 5f, 0xFFFFD600.toInt())
				ojo(canvas, 6.5f, -2f)
			}
			2 -> {
				triangulo(canvas, -6f, 0f, -14f, -5f + mueve, -14f, 5f + mueve, 0xFFCFD8DC.toInt())
				triangulo(canvas, 3f, -3f, -9f, -17f, -6f, 0f, 0xFFFFE082.toInt())
				triangulo(canvas, 3f, 3f, -9f, 17f, -6f, 0f, 0xFFFFE082.toInt())
				ovalo(canvas, -8f, -8f, 10f, 8f, 0xFFECEFF1.toInt())
				ovalo(canvas, -4f, -9f, -1.5f, 9f, 0xFF263238.toInt())
				ovalo(canvas, 3f, -7.5f, 5f, 7.5f, 0xFF263238.toInt())
				ojo(canvas, 7f, -2f)
			}
			3 -> {
				triangulo(canvas, -7f, 0f, -14f, -5f + mueve, -14f, 5f + mueve, 0xFFFF9800.toInt())
				triangulo(canvas, 6f, -3f, 15f, 1f, 6f, 3f, Color.WHITE)
				ovalo(canvas, -9f, -9f, 8f, 9f, 0xFFFFEB3B.toInt())
				ovalo(canvas, 2.5f, -8f, 6.5f, 8f, Color.BLACK)
				ovalo(canvas, -7f, -5f, -3f, -1f, 0xFF212121.toInt())
				ojo(canvas, 4.5f, -2f)
			}
			4 -> {
				val r = 7f * (1f + 0.8f * k)
				triangulo(canvas, -r + 1f, 0f, -r - 7f, -4f + mueve, -r - 7f, 4f + mueve, 0xFFC9A227.toInt())
				p.color = 0xFF8D6E1F.toInt()
				p.strokeWidth = 1.5f
				for (j in 0 until 14) {
					val a = j * 2f * PI.toFloat() / 14f
					val punta = r + 1f + 4f * k
					canvas.drawLine(cos(a) * r, sin(a) * r, cos(a) * punta, sin(a) * punta, p)
				}
				ovalo(canvas, -r, -r, r, r, 0xFFE8C547.toInt())
				ovalo(canvas, -r * 0.7f, 0f, r * 0.7f, r * 0.9f, 0xFFFFF3C4.toInt())
				ojo(canvas, r * 0.45f, -r * 0.3f)
			}
			5 -> medusa(canvas, t, 9f, 14f, 6, 0xB0FFB6E1.toInt())
			6 -> medusa(canvas, t, 8f, 25f, 4, 0xD0B388FF.toInt())
			else -> {
				p.style = Paint.Style.STROKE
				p.color = 0xFFFFA000.toInt()
				p.strokeWidth = 5f
				val cuerpo = Path()
				cuerpo.moveTo(0f, -7f)
				cuerpo.quadTo(8f, 0f, 0f, 6f)
				cuerpo.quadTo(-5f, 11f, 0f, 13f)
				canvas.drawPath(cuerpo, p)
				p.strokeWidth = 2.5f
				canvas.drawArc(-3f, 8f, 4f, 14f, 90f, -250f, false, p)
				canvas.drawLine(1f, -9f, 10f, -7f, p)
				triangulo(canvas, -1f, -3f, -7f, -1f + mueve * 0.5f, -1f, 4f, 0xFFFFD54F.toInt())
				ovalo(canvas, -4f, -13f, 4f, -5f, 0xFFFFA000.toInt())
				triangulo(canvas, -3f, -11f, -5f, -16f, 0f, -12f, 0xFFFFD54F.toInt())
				ojo(canvas, 1f, -10f)
			}
		}
		canvas.restore()
	}

	private fun ovalo(canvas: Canvas, a: Float, b: Float, c: Float, e: Float, color: Int) {
		p.style = Paint.Style.FILL
		p.color = color
		canvas.drawOval(a, b, c, e, p)
	}

	private fun triangulo(canvas: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float, color: Int) {
		p.style = Paint.Style.FILL
		p.color = color
		val forma = Path()
		forma.moveTo(x1, y1)
		forma.lineTo(x2, y2)
		forma.lineTo(x3, y3)
		forma.close()
		canvas.drawPath(forma, p)
	}

	private fun ojo(canvas: Canvas, x: Float, y: Float) {
		ovalo(canvas, x - 2f, y - 2f, x + 2f, y + 2f, Color.WHITE)
		ovalo(canvas, x - 0.6f, y - 1f, x + 1.4f, y + 1f, Color.BLACK)
	}

	private fun medusa(canvas: Canvas, t: Float, base: Float, largo: Float, tentaculos: Int, color: Int) {
		val r = base * (1f + 0.15f * sin(t * 4f + base))
		p.style = Paint.Style.STROKE
		p.strokeWidth = 1.4f
		p.color = color
		for (j in 0 until tentaculos) {
			val inicio = -r * 0.75f + j * r * 1.5f / (tentaculos - 1)
			val hilo = Path()
			hilo.moveTo(inicio, 0f)
			for (s in 1..6) hilo.lineTo(inicio + sin(t * 5f - s * 0.9f + j) * 2.5f, s * largo / 6f)
			canvas.drawPath(hilo, p)
		}
		p.style = Paint.Style.FILL
		canvas.drawArc(-r, -r, r, r, 180f, 180f, true, p)
		p.color = 0x90FFFFFF.toInt()
		canvas.drawCircle(-r * 0.3f, -r * 0.45f, r * 0.18f, p)
		canvas.drawCircle(r * 0.3f, -r * 0.45f, r * 0.18f, p)
	}
}
