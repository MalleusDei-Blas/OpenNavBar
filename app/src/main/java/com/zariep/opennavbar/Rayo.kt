package com.zariep.opennavbar

import android.content.*
import android.content.res.Configuration
import android.graphics.*
import android.media.MediaPlayer
import android.os.Build
import android.os.SystemClock
import android.view.*
import androidx.preference.PreferenceManager
import kotlin.math.*
import kotlin.random.Random

object Rayo {
	private var receptor: BroadcastReceiver? = null
	private var ctx: Context? = null

	fun start(c: Context) {
		try { receptor?.let { ctx?.unregisterReceiver(it) } } catch (e: Exception) {}
		val r = object : BroadcastReceiver() {
			override fun onReceive(x: Context, i: Intent) { lanzar(c) }
		}
		c.registerReceiver(r, IntentFilter(Intent.ACTION_POWER_CONNECTED))
		receptor = r
		ctx = c
	}

	private fun medida(c: Context, nombre: String, defecto: Int): Int {
		val id = c.resources.getIdentifier(nombre, "dimen", "android")
		return if (id > 0) c.resources.getDimensionPixelSize(id) else (defecto * c.resources.displayMetrics.density).toInt()
	}

	private fun lanzar(c: Context) {
		val prefs = PreferenceManager.getDefaultSharedPreferences(c)
		if (prefs.getBoolean("sonidos", true)) {
			try {
				val mp = MediaPlayer.create(c.applicationContext, R.raw.cargador)
				mp?.setOnCompletionListener { it.release() }
				mp?.start()
			} catch (e: Exception) {}
		}
		if (c.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) return
		if (prefs.getBoolean("top_bar_enabled", false)) {
			mostrar(c, prefs, Gravity.TOP, medida(c, "status_bar_height", 28) * prefs.getInt("top_bar_size", 100) / 100)
		}
		mostrar(c, prefs, Gravity.BOTTOM, medida(c, "navigation_bar_height", 48))
	}

	private fun mostrar(c: Context, prefs: SharedPreferences, lado: Int, alto: Int) {
		try {
			val color = try { Color.parseColor(prefs.getString("rayo_tinte", "#FFC34D")) } catch (e: Exception) { Color.CYAN }
			val v = VistaRayo(c, color)
			val lp = WindowManager.LayoutParams(
				WindowManager.LayoutParams.MATCH_PARENT, alto,
				WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
				WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
					WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
				PixelFormat.TRANSLUCENT)
			lp.gravity = lado
			if (Build.VERSION.SDK_INT >= 30) lp.fitInsetsTypes = 0
			if (Build.VERSION.SDK_INT >= 28) lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
			val wm = c.getSystemService(Context.WINDOW_SERVICE) as WindowManager
			wm.addView(v, lp)
			v.postDelayed({ try { wm.removeView(v) } catch (e: Exception) {} }, 2000)
		} catch (e: Exception) {}
	}
}

private class VistaRayo(c: Context, private val color: Int) : View(c) {
	private val inicio = SystemClock.uptimeMillis()
	private val arte = GoldClockDrawable.load(c.applicationContext)
	private val pic = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
	private val luz = Paint(Paint.ANTI_ALIAS_FLAG)
	private val verts = FloatArray(21 * 5 * 2)

	init {
		val tinte = PreferenceManager.getDefaultSharedPreferences(c).contains("rayo_tinte")
		val m = FloatArray(20)
		if (tinte) {
			val k = floatArrayOf(Color.red(color) / 255f * 1.6f, Color.green(color) / 255f * 1.6f, Color.blue(color) / 255f * 1.6f)
			for (f in 0..2) {
				m[f * 5] = 0.3f * k[f]
				m[f * 5 + 1] = 0.59f * k[f]
				m[f * 5 + 2] = 0.11f * k[f]
			}
		} else {
			m[0] = 1.2f
			m[6] = 1.2f
			m[12] = 1.2f
		}
		m[15] = 0.6f
		m[16] = 0.9f
		m[17] = 0.2f
		m[19] = -8f
		pic.colorFilter = ColorMatrixColorFilter(m)
	}

	private fun lado(cv: Canvas, bmp: Bitmap, x0: Float, ancho: Float, fase: Float) {
		val h = height.toFloat()
		val pad = h * 0.15f
		var n = 0
		for (j in 0..4) for (i in 0..20) {
			val a = i / 20f * 6.283f + fase
			verts[n++] = x0 + ancho * i / 20f + if (i == 0 || i == 20) 0f else sin(a + j) * h * 0.05f
			verts[n++] = -pad + (h + 2 * pad) * j / 4f + sin(a) * h * 0.11f
		}
		cv.drawBitmapMesh(bmp, 20, 4, verts, 0, null, 0, pic)
	}

	override fun onDraw(cv: Canvas) {
		val t = (SystemClock.uptimeMillis() - inicio).toFloat()
		if (t > 1900f) return
		val cx = width / 2f
		val cy = height / 2f
		val x = min(1f, t / 800f)
		val avance = x * x * (3f - 2f * x)
		pic.alpha = if (t < 1200f) 255 else (255 * (1900f - t) / 700f).toInt().coerceIn(0, 255)
		val fase = t / 1000f * 9f

		cv.save()
		cv.clipRect(0f, 0f, cx * avance, height.toFloat())
		lado(cv, arte.first, 0f, cx, fase)
		cv.restore()
		cv.save()
		cv.clipRect(width - cx * avance, 0f, width.toFloat(), height.toFloat())
		lado(cv, arte.second, cx, cx, -fase)
		cv.restore()

		if (t >= 780f) {
			val q = min(1f, (t - 780f) / 900f)
			val radio = height * (0.5f + 2.5f * q)
			val centro = Color.argb((255 * (1f - q)).toInt(), 255, 250, 225)
			val medio = Color.argb((170 * (1f - q)).toInt(), Color.red(color), Color.green(color), Color.blue(color))
			luz.shader = RadialGradient(cx, cy, radio, intArrayOf(centro, medio, Color.TRANSPARENT), floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP)
			cv.drawCircle(cx, cy, radio, luz)
		}
		postInvalidateOnAnimation()
	}
}
