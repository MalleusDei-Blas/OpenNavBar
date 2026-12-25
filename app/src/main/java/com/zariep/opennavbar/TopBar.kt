package com.zariep.opennavbar

import android.content.*
import android.content.res.Configuration
import android.database.ContentObserver
import android.graphics.*
import android.hardware.camera2.CameraManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.*
import android.provider.Settings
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

	fun cortina(s: android.accessibilityservice.AccessibilityService) {
		
		val revisar = Runnable {
			val alto = s.resources.displayMetrics.heightPixels
			val abierta = s.windows.any { w ->
				val r = Rect()
				w.getBoundsInScreen(r)
				w.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_SYSTEM && r.height() > alto / 2
			}
			view?.visibility = if (abierta) View.INVISIBLE else View.VISIBLE
			Pecera.ocultar(abierta)
		}
		revisar.run()
		handler.postDelayed(revisar, 400)
	}

	fun start(c: Context, fondo: () -> Int) {
		quitar()
		ctx = c
		color = fondo
		Pecera.start(c)
		Fuegos.start(c)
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
			}
			val v = view ?: return
			val rid = c.resources.getIdentifier("status_bar_height", "dimen", "android")
			val base = if (rid > 0) c.resources.getDimensionPixelSize(rid) else (28 * c.resources.displayMetrics.density).toInt()
			val medidas = v.layoutParams as WindowManager.LayoutParams
			medidas.height = base * prefs.getInt("top_bar_size", 100) / 100
			(c.getSystemService(Context.WINDOW_SERVICE) as WindowManager).updateViewLayout(v, medidas)
			AnimatedBackground.applyTo(c, prefs, v, color() or 0xFF000000.toInt(), prefs.getString("top_bar_style", "igual").takeIf { it != "igual" })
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
	private var linterna = false
	private var bluetooth = false
	private val principal = Handler(Looper.getMainLooper())
	private val camara = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
	private val avisoLinterna = object : CameraManager.TorchCallback() {
		override fun onTorchModeChanged(id: String, enabled: Boolean) {
			linterna = enabled
			invalidate()
		}
	}
	private val avisoBluetooth = object : ContentObserver(principal) {
		override fun onChange(selfChange: Boolean) {
			leer()
			invalidate()
		}
	}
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
		alpha = if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) 0f else 1f
	}

	override fun onConfigurationChanged(c: Configuration) {
		super.onConfigurationChanged(c)
		ver()
	}

	override fun onAttachedToWindow() {
		super.onAttachedToWindow()
		ver()
		try {
			camara.registerTorchCallback(avisoLinterna, principal)
			context.contentResolver.registerContentObserver(Settings.Global.getUriFor("bluetooth_on"), false, avisoBluetooth)
		} catch (e: Exception) {}
		post(tick)
	}

	override fun onDetachedFromWindow() {
		removeCallbacks(tick)
		try {
			camara.unregisterTorchCallback(avisoLinterna)
			context.contentResolver.unregisterContentObserver(avisoBluetooth)
		} catch (e: Exception) {}
		super.onDetachedFromWindow()
	}

	private fun leer() {
		try {
			val b = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
			if (b != null) nivel = b.getIntExtra("level", 0) * 100 / maxOf(1, b.getIntExtra("scale", 100))
			val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
			wifi = cm.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
			bluetooth = Settings.Global.getInt(context.contentResolver, "bluetooth_on", 0) != 0
		} catch (e: Exception) {}
	}

	override fun draw(canvas: Canvas) {
		SinHora.activo = true
		val capa = if (prefs.getBoolean("top_bar_transparent", false)) canvas.saveLayerAlpha(null, 110) else -1; try { super.draw(canvas) } finally { SinHora.activo = false }; if (capa >= 0) canvas.restoreToCount(capa)
		val d = resources.displayMetrics.density * prefs.getInt("top_bar_size", 100) / 100f * prefs.getInt("top_bar_icon_size", 100) / 100f
		val sep = prefs.getInt("top_bar_spacing", 0) * d
		val m = height / 2f + prefs.getInt("top_bar_offset", 0) * resources.displayMetrics.density
		val c = try { Color.parseColor(prefs.getString("top_bar_icon_color", "#FFFFFF")) } catch (e: Exception) { Color.WHITE }
		p.color = c
		p.setShadowLayer(3 * d, 0f, 0f, Color.BLACK)
		p.strokeWidth = 2 * d
		var x = 14 * d

		if (prefs.getBoolean("top_bar_wifi", true)) {
			p.style = Paint.Style.STROKE
			if (!wifi) p.alpha = 70
			val cx = x + 10 * d
			for (r in floatArrayOf(3f, 6.5f, 10f)) {
				canvas.drawArc(cx - r * d, m + 5 * d - r * d, cx + r * d, m + 5 * d + r * d, 225f, 90f, false, p)
			}
			p.color = c
			x += 28 * d + sep
		}
		if (prefs.getBoolean("top_bar_battery", true)) {
			p.style = Paint.Style.STROKE
			canvas.drawRect(x, m - 5 * d, x + 20 * d, m + 5 * d, p)
			p.style = Paint.Style.FILL
			canvas.drawRect(x + 21 * d, m - 2 * d, x + 23 * d, m + 2 * d, p)
			canvas.drawRect(x + 2 * d, m - 3 * d, x + 2 * d + 16 * d * nivel / 100f, m + 3 * d, p)
			x += 28 * d + (if (prefs.getBoolean("top_bar_percent", true)) 0f else sep)
			if (prefs.getBoolean("top_bar_percent", true)) {
				p.textSize = 13 * d
				p.isFakeBoldText = true
				canvas.drawText("$nivel%", x, m + 4.5f * d, p)
				x += p.measureText("$nivel%") + 10 * d + sep
			}
		}
		if (bluetooth && prefs.getBoolean("top_bar_bluetooth", true)) {
			p.style = Paint.Style.STROKE
			val r = Path()
			r.moveTo(x, m - 3.5f * d)
			r.lineTo(x + 8 * d, m + 3.5f * d)
			r.lineTo(x + 4 * d, m + 7 * d)
			r.lineTo(x + 4 * d, m - 7 * d)
			r.lineTo(x + 8 * d, m - 3.5f * d)
			r.lineTo(x, m + 3.5f * d)
			canvas.drawPath(r, p)
			x += 18 * d + sep
		}
		if (linterna && prefs.getBoolean("top_bar_torch", true)) {
			p.style = Paint.Style.FILL
			val t = Path()
			t.moveTo(x, m - 7 * d)
			t.lineTo(x + 12 * d, m - 7 * d)
			t.lineTo(x + 9 * d, m - 2 * d)
			t.lineTo(x + 9 * d, m + 7 * d)
			t.lineTo(x + 3 * d, m + 7 * d)
			t.lineTo(x + 3 * d, m - 2 * d)
			t.close()
			canvas.drawPath(t, p)
		}
		if (prefs.getBoolean("top_bar_clock", false)) { p.style = Paint.Style.FILL; p.color = c; p.textSize = 13 * d; p.isFakeBoldText = true; p.textAlign = Paint.Align.RIGHT; canvas.drawText(android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date()), width - 14 * d, m + 4.5f * d, p); p.textAlign = Paint.Align.LEFT }; p.clearShadowLayer()
	}
}

fun android.app.Activity.topBarDialog() {
	val act = this
	val p = PreferenceManager.getDefaultSharedPreferences(this)
	val margen = (20 * resources.displayMetrics.density).toInt()
	val caja = android.widget.LinearLayout(this).apply {
		orientation = android.widget.LinearLayout.VERTICAL
		setPadding(margen, margen / 2, margen, 0)
	}
	fun interruptor(nombre: String, clave: String, inicial: Boolean) {
		caja.addView(android.widget.Switch(act).apply {
			text = nombre
			textSize = 16f
			setPadding(0, margen / 2, 0, margen / 2)
			isChecked = p.getBoolean(clave, inicial)
			setOnCheckedChangeListener { _, v -> p.edit().putBoolean(clave, v).apply() }
		})
	}
	interruptor("Barra de arriba", "top_bar_enabled", false)
	val titulo = android.widget.TextView(act).apply { textSize = 16f; text = "Tamaño: " + p.getInt("top_bar_size", 100) + "%" }
	caja.addView(titulo)
	caja.addView(android.widget.SeekBar(act).apply {
		max = 140
		progress = p.getInt("top_bar_size", 100) - 60
		setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
			override fun onProgressChanged(b: android.widget.SeekBar, n: Int, u: Boolean) {
				titulo.text = "Tamaño: " + (n + 60) + "%"
				p.edit().putInt("top_bar_size", n + 60).apply()
			}
			override fun onStartTrackingTouch(b: android.widget.SeekBar) {}
			override fun onStopTrackingTouch(b: android.widget.SeekBar) {}
		})
	})
	fun deslizador(nombre: String, clave: String, min: Int, tope: Int, inicial: Int) {
		val texto = android.widget.TextView(act).apply { textSize = 16f; text = nombre + ": " + p.getInt(clave, inicial) }
		caja.addView(texto)
		caja.addView(android.widget.SeekBar(act).apply {
			max = tope - min
			progress = p.getInt(clave, inicial) - min
			setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
				override fun onProgressChanged(b: android.widget.SeekBar, n: Int, u: Boolean) {
					texto.text = nombre + ": " + (n + min)
					p.edit().putInt(clave, n + min).apply()
				}
				override fun onStartTrackingTouch(b: android.widget.SeekBar) {}
				override fun onStopTrackingTouch(b: android.widget.SeekBar) {}
			})
		})
	}
	deslizador("Tamaño de íconos", "top_bar_icon_size", 60, 180, 100)
	deslizador("Separación de íconos", "top_bar_spacing", -6, 30, 0)
	deslizador("Altura de íconos (menos sube, más baja)", "top_bar_offset", -10, 10, 0)
	caja.addView(android.widget.Button(act).apply {
		val nombres = arrayOf("Igual que abajo", "Clásico", "Matrix", "Dorado", "Ecualizador", "Tiempo")
		val claves = arrayOf("igual", "retro", "matrix", "gold", "eq", "sky")
		fun actual() = maxOf(0, claves.indexOf(p.getString("top_bar_style", "igual")))
		text = "Animación de arriba: " + nombres[actual()]
		setOnClickListener {
			android.app.AlertDialog.Builder(act).setTitle("Animación de arriba")
				.setSingleChoiceItems(nombres, actual()) { d, i ->
					p.edit().putString("top_bar_style", claves[i]).apply()
					text = "Animación de arriba: " + nombres[i]
					d.dismiss()
				}.show()
		}
	})
	interruptor("Carga líquida arriba", "liquid_top", false)
	interruptor("Carga líquida abajo", "liquid_bottom", false)
	interruptor("Pecera arriba", "pecera_top", false)
	interruptor("Pecera abajo", "pecera_bottom", false)
	deslizador("Altura de saltos y burbujas", "pecera_altura", 10, 200, 60)
	interruptor("Show de fuegos artificiales", "fuegos_on", false)
	interruptor("Fuegos programados", "fuegos_medianoche", true)
	caja.addView(android.widget.Button(act).apply {
		fun rotulo() = String.format("Día y hora: %02d/%02d %02d:%02d", p.getInt("fuegos_dia", 1),
			p.getInt("fuegos_mes", 0) + 1, p.getInt("fuegos_hora", 0), p.getInt("fuegos_min", 0))
		text = rotulo()
		setOnClickListener {
			val anio = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
			android.app.DatePickerDialog(act, { _, _, mes, dia ->
				android.app.TimePickerDialog(act, { _, hora, minuto ->
					p.edit().putInt("fuegos_dia", dia).putInt("fuegos_mes", mes)
						.putInt("fuegos_hora", hora).putInt("fuegos_min", minuto).apply()
					text = rotulo()
				}, p.getInt("fuegos_hora", 0), p.getInt("fuegos_min", 0), true).show()
			}, anio, p.getInt("fuegos_mes", 0), p.getInt("fuegos_dia", 1)).show()
		}
	})
	interruptor("Cuenta regresiva al encender el show", "fuegos_contar", false)
	interruptor("Wifi", "top_bar_wifi", true)
	interruptor("Batería", "top_bar_battery", true)
	interruptor("Porcentaje de batería", "top_bar_percent", true)
	interruptor("Ícono de Bluetooth", "top_bar_bluetooth", true)
	interruptor("Ícono de linterna", "top_bar_torch", true)
	interruptor("Barra transparente", "top_bar_transparent", false); interruptor("Reloj", "top_bar_clock", false); caja.addView(android.widget.Button(this).apply {
		text = "Color de los íconos"
		setOnClickListener {
			val actual = try { Color.parseColor(p.getString("top_bar_icon_color", "#FFFFFF")) } catch (e: Exception) { Color.WHITE }
			ColorPickerDialog(act, actual) { nuevo ->
				p.edit().putString("top_bar_icon_color", String.format("#%08X", nuevo)).apply()
			}.show()
		}
	})
	caja.addView(android.widget.Button(this).apply {
		text = "Color del rayo (cargador)"
		setOnClickListener {
			val actual = try { Color.parseColor(p.getString("rayo_tinte", "#FFC34D")) } catch (e: Exception) { Color.CYAN }
			ColorPickerDialog(act, actual) { nuevo ->
				p.edit().putString("rayo_tinte", String.format("#%08X", nuevo)).apply()
			}.show()
		}
	})
	android.app.AlertDialog.Builder(this).setTitle("Barra de arriba")
		.setView(android.widget.ScrollView(this).apply { addView(caja) })
		.setPositiveButton("Listo", null).show()
}
