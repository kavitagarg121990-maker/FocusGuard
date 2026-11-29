package com.focusguard.app.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "focusguard_preferences")

enum class SpecialAppMode {
    BLOCK,
    ALLOW,
    STUDY_MODE;

    companion object {
        fun fromString(value: String?): SpecialAppMode {
            return entries.firstOrNull { it.name == value } ?: STUDY_MODE
        }
    }
}

data class PersistedFocusSession(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val modeName: String = "TIMER",
    val targetEndElapsedMs: Long = 0L,
    val startElapsedMs: Long = 0L,
    val totalDurationSec: Int = 25 * 60,
    val pausedRemainingSec: Int = 25 * 60,
    val pausedElapsedSec: Int = 0,
    val tag: String = "Untagged",
    val isUltraFocus: Boolean = false
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
        val IS_PREMIUM = booleanPreferencesKey("is_premium")
        val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        val STRICT_MODE_ENABLED = booleanPreferencesKey("strict_mode_enabled")
        val ACTIVE_THEME_ID = stringPreferencesKey("active_theme_id")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val BREAK_REMINDER_MINUTES = intPreferencesKey("break_reminder_minutes")
        val BLOCKED_DOMAINS_CSV = stringPreferencesKey("blocked_domains_csv")
        val WHITELIST_PACKAGES_CSV = stringPreferencesKey("whitelist_packages_csv")
        val CURRENT_STREAK_DAYS = intPreferencesKey("current_streak_days")
        val USER_NAME = stringPreferencesKey("user_name")
        val CURRENT_USAGE_LEVEL = stringPreferencesKey("current_usage_level")
        val PRIMARY_GOAL = stringPreferencesKey("primary_goal")
        val LAST_STREAK_DATE = stringPreferencesKey("last_streak_date")
        val TOTAL_TREES_PLANTED = intPreferencesKey("total_trees_planted")
        val TOTAL_MINUTES_SAVED = intPreferencesKey("total_minutes_saved")
        val STRICT_UNLOCK_TYPE = stringPreferencesKey("strict_unlock_type")
        val STRICT_PIN = stringPreferencesKey("strict_pin")
        val EMERGENCY_DELAY_SECONDS = intPreferencesKey("emergency_delay_seconds")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val SOUND_CHIME_ENABLED = booleanPreferencesKey("sound_chime_enabled")
        val POMODORO_WORK_MINUTES = intPreferencesKey("pomodoro_work_minutes")
        val POMODORO_BREAK_MINUTES = intPreferencesKey("pomodoro_break_minutes")

        // v3.0 / v4.0 Onboarding, Profile, Groups & Active Session keys
        val IS_PREPARING_EXAM = booleanPreferencesKey("is_preparing_exam")
        val SELECTED_EXAM = stringPreferencesKey("selected_exam")
        val STUDY_FREQUENCY = stringPreferencesKey("study_frequency")
        val SCROLL_HABIT = stringPreferencesKey("scroll_habit")
        val BIGGEST_DISTRACTION = stringPreferencesKey("biggest_distraction")
        val HEARD_FROM = stringPreferencesKey("heard_from")
        val SCREEN_TIME_HOURS = intPreferencesKey("screen_time_hours")
        val JOINED_GROUP_IDS_CSV = stringPreferencesKey("joined_group_ids_csv")
        val CUSTOM_GROUPS_DATA = stringPreferencesKey("custom_groups_data")
        val ACTIVE_SESSION_TAG = stringPreferencesKey("active_session_tag")
        val ULTRA_FOCUS_ENABLED = booleanPreferencesKey("ultra_focus_enabled")
        val JOINED_SINCE_LABEL = stringPreferencesKey("joined_since_label")

        // v4.0 Voice, Special App Study Mode, Ultra Focus & Floating Overlay
        val VOICE_ENABLED = booleanPreferencesKey("voice_enabled")
        val FLOATING_OVERLAY_ENABLED = booleanPreferencesKey("floating_overlay_enabled")
        val YOUTUBE_MODE = stringPreferencesKey("youtube_mode")
        val BROWSER_MODE = stringPreferencesKey("browser_mode")
        val YOUTUBE_STUDY_KEYWORDS_CSV = stringPreferencesKey("youtube_study_keywords_csv")
        val BROWSER_STUDY_DOMAINS_CSV = stringPreferencesKey("browser_study_domains_csv")
        val ULTRA_STRICT_MODE = booleanPreferencesKey("ultra_strict_mode")
        val ULTRA_YT_STUDY_MODE = booleanPreferencesKey("ultra_yt_study_mode")
        val ULTRA_UNINSTALL_PROTECTION = booleanPreferencesKey("ultra_uninstall_protection")
        val ULTRA_BLOCK_NOTIFICATIONS = booleanPreferencesKey("ultra_block_notifications")
        val ULTRA_BLOCK_HOME_SCREEN = booleanPreferencesKey("ultra_block_home_screen")
        val SILENCED_NOTIFICATIONS_COUNT = intPreferencesKey("silenced_notifications_count")
        val CLOUD_PRESENCE_ENDPOINT = stringPreferencesKey("cloud_presence_endpoint")

        // v5.0 Auth, JSON Remote Config, Exam Countdown & Study Journal
        val USER_ID = stringPreferencesKey("user_id")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val USER_PHONE = stringPreferencesKey("user_phone")
        val IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
        val LOCAL_USERS_JSON = stringPreferencesKey("local_users_json")
        val JSON_DB_ENDPOINT_URL = stringPreferencesKey("json_db_endpoint_url")
        val JSON_DB_AUTH_TOKEN = stringPreferencesKey("json_db_auth_token")
        val REMOTE_CONFIG_JSON = stringPreferencesKey("remote_config_json")
        val EXAM_TARGET_DATE_MS = longPreferencesKey("exam_target_date_ms")
        val SESSION_NOTES_JSON = stringPreferencesKey("session_notes_json")
        val DAILY_GOAL_CELEBRATED_DAY = longPreferencesKey("daily_goal_celebrated_day")

        // Persisted active timer state for screen-off / process restart accuracy
        val SESSION_RUNNING = booleanPreferencesKey("session_running")
        val SESSION_PAUSED = booleanPreferencesKey("session_paused")
        val SESSION_MODE = stringPreferencesKey("session_mode")
        val SESSION_TARGET_ELAPSED_MS = longPreferencesKey("session_target_elapsed_ms")
        val SESSION_START_ELAPSED_MS = longPreferencesKey("session_start_elapsed_ms")
        val SESSION_TOTAL_DURATION_SEC = intPreferencesKey("session_total_duration_sec")
        val SESSION_PAUSED_REMAINING_SEC = intPreferencesKey("session_paused_remaining_sec")
        val SESSION_PAUSED_ELAPSED_SEC = intPreferencesKey("session_paused_elapsed_sec")
    }

    val hapticsEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.HAPTICS_ENABLED] ?: true
    }

    val soundChimeEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.SOUND_CHIME_ENABLED] ?: true
    }

    val pomodoroWorkMinutes: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[Keys.POMODORO_WORK_MINUTES] ?: 25
    }

    val pomodoroBreakMinutes: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[Keys.POMODORO_BREAK_MINUTES] ?: 5
    }

    val userName: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.USER_NAME] ?: "Aryan"
    }

    val currentUsageLevel: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.CURRENT_USAGE_LEVEL] ?: "4-6 hours"
    }

    val primaryGoal: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.PRIMARY_GOAL] ?: "Stay Focused on Studies"
    }

    val isPreparingExam: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.IS_PREPARING_EXAM] ?: true
    }

    val selectedExam: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.SELECTED_EXAM] ?: "Class 12"
    }

    val studyFrequency: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.STUDY_FREQUENCY] ?: "Sometimes"
    }

    val scrollHabit: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.SCROLL_HABIT] ?: "During study breaks"
    }

    val joinedSinceLabel: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.JOINED_SINCE_LABEL] ?: "Focusing since Nov, 2026"
    }

    val joinedGroupIds: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        val csv = prefs[Keys.JOINED_GROUP_IDS_CSV] ?: ""
        if (csv.isBlank()) emptySet() else csv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }

    val customGroupsRaw: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.CUSTOM_GROUPS_DATA] ?: ""
    }

    val activeSessionTag: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_SESSION_TAG] ?: "Untagged"
    }

    val ultraFocusEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.ULTRA_FOCUS_ENABLED] ?: false
    }

    val totalTreesPlanted: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[Keys.TOTAL_TREES_PLANTED] ?: 0
    }

    val totalMinutesSaved: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[Keys.TOTAL_MINUTES_SAVED] ?: 0
    }

    val strictUnlockType: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.STRICT_UNLOCK_TYPE] ?: "MATH"
    }

    val strictPin: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.STRICT_PIN] ?: "1234"
    }

    val emergencyDelaySeconds: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[Keys.EMERGENCY_DELAY_SECONDS] ?: 60
    }

    val hasCompletedOnboarding: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false
    }

    val isPremium: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.IS_PREMIUM] ?: true
    }

    val dailyGoalMinutes: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[Keys.DAILY_GOAL_MINUTES] ?: 240 // 4h default matching screenshot
    }

    val isStrictModeEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.STRICT_MODE_ENABLED] ?: false
    }

    val activeThemeId: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_THEME_ID] ?: "emerald"
    }

    val notificationsEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.NOTIFICATIONS_ENABLED] ?: true
    }

    val breakReminderMinutes: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[Keys.BREAK_REMINDER_MINUTES] ?: 45
    }

    val blockedDomains: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val csv = prefs[Keys.BLOCKED_DOMAINS_CSV]
        if (csv == null) {
            listOf("instagram.com", "youtube.com", "tiktok.com", "x.com", "twitter.com", "facebook.com", "reddit.com")
        } else if (csv.isBlank()) {
            emptyList()
        } else {
            csv.split(",").map { it.trim() }
        }
    }

    val whitelistPackages: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        val csv = prefs[Keys.WHITELIST_PACKAGES_CSV] ?: ""
        val defaults = setOf("com.android.phone", "com.google.android.dialer", "com.android.settings")
        if (csv.isBlank()) defaults else defaults + csv.split(",").map { it.trim() }.toSet()
    }

    val currentStreakDays: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[Keys.CURRENT_STREAK_DAYS] ?: 1
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.HAS_COMPLETED_ONBOARDING] = completed }
    }

    suspend fun setPremium(premium: Boolean) {
        context.dataStore.edit { it[Keys.IS_PREMIUM] = premium }
    }

    suspend fun setDailyGoalMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.DAILY_GOAL_MINUTES] = minutes }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setSoundChimeEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SOUND_CHIME_ENABLED] = enabled }
    }

    suspend fun setPomodoroWorkMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.POMODORO_WORK_MINUTES] = minutes }
    }

    suspend fun setPomodoroBreakMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.POMODORO_BREAK_MINUTES] = minutes }
    }

    suspend fun setStrictMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.STRICT_MODE_ENABLED] = enabled }
    }

    suspend fun setActiveThemeId(themeId: String) {
        context.dataStore.edit { it[Keys.ACTIVE_THEME_ID] = themeId }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setBreakReminderMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.BREAK_REMINDER_MINUTES] = minutes }
    }

    suspend fun addBlockedDomain(domain: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.BLOCKED_DOMAINS_CSV]?.split(",")?.map { it.trim() } ?: emptyList()
            val updated = (current + domain.lowercase().trim()).distinct().joinToString(",")
            prefs[Keys.BLOCKED_DOMAINS_CSV] = updated
        }
    }

    suspend fun removeBlockedDomain(domain: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.BLOCKED_DOMAINS_CSV]?.split(",")?.map { it.trim() } ?: emptyList()
            val updated = current.filterNot { it.equals(domain.trim(), ignoreCase = true) }.joinToString(",")
            prefs[Keys.BLOCKED_DOMAINS_CSV] = updated
        }
    }

    suspend fun updateStreakDays(days: Int) {
        context.dataStore.edit { it[Keys.CURRENT_STREAK_DAYS] = days }
    }

    suspend fun setUserProfile(name: String, usageLevel: String, goal: String, dailyGoalMinutes: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = name.ifBlank { "Friend" }
            prefs[Keys.CURRENT_USAGE_LEVEL] = usageLevel
            prefs[Keys.PRIMARY_GOAL] = goal
            prefs[Keys.DAILY_GOAL_MINUTES] = dailyGoalMinutes
        }
    }

    suspend fun setOnboardingQuizProfile(
        name: String,
        isPreparingExam: Boolean,
        selectedExam: String,
        studyFrequency: String,
        scrollHabit: String,
        dailyGoalMinutes: Int
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = name.ifBlank { "Aryan" }
            prefs[Keys.IS_PREPARING_EXAM] = isPreparingExam
            prefs[Keys.SELECTED_EXAM] = selectedExam
            prefs[Keys.STUDY_FREQUENCY] = studyFrequency
            prefs[Keys.SCROLL_HABIT] = scrollHabit
            prefs[Keys.PRIMARY_GOAL] = if (isPreparingExam && selectedExam.isNotBlank()) {
                "Ace $selectedExam & Quit Scrolling"
            } else {
                "Deep Focus & Quit Scrolling"
            }
            prefs[Keys.DAILY_GOAL_MINUTES] = dailyGoalMinutes
        }
    }

    suspend fun toggleJoinedGroup(groupId: String) {
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.JOINED_GROUP_IDS_CSV] ?: "")
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toMutableSet()
            if (current.contains(groupId)) {
                current.remove(groupId)
            } else {
                current.add(groupId)
            }
            prefs[Keys.JOINED_GROUP_IDS_CSV] = current.joinToString(",")
        }
    }

    suspend fun addCustomGroup(id: String, name: String, topic: String) {
        context.dataStore.edit { prefs ->
            val existing = prefs[Keys.CUSTOM_GROUPS_DATA] ?: ""
            val safeName = name.replace("|", " ").replace(";", " ").trim()
            val safeTopic = topic.replace("|", " ").replace(";", " ").trim()
            val entry = "$id|$safeName|$safeTopic"
            val updated = if (existing.isBlank()) entry else "$existing;$entry"
            prefs[Keys.CUSTOM_GROUPS_DATA] = updated

            val currentJoined = (prefs[Keys.JOINED_GROUP_IDS_CSV] ?: "")
                .split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
            currentJoined.add(id)
            prefs[Keys.JOINED_GROUP_IDS_CSV] = currentJoined.joinToString(",")
        }
    }

    suspend fun setActiveSessionTag(tag: String) {
        context.dataStore.edit { it[Keys.ACTIVE_SESSION_TAG] = tag }
    }

    suspend fun setUltraFocusEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ULTRA_FOCUS_ENABLED] = enabled }
    }

    suspend fun incrementTreesPlanted() {
        context.dataStore.edit { prefs ->
            val cur = prefs[Keys.TOTAL_TREES_PLANTED] ?: 0
            prefs[Keys.TOTAL_TREES_PLANTED] = cur + 1
        }
    }

    suspend fun addMinutesSaved(minutes: Int) {
        context.dataStore.edit { prefs ->
            val cur = prefs[Keys.TOTAL_MINUTES_SAVED] ?: 0
            prefs[Keys.TOTAL_MINUTES_SAVED] = cur + minutes
        }
    }

    val isUltraFocusStrict: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.ULTRA_STRICT_MODE] ?: true
    }

    val isUltraFocusYtStudy: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.ULTRA_YT_STUDY_MODE] ?: true
    }

    val isUltraFocusUninstallProtection: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.ULTRA_UNINSTALL_PROTECTION] ?: false
    }

    val isUltraFocusBlockNotifications: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.ULTRA_BLOCK_NOTIFICATIONS] ?: true
    }

    val isUltraFocusBlockHomeScreen: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.ULTRA_BLOCK_HOME_SCREEN] ?: false
    }

    val voiceEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.VOICE_ENABLED] ?: true
    }

    val floatingOverlayEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.FLOATING_OVERLAY_ENABLED] ?: true
    }

    val youTubeMode: Flow<SpecialAppMode> = context.dataStore.data.map { prefs ->
        SpecialAppMode.fromString(prefs[Keys.YOUTUBE_MODE])
    }

    val browserMode: Flow<SpecialAppMode> = context.dataStore.data.map { prefs ->
        SpecialAppMode.fromString(prefs[Keys.BROWSER_MODE])
    }

    val youTubeStudyKeywords: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val csv = prefs[Keys.YOUTUBE_STUDY_KEYWORDS_CSV]
        if (csv == null) {
            DEFAULT_YT_STUDY_KEYWORDS
        } else {
            csv.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        }
    }

    val browserStudyDomains: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val csv = prefs[Keys.BROWSER_STUDY_DOMAINS_CSV]
        if (csv == null) {
            DEFAULT_BROWSER_STUDY_DOMAINS
        } else {
            csv.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        }
    }

    val silencedNotificationsCount: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[Keys.SILENCED_NOTIFICATIONS_COUNT] ?: 0
    }

    val cloudPresenceEndpoint: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.CLOUD_PRESENCE_ENDPOINT] ?: ""
    }

    val userEmail: Flow<String> = context.dataStore.data.map { prefs -> prefs[Keys.USER_EMAIL] ?: "" }
    val userPhone: Flow<String> = context.dataStore.data.map { prefs -> prefs[Keys.USER_PHONE] ?: "" }
    val isLoggedIn: Flow<Boolean> = context.dataStore.data.map { prefs -> prefs[Keys.IS_LOGGED_IN] ?: false }
    val localUsersJson: Flow<String> = context.dataStore.data.map { prefs -> prefs[Keys.LOCAL_USERS_JSON] ?: "" }
    val jsonDbEndpointUrl: Flow<String> = context.dataStore.data.map { prefs -> prefs[Keys.JSON_DB_ENDPOINT_URL] ?: "" }
    val jsonDbAuthToken: Flow<String> = context.dataStore.data.map { prefs -> prefs[Keys.JSON_DB_AUTH_TOKEN] ?: "" }
    val remoteConfigJson: Flow<String> = context.dataStore.data.map { prefs -> prefs[Keys.REMOTE_CONFIG_JSON] ?: "" }
    val examTargetDateMs: Flow<Long> = context.dataStore.data.map { prefs -> prefs[Keys.EXAM_TARGET_DATE_MS] ?: 0L }
    val sessionNotesJson: Flow<String> = context.dataStore.data.map { prefs -> prefs[Keys.SESSION_NOTES_JSON] ?: "" }

    val screenTimeHours: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[Keys.SCREEN_TIME_HOURS] ?: 6
    }

    val biggestDistraction: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.BIGGEST_DISTRACTION] ?: "Shorts and reels"
    }

    val persistedFocusSession: Flow<PersistedFocusSession> = context.dataStore.data.map { prefs ->
        PersistedFocusSession(
            isRunning = prefs[Keys.SESSION_RUNNING] ?: false,
            isPaused = prefs[Keys.SESSION_PAUSED] ?: false,
            modeName = prefs[Keys.SESSION_MODE] ?: "TIMER",
            targetEndElapsedMs = prefs[Keys.SESSION_TARGET_ELAPSED_MS] ?: 0L,
            startElapsedMs = prefs[Keys.SESSION_START_ELAPSED_MS] ?: 0L,
            totalDurationSec = prefs[Keys.SESSION_TOTAL_DURATION_SEC] ?: (25 * 60),
            pausedRemainingSec = prefs[Keys.SESSION_PAUSED_REMAINING_SEC] ?: (25 * 60),
            pausedElapsedSec = prefs[Keys.SESSION_PAUSED_ELAPSED_SEC] ?: 0,
            tag = prefs[Keys.ACTIVE_SESSION_TAG] ?: "Untagged",
            isUltraFocus = prefs[Keys.ULTRA_FOCUS_ENABLED] ?: false
        )
    }

    suspend fun setStrictUnlockConfig(unlockType: String, pin: String, delaySeconds: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.STRICT_UNLOCK_TYPE] = unlockType
            prefs[Keys.STRICT_PIN] = pin
            prefs[Keys.EMERGENCY_DELAY_SECONDS] = delaySeconds
        }
    }

    suspend fun setVoiceEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VOICE_ENABLED] = enabled }
    }

    suspend fun setFloatingOverlayEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FLOATING_OVERLAY_ENABLED] = enabled }
    }

    suspend fun setYouTubeMode(mode: SpecialAppMode) {
        context.dataStore.edit { it[Keys.YOUTUBE_MODE] = mode.name }
    }

    suspend fun setBrowserMode(mode: SpecialAppMode) {
        context.dataStore.edit { it[Keys.BROWSER_MODE] = mode.name }
    }

    suspend fun addYouTubeStudyKeyword(keyword: String) {
        val clean = keyword.trim().lowercase()
        if (clean.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.YOUTUBE_STUDY_KEYWORDS_CSV]
                ?.split(",")?.map { it.trim().lowercase() }?.filter { it.isNotEmpty() }
                ?: DEFAULT_YT_STUDY_KEYWORDS
            prefs[Keys.YOUTUBE_STUDY_KEYWORDS_CSV] = (current + clean).distinct().joinToString(",")
        }
    }

    suspend fun removeYouTubeStudyKeyword(keyword: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.YOUTUBE_STUDY_KEYWORDS_CSV]
                ?.split(",")?.map { it.trim().lowercase() }?.filter { it.isNotEmpty() }
                ?: DEFAULT_YT_STUDY_KEYWORDS
            prefs[Keys.YOUTUBE_STUDY_KEYWORDS_CSV] = current.filterNot { it == keyword.trim().lowercase() }.joinToString(",")
        }
    }

    suspend fun addBrowserStudyDomain(domain: String) {
        val clean = domain.trim().lowercase()
        if (clean.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.BROWSER_STUDY_DOMAINS_CSV]
                ?.split(",")?.map { it.trim().lowercase() }?.filter { it.isNotEmpty() }
                ?: DEFAULT_BROWSER_STUDY_DOMAINS
            prefs[Keys.BROWSER_STUDY_DOMAINS_CSV] = (current + clean).distinct().joinToString(",")
        }
    }

    suspend fun setUltraFocusSettings(
        strictMode: Boolean? = null,
        ytStudyMode: Boolean? = null,
        uninstallProtection: Boolean? = null,
        blockNotifications: Boolean? = null,
        blockHomeScreen: Boolean? = null
    ) {
        context.dataStore.edit { prefs ->
            strictMode?.let { prefs[Keys.ULTRA_STRICT_MODE] = it }
            ytStudyMode?.let { prefs[Keys.ULTRA_YT_STUDY_MODE] = it }
            uninstallProtection?.let { prefs[Keys.ULTRA_UNINSTALL_PROTECTION] = it }
            blockNotifications?.let { prefs[Keys.ULTRA_BLOCK_NOTIFICATIONS] = it }
            blockHomeScreen?.let { prefs[Keys.ULTRA_BLOCK_HOME_SCREEN] = it }
        }
    }

    suspend fun incrementSilencedNotifications() {
        context.dataStore.edit { prefs ->
            prefs[Keys.SILENCED_NOTIFICATIONS_COUNT] = (prefs[Keys.SILENCED_NOTIFICATIONS_COUNT] ?: 0) + 1
        }
    }

    suspend fun setCloudPresenceEndpoint(url: String) {
        context.dataStore.edit { it[Keys.CLOUD_PRESENCE_ENDPOINT] = url.trim() }
    }

    suspend fun setCurrentUserSession(userId: String, name: String, email: String, phone: String, exam: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USER_ID] = userId
            prefs[Keys.USER_NAME] = name
            prefs[Keys.USER_EMAIL] = email
            prefs[Keys.USER_PHONE] = phone
            prefs[Keys.SELECTED_EXAM] = exam
            prefs[Keys.IS_LOGGED_IN] = true
        }
    }

    suspend fun clearCurrentUserSession() {
        context.dataStore.edit { prefs ->
            prefs[Keys.IS_LOGGED_IN] = false
        }
    }

    suspend fun saveLocalUsersJson(json: String) {
        context.dataStore.edit { it[Keys.LOCAL_USERS_JSON] = json }
    }

    suspend fun setJsonDbEndpoint(url: String, authToken: String = "") {
        context.dataStore.edit { prefs ->
            prefs[Keys.JSON_DB_ENDPOINT_URL] = url.trim()
            prefs[Keys.JSON_DB_AUTH_TOKEN] = authToken.trim()
        }
    }

    suspend fun saveRemoteConfigJson(json: String) {
        context.dataStore.edit { it[Keys.REMOTE_CONFIG_JSON] = json }
    }

    suspend fun setExamTargetDateMs(dateMs: Long) {
        context.dataStore.edit { it[Keys.EXAM_TARGET_DATE_MS] = dateMs }
    }

    suspend fun appendSessionNote(tag: String, durationMins: Int, note: String) {
        val clean = note.trim()
        if (clean.isEmpty()) return
        context.dataStore.edit { prefs ->
            val existing = prefs[Keys.SESSION_NOTES_JSON] ?: "[]"
            val arr = runCatching { org.json.JSONArray(existing) }.getOrDefault(org.json.JSONArray())
            val entry = org.json.JSONObject().apply {
                put("ts", System.currentTimeMillis())
                put("tag", tag)
                put("mins", durationMins)
                put("note", clean)
            }
            val newArr = org.json.JSONArray()
            newArr.put(entry)
            for (i in 0 until arr.length().coerceAtMost(29)) {
                newArr.put(arr.get(i))
            }
            prefs[Keys.SESSION_NOTES_JSON] = newArr.toString()
        }
    }

    suspend fun setOnboardingExtendedAnswers(
        heardFrom: String,
        biggestDistraction: String,
        screenTimeHours: Int
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HEARD_FROM] = heardFrom
            prefs[Keys.BIGGEST_DISTRACTION] = biggestDistraction
            prefs[Keys.SCREEN_TIME_HOURS] = screenTimeHours
            prefs[Keys.CURRENT_USAGE_LEVEL] = when {
                screenTimeHours < 3 -> "Under 3 hours"
                screenTimeHours < 6 -> "3-6 hours"
                screenTimeHours < 9 -> "6-9 hours"
                else -> "${screenTimeHours}+ hours"
            }
        }
    }

    suspend fun savePersistedSession(session: PersistedFocusSession) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SESSION_RUNNING] = session.isRunning
            prefs[Keys.SESSION_PAUSED] = session.isPaused
            prefs[Keys.SESSION_MODE] = session.modeName
            prefs[Keys.SESSION_TARGET_ELAPSED_MS] = session.targetEndElapsedMs
            prefs[Keys.SESSION_START_ELAPSED_MS] = session.startElapsedMs
            prefs[Keys.SESSION_TOTAL_DURATION_SEC] = session.totalDurationSec
            prefs[Keys.SESSION_PAUSED_REMAINING_SEC] = session.pausedRemainingSec
            prefs[Keys.SESSION_PAUSED_ELAPSED_SEC] = session.pausedElapsedSec
            prefs[Keys.ACTIVE_SESSION_TAG] = session.tag
            prefs[Keys.ULTRA_FOCUS_ENABLED] = session.isUltraFocus
        }
    }

    companion object {
        val DEFAULT_YT_STUDY_KEYWORDS = listOf(
            "physics wallah", "pw", "unacademy", "ncert", "khan academy",
            "vedantu", "allen", "aakash", "drishti ias", "studyiq", "vision ias",
            "nptel", "mit", "gate", "jee", "neet", "upsc", "cbse", "cuet",
            "class 10", "class 11", "class 12", "lecture", "revision",
            "one shot", "pyq", "mock test", "biology", "chemistry", "physics",
            "maths", "polity", "coding", "dsa", "tutorial", "course", "study"
        )

        val DEFAULT_BROWSER_STUDY_DOMAINS = listOf(
            "ncert.nic.in", "khanacademy.org", "pw.live", "unacademy.com",
            "wikipedia.org", "nptel.ac.in", "geeksforgeeks.org", "github.com",
            "scholar.google.com", "mit.edu", "stackoverflow.com", "docs.python.org",
            "developer.android.com", "upsc.gov.in", "nta.ac.in"
        )
    }
}
