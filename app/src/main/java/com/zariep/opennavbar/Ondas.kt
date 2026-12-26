package com.zariep.opennavbar

import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.View
import android.view.WindowManager
import androidx.preference.PreferenceManager
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

object Ondas {
	private var ctx: Context? = null
	private var vista: View? = null
	private val principal = Handler(Looper.getMainLooper())
	private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, k ->
		if (k != null && k.startsWith("ondas_")) principal.post { revisar() }
	}

	fun activo(prefs: SharedPreferences) = prefs.getBoolean("ondas_on",
		prefs.getBoolean("ondas_abajo", false) || prefs.getBoolean("ondas_arriba", false))

	fun colores(prefs: SharedPreferences): MutableList<Int> {
		val lista = ArrayList<Int>()
		for (s in (prefs.getString("ondas_colores", "#2AE8DE,#E4E4E4,#D000D0") ?: "").split(",")) {
			try { lista.add(Color.parseColor(s)) } catch (e: Exception) {}
		}
		if (lista.isEmpty()) lista.add(0xFF2AE8DE.toInt())
		return lista
	}

	private var prueba: View? = null

	private fun capaCompleta(): WindowManager.LayoutParams {
		val lp = WindowManager.LayoutParams(
			WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
			WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
			WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
				WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
			PixelFormat.TRANSLUCENT)
		if (android.os.Build.VERSION.SDK_INT >= 28) lp.layoutInDisplayCutoutMode =
			WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
		if (android.os.Build.VERSION.SDK_INT >= 30) lp.fitInsetsTypes = 0
		return lp
	}

	fun probarMarco(si: Boolean) {
		val c = ctx ?: return
		val wm = c.getSystemService(Context.WINDOW_SERVICE) as WindowManager
		try {
			if (si && prueba == null) {
				val v = Marco(c)
				wm.addView(v, capaCompleta())
				prueba = v
			} else if (!si) {
				prueba?.let { wm.removeView(it) }
				prueba = null
			}
		} catch (e: Exception) {
			android.widget.Toast.makeText(c, "Error borde: $e", 1).show()
		}
	}

	fun start(c: Context) {
		quitar()
		ctx = c
		PreferenceManager.getDefaultSharedPreferences(c).registerOnSharedPreferenceChangeListener(listener)
		principal.post { revisar() }
	}

	private fun quitar() {
		val v = vista ?: return
		try { (ctx?.getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(v) } catch (e: Exception) {}
		vista = null
	}

	private fun revisar() {
		val c = ctx ?: return
		if (!activo(PreferenceManager.getDefaultSharedPreferences(c))) {
			quitar()
			return
		}
		if (vista != null) {
			vista?.invalidate()
			return
		}
		try {
			val v = VistaOndas(c)
			(c.getSystemService(Context.WINDOW_SERVICE) as WindowManager).addView(v, capaCompleta())
			vista = v
		} catch (e: Exception) {
			android.widget.Toast.makeText(c, "Error ondas: $e", 1).show()
		}
	}
}

private class VistaOndas(context: Context) : View(context) {
	private val puntos = 33
	private val alturas = Array(6) { FloatArray(puntos) }
	private val p = Paint(Paint.ANTI_ALIAS_FLAG)
	private val camino = Path()
	private val marco = RectF()
	private val giro = Matrix()
	private var fase = 0f
	private val picos = FloatArray(3) { 0.25f }

	override fun onDraw(canvas: Canvas) {
		if (!(context.getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive) {
			postInvalidateDelayed(1000L)
			return
		}
		val prefs = PreferenceManager.getDefaultSharedPreferences(context)
		val d = resources.displayMetrics.density
		AudioLevels.poll(context.applicationContext)
		val colores = Ondas.colores(prefs)
		val capas = minOf(6, maxOf(3, colores.size))
		val rapidez = 0.12f + prefs.getInt("ondas_velocidad", 5) * 0.066f
		val alto = (10f + prefs.getInt("ondas_grosor", 5) * 4.8f) * d
		val parte = 0.4f + prefs.getInt("ondas_extender", 10) * 0.06f
		var fuerza = 0f
		var media = 0f
		val grupos = arrayOf(0 to 6, 6 to 14, 14 to AudioLevels.BANDS)
		for (g in 0 until 3) {
			var m = 0f
			for (k in grupos[g].first until grupos[g].second) if (AudioLevels.levels[k] > m) m = AudioLevels.levels[k]
			picos[g] = maxOf(m, picos[g] * 0.995f, 0.25f)
		}
		for (capa in 0 until capas) {
			val g = capa % 3
			val (desde, hasta) = grupos[g]
			val centro = 0.22f + g * 0.28f + (capa / 3) * 0.1f
			for (i in 0 until puntos) {
				val u = i / (puntos - 1f)
				val t = (u - centro) / 0.52f + 0.5f
				var meta = 0f
				if (t > 0f && t < 1f) {
					val pos = desde + t * (hasta - desde - 1)
					val k = pos.toInt().coerceIn(desde, hasta - 1)
					val k2 = minOf(k + 1, hasta - 1)
					val nivel = AudioLevels.levels[k] + (AudioLevels.levels[k2] - AudioLevels.levels[k]) * (pos - k)
					val x = (nivel / picos[g]).coerceIn(0f, 1f)
					val campana = sin(PI.toFloat() * t)
					meta = x * x * campana * campana
				}
				val paso = if (meta > alturas[capa][i]) 0.55f + rapidez * 0.45f else rapidez * 0.55f
				alturas[capa][i] += (meta - alturas[capa][i]) * paso.coerceAtMost(1f)
				if (alturas[capa][i] > fuerza) fuerza = alturas[capa][i]
				media += alturas[capa][i]
			}
		}
		media = (media / (capas * puntos) * 2.5f).coerceAtMost(1f)
		fase += 0.05f + rapidez * 0.25f
		if (fuerza > 0.02f) {
			val estilo = prefs.getString("ondas_estilo", "flat") ?: "flat"
			if (estilo == "side_lights") resplandor(canvas, colores, alto, parte, media)
			else if (estilo == "around") alrededor(canvas, prefs, colores, media)
			else {
				// el segundo color va arriba de todos
				val orden = (0 until capas).sortedBy { if (it == 1) 1 else 0 }
				for (capa in orden) {
					p.color = colores[capa % colores.size]
					p.alpha = 215
					if (estilo == "flat") {
						if (prefs.getBoolean("ondas_abajo", false)) onda(canvas, capa, height.toFloat(), -alto, parte, false, false)
						if (prefs.getBoolean("ondas_arriba", false)) onda(canvas, capa, 0f, alto, parte, false, false)
					} else {
						val aleteo = estilo == "side_flutter"
						onda(canvas, capa, 0f, alto * 0.8f, parte, true, aleteo)
						onda(canvas, capa, width.toFloat(), -alto * 0.8f, parte, true, aleteo)
					}
				}
			}
		}
		postInvalidateDelayed(if (AudioLevels.idleFrames > 25) 250L else 33L)
	}

	private fun onda(canvas: Canvas, capa: Int, piso: Float, alto: Float, parte: Float, costado: Boolean, aleteo: Boolean) {
		val total = if (costado) height.toFloat() else width.toFloat()
		val largo = total * parte
		val inicio = (total - largo) / 2f
		val paso = largo / (puntos - 1f)
		val h = alturas[capa]
		fun a(i: Int): Float {
			var v = h[i]
			if (aleteo) v = v * (0.6f + 0.4f * sin(i * 1.1f + fase + capa * 2f)) + 0.08f * sin(PI.toFloat() * i / (puntos - 1f))
			return piso + alto * v
		}
		camino.reset()
		if (costado) camino.moveTo(piso, inicio) else camino.moveTo(inicio, piso)
		for (i in 1 until puntos - 1) {
			val pos = inicio + i * paso
			val medio = (a(i) + a(i + 1)) / 2f
			if (costado) camino.quadTo(a(i), pos, medio, pos + paso / 2f)
			else camino.quadTo(pos, a(i), pos + paso / 2f, medio)
		}
		if (costado) camino.lineTo(piso, inicio + largo) else camino.lineTo(inicio + largo, piso)
		val color = p.color or 0xFF000000.toInt()
		val suave = color and 0x00FFFFFF
		val cresta = piso + alto
		p.shader = if (costado) LinearGradient(piso, 0f, cresta, 0f, color, suave or 0x30000000, Shader.TileMode.CLAMP)
			else LinearGradient(0f, piso, 0f, cresta, color, suave or 0x30000000, Shader.TileMode.CLAMP)
		p.alpha = 200
		canvas.drawPath(camino, p)
		p.shader = null
		p.style = Paint.Style.STROKE
		val d = resources.displayMetrics.density
		for ((grosor, alfa) in listOf(9f to 30, 4.5f to 70, 1.8f to 255)) {
			p.color = color
			p.alpha = alfa
			p.strokeWidth = grosor * d
			canvas.drawPath(camino, p)
		}
		p.color = 0xB4FFFFFF.toInt()
		p.strokeWidth = 0.7f * d
		canvas.drawPath(camino, p)
		p.style = Paint.Style.FILL
	}

	private fun gama(colores: List<Int>): IntArray = (colores + colores[0]).toIntArray()

	private fun resplandor(canvas: Canvas, colores: List<Int>, alto: Float, parte: Float, media: Float) {
		val arriba = height * (1f - parte) / 2f
		val abajo = height - arriba
		val ancho = alto * (0.3f + media * 2.5f)
		p.shader = LinearGradient(0f, arriba, 0f, abajo, gama(colores), null, Shader.TileMode.CLAMP)
		p.alpha = (25 + media * 90).toInt().coerceIn(0, 90)
		for (k in 1..7) {
			val x = ancho * k / 7f
			canvas.drawRoundRect(-x, arriba, x, abajo, x, x * 3f, p)
			canvas.drawRoundRect(width - x, arriba, width + x, abajo, x, x * 3f, p)
		}
		p.shader = null
	}

	private fun alrededor(canvas: Canvas, prefs: SharedPreferences, colores: List<Int>, media: Float) {
		val d = resources.displayMetrics.density
		val sup = prefs.getInt("borde_sup", 0) * 0.8f * d
		val inf = prefs.getInt("borde_inf", 0) * 0.8f * d
		val izq = prefs.getInt("borde_ini", 0) * 0.8f * d
		val der = prefs.getInt("borde_fin", 0) * 0.8f * d
		val radio = prefs.getInt("borde_radio", 30) * d
		val linea = (2f + prefs.getInt("borde_ancho", 3)) * d * (0.6f + media * 2f)
		marco.set(izq + linea / 2f, sup + linea / 2f, width - der - linea / 2f, height - inf - linea / 2f)
		val barrido = SweepGradient(marco.centerX(), marco.centerY(), gama(colores), null)
		giro.setRotate(fase * 40f % 360f, marco.centerX(), marco.centerY())
		barrido.setLocalMatrix(giro)
		p.shader = barrido
		p.style = Paint.Style.STROKE
		for ((grosor, alfa) in listOf(3.5f to 35, 2f to 80, 1f to 255)) {
			p.strokeWidth = linea * grosor
			p.alpha = alfa
			canvas.drawRoundRect(marco, radio, radio, p)
		}
		p.style = Paint.Style.FILL
		p.shader = null
	}
}
