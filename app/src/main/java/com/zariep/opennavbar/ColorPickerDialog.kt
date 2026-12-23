package com.zariep.opennavbar

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.view.LayoutInflater
import android.view.WindowManager
import android.widget.SeekBar
import android.widget.TextView
import com.zariep.opennavbar.databinding.DialogColorPickerBinding
import kotlin.math.roundToInt

class ColorPickerDialog(
	context: Context,
	initialColor: Int,
	private val onColorSelected: (Int) -> Unit
) : AlertDialog(context) {
	private val binding: DialogColorPickerBinding = DialogColorPickerBinding.inflate(LayoutInflater.from(context))

	private var currentColor = initialColor
	private var brightness = 1f
	private var isUpdating = false

	init {
		setView(binding.root)

		// Fondo semitransparente del diálogo (70% transparente)
		binding.root.setBackgroundColor(Color.argb(77, 0, 0, 0)) // 0x4D = 77 ~ 30% opaco

		val hsv = FloatArray(3)
		Color.colorToHSV(initialColor, hsv)
		brightness = hsv[2].coerceIn(0f, 1f)

		setupWheel()
		setupBrightness()
		setupAlpha()
		updatePreview()
		negritaTextos()

		setButton(BUTTON_POSITIVE, context.getString(R.string.dialog_ok)) { _, _ ->
			onColorSelected(currentColor)
		}
		setButton(BUTTON_NEGATIVE, context.getString(R.string.dialog_cancel)) { _, _ ->
			dismiss()
		}
	}

	override fun show() {
		super.show()
		// Fondo transparente real de la ventana del diálogo (para que se vea el blur detras)
		window?.setBackgroundDrawableResource(android.R.color.transparent)
		window?.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
		window?.setDimAmount(0.15f)
		aplicarBlurFondo()
	}

	override fun dismiss() {
		quitarBlurFondo()
		super.dismiss()
	}

	private fun aplicarBlurFondo() {
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
		val activity = (context as? android.app.Activity)
			?: return
		val decor = activity.window?.decorView ?: return
		decor.setRenderEffect(
			RenderEffect.createBlurEffect(40f, 40f, Shader.TileMode.CLAMP)
		)
	}

	private fun quitarBlurFondo() {
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
		val activity = (context as? android.app.Activity)
			?: return
		val decor = activity.window?.decorView ?: return
		decor.setRenderEffect(null)
	}

	private fun setupWheel() {
		binding.colorWheel.setColor(currentColor)
		binding.colorWheel.setOnColorChangedListener {
			if (isUpdating) return@setOnColorChangedListener
			recomputeFromWheel()
		}
	}

	private fun recomputeFromWheel() {
		val rgb = binding.colorWheel.getColor(brightness)
		currentColor = Color.argb(Color.alpha(currentColor), Color.red(rgb), Color.green(rgb), Color.blue(rgb))
		updatePreview()
	}

	private fun setupBrightness() {
		isUpdating = true
		binding.brightnessSeekBar.progress = (brightness * 100).roundToInt()
		isUpdating = false
		binding.brightnessSeekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
			override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
				if (isUpdating) return
				brightness = progress / 100f
				recomputeFromWheel()
			}
			override fun onStartTrackingTouch(seekBar: SeekBar?) {}
			override fun onStopTrackingTouch(seekBar: SeekBar?) {}
		})
	}

	private fun setupAlpha() {
		isUpdating = true
		binding.alphaSeekBar.progress = Color.alpha(currentColor)
		isUpdating = false
		binding.alphaSeekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
			override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
				if (isUpdating) return
				currentColor = Color.argb(progress, Color.red(currentColor), Color.green(currentColor), Color.blue(currentColor))
				updatePreview()
			}
			override fun onStartTrackingTouch(seekBar: SeekBar?) {}
			override fun onStopTrackingTouch(seekBar: SeekBar?) {}
		})
	}

	private fun updatePreview() {
		binding.colorPreview.setBackgroundColor(currentColor)
		binding.colorHexValue.text = String.format("#%08X", currentColor)
	}

	private fun negritaTextos() {
		val root = binding.root
		fun apply(v: android.view.View?) {
			if (v is TextView) {
				v.setTextColor(Color.BLACK)
				v.setTypeface(v.typeface, android.graphics.Typeface.BOLD)
			} else if (v is android.view.ViewGroup) {
				for (i in 0 until v.childCount) apply(v.getChildAt(i))
			}
		}
		apply(root)
	}

	override fun show() {
		super.show()
		val pos = getButton(BUTTON_POSITIVE)
		val neg = getButton(BUTTON_NEGATIVE)
		pos?.setTextColor(Color.BLACK); pos?.setTypeface(pos?.typeface, android.graphics.Typeface.BOLD)
		neg?.setTextColor(Color.BLACK); neg?.setTypeface(neg?.typeface, android.graphics.Typeface.BOLD)
	}
}
