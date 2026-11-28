package com.focusguard.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.focusguard.app.FocusGuardApp
import com.focusguard.app.MainActivity
import com.focusguard.app.R
import com.focusguard.app.data.repository.SpecialAppMode
import com.focusguard.app.ui.overlay.BlockOverlayActivity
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
 * Foreground monitoring watchdog service.
 * Complements FocusAccessibilityService by enforcing daily limits, recurring schedules,
 * and fallback foreground-app blocking even if OEM battery savers throttle accessibility events.
 */
class AppBlockerForegroundService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var monitorJob: Job? = null
    private var lastTodayAppsRefreshMs = 0L
    private var cachedTodayMinutes: Map<String, Pair<String, Long>> = emptyMap()

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForegroundServiceWithNotification()
        FocusTimerManager.restoreIfNeeded(this)
        startMonitoringLoop()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    private fun startForegroundServiceWithNotification() {
        val notification = buildServiceNotification("FocusGuard Shield Active", "Blocking distractions on-device")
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

    private fun startMonitoringLoop() {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            val app = application as? FocusGuardApp ?: return@launch
            val blockingRepo = app.appBlockingRepository
            val usageRepo = app.usageStatsRepository
            val prefs = app.preferencesRepository
            val usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager

            while (isActive) {
                try {
                    val currentForegroundPkg = getForegroundPackage(usageStatsManager)
                    if (currentForegroundPkg != null &&
                        currentForegroundPkg != packageName &&
                        !BlockCooldownTracker.isOverlayCurrentlyVisible &&
                        !BlockCooldownTracker.isTemporarilyUnlocked(currentForegroundPkg)
                    ) {
                        val now = System.currentTimeMillis()
                        if (now - lastTodayAppsRefreshMs > 12_000L) {
                            lastTodayAppsRefreshMs = now
                            val todayApps = usageRepo.getTodayAppUsageList()
                            cachedTodayMinutes = todayApps.associate { it.packageName to (it.appName to it.totalMinutes) }
                        }

                        val (cachedName, todayMinutes) = cachedTodayMinutes[currentForegroundPkg]
                            ?: (currentForegroundPkg.substringAfterLast('.') to 0L)

                        // Skip full-block override if YouTube is in Study Mode (Accessibility handles Study Mode/Shorts)
                        val ytMode = prefs.youTubeMode.first()
                        val skipYouTubeFullBlock = (currentForegroundPkg == "com.google.android.youtube" && ytMode != SpecialAppMode.BLOCK)

                        if (!skipYouTubeFullBlock) {
                            val (isBlocked, reason) = blockingRepo.isPackageBlockedNow(
                                currentForegroundPkg,
                                todayMinutes
                            )
                            if (isBlocked && BlockCooldownTracker.tryAcquireBlockSlot("app_$currentForegroundPkg", 1800L)) {
                                usageRepo.recordBlockEvent(currentForegroundPkg)
                                if (Settings.canDrawOverlays(this@AppBlockerForegroundService)) {
                                    launchBlockOverlay(
                                        pkg = currentForegroundPkg,
                                        name = cachedName,
                                        reason = reason ?: "$cachedName is blocked by FocusGuard"
                                    )
                                }
                            }
                        }
                    }
                } catch (_: Exception) {
                }
                delay(1000)
            }
        }
    }

    private fun getForegroundPackage(usageStatsManager: UsageStatsManager?): String? {
        if (usageStatsManager == null) return null
        val now = System.currentTimeMillis()
        val events = usageStatsManager.queryEvents(now - 3500, now)
        val event = UsageEvents.Event()
        var lastPkg: String? = null

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            ) {
                lastPkg = event.packageName
            }
        }
        return lastPkg
    }

    private fun launchBlockOverlay(pkg: String, name: String, reason: String) {
        val intent = Intent(this, BlockOverlayActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            putExtra(BlockOverlayActivity.EXTRA_PACKAGE_NAME, pkg)
            putExtra(BlockOverlayActivity.EXTRA_APP_NAME, name)
            putExtra(BlockOverlayActivity.EXTRA_BLOCK_REASON, reason)
            putExtra(BlockOverlayActivity.EXTRA_IS_YOUTUBE, pkg == "com.google.android.youtube")
        }
        runCatching { startActivity(intent) }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "FocusGuard Shield Status",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows active distraction blocking and focus protection status."
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildServiceNotification(title: String, content: String): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(content)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        monitorJob?.cancel()
        serviceScope.cancel()
    }

    companion object {
        const val CHANNEL_ID = "focusguard_blocker_channel"
        const val NOTIFICATION_ID = 1001

        fun start(context: Context) {
            val intent = Intent(context, AppBlockerForegroundService::class.java)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (_: Exception) {
                runCatching { context.startService(intent) }
            }
        }
    }
}
