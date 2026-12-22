package com.zariep.opennavbar

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.view.LayoutInflater
import android.widget.SeekBar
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

		val hsv = FloatArray(3)
		Color.colorToHSV(initialColor, hsv)
		brightness = hsv[2].coerceIn(0f, 1f)

		setupWheel()
		setupBrightness()
		setupAlpha()
		updatePreview()

		setButton(BUTTON_POSITIVE, context.getString(R.string.dialog_ok)) { _, _ ->
			onColorSelected(currentColor)
		}
		setButton(BUTTON_NEGATIVE, context.getString(R.string.dialog_cancel)) { _, _ ->
			dismiss()
		}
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
}
