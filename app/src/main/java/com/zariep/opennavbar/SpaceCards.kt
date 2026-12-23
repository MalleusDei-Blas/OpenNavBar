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

class SpaceCards : RecyclerView.ItemDecoration() {
	private val p = Paint(Paint.ANTI_ALIAS_FLAG)
	private val navy = 0xFF0D1030.toInt()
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

	override fun onDraw(c: Canvas, parent: RecyclerView, state: RecyclerView.State) {
		val d = parent.resources.displayMetrics.density
		c.drawColor(navy)
		for (i in 0 until 24) {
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
					planet(c, l - 50 * d, (t + b) / 2, d)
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
