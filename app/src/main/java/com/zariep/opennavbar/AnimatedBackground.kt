package com.zariep.opennavbar

import android.content.Context
import android.content.SharedPreferences
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.LayerDrawable
import androidx.annotation.RequiresApi
import java.io.File

object AnimatedBackground {
    const val KEY_ENABLED = "animated_bg_enabled"
    const val KEY_STAMP = "animated_bg_stamp"
    private const val FILE_NAME = "animated_bg.bin"
    private const val MAX_WIDTH = 720

    fun file(context: Context): File = File(context.filesDir, FILE_NAME)

    fun load(context: Context): Drawable? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        val f = file(context)
        if (!f.exists()) return null
        return try {
            decode(f)
        } catch (e: Throwable) {
            null
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun decode(f: File): Drawable {
        val source = ImageDecoder.createSource(f)
        val drawable = ImageDecoder.decodeDrawable(source) { decoder, info, _ ->
            val w = info.size.width
            val h = info.size.height
            if (w > MAX_WIDTH) {
                decoder.setTargetSize(MAX_WIDTH, maxOf(1, h * MAX_WIDTH / w))
            }
        }
        if (drawable is AnimatedImageDrawable) {
            drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
        }
        return drawable
    }


    private fun startAnimation(d: Drawable?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && d is AnimatedImageDrawable) d.start()
    }

    private fun stopAnimation(d: Drawable?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && d is AnimatedImageDrawable) d.stop()
    }

    fun applyTo(context: Context, prefs: SharedPreferences, view: View, fallbackColor: Int, propio: String? = null) {
        stopAny(view.background)
        val animated = if (prefs.getBoolean(KEY_ENABLED, false)) load(context) else null
        val base: Drawable = animated ?: ColorDrawable(fallbackColor)
        val clock = propio != null || prefs.getBoolean("clock_enabled", false)
        val eq = prefs.getBoolean("equalizer_enabled", false)
        val layers = ArrayList<Drawable>()
        layers.add(base)
        if (eq) { val st = prefs.getString("equalizer_style", "bars") ?: "bars"; layers.add(if (st == "bars") EqualizerDrawable(context) else NeonEqualizerDrawable(context, st)) }
        val gauges = propio == null && prefs.getBoolean("gauges_enabled", false)
        if (gauges) layers.add(GaugeDrawable(context, prefs))
        if (clock && !gauges) layers.add(when (propio ?: prefs.getString("clock_style", "retro")) { "matrix" -> MatrixClockDrawable(context); "gold" -> GoldClockDrawable(context); "eq" -> EqClockDrawable(context); "sky" -> SkyClockDrawable(context); else -> ClockDrawable(context) })
        layers.add(LiquidoDrawable(context, if (view is ViewGroup) "liquid_bottom" else "liquid_top"))
        view.background = if (layers.size > 1) LayerDrawable(layers.toTypedArray()) else base
        startAnimation(animated)
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) view.getChildAt(i).alpha = if (clock && !gauges && prefs.getString("clock_style", "retro") != "retro") 0.15f else if (clock || gauges) 0.35f else 1f
        }
    }

    private fun stopAny(d: Drawable?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val x = if (d is LayerDrawable && d.numberOfLayers > 0) d.getDrawable(0) else d
        if (x is AnimatedImageDrawable) x.stop()
    }
}
