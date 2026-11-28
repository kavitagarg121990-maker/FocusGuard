package com.focusguard.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.sin

/**
 * Hybrid Guardy Voice Engine:
 * 1. Plays bundled voice asset (`assets/voice/<clipId>.mp3` or `.wav`) if present.
 * 2. Falls back seamlessly to Android TextToSpeech tuned for Guardy (preferring natural en-IN/en-US voice).
 * 3. Emits real-time [isSpeaking] and [speechPulse] for Guardy's voice-reactive halo & lip-sync.
 */
class GuardyVoiceEngine(context: Context) : TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var pendingText: String? = null
    private var mediaPlayer: MediaPlayer? = null
    private var pulseJob: Job? = null

    @Volatile
    var isVoiceEnabled: Boolean = true

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _speechPulse = MutableStateFlow(0f)
    val speechPulse: StateFlow<Float> = _speechPulse.asStateFlow()

    init {
        try {
            tts = TextToSpeech(appContext, this)
        } catch (_: Exception) {
            isTtsReady = false
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val engine = tts ?: return
            val inLocale = Locale("en", "IN")
            val res = engine.setLanguage(inLocale)
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale.US)
            }
            selectPreferredVoice(engine)
            engine.setPitch(1.08f)
            engine.setSpeechRate(1.0f)
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    startSpeakingPulse()
                }

                override fun onDone(utteranceId: String?) {
                    stopSpeakingPulse()
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    stopSpeakingPulse()
                }

                override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                    _speechPulse.value = 0.85f
                }
            })
            isTtsReady = true
            pendingText?.let { queued ->
                pendingText = null
                speakWithTts(queued)
            }
        }
    }

    private fun selectPreferredVoice(engine: TextToSpeech) {
        try {
            val voices = engine.voices ?: return
            val best = voices
                .filter { it.locale.language == "en" }
                .sortedByDescending { v ->
                    var score = 0
                    if (v.locale.country == "IN") score += 4
                    if (v.quality >= android.speech.tts.Voice.QUALITY_HIGH) score += 3
                    if (!v.isNetworkConnectionRequired) score += 2
                    if (v.name.contains("female", true) || v.name.contains("sfg", true) || v.name.contains("ena", true)) score += 1
                    score
                }
                .firstOrNull()
            if (best != null) {
                engine.voice = best
            }
        } catch (_: Exception) {
        }
    }

    /**
     * Speaks a line with optional bundled clip lookup (`assets/voice/<clipId>.wav` or `.mp3`),
     * falling back to Android TTS when no clip is bundled or for dynamic names/exams.
     */
    fun speak(text: String, clipId: String? = null) {
        stop()
        if (!isVoiceEnabled || text.isBlank()) return

        if (clipId != null && tryPlayAssetClip(clipId)) {
            return
        }

        if (isTtsReady) {
            speakWithTts(text)
        } else {
            pendingText = text
        }
    }

    private fun tryPlayAssetClip(clipId: String): Boolean {
        val candidates = listOf("voice/$clipId.mp3", "voice/$clipId.wav", "voice/$clipId.ogg")
        for (assetPath in candidates) {
            try {
                val afd = appContext.assets.openFd(assetPath)
                val player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    afd.close()
                    setOnCompletionListener {
                        stopSpeakingPulse()
                        releaseAssetPlayer()
                    }
                    setOnErrorListener { _, _, _ ->
                        stopSpeakingPulse()
                        releaseAssetPlayer()
                        false
                    }
                    prepare()
                    start()
                }
                mediaPlayer = player
                startSpeakingPulse()
                return true
            } catch (_: Exception) {
                // Asset clip not present; fall back to TTS
            }
        }
        return false
    }

    private fun speakWithTts(text: String) {
        try {
            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 0.95f)
            }
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, "guardy_${System.currentTimeMillis()}")
        } catch (_: Exception) {
            stopSpeakingPulse()
        }
    }

    private fun startSpeakingPulse() {
        scope.launch {
            _isSpeaking.value = true
            pulseJob?.cancel()
            pulseJob = scope.launch {
                var t = 0f
                while (isActive && _isSpeaking.value) {
                    t += 0.35f
                    _speechPulse.value = (0.5f + 0.5f * sin(t)).coerceIn(0.15f, 1f)
                    delay(45)
                }
            }
        }
    }

    private fun stopSpeakingPulse() {
        scope.launch {
            _isSpeaking.value = false
            pulseJob?.cancel()
            _speechPulse.value = 0f
        }
    }

    private fun releaseAssetPlayer() {
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
    }

    fun stop() {
        pendingText = null
        releaseAssetPlayer()
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        stopSpeakingPulse()
    }

    fun shutdown() {
        stop()
        try {
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }
}
