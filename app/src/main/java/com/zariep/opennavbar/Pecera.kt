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

	fun servicio() = ctx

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
	private var huida = 0f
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
		if (peces) {
			val cantidad = prefs.getInt("pecera_cantidad", 8)
			val elegido = prefs.getInt("pecera_tipo", -1)
			for (i in 0 until cantidad) pez(canvas, i, if (elegido < 0) i % 8 else elegido, cantidad, t, w, medio, dir, salto, d)
		}
		postInvalidateDelayed(33L)
	}

	private fun burbujas(canvas: Canvas, t: Float, ancho: Float, medio: Float, dir: Float, salto: Float, d: Float) {
		for (i in 0 until prefs.getInt("burbujas_cantidad", 14)) {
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

	private fun pez(canvas: Canvas, i: Int, tipo: Int, cantidad: Int, t: Float, w: Float, medio: Float, dir: Float, salto: Float, d: Float) {
		val medusa = tipo == 5 || tipo == 6
		val vel = (if (medusa) 12f + i % 5 else 22f + (i * 13) % 40) * d
		if (Tiburones.hay) huida += 1.2f * d
		val x = (t * vel + i * w / cantidad + huida) % (w + 60f * d) - 30f * d
		val ciclo = (t + i * 1.7f) % (6f + i % 8)
		var y = medio + sin(t * 2f + i) * barra * 0.14f
		var giro = 0f
		var k = 0f
		if (ciclo < 1.6f) {
			k = sin(PI.toFloat() * ciclo / 1.6f)
			y += dir * k * salto
			if (tipo < 4) giro = atan2(dir * cos(PI.toFloat() * ciclo / 1.6f) * PI.toFloat() / 1.6f * salto, vel) * 180f / PI.toFloat()
		}
		val mueve = sin(t * 12f + i) * 2f
		canvas.save()
		canvas.translate(x, y)
		canvas.rotate(giro)
		canvas.scale(d, d)
		p.style = Paint.Style.FILL
		p.strokeCap = Paint.Cap.ROUND
		when (tipo) {
			0 -> payaso(canvas, mueve)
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
			5 -> medusa(canvas, t + i, 0xFFFF80CB.toInt(), 0xFFFFE0F2.toInt())
			6 -> medusa(canvas, t + i, 0xFF00E5FF.toInt(), 0xFFB2FFF9.toInt())
			else -> caballito(canvas, t + i)
		}
		canvas.restore()
	}

	private fun forma(canvas: Canvas, camino: Path, color: Int) {
		p.style = Paint.Style.FILL
		p.color = color
		canvas.drawPath(camino, p)
		p.style = Paint.Style.STROKE
		p.strokeWidth = 1f
		p.color = 0xFF1A1A1A.toInt()
		canvas.drawPath(camino, p)
		p.style = Paint.Style.FILL
	}

	private fun payaso(canvas: Canvas, mueve: Float) {
		val naranja = 0xFFFF6D00.toInt()
		val cola = Path()
		cola.moveTo(-9f, 0f)
		cola.cubicTo(-13f, -9f + mueve, -19f, -7f + mueve, -17f, mueve)
		cola.cubicTo(-19f, 7f + mueve, -13f, 9f + mueve, -9f, 0f)
		forma(canvas, cola, naranja)
		val aleta = Path()
		aleta.moveTo(-6f, -6f)
		aleta.cubicTo(-5f, -13f, 1f, -10f, 0f, -8f)
		aleta.cubicTo(5f, -13f, 8f, -9f, 6f, -6f)
		forma(canvas, aleta, naranja)
		val cuerpo = Path()
		cuerpo.moveTo(13f, 1f)
		cuerpo.cubicTo(12f, -9f, -2f, -11f, -11f, -2f)
		cuerpo.lineTo(-11f, 2f)
		cuerpo.cubicTo(-2f, 11f, 12f, 9f, 13f, 1f)
		forma(canvas, cuerpo, naranja)
		canvas.save()
		canvas.clipPath(cuerpo)
		for ((centro, ancho) in listOf(5f to 3.4f, -2f to 4f, -9f to 2.4f)) {
			val franja = Path()
			franja.moveTo(centro - ancho / 2f, -12f)
			franja.quadTo(centro + ancho, 0f, centro - ancho / 2f, 12f)
			franja.lineTo(centro + ancho / 2f, 12f)
			franja.quadTo(centro + ancho * 2f, 0f, centro + ancho / 2f, -12f)
			franja.close()
			forma(canvas, franja, Color.WHITE)
		}
		canvas.restore()
		val pecho = Path()
		pecho.moveTo(2f, 2f)
		pecho.cubicTo(-6f, 1f + mueve, -5f, 10f + mueve, 1f, 6f)
		pecho.close()
		forma(canvas, pecho, 0xFFFF9100.toInt())
		ovalo(canvas, 6f, -5f, 11f, 0f, Color.WHITE)
		ovalo(canvas, 7.8f, -4f, 10.8f, -1f, Color.BLACK)
		ovalo(canvas, 9.3f, -3.6f, 10.3f, -2.6f, Color.WHITE)
	}

	private fun medusa(canvas: Canvas, t: Float, color: Int, claro: Int) {
		val pulso = sin(t * 3.5f)
		val rx = 10f + pulso * 1.8f
		val ry = 10f - pulso * 1.5f
		p.style = Paint.Style.STROKE
		for (j in 0 until 7) {
			val inicio = -rx * 0.85f + j * rx * 1.7f / 6f
			val brazo = j in 2..4
			p.strokeWidth = if (brazo) 2.6f else 0.8f
			p.color = if (brazo) claro else color
			p.alpha = if (brazo) 170 else 220
			val largo = if (brazo) 17f else 28f
			val hilo = Path()
			hilo.moveTo(inicio, 0f)
			for (s in 1..10) hilo.lineTo(inicio * (1f - s * 0.03f) + sin(t * 4f - s * 0.7f + j) * s * 0.35f, s * largo / 10f)
			canvas.drawPath(hilo, p)
		}
		p.style = Paint.Style.FILL
		p.color = color
		p.alpha = 45
		canvas.drawCircle(0f, -ry * 0.4f, rx * 1.6f, p)
		val campana = Path()
		campana.moveTo(-rx, 0f)
		campana.cubicTo(-rx, -ry * 1.5f, rx, -ry * 1.5f, rx, 0f)
		for (j in 0 until 5) {
			val desde = rx - j * rx * 0.4f
			campana.quadTo(desde - rx * 0.2f, 3f, desde - rx * 0.4f, 0f)
		}
		campana.close()
		p.color = Color.WHITE
		p.shader = RadialGradient(0f, -ry * 0.6f, rx * 1.2f, claro, color, Shader.TileMode.CLAMP)
		p.alpha = 205
		canvas.drawPath(campana, p)
		p.shader = null
		p.color = 0xA0FFFFFF.toInt()
		canvas.drawOval(-rx * 0.6f, -ry * 1.0f, -rx * 0.1f, -ry * 0.65f, p)
		for (j in -1..1) canvas.drawCircle(j * rx * 0.35f, -ry * 0.3f, 1.3f, p)
	}

	private fun caballito(canvas: Canvas, t: Float) {
		val cuerpo = 0xFFFFB300.toInt()
		val borde = 0xFF8A4B00.toInt()
		val puntos = ArrayList<Triple<Float, Float, Float>>()
		fun curva(x0: Float, y0: Float, x1: Float, y1: Float, x2: Float, y2: Float, r0: Float, r1: Float) {
			for (s in 0..12) {
				val u = s / 12f
				val v = 1f - u
				puntos.add(Triple(v * v * x0 + 2f * v * u * x1 + u * u * x2, v * v * y0 + 2f * v * u * y1 + u * u * y2, r0 + (r1 - r0) * u))
			}
		}
		curva(1f, -10f, -5f, -6f, 1f, -2f, 3f, 4f)
		curva(1f, -2f, 8f, 3f, 0f, 7f, 4f, 2.8f)
		curva(0f, 7f, -7f, 11f, -2f, 15f, 2.8f, 1.6f)
		curva(-2f, 15f, 4f, 18f, 4f, 13f, 1.6f, 1f)
		curva(4f, 13f, 3f, 10f, 0f, 12f, 1f, 0.6f)
		val aleteo = sin(t * 16f) * 1.5f
		val aleta = Path()
		aleta.moveTo(-1f, -2f)
		aleta.quadTo(-11f + aleteo, -3f, -7f + aleteo, 4f)
		aleta.quadTo(-4f, 4f, 0f, 3f)
		aleta.close()
		forma(canvas, aleta, 0xC0FFE57F.toInt())
		p.color = borde
		for (q in puntos) canvas.drawCircle(q.first, q.second, q.third + 0.9f, p)
		canvas.drawCircle(2f, -12f, 5f, p)
		p.strokeWidth = 4.6f
		canvas.drawLine(3f, -11f, 12f, -8f, p)
		p.color = cuerpo
		for (q in puntos) canvas.drawCircle(q.first, q.second, q.third, p)
		canvas.drawCircle(2f, -12f, 4.1f, p)
		p.strokeWidth = 2.8f
		canvas.drawLine(3f, -11f, 12f, -8f, p)
		p.strokeWidth = 0.8f
		p.color = borde
		for (j in 0 until 6) canvas.drawLine(0f, -5f + j * 2.2f, 4f - j * 0.4f, -4f + j * 2.2f, p)
		for (j in 0 until 3) triangulo(canvas, -2f + j * 2f, -16f + j * 0.3f, -3f + j * 2.5f, -21f + j, 0.5f + j * 2f, -16f + j * 0.3f, 0xFFFF6F00.toInt())
		ovalo(canvas, 1.5f, -15f, 5.5f, -11f, Color.WHITE)
		ovalo(canvas, 3f, -14f, 5f, -12f, Color.BLACK)
	}

	private fun ovalo(canvas: Canvas, a: Float, b: Float, c: Float, e: Float, color: Int) {
		p.style = Paint.Style.FILL
		p.color = color
		canvas.drawOval(a, b, c, e, p)
	}

	private fun triangulo(canvas: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float, color: Int) {
		p.style = Paint.Style.FILL
		p.color = color
		val camino = Path()
		camino.moveTo(x1, y1)
		camino.lineTo(x2, y2)
		camino.lineTo(x3, y3)
		camino.close()
		canvas.drawPath(camino, p)
	}

	private fun ojo(canvas: Canvas, x: Float, y: Float) {
		ovalo(canvas, x - 2f, y - 2f, x + 2f, y + 2f, Color.WHITE)
		ovalo(canvas, x - 0.6f, y - 1f, x + 1.4f, y + 1f, Color.BLACK)
	}
}
