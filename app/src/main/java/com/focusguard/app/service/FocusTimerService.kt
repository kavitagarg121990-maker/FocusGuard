package com.focusguard.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.glance.appwidget.updateAll
import com.focusguard.app.FocusGuardApp
import com.focusguard.app.MainActivity
import com.focusguard.app.R
import com.focusguard.app.audio.FocusSfx
import com.focusguard.app.ui.focus.FocusTimerMode
import com.focusguard.app.widget.FocusGuardGlanceWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Elapsed-realtime foreground timer service with WakeLock, Floating Pill overlay sync,
 * Glitch-free pause/resume, Glance widget updates, and session completion banking.
 */
class FocusTimerService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var tickerJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var floatingOverlay: FloatingTimerOverlayManager? = null

    private var mode = FocusTimerMode.TIMER
    private var elapsedSeconds = 0
    private var remainingSeconds = 25 * 60
    private var totalDurationSeconds = 25 * 60
    private var startElapsedMs = 0L
    private var targetEndElapsedMs = 0L
    private var isPaused = false
    private var activeTag = "Untagged"
    private var isUltraFocus = false
    private var isStrictLocked = false

    @Volatile
    private var floatingPillEnabled = true

    override fun onCreate() {
        super.onCreate()
        acquireWakeLock()
        createNotificationChannel()
        floatingOverlay = FloatingTimerOverlayManager(this)
        val app = application as? FocusGuardApp
        app?.let {
            serviceScope.launch {
                it.preferencesRepository.floatingOverlayEnabled.collect { enabled ->
                    floatingPillEnabled = enabled
                    if (!enabled) floatingOverlay?.hide()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_RESTORE

        when (action) {
            ACTION_START -> {
                val modeStr = intent?.getStringExtra(EXTRA_MODE) ?: FocusTimerMode.TIMER.name
                mode = runCatching { FocusTimerMode.valueOf(modeStr) }.getOrDefault(FocusTimerMode.TIMER)
                totalDurationSeconds = intent?.getIntExtra(EXTRA_DURATION_SECONDS, 25 * 60) ?: (25 * 60)
                activeTag = intent?.getStringExtra(EXTRA_TAG) ?: "Untagged"
                isUltraFocus = intent?.getBooleanExtra(EXTRA_ULTRA_FOCUS, false) ?: false
                isStrictLocked = intent?.getBooleanExtra(EXTRA_STRICT_LOCKED, false) ?: false
                remainingSeconds = totalDurationSeconds
                elapsedSeconds = 0
                isPaused = false
                val now = SystemClock.elapsedRealtime()
                startElapsedMs = now
                targetEndElapsedMs = if (mode == FocusTimerMode.STOPWATCH) 0L else now + (totalDurationSeconds * 1000L)
                startForegroundServiceWithNotification()
                startTicker()
            }
            ACTION_RESTORE -> {
                val state = FocusTimerManager.timerState.value
                if (!state.isRunning) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                mode = state.mode
                totalDurationSeconds = state.totalPhaseDurationSeconds
                remainingSeconds = state.secondsRemaining
                elapsedSeconds = state.stopwatchSeconds
                isPaused = state.isPaused
                activeTag = state.activeTag
                isUltraFocus = state.isUltraFocus
                isStrictLocked = state.isStrictLocked
                startElapsedMs = if (state.startElapsedMs > 0L) state.startElapsedMs else SystemClock.elapsedRealtime() - (elapsedSeconds * 1000L)
                targetEndElapsedMs = if (state.targetEndElapsedMs > 0L) state.targetEndElapsedMs else SystemClock.elapsedRealtime() + (remainingSeconds * 1000L)
                startForegroundServiceWithNotification()
                startTicker()
            }
            ACTION_PAUSE -> {
                if (!(isUltraFocus && isStrictLocked)) {
                    isPaused = true
                    updateNotification()
                    syncFloatingOverlay()
                }
            }
            ACTION_RESUME -> {
                isPaused = false
                val now = SystemClock.elapsedRealtime()
                if (mode == FocusTimerMode.STOPWATCH) {
                    startElapsedMs = now - (elapsedSeconds * 1000L)
                } else {
                    targetEndElapsedMs = now + (remainingSeconds * 1000L)
                }
                updateNotification()
                syncFloatingOverlay()
            }
            ACTION_ADD_FIVE_MIN -> {
                if (mode == FocusTimerMode.STOPWATCH) {
                    elapsedSeconds += 300
                    startElapsedMs -= 300_000L
                } else {
                    remainingSeconds += 300
                    totalDurationSeconds += 300
                    targetEndElapsedMs += 300_000L
                }
                updateNotification()
                syncFloatingOverlay()
            }
            ACTION_FINISH -> {
                finishSessionAndStop()
            }
        }

        return START_STICKY
    }

    private fun acquireWakeLock() {
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FocusGuard:FocusTimerWakeLock")
            wakeLock?.acquire(6 * 60 * 60 * 1000L)
        } catch (_: Exception) {
        }
    }

    private fun startForegroundServiceWithNotification() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            var tickCount = 0
            var spokenOneMinWarning = false
            val app = application as? FocusGuardApp
            while (isActive) {
                delay(500)
                if (!isPaused) {
                    val now = SystemClock.elapsedRealtime()
                    if (mode == FocusTimerMode.STOPWATCH) {
                        val newElapsed = ((now - startElapsedMs) / 1000L).toInt().coerceAtLeast(0)
                        if (newElapsed != elapsedSeconds) {
                            elapsedSeconds = newElapsed
                            FocusTimerManager.updateTick(elapsedSeconds, remainingSeconds)
                            syncFloatingOverlay()
                            tickCount++
                            if (tickCount % 2 == 0) updateNotification()
                        }
                    } else {
                        val newRemaining = ((targetEndElapsedMs - now) / 1000L).toInt().coerceAtLeast(0)
                        if (newRemaining != remainingSeconds) {
                            remainingSeconds = newRemaining
                            elapsedSeconds = (totalDurationSeconds - remainingSeconds).coerceAtLeast(0)
                            FocusTimerManager.updateTick(elapsedSeconds, remainingSeconds)
                            syncFloatingOverlay()
                            if (remainingSeconds == 60 && !spokenOneMinWarning && totalDurationSeconds >= 180) {
                                spokenOneMinWarning = true
                                app?.sfxPlayer?.play(FocusSfx.WARM_CHIME)
                                val exam = runCatching { app?.preferencesRepository?.selectedExam?.first() ?: "Study" }.getOrDefault("Study")
                                app?.voiceEngine?.speakMilestone(1, exam)
                            }
                            tickCount++
                            if (remainingSeconds <= 0) {
                                onTimerComplete()
                                break
                            }
                            if (tickCount % 2 == 0) updateNotification()
                        }
                    }
                } else {
                    syncFloatingOverlay()
                }
            }
        }
    }

    private fun syncFloatingOverlay() {
        if (!floatingPillEnabled) {
            floatingOverlay?.hide()
            return
        }
        val totalSec = if (mode == FocusTimerMode.STOPWATCH) elapsedSeconds else remainingSeconds
        val timeText = "%02d:%02d".format(totalSec / 60, totalSec % 60)
        floatingOverlay?.showOrUpdate(
            timeText = timeText,
            isPaused = isPaused,
            isUltraStrict = isUltraFocus && isStrictLocked
        )
    }

    private fun onTimerComplete() {
        floatingOverlay?.hide()
        vibrateCompletion()
        val app = application as? FocusGuardApp
        val bankedMins = (totalDurationSeconds / 60).coerceAtLeast(1)
        FocusTimerManager.markCompletedReset(this, bankedMins)
        app?.let {
            it.sfxPlayer.play(FocusSfx.CELEBRATE)
            serviceScope.launch {
                val themeId = it.preferencesRepository.activeThemeId.first()
                val now = System.currentTimeMillis()
                it.focusSessionRepository.recordCompletedSession(
                    startTimeMillis = now - (bankedMins * 60000L),
                    durationMinutes = bankedMins,
                    sessionType = mode.name,
                    isStrict = isUltraFocus && isStrictLocked,
                    themeId = themeId,
                    soundId = activeTag
                )
                it.preferencesRepository.addMinutesSaved(bankedMins)
                it.preferencesRepository.incrementTreesPlanted()
                runCatching { FocusGuardGlanceWidget().updateAll(applicationContext) }
                it.voiceEngine.speak("Session complete! Great work banking $bankedMins minutes.")
            }
        }

        showCompletionNotification()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun finishSessionAndStop() {
        tickerJob?.cancel()
        floatingOverlay?.hide()
        val bankedMinutes = if (mode == FocusTimerMode.STOPWATCH) {
            (elapsedSeconds / 60).coerceAtLeast(1)
        } else {
            ((totalDurationSeconds - remainingSeconds) / 60).coerceAtLeast(1)
        }

        val app = application as? FocusGuardApp
        app?.let {
            it.sfxPlayer.play(FocusSfx.COMPLETE)
            serviceScope.launch {
                val themeId = it.preferencesRepository.activeThemeId.first()
                val now = System.currentTimeMillis()
                it.focusSessionRepository.recordCompletedSession(
                    startTimeMillis = now - (bankedMinutes * 60000L),
                    durationMinutes = bankedMinutes,
                    sessionType = mode.name,
                    isStrict = isUltraFocus && isStrictLocked,
                    themeId = themeId,
                    soundId = activeTag
                )
                it.preferencesRepository.addMinutesSaved(bankedMinutes)
                runCatching { FocusGuardGlanceWidget().updateAll(applicationContext) }
            }
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun updateNotification() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_active_focus", true)
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val totalSec = if (mode == FocusTimerMode.STOPWATCH) elapsedSeconds else remainingSeconds
        val formattedTime = "%02d:%02d".format(totalSec / 60, totalSec % 60)
        val subtitle = if (mode == FocusTimerMode.STOPWATCH) {
            "⏱️ $formattedTime • $activeTag • Distractions Blocked"
        } else {
            "⏳ $formattedTime left • $activeTag • Distractions Blocked"
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(
                when {
                    isPaused -> "Focus Session Paused"
                    isUltraFocus -> "Ultra Focus Active"
                    else -> "FocusGuard Session Active"
                }
            )
            .setContentText(subtitle)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)

        if (!(isUltraFocus && isStrictLocked)) {
            val toggleActionIntent = Intent(this, FocusTimerService::class.java).apply {
                action = if (isPaused) ACTION_RESUME else ACTION_PAUSE
            }
            val togglePendingIntent = PendingIntent.getService(
                this, 1, toggleActionIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, if (isPaused) "▶ Resume" else "⏸ Pause", togglePendingIntent)

            val finishIntent = Intent(this, FocusTimerService::class.java).apply { action = ACTION_FINISH }
            val finishPendingIntent = PendingIntent.getService(
                this, 3, finishIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "✓ Finish", finishPendingIntent)
        }

        val addFiveIntent = Intent(this, FocusTimerService::class.java).apply { action = ACTION_ADD_FIVE_MIN }
        val addFivePendingIntent = PendingIntent.getService(
            this, 2, addFiveIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        builder.addAction(0, "+5 min", addFivePendingIntent)

        return builder.build()
    }

    private fun showCompletionNotification() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val notification = NotificationCompat.Builder(this, "focus_alerts_channel")
            .setContentTitle("Focus Session Completed!")
            .setContentText("Awesome job! Your study minutes have been banked to your goal.")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        manager?.notify(COMPLETION_NOTIFICATION_ID, notification)
    }

    private fun vibrateCompletion() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 260, 160, 260), -1)
                )
            } else {
                @Suppress("DEPRECATION")
                val v = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                @Suppress("DEPRECATION")
                v?.vibrate(longArrayOf(0, 260, 160, 260), -1)
            }
        } catch (_: Exception) {
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Active Focus Timer",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows live ongoing countdown and stopwatch timers"
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        floatingOverlay?.hide()
        tickerJob?.cancel()
        serviceScope.cancel()
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Exception) {
        }
    }

    companion object {
        const val CHANNEL_ID = "focus_timer_channel"
        const val NOTIFICATION_ID = 2001
        const val COMPLETION_NOTIFICATION_ID = 2002

        const val ACTION_START = "com.focusguard.app.action.START_TIMER"
        const val ACTION_RESTORE = "com.focusguard.app.action.RESTORE_TIMER"
        const val ACTION_PAUSE = "com.focusguard.app.action.PAUSE_TIMER"
        const val ACTION_RESUME = "com.focusguard.app.action.RESUME_TIMER"
        const val ACTION_ADD_FIVE_MIN = "com.focusguard.app.action.ADD_FIVE_MIN"
        const val ACTION_FINISH = "com.focusguard.app.action.FINISH_TIMER"

        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_DURATION_SECONDS = "extra_duration_seconds"
        const val EXTRA_TAG = "extra_tag"
        const val EXTRA_ULTRA_FOCUS = "extra_ultra_focus"
        const val EXTRA_STRICT_LOCKED = "extra_strict_locked"
    }
}
