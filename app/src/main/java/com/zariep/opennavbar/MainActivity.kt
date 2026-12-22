package com.zariep.opennavbar

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.*
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.ColorUtils
import androidx.preference.PreferenceManager

internal const val INK = 0xFF1C150D.toInt()
internal const val RED = 0xFFD8202A.toInt()
internal const val CREAM = 0xFFF1EADC.toInt()
internal const val PAPER = 0xFFF9F5EA.toInt()
internal const val GREY = 0xFF6E6254.toInt()

internal class ComicBox(
	private val fill: Int,
	private val stroke: Float,
	private val shadow: Float,
	private val skew: Float = 0f
) : Drawable() {
	private val p = Paint(Paint.ANTI_ALIAS_FLAG)

	override fun draw(canvas: Canvas) {
		val l = bounds.left + stroke / 2
		val t = bounds.top + stroke / 2
		val r = bounds.right - shadow - stroke / 2
		val b = bounds.bottom - shadow - stroke / 2
		val path = Path().apply {
			moveTo(l + skew, t)
			lineTo(r, t)
			lineTo(r - skew, b)
			lineTo(l, b)
			close()
		}
		p.style = Paint.Style.FILL
		p.color = INK
		canvas.save()
		canvas.translate(shadow, shadow)
		canvas.drawPath(path, p)
		canvas.restore()
		p.color = fill
		canvas.drawPath(path, p)
		p.style = Paint.Style.STROKE
		p.strokeWidth = stroke
		p.color = INK
		canvas.drawPath(path, p)
	}

	override fun setAlpha(alpha: Int) {}
	override fun setColorFilter(colorFilter: ColorFilter?) {}
	@Deprecated("Deprecated in Java")
	override fun getOpacity() = PixelFormat.TRANSLUCENT
}

class MainActivity : AppCompatActivity() {

	private lateinit var list: LinearLayout
	private lateinit var chips: LinearLayout
	private lateinit var status: TextView
	private var filter = 0
	private var prefs: SharedPreferences? = null
	private lateinit var barToggle: TextView
	private lateinit var soundToggle: TextView

	private fun barActive(): Boolean = prefs?.getBoolean("barra_activa", true) ?: true
	private fun soundsActive(): Boolean = prefs?.getBoolean("sonidos", true) ?: true
	private fun refreshToggles() {
		if (::barToggle.isInitialized) {
			val on = barActive()
			barToggle.text = if (on) "● BARRA: ACTIVADA" else "○ BARRA: APAGADA"
			barToggle.setBackgroundColor(if (on) RED else GREY)
			barToggle.setTextColor(Color.WHITE)
		}
		if (::soundToggle.isInitialized) {
			val on = soundsActive()
			soundToggle.text = if (on) "♪" else "✕"
			soundToggle.setTextColor(if (on) RED else GREY)
		}
	}

	private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
	private fun px(v: Int) = dp(v).toFloat()

	private fun label(t: String, size: Float, color: Int, title: Boolean = false) = TextView(this).apply {
		text = t
		textSize = size
		setTextColor(color)
		typeface = Typeface.create(if (title) "sans-serif-condensed" else "sans-serif", Typeface.BOLD)
	}

	private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

	private fun rule() = View(this).apply { setBackgroundColor(INK) }

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		Sonidos.init(this)
		prefs = PreferenceManager.getDefaultSharedPreferences(this)
		if (intent?.action == Intent.ACTION_APPLICATION_PREFERENCES) {
			startActivity(Intent(this, SettingsActivity::class.java))
			finish()
			return
		}
		window.statusBarColor = CREAM
		window.navigationBarColor = INK
		window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

		val header = column().apply {
			setPadding(dp(16), dp(16), dp(16), dp(12))
			setOnClickListener {
				if (!serviceOn()) startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
			}
		}
		val name = LinearLayout(this)
		name.addView(label("ORBIT ", 36f, INK, true))
		name.addView(label("BAR", 36f, RED, true))
		header.addView(name)
		status = label("", 13f, GREY)
		header.addView(status)

		barToggle = label("", 14f, Color.WHITE, true).apply {
			gravity = Gravity.CENTER
			setPadding(dp(12), dp(8), dp(12), dp(8))
			setOnClickListener { toggleBar() }
		}
		header.addView(barToggle, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(8) })

		soundToggle = label("♪", 18f, RED, true).apply {
			gravity = Gravity.CENTER
			setPadding(dp(14), dp(6), dp(14), dp(6))
			setOnClickListener { toggleSounds() }
		}
		header.addView(soundToggle)

		chips = LinearLayout(this).apply { setPadding(dp(16), dp(10), dp(16), dp(8)) }
		list = column().apply { setPadding(dp(16), dp(16), dp(10), dp(12)) }

		val root = column().apply { setBackgroundColor(CREAM) }
		root.addView(header)
		root.addView(rule(), LinearLayout.LayoutParams(-1, dp(3)))
		root.addView(chips)
		root.addView(rule(), LinearLayout.LayoutParams(-1, dp(3)))
		root.addView(ScrollView(this).apply { addView(list) })
		setContentView(root)
	}

	override fun onResume() {
		super.onResume()
		status.text = if (serviceOn()) "● BARRA ACTIVA" else "○ BARRA APAGADA · TOCÁ ACÁ"
		refreshToggles()
		buildChips()
		buildCards()
	}

	private fun toggleBar() {
		val p = prefs ?: return
		p.edit().putBoolean("barra_activa", !barActive()).apply()
		if (!serviceOn()) startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
		refreshToggles()
	}

	private fun toggleSounds() {
		val p = prefs ?: return
		p.edit().putBoolean("sonidos", !soundsActive()).apply()
		refreshToggles()
	}

	private fun buildChips() {
		chips.removeAllViews()
		listOf("TODOS", "ANIMACIONES", "BARRA").forEachIndexed { i, t ->
			val on = i == filter
			val chip = label(t, 15f, if (on) Color.WHITE else INK, true).apply {
				background = ComicBox(if (on) RED else PAPER, px(3), px(3), px(8))
				setPadding(dp(18), dp(8), dp(21), dp(11))
				setOnClickListener {
					Sonidos.pagina(this@MainActivity)
					filter = i
					buildChips()
					buildCards()
				}
			}
			chips.addView(chip, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(10) })
		}
	}

	private fun buildCards() {
		list.removeAllViews()
		val prefs = PreferenceManager.getDefaultSharedPreferences(this)
		val bar = try { prefs.getInt("background_color", Color.BLACK) } catch (e: ClassCastException) { Color.BLACK }
		val ink = if (ColorUtils.calculateLuminance(bar) > 0.5) Color.BLACK else Color.WHITE
		val extras = Intent(this, AnimatedBackgroundActivity::class.java)

		if (filter != 2) {
			card("FONDO ANIMADO", "GIF o WebP en loop", "▶", Color.WHITE, 0xFF6A11CB.toInt()) { startActivity(extras.putExtra("section", 0)) }
			card("ECUALIZADOR", "Se mueve con la música", "▂▇▅", 0xFF39FF14.toInt(), INK) { startActivity(extras.putExtra("section", 1)) }
			card("RELOJ RETRO", "Reloj a lo ancho de la barra", "12:45", 0xFF8FD8FF.toInt(), INK) { startActivity(extras.putExtra("section", 2)) }
			card("MEDIDORES", "Batería, RAM y temperatura", "◯", 0xFF39FF14.toInt(), INK, "NUEVO") { startActivity(extras.putExtra("section", 3)) }
		}
		if (filter != 1) {
			card("COLOR E IMÁGENES", "Fondo e íconos de los botones", "●", ink, bar) { settings(0) }
			card("TAMAÑO Y POSICIÓN", "Alto, ancho y ocultar", "↔", INK, PAPER) { settings(1) }
			card("ACCIONES Y GESTOS", "Toques largos y deslizamientos", "→", Color.WHITE, RED) { settings(2) }
		}

		list.addView(label("INFORMACIÓN DE LA APP  ›", 13f, GREY).apply {
			gravity = Gravity.CENTER
			setPadding(0, dp(8), 0, dp(12))
			setOnClickListener {
				startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
			}
		})
	}

	private fun settings(tab: Int) {
		startActivity(Intent(this, SettingsActivity::class.java).putExtra("tab", tab))
	}

	private fun card(title: String, sub: String, sample: String, ink: Int, fill: Int, tag: String? = null, onTap: () -> Unit) {
		val box = column().apply {
			background = ComicBox(PAPER, px(3), px(6))
			setPadding(dp(14), dp(14), dp(20), dp(16))
			setOnClickListener { Sonidos.pagina(this@MainActivity); onTap() }
		}
		val top = LinearLayout(this)
		top.addView(label(sample, 18f, ink).apply {
			gravity = Gravity.CENTER
			background = ComicBox(fill, px(3), 0f)
		}, LinearLayout.LayoutParams(dp(62), dp(62)))

		val texts = column().apply { setPadding(dp(14), 0, 0, 0) }
		if (tag != null) {
			texts.addView(label(tag, 11f, Color.WHITE).apply {
				background = ComicBox(RED, px(2), 0f)
				setPadding(dp(8), dp(2), dp(8), dp(2))
			}, LinearLayout.LayoutParams(-2, -2))
		}
		texts.addView(label(title, 22f, INK, true))
		texts.addView(label(sub, 12f, GREY))
		top.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
		box.addView(top)

		box.addView(View(this).apply { setBackgroundColor(0xFFB7AE9F.toInt()) },
			LinearLayout.LayoutParams(-1, dp(2)).apply { topMargin = dp(12); bottomMargin = dp(8) })
		box.addView(label("ABRIR  ›", 13f, INK).apply { gravity = Gravity.END })

		list.addView(box, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
	}

	private fun serviceOn(): Boolean {
		val am = getSystemService(ACCESSIBILITY_SERVICE) as AccessibilityManager
		return am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any {
			val s = it.resolveInfo.serviceInfo
			s.packageName == packageName && s.name == NavigationOverlayService::class.java.name
		}
	}
}
