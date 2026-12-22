package com.zariep.opennavbar

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import kotlin.math.max

/**
 * Efecto de "bajón de tensión + chispazo" al encender un interruptor.
 * Usa ValueAnimator/ViewPropertyAnimator (no depende de las animaciones del sistema).
 * Se agrega como overlay al decorView del Activity y se auto-remueve.
 */
object ElectricFlicker {

    private const val DURACION_BAJON = 420L
    private const val DURACION_CHISPAZO = 260L
    private const val ALPHA_BAJON_MAX = 0.55f

    fun trigger(context: Context) {
        val activity = findActivity(context) ?: return
        activity.runOnUiThread { disparar(activity) }
    }

    private fun findActivity(ctx: Context?): Activity? {
        var c = ctx
        while (c is ContextWrapper) {
            if (c is Activity) return c
            c = c.baseContext
        }
        return null
    }

    private fun disparar(activity: Activity) {
        val decor = activity.window?.decorView as? ViewGroup ?: return
        val dp = activity.resources.displayMetrics.density

        val overlay = FrameLayout(activity).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            isClickable = false
            isFocusable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        // Capa del bajón (pantalla se oscurece)
        val bajon = View(activity).apply {
            setBackgroundColor(Color.BLACK)
            alpha = 0f
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        overlay.addView(bajon)

        // Chispazo izquierdo y derecho
        val chispaIzq = crearChispa(activity, dp, Gravity.START)
        val chispaDer = crearChispa(activity, dp, Gravity.END)
        overlay.addView(chispaIzq)
        overlay.addView(chispaDer)

        decor.addView(overlay)

        // Animación del bajón: 0 -> 0.55 -> 0 -> 0.35 -> 0
        val bajonAnim = ValueAnimator.ofFloat(0f, ALPHA_BAJON_MAX, 0f, ALPHA_BAJON_MAX * 0.6f, 0f).apply {
            duration = DURACION_BAJON
            addUpdateListener { bajon.alpha = it.animatedValue as Float }
        }

        // Animación de chispazos: alpha + scaleX corto
        fun animarChispa(v: View) {
            v.alpha = 0f
            v.scaleX = 0.2f
            v.animate()
                .alpha(1f)
                .scaleX(1f)
                .setDuration(60L)
                .withEndAction {
                    v.animate()
                        .alpha(0f)
                        .scaleX(0.6f)
                        .setDuration(DURACION_CHISPAZO - 60L)
                        .start()
                }
                .start()
        }
        animarChispa(chispaIzq)
        animarChispa(chispaDer)

        bajonAnim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                try { decor.removeView(overlay) } catch (_: Throwable) {}
            }
        })
        bajonAnim.start()
    }

    private fun crearChispa(activity: Activity, dp: Float, gravity: Int): View {
        val ancho = (36 * dp).toInt()
        val alto = max((160 * dp).toInt(), 1)
        val v = View(activity)
        val gd = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            colors = intArrayOf(
                Color.TRANSPARENT,
                Color.argb(255, 180, 220, 255),
                Color.WHITE,
                Color.argb(255, 180, 220, 255),
                Color.TRANSPARENT
            )
            orientation = GradientDrawable.Orientation.TOP_BOTTOM
            cornerRadius = 6 * dp
        }
        v.background = gd
        v.alpha = 0f
        v.scaleX = 0.2f
        val lp = FrameLayout.LayoutParams(ancho, alto)
        lp.gravity = gravity or Gravity.CENTER_VERTICAL
        if (gravity == Gravity.START) lp.leftMargin = (4 * dp).toInt()
        else lp.rightMargin = (4 * dp).toInt()
        v.layoutParams = lp
        return v
    }
}
