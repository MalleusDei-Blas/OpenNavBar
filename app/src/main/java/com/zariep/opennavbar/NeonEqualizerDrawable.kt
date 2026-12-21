package com.zariep.opennavbar

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.SystemClock
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

class NeonEqualizerDrawable(context: Context, private val style: String) : Drawable() {
    private val appContext = context.applicationContext
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val hsv = floatArrayOf(0f, 0.9f, 1f)
    private var armed = false
    private val tick = Runnable {
        armed = false
        invalidateSelf()
    }

    private val glowW = floatArrayOf(4.2f, 2.4f, 1f)
    private val glowA = intArrayOf(40, 90, 255)

    private val maxP = 70
    private val px = FloatArray(maxP)
    private val py = FloatArray(maxP)
    private val pv = FloatArray(maxP)
    private val pl = FloatArray(maxP)
    private val ph = FloatArray(maxP)
    private val ps = FloatArray(maxP)
    private var lastT = 0L

    private fun neon(hue: Float, alpha: Int, white: Float): Int {
        hsv[0] = ((hue % 360f) + 360f) % 360f
        hsv[1] = 0.9f - 0.75f * white
        hsv[2] = 1f
        return Color.HSVToColor(alpha.coerceIn(0, 255), hsv)
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        if (w <= 0f || h <= 0f) return
        AudioLevels.poll(appContext)
        val now = SystemClock.uptimeMillis()
        val hue0 = (now % 12000L) / 12000f * 360f
        when (style) {
            "circular" -> drawRings(canvas, b, w, h, hue0)
            "wave" -> drawWave(canvas, b, w, h, hue0, now)
            "particles" -> drawParticles(canvas, b, w, h, hue0, now)
        }
        if (!armed && callback != null) {
            armed = true
            val delay = if (AudioLevels.idleFrames > 25) 250L else 40L
            scheduleSelf(tick, now + delay)
        }
    }

    private fun drawRings(c: Canvas, b: Rect, w: Float, h: Float, hue0: Float) {
        val groups = 12
        val slot = w / groups
        val cy = b.top + h / 2f
        val minR = max(3f, h * 0.08f)
        val maxR = min(slot * 0.48f, h * 0.46f)
        val sw = max(1.5f, h * 0.035f)
        paint.style = Paint.Style.STROKE
        for (g in 0 until groups) {
            val lv = (AudioLevels.levels[g * 2] + AudioLevels.levels[g * 2 + 1]) / 2f
            val cx = b.left + slot * (g + 0.5f)
            val hue = hue0 + g * 26f
            val r = minR + (maxR - minR) * lv
            for (p in 0..2) {
                paint.strokeWidth = sw * glowW[p]
                paint.color = neon(hue, glowA[p], if (p == 2) 0.5f else 0f)
                c.drawCircle(cx, cy, r, paint)
            }
            val r2 = r * 0.55f
            for (p in 1..2) {
                paint.strokeWidth = sw * glowW[p]
                paint.color = neon(hue + 40f, glowA[p], if (p == 2) 0.5f else 0f)
                c.drawCircle(cx, cy, r2, paint)
            }
        }
    }

    private fun drawWave(c: Canvas, b: Rect, w: Float, h: Float, hue0: Float, now: Long) {
        val cy = b.top + h / 2f
        val sw = max(1.5f, h * 0.035f)
        val phase = now / 150f
        buildWave(b, w, cy, h * 0.46f, phase)
        strokePath(c, hue0, sw)
        buildWave(b, w, cy, h * 0.30f, -phase * 0.8f + 2f)
        strokePath(c, hue0 + 150f, sw * 0.8f)
    }

    private fun buildWave(b: Rect, w: Float, cy: Float, amp: Float, phase: Float) {
        val pts = 48
        val step = w / pts
        val last = AudioLevels.BANDS - 1
        path.reset()
        var prevX = b.left.toFloat()
        var prevY = cy
        path.moveTo(prevX, prevY)
        for (i in 1..pts) {
            val x = b.left + step * i
            val pos = i.toFloat() / pts * last
            val i0 = pos.toInt()
            val i1 = min(i0 + 1, last)
            val lv = AudioLevels.levels[i0] + (AudioLevels.levels[i1] - AudioLevels.levels[i0]) * (pos - i0) + 0.03f
            val taper = sin((PI * i / pts).toFloat())
            val y = cy - amp * lv * taper * sin(phase + i * 0.9f)
            path.quadTo(prevX, prevY, (prevX + x) / 2f, (prevY + y) / 2f)
            prevX = x
            prevY = y
        }
        path.lineTo(prevX, prevY)
    }

    private fun strokePath(c: Canvas, hue: Float, sw: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        for (p in 0..2) {
            paint.strokeWidth = sw * glowW[p]
            paint.color = neon(hue, glowA[p], if (p == 2) 0.5f else 0f)
            c.drawPath(path, paint)
        }
    }

    private fun drawParticles(c: Canvas, b: Rect, w: Float, h: Float, hue0: Float, now: Long) {
        val dt = if (lastT == 0L) 0.04f else min((now - lastT) / 1000f, 0.1f)
        lastT = now
        val n = AudioLevels.BANDS
        val slot = w / n
        for (i in 0 until n) {
            val lv = AudioLevels.levels[i]
            if (lv > 0.2f && Random.nextFloat() < lv * 0.5f) {
                spawn(b.left + slot * (i + 0.5f) + (Random.nextFloat() - 0.5f) * slot, b.bottom.toFloat(), lv, hue0 + i * 15f, h)
            }
        }
        paint.style = Paint.Style.FILL
        for (k in 0 until maxP) {
            if (pl[k] <= 0f) continue
            pl[k] -= dt * 1.1f
            py[k] -= pv[k] * dt
            if (pl[k] <= 0f || py[k] < b.top) {
                pl[k] = 0f
                continue
            }
            val a = pl[k].coerceIn(0f, 1f)
            val s = ps[k]
            paint.color = neon(ph[k], (70 * a).toInt(), 0f)
            c.drawCircle(px[k], py[k], s * 3f, paint)
            paint.color = neon(ph[k], (140 * a).toInt(), 0f)
            c.drawCircle(px[k], py[k], s * 1.8f, paint)
            paint.color = neon(ph[k], (255 * a).toInt(), 0.6f)
            c.drawCircle(px[k], py[k], s, paint)
        }
    }

    private fun spawn(x: Float, y: Float, lv: Float, hue: Float, h: Float) {
        for (k in 0 until maxP) {
            if (pl[k] <= 0f) {
                px[k] = x
                py[k] = y - 2f
                pv[k] = h * (0.8f + 1.6f * lv) * (0.7f + 0.6f * Random.nextFloat())
                pl[k] = 1f
                ph[k] = hue
                ps[k] = max(1.5f, h * 0.03f) * (0.8f + 0.8f * Random.nextFloat())
                return
            }
        }
    }

    override fun setAlpha(alpha: Int) {}

    override fun setColorFilter(cf: ColorFilter?) {}

    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
