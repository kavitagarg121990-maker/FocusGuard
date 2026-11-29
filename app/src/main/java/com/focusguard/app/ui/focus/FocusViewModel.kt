package com.focusguard.app.ui.focus

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.focusguard.app.FocusGuardApp
import com.focusguard.app.audio.FocusSfx
import com.focusguard.app.audio.HapticFeedbackHelper
import com.focusguard.app.data.local.entity.BlockScheduleEntity
import com.focusguard.app.data.model.ExamCatalog
import com.focusguard.app.data.model.ExamProfile
import com.focusguard.app.data.model.FocusGuardJsonConfig
import com.focusguard.app.data.model.FocusSoundType
import com.focusguard.app.data.model.FocusTheme
import com.focusguard.app.data.model.InstalledAppInfo
import com.focusguard.app.data.repository.SpecialAppMode
import com.focusguard.app.service.AudioFocusPlayer
import com.focusguard.app.service.FocusTimerManager
import com.focusguard.app.service.GuardPermissionsStatus
import com.focusguard.app.service.PermissionHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class FocusTimerMode {
    TIMER,
    STOPWATCH,
    POMODORO
}

enum class PomodoroPhase {
    WORK,
    SHORT_BREAK,
    LONG_BREAK
}

data class ScreenTimeSegment(
    val label: String,
    val fraction: Float,
    val colorHex: Long
)

data class FocusUiState(
    val userName: String = "Aryan",
    val timerMode: FocusTimerMode = FocusTimerMode.TIMER,
    val pomodoroPhase: PomodoroPhase = PomodoroPhase.WORK,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val secondsRemaining: Int = 25 * 60,
    val totalPhaseDurationSeconds: Int = 25 * 60,
    val stopwatchSecondsElapsed: Int = 0,
    val workDurationMinutes: Int = 25,
    val breakDurationMinutes: Int = 5,
    val breakCount: Int = 1,
    val currentStreakDays: Int = 1,
    val treesPlanted: Int = 0,
    val remainingPauses: Int = 5,
    val blockedAppsCount: Int = 0,
    val isAccessibilityEnabled: Boolean = true,
    val hasUsagePermission: Boolean = true,
    val permissions: GuardPermissionsStatus = GuardPermissionsStatus(),
    val todayFocusMinutes: Int = 0,
    val goalMinutes: Int = 240,
    val todayScreenTimeMinutes: Int = 0,
    val screenTimeSegments: List<ScreenTimeSegment> = emptyList(),
    val upcomingSchedule: BlockScheduleEntity? = null,
    val activeGroupName: String? = null,
    val livePresenceLabel: String = "3.8k+ focusing",
    val activeTag: String = "Untagged",
    val isUltraFocus: Boolean = false,
    val ultraStrictMode: Boolean = true,
    val ultraYtStudyMode: Boolean = true,
    val ultraUninstallProtection: Boolean = false,
    val ultraBlockNotifications: Boolean = true,
    val ultraBlockHomeScreen: Boolean = false,
    val youTubeMode: SpecialAppMode = SpecialAppMode.STUDY_MODE,
    val browserMode: SpecialAppMode = SpecialAppMode.STUDY_MODE,
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val isLoadingApps: Boolean = false,
    val isPreparingExam: Boolean = true,
    val selectedExam: String = "NEET",
    val examProfile: ExamProfile = ExamCatalog.resolve("NEET", true),
    val examTargetDateMs: Long = 0L,
    val remoteConfig: FocusGuardJsonConfig = FocusGuardJsonConfig(),
    val lastCompletedMinutesForJournal: Int? = null,
    val selectedSound: FocusSoundType = FocusSoundType.NONE,
    val selectedTheme: FocusTheme = FocusTheme.EMERALD_CALM,
    val isPremium: Boolean = true,
    val completedSessionsCount: Int = 0
) {
    val todayFocusFormatted: String
        get() {
            val h = todayFocusMinutes / 60
            val m = todayFocusMinutes % 60
            return if (h > 0) "${h}h ${m}m" else "${m}m"
        }

    val goalFormatted: String
        get() {
            val h = goalMinutes / 60
            val m = goalMinutes % 60
            return if (m == 0) "${h}h" else "${h}h ${m}m"
        }

    val todayScreenTimeFormatted: String
        get() {
            val h = todayScreenTimeMinutes / 60
            val m = todayScreenTimeMinutes % 60
            return if (h > 0) "${h}h ${m}m" else "${m}m"
        }

    val goalProgressFraction: Float
        get() = if (goalMinutes > 0) (todayFocusMinutes.toFloat() / goalMinutes.toFloat()).coerceIn(0f, 1f) else 0f
}

class FocusViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as FocusGuardApp
    private val sessionRepo = app.focusSessionRepository
    private val prefsRepo = app.preferencesRepository
    private val blockingRepo = app.appBlockingRepository
    private val usageRepo = app.usageStatsRepository
    private val presenceRepo = app.studyPresenceRepository
    private val remoteConfigRepo = app.remoteConfigRepository
    private val audioPlayer = AudioFocusPlayer()

    private val _uiState = MutableStateFlow(FocusUiState())
    val uiState: StateFlow<FocusUiState> = _uiState.asStateFlow()

    val isVoiceSpeaking = app.voiceEngine.isSpeaking
    val speechPulse = app.voiceEngine.speechPulse

    init {
        loadData()
        observeTimerManager()
        refreshLivePresence()
    }

    private fun observeTimerManager() {
        viewModelScope.launch {
            FocusTimerManager.timerState.collect { timer ->
                _uiState.update {
                    it.copy(
                        isRunning = timer.isRunning,
                        isPaused = timer.isPaused,
                        timerMode = timer.mode,
                        stopwatchSecondsElapsed = timer.stopwatchSeconds,
                        secondsRemaining = timer.secondsRemaining,
                        totalPhaseDurationSeconds = timer.totalPhaseDurationSeconds,
                        remainingPauses = timer.remainingPauses,
                        activeTag = timer.activeTag,
                        isUltraFocus = timer.isUltraFocus
                    )
                }
            }
        }
    }

    fun loadData() {
        checkPermissions()
        refreshScreenTime()

        viewModelScope.launch {
            prefsRepo.userName.collect { name -> _uiState.update { it.copy(userName = name) } }
        }
        viewModelScope.launch {
            prefsRepo.isPreparingExam.collect { prep ->
                _uiState.update {
                    it.copy(
                        isPreparingExam = prep,
                        examProfile = ExamCatalog.resolve(it.selectedExam, prep)
                    )
                }
            }
        }
        viewModelScope.launch {
            prefsRepo.selectedExam.collect { exam ->
                _uiState.update {
                    it.copy(
                        selectedExam = exam,
                        examProfile = ExamCatalog.resolve(exam, it.isPreparingExam)
                    )
                }
            }
        }
        viewModelScope.launch {
            prefsRepo.currentStreakDays.collect { streak -> _uiState.update { it.copy(currentStreakDays = streak) } }
        }
        viewModelScope.launch {
            prefsRepo.totalTreesPlanted.collect { trees -> _uiState.update { it.copy(treesPlanted = trees) } }
        }
        viewModelScope.launch {
            prefsRepo.dailyGoalMinutes.collect { goal ->
                _uiState.update { it.copy(goalMinutes = goal) }
                FocusTimerManager.setDailyGoal(goal)
            }
        }
        viewModelScope.launch {
            prefsRepo.totalMinutesSaved.collect { saved ->
                _uiState.update { it.copy(todayFocusMinutes = saved) }
                FocusTimerManager.setBankedMinutes(saved)
            }
        }
        viewModelScope.launch {
            prefsRepo.activeSessionTag.collect { tag ->
                _uiState.update { it.copy(activeTag = tag) }
                FocusTimerManager.setActiveTag(tag)
            }
        }
        viewModelScope.launch {
            prefsRepo.ultraFocusEnabled.collect { ultra ->
                _uiState.update { it.copy(isUltraFocus = ultra) }
                FocusTimerManager.setUltraFocus(ultra)
            }
        }
        viewModelScope.launch {
            prefsRepo.isUltraFocusStrict.collect { strict ->
                _uiState.update { it.copy(ultraStrictMode = strict) }
                FocusTimerManager.setStrictLocked(strict)
            }
        }
        viewModelScope.launch {
            prefsRepo.isUltraFocusYtStudy.collect { v -> _uiState.update { it.copy(ultraYtStudyMode = v) } }
        }
        viewModelScope.launch {
            prefsRepo.isUltraFocusUninstallProtection.collect { v -> _uiState.update { it.copy(ultraUninstallProtection = v) } }
        }
        viewModelScope.launch {
            prefsRepo.isUltraFocusBlockNotifications.collect { v -> _uiState.update { it.copy(ultraBlockNotifications = v) } }
        }
        viewModelScope.launch {
            prefsRepo.isUltraFocusBlockHomeScreen.collect { v -> _uiState.update { it.copy(ultraBlockHomeScreen = v) } }
        }
        viewModelScope.launch {
            prefsRepo.youTubeMode.collect { mode -> _uiState.update { it.copy(youTubeMode = mode) } }
        }
        viewModelScope.launch {
            prefsRepo.browserMode.collect { mode -> _uiState.update { it.copy(browserMode = mode) } }
        }
        viewModelScope.launch {
            prefsRepo.joinedGroupIds.collect { ids ->
                val label = if (ids.isEmpty()) null else ids.first().replace("_", " ").replaceFirstChar { it.uppercase() }
                _uiState.update { it.copy(activeGroupName = label) }
            }
        }
        viewModelScope.launch {
            sessionRepo.completedCount.collect { count -> _uiState.update { it.copy(completedSessionsCount = count) } }
        }
        viewModelScope.launch {
            blockingRepo.allRules.collect { rules ->
                val count = rules.count { it.isBlocked || it.dailyLimitMinutes != null }
                _uiState.update { it.copy(blockedAppsCount = count) }
            }
        }
        viewModelScope.launch {
            blockingRepo.blockSchedules.collect { schedules ->
                val next = schedules.firstOrNull { it.isEnabled } ?: schedules.firstOrNull()
                _uiState.update { it.copy(upcomingSchedule = next) }
            }
        }
        viewModelScope.launch {
            prefsRepo.examTargetDateMs.collect { ms ->
                _uiState.update { it.copy(examTargetDateMs = ms) }
            }
        }
        viewModelScope.launch {
            remoteConfigRepo.config.collect { cfg ->
                _uiState.update { it.copy(remoteConfig = cfg) }
            }
        }
    }

    fun checkPermissions() {
        val status = PermissionHelper.checkAll(app)
        _uiState.update {
            it.copy(
                permissions = status,
                isAccessibilityEnabled = status.isAccessibilityEnabled,
                hasUsagePermission = status.hasUsageAccess
            )
        }
    }

    fun refreshLivePresence() {
        viewModelScope.launch {
            val endpoint = prefsRepo.cloudPresenceEndpoint.first()
            val examId = prefsRepo.selectedExam.first()
            val info = presenceRepo.fetchLivePresence(examId, endpoint)
            _uiState.update { it.copy(livePresenceLabel = info.formattedCount) }
        }
    }

    fun refreshAppsForPicker() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingApps = true) }
            val apps = blockingRepo.getInstalledApps(showSystemApps = false)
            _uiState.update { it.copy(installedApps = apps, isLoadingApps = false) }
        }
    }

    fun toggleAppBlockedFromPicker(appInfo: InstalledAppInfo, blocked: Boolean) {
        app.sfxPlayer.play(FocusSfx.POP)
        viewModelScope.launch {
            blockingRepo.setAppBlocked(appInfo.packageName, appInfo.appName, blocked)
            refreshAppsForPicker()
        }
    }

    fun setYouTubeMode(mode: SpecialAppMode) {
        app.sfxPlayer.play(FocusSfx.POP)
        viewModelScope.launch {
            prefsRepo.setYouTubeMode(mode)
            if (mode == SpecialAppMode.BLOCK) {
                blockingRepo.setAppBlocked("com.google.android.youtube", "YouTube", true)
            } else {
                blockingRepo.setAppBlocked("com.google.android.youtube", "YouTube", false)
            }
        }
    }

    fun setBrowserMode(mode: SpecialAppMode) {
        app.sfxPlayer.play(FocusSfx.POP)
        viewModelScope.launch { prefsRepo.setBrowserMode(mode) }
    }

    fun updateUltraFocusToggle(
        strictMode: Boolean? = null,
        ytStudyMode: Boolean? = null,
        uninstallProtection: Boolean? = null,
        blockNotifications: Boolean? = null,
        blockHomeScreen: Boolean? = null
    ) {
        app.sfxPlayer.play(FocusSfx.POP)
        viewModelScope.launch {
            prefsRepo.setUltraFocusSettings(
                strictMode = strictMode,
                ytStudyMode = ytStudyMode,
                uninstallProtection = uninstallProtection,
                blockNotifications = blockNotifications,
                blockHomeScreen = blockHomeScreen
            )
        }
    }

    fun cycleExamPreview() {
        app.sfxPlayer.play(FocusSfx.POP)
        val exams = ExamCatalog.allExams
        val currentIdx = exams.indexOfFirst { it.id == _uiState.value.examProfile.id }
        val nextExam = exams[(currentIdx + 1) % exams.size]
        viewModelScope.launch {
            prefsRepo.setOnboardingQuizProfile(
                name = _uiState.value.userName,
                isPreparingExam = true,
                selectedExam = nextExam.displayName,
                studyFrequency = "Daily",
                scrollHabit = "Shorts and reels",
                dailyGoalMinutes = _uiState.value.goalMinutes
            )
        }
    }

    fun refreshScreenTime() {
        viewModelScope.launch {
            try {
                if (!PermissionHelper.hasUsageStatsPermission(app)) {
                    _uiState.update {
                        it.copy(
                            hasUsagePermission = false,
                            todayScreenTimeMinutes = 0,
                            screenTimeSegments = emptyList()
                        )
                    }
                    return@launch
                }
                val totalMins = (usageRepo.getTodayTotalScreenTimeMillis() / 60000L).toInt()
                val apps = usageRepo.getTodayAppUsageList().take(4)
                val colors = listOf(0xFF6AE03B, 0xFFFF9800, 0xFF42A5F5, 0xFFE5484D)
                val segments = if (totalMins > 0 && apps.isNotEmpty()) {
                    apps.mapIndexed { idx, appInfo ->
                        val frac = (appInfo.totalMinutes.toFloat() / totalMins.toFloat()).coerceIn(0.05f, 0.7f)
                        ScreenTimeSegment(
                            label = appInfo.appName,
                            fraction = frac,
                            colorHex = colors[idx % colors.size]
                        )
                    }
                } else {
                    emptyList()
                }
                _uiState.update {
                    it.copy(
                        hasUsagePermission = true,
                        todayScreenTimeMinutes = totalMins,
                        screenTimeSegments = segments
                    )
                }
            } catch (_: Exception) {
            }
        }
    }

    fun startSession() {
        val state = _uiState.value
        val durationSec = if (state.timerMode == FocusTimerMode.STOPWATCH) 0 else state.workDurationMinutes * 60
        app.sfxPlayer.play(FocusSfx.START)
        viewModelScope.launch {
            if (state.isUltraFocus && state.ultraStrictMode) {
                prefsRepo.setStrictMode(true)
            }
            val endpoint = prefsRepo.cloudPresenceEndpoint.first()
            presenceRepo.sendHeartbeat(endpoint, state.examProfile.id)
        }
        FocusTimerManager.start(
            context = getApplication(),
            mode = state.timerMode,
            durationSeconds = durationSec,
            tag = state.activeTag,
            ultraFocus = state.isUltraFocus,
            strictLocked = state.isUltraFocus && state.ultraStrictMode
        )
        if (state.selectedSound != FocusSoundType.NONE) {
            audioPlayer.play(state.selectedSound)
        }
    }

    fun togglePause() {
        FocusTimerManager.togglePause(getApplication())
    }

    fun addFiveMinutes() {
        FocusTimerManager.addFiveMinutes(getApplication())
    }

    fun finishAndBankTime() {
        audioPlayer.stop()
        val bankedMinutes = FocusTimerManager.finishAndBank(getApplication())
        HapticFeedbackHelper.milestone(app)
        viewModelScope.launch {
            prefsRepo.incrementTreesPlanted()
            prefsRepo.addMinutesSaved(bankedMinutes)
            prefsRepo.setStrictMode(false)
            _uiState.update { it.copy(lastCompletedMinutesForJournal = bankedMinutes) }
        }
    }

    fun dismissJournalPrompt() {
        _uiState.update { it.copy(lastCompletedMinutesForJournal = null) }
    }

    fun saveSessionJournalNote(note: String) {
        val mins = _uiState.value.lastCompletedMinutesForJournal ?: 1
        val tag = _uiState.value.activeTag
        viewModelScope.launch {
            prefsRepo.appendSessionNote(tag, mins, note)
            _uiState.update { it.copy(lastCompletedMinutesForJournal = null) }
        }
    }

    fun setExamTargetDaysFromNow(days: Int) {
        app.sfxPlayer.play(FocusSfx.POP)
        HapticFeedbackHelper.tap(app)
        val ms = System.currentTimeMillis() + days * 86_400_000L
        viewModelScope.launch { prefsRepo.setExamTargetDateMs(ms) }
    }

    fun speakEncouragement(line: String) {
        viewModelScope.launch {
            val enabled = prefsRepo.voiceEnabled.first()
            app.voiceEngine.isVoiceEnabled = enabled
            if (enabled) app.voiceEngine.speak(line)
        }
    }

    fun updateDailyGoal(hours: Int, minutes: Int) {
        val totalMinutes = (hours * 60 + minutes).coerceAtLeast(15)
        viewModelScope.launch {
            prefsRepo.setDailyGoalMinutes(totalMinutes)
            _uiState.update { it.copy(goalMinutes = totalMinutes) }
            FocusTimerManager.setDailyGoal(totalMinutes)
        }
    }

    fun setTimerModeAndDuration(mode: FocusTimerMode, durationMinutes: Int) {
        app.sfxPlayer.play(FocusSfx.POP)
        FocusTimerManager.setMode(mode, durationMinutes)
        _uiState.update {
            it.copy(
                timerMode = mode,
                workDurationMinutes = durationMinutes,
                secondsRemaining = durationMinutes * 60,
                totalPhaseDurationSeconds = durationMinutes * 60
            )
        }
    }

    fun setBreakConfig(breaks: Int, minutes: Int) {
        app.sfxPlayer.play(FocusSfx.POP)
        _uiState.update { it.copy(breakCount = breaks, breakDurationMinutes = minutes) }
        viewModelScope.launch {
            prefsRepo.setPomodoroBreakMinutes(minutes)
        }
    }

    fun setSessionTag(tag: String) {
        FocusTimerManager.setActiveTag(tag)
        _uiState.update { it.copy(activeTag = tag) }
        viewModelScope.launch { prefsRepo.setActiveSessionTag(tag) }
    }

    fun toggleUltraFocus() {
        app.sfxPlayer.play(FocusSfx.POP)
        val next = !_uiState.value.isUltraFocus
        FocusTimerManager.setUltraFocus(next)
        _uiState.update { it.copy(isUltraFocus = next) }
        viewModelScope.launch { prefsRepo.setUltraFocusEnabled(next) }
    }

    fun setUltraFocusEnabled(enabled: Boolean) {
        FocusTimerManager.setUltraFocus(enabled)
        _uiState.update { it.copy(isUltraFocus = enabled) }
        viewModelScope.launch { prefsRepo.setUltraFocusEnabled(enabled) }
    }

    fun selectSound(sound: FocusSoundType) {
        _uiState.update { it.copy(selectedSound = sound) }
        if (_uiState.value.isRunning) {
            audioPlayer.play(sound)
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioPlayer.stop()
    }
}
