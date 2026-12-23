package com.zariep.opennavbar

import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.SystemClock
import androidx.preference.PreferenceManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

class GoldClockDrawable(context: Context) : Drawable() {
    companion object {
        private var cache: Pair<Bitmap, Bitmap>? = null
        private fun load(c: Context): Pair<Bitmap, Bitmap> {
            cache?.let { return it }
            val full = c.resources.openRawResource(R.raw.gold_src).use { BitmapFactory.decodeStream(it) }
            val k = full.width / 1672f
            val right = Bitmap.createBitmap(full, (1228 * k).toInt(), (632 * k).toInt(), (246 * k).toInt(), (65 * k).toInt())
            val flip = Matrix().apply { preScale(-1f, 1f) }
            val left = Bitmap.createBitmap(right, 0, 0, right.width, right.height, flip, true)
            return Pair(left, right).also { cache = it }
        }
    }

    private val dp = context.resources.displayMetrics.density
    private val prefs = PreferenceManager.getDefaultSharedPreferences(context)
    private val art = load(context.applicationContext)
    private val rays = prefs.getInt("gold_ray_color", 0xFFFFC34D.toInt())
    private val pic = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        color = rays
    }
    private val time = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
        color = prefs.getInt("gold_time_color", 0xFFFFC34D.toInt())
    }
    private val shade = Paint()
    private val fill = Paint().apply { color = Color.BLACK }
    private val verts = FloatArray(21 * 5 * 2)
    private val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    private var armed = false
    private val tick = Runnable {
        armed = false
        invalidateSelf()
    }

    init {
        if (prefs.contains("gold_ray_color")) {
            val r = Color.red(rays) / 255f * 1.6f
            val g = Color.green(rays) / 255f * 1.6f
            val bl = Color.blue(rays) / 255f * 1.6f
            pic.colorFilter = ColorMatrixColorFilter(floatArrayOf(
                0.3f * r, 0.59f * r, 0.11f * r, 0f, 0f,
                0.3f * g, 0.59f * g, 0.11f * g, 0f, 0f,
                0.3f * bl, 0.59f * bl, 0.11f * bl, 0f, 0f,
                0f, 0f, 0f, 1f, 0f))
        }
    }

    private fun side(canvas: Canvas, bmp: Bitmap, x0: Float, width: Float, phase: Float, dir: Float) {
        val b = bounds
        val h = b.height().toFloat()
        val pad = h * 0.15f
        var n = 0
        for (j in 0..4) for (i in 0..20) {
            val a = i / 20f * 2f * PI.toFloat() + phase * dir
            verts[n++] = x0 + width * i / 20f + if (i == 0 || i == 20) 0f else sin(a + j) * h * 0.05f
            verts[n++] = b.top - pad + (h + 2 * pad) * j / 4f + sin(a) * h * 0.11f
        }
        canvas.drawBitmapMesh(bmp, 20, 4, verts, 0, null, 0, pic)
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        if (w <= 0f || h <= 0f) return
        canvas.drawRect(b, fill)
        canvas.save()
        canvas.clipRect(b)
        val t = (SystemClock.uptimeMillis() % 4000L) / 4000.0
        val phase = (sin(2 * PI * t) * 2 * PI).toFloat()
        val sw = min(h * 3.8f, w * 0.32f)
        side(canvas, art.first, b.left.toFloat(), sw, phase, 1f)
        side(canvas, art.second, b.right - sw, sw, phase, -1f)
        val fade = sw * 0.25f
        for ((from, to) in listOf(b.left + sw - fade to b.left + sw, b.right - sw + fade to b.right - sw)) {
            shade.shader = LinearGradient(from, 0f, to, 0f, Color.TRANSPARENT, Color.BLACK, Shader.TileMode.CLAMP)
            canvas.drawRect(min(from, to), b.top.toFloat(), maxOf(from, to), b.bottom.toFloat(), shade)
        }
        val cx = b.exactCenterX()
        val cy = b.exactCenterY()
        time.textSize = h * 0.68f
        val s = fmt.format(Date())
        val near = time.measureText(s) / 2f + h * 0.2f
        val far = w / 2f - sw - h * 0.1f
        if (far > near) {
            for ((width, alpha) in listOf(4f * dp to 70, 1.5f * dp to 255)) {
                line.strokeWidth = width
                line.alpha = alpha
                canvas.drawLine(cx - far, cy, cx - near, cy, line)
                canvas.drawLine(cx + near, cy, cx + far, cy, line)
            }
        }
        if (!SinHora.activo) canvas.drawText(s, cx, cy - (time.ascent() + time.descent()) / 2f, time)
        line.alpha = 255
        line.style = Paint.Style.STROKE
        line.strokeWidth = 1.5f * dp
        val m = 2f * dp
        canvas.drawRoundRect(b.left + m, b.top + m, b.right - m, b.bottom - m, 10f * dp, 10f * dp, line)
        line.style = Paint.Style.FILL_AND_STROKE
        canvas.restore()
        if (!armed && callback != null) {
            armed = true
            scheduleSelf(tick, SystemClock.uptimeMillis() + 40L)
        }
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(cf: ColorFilter?) {}
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
