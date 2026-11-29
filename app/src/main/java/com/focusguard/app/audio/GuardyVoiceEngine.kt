package com.focusguard.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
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
 * Hybrid Guardy Voice Engine (v5.0 Upgraded):
 * 1. Plays bundled voice asset (`assets/voice/<clipId>.mp3/.wav/.ogg`) if present.
 * 2. Falls back seamlessly to Android TextToSpeech tuned for Guardy (preferring natural en-IN/en-US voice).
 * 3. Handles transient audio focus ducking and emits real-time [isSpeaking] + [speechPulse] for animations.
 */
class GuardyVoiceEngine(context: Context) : TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var pendingText: String? = null
    private var mediaPlayer: MediaPlayer? = null
    private var pulseJob: Job? = null
    private var focusRequest: AudioFocusRequest? = null

    @Volatile
    var isVoiceEnabled: Boolean = true

    @Volatile
    var speechRate: Float = 1.0f

    @Volatile
    var speechPitch: Float = 1.08f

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
            engine.setPitch(speechPitch)
            engine.setSpeechRate(speechRate)
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    requestTransientAudioDuck()
                    startSpeakingPulse()
                }

                override fun onDone(utteranceId: String?) {
                    abandonAudioDuck()
                    stopSpeakingPulse()
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    abandonAudioDuck()
                    stopSpeakingPulse()
                }

                override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                    _speechPulse.value = 0.92f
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
                    if (v.locale.country == "IN") score += 5
                    if (v.quality >= android.speech.tts.Voice.QUALITY_HIGH) score += 4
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

    fun speakGreeting(userName: String, examShortTitle: String) {
        val cleanName = userName.ifBlank { "Champion" }
        speak("Welcome $cleanName! Your $examShortTitle study shield is armed and ready.")
    }

    fun speakMilestone(minutesLeft: Int, examShortTitle: String) {
        val line = when {
            minutesLeft <= 1 -> "Final minute! Finish strong for your $examShortTitle goal."
            else -> "$minutesLeft minutes remaining. Keep locking in your $examShortTitle focus."
        }
        speak(line)
    }

    fun speakBlockReminder(appName: String) {
        speak("$appName is blocked right now. Stay in focus!")
    }

    private fun tryPlayAssetClip(clipId: String): Boolean {
        val candidates = listOf("voice/$clipId.mp3", "voice/$clipId.wav", "voice/$clipId.ogg")
        for (assetPath in candidates) {
            try {
                val afd = appContext.assets.openFd(assetPath)
                requestTransientAudioDuck()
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
                        abandonAudioDuck()
                        stopSpeakingPulse()
                        releaseAssetPlayer()
                    }
                    setOnErrorListener { _, _, _ ->
                        abandonAudioDuck()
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
            }
        }
        return false
    }

    private fun speakWithTts(text: String) {
        try {
            tts?.setPitch(speechPitch)
            tts?.setSpeechRate(speechRate)
            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 0.96f)
            }
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, "guardy_${System.currentTimeMillis()}")
        } catch (_: Exception) {
            stopSpeakingPulse()
        }
    }

    private fun requestTransientAudioDuck() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .build()
                focusRequest = req
                audioManager?.requestAudioFocus(req)
            }
        } catch (_: Exception) {
        }
    }

    private fun abandonAudioDuck() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
            }
        } catch (_: Exception) {
        }
    }

    private fun startSpeakingPulse() {
        scope.launch {
            _isSpeaking.value = true
            pulseJob?.cancel()
            pulseJob = scope.launch {
                var t = 0f
                while (isActive && _isSpeaking.value) {
                    t += 0.42f
                    _speechPulse.value = (0.55f + 0.45f * sin(t)).coerceIn(0.15f, 1f)
                    delay(40)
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
        abandonAudioDuck()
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
