package com.focusguard.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.focusguard.app.R

enum class FocusSfx(val resId: Int) {
    POP(R.raw.sfx_pop),
    WHOOSH(R.raw.sfx_whoosh),
    PADLOCK(R.raw.sfx_padlock),
    ALERT(R.raw.sfx_alert),
    START(R.raw.sfx_start),
    COMPLETE(R.raw.sfx_complete),
    TICK(R.raw.sfx_tick),
    WARM_CHIME(R.raw.sfx_chime_warm),
    UNLOCK(R.raw.sfx_unlock),
    CELEBRATE(R.raw.sfx_celebrate)
}

/**
 * Low-latency SoundPool UI sound effects player for onboarding morphs,
 * selection pops, padlocks, block alerts, ticks, chimes, and celebration fanfares.
 */
class FocusSfxPlayer(context: Context) {

    private val appContext = context.applicationContext
    private val loadedIds = mutableMapOf<FocusSfx, Int>()

    @Volatile
    var isEnabled: Boolean = true

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    init {
        FocusSfx.entries.forEach { sfx ->
            loadedIds[sfx] = soundPool.load(appContext, sfx.resId, 1)
        }
    }

    fun play(sfx: FocusSfx, volume: Float = 0.72f) {
        if (!isEnabled) return
        val id = loadedIds[sfx] ?: return
        try {
            soundPool.play(id, volume, volume, 1, 0, 1.0f)
        } catch (_: Exception) {
        }
    }

    fun release() {
        try {
            soundPool.release()
        } catch (_: Exception) {
        }
    }
}
