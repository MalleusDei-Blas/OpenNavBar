package com.zariep.opennavbar

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.accessibility.AccessibilityManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.graphics.ColorUtils
import androidx.preference.PreferenceManager
import com.google.android.material.card.MaterialCardView

class MainActivity : AppCompatActivity() {

	private val orange = 0xFFFF7A1A.toInt()
	private val dark = 0xFF101014.toInt()
	private val surface = 0xFF1C1C22.toInt()
	private val soft = 0xFFA6A6B0.toInt()
	private lateinit var list: LinearLayout
	private lateinit var status: TextView

	private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

	private fun label(t: String, size: Float, color: Int) = TextView(this).apply {
		text = t
		textSize = size
		setTextColor(color)
	}

	private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		if (intent?.action == Intent.ACTION_APPLICATION_PREFERENCES) {
			startActivity(Intent(this, SettingsActivity::class.java))
			finish()
			return
		}
		val mode = PreferenceManager.getDefaultSharedPreferences(this).getString("theme_mode", "system")
		AppCompatDelegate.setDefaultNightMode(
			when (mode) {
				"light" -> AppCompatDelegate.MODE_NIGHT_NO
				"dark" -> AppCompatDelegate.MODE_NIGHT_YES
				else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
			}
		)
		window.statusBarColor = orange
		window.navigationBarColor = dark

		val header = column().apply {
			setBackgroundColor(orange)
			setPadding(dp(20), dp(18), dp(20), dp(18))
			setOnClickListener {
				if (!serviceOn()) startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
			}
		}
		header.addView(label("OrbitBar", 28f, Color.WHITE).apply { typeface = Typeface.DEFAULT_BOLD })
		status = label("", 14f, Color.WHITE)
		header.addView(status)

		list = column().apply { setPadding(dp(12), dp(12), dp(12), dp(12)) }
		val root = column().apply { setBackgroundColor(dark) }
		root.addView(header)
		root.addView(ScrollView(this).apply { addView(list) })
		setContentView(root)
	}

	override fun onResume() {
		super.onResume()
		status.text = if (serviceOn()) "● Barra activa" else "○ Barra apagada: tocá acá para activarla"
		buildCards()
	}

	private fun buildCards() {
		list.removeAllViews()
		val prefs = PreferenceManager.getDefaultSharedPreferences(this)
		val bar = try { prefs.getInt("background_color", Color.BLACK) } catch (e: ClassCastException) { Color.BLACK }
		val ink = if (ColorUtils.calculateLuminance(bar) > 0.5) Color.BLACK else Color.WHITE
		val extras = Intent(this, AnimatedBackgroundActivity::class.java)

		card("Fondo animado", "GIF o WebP en loop", "◀          ●          ■",
			Color.WHITE, 0xFF6A11CB.toInt(), 0xFF00B4D8.toInt()) { startActivity(extras) }
		card("Ecualizador", "Se mueve con la música", "▁▃▅▇▆▄▂▃▅▇▅▃▁",
			0xFF39FF14.toInt(), Color.BLACK, Color.BLACK) { startActivity(extras) }
		card("Reloj retro", "Reloj a lo ancho de la barra", "1  2  :  4  5",
			0xFF8FD8FF.toInt(), 0xFF2A2A33.toInt(), 0xFF2A2A33.toInt()) { startActivity(extras) }
		card("Medidores", "Batería, RAM y temperatura", "◯   ◯   ◯", orange, Color.BLACK, Color.BLACK) { startActivity(extras) }
		card("Color e imágenes", "Fondo e íconos de los botones", "◀          ●          ■",
			ink, bar, bar) { settings(0) }
		card("Tamaño y posición", "Alto, ancho y ocultar", "↔     ↕",
			Color.WHITE, 0xFF33333D.toInt(), 0xFF33333D.toInt()) { settings(1) }
		card("Acciones y gestos", "Toques largos y deslizamientos", "●  →  →  →",
			orange, 0xFF33333D.toInt(), 0xFF33333D.toInt()) { settings(2) }

		list.addView(label("Información de la app", 14f, soft).apply {
			gravity = Gravity.CENTER
			setPadding(0, dp(12), 0, dp(12))
			setOnClickListener {
				startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
			}
		})
	}

	private fun settings(tab: Int) {
		startActivity(Intent(this, SettingsActivity::class.java).putExtra("tab", tab))
	}

	private fun card(title: String, sub: String, sample: String, ink: Int, from: Int, to: Int, onTap: () -> Unit) {
		val box = column().apply { setPadding(dp(16), dp(14), dp(16), dp(16)) }
		val top = LinearLayout(this)
		top.addView(label(title, 18f, Color.WHITE), LinearLayout.LayoutParams(0, -2, 1f))
		top.addView(label("✎", 20f, orange))
		box.addView(top)
		box.addView(label(sub, 13f, soft))
		val preview = label(sample, 18f, ink).apply {
			gravity = Gravity.CENTER
			background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(from, to)).apply {
				cornerRadius = dp(12).toFloat()
			}
		}
		box.addView(preview, LinearLayout.LayoutParams(-1, dp(46)).apply { topMargin = dp(10) })
		val c = MaterialCardView(this).apply {
			setCardBackgroundColor(surface)
			radius = dp(18).toFloat()
			strokeWidth = 0
			setOnClickListener { onTap() }
			addView(box)
		}
		list.addView(c, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
	}

	private fun serviceOn(): Boolean {
		val am = getSystemService(ACCESSIBILITY_SERVICE) as AccessibilityManager
		return am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any {
			val s = it.resolveInfo.serviceInfo
			s.packageName == packageName && s.name == NavigationOverlayService::class.java.name
		}
	}
}
