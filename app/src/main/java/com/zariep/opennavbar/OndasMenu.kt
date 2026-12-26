package com.zariep.opennavbar

import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.preference.PreferenceManager
import com.google.android.material.slider.Slider

private const val VERDE = 0xFF7ED321.toInt()
private const val GRIS = 0xFF272833.toInt()

private fun AnimatedBackgroundActivity.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

private fun AnimatedBackgroundActivity.pastilla(texto: String) = TextView(this).apply {
	text = texto
	textSize = 14f
	gravity = Gravity.CENTER
	setPadding(dp(18), dp(12), dp(18), dp(12))
}

private fun AnimatedBackgroundActivity.pintar(t: TextView, fondo: Int, letra: Int) {
	t.background = GradientDrawable().apply {
		setColor(fondo)
		cornerRadius = dp(30).toFloat()
	}
	t.setTextColor(letra)
}

fun AnimatedBackgroundActivity.addOndas(root: LinearLayout) {
	val prefs = PreferenceManager.getDefaultSharedPreferences(this)
	root.addView(TextView(this).apply {
		text = "Flat Waves"
		textSize = 30f
		gravity = Gravity.END
		setPadding(0, dp(16), dp(16), dp(8))
	})
	val fila = LinearLayout(this).apply {
		gravity = Gravity.END
		setPadding(0, 0, dp(16), dp(24))
	}
	val lapiz = pastilla("\u270E")
	pintar(lapiz, GRIS, Color.WHITE)
	lapiz.setOnClickListener { panelOndas() }
	val aplicar = pastilla("")
	fun estado() {
		val si = Ondas.activo(prefs)
		aplicar.text = if (si) "APLICADO" else "\u2713  APLICAR"
		pintar(aplicar, if (si) VERDE else GRIS, if (si) Color.BLACK else Color.WHITE)
	}
	aplicar.setOnClickListener {
		val si = !Ondas.activo(prefs)
		val cambio = prefs.edit().putBoolean("ondas_on", si)
		if (si && !prefs.getBoolean("ondas_arriba", false)) cambio.putBoolean("ondas_abajo", true)
		cambio.apply()
		estado()
	}
	estado()
	fila.addView(lapiz)
	fila.addView(aplicar, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(10) })
	root.addView(fila)
}

private fun AnimatedBackgroundActivity.panelOndas() {
	val prefs = PreferenceManager.getDefaultSharedPreferences(this)
	val dialogo = Dialog(this)
	val caja = LinearLayout(this).apply {
		orientation = LinearLayout.VERTICAL
		setPadding(dp(14), dp(8), dp(14), dp(18))
		background = GradientDrawable().apply {
			setColor(0xFF15141A.toInt())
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

	fun deslizador(clave: String, inicial: Int) {
		cuerpo.addView(Slider(this).apply {
			valueFrom = 0f
			valueTo = 10f
			stepSize = 1f
			value = prefs.getInt(clave, inicial).coerceIn(0, 10).toFloat()
			trackActiveTintList = ColorStateList.valueOf(VERDE)
			thumbTintList = ColorStateList.valueOf(0xFFDDDDDD.toInt())
			addOnChangeListener { _, v, _ -> prefs.edit().putInt(clave, v.toInt()).apply() }
		}, LinearLayout.LayoutParams(-1, -2))
	}

	fun mostrar(i: Int) {
		actual = i
		for (j in 0 until titulos.size) {
			titulos[j].setTextColor(if (j == i) Color.WHITE else 0xFFAAAAAA.toInt())
			rayas[j].setBackgroundColor(if (j == i) VERDE else Color.TRANSPARENT)
		}
		cuerpo.removeAllViews()
		if (i == 1) deslizador("ondas_grosor", 5)
		if (i == 2) deslizador("ondas_extender", 10)
		if (i == 3) deslizador("ondas_velocidad", 5)
		if (i == 0) {
			val fila = LinearLayout(this).apply { gravity = Gravity.CENTER }
			for ((texto, clave) in listOf("Parte superior" to "ondas_arriba", "Parte Inferior" to "ondas_abajo")) {
				val b = pastilla(texto)
				fun color() {
					val si = prefs.getBoolean(clave, false)
					pintar(b, if (si) Color.WHITE else GRIS, if (si) Color.BLACK else Color.WHITE)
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
