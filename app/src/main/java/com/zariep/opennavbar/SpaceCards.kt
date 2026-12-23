package com.zariep.opennavbar

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.View
import android.widget.TextView
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceGroupAdapter
import androidx.recyclerview.widget.RecyclerView

class SpaceCards(private val style: Int = 2) : RecyclerView.ItemDecoration() {
	private val p = Paint(Paint.ANTI_ALIAS_FLAG)
	private val navy = if (style == 4) 0xFF2A0C0C.toInt() else 0xFF0D1030.toInt()
	private val cream = 0xFFF7ECD0.toInt()
	private val black = 0xFF15110F.toInt()
	private val yellow = 0xFFFFD23F.toInt()
	private val orange = 0xFFFF8A1E.toInt()

	@SuppressLint("RestrictedApi")
	private fun isHeader(v: View, r: RecyclerView): Boolean {
		val i = r.getChildAdapterPosition(v)
		return i >= 0 && (r.adapter as? PreferenceGroupAdapter)?.getItem(i) is PreferenceCategory
	}

	override fun getItemOffsets(out: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
		val d = parent.resources.displayMetrics.density
		fun px(n: Int) = (n * d).toInt()
		if (!isHeader(view, parent)) out.set(px(12), px(5), px(12), px(5))
		else if (parent.getChildAdapterPosition(view) == 0) out.set(px(96), px(18), px(14), px(18))
		else out.set(px(14), px(10), px(14), px(10))
	}

	private fun box(c: Canvas, l: Float, t: Float, r: Float, b: Float, grow: Float, rad: Float, color: Int) {
		p.style = Paint.Style.FILL
		p.color = color
		c.drawRoundRect(l - grow, t - grow, r + grow, b + grow, rad + grow, rad + grow, p)
	}

	private fun star(c: Canvas, x: Float, y: Float, s: Float) {
		p.color = yellow
		p.style = Paint.Style.STROKE
		p.strokeWidth = s / 3
		c.drawLine(x - s, y, x + s, y, p)
		c.drawLine(x, y - s, x, y + s, p)
	}

	private fun planet(c: Canvas, x: Float, y: Float, d: Float) {
		c.save()
		c.rotate(-20f, x, y)
		fun ring(start: Float, sweep: Float) {
			p.style = Paint.Style.STROKE
			p.color = black
			p.strokeWidth = 10 * d
			c.drawArc(x - 42 * d, y - 11 * d, x + 42 * d, y + 11 * d, start, sweep, false, p)
			p.color = yellow
			p.strokeWidth = 5 * d
			c.drawArc(x - 42 * d, y - 11 * d, x + 42 * d, y + 11 * d, start, sweep, false, p)
		}
		ring(180f, 180f)
		p.style = Paint.Style.FILL
		p.color = black
		c.drawCircle(x, y, 28 * d, p)
		p.color = orange
		c.drawCircle(x, y, 25 * d, p)
		ring(0f, 180f)
		c.restore()
	}

	private fun dot(c: Canvas, x: Float, y: Float, rad: Float, color: Int) {
		p.style = Paint.Style.FILL
		p.color = color
		c.drawCircle(x, y, rad, p)
	}

	private fun stripes(c: Canvas, w: Float, h: Float, d: Float) {
		p.style = Paint.Style.STROKE
		p.strokeWidth = 14 * d
		p.color = 0xFF8E1B1B.toInt()
		var y = 0f
		while (y < h) {
			c.drawLine(0f, y + 30 * d, 16 * d, y, p)
			c.drawLine(w - 16 * d, y + 30 * d, w, y, p)
			y += 48 * d
		}
	}

	private fun astronaut(c: Canvas, x: Float, y: Float, d: Float) {
		box(c, x - 20 * d, y + 14 * d, x + 20 * d, y + 36 * d, 3 * d, 10 * d, black)
		box(c, x - 20 * d, y + 14 * d, x + 20 * d, y + 36 * d, 0f, 10 * d, cream)
		dot(c, x, y - 4 * d, 29 * d, black)
		dot(c, x, y - 4 * d, 26 * d, 0xFFFFFFFF.toInt())
		box(c, x - 16 * d, y - 17 * d, x + 19 * d, y + 9 * d, 0f, 13 * d, black)
		dot(c, x + 10 * d, y - 10 * d, 4 * d, 0xFFFFFFFF.toInt())
		dot(c, x - 8 * d, y + 26 * d, 4 * d, 0xFFD9262B.toInt())
	}

	private fun redPlanet(c: Canvas, x: Float, y: Float, d: Float) {
		dot(c, x, y, 34 * d, black)
		dot(c, x, y, 31 * d, 0xFFD9362B.toInt())
		dot(c, x - 10 * d, y - 9 * d, 8 * d, orange)
		dot(c, x + 12 * d, y + 8 * d, 6 * d, 0xFF9E1F1A.toInt())
		dot(c, x - 6 * d, y + 16 * d, 4 * d, 0xFF9E1F1A.toInt())
	}

	override fun onDraw(c: Canvas, parent: RecyclerView, state: RecyclerView.State) {
		val d = parent.resources.displayMetrics.density
		c.drawColor(navy)
		if (style == 4) stripes(c, parent.width.toFloat(), parent.height.toFloat(), d)
		for (i in 0 until (if (style == 4) 0 else 24)) {
			val x = ((i * 137 + 29) % 100) / 100f * parent.width
			val y = ((i * 61 + 7) % 100) / 100f * parent.height
			star(c, x, y, (2 + i % 4) * d)
		}
		for (i in 0 until parent.childCount) {
			val v = parent.getChildAt(i)
			val l = v.left.toFloat()
			val t = v.top + v.translationY
			val r = v.right.toFloat()
			val b = v.bottom + v.translationY
			if (isHeader(v, parent)) {
				val title = v.findViewById<TextView>(android.R.id.title)
				if (title != null && title.currentTextColor != yellow) title.setTextColor(yellow)
				if (parent.getChildAdapterPosition(v) == 0) {
					box(c, l, t, r, b, 7 * d, 30 * d, cream)
					box(c, l, t, r, b, 4 * d, 30 * d, black)
					when (style) { 4 -> astronaut(c, l - 50 * d, (t + b) / 2, d); 5 -> redPlanet(c, l - 50 * d, (t + b) / 2, d); else -> planet(c, l - 50 * d, (t + b) / 2, d) }
				} else {
					star(c, r - 16 * d, (t + b) / 2, 7 * d)
					star(c, r - 40 * d, (t + b) / 2, 5 * d)
				}
			} else {
				box(c, l, t, r, b, 4 * d, 16 * d, cream)
				box(c, l, t, r, b, 2.5f * d, 16 * d, black)
				box(c, l, t, r, b, 0f, 16 * d, cream)
			}
		}
	}
}
