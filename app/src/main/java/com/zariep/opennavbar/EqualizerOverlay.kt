package com.zariep.opennavbar

import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.preference.PreferenceManager
import com.google.android.material.materialswitch.MaterialSwitch

fun AnimatedBackgroundActivity.addEqualizerSwitch(root: LinearLayout) {
    val prefs = PreferenceManager.getDefaultSharedPreferences(this)
    val pad = (16 * resources.displayMetrics.density).toInt()
    val sw = MaterialSwitch(this).apply {
        text = "Ecualizador"
        isChecked = prefs.getBoolean("equalizer_enabled", false)
        setOnCheckedChangeListener { _, checked ->
            ElectricFlicker.trigger(this@addEqualizerSwitch)
            prefs.edit().putBoolean("equalizer_enabled", checked).apply()
        }
    }
    val note = TextView(this).apply {
        text = "Se mueve con la música. Necesita el permiso de audio."
        setPadding(0, 0, 0, pad / 2)
    }
    val keys = arrayOf("bars", "circular", "wave", "particles")
    val names = arrayOf("Classic Bars", "Circular (anillos neón)", "Waveform (onda neón)", "Partículas neón")
    val spinner = Spinner(this).apply {
        adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item, names)
        val cur = keys.indexOf(prefs.getString("equalizer_style", "bars") ?: "bars")
        setSelection(if (cur >= 0) cur else 0)
        onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                val chosen = keys[pos]
                if (prefs.getString("equalizer_style", "bars") != chosen) {
                    prefs.edit().putString("equalizer_style", chosen).apply()
                }
            }

            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        setPadding(0, 0, 0, pad)
    }
    root.addView(sw)
    root.addView(note)
    root.addView(spinner)
    addOndas(root)
}
