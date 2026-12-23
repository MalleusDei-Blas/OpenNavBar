package com.zariep.opennavbar

import android.widget.TextView

object Scramble {
    private val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789#@%&*".toCharArray()

    fun shuffle(tv: TextView, durationMs: Long = 1100L) {
        val original = tv.text?.toString() ?: return
        if (original.isEmpty()) return
        val len = original.length
        val runnable = object : Runnable {
            private val start = System.currentTimeMillis()
            private val end = start + durationMs
            override fun run() {
                val now = System.currentTimeMillis()
                if (now >= end) { tv.text = original; return }
                val progress = (now - start).toFloat() / durationMs
                val eased = progress * progress * (3f - 2f * progress)
                val fixedCount = (len * eased).toInt()
                val sb = StringBuilder()
                for (i in 0 until len) {
                    val c = original[i]
                    if (i < fixedCount || c == ' ' || c == '&' || c == '\n') sb.append(c)
                    else sb.append(chars[(Math.random() * chars.size).toInt()])
                }
                tv.text = sb.toString()
                tv.postDelayed(this, 85L)
            }
        }
        tv.postDelayed(runnable, 80L)
    }
}
