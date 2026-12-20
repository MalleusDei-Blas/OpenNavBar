package com.zariep.opennavbar

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlin.math.max
import kotlin.math.sqrt

object AudioLevels {
    const val BANDS = 24
    private const val CAPTURE = 1024
    val levels = FloatArray(BANDS)
    @Volatile var idleFrames = 0
    private var viz: Visualizer? = null
    private var lastTry = 0L
    private var peak = 40f
    private val fft = ByteArray(CAPTURE)
    private val mags = FloatArray(BANDS)
    private val edges = IntArray(BANDS + 1)
    private val handler = Handler(Looper.getMainLooper())
    private val watchdog = Runnable { release() }

    init {
        var prev = 0
        for (i in 0..BANDS) {
            val e = Math.pow(300.0, i.toDouble() / BANDS).toInt()
            prev = max(e, prev + 1)
            edges[i] = prev
        }
    }

    fun poll(context: Context) {
        handler.removeCallbacks(watchdog)
        handler.postDelayed(watchdog, 3000L)
        val v = ensure(context)
        if (v == null) {
            fade()
            return
        }
        val ok = try {
            v.getFft(fft) == 0
        } catch (e: Throwable) {
            false
        }
        if (!ok) {
            release()
            return
        }
        var frameMax = 0f
        for (i in 0 until BANDS) {
            var m = 0f
            for (k in edges[i] until edges[i + 1]) {
                val re = fft[2 * k].toInt()
                val im = fft[2 * k + 1].toInt()
                val mag = sqrt((re * re + im * im).toFloat())
                if (mag > m) m = mag
            }
            m *= 0.7f + i * 0.04f
            mags[i] = m
            if (m > frameMax) frameMax = m
        }
        peak = max(max(peak * 0.992f, frameMax), 20f)
        if (frameMax < 3f) idleFrames++ else idleFrames = 0
        for (i in 0 until BANDS) {
            val x = sqrt((mags[i] / peak).coerceIn(0f, 1f))
            levels[i] = if (x >= levels[i]) x else max(x, levels[i] - 0.07f)
        }
    }

    private fun fade() {
        for (i in 0 until BANDS) levels[i] = max(0f, levels[i] - 0.07f)
        idleFrames++
    }

    private fun ensure(context: Context): Visualizer? {
        val cur = viz
        if (cur != null) return cur
        val now = SystemClock.uptimeMillis()
        if (now - lastTry < 3000L) return null
        lastTry = now
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return null
        var v: Visualizer? = null
        return try {
            v = Visualizer(0)
            v.setEnabled(false)
            v.setCaptureSize(CAPTURE)
            v.setEnabled(true)
            viz = v
            v
        } catch (e: Throwable) {
            try { v?.release() } catch (e2: Throwable) {}
            null
        }
    }

    private fun release() {
        val v = viz
        viz = null
        if (v != null) {
            try { v.setEnabled(false) } catch (e: Throwable) {}
            try { v.release() } catch (e: Throwable) {}
        }
        java.util.Arrays.fill(levels, 0f)
        idleFrames = 100
    }
}
