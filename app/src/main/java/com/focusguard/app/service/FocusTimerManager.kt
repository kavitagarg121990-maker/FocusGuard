package com.focusguard.app.service

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import com.focusguard.app.FocusGuardApp
import com.focusguard.app.data.repository.PersistedFocusSession
import com.focusguard.app.ui.focus.FocusTimerMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FocusTimerState(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val mode: FocusTimerMode = FocusTimerMode.TIMER,
    val stopwatchSeconds: Int = 0,
    val secondsRemaining: Int = 25 * 60,
    val totalPhaseDurationSeconds: Int = 25 * 60,
    val remainingPauses: Int = 5,
    val focusMinutesBankedToday: Int = 0,
    val dailyGoalMinutes: Int = 240,
    val activeTag: String = "Untagged",
    val isUltraFocus: Boolean = false,
    val isStrictLocked: Boolean = false,
    val startElapsedMs: Long = 0L,
    val targetEndElapsedMs: Long = 0L
) {
    val formattedTime: String
        get() {
            val totalSec = if (mode == FocusTimerMode.STOPWATCH) stopwatchSeconds else secondsRemaining
            val mins = totalSec / 60
            val secs = totalSec % 60
            return "%02d:%02d".format(mins, secs)
        }

    val progressFraction: Float
        get() {
            return if (mode == FocusTimerMode.STOPWATCH) {
                (stopwatchSeconds % 60) / 60f
            } else {
                if (totalPhaseDurationSeconds > 0) {
                    ((totalPhaseDurationSeconds - secondsRemaining).toFloat() / totalPhaseDurationSeconds.toFloat())
                        .coerceIn(0f, 1f)
                } else 0f
            }
        }
}

object FocusTimerManager {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val _timerState = MutableStateFlow(FocusTimerState())
    val timerState: StateFlow<FocusTimerState> = _timerState.asStateFlow()

    fun start(
        context: Context,
        mode: FocusTimerMode = _timerState.value.mode,
        durationSeconds: Int = _timerState.value.totalPhaseDurationSeconds,
        tag: String = _timerState.value.activeTag,
        ultraFocus: Boolean = _timerState.value.isUltraFocus,
        strictLocked: Boolean = _timerState.value.isStrictLocked
    ) {
        val safeDuration = if (mode == FocusTimerMode.STOPWATCH) 0 else durationSeconds.coerceAtLeast(60)
        val nowElapsed = SystemClock.elapsedRealtime()
        val targetEnd = if (mode == FocusTimerMode.STOPWATCH) 0L else nowElapsed + (safeDuration * 1000L)

        _timerState.update {
            it.copy(
                isRunning = true,
                isPaused = false,
                mode = mode,
                totalPhaseDurationSeconds = safeDuration,
                secondsRemaining = safeDuration,
                stopwatchSeconds = 0,
                activeTag = tag,
                isUltraFocus = ultraFocus,
                isStrictLocked = strictLocked,
                startElapsedMs = nowElapsed,
                targetEndElapsedMs = targetEnd
            )
        }
        persistCurrentState(context)

        val intent = Intent(context, FocusTimerService::class.java).apply {
            action = FocusTimerService.ACTION_START
            putExtra(FocusTimerService.EXTRA_MODE, mode.name)
            putExtra(FocusTimerService.EXTRA_DURATION_SECONDS, safeDuration)
            putExtra(FocusTimerService.EXTRA_TAG, tag)
            putExtra(FocusTimerService.EXTRA_ULTRA_FOCUS, ultraFocus)
            putExtra(FocusTimerService.EXTRA_STRICT_LOCKED, strictLocked)
        }
        startTimerServiceSafely(context, intent, foreground = true)
    }

    fun pause(context: Context) {
        val cur = _timerState.value
        if (!cur.isRunning || cur.isPaused) return
        if (cur.isUltraFocus && cur.isStrictLocked) return

        _timerState.update {
            it.copy(
                isPaused = true,
                remainingPauses = (it.remainingPauses - 1).coerceAtLeast(0)
            )
        }
        persistCurrentState(context)
        val intent = Intent(context, FocusTimerService::class.java).apply {
            action = FocusTimerService.ACTION_PAUSE
        }
        startTimerServiceSafely(context, intent, foreground = false)
    }

    fun resume(context: Context) {
        val cur = _timerState.value
        if (!cur.isRunning || !cur.isPaused) return
        val nowElapsed = SystemClock.elapsedRealtime()
        val newTarget = if (cur.mode == FocusTimerMode.STOPWATCH) 0L else nowElapsed + (cur.secondsRemaining * 1000L)
        val newStart = if (cur.mode == FocusTimerMode.STOPWATCH) nowElapsed - (cur.stopwatchSeconds * 1000L) else nowElapsed

        _timerState.update {
            it.copy(
                isPaused = false,
                startElapsedMs = newStart,
                targetEndElapsedMs = newTarget
            )
        }
        persistCurrentState(context)
        val intent = Intent(context, FocusTimerService::class.java).apply {
            action = FocusTimerService.ACTION_RESUME
        }
        startTimerServiceSafely(context, intent, foreground = false)
    }

    fun togglePause(context: Context) {
        val cur = _timerState.value
        if (cur.isPaused) {
            resume(context)
        } else if (cur.isRunning) {
            pause(context)
        } else {
            start(context)
        }
    }

    fun addFiveMinutes(context: Context) {
        _timerState.update {
            if (it.mode == FocusTimerMode.STOPWATCH) {
                it.copy(
                    stopwatchSeconds = it.stopwatchSeconds + 300,
                    startElapsedMs = it.startElapsedMs - 300_000L
                )
            } else {
                it.copy(
                    secondsRemaining = it.secondsRemaining + 300,
                    totalPhaseDurationSeconds = it.totalPhaseDurationSeconds + 300,
                    targetEndElapsedMs = it.targetEndElapsedMs + 300_000L
                )
            }
        }
        persistCurrentState(context)
        val intent = Intent(context, FocusTimerService::class.java).apply {
            action = FocusTimerService.ACTION_ADD_FIVE_MIN
        }
        startTimerServiceSafely(context, intent, foreground = false)
    }

    fun finishAndBank(context: Context): Int {
        val current = _timerState.value
        val bankedMinutes = if (current.mode == FocusTimerMode.STOPWATCH) {
            (current.stopwatchSeconds / 60).coerceAtLeast(1)
        } else {
            ((current.totalPhaseDurationSeconds - current.secondsRemaining) / 60).coerceAtLeast(1)
        }

        _timerState.update {
            it.copy(
                isRunning = false,
                isPaused = false,
                stopwatchSeconds = 0,
                secondsRemaining = it.totalPhaseDurationSeconds,
                remainingPauses = 5,
                focusMinutesBankedToday = it.focusMinutesBankedToday + bankedMinutes,
                startElapsedMs = 0L,
                targetEndElapsedMs = 0L
            )
        }
        persistCurrentState(context)

        val intent = Intent(context, FocusTimerService::class.java).apply {
            action = FocusTimerService.ACTION_FINISH
        }
        startTimerServiceSafely(context, intent, foreground = false)
        return bankedMinutes
    }

    fun markCompletedReset(context: Context, bankedMinutes: Int) {
        _timerState.update {
            it.copy(
                isRunning = false,
                isPaused = false,
                stopwatchSeconds = 0,
                secondsRemaining = it.totalPhaseDurationSeconds,
                remainingPauses = 5,
                focusMinutesBankedToday = it.focusMinutesBankedToday + bankedMinutes,
                startElapsedMs = 0L,
                targetEndElapsedMs = 0L
            )
        }
        persistCurrentState(context)
    }

    fun restoreIfNeeded(context: Context) {
        if (_timerState.value.isRunning) return
        val app = context.applicationContext as? FocusGuardApp ?: return
        scope.launch {
            val saved = app.preferencesRepository.persistedFocusSession.first()
            if (!saved.isRunning) return@launch
            val mode = runCatching { FocusTimerMode.valueOf(saved.modeName) }.getOrDefault(FocusTimerMode.TIMER)
            val nowElapsed = SystemClock.elapsedRealtime()
            val remaining = if (saved.isPaused) {
                saved.pausedRemainingSec
            } else if (mode != FocusTimerMode.STOPWATCH && saved.targetEndElapsedMs > 0L) {
                ((saved.targetEndElapsedMs - nowElapsed) / 1000L).toInt().coerceAtLeast(0)
            } else {
                saved.pausedRemainingSec
            }
            val elapsed = if (saved.isPaused) {
                saved.pausedElapsedSec
            } else if (mode == FocusTimerMode.STOPWATCH && saved.startElapsedMs > 0L) {
                ((nowElapsed - saved.startElapsedMs) / 1000L).toInt().coerceAtLeast(0)
            } else {
                saved.pausedElapsedSec
            }

            if (mode != FocusTimerMode.STOPWATCH && remaining <= 0) {
                // Expired while process was dead — clear cleanly
                app.preferencesRepository.savePersistedSession(PersistedFocusSession(isRunning = false))
                return@launch
            }

            _timerState.update {
                it.copy(
                    isRunning = true,
                    isPaused = saved.isPaused,
                    mode = mode,
                    totalPhaseDurationSeconds = saved.totalDurationSec,
                    secondsRemaining = remaining,
                    stopwatchSeconds = elapsed,
                    activeTag = saved.tag,
                    isUltraFocus = saved.isUltraFocus,
                    startElapsedMs = saved.startElapsedMs,
                    targetEndElapsedMs = saved.targetEndElapsedMs
                )
            }
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = FocusTimerService.ACTION_RESTORE
            }
            startTimerServiceSafely(context, intent, foreground = true)
        }
    }

    fun setMode(mode: FocusTimerMode, durationMinutes: Int) {
        val durationSec = durationMinutes * 60
        _timerState.update {
            it.copy(
                mode = mode,
                totalPhaseDurationSeconds = durationSec,
                secondsRemaining = durationSec,
                stopwatchSeconds = 0
            )
        }
    }

    fun setActiveTag(tag: String) {
        _timerState.update { it.copy(activeTag = tag) }
    }

    fun setUltraFocus(enabled: Boolean) {
        _timerState.update { it.copy(isUltraFocus = enabled) }
    }

    fun setStrictLocked(locked: Boolean) {
        _timerState.update { it.copy(isStrictLocked = locked) }
    }

    fun setDailyGoal(minutes: Int) {
        _timerState.update { it.copy(dailyGoalMinutes = minutes) }
    }

    fun setBankedMinutes(minutes: Int) {
        _timerState.update { it.copy(focusMinutesBankedToday = minutes) }
    }

    fun updateTick(elapsed: Int, remaining: Int) {
        _timerState.update {
            it.copy(
                stopwatchSeconds = elapsed,
                secondsRemaining = remaining
            )
        }
    }

    private fun persistCurrentState(context: Context) {
        val app = context.applicationContext as? FocusGuardApp ?: return
        val cur = _timerState.value
        scope.launch {
            app.preferencesRepository.savePersistedSession(
                PersistedFocusSession(
                    isRunning = cur.isRunning,
                    isPaused = cur.isPaused,
                    modeName = cur.mode.name,
                    targetEndElapsedMs = cur.targetEndElapsedMs,
                    startElapsedMs = cur.startElapsedMs,
                    totalDurationSec = cur.totalPhaseDurationSeconds,
                    pausedRemainingSec = cur.secondsRemaining,
                    pausedElapsedSec = cur.stopwatchSeconds,
                    tag = cur.activeTag,
                    isUltraFocus = cur.isUltraFocus
                )
            )
        }
    }

    private fun startTimerServiceSafely(context: Context, intent: Intent, foreground: Boolean) {
        try {
            if (foreground && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        } catch (_: Exception) {
            runCatching { context.startService(intent) }
        }
    }
}
