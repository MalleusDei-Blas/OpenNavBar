package com.zariep.opennavbar

import android.content.*
import android.content.res.Configuration
import android.graphics.*
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.*
import android.view.*
import androidx.preference.PreferenceManager

object SinHora {
	var activo = false
}

object TopBar {
	private var view: Barra? = null
	private var ctx: Context? = null
	private var color: () -> Int = { Color.BLACK }
	private val handler = Handler(Looper.getMainLooper())
	private val tarea = Runnable { actualizar() }
	private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
		handler.removeCallbacks(tarea)
		handler.postDelayed(tarea, 300)
	}

	fun start(c: Context, fondo: () -> Int) {
		quitar()
		ctx = c
		color = fondo
		PreferenceManager.getDefaultSharedPreferences(c).registerOnSharedPreferenceChangeListener(listener)
		handler.postDelayed(tarea, 1000)
	}

	private fun quitar() {
		val v = view ?: return
		try { (ctx?.getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(v) } catch (e: Exception) {}
		view = null
	}

	private fun actualizar() {
		val c = ctx ?: return
		val prefs = PreferenceManager.getDefaultSharedPreferences(c)
		if (!prefs.getBoolean("top_bar_enabled", false)) {
			quitar()
			return
		}
		try {
			if (view == null) {
				val v = Barra(c, prefs)
				val id = c.resources.getIdentifier("status_bar_height", "dimen", "android")
				val alto = if (id > 0) c.resources.getDimensionPixelSize(id) else (28 * c.resources.displayMetrics.density).toInt()
				val lp = WindowManager.LayoutParams(
					WindowManager.LayoutParams.MATCH_PARENT, alto,
					WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
					WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
						WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
					PixelFormat.TRANSLUCENT)
				lp.gravity = Gravity.TOP
				if (Build.VERSION.SDK_INT >= 30) lp.fitInsetsTypes = 0
				if (Build.VERSION.SDK_INT >= 28) lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
				(c.getSystemService(Context.WINDOW_SERVICE) as WindowManager).addView(v, lp)
				view = v
				android.widget.Toast.makeText(c, "Barra de arriba creada: $alto px", 1).show()
			}
			val v = view ?: return
			AnimatedBackground.applyTo(c, prefs, v, color() or 0xFF000000.toInt())
			v.invalidate()
		} catch (e: Exception) {
			android.widget.Toast.makeText(c, "Error barra: $e", 1).show()
		}
	}
}

private class Barra(context: Context, private val prefs: SharedPreferences) : View(context) {
	private val p = Paint(Paint.ANTI_ALIAS_FLAG)
	private var nivel = 0
	private var wifi = false
	private var visibles = true
	private val tick = object : Runnable {
		override fun run() {
			leer()
			invalidate()
			postDelayed(this, 5000)
		}
	}

	init {
		setOnApplyWindowInsetsListener { _, i ->
			ver()
			i
		}
	}

	private fun ver() {
		alpha = if (!visibles || resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) 0f else 1f
	}

	override fun onConfigurationChanged(c: Configuration) {
		super.onConfigurationChanged(c)
		ver()
	}

	override fun onAttachedToWindow() {
		super.onAttachedToWindow()
		ver()
		post(tick)
	}

	override fun onDetachedFromWindow() {
		removeCallbacks(tick)
		super.onDetachedFromWindow()
	}

	private fun leer() {
		try {
			val b = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
			if (b != null) nivel = b.getIntExtra("level", 0) * 100 / maxOf(1, b.getIntExtra("scale", 100))
			val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
			wifi = cm.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
		} catch (e: Exception) {}
	}

	override fun draw(canvas: Canvas) {
		SinHora.activo = true
		try { super.draw(canvas) } finally { SinHora.activo = false }
		val d = resources.displayMetrics.density
		val m = height / 2f
		val c = try { Color.parseColor(prefs.getString("top_bar_icon_color", "#FFFFFF")) } catch (e: Exception) { Color.WHITE }
		p.color = c
		p.setShadowLayer(3 * d, 0f, 0f, Color.BLACK)
		p.style = Paint.Style.STROKE
		p.strokeWidth = 2 * d
		if (!wifi) p.alpha = 70
		for (r in floatArrayOf(3f, 6.5f, 10f)) {
			canvas.drawArc(24 * d - r * d, m + 5 * d - r * d, 24 * d + r * d, m + 5 * d + r * d, 225f, 90f, false, p)
		}
		p.color = c
		canvas.drawRect(42 * d, m - 5 * d, 62 * d, m + 5 * d, p)
		p.style = Paint.Style.FILL
		canvas.drawRect(63 * d, m - 2 * d, 65 * d, m + 2 * d, p)
		canvas.drawRect(44 * d, m - 3 * d, 44 * d + 16 * d * nivel / 100f, m + 3 * d, p)
		p.textSize = 13 * d
		p.isFakeBoldText = true
		canvas.drawText("$nivel%", 70 * d, m + 4.5f * d, p)
		p.clearShadowLayer()
	}
}

fun android.app.Activity.topBarDialog() {
	val p = PreferenceManager.getDefaultSharedPreferences(this)
	val on = p.getBoolean("top_bar_enabled", false)
	val opciones = arrayOf(if (on) "Apagar" else "Encender", "Color de los íconos")
	android.app.AlertDialog.Builder(this).setTitle("Barra de arriba").setItems(opciones) { _, i ->
		if (i == 0) {
			p.edit().putBoolean("top_bar_enabled", !on).apply()
		} else {
			val nombres = resources.getStringArray(R.array.top_color_names)
			val colores = resources.getStringArray(R.array.top_color_values)
			android.app.AlertDialog.Builder(this).setTitle("Color de los íconos").setItems(nombres) { _, k ->
				p.edit().putString("top_bar_icon_color", colores[k]).apply()
			}.show()
		}
	}.show()
}
