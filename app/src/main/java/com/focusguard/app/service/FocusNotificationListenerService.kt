package com.focusguard.app.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.focusguard.app.FocusGuardApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Silences distracting notifications during active Focus sessions when Ultra Focus -> Block Notifications is enabled.
 * Always preserves calls, alarms, and FocusGuard's own notifications.
 */
class FocusNotificationListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    @Volatile
    private var blockNotificationsEnabled = true
    @Volatile
    private var blockedPackages: Set<String> = emptySet()

    override fun onListenerConnected() {
        super.onListenerConnected()
        val app = application as? FocusGuardApp ?: return
        scope.launch {
            app.preferencesRepository.isUltraFocusBlockNotifications.collect { enabled ->
                blockNotificationsEnabled = enabled
            }
        }
        scope.launch {
            app.database.appRuleDao().getAllRules().collect { rules ->
                blockedPackages = rules.filter { it.isBlocked }.map { it.packageName }.toSet()
            }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return

        val timer = FocusTimerManager.timerState.value
        val shouldSilence = (timer.isRunning && !timer.isPaused && timer.isUltraFocus && blockNotificationsEnabled) ||
            blockedPackages.contains(pkg)

        if (!shouldSilence) return

        // Always allow phone calls, alarms, and ongoing system/media notifications
        val category = sbn.notification?.category
        if (category == Notification.CATEGORY_CALL ||
            category == Notification.CATEGORY_ALARM ||
            sbn.isOngoing
        ) {
            return
        }

        if (pkg.contains("dialer") || pkg.contains("telecom") || pkg.contains("clock")) return

        try {
            cancelNotification(sbn.key)
            val app = application as? FocusGuardApp
            app?.let {
                scope.launch {
                    it.preferencesRepository.incrementSilencedNotifications()
                }
            }
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }
}
