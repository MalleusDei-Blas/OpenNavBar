package com.zariep.opennavbar

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.widget.LinearLayout
import kotlin.math.abs

// Detects a swipe along the bar, whether it starts on a button or in the gap between buttons.
class SwipeInterceptLayout(context: Context, attrs: AttributeSet? = null) : LinearLayout(context, attrs) {

	var swipeThreshold = Float.MAX_VALUE
	// Called once per swipe with true for right (or down on a vertical bar).
	var onSwipe: ((forward: Boolean) -> Unit)? = null

	private var startX = 0f
	private var startY = 0f
	private var swiping = false
	private var subiendo = false

	private fun haciaArriba(ev: MotionEvent): Boolean {
		if (orientation == VERTICAL || !androidx.preference.PreferenceManager.getDefaultSharedPreferences(context).getBoolean("tiburones_on", false)) return false
		val alto = startY - ev.rawY
		return alto >= 24 * resources.displayMetrics.density && alto > abs(ev.rawX - startX) * 1.5f
	}

	private fun along(ev: MotionEvent) = if (orientation == VERTICAL) ev.rawY - startY else ev.rawX - startX
	private fun across(ev: MotionEvent) = if (orientation == VERTICAL) ev.rawX - startX else ev.rawY - startY

	private fun isSwipe(ev: MotionEvent): Boolean {
		val distance = abs(along(ev))
		return distance >= swipeThreshold && distance > abs(across(ev)) * 1.5f
	}

	override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
		when (ev.actionMasked) {
			MotionEvent.ACTION_DOWN -> {
				startX = ev.rawX
				startY = ev.rawY
				swiping = false
				subiendo = false
			}
			MotionEvent.ACTION_MOVE -> if (haciaArriba(ev)) {
				subiendo = true
				return true
			} else if (!swiping && isSwipe(ev)) {
				swiping = true
				return true
			}
		}
		return false
	}

	override fun onTouchEvent(ev: MotionEvent): Boolean {
		when (ev.actionMasked) {
			MotionEvent.ACTION_DOWN -> {
				startX = ev.rawX
				startY = ev.rawY
				swiping = false
				subiendo = false
				return true
			}
			MotionEvent.ACTION_MOVE -> if (haciaArriba(ev)) subiendo = true else if (!swiping && isSwipe(ev)) swiping = true
			MotionEvent.ACTION_UP -> if (subiendo) {
				subiendo = false
				swiping = false
				Tiburones.tirar(startX)
				return true
			} else if (swiping) {
				swiping = false
				onSwipe?.invoke(along(ev) > 0)
				return true
			}
			MotionEvent.ACTION_CANCEL -> swiping = false
		}
		return super.onTouchEvent(ev)
	}
}
