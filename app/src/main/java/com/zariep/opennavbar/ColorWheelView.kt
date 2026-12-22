package com.zariep.opennavbar

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class ColorWheelView @JvmOverloads constructor(
	context: Context,
	attrs: AttributeSet? = null
) : View(context, attrs) {

	private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
	private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
		style = Paint.Style.STROKE
		color = Color.WHITE
	}
	private var hue = 0f
	private var sat = 1f
	private var dots: List<Dot> = emptyList()
	private val vibrador: Vibrator? by lazy {
		context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
	}
	private var ultimoPulso = 0L
	private val throttleMs = 40L

	private data class Dot(val cx: Float, val cy: Float, val color: Int, val radius: Float)

	private var onColorChanged: ((Int) -> Unit)? = null

	private fun pulsoVibrar() {
		val v = vibrador ?: return
		val ahora = System.currentTimeMillis()
		if (ahora - ultimoPulso < throttleMs) return
		ultimoPulso = ahora
		try {
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
				v.vibrate(VibrationEffect.createOneShot(15, VibrationEffect.DEFAULT_AMPLITUDE))
			} else {
				@Suppress("DEPRECATION")
				v.vibrate(15)
			}
		} catch (e: Exception) {}
	}

	fun setOnColorChangedListener(l: (Int) -> Unit) { onColorChanged = l }

	fun setColor(color: Int) {
		val hsv = FloatArray(3)
		Color.colorToHSV(color, hsv)
		hue = hsv[0]; sat = hsv[1]
		buildDots(width, height)
		invalidate()
	}

	fun getColor(brightness: Float = 1f): Int =
		Color.HSVToColor(floatArrayOf(hue, sat, brightness.coerceIn(0f, 1f)))

	override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
		super.onSizeChanged(w, h, oldw, oldh)
		buildDots(w, h)
	}

	private fun buildDots(w: Int, h: Int) {
		if (w == 0 || h == 0) return
		val cx = w / 2f
		val cy = h / 2f
		val maxR = (minOf(w, h) / 2f) * 0.92f
		val dotR = maxR / 22f
		val spacing = dotR * 2.15f
		val list = ArrayList<Dot>()
		var r = spacing
		while (r <= maxR) {
			val count = maxOf(1, (2 * Math.PI * r / spacing).toInt())
			for (i in 0 until count) {
				val ang = 2 * Math.PI * i / count
				val dx = (r * cos(ang)).toFloat()
				val dy = (r * sin(ang)).toFloat()
				val hh = (Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 360.0) % 360.0
				val ss = (r / maxR).coerceIn(0f, 1f)
				val col = Color.HSVToColor(floatArrayOf(hh.toFloat(), ss, 1f))
				list.add(Dot(cx + dx, cy + dy, col, dotR))
			}
			r += spacing
		}
		dots = list
	}

	override fun onDraw(canvas: Canvas) {
		super.onDraw(canvas)
		for (d in dots) {
			dotPaint.color = d.color
			canvas.drawCircle(d.cx, d.cy, d.radius, dotPaint)
		}
		val cx = width / 2f
		val cy = height / 2f
		val maxR = (minOf(width, height) / 2f) * 0.92f
		val rr = maxR * sat
		val ang = Math.toRadians(hue.toDouble())
		val mx = cx + (rr * cos(ang)).toFloat()
		val my = cy + (rr * sin(ang)).toFloat()
		val markerR = maxR / 22f * 1.5f
		ringPaint.strokeWidth = markerR * 0.35f
		canvas.drawCircle(mx, my, markerR, ringPaint)
	}

	override fun onDetachedFromWindow() {
		Sonidos.soldaduraOff()
		super.onDetachedFromWindow()
	}

	override fun onTouchEvent(event: MotionEvent): Boolean {
		if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_MOVE) {
			parent.requestDisallowInterceptTouchEvent(true)
			Sonidos.soldaduraOn(context)
			pulsoVibrar()
			val cx = width / 2f
			val cy = height / 2f
			val maxR = (minOf(width, height) / 2f) * 0.92f
			val dx = event.x - cx
			val dy = event.y - cy
			val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()
			sat = (dist / maxR).coerceIn(0f, 1f)
			hue = ((Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 360.0) % 360.0).toFloat()
			invalidate()
			onColorChanged?.invoke(Color.HSVToColor(floatArrayOf(hue, sat, 1f)))
			return true
		}
		if (event.action == MotionEvent.ACTION_UP || event.action == MotionEvent.ACTION_CANCEL) {
			parent.requestDisallowInterceptTouchEvent(false)
			Sonidos.soldaduraOff()
		}
		return super.onTouchEvent(event)
	}
}
