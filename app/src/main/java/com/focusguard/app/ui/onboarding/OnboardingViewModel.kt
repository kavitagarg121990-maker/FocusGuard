package com.focusguard.app.ui.onboarding

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.focusguard.app.FocusGuardApp
import com.focusguard.app.audio.FocusSfx
import com.focusguard.app.audio.HapticFeedbackHelper
import com.focusguard.app.data.local.entity.BlockScheduleEntity
import com.focusguard.app.data.model.ExamCatalog
import com.focusguard.app.data.model.ExamProfile
import com.focusguard.app.service.GuardPermissionsStatus
import com.focusguard.app.service.PermissionHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ScheduleSlot(
    val title: String,
    val subtitle: String,
    val startHour: Int,
    val endHour: Int,
    val emoji: String
) {
    MORNING("Morning Study", "6 AM - 8 AM", 6, 8, "🌅"),
    AFTERNOON("Afternoon Study", "2 PM - 4 PM", 14, 16, "☀️"),
    EVENING("Evening Study", "6 PM - 8 PM", 18, 20, "🌇"),
    NIGHT("Night Study", "8 PM - 10 PM", 20, 22, "🌙")
}

data class OnboardingUiState(
    val step: Int = 0,
    val subStep: Int = 0,
    val voiceEnabled: Boolean = true,
    val heardFrom: String = "",
    val isPreparingExam: Boolean? = null,
    val selectedExam: String = "",
    val examSearchQuery: String = "",
    val studyFrequency: String = "",
    val biggestDistraction: String = "",
    val selectedProblems: Set<String> = emptySet(),
    val screenTimeHours: Int = 6,
    val screenTimeLabel: String = "",
    val remembersWatched: String = "",
    val dailyGoalHours: Int = 6,
    val selectedScheduleSlot: ScheduleSlot? = null,
    val userName: String = "",
    val authIsLoginTab: Boolean = false,
    val authEmail: String = "",
    val authPhone: String = "",
    val authPassword: String = "",
    val authIdentifier: String = "",
    val authError: String? = null,
    val isAuthBusy: Boolean = false,
    val isAuthenticated: Boolean = false,
    val permissions: GuardPermissionsStatus = GuardPermissionsStatus()
) {
    val examProfile: ExamProfile
        get() = ExamCatalog.resolve(selectedExam, isPreparingExam != false)

    val lostMonthsPerYear: Float
        get() = ((screenTimeHours / 24f) * 12f).let {
            kotlin.math.round(it * 10f) / 10f
        }.coerceAtLeast(1.0f)
}

class OnboardingViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as FocusGuardApp
    private val prefsRepo = app.preferencesRepository
    private val blockingRepo = app.appBlockingRepository
    private val authRepo = app.userAuthRepository
    private val remoteConfigRepo = app.remoteConfigRepository

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    val isVoiceSpeaking = app.voiceEngine.isSpeaking
    val speechPulse = app.voiceEngine.speechPulse
    val remoteConfig = remoteConfigRepo.config

    val heardFromOptions = listOf(
        "Friends / Family",
        "ChatGPT",
        "Play Store",
        "Reddit",
        "Instagram / Facebook",
        "YouTube",
        "Other"
    )

    val availableExams = ExamCatalog.allExams.map { it.displayName }

    val studyFrequencies = listOf(
        "Rarely",
        "Sometimes",
        "Only when I'm motivated",
        "I don't study",
        "During exam time"
    )

    val distractionOptions = listOf(
        "Shorts and reels",
        "YouTube videos",
        "Texting",
        "Mobile games",
        "Notifications"
    )

    val problemOptions = listOf(
        "Unable to score more in exams",
        "Wasting my important time",
        "Weakening my focus",
        "Lack of sleep",
        "Lack of energy"
    )

    val screenTimeOptions = listOf(
        "Under 3 hours" to 2,
        "3-6 hours" to 4,
        "6-9 hours" to 7,
        "9-12 hours" to 9,
        "12+ hours" to 12
    )

    init {
        checkPermissions()
    }

    fun checkPermissions() {
        val status = PermissionHelper.checkAll(app)
        _uiState.update { it.copy(permissions = status) }
    }

    fun toggleVoice() {
        val next = !_uiState.value.voiceEnabled
        app.voiceEngine.isVoiceEnabled = next
        if (!next) app.voiceEngine.stop()
        _uiState.update { it.copy(voiceEnabled = next) }
        viewModelScope.launch { prefsRepo.setVoiceEnabled(next) }
    }

    fun speakLine(text: String, clipId: String? = null) {
        if (_uiState.value.voiceEnabled) {
            app.voiceEngine.speak(text, clipId)
        }
    }

    fun playSfx(sfx: FocusSfx) {
        app.sfxPlayer.play(sfx)
        if (sfx == FocusSfx.PADLOCK) {
            HapticFeedbackHelper.lock(app)
        } else {
            HapticFeedbackHelper.tap(app)
        }
    }

    fun setAuthTab(isLogin: Boolean) {
        playSfx(FocusSfx.POP)
        _uiState.update { it.copy(authIsLoginTab = isLogin, authError = null) }
    }

    fun updateAuthFields(
        name: String? = null,
        email: String? = null,
        phone: String? = null,
        password: String? = null,
        identifier: String? = null
    ) {
        _uiState.update { s ->
            s.copy(
                userName = name ?: s.userName,
                authEmail = email ?: s.authEmail,
                authPhone = phone ?: s.authPhone,
                authPassword = password ?: s.authPassword,
                authIdentifier = identifier ?: s.authIdentifier,
                authError = null
            )
        }
    }

    fun submitAuthAndComplete(startQuickFocus: Boolean, onFinished: (Boolean) -> Unit) {
        val state = _uiState.value
        _uiState.update { it.copy(isAuthBusy = true, authError = null) }
        viewModelScope.launch {
            val result = if (state.authIsLoginTab) {
                authRepo.login(state.authIdentifier, state.authPassword)
            } else {
                authRepo.signUp(
                    name = state.userName,
                    email = state.authEmail,
                    phone = state.authPhone,
                    password = state.authPassword,
                    exam = state.selectedExam.ifBlank { "General" }
                )
            }
            result.onSuccess { user ->
                _uiState.update {
                    it.copy(
                        isAuthBusy = false,
                        isAuthenticated = true,
                        userName = user.name,
                        selectedExam = user.exam
                    )
                }
                HapticFeedbackHelper.milestone(app)
                completeOnboarding(startQuickFocus, onFinished)
                app.voiceEngine.speakGreeting(user.name, _uiState.value.examProfile.shortTitle)
            }.onFailure { err ->
                playSfx(FocusSfx.ALERT)
                HapticFeedbackHelper.alert(app)
                _uiState.update {
                    it.copy(
                        isAuthBusy = false,
                        authError = err.message ?: "Authentication failed"
                    )
                }
            }
        }
    }

    fun setHeardFrom(source: String) {
        playSfx(FocusSfx.POP)
        _uiState.update { it.copy(heardFrom = source) }
    }

    fun setPreparingExam(preparing: Boolean) {
        playSfx(FocusSfx.POP)
        _uiState.update { it.copy(isPreparingExam = preparing) }
    }

    fun setSelectedExam(exam: String) {
        playSfx(FocusSfx.POP)
        _uiState.update { it.copy(selectedExam = exam) }
    }

    fun setExamSearchQuery(query: String) {
        _uiState.update { it.copy(examSearchQuery = query) }
    }

    fun setStudyFrequency(freq: String) {
        playSfx(FocusSfx.POP)
        _uiState.update { it.copy(studyFrequency = freq) }
    }

    fun setBiggestDistraction(distraction: String) {
        playSfx(FocusSfx.POP)
        _uiState.update { it.copy(biggestDistraction = distraction) }
    }

    fun toggleProblem(problem: String) {
        playSfx(FocusSfx.POP)
        _uiState.update { state ->
            val updated = state.selectedProblems.toMutableSet()
            if (updated.contains(problem)) updated.remove(problem) else updated.add(problem)
            state.copy(selectedProblems = updated)
        }
    }

    fun setScreenTime(label: String, hours: Int) {
        playSfx(FocusSfx.POP)
        _uiState.update { it.copy(screenTimeLabel = label, screenTimeHours = hours) }
    }

    fun setRemembersWatched(answer: String) {
        playSfx(FocusSfx.POP)
        _uiState.update { it.copy(remembersWatched = answer) }
    }

    fun setDailyGoalHours(hours: Int) {
        playSfx(FocusSfx.POP)
        _uiState.update { it.copy(dailyGoalHours = hours) }
    }

    fun setScheduleSlot(slot: ScheduleSlot) {
        playSfx(FocusSfx.POP)
        _uiState.update { it.copy(selectedScheduleSlot = slot) }
    }

    fun updateName(name: String) {
        _uiState.update { it.copy(userName = name) }
    }

    fun nextStep() {
        val cur = _uiState.value
        when (cur.step) {
            8 -> {
                if (cur.subStep < 3) {
                    playSfx(FocusSfx.WHOOSH)
                    _uiState.update { it.copy(subStep = cur.subStep + 1) }
                    return
                }
            }
            10 -> {
                if (cur.subStep < 4) {
                    playSfx(FocusSfx.WHOOSH)
                    _uiState.update { it.copy(subStep = cur.subStep + 1) }
                    return
                }
            }
            12 -> {
                if (cur.subStep < 5) {
                    val sfx = if (cur.subStep == 0) FocusSfx.PADLOCK else FocusSfx.WHOOSH
                    playSfx(sfx)
                    _uiState.update { it.copy(subStep = cur.subStep + 1) }
                    return
                }
            }
        }

        val next = when (cur.step) {
            2 -> if (cur.isPreparingExam == false) 4 else 3
            else -> (cur.step + 1).coerceAtMost(16)
        }
        playSfx(FocusSfx.WHOOSH)
        _uiState.update { it.copy(step = next, subStep = 0) }
    }

    fun previousStep() {
        val cur = _uiState.value
        if (cur.subStep > 0) {
            _uiState.update { it.copy(subStep = cur.subStep - 1) }
            return
        }
        val prev = when (cur.step) {
            4 -> if (cur.isPreparingExam == false) 2 else 3
            else -> (cur.step - 1).coerceAtLeast(0)
        }
        _uiState.update { it.copy(step = prev, subStep = 0) }
    }

    fun skipToPermissions() {
        app.voiceEngine.stop()
        _uiState.update { it.copy(step = 15, subStep = 0) }
    }

    fun completeOnboarding(startQuickFocus: Boolean, onFinished: (Boolean) -> Unit) {
        app.voiceEngine.stop()
        viewModelScope.launch {
            val state = _uiState.value
            val exam = state.selectedExam.ifBlank { "Class 12" }
            prefsRepo.setOnboardingQuizProfile(
                name = state.userName.ifBlank { "Aryan" },
                isPreparingExam = state.isPreparingExam ?: true,
                selectedExam = exam,
                studyFrequency = state.studyFrequency.ifBlank { "Sometimes" },
                scrollHabit = state.biggestDistraction.ifBlank { "Shorts and reels" },
                dailyGoalMinutes = state.dailyGoalHours * 60
            )
            prefsRepo.setOnboardingExtendedAnswers(
                heardFrom = state.heardFrom.ifBlank { "Play Store" },
                biggestDistraction = state.biggestDistraction.ifBlank { "Shorts and reels" },
                screenTimeHours = state.screenTimeHours
            )
            // Seed exam-specific YouTube Study Mode keywords cleanly
            state.examProfile.defaultKeywords.forEach { kw ->
                prefsRepo.addYouTubeStudyKeyword(kw)
            }
            // Save first study schedule if chosen
            state.selectedScheduleSlot?.let { slot ->
                blockingRepo.addBlockSchedule(
                    BlockScheduleEntity(
                        title = slot.title,
                        startHour = slot.startHour,
                        startMinute = 0,
                        endHour = slot.endHour,
                        endMinute = 0,
                        daysOfWeekMask = 127,
                        isEnabled = true,
                        targetPackagesCsv = ""
                    )
                )
            }
            prefsRepo.setOnboardingCompleted(true)
            playSfx(if (startQuickFocus) FocusSfx.START else FocusSfx.COMPLETE)
            onFinished(startQuickFocus)
        }
    }

    override fun onCleared() {
        super.onCleared()
        app.voiceEngine.stop()
    }
}
