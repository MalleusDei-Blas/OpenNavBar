package com.zariep.opennavbar

import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.media.MediaPlayer
import android.os.*
import android.view.*
import androidx.preference.PreferenceManager
import java.util.Calendar
import kotlin.math.*
import kotlin.random.Random

object Fuegos {
	private var ctx: Context? = null
	private var vista: Cielo? = null
	private val principal = Handler(Looper.getMainLooper())
	private val show = Handler(Looper.getMainLooper())
	private val sonidos = HashMap<String, MediaPlayer>()
	private var ultimoDia = -1
	private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, k ->
		if (k == "fuegos_on") principal.post { revisar() }
	}
	private val apagar = Runnable { poner(false) }
	private val reloj = object : Runnable {
		override fun run() {
			val c = ctx ?: return
			val prefs = PreferenceManager.getDefaultSharedPreferences(c)
			val pantalla = (c.getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive
			val h = Calendar.getInstance()
			if (vista != null && !pantalla) poner(false)
			if (pantalla && prefs.getBoolean("fuegos_medianoche", true) && h.get(Calendar.HOUR_OF_DAY) == 0 &&
				h.get(Calendar.MINUTE) < 2 && ultimoDia != h.get(Calendar.DAY_OF_YEAR)) {
				ultimoDia = h.get(Calendar.DAY_OF_YEAR)
				poner(true)
				principal.postDelayed(apagar, 300000L)
			}
			principal.postDelayed(this, 2000L)
		}
	}

	fun start(c: Context) {
		parar()
		ctx = c
		val prefs = PreferenceManager.getDefaultSharedPreferences(c)
		prefs.edit().putBoolean("fuegos_on", false).apply()
		prefs.registerOnSharedPreferenceChangeListener(listener)
		principal.removeCallbacks(reloj)
		principal.post(reloj)
	}

	private fun poner(si: Boolean) {
		val c = ctx ?: return
		PreferenceManager.getDefaultSharedPreferences(c).edit().putBoolean("fuegos_on", si).apply()
	}

	private fun revisar() {
		val c = ctx ?: return
		val si = PreferenceManager.getDefaultSharedPreferences(c).getBoolean("fuegos_on", false)
		if (!si) {
			principal.removeCallbacks(apagar)
			parar()
			return
		}
		if (vista != null) return
		try {
			val v = Cielo(c)
			val lp = WindowManager.LayoutParams(
				WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
				WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
				WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
					WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
				PixelFormat.TRANSLUCENT)
			(c.getSystemService(Context.WINDOW_SERVICE) as WindowManager).addView(v, lp)
			vista = v
			for (n in listOf("salida", "grande", "fondo", "silbidos", "cascada", "medianas", "chispas", "cinco")) {
				val id = c.resources.getIdentifier("fw_$n", "raw", c.packageName)
				if (id != 0) MediaPlayer.create(c, id)?.let { sonidos[n] = it }
			}
			sonidos["fondo"]?.apply { isLooping = true; setVolume(0.35f, 0.35f); start() }
			sonidos["silbidos"]?.apply { isLooping = true; setVolume(0.2f, 0.2f); start() }
			ambiente()
			turno(0)
		} catch (e: Exception) {
			android.widget.Toast.makeText(c, "Error fuegos: $e", 1).show()
		}
	}

	private fun parar() {
		show.removeCallbacksAndMessages(null)
		for (s in sonidos.values) s.release()
		sonidos.clear()
		val v = vista ?: return
		try { (ctx?.getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(v) } catch (e: Exception) {}
		vista = null
	}

	private fun sonar(n: String) {
		sonidos[n]?.apply { seekTo(0); start() }
	}

	private fun dura(n: String, min: Long, max: Long) = (sonidos[n]?.duration?.toLong() ?: min).coerceIn(min, max)

	private fun despues(ms: Long, f: () -> Unit) {
		show.postDelayed({ f() }, ms)
	}

	private fun ambiente() {
		vista?.explotar(Random.nextFloat(), 0.1f + Random.nextFloat() * 0.45f, 4)
		despues(900L) { ambiente() }
	}

	private fun turno(n: Int) {
		for (s in listOf("salida", "grande", "cascada", "medianas", "chispas", "cinco")) {
			sonidos[s]?.let { if (it.isPlaying) it.pause() }
		}
		var largo = 10000L
		when (n % 5) {
			0 -> for (i in 0 until 2) despues(i * 5000L) {
				val sube = dura("salida", 600L, 3000L)
				sonar("salida")
				vista?.cohete(0.5f, 0.3f, sube, 0)
				despues(sube) { sonar("grande") }
			}
			1 -> {
				largo = dura("cascada", 5000L, 14000L)
				sonar("cascada")
				for (i in 0 until ((largo - 2000L) / 1500L).toInt()) despues(i * 1500L) { vista?.cohete(0.2f + Random.nextFloat() * 0.6f, 0.2f, 900L, 1) }
			}
			2 -> {
				largo = dura("medianas", 5000L, 14000L)
				sonar("medianas")
				for (i in 0 until ((largo - 1000L) / 1100L).toInt()) despues(i * 1100L) { vista?.cohete(0.15f + Random.nextFloat() * 0.7f, 0.2f + Random.nextFloat() * 0.25f, 800L, 2) }
			}
			3 -> {
				largo = dura("chispas", 5000L, 12000L)
				sonar("chispas")
				vista?.cohete(0.5f, 0.28f, 1500L, 3)
			}
			else -> {
				largo = 7000L
				sonar("cinco")
				for (i in 0 until 5) despues(i * 1100L) { vista?.cohete(0.15f + i * 0.175f, 0.2f + (i % 2) * 0.15f, 900L, 2) }
			}
		}
		despues(largo) { turno(n + 1) }
	}
}

private class Chispa(val x: Float, val y: Float, val vx: Float, val vy: Float, val nace: Long, val vida: Float, val color: Int, val cae: Float, val cola: Float)
private class Cohete(val x: Float, val fin: Float, val nace: Long, val dura: Long, val tipo: Int)

private class Cielo(context: Context) : View(context) {
	private val p = Paint(Paint.ANTI_ALIAS_FLAG)
	private val chispas = ArrayList<Chispa>()
	private val cohetes = ArrayList<Cohete>()
	private val colores = intArrayOf(0xFFFF4060.toInt(), 0xFFFFD040.toInt(), 0xFF40E0FF.toInt(), 0xFF70FF60.toInt(), 0xFFD070FF.toInt(), 0xFFFFFFFF.toInt())
	private val dp = context.resources.displayMetrics.density

	fun cohete(x: Float, y: Float, dura: Long, tipo: Int) {
		cohetes.add(Cohete(x, y, SystemClock.uptimeMillis(), dura, tipo))
	}

	fun explotar(fx: Float, fy: Float, tipo: Int) {
		if (width == 0 || chispas.size > 900) return
		val cuantas = intArrayOf(260, 110, 90, 200, 30)[tipo]
		val radio = width * floatArrayOf(0.6f, 0.32f, 0.3f, 0.45f, 0.1f)[tipo]
		val unico = colores[Random.nextInt(5)]
		val ahora = SystemClock.uptimeMillis()
		for (i in 0 until cuantas) {
			val a = Random.nextFloat() * 6.2832f
			val v = radio * 2f * (if (tipo == 0 && i % 2 == 0) 0.95f else sqrt(Random.nextFloat()))
			val color = if (tipo == 1) 0xFFFFC34D.toInt() else if (tipo == 0 || tipo == 3) colores[i % 6] else unico
			val vida = if (tipo == 1) 3.2f else if (tipo == 4) 0.9f else 1.5f + Random.nextFloat() * 0.8f
			chispas.add(Chispa(fx * width, fy * height, cos(a) * v, sin(a) * v, ahora, vida, color,
				(if (tipo == 1) 90f else 30f) * dp, if (tipo == 1) 0.35f else 0.07f))
		}
	}

	override fun onDraw(canvas: Canvas) {
		val ahora = SystemClock.uptimeMillis()
		p.strokeCap = Paint.Cap.ROUND
		val it = cohetes.iterator()
		val listos = ArrayList<Cohete>()
		while (it.hasNext()) {
			val c = it.next()
			val k = (ahora - c.nace).toFloat() / c.dura
			if (k >= 1f) {
				listos.add(c)
				it.remove()
				continue
			}
			val x = c.x * width
			val y = height - (height - c.fin * height) * (1f - (1f - k) * (1f - k))
			p.color = 0xFFFFE9A0.toInt()
			p.strokeWidth = 4f * dp
			canvas.drawLine(x, y, x, y + 40f * dp * (1f - k), p)
			p.strokeWidth = 2f * dp
			for (j in 0 until if (c.tipo == 3) 18 else 4) {
				canvas.drawPoint(x + (Random.nextFloat() - 0.5f) * 24f * dp, y + Random.nextFloat() * 60f * dp, p)
			}
		}
		for (c in listos) explotar(c.x, c.fin, c.tipo)
		chispas.removeAll { (ahora - it.nace) / 1000f > it.vida }
		for (c in chispas) {
			val t = (ahora - c.nace) / 1000f
			val antes = maxOf(0f, t - c.cola)
			val f = (1f - exp(-2f * t)) / 2f
			val g = (1f - exp(-2f * antes)) / 2f
			p.color = c.color
			p.alpha = (255 * (1f - t / c.vida)).toInt().coerceIn(0, 255)
			p.strokeWidth = 2.5f * dp
			canvas.drawLine(c.x + c.vx * g, c.y + c.vy * g + c.cae * antes * antes, c.x + c.vx * f, c.y + c.vy * f + c.cae * t * t, p)
		}
		postInvalidateDelayed(25L)
	}
}
