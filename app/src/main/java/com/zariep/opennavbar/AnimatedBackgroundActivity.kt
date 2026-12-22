package com.zariep.opennavbar

import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.widget.CompoundButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.PreferenceManager
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch

class AnimatedBackgroundActivity : AppCompatActivity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var toggle: MaterialSwitch
    private lateinit var status: TextView

    private val picker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) saveFile(uri)
    }

    private val toggleListener = CompoundButton.OnCheckedChangeListener { _, checked ->
        notifyChange(checked)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val pad = (16 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 3, pad, pad)
        }
        val title = TextView(this).apply {
            text = "Fondo animado"
            textSize = 24f
        }
        val help = TextView(this).apply {
            text = "Elegí un GIF o WebP animado corto (por ejemplo de 2 segundos). Se repite en loop como fondo de la barra. Usá uno liviano."
            setPadding(0, pad, 0, pad)
        }
        toggle = MaterialSwitch(this).apply { text = "Usar fondo animado" }
        status = TextView(this).apply { setPadding(0, pad, 0, pad) }
        val pick = MaterialButton(this).apply {
            text = "Elegir GIF / WebP"
            setOnClickListener { picker.launch("image/*") }
        }
        val remove = MaterialButton(this).apply {
            text = "Quitar fondo animado"
            setOnClickListener { removeFile() }
        }

        root.addView(title)
        root.addView(help)
        root.addView(toggle)
        root.addView(status)
        root.addView(pick)
        root.addView(remove)
addClockSwitches(root)
addEqualizerSwitch(root)
addGaugeSwitch(root)
        setContentView(android.widget.ScrollView(this).apply { addView(root) })
        refresh()
    }

    private fun refresh() {
        toggle.setOnCheckedChangeListener(null)
        toggle.isChecked = prefs.getBoolean(AnimatedBackground.KEY_ENABLED, false)
        toggle.setOnCheckedChangeListener(toggleListener)
        status.text = if (AnimatedBackground.file(this).exists()) "Archivo cargado: sí" else "Archivo cargado: no"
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
                refresh()
                return
            }
            notifyChange(true)
            refresh()
        } catch (e: Exception) {
            Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun removeFile() {
        AnimatedBackground.file(this).delete()
        notifyChange(false)
        refresh()
    }
}
