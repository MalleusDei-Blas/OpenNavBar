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
			val color = try { Color.parseColor(prefs.getString("rayo_color", "#3FD0FF")) } catch (e: Exception) { Color.CYAN }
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
	private val p = Paint(Paint.ANTI_ALIAS_FLAG)

	private fun alfa(a: Float) = (a * 255).toInt().coerceIn(0, 255)

	private fun rayo(cv: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, amplitud: Float, a: Float, azar: Random) {
		var pts = listOf(PointF(x1, y1), PointF(x2, y2))
		var amp = amplitud
		repeat(4) {
			val n = ArrayList<PointF>()
			for (i in 0 until pts.size - 1) {
				val u = pts[i]
				val w = pts[i + 1]
				val dx = w.x - u.x
				val dy = w.y - u.y
				val l = max(1f, hypot(dx, dy))
				val o = (azar.nextFloat() * 2f - 1f) * amp
				n.add(u)
				n.add(PointF((u.x + w.x) / 2f - dy / l * o, (u.y + w.y) / 2f + dx / l * o))
			}
			n.add(pts.last())
			pts = n
			amp *= 0.55f
		}
		val camino = Path()
		camino.moveTo(pts[0].x, pts[0].y)
		for (q in pts) camino.lineTo(q.x, q.y)
		val d = resources.displayMetrics.density
		p.style = Paint.Style.STROKE
		p.strokeCap = Paint.Cap.ROUND
		p.color = color
		p.alpha = alfa(a)
		p.strokeWidth = 3f * d
		p.setShadowLayer(10f * d, 0f, 0f, color)
		cv.drawPath(camino, p)
		p.clearShadowLayer()
		p.color = Color.WHITE
		p.alpha = alfa(a)
		p.strokeWidth = 1f * d
		cv.drawPath(camino, p)
	}

	override fun onDraw(cv: Canvas) {
		val t = (SystemClock.uptimeMillis() - inicio).toFloat()
		if (t > 1800f) return
		val d = resources.displayMetrics.density
		val cx = width / 2f
		val cy = height / 2f
		if (t < 1100f) {
			val x = min(1f, t / 900f)
			val avance = x * x * (3f - 2f * x)
			val a = if (t < 900f) 1f else 1f - (t - 900f) / 200f
			val azar = Random((t / 60f).toInt())
			rayo(cv, 0f, cy, cx * avance, cy, height * 0.35f, a, azar)
			rayo(cv, width.toFloat(), cy, width - cx * avance, cy, height * 0.35f, a, azar)
		}
		if (t >= 860f) {
			val q = (t - 860f) / 940f
			val a = 1f - q
			val azar = Random((t / 55f).toInt() + 99)
			for (i in 0 until 9) {
				val ang = i * 6.283f / 9f + azar.nextFloat()
				val largo = (10f + azar.nextFloat() * 30f) * d * (0.4f + q)
				rayo(cv, cx, cy, cx + cos(ang) * largo, cy + sin(ang) * largo, 4f * d, a, azar)
			}
			p.style = Paint.Style.STROKE
			p.color = color
			p.alpha = alfa(a)
			p.strokeWidth = 2f * d
			cv.drawCircle(cx, cy, 60f * d * q, p)
			p.style = Paint.Style.FILL
			p.color = Color.WHITE
			p.alpha = alfa(a)
			p.setShadowLayer(16f * d, 0f, 0f, color)
			cv.drawCircle(cx, cy, 7f * d * a, p)
			p.clearShadowLayer()
		}
		postInvalidateOnAnimation()
	}
}
