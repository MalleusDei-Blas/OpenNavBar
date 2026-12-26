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
		Fuegos.start(c); Ondas.start(c)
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

private class FondoComic(private val d: Float) : android.graphics.drawable.Drawable() {
	private val p = Paint(Paint.ANTI_ALIAS_FLAG)
	override fun draw(canvas: Canvas) {
		val w = bounds.width().toFloat()
		val h = bounds.height().toFloat()
		canvas.drawColor(0xFF1E63D6.toInt())
		p.color = 0xFF2F80F5.toInt()
		val largo = w + h
		for (i in 0 until 18) {
			val a = i * 20.0 * Math.PI / 180.0
			val b = a + 10.0 * Math.PI / 180.0
			val rayo = Path()
			rayo.moveTo(w / 2f, h * 0.15f)
			rayo.lineTo(w / 2f + (Math.cos(a) * largo).toFloat(), h * 0.15f + (Math.sin(a) * largo).toFloat())
			rayo.lineTo(w / 2f + (Math.cos(b) * largo).toFloat(), h * 0.15f + (Math.sin(b) * largo).toFloat())
			rayo.close()
			canvas.drawPath(rayo, p)
		}
		p.color = 0x35000000
		val paso = 14 * d
		var y = 0f
		var fila = 0
		while (y < h) {
			var x = if (fila % 2 == 0) 0f else paso / 2f
			while (x < w) {
				canvas.drawCircle(x, y, d + 3f * d * y / h, p)
				x += paso
			}
			y += paso
			fila++
		}
	}
	override fun setAlpha(alpha: Int) {}
	override fun setColorFilter(filtro: ColorFilter?) {}
	override fun getOpacity(): Int = PixelFormat.OPAQUE
}

fun android.app.Activity.topBarDialog() {
	val act = this
	val p = PreferenceManager.getDefaultSharedPreferences(this)
	val d = resources.displayMetrics.density
	fun px(v: Int) = (v * d).toInt()
	fun cuadro(color: Int) = android.graphics.drawable.GradientDrawable().apply {
		setColor(color)
		setStroke(px(4), Color.BLACK)
		cornerRadius = px(12).toFloat()
	}
	fun tintes(si: Int, no: Int) = android.content.res.ColorStateList(
		arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(si, no))
	val pagina = android.widget.LinearLayout(act).apply {
		orientation = android.widget.LinearLayout.VERTICAL
		setPadding(px(14), px(18), px(14), px(30))
	}
	var tarjeta = pagina
	fun cartel(titulo: String, color: Int, tam: Float) {
		pagina.addView(android.widget.TextView(act).apply {
			text = titulo
			textSize = tam
			setTextColor(Color.BLACK)
			typeface = Typeface.create("sans-serif-black", Typeface.BOLD_ITALIC)
			background = cuadro(color)
			setPadding(px(16), px(8), px(18), px(8))
			rotation = -2f
		}, android.widget.LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = px(8) })
	}
	fun seccion(titulo: String, color: Int) {
		cartel(titulo, color, 20f)
		tarjeta = android.widget.LinearLayout(act).apply {
			orientation = android.widget.LinearLayout.VERTICAL
			background = cuadro(Color.WHITE)
			setPadding(px(16), px(10), px(16), px(14))
		}
		pagina.addView(tarjeta, android.widget.LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = px(22) })
	}
	fun interruptor(nombre: String, clave: String, inicial: Boolean) {
		tarjeta.addView(android.widget.Switch(act).apply {
			text = nombre
			textSize = 16f
			setTextColor(Color.BLACK)
			thumbTintList = tintes(0xFFE53935.toInt(), 0xFF777777.toInt())
			trackTintList = tintes(0xFFFF8A80.toInt(), 0xFFBBBBBB.toInt())
			setPadding(0, px(9), 0, px(9))
			isChecked = p.getBoolean(clave, inicial)
			setOnCheckedChangeListener { _, v -> p.edit().putBoolean(clave, v).apply() }
		})
	}
	fun deslizador(nombre: String, clave: String, min: Int, tope: Int, inicial: Int) {
		val texto = android.widget.TextView(act).apply {
			textSize = 16f
			setTextColor(Color.BLACK)
			text = nombre + ": " + p.getInt(clave, inicial)
			setPadding(0, px(8), 0, 0)
		}
		tarjeta.addView(texto)
		tarjeta.addView(android.widget.SeekBar(act).apply {
			max = tope - min
			progress = p.getInt(clave, inicial) - min
			progressTintList = android.content.res.ColorStateList.valueOf(0xFFE53935.toInt())
			thumbTintList = android.content.res.ColorStateList.valueOf(Color.BLACK)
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
	fun boton(nombre: String): android.widget.Button {
		val b = android.widget.Button(act).apply {
			text = nombre
			isAllCaps = false
			setTextColor(Color.BLACK)
			background = cuadro(0xFFFFD600.toInt())
		}
		tarjeta.addView(b, android.widget.LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(10) })
		return b
	}
	fun color(nombre: String, clave: String, defecto: String) {
		boton(nombre).setOnClickListener {
			val actual = try { Color.parseColor(p.getString(clave, defecto)) } catch (e: Exception) { Color.WHITE }
			ColorPickerDialog(act, actual) { nuevo ->
				p.edit().putString(clave, String.format("#%08X", nuevo)).apply()
			}.show()
		}
	}

	cartel("¡BARRA DE ARRIBA!", 0xFFFFD600.toInt(), 27f)

	seccion("BARRA", 0xFFFF5252.toInt())
	interruptor("Barra de arriba", "top_bar_enabled", false)
	deslizador("Tamaño de la barra", "top_bar_size", 60, 200, 100)
	interruptor("Barra transparente", "top_bar_transparent", false)
	val nombres = arrayOf("Igual que abajo", "Clásico", "Matrix", "Dorado", "Ecualizador", "Tiempo")
	val claves = arrayOf("igual", "retro", "matrix", "gold", "eq", "sky")
	fun actual() = maxOf(0, claves.indexOf(p.getString("top_bar_style", "igual")))
	val anim = boton("Animación de arriba: " + nombres[actual()])
	anim.setOnClickListener {
		android.app.AlertDialog.Builder(act).setTitle("Animación de arriba")
			.setSingleChoiceItems(nombres, actual()) { dialogo, i ->
				p.edit().putString("top_bar_style", claves[i]).apply()
				anim.text = "Animación de arriba: " + nombres[i]
				dialogo.dismiss()
			}.show()
	}
	color("Color del rayo (cargador)", "rayo_tinte", "#FFC34D")

	seccion("ÍCONOS", 0xFF69F0AE.toInt())
	interruptor("Wifi", "top_bar_wifi", true)
	interruptor("Batería", "top_bar_battery", true)
	interruptor("Porcentaje de batería", "top_bar_percent", true)
	interruptor("Bluetooth", "top_bar_bluetooth", true)
	interruptor("Linterna", "top_bar_torch", true)
	interruptor("Reloj", "top_bar_clock", false)
	deslizador("Tamaño de íconos", "top_bar_icon_size", 60, 180, 100)
	deslizador("Separación", "top_bar_spacing", -6, 30, 0)
	deslizador("Altura (menos sube, más baja)", "top_bar_offset", -10, 10, 0)
	color("Color de los íconos", "top_bar_icon_color", "#FFFFFF")

	seccion("PECERA Y CARGA", 0xFF40C4FF.toInt())
	interruptor("Carga líquida arriba", "liquid_top", false)
	interruptor("Carga líquida abajo", "liquid_bottom", false)
	interruptor("Pecera arriba", "pecera_top", false)
	interruptor("Pecera abajo", "pecera_bottom", false)
	deslizador("Altura de saltos y burbujas", "pecera_altura", 10, 200, 60)
	val tipos = arrayOf("Mezclados", "Payaso", "Cirujano azul", "Pez ángel", "Pez mariposa", "Pez globo", "Medusa luna", "Medusa neón", "Caballito de mar")
	fun elegido() = (p.getInt("pecera_tipo", -1) + 1).coerceIn(0, tipos.size - 1)
	val selector = boton("Peces: " + tipos[elegido()])
	selector.setOnClickListener {
		android.app.AlertDialog.Builder(act).setTitle("Elegí los peces")
			.setSingleChoiceItems(tipos, elegido()) { dialogo, i ->
				p.edit().putInt("pecera_tipo", i - 1).apply()
				selector.text = "Peces: " + tipos[i]
				dialogo.dismiss()
			}.show()
	}
	deslizador("Cantidad de peces", "pecera_cantidad", 1, 20, 8)
	deslizador("Cantidad de burbujas", "burbujas_cantidad", 0, 50, 14)
	interruptor("Fuegos artificiales (deslizá hacia arriba en la barra de abajo)", "fuegos_dedo", true)
	interruptor("Ondas con la música abajo", "ondas_abajo", false)
	interruptor("Ondas con la música arriba", "ondas_arriba", false)

	seccion("FUEGOS", 0xFFE040FB.toInt())
	interruptor("Show de fuegos artificiales", "fuegos_on", false)
	interruptor("Cuenta regresiva al encender", "fuegos_contar", false)
	interruptor("Fuegos programados", "fuegos_medianoche", true)
	fun rotulo() = String.format("Día y hora: %02d/%02d %02d:%02d", p.getInt("fuegos_dia", 1),
		p.getInt("fuegos_mes", 0) + 1, p.getInt("fuegos_hora", 0), p.getInt("fuegos_min", 0))
	val fecha = boton(rotulo())
	fecha.setOnClickListener {
		val anio = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
		android.app.DatePickerDialog(act, { _, _, mes, dia ->
			android.app.TimePickerDialog(act, { _, hora, minuto ->
				p.edit().putInt("fuegos_dia", dia).putInt("fuegos_mes", mes)
					.putInt("fuegos_hora", hora).putInt("fuegos_min", minuto).apply()
				fecha.text = rotulo()
			}, p.getInt("fuegos_hora", 0), p.getInt("fuegos_min", 0), true).show()
		}, anio, p.getInt("fuegos_mes", 0), p.getInt("fuegos_dia", 1)).show()
	}

	val ventana = android.app.Dialog(act, android.R.style.Theme_DeviceDefault_Light_NoActionBar)
	tarjeta = pagina
	boton("¡LISTO!").setOnClickListener { ventana.dismiss() }
	ventana.setContentView(android.widget.ScrollView(act).apply {
		isFillViewport = true
		addView(pagina)
	})
	ventana.window?.setBackgroundDrawable(FondoComic(d))
	ventana.show()
	ventana.window?.setLayout(-1, -1)
}
