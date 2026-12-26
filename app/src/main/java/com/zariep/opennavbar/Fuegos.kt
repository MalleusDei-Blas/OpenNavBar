package com.zariep.opennavbar

import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaPlayer
import android.media.audiofx.LoudnessEnhancer
import java.nio.ByteOrder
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
	private var pendiente = false
	private var programado = 0L
	private var anioCuenta = 0

	private fun nochevieja() {
		parar()
		pendiente = true
		principal.removeCallbacks(apagar)
		poner(true)
		revisar()
		principal.postDelayed(apagar, 310000L)
	}
	private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, k ->
		if (k == "fuegos_on") principal.post { revisar() }
	}
	private val apagar = Runnable { poner(false) }
	private val reloj = object : Runnable {
		override fun run() {
			val c = ctx ?: return
			val prefs = PreferenceManager.getDefaultSharedPreferences(c)
			val pantalla = (c.getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive
			if (vista != null && !pantalla) poner(false)
			if (pantalla && prefs.getBoolean("fuegos_medianoche", true)) {
				val ahora = System.currentTimeMillis()
				val cuando = Calendar.getInstance()
				cuando.set(cuando.get(Calendar.YEAR), prefs.getInt("fuegos_mes", 0), prefs.getInt("fuegos_dia", 1),
					prefs.getInt("fuegos_hora", 0), prefs.getInt("fuegos_min", 0), 0)
				cuando.set(Calendar.MILLISECOND, 0)
				if (cuando.timeInMillis < ahora - 60000L) cuando.add(Calendar.YEAR, 1)
				val falta = cuando.timeInMillis - ahora
				if (falta > 0L && falta <= 20000L && programado != cuando.timeInMillis) {
					programado = cuando.timeInMillis
					principal.postDelayed({ nochevieja() }, maxOf(0L, falta - 10000L))
				}
			}
			principal.postDelayed(this, 2000L)
		}
	}

	private val golpes = java.util.concurrent.ConcurrentHashMap<String, List<Long>>()
	private val principales = java.util.concurrent.ConcurrentHashMap<String, Long>()
	private val potencia = ArrayList<LoudnessEnhancer>()
	private val nombres = listOf("salida", "grande", "fondo", "silbidos", "cascada", "medianas", "chispas", "cinco", "petardos", "destellos", "peonia", "bolita", "cris_salida", "foto_salida", "foto_exp")

	private var mano: Cielo? = null
	private var ultimoDedo = 0

	private val quitarMano = Runnable {
		val v = mano
		if (v != null) {
			try { (ctx?.getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(v) } catch (e: Exception) {}
			mano = null
		}
	}

	fun tirar(dedoX: Float) {
		val c = ctx ?: return
		try {
			var v = vista?.takeIf { it.visibility == View.VISIBLE } ?: mano
			if (v == null) {
				val nueva = Cielo(c)
				val lp = WindowManager.LayoutParams(
					WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
					WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
					WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
						WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
					PixelFormat.TRANSLUCENT)
				(c.getSystemService(Context.WINDOW_SERVICE) as WindowManager).addView(nueva, lp)
				mano = nueva
				v = nueva
			}
			val x = (dedoX / c.resources.displayMetrics.widthPixels).coerceIn(0.1f, 0.9f)
			v.cohete(x, 0.15f + Random.nextFloat() * 0.3f, 900L, listOf(14, 15, 16).filter { it != ultimoDedo }.random().also { ultimoDedo = it })
			tocar(c, "foto_salida", 0L, 900L)
			tocar(c, "foto_exp", maxOf(0L, 900L - (principales["foto_exp"] ?: 0L)), 0L)
			if (mano != null) {
				principal.removeCallbacks(quitarMano)
				principal.postDelayed(quitarMano, 8000L)
			}
		} catch (e: Exception) {
			android.widget.Toast.makeText(c, "Error fuegos: $e", 1).show()
		}
	}

	private fun tocar(c: Context, n: String, espera: Long, corte: Long) {
		val id = c.resources.getIdentifier("fw_$n", "raw", c.packageName)
		if (id == 0) return
		principal.postDelayed({
			MediaPlayer.create(c, id)?.let { m ->
				var libre = false
				val soltar = {
					if (!libre) {
						libre = true
						m.release()
					}
				}
				m.setOnCompletionListener { soltar() }
				m.start()
				if (corte > 0L) principal.postDelayed({ soltar() }, corte)
			}
		}, espera)
	}

	fun start(c: Context) {
		parar()
		ctx = c
		val prefs = PreferenceManager.getDefaultSharedPreferences(c)
		prefs.edit().putBoolean("fuegos_on", false).apply()
		prefs.registerOnSharedPreferenceChangeListener(listener)
		Thread {
			for (n in nombres) {
				val id = c.resources.getIdentifier("fw_$n", "raw", c.packageName)
				if (id != 0) analizar(c, id, n)
			}
		}.start()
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
			v.visibility = View.INVISIBLE
			enInicio = false
			mirar()
			for (n in nombres + "cascada2") {
				val id = c.resources.getIdentifier("fw_" + n.removeSuffix("2"), "raw", c.packageName)
				if (id != 0) MediaPlayer.create(c, id)?.let { sonidos[n] = it }
			}
			subir("petardos", 1000)
			subir("chispas", 1500)
			subir("cascada", 2000)
			subir("cascada2", 2000)
			volumen(1f)
			val contar = pendiente || PreferenceManager.getDefaultSharedPreferences(c).getBoolean("fuegos_contar", false)
			pendiente = false
			if (contar) v.contar()
			despues(if (contar) 10000L else 0L) {
				for (n in listOf("fondo", "silbidos", "petardos")) bucle(n)
				turno(0)
			}
			
		} catch (e: Exception) {
			android.widget.Toast.makeText(c, "Error fuegos: $e", 1).show()
		}
	}

	private var enInicio = false

	private fun mirar() {
		val v = vista ?: return
		val s = ctx as? android.accessibilityservice.AccessibilityService
		if (s != null) {
			try {
				val alto = s.resources.displayMetrics.heightPixels
				val ventanas = s.windows
				val cortina = ventanas.any { w ->
					val r = Rect()
					w.getBoundsInScreen(r)
					w.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_SYSTEM && r.height() > alto / 2
				}
				val app = ventanas.filter { it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION }
					.maxByOrNull { it.layer }?.root?.packageName?.toString()
				if (app != null) {
					val casa = android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME)
					enInicio = s.packageManager.queryIntentActivities(casa, 0).any {
						it.activityInfo.packageName == app && app != "com.android.settings"
					}
				}
				val nuevo = if (enInicio && !cortina) View.VISIBLE else View.INVISIBLE
				if (v.visibility != nuevo) {
					v.visibility = nuevo
					v.invalidate()
				}
			} catch (e: Exception) {}
		}
		despues(400L) { mirar() }
	}

	private fun parar() {
		show.removeCallbacksAndMessages(null)
		for (e in potencia) e.release()
		potencia.clear()
		for (s in sonidos.values) s.release()
		sonidos.clear()
		val v = vista ?: return
		try { (ctx?.getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(v) } catch (e: Exception) {}
		vista = null
	}

	private fun subir(n: String, ganancia: Int) {
		val s = sonidos[n] ?: return
		try {
			potencia.add(LoudnessEnhancer(s.audioSessionId).apply { setTargetGain(ganancia); enabled = true })
		} catch (e: Exception) {}
	}

	private fun volumen(k: Float) {
		sonidos["petardos"]?.setVolume(k, k)
		sonidos["fondo"]?.setVolume(0.35f * k, 0.35f * k)
		sonidos["silbidos"]?.setVolume(0.2f * k, 0.2f * k)
	}

	private fun sonar(n: String) {
		sonidos[n]?.apply { seekTo(0); start() }
	}

	private fun dura(n: String) = (sonidos[n]?.duration?.toLong() ?: 5000L).coerceIn(1000L, 30000L)

	private fun despues(ms: Long, f: () -> Unit) {
		show.postDelayed({ f() }, ms)
	}

	private fun azar(tipo: Int) {
		vista?.explotar(0.08f + Random.nextFloat() * 0.84f, 0.08f + Random.nextFloat() * 0.55f, tipo)
	}

	private fun bucle(n: String) {
		sonar(n)
		for (g in golpes[n].orEmpty()) despues(g) {
			if (n == "petardos") { azar(2); azar(4) } else azar(4)
		}
		despues(dura(n)) { bucle(n) }
	}

	private fun cohete(x: Float, y: Float, explota: Long, tipo: Int) {
		val sube = explota.coerceIn(50L, 900L)
		despues(maxOf(0L, explota - sube)) { vista?.cohete(x, y, sube, tipo) }
	}

	private fun lista(n: String) = golpes[n]?.takeIf { it.isNotEmpty() } ?: listOf(900L)

	private fun turno(n: Int) {
		val m = (n + 8) % 9
		volumen(if (m == 1) 0.2f else if (m in 5..7) 0.4f else 1f)
		var largo = 10000L
		when (m) {
			8 -> {
				val sube = dura("foto_salida").coerceAtMost(3000L)
				val golpe = principales["foto_exp"] ?: 0L
				largo = sube + golpe + 4000L
				sonar("foto_salida")
				vista?.cohete(0.5f, 0.32f, sube + golpe, 14)
				despues(sube) { sonar("foto_exp") }
			}
			0 -> for (i in 0 until 2) despues(i * 5000L) {
				val sube = dura("salida").coerceAtMost(3000L)
				val golpe = principales["grande"] ?: 0L
				sonar("salida")
				vista?.cohete(0.5f, 0.3f, sube + golpe, 0)
				despues(sube) { sonar("grande") }
			}
			1 -> {
				val una = dura("cascada")
				largo = una * 2 + 500L
				for (vuelta in 0 until 2) {
					val desde = vuelta * (una + 500L)
					despues(desde) { sonar("cascada"); sonar("cascada2") }
					despues(desde + lista("cascada").first() + 600L) { sonar("destellos") }
					lista("cascada").forEachIndexed { i, g ->
						val paso = if (i % 8 < 5) i % 8 else 8 - i % 8
						val x = if (vuelta == 0) 0.12f + paso * 0.19f else 0.88f - paso * 0.19f
						cohete(x, 0.16f + (i % 3) * 0.08f, desde + g, 13)
					}
				}
			}
			2 -> {
				largo = dura("medianas")
				sonar("medianas")
				for (g in lista("medianas")) cohete(0.15f + Random.nextFloat() * 0.7f, 0.2f + Random.nextFloat() * 0.25f, g, 2)
			}
			3 -> {
				val fuerte = principales["chispas"] ?: 1500L
				largo = maxOf(dura("chispas"), fuerte + 2500L)
				sonar("chispas")
				vista?.cohete(0.5f, 0.28f, fuerte.coerceIn(300L, 9000L), 3)
				for (g in golpes["chispas"].orEmpty()) if (kotlin.math.abs(g - fuerte) > 300L) despues(g) { azar(2) }
			}
			5 -> {
				val g = principales["peonia"] ?: 900L
				largo = maxOf(dura("peonia"), g + 3000L)
				sonar("peonia")
				cohete(0.5f, 0.3f, g, 10)
			}
			6 -> {
				val g = principales["bolita"] ?: 900L
				val sube = g.coerceIn(300L, 3000L)
				largo = maxOf(dura("bolita"), g + 3500L)
				sonar("bolita")
				despues(maxOf(0L, g - sube)) { vista?.cohete(0.5f, 0.3f, sube, 11) }
			}
			7 -> {
				val sube = dura("cris_salida").coerceAtMost(3000L)
				val golpe = principales["grande"] ?: 0L
				largo = sube + maxOf(dura("grande"), golpe + 3000L)
				sonar("cris_salida")
				vista?.cohete(0.5f, 0.3f, sube + golpe, 12)
				despues(sube) { sonar("grande") }
			}
			else -> {
				largo = maxOf(7000L, dura("cinco"))
				sonar("cinco")
				lista("cinco").forEachIndexed { i, g -> cohete(0.15f + (i % 5) * 0.175f, 0.2f + (i % 2) * 0.15f, g, 2) }
			}
		}
		despues(largo) { turno(n + 1) }
	}

	private fun analizar(c: Context, id: Int, nombre: String) {
		try {
			val ex = MediaExtractor()
			c.resources.openRawResourceFd(id).use { ex.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
			val formato = ex.getTrackFormat(0)
			ex.selectTrack(0)
			val dec = MediaCodec.createDecoderByType(formato.getString(MediaFormat.KEY_MIME)!!)
			dec.configure(formato, null, null, 0)
			dec.start()
			val picos = HashMap<Long, Int>()
			val info = MediaCodec.BufferInfo()
			var fin = false
			var vueltas = 0
			while (vueltas++ < 40000) {
				if (!fin) {
					val i = dec.dequeueInputBuffer(5000L)
					if (i >= 0) {
						val n = ex.readSampleData(dec.getInputBuffer(i)!!, 0)
						if (n < 0) {
							dec.queueInputBuffer(i, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
							fin = true
						} else {
							dec.queueInputBuffer(i, 0, n, ex.sampleTime, 0)
							ex.advance()
						}
					}
				}
				val o = dec.dequeueOutputBuffer(info, 5000L)
				if (o >= 0) {
					val muestras = dec.getOutputBuffer(o)!!.order(ByteOrder.nativeOrder()).asShortBuffer()
					var m = 0
					var cuenta = 0
					while (muestras.hasRemaining()) {
						m = maxOf(m, kotlin.math.abs(muestras.get().toInt()))
						cuenta++
						if (cuenta % 1024 == 0 || !muestras.hasRemaining()) {
							val porSegundo = formato.getInteger(MediaFormat.KEY_SAMPLE_RATE).toLong() * formato.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
							val k = (info.presentationTimeUs + cuenta * 1000000L / porSegundo) / 50000L
							picos[k] = maxOf(picos[k] ?: 0, m)
							m = 0
						}
					}
					dec.releaseOutputBuffer(o, false)
					if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
				}
			}
			dec.release()
			ex.release()
			val tope = picos.values.maxOrNull() ?: return
			fun salto(k: Long) = (picos[k] ?: 0) - ((picos[k - 1] ?: 0) + (picos[k - 2] ?: 0) + (picos[k - 3] ?: 0)) / 3
			val lista = ArrayList<Long>()
			var ultimo = -100L
			for (k in picos.keys.sorted()) {
				if (picos[k]!! > tope / 4 && salto(k) > tope / 8 && k - ultimo >= 6L) {
					lista.add(k * 50L)
					ultimo = k
				}
			}
			golpes[nombre] = lista
			val desde = if (nombre == "chispas") 14L else 0L
			picos.keys.filter { it >= desde }.maxByOrNull { salto(it) }?.let { principales[nombre] = it * 50L }
		} catch (e: Exception) {}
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

	private class Brasa(val x: Float, val y: Float, val vel: Float, val fase: Float, val nace: Long)
	private val brasas = ArrayList<Brasa>()
	private val humos = ArrayList<Brasa>()

	private fun efectos(x: Float, y: Float, radio: Float) {
		val ahora = SystemClock.uptimeMillis()
		if (humos.size < 10) humos.add(Brasa(x, y, radio * 0.5f, 0f, ahora))
		for (i in 0 until 22) {
			if (brasas.size >= 160) break
			brasas.add(Brasa(x + (Random.nextFloat() - 0.5f) * radio * 1.6f, y + (Random.nextFloat() - 0.5f) * radio,
				(120f + Random.nextFloat() * 160f) * dp, Random.nextFloat() * 6.28f, ahora))
		}
	}

	private fun dibujarEfectos(canvas: Canvas, ahora: Long) {
		humos.removeAll { ahora - it.nace > 2500L }
		for (h in humos) {
			val k = (ahora - h.nace) / 2500f
			p.color = 0xFFB0B8C8.toInt()
			p.alpha = (28 * (1f - k)).toInt()
			for (j in 0 until 4) {
				val ang = j * 1.7f
				canvas.drawCircle(h.x + cos(ang) * h.vel * 0.5f * (0.4f + k), h.y + sin(ang) * h.vel * 0.3f - k * 40f * dp, h.vel * (0.35f + 0.5f * k), p)
			}
		}
		brasas.removeAll { it.y + it.vel * (ahora - it.nace) / 1000f > height }
		var i = 0
		for (b in brasas) {
			val s = (ahora - b.nace) / 1000f
			val x = b.x + sin(s * 3f + b.fase) * 12f * dp
			val y = b.y + b.vel * s
			val paso = (ahora / 100L).toInt() + i++
			p.color = colores[paso % 6]
			p.strokeWidth = 1.5f * dp
			canvas.drawCircle(x, y, (if (paso % 3 == 0) 3.5f else 2f) * dp, p)
			if (paso % 5 == 0) {
				canvas.drawLine(x - 9f * dp, y, x + 9f * dp, y, p)
				canvas.drawLine(x, y - 9f * dp, x, y + 9f * dp, p)
			}
		}
	}

	private var ultimaForma = 0L
	private var numeroForma = 0
	private var cuentaDesde = 0L
	private val letra = Paint(Paint.ANTI_ALIAS_FLAG)

	fun contar() {
		cuentaDesde = SystemClock.uptimeMillis()
		invalidate()
	}

	private fun forma(x: Float, y: Float, tipo: Int) {
		val puntos = ArrayList<Pair<Float, Float>>()
		if (tipo == 6) {
			for (i in 0 until 90) {
				val a = i * 6.2832f / 90f
				val s = sin(a)
				puntos.add(Pair(s * s * s, -(13f * cos(a) - 5f * cos(2f * a) - 2f * cos(3f * a) - cos(4f * a)) / 16f))
			}
		} else {
			val esquinas = if (tipo == 7) (0 until 10).map {
				val a = -1.5708f + it * 0.6283f
				val r = if (it % 2 == 0) 1f else 0.42f
				Pair(cos(a) * r, sin(a) * r)
			} else listOf(-0.2f to -1f, 0.2f to -1f, 0.2f to -0.45f, 0.65f to -0.45f, 0.65f to -0.05f, 0.2f to -0.05f,
				0.2f to 1f, -0.2f to 1f, -0.2f to -0.05f, -0.65f to -0.05f, -0.65f to -0.45f, -0.2f to -0.45f)
			for (i in esquinas.indices) {
				val a = esquinas[i]
				val b = esquinas[(i + 1) % esquinas.size]
				for (j in 0 until 9) puntos.add(Pair(a.first + (b.first - a.first) * j / 9f, a.second + (b.second - a.second) * j / 9f))
			}
		}
		val radio = width * 0.28f
		val ahora = SystemClock.uptimeMillis()
		puntos.forEachIndexed { i, q ->
			chispas.add(Chispa(x, y, q.first * radio * 2f, q.second * radio * 2f, ahora, 2.6f, colores[(i / 4) % 5], 10f * dp, 0.05f))
		}
	}

	private fun dibujarCuenta(canvas: Canvas, ahora: Long) {
		if (cuentaDesde == 0L) return
		val s = (ahora - cuentaDesde) / 1000f
		if (s >= 10f) {
			cuentaDesde = 0L
			return
		}
		val paso = s.toInt()
		val k = s - paso
		val texto = (10 - paso).toString()
		letra.textAlign = Paint.Align.CENTER
		letra.isFakeBoldText = true
		letra.textSize = 100f
		val ancho = width * (0.95f - 0.7f * k)
		letra.textSize = minOf(100f * ancho / letra.measureText(texto), height * 0.6f * (1f - 0.7f * k))
		val giro = paso % 5
		letra.shader = LinearGradient(0f, height * 0.25f, width.toFloat(), height * 0.75f,
			intArrayOf(colores[giro], colores[(giro + 1) % 5], colores[(giro + 2) % 5]), null, Shader.TileMode.CLAMP)
		letra.alpha = (255 * (1f - k * k)).toInt()
		letra.setShadowLayer(18f * dp, 0f, 0f, colores[(giro + 3) % 5])
		canvas.drawText(texto, width / 2f, height / 2f - (letra.ascent() + letra.descent()) / 2f, letra)
	}

	fun cohete(x: Float, y: Float, dura: Long, tipo: Int) {
		if (visibility != VISIBLE) return
		if ((tipo == 1 || tipo == 5) && cohetes.count { it.tipo == 1 || it.tipo == 5 } >= 2) return
		var clase = tipo
		val ya = SystemClock.uptimeMillis()
		if (tipo == 2 && ya - ultimaForma > 1500L) {
			ultimaForma = ya
			clase = 6 + numeroForma++ % 3
		}
		cohetes.add(Cohete(x, y, ya, dura, clase))
	}

	fun explotar(fx: Float, fy: Float, tipo: Int) {
		if (visibility != VISIBLE || width == 0 || chispas.size > 1200) return
		if (tipo == 15) {
			mariposa(fx * width, fy * height)
			return
		}
		if (tipo == 16) {
			flor(fx * width, fy * height)
			return
		}
		if (tipo == 14) {
			foto(fx * width, fy * height)
			return
		}
		if (tipo == 13) {
			sauce(fx * width, fy * height)
			return
		}
		if (tipo >= 10) {
			nueva(fx * width, fy * height, tipo)
			return
		}
		if (tipo >= 6) {
			forma(fx * width, fy * height, tipo)
			return
		}
		val cuantas = intArrayOf(220, 60, 80, 300, 24, 60)[tipo]
		val radio = width * floatArrayOf(0.6f, 0.32f, 0.3f, 0.65f, 0.12f, 0.36f)[tipo]
		val unico = colores[Random.nextInt(5)]
		if (tipo != 4) efectos(fx * width, fy * height, radio)
		val ahora = SystemClock.uptimeMillis()
		for (i in 0 until cuantas) {
			val a = Random.nextFloat() * 6.2832f
			val v = radio * 2f * (if (tipo == 0 && i % 2 == 0) 0.95f else sqrt(Random.nextFloat()))
			val color = if (tipo == 5) (if (i % 2 == 0) 0xFFFFFFFF.toInt() else 0xFF39FF14.toInt()) else if (tipo == 1) 0xFFFFC34D.toInt() else if (tipo == 3) colores[i % 3] else if (tipo == 0) colores[i % 6] else unico
			val vida = if (tipo == 1 || tipo == 5) 3.2f else if (tipo == 4) 0.9f else 1.5f + Random.nextFloat() * 0.8f
			chispas.add(Chispa(fx * width, fy * height, cos(a) * v, sin(a) * v, ahora, vida, color,
				(if (tipo == 1 || tipo == 5) 90f else 30f) * dp, if (tipo == 1 || tipo == 5) 0.35f else 0.07f))
		}
	}

	private fun nueva(x: Float, y: Float, tipo: Int) {
		val ahora = SystemClock.uptimeMillis()
		val cuantas = if (tipo == 10) 200 else if (tipo == 11) 320 else 380
		efectos(x, y, width * 0.5f)
		for (i in 0 until cuantas) {
			val a = Random.nextFloat() * 6.2832f
			val v: Float
			val color: Int
			val vida: Float
			var cola = 0.07f
			if (tipo == 10) {
				val afuera = i % 3 != 0
				v = width * (if (afuera) 0.8f + Random.nextFloat() * 0.1f else 0.45f)
				color = colores[if (afuera) (a / 6.2832f * 5f).toInt().coerceIn(0, 4) else 5]
				vida = 2.2f
			} else if (tipo == 11) {
				v = width * 1.15f * sqrt(Random.nextFloat())
				color = colores[i % 6]
				vida = 3.0f
			} else {
				v = width * 1.2f * (0.35f + Random.nextFloat() * 0.65f)
				color = if (i % 5 == 0) Color.WHITE else if (i % 2 == 0) 0xFFFFC34D.toInt() else 0xFFFF5090.toInt()
				vida = 2.4f
				cola = 0.25f
			}
			chispas.add(Chispa(x, y, cos(a) * v, sin(a) * v, ahora, vida, color, 25f * dp, cola))
		}
	}

	private fun foto(x: Float, y: Float) {
		val ahora = SystemClock.uptimeMillis()
		val rojo = 0xFFFF1A2E.toInt()
		val crema = 0xFFFFF1C9.toInt()
		val azul = 0xFFD6DCFF.toInt()
		efectos(x, y, width * 0.3f)
		for (i in 0 until 120) {
			val a = i * 2.39996f + Random.nextFloat() * 0.12f
			val r = sqrt((i + 0.5f) / 120f)
			val v = width * 0.88f * r
			val color = if (r > 0.68f || (sin(a) > 0.5f && i % 3 == 0)) crema else rojo
			chispas.add(Chispa(x, y, cos(a) * v, sin(a) * v, ahora, 2.7f, color, 22f * dp, 0.3f))
		}
		for (i in 0 until 44) {
			val a = 3.1416f + Random.nextFloat() * 4.2f
			val v = width * (0.95f + Random.nextFloat() * 0.13f)
			chispas.add(Chispa(x, y, cos(a) * v, sin(a) * v, ahora, 2.7f, azul, 22f * dp, 0.04f))
		}
	}

	private fun dibujarFoto(canvas: Canvas, c: Chispa, t: Float) {
		val antes = maxOf(0f, t - c.cola)
		val f = (1f - exp(-2f * t)) / 2f
		val g = (1f - exp(-2f * antes)) / 2f
		val x = c.x + c.vx * f
		val y = c.y + c.vy * f + c.cae * t * t
		val x0 = c.x + c.vx * g
		val y0 = c.y + c.vy * g + c.cae * antes * antes
		val luz = ((c.vida - t) / 1.1f).coerceIn(0f, 1f)
		p.color = c.color
		if (c.color == 0xFFD6DCFF.toInt()) {
			p.alpha = (230 * luz).toInt()
			p.strokeWidth = 2f * dp
			canvas.drawLine(x0, y0, x, y, p)
			return
		}
		p.alpha = (80 * luz).toInt()
		p.strokeWidth = 1.2f * dp
		canvas.drawLine(c.x + (x - c.x) * 0.35f, c.y + (y - c.y) * 0.35f, x, y, p)
		p.alpha = (45 * luz).toInt()
		canvas.drawCircle(x, y, 8f * dp, p)
		p.alpha = (100 * luz).toInt()
		canvas.drawCircle(x, y, 5f * dp, p)
		p.alpha = (255 * luz).toInt()
		canvas.drawCircle(x, y, 3.2f * dp, p)
		p.color = Color.WHITE
		p.alpha = (220 * luz).toInt()
		canvas.drawCircle(x, y, 1.5f * dp, p)
	}

	private fun punto(x: Float, y: Float, px: Float, py: Float, color: Int, vida: Float, espera: Long) {
		val r = width * 0.64f
		chispas.add(Chispa(x, y, px * r, py * r, SystemClock.uptimeMillis() + espera, vida, color, 14f * dp, 0.12f))
	}

	private fun mariposa(x: Float, y: Float) {
		val (fuera, dentro) = listOf(
			0xFFFF2FA8.toInt() to 0xFF2FE6FF.toInt(),
			0xFFFF8A1E.toInt() to 0xFFFFE94A.toInt(),
			0xFF9B4DFF.toInt() to 0xFF4AFFB0.toInt()).random()
		val oro = 0xFFFFD98A.toInt()
		efectos(x, y, width * 0.2f)
		fun ala(lado: Float, cx: Float, cy: Float, rx: Float, ry: Float, giro: Float, n: Int) {
			for (capa in 0 until 3) {
				val escala = floatArrayOf(1f, 0.62f, 0.25f)[capa]
				val cuantos = maxOf(5, (n * escala).toInt())
				for (i in 0 until cuantos) {
					val a = i * 6.2832f / cuantos
					val ex = cos(a) * rx * escala
					val ey = sin(a) * ry * escala
					val px = cx + ex * cos(giro) - ey * sin(giro)
					val py = cy + ex * sin(giro) + ey * cos(giro)
					punto(x, y, px * lado, py, if (capa == 0) fuera else if (capa == 1) dentro else Color.WHITE, 2.9f, capa * 120L)
				}
			}
		}
		for (lado in floatArrayOf(-1f, 1f)) {
			ala(lado, 0.52f, -0.32f, 0.56f, 0.33f, -0.6f, 34)
			ala(lado, 0.36f, 0.36f, 0.36f, 0.27f, 0.7f, 24)
			for (i in 1..8) {
				val k = i / 8f
				punto(x, y, lado * 0.32f * k * k, -0.3f - 0.55f * k, oro, 2.9f, 150L)
			}
		}
		for (i in 0 until 12) punto(x, y, 0f, -0.3f + i * 0.065f, oro, 2.9f, 0L)
	}

	private fun flor(x: Float, y: Float) {
		val (petalo, interior) = listOf(
			0xFFFF3D7F.toInt() to 0xFFFFC2DC.toInt(),
			0xFF8E5BFF.toInt() to 0xFF8FE9FF.toInt(),
			0xFFFF4A2A.toInt() to 0xFFFFD36B.toInt()).random()
		efectos(x, y, width * 0.2f)
		for (i in 0 until 34) {
			val a = i * 2.39996f
			val r = 0.2f * sqrt((i + 0.5f) / 34f)
			punto(x, y, cos(a) * r, sin(a) * r, 0xFFFFD21E.toInt(), 3.1f, 0L)
		}
		for (k in 0 until 6) {
			val base = k * 1.0472f
			for (i in 0 until 11) {
				val u = i / 10f
				val a = base + 0.5236f + (u - 0.5f) * 0.8f
				val r = 0.2f + 0.36f * sin(3.14159f * u)
				punto(x, y, cos(a) * r, sin(a) * r, interior, 3.1f, 300L + k * 70L)
			}
			for (i in 0 until 19) {
				val u = i / 18f
				val a = base + (u - 0.5f) * 1.05f
				val r = 0.34f + 0.66f * sin(3.14159f * u)
				punto(x, y, cos(a) * r, sin(a) * r, petalo, 3.1f, 650L + k * 110L)
			}
		}
	}

	private fun dibujarBonito(canvas: Canvas, c: Chispa, t: Float) {
		if (t < 0f) return
		fun ancho(q: Float): Float {
			if (c.vida != 2.9f || q < 0.5f) return 1f
			val aleteo = sin((q - 0.5f) * 7f)
			return 1f - 0.3f * aleteo * aleteo
		}
		val antes = maxOf(0f, t - c.cola)
		val f = (1f - exp(-3f * t)) / 2f
		val g = (1f - exp(-3f * antes)) / 2f
		val x = c.x + c.vx * f * ancho(t)
		val y = c.y + c.vy * f + c.cae * t * t
		var luz = ((c.vida - t) / 1.2f).coerceIn(0f, 1f)
		if (t > 1.8f && Random.nextInt(4) == 0) luz *= 0.25f
		p.color = c.color
		p.alpha = (130 * luz).toInt()
		p.strokeWidth = 2f * dp
		canvas.drawLine(c.x + c.vx * g * ancho(antes), c.y + c.vy * g + c.cae * antes * antes, x, y, p)
		p.alpha = (40 * luz).toInt()
		canvas.drawCircle(x, y, 8f * dp, p)
		p.alpha = (95 * luz).toInt()
		canvas.drawCircle(x, y, 4.8f * dp, p)
		p.alpha = (255 * luz).toInt()
		canvas.drawCircle(x, y, 2.8f * dp, p)
		p.color = Color.WHITE
		p.alpha = (230 * luz).toInt()
		canvas.drawCircle(x, y, 1.3f * dp, p)
		if (t > 0.6f && Random.nextInt(28) == 0) {
			val l = 7f * dp
			p.strokeWidth = 1.2f * dp
			canvas.drawLine(x - l, y, x + l, y, p)
			canvas.drawLine(x, y - l, x, y + l, p)
		}
	}

	private fun sauce(x: Float, y: Float) {
		val ahora = SystemClock.uptimeMillis()
		val color = colores[Random.nextInt(5)]
		efectos(x, y, width * 0.2f)
		for (i in 0 until 70) {
			val a = Random.nextFloat() * 6.2832f
			val v = width * 0.55f * (0.4f + 0.6f * sqrt(Random.nextFloat()))
			chispas.add(Chispa(x, y, cos(a) * v, sin(a) * v, ahora, 3.4f,
				if (i % 6 == 0) Color.WHITE else color, 28f * dp, if (i % 3 == 0) 0.31f else 0.3f))
		}
	}

	private fun posX(c: Chispa, t: Float) = c.x + c.vx * (1f - exp(-2f * t)) / 2f + 14f * dp * t * t

	private fun posY(c: Chispa, t: Float) = c.y + c.vy * (1f - exp(-2f * t)) / 2f + c.cae * t * t

	private fun dibujarSauce(canvas: Canvas, c: Chispa, t: Float) {
		val vivo = (1f - t / c.vida).coerceIn(0f, 1f)
		p.color = c.color
		if (c.cola > 0.305f && t > 1.3f) {
			val s = t - 1.3f
			val x = posX(c, t)
			val y = posY(c, t)
			p.alpha = (255 * vivo).toInt()
			p.strokeWidth = 1.5f * dp
			for (j in 0 until 3) {
				if (Random.nextInt(4) == 0) continue
				val a = j * 2.094f + c.vx
				val r = 30f * dp * (1f - exp(-3f * s))
				val px = x + cos(a) * r
				val py = y + sin(a) * r
				canvas.drawLine(px - cos(a) * 5f * dp, py - sin(a) * 5f * dp, px, py, p)
				canvas.drawCircle(px, py, 1.8f * dp, p)
			}
			return
		}
		val antes = maxOf(0f, t - c.cola)
		val medio = (antes + t) / 2f
		p.strokeWidth = 1.5f * dp
		p.alpha = (110 * vivo).toInt()
		canvas.drawLine(posX(c, antes), posY(c, antes), posX(c, medio), posY(c, medio), p)
		p.strokeWidth = 3f * dp
		p.alpha = (255 * vivo).toInt()
		canvas.drawLine(posX(c, medio), posY(c, medio), posX(c, t), posY(c, t), p)
		if (t < 0.25f || (t > 1f && Random.nextInt(9) == 0)) {
			p.color = Color.WHITE
			canvas.drawCircle(posX(c, t), posY(c, t), 2.5f * dp, p)
		}
	}

	override fun onDraw(canvas: Canvas) {
		val ahora = SystemClock.uptimeMillis()
		p.strokeCap = Paint.Cap.ROUND
		dibujarEfectos(canvas, ahora)
		dibujarCuenta(canvas, ahora)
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
			// DESTELLOS
			val turnoColor = (ahora / 90L).toInt()
			val color = colores[turnoColor % 5]
			p.color = color
			p.strokeWidth = 7f * dp
			canvas.drawLine(x, y, x, y + 55f * dp * (1f - k), p)
			p.alpha = 70
			canvas.drawCircle(x, y, 20f * dp, p)
			p.alpha = 255
			canvas.drawCircle(x, y, 11f * dp, p)
			p.color = Color.WHITE
			canvas.drawCircle(x, y, 5f * dp, p)
			p.strokeWidth = 2f * dp
			val largo = (if (turnoColor % 2 == 0) 30f else 18f) * dp
			canvas.drawLine(x - largo, y, x + largo, y, p)
			canvas.drawLine(x, y - largo, x, y + largo, p)
			p.strokeWidth = 3.5f * dp
			for (j in 0 until if (c.tipo == 3) 50 else 10) {
				p.color = colores[(turnoColor + j) % 6]
				canvas.drawPoint(x + (Random.nextFloat() - 0.5f) * 40f * dp, y + Random.nextFloat() * 70f * dp, p)
			}
		}
		for (c in listos) explotar(c.x, c.fin, c.tipo)
		chispas.removeAll { (ahora - it.nace) / 1000f > it.vida }
		for (c in chispas) {
			val t = (ahora - c.nace) / 1000f
			if (c.vida == 2.9f || c.vida == 3.1f) {
				dibujarBonito(canvas, c, t)
				continue
			}
			if (c.vida == 2.7f) {
				dibujarFoto(canvas, c, t)
				continue
			}
			if (c.vida == 3.4f) {
				dibujarSauce(canvas, c, t)
				continue
			}
			val antes = maxOf(0f, t - c.cola)
			val f = (1f - exp(-2f * t)) / 2f
			val g = (1f - exp(-2f * antes)) / 2f
			p.color = c.color
			p.alpha = (255 * (1f - t / c.vida)).toInt().coerceIn(0, 255)
			p.strokeWidth = 2.5f * dp
			if (c.vida == 2.6f) {
				p.strokeWidth = 5f * dp
				if (Random.nextInt(7) == 0) {
					val color = p.color
					p.color = Color.WHITE
					canvas.drawCircle(c.x + c.vx * f, c.y + c.vy * f + c.cae * t * t, 4.5f * dp, p)
					p.color = color
				}
			}
			if ((c.vida == 3.0f || c.vida == 2.2f) && t > 0.5f && Random.nextInt(if (c.vida == 3.0f) 4 else 10) == 0) {
				val col = p.color
				p.color = Color.WHITE
				canvas.drawCircle(c.x + c.vx * f, c.y + c.vy * f + c.cae * t * t, 3f * dp, p)
				p.color = col
			}
			canvas.drawLine(c.x + c.vx * g, c.y + c.vy * g + c.cae * antes * antes, c.x + c.vx * f, c.y + c.vy * f + c.cae * t * t, p)
		}
		postInvalidateDelayed(25L)
	}
}
