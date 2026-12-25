package com.zariep.opennavbar

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.*
import kotlin.math.*
import kotlin.random.Random

object Tiburones {
	private var vista: Mar? = null
	private var sin = 0
	val hay get() = vista?.ocupado == true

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
			sin++
			val viene = !v.ocupado && (sin >= 4 || Random.nextFloat() < 0.35f)
			if (viene) sin = 0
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
		var y = 0f
	}
	private class Gota(val x: Float, val y: Float, val r: Float, val nace: Long, val color: Int)
	private class Bicho(val martillo: Boolean, var x: Float, var y: Float, var t: Float) {
		var estado = 0
		var vx = 1f
		var vy = 0f
		var mira = 1f
		var z = 1f
		var golpes = 0
		var fallos = 0
		var disparo = 0f
		var px = 0f
		var py = 0f
	}
	private class Arpon(var x: Float, var y: Float, val vx: Float, val vy: Float, val blanco: Bicho) {
		var vida = 0f
	}
	private class Raja(val x: Float, val y: Float, val nace: Long, val semilla: Int)

	private val p = Paint(Paint.ANTI_ALIAS_FLAG)
	private val d = context.resources.displayMetrics.density
	private val carnes = ArrayList<Carne>()
	private val gotas = ArrayList<Gota>()
	private val bichos = ArrayList<Bicho>()
	private val arpones = ArrayList<Arpon>()
	private val rajas = ArrayList<Raja>()
	private var antes = 0L
	val ocupado get() = bichos.isNotEmpty()

	fun carne(x: Float, conTiburon: Boolean) {
		if (carnes.size < 5) carnes.add(Carne(x, SystemClock.uptimeMillis()))
		if (conTiburon) {
			val martillo = Random.nextBoolean()
			val cuantos = if (Random.nextFloat() < 0.4f) 2 else 1
			val w = resources.displayMetrics.widthPixels.toFloat()
			val h = resources.displayMetrics.heightPixels.toFloat()
			for (i in 0 until cuantos) {
				val izq = if (i == 0) Random.nextBoolean() else bichos[0].x > 0f
				bichos.add(Bicho(if (i == 0) martillo else !martillo, if (izq) -150f * d else w + 150f * d, h * (0.3f + 0.3f * i), -1.2f - i * 0.8f))
			}
		}
		invalidate()
	}

	private fun salpicar(x: Float, y: Float, color: Int, cuantas: Int, radio: Float) {
		val ahora = SystemClock.uptimeMillis()
		for (i in 0 until cuantas) {
			if (gotas.size > 220) break
			gotas.add(Gota(x + (Random.nextFloat() - 0.5f) * radio, y + (Random.nextFloat() - 0.5f) * radio, (2f + Random.nextFloat() * 5f) * d, ahora, color))
		}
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
			val u = minOf(1f, s / 0.9f)
			c.y = if (s < 0.9f) piso - (piso - cima) * (1f - (1f - u) * (1f - u)) else cima + (piso - cima) * (s - 0.9f) / 6f
			c.x = c.x0 + sin(s * 2.2f) * 22f * d
			salpicar(c.x, c.y, 0xFFB00012.toInt(), 1, 10f * d)
		}
		carnes.removeAll { it.y >= piso && ahora - it.nace > 1500L }
		gotas.removeAll { ahora - it.nace > 1800L }
		p.style = Paint.Style.FILL
		for (g in gotas) {
			val k = (ahora - g.nace) / 1800f
			p.color = g.color
			p.alpha = (160 * (1f - k)).toInt()
			val agua = g.color != 0xFFB00012.toInt()
			val y = g.y + (if (agua) k * k * 90f * d else -k * 14f * d)
			canvas.drawCircle(g.x, y, g.r * (if (agua) 1f else 1f + 2f * k), p)
			if (agua) canvas.drawOval(g.x - g.r * 0.5f, y - g.r * (1f + 4f * k), g.x + g.r * 0.5f, y, p)
		}
		for (c in carnes) dibujarCarne(canvas, c)
		for (b in bichos) mover(b, dt, w, h)
		bichos.removeAll { it.estado == 9 }
		moverArpones(canvas, dt, w, h)
		for (b in bichos.sortedBy { it.z }) {
			if (b.estado == 3) pececito(canvas, b.px, b.py, ahora)
			dibujarTiburon(canvas, b, ahora)
		}
		rajas.removeAll { ahora - it.nace > 3500L }
		for (r in rajas) rajadura(canvas, r, ahora)
		if (carnes.isEmpty() && gotas.isEmpty() && bichos.isEmpty() && arpones.isEmpty() && rajas.isEmpty()) {
			antes = 0L
			post { Tiburones.cerrar(this) }
			return
		}
		postInvalidateDelayed(20L)
	}

	// 0 busca carne, 1 mastica, 2 embiste, 3 caza un pez, 4 pelea, 5 zigzag, 6 huye, 7 muere, 9 se fue
	private fun mover(b: Bicho, dt: Float, w: Float, h: Float) {
		b.t += dt
		if (b.t < 0f) return
		val ax = b.x
		val ay = b.y
		fun ir(mx: Float, my: Float, vel: Float): Float {
			val dist = maxOf(1f, hypot(mx - b.x, my - b.y))
			val giro = minOf(1f, dt * 4f)
			b.vx += ((mx - b.x) / dist - b.vx) * giro
			b.vy += ((my - b.y) / dist - b.vy) * giro
			b.x += b.vx * vel * dt
			b.y += b.vy * vel * dt
			return dist
		}
		fun pasar(e: Int) {
			b.estado = e
			b.t = 0f
		}
		when (b.estado) {
			0 -> {
				val meta = carnes.firstOrNull()
				val dist = ir(meta?.x ?: (w / 2f), meta?.y ?: (h * 0.55f), w * 0.6f)
				if (dist < 75f * d || b.t > 5f) {
					if (meta != null) {
						carnes.remove(meta)
						salpicar(meta.x, meta.y, 0xFFB00012.toInt(), 30, 70f * d)
					}
					pasar(1)
				}
			}
			1 -> {
				ir(w / 2f + cos(b.t * 3.5f) * w * 0.3f, h * 0.45f + sin(b.t * 3.5f) * 90f * d, w * 0.55f)
				b.z = 1f + 0.25f * sin(b.t * 3.5f)
				if (b.t > 2.2f) {
					b.px = w * (0.2f + Random.nextFloat() * 0.6f)
					b.py = h * 0.14f
					pasar(if (Random.nextBoolean()) 2 else 3)
				}
			}
			2 -> {
				ir(w / 2f, h * 0.45f, w * 0.15f)
				b.z = 1f + 1.6f * minOf(1f, b.t / 0.8f)
				if (b.t > 0.8f) {
					rajas.add(Raja(b.x + b.mira * 60f * d, b.y, SystemClock.uptimeMillis(), Random.nextInt()))
					b.z = 1f
					pasar(3)
				}
			}
			3 -> {
				b.px += sin(b.t * 5f) * 90f * d * dt
				val dist = ir(b.px, b.py, w * 0.5f)
				if (dist < 60f * d || b.t > 4f) {
					salpicar(b.px, b.py, 0xFFB00012.toInt(), 14, 40f * d)
					salpicar(b.px, b.py, 0xFFBFEFFF.toInt(), 25, 140f * d)
					pasar(4)
				}
			}
			4 -> {
				ir(w / 2f + cos(b.t * 1.6f) * w * 0.35f, h * 0.35f + sin(b.t * 2.3f) * h * 0.1f, w * 0.4f)
				b.z = 1f + 0.2f * sin(b.t * 1.6f)
			}
			5 -> {
				val tramo = (b.t / 0.55f).toInt()
				val lado = if (((b.t / 2.2f).toInt()) % 2 == 0) 0.82f else 0.18f
				ir(w * lado, h * 0.38f + (if (tramo % 2 == 0) -110f else 110f) * d, w * 0.75f)
			}
			6 -> {
				val mx = if (b.px < 0f) -300f * d else if (b.px > w) w + 300f * d else b.x
				ir(mx, b.py, w * 0.7f)
				if (b.x < -170f * d || b.x > w + 170f * d || b.y < -170f * d) pasar(9)
			}
			7 -> {
				b.y += 130f * d * dt
				salpicar(b.x, b.y, 0xFFB00012.toInt(), 1, 30f * d)
				if (b.y > h + 100f * d) pasar(9)
			}
		}
		if (b.estado != 7 && abs(b.x - ax) > 0.5f) b.mira += ((if (b.x > ax) 1f else -1f) - b.mira) * minOf(1f, dt * 7f)
		if (b.estado in 4..6) {
			b.disparo += dt
			if (b.disparo > 1.1f) {
				b.disparo = 0f
				val ox = w * (0.15f + Random.nextFloat() * 0.7f)
				val oy = h - 30f * d
				val vel = 1100f * d
				val vuelo = hypot(b.x - ox, b.y - oy) / vel
				val error = if (Random.nextFloat() < 0.65f) 0f else (if (Random.nextBoolean()) 130f else -130f) * d
				val mx = b.x + (b.x - ax) / dt * vuelo * 0.8f + error
				val my = b.y + (b.y - ay) / dt * vuelo * 0.8f
				val largo = maxOf(1f, hypot(mx - ox, my - oy))
				arpones.add(Arpon(ox, oy, (mx - ox) / largo * vel, (my - oy) / largo * vel, b))
			}
		}
	}

	private fun moverArpones(canvas: Canvas, dt: Float, w: Float, h: Float) {
		val fuera = ArrayList<Arpon>()
		for (a in arpones) {
			a.x += a.vx * dt
			a.y += a.vy * dt
			a.vida += dt
			val b = a.blanco
			val vivo = b.estado in 4..6
			if (vivo && hypot(a.x - b.x, a.y - b.y) < 45f * d * b.z) {
				fuera.add(a)
				b.golpes++
				b.fallos = 0
				b.t = 0f
				b.estado = if (b.golpes >= 3) 7 else 5
				salpicar(a.x, a.y, 0xFFB00012.toInt(), 18, 40f * d)
				salpicar(b.x - b.mira * 90f * d, b.y, 0xFFBFEFFF.toInt(), 45, 220f * d)
				continue
			}
			if (a.x < 0f || a.x > w || a.y < 0f || a.vida > 2f) {
				fuera.add(a)
				if (vivo && b.estado != 6 && ++b.fallos >= 2) {
					val salida = Random.nextInt(3)
					b.px = if (salida == 0) -1f else if (salida == 1) w + 1f else w / 2f
					b.py = if (salida == 2) -300f * d else b.y
					b.estado = 6
					b.t = 0f
				}
				continue
			}
			canvas.save()
			canvas.translate(a.x, a.y)
			canvas.rotate(atan2(a.vy, a.vx) * 180f / PI.toFloat())
			p.style = Paint.Style.FILL
			p.strokeWidth = 1.5f * d
			p.color = 0x90FFFFFF.toInt()
			canvas.drawLine(-110f * d, 0f, -45f * d, 0f, p)
			lanza(canvas)
			canvas.restore()
		}
		arpones.removeAll(fuera)
	}

	private fun lanza(canvas: Canvas) {
		p.style = Paint.Style.FILL
		p.color = 0xFF8D5A2B.toInt()
		canvas.drawRect(-45f * d, -2.5f * d, 0f, 2.5f * d, p)
		p.color = 0xFFCFD8DC.toInt()
		val punta = Path()
		punta.moveTo(16f * d, 0f)
		punta.lineTo(-4f * d, -8f * d)
		punta.lineTo(1f * d, 0f)
		punta.lineTo(-4f * d, 8f * d)
		punta.close()
		canvas.drawPath(punta, p)
	}

	private fun dibujarCarne(canvas: Canvas, c: Carne) {
		canvas.save()
		canvas.translate(c.x, c.y)
		canvas.rotate((c.x - c.x0) * 1.5f / d)
		canvas.scale(d, d)
		p.style = Paint.Style.FILL
		p.color = 0xFF8E1B1B.toInt()
		canvas.drawOval(-18f, -13f, 18f, 13f, p)
		p.color = 0xFFD84343.toInt()
		canvas.drawOval(-15f, -10f, 14f, 9f, p)
		p.color = 0xFFF8E7D0.toInt()
		canvas.drawCircle(-4f, -1f, 4.5f, p)
		canvas.restore()
	}

	private fun pececito(canvas: Canvas, x: Float, y: Float, ahora: Long) {
		val c = sin(ahora / 60f) * 4f * d
		p.style = Paint.Style.FILL
		p.color = 0xFFFF8F00.toInt()
		canvas.drawOval(x - 16f * d, y - 9f * d, x + 16f * d, y + 9f * d, p)
		val cola = Path()
		cola.moveTo(x - 12f * d, y)
		cola.lineTo(x - 28f * d, y - 10f * d + c)
		cola.lineTo(x - 28f * d, y + 10f * d + c)
		cola.close()
		canvas.drawPath(cola, p)
		p.color = Color.BLACK
		canvas.drawCircle(x + 8f * d, y - 2f * d, 2.5f * d, p)
	}

	private fun valor(t: FloatArray, u: Float): Float {
		val x = u * (t.size - 1)
		val i = minOf(t.size - 2, x.toInt())
		return t[i] + (t[i + 1] - t[i]) * (x - i)
	}

	private val arriba = floatArrayOf(1f, 7f, 11f, 14f, 15f, 14f, 12f, 9.5f, 7f, 5f, 3.5f, 2.8f)
	private val abajo = floatArrayOf(1f, 6f, 10f, 12.5f, 13.5f, 12.5f, 10.5f, 8f, 6f, 4.5f, 3.2f, 2.8f)

	private fun aleta(canvas: Canvas, x: Float, y: Float, x1: Float, y1: Float, x2: Float, y2: Float, color: Int) {
		val f = Path()
		f.moveTo(x + 8f, y)
		f.quadTo(x + 1f, (y + y1) / 2f, x1, y1)
		f.quadTo((x1 + x2) / 2f + 3f, (y1 + y2) / 2f - 1f, x2, y2)
		f.close()
		p.style = Paint.Style.FILL
		p.color = color
		canvas.drawPath(f, p)
	}

	private fun dibujarTiburon(canvas: Canvas, b: Bicho, ahora: Long) {
		if (b.estado != 7 && b.t < 0f) return
		val rapido = if (b.estado >= 5) 65f else 110f
		val fase = if (b.estado == 7) 0f else ahora / rapido
		fun ola(u: Float) = sin(fase - u * 4f) * 8f * u * u
		val lomo = if (b.martillo) 0xFF6D6258.toInt() else 0xFF3F5E73.toInt()
		val oscuro = if (b.martillo) 0xFF453D36.toInt() else 0xFF24394A.toInt()
		val escala = 2.1f * d * b.z
		canvas.save()
		canvas.translate(b.x, b.y)
		val inclina = if (b.estado == 7) 25f else (atan2(b.vy, abs(b.vx)) * 180f / PI.toFloat()).coerceIn(-55f, 55f)
		canvas.scale(if (b.mira >= 0f) maxOf(0.25f, b.mira) else minOf(-0.25f, b.mira), if (b.estado == 7) -1f else 1f)
		canvas.rotate(inclina)
		canvas.scale(escala, escala)
		val cola = ola(1f)
		aleta(canvas, 6f, 6f, -2f, 22f + sin(fase * 0.5f) * 3f, -6f, 9f, oscuro)
		aleta(canvas, -45f, cola, -63f, cola - 24f + ola(1.15f) * 0.4f, -52f, cola + 1f, lomo)
		aleta(canvas, -45f, cola, -58f, cola + 16f, -50f, cola, oscuro)
		aleta(canvas, 2f, -12f, -10f, -33f, -14f, -11f + ola(0.55f), lomo)
		val cuerpo = Path()
		cuerpo.moveTo(50f, 0f)
		for (i in 1..20) {
			val u = i / 20f
			cuerpo.lineTo(50f - 96f * u, ola(u) - valor(arriba, u))
		}
		for (i in 20 downTo 1) {
			val u = i / 20f
			cuerpo.lineTo(50f - 96f * u, ola(u) + valor(abajo, u))
		}
		cuerpo.close()
		p.style = Paint.Style.FILL
		p.color = Color.BLACK
		p.shader = LinearGradient(0f, -15f, 0f, 14f, intArrayOf(oscuro, lomo, 0xFFB7C6CE.toInt(), 0xFFF4F7F8.toInt()),
			floatArrayOf(0f, 0.4f, 0.62f, 1f), Shader.TileMode.CLAMP)
		canvas.drawPath(cuerpo, p)
		p.shader = null
		p.style = Paint.Style.STROKE
		p.strokeCap = Paint.Cap.ROUND
		p.strokeWidth = 1.6f
		p.color = 0x55FFFFFF
		canvas.drawArc(-18f, -11f, 36f, 8f, 215f, 100f, false, p)
		p.strokeWidth = 0.9f
		p.color = oscuro
		for (i in 0 until 4) canvas.drawArc(14f + i * 4f, -7f, 22f + i * 4f, 7f, 120f, 120f, false, p)
		p.style = Paint.Style.FILL
		val abre = if (b.estado == 1) abs(sin(b.t * 11f)) else if (b.estado == 0 || b.estado == 2 || b.estado == 3) 0.9f else 0.2f
		val boca = Path()
		boca.moveTo(46f, 3f)
		boca.quadTo(34f, 3f, 25f, 6f)
		boca.quadTo(33f, 8f + 11f * abre, 45f, 5f + 9f * abre)
		boca.close()
		p.color = 0xFF4A0810.toInt()
		canvas.drawPath(boca, p)
		p.color = Color.WHITE
		for (i in 0 until 5) {
			val x = 30f + i * 3.2f
			val diente = Path()
			diente.moveTo(x, 4f)
			diente.lineTo(x + 2.4f, 3.6f)
			diente.lineTo(x + 1.2f, 4f + 4f * abre + 1f)
			diente.close()
			diente.moveTo(x, 6f + 8f * abre)
			diente.lineTo(x + 2.4f, 5.6f + 8.6f * abre)
			diente.lineTo(x + 1.2f, 3f + 7f * abre)
			diente.close()
			canvas.drawPath(diente, p)
		}
		aleta(canvas, 10f, 7f, -10f, 30f + sin(fase * 0.5f + 1f) * 4f, -7f, 10f, lomo)
		var ox = 34f
		var oy = -5f
		if (b.martillo) {
			aleta(canvas, 34f, -8f, 47f, -27f, 49f, -5f, oscuro)
			val martillo = Path()
			martillo.moveTo(40f, -6f)
			martillo.cubicTo(52f, -8f, 68f, 4f, 66f, 18f)
			martillo.cubicTo(58f, 22f, 55f, 7f, 38f, 3f)
			martillo.close()
			p.color = lomo
			canvas.drawPath(martillo, p)
			p.color = Color.BLACK
			canvas.drawCircle(48f, -24f, 2f, p)
			ox = 62f
			oy = 15f
		}
		p.color = Color.BLACK
		canvas.drawCircle(ox, oy, 2.8f, p)
		p.color = Color.WHITE
		canvas.drawCircle(ox + 0.9f, oy - 0.9f, 0.9f, p)
		for (i in 0 until b.golpes) {
			canvas.save()
			canvas.translate(12f - i * 15f, -5f + ola(0.4f + i * 0.15f))
			canvas.rotate(65f + i * 14f)
			canvas.scale(0.45f / d, 0.45f / d)
			lanza(canvas)
			canvas.restore()
		}
		canvas.restore()
		p.style = Paint.Style.STROKE
		p.strokeWidth = 1.2f * d
		p.color = 0x90D8F6FF.toInt()
		for (i in 0 until 5) {
			val f = (ahora / 700f + i * 0.2f) % 1f
			canvas.drawCircle(b.x - b.mira * (100f + f * 90f) * d, b.y - f * 45f * d + sin(f * 9f + i) * 6f * d, (2f + i % 3) * d, p)
		}
	}

	private fun rajadura(canvas: Canvas, r: Raja, ahora: Long) {
		val azar = Random(r.semilla)
		p.style = Paint.Style.STROKE
		p.color = Color.WHITE
		p.alpha = (255 * minOf(1f, (3500L - (ahora - r.nace)) / 1500f)).toInt()
		for (i in 0 until 11) {
			var a = i * 0.571f + azar.nextFloat() * 0.3f
			var x = r.x
			var y = r.y
			val camino = Path()
			camino.moveTo(x, y)
			for (j in 0 until 4) {
				a += (azar.nextFloat() - 0.5f) * 0.6f
				val tramo = (20f + azar.nextFloat() * 35f) * d
				x += cos(a) * tramo
				y += sin(a) * tramo
				camino.lineTo(x, y)
			}
			p.strokeWidth = 1.5f * d
			canvas.drawPath(camino, p)
		}
		canvas.drawCircle(r.x, r.y, 14f * d, p)
		canvas.drawCircle(r.x, r.y, 42f * d, p)
	}
}
