package com.zariep.opennavbar
import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.widget.SeekBar
import android.os.Build
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.MaterialColors
import com.zariep.opennavbar.databinding.DialogColorPickerBinding
object MonetColors {
	const val MONET_PRIMARY = "monet_primary"
	const val MONET_SECONDARY = "monet_secondary"
	const val MONET_SURFACE = "monet_surface"
	const val MONET_BACKGROUND = "monet_background"

	// Map values so are translatable
	fun getNamingMap(context: Context): Map<String, String> {
		return mapOf(
			context.getString(R.string.monet_name_primary) to MONET_PRIMARY,
			context.getString(R.string.monet_name_secondary) to MONET_SECONDARY,
			context.getString(R.string.monet_name_surface) to MONET_SURFACE,
			context.getString(R.string.monet_name_background) to MONET_BACKGROUND
		)
	}

	fun getTranslationResId(tag: String?): Int {
			return when (tag) {
				MONET_PRIMARY -> R.string.monet_name_primary
				MONET_SECONDARY -> R.string.monet_name_secondary
				MONET_SURFACE -> R.string.monet_name_surface
				MONET_BACKGROUND -> R.string.monet_name_background
				else -> R.string.version_unknown
			}
		}

	fun getAvailableColors(context: Context): Map<String, Int>? {
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null

		return mapOf(
			MONET_PRIMARY to context.getColor(android.R.color.system_accent1_600),
			MONET_SECONDARY to context.getColor(android.R.color.system_accent2_600),
			MONET_SURFACE to context.getColor(android.R.color.system_neutral1_100),
			MONET_BACKGROUND to context.getColor(android.R.color.system_neutral1_50),
		)
	}

	fun getColorFromTag(context: Context, tag: String?): Int? {
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || tag == null) return null
		val colors = getAvailableColors(context)
		return colors?.get(tag)
	}
}
