package com.zariep.opennavbar

import android.content.Context
import android.content.SharedPreferences
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.View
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

    fun applyTo(context: Context, prefs: SharedPreferences, view: View, fallbackColor: Int) {
        stopAnimation(view.background)
        val animated = if (prefs.getBoolean(KEY_ENABLED, false)) load(context) else null
        if (animated != null) {
            view.background = animated
            startAnimation(animated)
        } else {
            view.setBackgroundColor(fallbackColor)
        }
    }

    private fun startAnimation(d: Drawable?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && d is AnimatedImageDrawable) d.start()
    }

    private fun stopAnimation(d: Drawable?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && d is AnimatedImageDrawable) d.stop()
    }
}
