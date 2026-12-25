base = "app/src/main/java/com/zariep/opennavbar/"
s = open(base + "SwipeInterceptLayout.kt").read()
pec = open(base + "Pecera.kt").read()
top = open(base + "TopBar.kt").read()
assert "Tiburones" not in s, "El cambio ya estaba hecho"


def cambiar(texto, viejo, nuevo, veces=1):
    assert viejo in texto, "No encontre: " + viejo
    return texto.replace(viejo, nuevo, veces)


# gesto hacia arriba en la barra de abajo
s = cambiar(s, "private var swiping = false", '''private var swiping = false
	private var subiendo = false

	private fun haciaArriba(ev: MotionEvent): Boolean {
		if (orientation == VERTICAL || !androidx.preference.PreferenceManager.getDefaultSharedPreferences(context).getBoolean("tiburones_on", false)) return false
		val alto = startY - ev.rawY
		return alto >= 24 * resources.displayMetrics.density && alto > abs(ev.rawX - startX) * 1.5f
	}''')
import re
s, n = re.subn(r"(startY = ev\.rawY\n(\s+)swiping = false\n)", r"\1\2subiendo = false\n", s)
assert n == 2, "No encontre los toques"
s = cambiar(s, "MotionEvent.ACTION_MOVE -> if (!swiping && isSwipe(ev)) {",
            "MotionEvent.ACTION_MOVE -> if (haciaArriba(ev)) {\n\t\t\t\tsubiendo = true\n\t\t\t\treturn true\n\t\t\t} else if (!swiping && isSwipe(ev)) {")
s = cambiar(s, "MotionEvent.ACTION_MOVE -> if (!swiping && isSwipe(ev)) swiping = true",
            "MotionEvent.ACTION_MOVE -> if (haciaArriba(ev)) subiendo = true else if (!swiping && isSwipe(ev)) swiping = true")
s = cambiar(s, "MotionEvent.ACTION_UP -> if (swiping) {",
            "MotionEvent.ACTION_UP -> if (subiendo) {\n\t\t\t\tsubiendo = false\n\t\t\t\tswiping = false\n\t\t\t\tTiburones.tirar(startX)\n\t\t\t\treturn true\n\t\t\t} else if (swiping) {")

# los peces escapan
pec = cambiar(pec, "fun start(c: Context) {", "fun servicio() = ctx\n\n\tfun start(c: Context) {")
pec = cambiar(pec, "private var leido = 0L", "private var leido = 0L\n\tprivate var huida = 0f")
pec = cambiar(pec, "val x = (t * vel + i * w / cantidad) % ",
              "if (Tiburones.hay) huida += 1.2f * d\n\t\tval x = (t * vel + i * w / cantidad + huida) % ")

top = cambiar(top, 'deslizador("Cantidad de burbujas", "burbujas_cantidad", 0, 50, 14)',
              'deslizador("Cantidad de burbujas", "burbujas_cantidad", 0, 50, 14)\n\tinterruptor("Tiburones (deslizá hacia arriba en la barra de abajo)", "tiburones_on", false)')

kotlin = r'''package com.zariep.opennavbar

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.*
import kotlin.math.*
import kotlin.random.Random

object Tiburones {
	private var vista: Mar? = null
	private var sinTiburon = 0
	val hay get() = vista?.tiburon == true

	fun tirar(x: Float) {
		val c = Pecera.servicio() ?: return
		try {
			val wm = c.getSystemService(Context.WINDOW_SERVICE) as WindowManager
			val v = vista ?: Mar(c).also {
				val lp = WindowManager.LayoutParams(
					WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
					WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
					WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
						WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
					PixelFormat.TRANSLUCENT)
				wm.addView(it, lp)
				vista = it
			}
			sinTiburon++
			val viene = !v.tiburon && (sinTiburon >= 4 || Random.nextFloat() < 0.35f)
			if (viene) sinTiburon = 0
			v.carne(x, viene)
		} catch (e: Exception) {}
	}

	fun cerrar(v: Mar) {
		if (vista !== v) return
		try { (v.context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(v) } catch (e: Exception) {}
		vista = null
	}
}

class Mar(context: Context) : View(context) {
	private class Carne(val x0: Float, val nace: Long) {
		var x = x0
		var y = -1f
		var fin = 0L
	}
	private class Gota(val x: Float, val y: Float, val r: Float, val nace: Long)

	private val p = Paint(Paint.ANTI_ALIAS_FLAG)
	private val d = context.resources.displayMetrics.density
	private val carnes = ArrayList<Carne>()
	private val sangre = ArrayList<Gota>()
	var tiburon = false
		private set
	private var martillo = false
	private var fase = 0
	private var desde = 0L
	private var antes = 0L
	private var tx = 0f
	private var ty = 0f
	private var angulo = 0f
	private var cx = 0f
	private var cy = 0f

	fun carne(x: Float, conTiburon: Boolean) {
		val ahora = SystemClock.uptimeMillis()
		if (carnes.size < 5) carnes.add(Carne(x, ahora))
		if (conTiburon) {
			tiburon = true
			martillo = Random.nextBoolean()
			fase = 0
			desde = ahora
		}
		invalidate()
	}

	override fun onDraw(canvas: Canvas) {
		val w = width.toFloat()
		val h = height.toFloat()
		val ahora = SystemClock.uptimeMillis()
		val dt = if (antes == 0L) 0.016f else minOf(0.05f, (ahora - antes) / 1000f)
		antes = ahora
		if (w == 0f) {
			postInvalidateDelayed(16L)
			return
		}
		val piso = h - 48f * d
		for (c in carnes) {
			val s = (ahora - c.nace) / 1000f
			val cima = h * 0.22f
			if (c.fin == 0L) {
				val sube = minOf(1f, s / 0.9f)
				c.y = if (s < 0.9f) piso - (piso - cima) * (1f - (1f - sube) * (1f - sube)) else cima + (piso - cima) * (s - 0.9f) / 6f
				c.x = c.x0 + sin(s * 2.2f) * 22f * d
				if (sangre.size < 160) sangre.add(Gota(c.x + (Random.nextFloat() - 0.5f) * 10f * d, c.y, (2f + Random.nextFloat() * 3f) * d, ahora))
				if (s > 0.9f && c.y >= piso) c.fin = ahora
			}
		}
		carnes.removeAll { it.fin != 0L && ahora - it.fin > 700L }
		sangre.removeAll { ahora - it.nace > 1800L }
		p.style = Paint.Style.FILL
		for (g in sangre) {
			val k = (ahora - g.nace) / 1800f
			p.color = 0xFFB00012.toInt()
			p.alpha = (150 * (1f - k)).toInt()
			canvas.drawCircle(g.x + sin(k * 6f + g.r) * 6f * d, g.y - k * 14f * d, g.r * (1f + 2.2f * k), p)
		}
		for (c in carnes) carne(canvas, c, if (c.fin == 0L) 1f else 1f - (ahora - c.fin) / 700f)
		if (tiburon) nadar(canvas, ahora, dt, w)
		if (carnes.isEmpty() && sangre.isEmpty() && !tiburon) {
			antes = 0L
			post { Tiburones.cerrar(this) }
			return
		}
		postInvalidateDelayed(20L)
	}

	private fun carne(canvas: Canvas, c: Carne, alfa: Float) {
		val a = (255 * alfa.coerceIn(0f, 1f)).toInt()
		canvas.save()
		canvas.translate(c.x, c.y)
		canvas.rotate((c.x - c.x0) * 1.5f / d)
		canvas.scale(d, d)
		p.style = Paint.Style.FILL
		p.color = 0xFF8E1B1B.toInt()
		p.alpha = a
		canvas.drawOval(-18f, -13f, 18f, 13f, p)
		p.color = 0xFFD84343.toInt()
		p.alpha = a
		canvas.drawOval(-15f, -10f, 14f, 9f, p)
		p.color = 0xFFF8E7D0.toInt()
		p.alpha = a
		canvas.drawCircle(-4f, -1f, 4.5f, p)
		canvas.drawRect(2f, -5f, 9f, -3f, p)
		canvas.drawRect(1f, 3f, 11f, 5f, p)
		canvas.restore()
	}

	private fun nadar(canvas: Canvas, ahora: Long, dt: Float, w: Float) {
		val largo = 190f * d
		if (fase == 0) {
			if (ahora - desde < 1400L) return
			val meta = carnes.firstOrNull { it.fin == 0L }
			tx = if (Random.nextBoolean()) -largo else w + largo
			ty = meta?.y ?: (height * 0.5f)
			fase = 1
		}
		var boca = 0.25f
		if (fase == 1) {
			val meta = carnes.firstOrNull { it.fin == 0L }
			val mx = meta?.x ?: (w / 2f)
			val my = meta?.y ?: (height * 0.6f)
			angulo = atan2(my - ty, mx - tx)
			val paso = w * 0.55f * dt
			tx += cos(angulo) * paso
			ty += sin(angulo) * paso
			val cerca = hypot(mx - tx, my - ty)
			boca = if (cerca < largo) 1f else 0.25f
			if (cerca < largo * 0.45f) {
				if (meta != null) carnes.remove(meta)
				for (i in 0 until 30) sangre.add(Gota(mx + (Random.nextFloat() - 0.5f) * 60f * d, my + (Random.nextFloat() - 0.5f) * 40f * d, (3f + Random.nextFloat() * 5f) * d, ahora))
				fase = 2
				desde = ahora
				cx = mx.coerceIn(w * 0.3f, w * 0.7f)
				cy = my
			}
		} else if (fase == 2) {
			val s = (ahora - desde) / 1000f
			val a = s * 3.6f
			val nx = cx + cos(a) * w * 0.24f
			val ny = cy + sin(a) * 75f * d
			val suave = minOf(1f, dt * 5f)
			val px = tx + (nx - tx) * suave
			val py = ty + (ny - ty) * suave
			angulo = atan2(py - ty, px - tx)
			tx = px
			ty = py
			boca = abs(sin(s * 11f)) * 0.6f
			if (s > 3.6f) fase = 3
		} else {
			angulo = atan2(-1f, if (cos(angulo) >= 0f) 0.35f else -0.35f)
			tx += cos(angulo) * w * 0.6f * dt
			ty += sin(angulo) * w * 0.6f * dt
			boca = 0.1f
			if (ty < -largo) tiburon = false
		}
		canvas.save()
		canvas.translate(tx, ty)
		canvas.rotate(angulo * 180f / PI.toFloat())
		if (cos(angulo) < 0f) canvas.scale(1f, -1f)
		canvas.scale(largo / 100f, largo / 100f)
		dibujar(canvas, sin(ahora / 110f) * 5f, boca)
		canvas.restore()
	}

	private fun parte(canvas: Canvas, camino: Path, color: Int) {
		p.style = Paint.Style.FILL
		p.color = color
		canvas.drawPath(camino, p)
		p.style = Paint.Style.STROKE
		p.strokeWidth = 0.6f
		p.color = 0xFF10202A.toInt()
		canvas.drawPath(camino, p)
		p.style = Paint.Style.FILL
	}

	private fun poli(vararg v: Float) = Path().apply {
		moveTo(v[0], v[1])
		for (i in 2 until v.size step 2) lineTo(v[i], v[i + 1])
		close()
	}

	private fun dibujar(canvas: Canvas, cola: Float, boca: Float) {
		val lomo = if (martillo) 0xFF7A6F63.toInt() else 0xFF5E7481.toInt()
		parte(canvas, poli(-34f, 0f, -52f, -20f + cola, -45f, cola * 0.6f, -50f, 13f + cola, -34f, 3f), lomo)
		parte(canvas, poli(-4f, -10f, -10f, -30f, 12f, -11f), lomo)
		val cuerpo = Path().apply {
			moveTo(-37f, 0f)
			cubicTo(-10f, -18f, 25f, -16f, 48f, -3f)
			lineTo(34f, 2f)
			lineTo(45f, 4f + boca * 9f)
			cubicTo(25f, 16f + boca * 4f, -10f, 12f, -37f, 3f)
			close()
		}
		parte(canvas, cuerpo, lomo)
		val panza = Path().apply {
			moveTo(-30f, 2f)
			cubicTo(-5f, 3f, 20f, 3f, 34f, 3f)
			lineTo(43f, 4f + boca * 9f)
			cubicTo(22f, 14f + boca * 4f, -8f, 11f, -30f, 3f)
			close()
		}
		parte(canvas, panza, 0xFFEFF3F4.toInt())
		if (boca > 0.15f) {
			parte(canvas, poli(34f, 2f, 47f, -2f, 44f, 4f + boca * 9f), 0xFF5A0A12.toInt())
			for (i in 0 until 4) {
				val x = 36f + i * 2.6f
				parte(canvas, poli(x, 1.2f - i * 0.8f, x + 2f, 0.6f - i * 0.8f, x + 1.2f, 4f - i * 0.6f), Color.WHITE)
				val y = 3f + boca * 9f * (i + 1) / 5f
				parte(canvas, poli(x, y, x + 2f, y + 0.6f, x + 1f, y - 2.8f), Color.WHITE)
			}
		}
		parte(canvas, poli(6f, 6f, -8f, 26f, 17f, 8f), lomo)
		p.style = Paint.Style.STROKE
		p.strokeWidth = 0.8f
		p.color = 0xFF10202A.toInt()
		for (i in 0 until 4) canvas.drawLine(16f + i * 3f, -6f, 15f + i * 3f, 4f, p)
		p.style = Paint.Style.FILL
		if (martillo) {
			val cabeza = Path().apply {
				moveTo(40f, -7f)
				cubicTo(46f, -10f, 48f, -24f, 57f, -23f)
				cubicTo(63f, -18f, 56f, -6f, 57f, 1f)
				cubicTo(60f, 9f, 57f, 19f, 50f, 17f)
				cubicTo(47f, 10f, 46f, 2f, 39f, 0f)
				close()
			}
			parte(canvas, cabeza, lomo)
			for (y in floatArrayOf(-18f, 12f)) {
				p.color = Color.BLACK
				canvas.drawCircle(54f, y, 2.6f, p)
				p.color = Color.WHITE
				canvas.drawCircle(54.8f, y - 0.8f, 0.8f, p)
			}
		} else {
			p.color = Color.BLACK
			canvas.drawCircle(33f, -6f, 2.4f, p)
			p.color = Color.WHITE
			canvas.drawCircle(33.7f, -6.7f, 0.7f, p)
		}
	}
}
'''

open(base + "Tiburones.kt", "w").write(kotlin)
open(base + "SwipeInterceptLayout.kt", "w").write(s)
open(base + "Pecera.kt", "w").write(pec)
open(base + "TopBar.kt", "w").write(top)
print("LISTO")
