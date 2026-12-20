package com.zariep.opennavbar

import android.widget.LinearLayout
import android.widget.TextView
import androidx.preference.PreferenceManager
import com.google.android.material.materialswitch.MaterialSwitch

fun AnimatedBackgroundActivity.addEqualizerSwitch(root: LinearLayout) {
    val prefs = PreferenceManager.getDefaultSharedPreferences(this)
    val pad = (16 * resources.displayMetrics.density).toInt()
    val sw = MaterialSwitch(this).apply {
        text = "Ecualizador (Classic Bars)"
        isChecked = prefs.getBoolean("equalizer_enabled", false)
        setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("equalizer_enabled", checked).apply()
        }
    }
    val note = TextView(this).apply {
        text = "Las barras se mueven con la música. Necesita el permiso de audio."
        setPadding(0, 0, 0, pad)
    }
    root.addView(sw)
    root.addView(note)
}
