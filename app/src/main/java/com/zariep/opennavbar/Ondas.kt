package com.zariep.opennavbar

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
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

	fun start(c: Context) {
		quitar()
		ctx = c
		val prefs = PreferenceManager.getDefaultSharedPreferences(c)
		prefs.registerOnSharedPreferenceChangeListener(listener)
		principal.post { revisar() }
	}

	private fun quitar() {
		val v = vista ?: return
		try { (ctx?.getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(v) } catch (e: Exception) {}
		vista = null
	}

	private fun revisar() {
		val c = ctx ?: return
		val prefs = PreferenceManager.getDefaultSharedPreferences(c)
		if (!activo(prefs)) {
			quitar()
			return
		}
		if (vista != null) {
			vista?.invalidate()
			return
		}
		try {
			val v = VistaOndas(c)
			val lp = WindowManager.LayoutParams(
				WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
				WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
				WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
					WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
				PixelFormat.TRANSLUCENT)
			(c.getSystemService(Context.WINDOW_SERVICE) as WindowManager).addView(v, lp)
			vista = v
		} catch (e: Exception) {
			android.widget.Toast.makeText(c, "Error ondas: $e", 1).show()
		}
	}
}

private class VistaOndas(context: Context) : View(context) {
	private val puntos = 25
	private val alturas = Array(3) { FloatArray(puntos) }
	private val colores = intArrayOf(0xFF2AE8DE.toInt(), 0xFFD000D0.toInt(), 0xFFF2F6FF.toInt())
	private val p = Paint(Paint.ANTI_ALIAS_FLAG)
	private val camino = Path()

	override fun onDraw(canvas: Canvas) {
		val prefs = PreferenceManager.getDefaultSharedPreferences(context)
		val pantalla = (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive
		if (!pantalla) {
			postInvalidateDelayed(1000L)
			return
		}
		AudioLevels.poll(context.applicationContext)
		val alto = (10f + prefs.getInt("ondas_grosor", 5) * 4.8f) * resources.displayMetrics.density
		val rapidez = 0.12f + prefs.getInt("ondas_velocidad", 5) * 0.066f
		var fuerza = 0f
		for (capa in 0 until 3) {
			for (i in 0 until puntos) {
				val u = i / (puntos - 1f)
				val lejos = abs(u - 0.5f + (capa - 1) * 0.06f) * 2f
				val banda = (lejos * (AudioLevels.BANDS - 4)).toInt() + capa
				val borde = sin(PI.toFloat() * u)
				val meta = AudioLevels.levels[banda.coerceIn(0, AudioLevels.BANDS - 1)] * borde
				alturas[capa][i] += (meta - alturas[capa][i]) * rapidez
				if (alturas[capa][i] > fuerza) fuerza = alturas[capa][i]
			}
		}
		if (fuerza > 0.02f) {
			if (prefs.getBoolean("ondas_abajo", false)) dibujar(canvas, height.toFloat(), -alto)
			if (prefs.getBoolean("ondas_arriba", false)) dibujar(canvas, 0f, alto)
		}
		postInvalidateDelayed(if (AudioLevels.idleFrames > 25) 250L else 33L)
	}

	private fun dibujar(canvas: Canvas, piso: Float, alto: Float) {
		val extender = PreferenceManager.getDefaultSharedPreferences(context).getInt("ondas_extender", 10)
		val ancho = width * (0.4f + extender * 0.06f)
		val inicio = (width - ancho) / 2f
		val paso = ancho / (puntos - 1f)
		for (capa in 0 until 3) {
			val h = alturas[capa]
			val escala = if (capa == 2) 0.7f else 1f
			camino.reset()
			camino.moveTo(inicio, piso)
			for (i in 1 until puntos - 1) {
				val y = piso + alto * h[i] * escala
				val siguiente = piso + alto * h[i + 1] * escala
				camino.quadTo(inicio + i * paso, y, inicio + (i + 0.5f) * paso, (y + siguiente) / 2f)
			}
			camino.lineTo(inicio + ancho, piso)
			camino.close()
			p.color = colores[capa]
			p.alpha = if (capa == 2) 235 else 210
			canvas.drawPath(camino, p)
		}
	}
}
