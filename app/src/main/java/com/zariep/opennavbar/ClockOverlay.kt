package com.zariep.opennavbar

import android.content.Context
import android.content.SharedPreferences
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.PreferenceManager
import com.google.android.material.materialswitch.MaterialSwitch

object ClockOverlay {
    const val KEY_ENABLED = "clock_enabled"
    const val KEY_INFO = "clock_show_info"
    private const val TAG_CLOCK = "onb_clock"

    fun attach(context: Context, prefs: SharedPreferences, homeButton: FrameLayout, homeIcon: ImageView) {
        val old = homeButton.findViewWithTag<View>(TAG_CLOCK)
        if (old != null) homeButton.removeView(old)
        if (prefs.getBoolean(KEY_ENABLED, false)) {
            val clock = ClockView(context, prefs.getBoolean(KEY_INFO, true))
            clock.tag = TAG_CLOCK
            homeButton.addView(clock, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            homeIcon.visibility = View.INVISIBLE
        } else {
            homeIcon.visibility = View.VISIBLE
        }
    }
}

fun AppCompatActivity.addClockSwitches(root: LinearLayout) {
    val prefs = PreferenceManager.getDefaultSharedPreferences(this)
    val labels = listOf(
        "Reloj retro en el botón de inicio" to ClockOverlay.KEY_ENABLED,
        "Mostrar fecha y batería" to ClockOverlay.KEY_INFO
    )
    for ((label, key) in labels) {
        val s = MaterialSwitch(this)
        s.text = label
        s.isChecked = prefs.getBoolean(key, key == ClockOverlay.KEY_INFO)
        s.setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean(key, checked).apply() }
        root.addView(s)
    }
}
