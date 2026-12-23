package com.zariep.opennavbar

import android.view.View
import android.view.ViewGroup
import android.widget.TextView

object Scramble {
    private val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789#@%&*".toCharArray()

    fun shuffle(tv: TextView, durationMs: Long = 1600L) {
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
                tv.postDelayed(this, 110L)
            }
        }
        tv.postDelayed(runnable, 80L)
    }

    fun barajarTodo(root: View?, excluir: Set<String> = emptySet()) {
        if (root == null) return
        if (root is TextView) {
            val t = root.text?.toString() ?: return
            if (t in excluir) return
            shuffle(root)
        } else if (root is ViewGroup) {
            for (i in 0 until root.childCount) barajarTodo(root.getChildAt(i), excluir)
        }
    }
}
