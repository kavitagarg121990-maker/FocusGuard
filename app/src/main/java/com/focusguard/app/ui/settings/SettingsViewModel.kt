package com.focusguard.app.ui.settings

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.AppOpsManager
import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.focusguard.app.FocusGuardApp
import com.focusguard.app.service.PermissionHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val dailyGoalMinutes: Int = 120,
    val notificationsEnabled: Boolean = true,
    val breakReminderMinutes: Int = 45,
    val isStrictModeEnabled: Boolean = false,
    val isPremium: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val soundChimeEnabled: Boolean = true,
    val voiceEnabled: Boolean = true,
    val floatingOverlayEnabled: Boolean = true,
    val ytStudyKeywords: List<String> = emptyList(),
    val cloudPresenceEndpoint: String = "",
    val jsonDbEndpointUrl: String = "",
    val jsonDbAuthToken: String = "",
    val jsonSyncStatus: String = "",
    val pomodoroWorkMinutes: Int = 25,
    val pomodoroBreakMinutes: Int = 5,
    val isAccessibilityGranted: Boolean = false,
    val isUsageStatsGranted: Boolean = false,
    val isOverlayGranted: Boolean = false,
    val isNotificationGranted: Boolean = false,
    val isNotificationListenerGranted: Boolean = false,
    val isBatteryIgnored: Boolean = false,
    val whitelistPackages: Set<String> = emptySet()
)

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as FocusGuardApp
    private val prefsRepo = app.preferencesRepository

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        loadSettings()
        checkPermissions()
    }

    fun checkPermissions() {
        val status = PermissionHelper.checkAll(app)
        val notifOk = NotificationManagerCompat.from(app).areNotificationsEnabled()

        _uiState.update {
            it.copy(
                isAccessibilityGranted = status.isAccessibilityEnabled,
                isUsageStatsGranted = status.hasUsageAccess,
                isOverlayGranted = status.canDrawOverlays,
                isNotificationGranted = notifOk,
                isNotificationListenerGranted = status.isNotificationListenerEnabled,
                isBatteryIgnored = status.isBatteryIgnored
            )
        }
    }

    private fun loadSettings() {
        viewModelScope.launch {
            prefsRepo.dailyGoalMinutes.collect { goal ->
                _uiState.update { it.copy(dailyGoalMinutes = goal) }
            }
        }

        viewModelScope.launch {
            prefsRepo.isPremium.collect { premium ->
                _uiState.update { it.copy(isPremium = premium) }
            }
        }

        viewModelScope.launch {
            prefsRepo.notificationsEnabled.collect { enabled ->
                _uiState.update { it.copy(notificationsEnabled = enabled) }
            }
        }

        viewModelScope.launch {
            prefsRepo.isStrictModeEnabled.collect { strict ->
                _uiState.update { it.copy(isStrictModeEnabled = strict) }
            }
        }

        viewModelScope.launch {
            prefsRepo.hapticsEnabled.collect { haptic ->
                _uiState.update { it.copy(hapticsEnabled = haptic) }
            }
        }

        viewModelScope.launch {
            prefsRepo.soundChimeEnabled.collect { chime ->
                _uiState.update { it.copy(soundChimeEnabled = chime) }
            }
        }

        viewModelScope.launch {
            prefsRepo.pomodoroWorkMinutes.collect { workMins ->
                _uiState.update { it.copy(pomodoroWorkMinutes = workMins) }
            }
        }

        viewModelScope.launch {
            prefsRepo.pomodoroBreakMinutes.collect { breakMins ->
                _uiState.update { it.copy(pomodoroBreakMinutes = breakMins) }
            }
        }

        viewModelScope.launch {
            prefsRepo.whitelistPackages.collect { list ->
                _uiState.update { it.copy(whitelistPackages = list) }
            }
        }

        viewModelScope.launch {
            prefsRepo.voiceEnabled.collect { enabled ->
                app.voiceEngine.isVoiceEnabled = enabled
                _uiState.update { it.copy(voiceEnabled = enabled) }
            }
        }

        viewModelScope.launch {
            prefsRepo.floatingOverlayEnabled.collect { enabled ->
                _uiState.update { it.copy(floatingOverlayEnabled = enabled) }
            }
        }

        viewModelScope.launch {
            prefsRepo.youTubeStudyKeywords.collect { kw ->
                _uiState.update { it.copy(ytStudyKeywords = kw) }
            }
        }

        viewModelScope.launch {
            prefsRepo.cloudPresenceEndpoint.collect { ep ->
                _uiState.update { it.copy(cloudPresenceEndpoint = ep) }
            }
        }

        viewModelScope.launch {
            prefsRepo.jsonDbEndpointUrl.collect { url ->
                _uiState.update { it.copy(jsonDbEndpointUrl = url) }
            }
        }

        viewModelScope.launch {
            prefsRepo.jsonDbAuthToken.collect { tok ->
                _uiState.update { it.copy(jsonDbAuthToken = tok) }
            }
        }
    }

    fun setDailyGoalMinutes(minutes: Int) {
        viewModelScope.launch {
            prefsRepo.setDailyGoalMinutes(minutes)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setNotificationsEnabled(enabled)
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setHapticsEnabled(enabled)
        }
    }

    fun setSoundChimeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setSoundChimeEnabled(enabled)
        }
    }

    fun setPomodoroWorkMinutes(minutes: Int) {
        viewModelScope.launch {
            prefsRepo.setPomodoroWorkMinutes(minutes)
        }
    }

    fun setPomodoroBreakMinutes(minutes: Int) {
        viewModelScope.launch {
            prefsRepo.setPomodoroBreakMinutes(minutes)
        }
    }

    fun setStrictMode(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setStrictMode(enabled)
        }
    }

    fun setVoiceEnabled(enabled: Boolean) {
        app.voiceEngine.isVoiceEnabled = enabled
        if (!enabled) app.voiceEngine.stop()
        viewModelScope.launch { prefsRepo.setVoiceEnabled(enabled) }
    }

    fun setFloatingOverlayEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setFloatingOverlayEnabled(enabled) }
    }

    fun addYouTubeStudyKeyword(keyword: String) {
        viewModelScope.launch { prefsRepo.addYouTubeStudyKeyword(keyword) }
    }

    fun removeYouTubeStudyKeyword(keyword: String) {
        viewModelScope.launch { prefsRepo.removeYouTubeStudyKeyword(keyword) }
    }

    fun setCloudPresenceEndpoint(url: String) {
        viewModelScope.launch { prefsRepo.setCloudPresenceEndpoint(url) }
    }

    fun saveAndSyncJsonDb(url: String, token: String) {
        viewModelScope.launch {
            prefsRepo.setJsonDbEndpoint(url, token)
            _uiState.update { it.copy(jsonSyncStatus = "Syncing...") }
            val res = app.remoteConfigRepository.syncFromUrl(url, token)
            _uiState.update {
                it.copy(
                    jsonSyncStatus = res.fold(
                        onSuccess = { cfg -> "Synced (${cfg.users.size} users, banner=${cfg.bannerTitle.take(22)})" },
                        onFailure = { err -> "Sync failed: ${err.message}" }
                    )
                )
            }
        }
    }

    fun importRawJsonDb(rawJson: String) {
        viewModelScope.launch {
            val res = app.remoteConfigRepository.importRawJson(rawJson)
            _uiState.update {
                it.copy(
                    jsonSyncStatus = res.fold(
                        onSuccess = { cfg -> "Imported JSON (${cfg.users.size} users)" },
                        onFailure = { err -> "Invalid JSON: ${err.message}" }
                    )
                )
            }
        }
    }
}
