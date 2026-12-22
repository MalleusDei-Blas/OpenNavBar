package com.zariep.opennavbar

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import androidx.preference.PreferenceManager

object Sonidos {
	private var pool: SoundPool? = null
	private var clicId = 0
	private var paginaId = 0
	private var entrarPestanaId = 0
	private var retrocederId = 0
	private var soldadura: MediaPlayer? = null

	private fun activos(c: Context) =
		PreferenceManager.getDefaultSharedPreferences(c).getBoolean("sonidos", true)

	private fun initPool(c: Context) {
		if (pool != null) return
		val attrs = AudioAttributes.Builder()
			.setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
			.setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
			.build()
		val p = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(attrs).build()
		clicId = p.load(c.applicationContext, R.raw.clic, 1)
		paginaId = p.load(c.applicationContext, R.raw.pagina, 1)
		entrarPestanaId = p.load(c.applicationContext, R.raw.entrar_pestana, 1)
		retrocederId = p.load(c.applicationContext, R.raw.retroceder, 1)
		pool = p
	}

	fun init(c: Context) { initPool(c) }

	fun clic(c: Context, forzar: Boolean = false) {
		initPool(c)
		if (forzar || activos(c)) pool?.play(clicId, 1f, 1f, 2, 0, 1f)
	}

	fun pagina(c: Context) {
		initPool(c)
		if (activos(c)) pool?.play(paginaId, 1f, 1f, 1, 0, 1f)
	}

	fun entrarPestana(c: Context) {
		initPool(c)
		if (activos(c)) pool?.play(entrarPestanaId, 1f, 1f, 1, 0, 1f)
	}

	fun retroceder(c: Context) {
		initPool(c)
		if (activos(c)) pool?.play(retrocederId, 1f, 1f, 1, 0, 1f)
	}

	fun soldaduraOn(c: Context) {
		if (soldadura != null) return
		if (!activos(c)) return
		try {
			val mp = MediaPlayer.create(c.applicationContext, R.raw.soldadura) ?: return
			mp.isLooping = true
			mp.setVolume(1f, 1f)
			mp.start()
			soldadura = mp
		} catch (e: Exception) {
			soldadura = null
		}
	}

	fun soldaduraOff() {
		val mp = soldadura ?: return
		try { if (mp.isPlaying) mp.stop() } catch (e: Exception) {}
		try { mp.release() } catch (e: Exception) {}
		soldadura = null
	}
}
