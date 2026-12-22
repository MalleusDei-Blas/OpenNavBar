package com.zariep.opennavbar

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.preference.PreferenceManager

object Sonidos {
	private var pool: SoundPool? = null
	private var pagina = 0
	private var zumbido = 0
	private var stream = 0

	fun init(c: Context) {
		if (pool != null) return
		val attrs = AudioAttributes.Builder()
			.setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
			.setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
			.build()
		val p = SoundPool.Builder().setMaxStreams(3).setAudioAttributes(attrs).build()
		pagina = p.load(c.applicationContext, R.raw.pagina, 1)
		zumbido = p.load(c.applicationContext, R.raw.zumbido, 1)
		pool = p
	}

	private fun activos(c: Context) =
		PreferenceManager.getDefaultSharedPreferences(c).getBoolean("sonidos", true)

	fun pagina(c: Context) {
		init(c)
		if (activos(c)) pool?.play(pagina, 1f, 1f, 1, 0, 1f)
	}

	fun zumbidoOn(c: Context) {
		init(c)
		if (stream == 0 && activos(c)) stream = pool?.play(zumbido, 1f, 1f, 1, -1, 1f) ?: 0
	}

	fun zumbidoOff() {
		if (stream != 0) pool?.stop(stream)
		stream = 0
	}
}
