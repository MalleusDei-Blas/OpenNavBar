package com.zariep.opennavbar

import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.preference.PreferenceManager
import com.google.android.material.slider.Slider
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private const val VERDE = 0xFF7ED321.toInt()
private const val GRIS = 0xFFFFE135.toInt()
private val comicfuente = android.graphics.Typeface.create("casual", android.graphics.Typeface.BOLD)

private fun AnimatedBackgroundActivity.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

private fun AnimatedBackgroundActivity.pastilla(texto: String) = TextView(this).apply {
	text = texto
	textSize = 15f
	typeface = comicfuente
	gravity = Gravity.CENTER
	setPadding(dp(18), dp(12), dp(22), dp(16))
}

private fun AnimatedBackgroundActivity.pintar(t: TextView, fondo: Int, letra: Int) {
	val sombra = GradientDrawable().apply {
		setColor(Color.BLACK)
		cornerRadius = dp(14).toFloat()
	}
	val cara = GradientDrawable().apply {
		setColor(fondo)
		cornerRadius = dp(14).toFloat()
		setStroke(dp(3), Color.BLACK)
	}
	t.background = android.graphics.drawable.LayerDrawable(arrayOf(sombra, cara)).apply {
		setLayerInset(0, dp(4), dp(4), 0, 0)
		setLayerInset(1, 0, 0, dp(4), dp(4))
	}
	t.setTextColor(Color.BLACK)
}

private fun AnimatedBackgroundActivity.circulo(color: Int, elegido: Boolean) = View(this).apply {
	background = GradientDrawable().apply {
		shape = GradientDrawable.OVAL
		setColor(color)
		if (elegido) setStroke(dp(3), Color.WHITE)
	}
}

private fun AnimatedBackgroundActivity.barra(clave: String, inicial: Int, maximo: Int, puntos: Boolean) = Slider(this).apply {
	val prefs = PreferenceManager.getDefaultSharedPreferences(context)
	valueFrom = 0f
	valueTo = maximo.toFloat()
	if (puntos) stepSize = 1f
	value = prefs.getInt(clave, inicial).coerceIn(0, maximo).toFloat()
	trackActiveTintList = ColorStateList.valueOf(VERDE)
	thumbTintList = ColorStateList.valueOf(VERDE)
	addOnChangeListener { _, v, _ -> prefs.edit().putInt(clave, v.toInt()).apply() }
}

fun AnimatedBackgroundActivity.addOndas(root: LinearLayout) {
	val prefs = PreferenceManager.getDefaultSharedPreferences(this)

	val muestras = LinearLayout(this).apply {
		gravity = Gravity.END
		setPadding(0, dp(12), dp(16), dp(4))
	}
	fun verColores() {
		muestras.removeAllViews()
		for (c in Ondas.colores(prefs)) {
			muestras.addView(circulo(c, false), LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginStart = dp(4) })
		}
	}
	verColores()
	muestras.setOnClickListener { pantallaColor { verColores() } }
	root.addView(muestras)

	val botones = ArrayList<Pair<String, TextView>>()
	fun estado() {
		val actual = prefs.getString("ondas_estilo", "flat")
		for ((clave, b) in botones) {
			val si = Ondas.activo(prefs) && actual == clave
			b.text = if (si) "APLICADO" else "\u2713  APLICAR"
			pintar(b, if (si) VERDE else GRIS, if (si) Color.BLACK else Color.WHITE)
		}
	}
	val estilos = listOf("flat" to "Flat Waves", "side_waves" to "Side Waves", "side_flutter" to "Side Flutter",
		"side_lights" to "Side Lights", "around" to "Lights Around")
	for ((clave, nombre) in estilos) {
		root.addView(TextView(this).apply {
			text = nombre
			textSize = 30f
			typeface = comicfuente
			setTextColor(GRIS)
			setShadowLayer(2f, dp(3).toFloat(), dp(3).toFloat(), Color.BLACK)
			gravity = Gravity.END
			setPadding(0, dp(14), dp(16), dp(6))
		})
		val fila = LinearLayout(this).apply {
			gravity = Gravity.END
			setPadding(0, 0, dp(16), dp(6))
		}
		val lapiz = pastilla("\u270E")
		pintar(lapiz, GRIS, Color.WHITE)
		lapiz.setOnClickListener { panelOndas(clave) }
		val aplicar = pastilla("")
		botones.add(clave to aplicar)
		aplicar.setOnClickListener {
			val quitar = Ondas.activo(prefs) && prefs.getString("ondas_estilo", "flat") == clave
			val cambio = prefs.edit().putBoolean("ondas_on", !quitar).putString("ondas_estilo", clave)
			if (!prefs.getBoolean("ondas_arriba", false)) cambio.putBoolean("ondas_abajo", true)
			cambio.apply()
			estado()
		}
		fila.addView(lapiz)
		fila.addView(aplicar, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(10) })
		root.addView(fila)
	}
	estado()

	val bordes = pastilla("Definir los bordes de pantalla")
	pintar(bordes, GRIS, Color.WHITE)
	bordes.setOnClickListener { pantallaBordes() }
	root.addView(bordes, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(16), dp(16), dp(16), dp(24)) })
}

private fun AnimatedBackgroundActivity.panelOndas(estilo: String) {
	val prefs = PreferenceManager.getDefaultSharedPreferences(this)
	val dialogo = Dialog(this)
	val caja = LinearLayout(this).apply {
		orientation = LinearLayout.VERTICAL
		setPadding(dp(14), dp(8), dp(14), dp(18))
		background = GradientDrawable().apply {
			setColor(0xFFFFF4D6.toInt())
			setStroke(dp(4), Color.BLACK)
			cornerRadius = dp(16).toFloat()
		}
	}
	val pestanas = LinearLayout(this)
	val cuerpo = LinearLayout(this).apply {
		orientation = LinearLayout.VERTICAL
		gravity = Gravity.CENTER
		minimumHeight = dp(120)
	}
	val titulos = ArrayList<TextView>()
	val rayas = ArrayList<View>()
	var actual = 0

	fun mostrar(i: Int) {
		actual = i
		for (j in 0 until titulos.size) {
			titulos[j].setTextColor(if (j == i) Color.BLACK else 0xFF777777.toInt())
			rayas[j].setBackgroundColor(if (j == i) VERDE else Color.TRANSPARENT)
		}
		cuerpo.removeAllViews()
		if (i == 1) cuerpo.addView(barra("ondas_grosor", 5, 10, true), LinearLayout.LayoutParams(-1, -2))
		if (i == 2) cuerpo.addView(barra("ondas_extender", 10, 10, true), LinearLayout.LayoutParams(-1, -2))
		if (i == 3) cuerpo.addView(barra("ondas_velocidad", 5, 10, true), LinearLayout.LayoutParams(-1, -2))
		if (i == 0 && estilo != "flat") {
			cuerpo.addView(TextView(this).apply {
				text = if (estilo == "around") "Alrededor de toda la pantalla" else "En los costados"
				setTextColor(Color.BLACK)
				gravity = Gravity.CENTER
			})
		}
		if (i == 0 && estilo == "flat") {
			val fila = LinearLayout(this).apply { gravity = Gravity.CENTER }
			for ((texto, clave) in listOf("Parte superior" to "ondas_arriba", "Parte Inferior" to "ondas_abajo")) {
				val b = pastilla(texto)
				fun color() {
					val si = prefs.getBoolean(clave, false)
					pintar(b, if (si) VERDE else GRIS, if (si) Color.BLACK else Color.WHITE)
				}
				color()
				b.setOnClickListener {
					prefs.edit().putBoolean(clave, !prefs.getBoolean(clave, false)).apply()
					color()
				}
				fila.addView(b, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(6); marginEnd = dp(6) })
			}
			cuerpo.addView(fila)
		}
	}

	listOf("Posición", "Grosor", "Extenderse", "Velocidad").forEachIndexed { i, nombre ->
		val columna = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
		val titulo = TextView(this).apply {
			text = nombre
			textSize = 13f
			gravity = Gravity.CENTER
			setPadding(0, dp(12), 0, dp(12))
		}
		val raya = View(this)
		columna.addView(titulo, LinearLayout.LayoutParams(-1, -2))
		columna.addView(raya, LinearLayout.LayoutParams(-1, dp(2)))
		columna.setOnClickListener { mostrar(i) }
		titulos.add(titulo)
		rayas.add(raya)
		pestanas.addView(columna, LinearLayout.LayoutParams(0, -2, 1f))
	}
	caja.addView(pestanas)
	caja.addView(cuerpo, LinearLayout.LayoutParams(-1, -2))

	val pie = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
	val volver = pastilla("\u21BA")
	pintar(volver, GRIS, Color.WHITE)
	volver.setOnClickListener {
		prefs.edit().putInt("ondas_grosor", 5).putInt("ondas_extender", 10).putInt("ondas_velocidad", 5).apply()
		mostrar(actual)
	}
	val guardar = pastilla("\u2713  GUARDAR")
	pintar(guardar, GRIS, Color.WHITE)
	guardar.setOnClickListener { dialogo.dismiss() }
	pie.addView(volver)
	pie.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
	pie.addView(guardar)
	caja.addView(pie)

	mostrar(0)
	dialogo.setContentView(caja)
	dialogo.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
	dialogo.window?.setDimAmount(0.3f)
	dialogo.window?.setGravity(Gravity.BOTTOM)
	dialogo.show()
	dialogo.window?.setLayout((resources.displayMetrics.widthPixels * 0.94f).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
}

private class RuedaPuntos(context: Context) : View(context) {
	private val p = Paint(Paint.ANTI_ALIAS_FLAG)
	val hsv = floatArrayOf(0f, 0f, 1f)
	var alElegir: ((Int) -> Unit)? = null

	override fun onDraw(canvas: Canvas) {
		val cx = width / 2f
		val cy = height / 2f
		val radio = minOf(cx, cy) * 0.92f
		val anillos = 11
		for (r in 0..anillos) {
			val n = if (r == 0) 1 else r * 6
			for (i in 0 until n) {
				val a = i * 360f / n
				val d = radio * r / anillos
				val rad = Math.toRadians(a.toDouble())
				p.color = Color.HSVToColor(floatArrayOf((360f - a) % 360f, r / anillos.toFloat(), hsv[2]))
				canvas.drawCircle(cx + d * cos(rad).toFloat(), cy - d * sin(rad).toFloat(), radio / 28f, p)
			}
		}
		val rad = Math.toRadians(((360f - hsv[0]) % 360f).toDouble())
		val x = cx + radio * hsv[1] * cos(rad).toFloat()
		val y = cy - radio * hsv[1] * sin(rad).toFloat()
		p.style = Paint.Style.STROKE
		p.strokeWidth = radio / 30f
		p.color = Color.WHITE
		canvas.drawCircle(x, y, radio / 13f, p)
		p.style = Paint.Style.FILL
	}

	private var ultimoToque = 0L

	private fun toque() {
		val ya = android.os.SystemClock.uptimeMillis()
		if (ya - ultimoToque < 45L) return
		ultimoToque = ya
		(context.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager)
			.playSoundEffect(android.media.AudioManager.FX_KEY_CLICK, 1f)
		val v = context.getSystemService(Context.VIBRATOR_SERVICE) as android.os.Vibrator
		if (android.os.Build.VERSION.SDK_INT >= 26) v.vibrate(android.os.VibrationEffect.createOneShot(18L, 140))
		else @Suppress("DEPRECATION") v.vibrate(18L)
	}

	override fun onTouchEvent(e: MotionEvent): Boolean {
		parent.requestDisallowInterceptTouchEvent(true)
		if (e.action == MotionEvent.ACTION_DOWN || e.action == MotionEvent.ACTION_MOVE) {
			val cx = width / 2f
			val cy = height / 2f
			val dx = e.x - cx
			val dy = cy - e.y
			val a = (Math.toDegrees(atan2(dy, dx).toDouble()).toFloat() + 360f) % 360f
			val antes = Color.HSVToColor(hsv)
			hsv[0] = (360f - a) % 360f
			hsv[1] = (hypot(dx, dy) / (minOf(cx, cy) * 0.92f)).coerceIn(0f, 1f)
			val color = Color.HSVToColor(hsv)
			if (color != antes) {
				toque()
				alElegir?.invoke(color)
				invalidate()
			}
		}
		return true
	}
}

private fun AnimatedBackgroundActivity.pantallaCompleta(vista: View, fondo: Int): Dialog {
	val dialogo = Dialog(this)
	dialogo.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
	dialogo.setContentView(vista)
	dialogo.window?.setBackgroundDrawable(ColorDrawable(fondo))
	dialogo.show()
	dialogo.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
	return dialogo
}

private fun AnimatedBackgroundActivity.pantallaColor(alCerrar: () -> Unit) {
	val prefs = PreferenceManager.getDefaultSharedPreferences(this)
	val colores = Ondas.colores(prefs)
	var elegido = 0
	var escribiendo = false
	val caja = LinearLayout(this).apply {
		orientation = LinearLayout.VERTICAL
		gravity = Gravity.CENTER_HORIZONTAL
		setPadding(dp(16), dp(16), dp(16), dp(16))
	}
	val atras = TextView(this).apply {
		text = "\u2190"
		textSize = 28f
		setTextColor(Color.WHITE)
	}
	val fila = LinearLayout(this).apply { gravity = Gravity.CENTER }
	val codigo = EditText(this).apply {
		setTextColor(Color.WHITE)
		textSize = 18f
		gravity = Gravity.CENTER
		setSingleLine()
	}
	val rueda = RuedaPuntos(this)
	val brillo = Slider(this).apply {
		valueFrom = 0f
		valueTo = 1f
		trackActiveTintList = ColorStateList.valueOf(VERDE)
		thumbTintList = ColorStateList.valueOf(VERDE)
	}

	fun guardar() {
		prefs.edit().putString("ondas_colores", colores.joinToString(",") { String.format("#%06X", 0xFFFFFF and it) }).apply()
	}
	fun circulos() {
		fila.removeAllViews()
		for (i in 0 until colores.size) {
			val v = circulo(colores[i], i == elegido)
			v.setOnClickListener {
				elegido = i
				circulos()
				Color.colorToHSV(colores[i], rueda.hsv)
				brillo.value = rueda.hsv[2].coerceIn(0f, 1f)
				codigo.setText(String.format("#%06X", 0xFFFFFF and colores[i]))
				rueda.invalidate()
			}
			v.setOnLongClickListener {
				if (colores.size > 1) {
					colores.removeAt(i)
					elegido = 0
					guardar()
					circulos()
				}
				true
			}
			fila.addView(v, LinearLayout.LayoutParams(dp(46), dp(46)).apply { marginStart = dp(5); marginEnd = dp(5) })
		}
	}
	fun poner(color: Int, escribir: Boolean) {
		colores[elegido] = color
		if (escribir) {
			escribiendo = true
			codigo.setText(String.format("#%06X", 0xFFFFFF and color))
			escribiendo = false
		}
		guardar()
		circulos()
	}

	Color.colorToHSV(colores[0], rueda.hsv)
	brillo.value = rueda.hsv[2].coerceIn(0f, 1f)
	codigo.setText(String.format("#%06X", 0xFFFFFF and colores[0]))
	circulos()
	rueda.alElegir = { poner(it, true) }
	brillo.addOnChangeListener { _, v, delUsuario ->
		if (delUsuario) {
			rueda.hsv[2] = v
			rueda.invalidate()
			poner(Color.HSVToColor(rueda.hsv), true)
		}
	}
	codigo.addTextChangedListener(object : TextWatcher {
		override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
		override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
		override fun afterTextChanged(s: Editable?) {
			val t = s?.toString() ?: return
			if (escribiendo || !Regex("#[0-9A-Fa-f]{6}").matches(t)) return
			val color = Color.parseColor(t)
			Color.colorToHSV(color, rueda.hsv)
			rueda.invalidate()
			poner(color, false)
		}
	})

	val agregar = pastilla("+  AGREGAR COLORES")
	pintar(agregar, GRIS, Color.WHITE)
	agregar.setOnClickListener {
		if (colores.size < 6) {
			colores.add(Color.HSVToColor(rueda.hsv))
			elegido = colores.size - 1
			guardar()
			circulos()
		}
	}

	caja.addView(atras, LinearLayout.LayoutParams(-1, -2))
	caja.addView(fila, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) })
	caja.addView(codigo, LinearLayout.LayoutParams(dp(160), -2).apply { topMargin = dp(20) })
	val lado = (resources.displayMetrics.widthPixels * 0.82f).toInt()
	caja.addView(rueda, LinearLayout.LayoutParams(lado, lado).apply { topMargin = dp(12) })
	caja.addView(brillo, LinearLayout.LayoutParams(-1, -2))
	caja.addView(agregar, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(16) })

	val scroll = ScrollView(this)
	scroll.addView(caja)
	val dialogo = pantallaCompleta(scroll, 0xFF0A0A0A.toInt())
	atras.setOnClickListener { dialogo.dismiss() }
	dialogo.setOnDismissListener { alCerrar() }
}

class Marco(context: Context) : View(context) {
	private val p = Paint(Paint.ANTI_ALIAS_FLAG)

	override fun onDraw(canvas: Canvas) {
		val prefs = PreferenceManager.getDefaultSharedPreferences(context)
		val d = resources.displayMetrics.density
		val linea = (2f + prefs.getInt("borde_ancho", 3)) * d
		val radio = prefs.getInt("borde_radio", 30) * d
		p.style = Paint.Style.STROKE
		p.strokeWidth = linea
		p.color = Color.WHITE
		canvas.drawRoundRect(
			prefs.getInt("borde_ini", 0) * 0.8f * d + linea / 2f,
			prefs.getInt("borde_sup", 0) * 0.8f * d + linea / 2f,
			width - prefs.getInt("borde_fin", 0) * 0.8f * d - linea / 2f,
			height - prefs.getInt("borde_inf", 0) * 0.8f * d - linea / 2f,
			radio, radio, p)
		postInvalidateDelayed(50L)
	}
}

private fun AnimatedBackgroundActivity.pantallaBordes() {
	val raiz = FrameLayout(this)
	val caja = LinearLayout(this).apply {
		orientation = LinearLayout.VERTICAL
		setPadding(dp(32), dp(56), dp(32), dp(56))
	}
	val atras = TextView(this).apply {
		text = "\u2190"
		textSize = 28f
		setTextColor(Color.WHITE)
	}
	caja.addView(atras)
	val pestanas = LinearLayout(this)
	val cuerpo = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
	val titulos = ArrayList<TextView>()
	var avanzado = false

	fun deslizador(nombre: String, clave: String, inicial: Int, maximo: Int) {
		cuerpo.addView(TextView(this).apply {
			text = nombre
			textSize = 16f
			setTextColor(Color.WHITE)
			gravity = Gravity.CENTER
			setPadding(0, dp(20), 0, 0)
		}, LinearLayout.LayoutParams(-1, -2))
		cuerpo.addView(barra(clave, inicial, maximo, false), LinearLayout.LayoutParams(-1, -2))
	}
	fun mostrar(i: Int) {
		for (j in 0 until titulos.size) {
			titulos[j].setBackgroundColor(if (j == i) 0xFF1E1E26.toInt() else 0xFF00857A.toInt())
			titulos[j].setTextColor(if (j == i) VERDE else 0xFFBBBBBB.toInt())
		}
		cuerpo.removeAllViews()
		if (i == 0) {
			deslizador("", "borde_radio", 30, 100)
		} else {
			deslizador("Parte superior", "borde_sup", 0, 100)
			deslizador("Parte Inferior", "borde_inf", 0, 100)
			deslizador("Comenzar", "borde_ini", 0, 100)
			deslizador("Fin", "borde_fin", 0, 100)
			cuerpo.addView(TextView(this).apply {
				text = if (avanzado) "Avanzado  \u2303" else "Avanzado  \u2304"
				textSize = 17f
				setTextColor(Color.WHITE)
				gravity = Gravity.CENTER
				setPadding(0, dp(20), 0, 0)
				setOnClickListener {
					avanzado = !avanzado
					mostrar(1)
				}
			}, LinearLayout.LayoutParams(-1, -2))
			if (avanzado) deslizador("Grosor de la línea", "borde_ancho", 3, 20)
		}
	}
	listOf("REDONDEZ", "RELLENO").forEachIndexed { i, nombre ->
		val t = TextView(this).apply {
			text = nombre
			gravity = Gravity.CENTER
			setPadding(0, dp(18), 0, dp(18))
			setOnClickListener { mostrar(i) }
		}
		titulos.add(t)
		pestanas.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
	}
	caja.addView(pestanas, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(48) })
	caja.addView(cuerpo)
	mostrar(0)

	val scroll = ScrollView(this)
	scroll.addView(caja)
	raiz.addView(scroll, FrameLayout.LayoutParams(-1, -1))
	raiz.addView(Marco(this), FrameLayout.LayoutParams(-1, -1))
	val dialogo = pantallaCompleta(raiz, 0xFF009688.toInt())
	dialogo.window?.let { w ->
		w.addFlags(android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
		val lp = w.attributes
		if (android.os.Build.VERSION.SDK_INT >= 28) lp.layoutInDisplayCutoutMode =
			android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
		if (android.os.Build.VERSION.SDK_INT >= 30) lp.fitInsetsTypes = 0
		w.attributes = lp
	}
	atras.setOnClickListener { dialogo.dismiss() }
}
