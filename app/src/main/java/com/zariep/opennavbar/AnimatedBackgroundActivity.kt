package com.zariep.opennavbar

import android.content.SharedPreferences
import android.graphics.*
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.PreferenceManager

private class Stripes : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun draw(canvas: Canvas) {
        val h = bounds.height().toFloat()
        canvas.save()
        canvas.clipRect(bounds)
        canvas.drawColor(0xFFF5C0B8.toInt())
        p.color = 0xFFE47878.toInt()
        p.strokeWidth = h / 7
        var x = -h
        while (x < bounds.width() + h) {
            canvas.drawLine(x, h, x + h, 0f, p)
            x += h / 3
        }
        canvas.restore()
    }
    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.OPAQUE
}

class AnimatedBackgroundActivity : AppCompatActivity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var chips: LinearLayout
    private lateinit var content: LinearLayout
    private var section = 0
    private val titles = listOf("FONDO", "ECUALIZADOR", "RELOJ", "MEDIDORES")

    private val picker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) saveFile(uri)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun px(v: Int) = dp(v).toFloat()

    private fun label(t: String, size: Float, color: Int, title: Boolean = false) = TextView(this).apply {
        text = t
        textSize = size
        setTextColor(color)
        typeface = Typeface.create(if (title) "sans-serif-condensed" else "sans-serif", Typeface.BOLD)
    }

    private fun rule() = View(this).apply { setBackgroundColor(INK) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = PreferenceManager.getDefaultSharedPreferences(this)
        section = savedInstanceState?.getInt("section") ?: intent.getIntExtra("section", 0)
        window.statusBarColor = CREAM
        window.navigationBarColor = INK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        val header = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(12))
        }
        header.addView(label("←", 24f, INK).apply {
            gravity = Gravity.CENTER
            background = ComicBox(PAPER, px(3), px(4))
            setOnClickListener { Sonidos.retroceder(this@AnimatedBackgroundActivity); finish() }
        }, LinearLayout.LayoutParams(dp(48), dp(48)))
        header.addView(label("  ORBIT ", 28f, INK, true))
        header.addView(label("BAR", 28f, RED, true))

        chips = LinearLayout(this).apply { setPadding(dp(16), dp(10), dp(16), dp(8)) }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(12), dp(16))
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(CREAM)
        }
        root.addView(header)
        root.addView(rule(), LinearLayout.LayoutParams(-1, dp(3)))
        root.addView(HorizontalScrollView(this).apply { addView(chips) })
        root.addView(rule(), LinearLayout.LayoutParams(-1, dp(3)))
        root.addView(ScrollView(this).apply { addView(content) })
        setContentView(root)
        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("section", section)
    }

    private fun button(t: String, on: Boolean, action: () -> Unit) {
        content.addView(label(t, 17f, if (on) Color.WHITE else INK, true).apply {
            gravity = Gravity.CENTER
            background = ComicBox(if (on) RED else PAPER, px(3), px(5))
            setPadding(dp(12), dp(14), dp(17), dp(19))
            setOnClickListener { action() }
        }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
    }

    private fun hero(title: String, info: String) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ComicBox(0xFFFAE5D7.toInt(), px(3), px(5))
            setPadding(dp(3), dp(3), dp(8), dp(18))
        }
        card.addView(View(this).apply { background = Stripes() }, LinearLayout.LayoutParams(-1, dp(70)))
        card.addView(label(title, 30f, INK, true).apply { setPadding(dp(16), dp(10), dp(16), 0) })
        card.addView(label(info, 14f, GREY).apply { setPadding(dp(16), dp(6), dp(16), 0) })
        content.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) })
    }

    private fun heading(t: String) {
        content.addView(label(t, 14f, RED).apply { setPadding(0, dp(8), 0, dp(8)) })
    }

    override fun onBackPressed() {
        Sonidos.retroceder(this)
        super.onBackPressed()
    }

    private fun switch(key: String, turnOff: String? = null) {
        val on = prefs.getBoolean(key, false)
        // electric flicker lo dispara el boton, no el switch()
        button(if (on) "✔  ACTIVADO · TOCÁ PARA APAGAR" else "ACTIVAR", on) {
            ElectricFlicker.trigger(this@AnimatedBackgroundActivity)
            val e = prefs.edit().putBoolean(key, !on)
            if (!on && turnOff != null) e.putBoolean(turnOff, false)
            e.apply()
            Sonidos.clic(this@AnimatedBackgroundActivity)
            render()
        }
    }

    private fun colorButton(t: String, key: String, def: Int) {
        val color = prefs.getInt(key, def)
        button("●  $t", false) {
            ColorPickerDialog(this, color) { c ->
                prefs.edit().putInt(key, c).apply()
                render()
            }.show()
        }
        val last = content.getChildAt(content.childCount - 1) as TextView
        val s = android.text.SpannableString(last.text)
        s.setSpan(android.text.style.ForegroundColorSpan(color), 0, 1, 0)
        last.text = s
    }

    private fun render() {
        chips.removeAllViews()
        titles.forEachIndexed { i, t ->
            val on = i == section
            chips.addView(label(t, 15f, if (on) Color.WHITE else INK, true).apply {
                background = ComicBox(if (on) RED else PAPER, px(3), px(3), px(8))
                setPadding(dp(18), dp(8), dp(21), dp(11))
                setOnClickListener {
                    Sonidos.entrarPestana(this@AnimatedBackgroundActivity)
                    section = i
                    render()
                }
            }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(10) })
        }

        content.removeAllViews()
        when (section) {
            0 -> {
                hero("FONDO ANIMADO", "Un GIF o WebP corto en loop, de fondo en la barra. Usá uno liviano.")
                val on = prefs.getBoolean(AnimatedBackground.KEY_ENABLED, false)
                button(if (on) "✔  ACTIVADO · TOCÁ PARA APAGAR" else "ACTIVAR", on) {
                    notifyChange(!on)
                    render()
                }
                heading(if (AnimatedBackground.file(this).exists()) "ARCHIVO CARGADO: SÍ" else "ARCHIVO CARGADO: NO")
                button("ELEGIR GIF / WEBP", false) { picker.launch("image/*") }
                button("QUITAR FONDO ANIMADO", false) { removeFile() }
            }
            1 -> {
                hero("ECUALIZADOR", "Se mueve con la música. Necesita el permiso de audio.")
                switch("equalizer_enabled")
                addOndas(content)
                heading("ESTILO")
                val current = prefs.getString("equalizer_style", "bars")
                listOf("bars" to "CLASSIC BARS", "circular" to "CIRCULAR", "wave" to "WAVEFORM", "particles" to "PARTÍCULAS")
                    .forEach { (key, name) ->
                        button(name, key == current) {
                            prefs.edit().putString("equalizer_style", key).apply()
                            render()
                        }
                    }
            }
            2 -> {
                hero("RELOJ RETRO", "Reloj a lo ancho de la barra. Al activarlo se apagan los medidores.")
                switch(ClockOverlay.KEY_ENABLED, "gauges_enabled")
                addMatrixSwitch(content)
                heading("COLORES MATRIX")
                colorButton("NÚMEROS QUE CAEN", "matrix_rain_color", 0xFF28FF50.toInt())
                colorButton("HORA MATRIX", "matrix_time_color", 0xFF5CFF3D.toInt())
                heading("COLORES DORADO")
                colorButton("RAYOS", "gold_ray_color", 0xFFFFC34D.toInt())
                colorButton("HORA DORADA", "gold_time_color", 0xFFFFC34D.toInt())
                heading("COLOR ECUALIZADOR")
                colorButton("HORA DEL ECUALIZADOR", "eq_time_color", Color.WHITE)
                heading("COLOR CIELO")
                colorButton("HORA DEL CIELO", "sky_time_color", Color.WHITE)
                addWeatherControls(content)
            }
            else -> {
                hero("MEDIDORES", "Batería, RAM y temperatura. Al activarlos se apaga el reloj.")
                switch("gauges_enabled", ClockOverlay.KEY_ENABLED)
                heading("COLORES")
                colorButton("COLOR DEL MEDIDOR", "gauge_ring_color", 0xFF39FF14.toInt())
                colorButton("COLOR DE LOS NÚMEROS", "gauge_text_color", Color.WHITE)
            }
        }
    }

    private fun notifyChange(enabled: Boolean) {
        prefs.edit()
            .putBoolean(AnimatedBackground.KEY_ENABLED, enabled)
            .putLong(AnimatedBackground.KEY_STAMP, System.currentTimeMillis())
            .apply()
    }

    private fun saveFile(uri: Uri) {
        try {
            val target = AnimatedBackground.file(this)
            val input = contentResolver.openInputStream(uri)
            if (input == null) {
                Toast.makeText(this, "No pude abrir ese archivo", Toast.LENGTH_LONG).show()
                return
            }
            input.use { src -> target.outputStream().use { out -> src.copyTo(out) } }
            if (AnimatedBackground.load(this) == null) {
                target.delete()
                Toast.makeText(this, "No pude leer ese archivo. Probá con un GIF o WebP.", Toast.LENGTH_LONG).show()
            } else {
                notifyChange(true)
            }
            render()
        } catch (e: Exception) {
            Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun removeFile() {
        AnimatedBackground.file(this).delete()
        notifyChange(false)
        render()
    }
    override fun onResume() {
        super.onResume()
        Scramble.barajarTodo(window.decorView)
    }

}
