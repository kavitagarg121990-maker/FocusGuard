package com.focusguard.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.focusguard.app.FocusGuardApp
import com.focusguard.app.MainActivity
import com.focusguard.app.data.local.entity.ShortContentRuleEntity
import com.focusguard.app.data.repository.SpecialAppMode
import com.focusguard.app.ui.overlay.BlockOverlayActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * FocusAccessibilityService (v4.0 Hardened)
 *
 * Real-time zero-latency enforcement for:
 * 1. Blocked apps (global toggles, active schedules, daily usage limits, active focus session blocks)
 * 2. Ultra Focus -> Block Home Screen (snaps back to Active Focus Screen if launcher is opened)
 * 3. Strict Mode tamper guard (prevents disabling FocusGuard in System Settings)
 * 4. Precision Short-Form Video blocking (YouTube Shorts, Reels, Spotlight) WITHOUT false-triggering Home feeds
 * 5. YouTube Study Mode & Browser Study Mode (allows educational channels/sites, blocks distractions)
 */
class FocusAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    @Volatile private var activeRules: List<ShortContentRuleEntity> = emptyList()
    @Volatile private var blockedDomains: List<String> = emptyList()
    @Volatile private var blockedPackages: Set<String> = emptySet()
    @Volatile private var whitelistPackages: Set<String> = emptySet()
    @Volatile private var isStrictModeActive = false
    @Volatile private var ultraStrict = true
    @Volatile private var ultraYtStudy = true
    @Volatile private var ultraBlockHome = false
    @Volatile private var youTubeMode = SpecialAppMode.STUDY_MODE
    @Volatile private var browserMode = SpecialAppMode.STUDY_MODE
    @Volatile private var ytStudyKeywords: List<String> = emptyList()
    @Volatile private var browserStudyDomains: List<String> = emptyList()

    private var lastShortsCheckAt = 0L
    private var lastStudyCheckAt = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.i(TAG, "FocusAccessibilityService connected.")

        val app = application as? FocusGuardApp ?: return
        val prefs = app.preferencesRepository

        serviceScope.launch {
            app.database.shortContentRuleDao().getActiveRules().collect { rules ->
                activeRules = rules
            }
        }
        serviceScope.launch {
            app.database.appRuleDao().getAllRules().collect { rules ->
                blockedPackages = rules.filter { it.isBlocked }.map { it.packageName }.toSet()
            }
        }
        serviceScope.launch {
            prefs.whitelistPackages.collect { wl -> whitelistPackages = wl }
        }
        serviceScope.launch {
            prefs.blockedDomains.collect { domains -> blockedDomains = domains }
        }
        serviceScope.launch {
            prefs.isStrictModeEnabled.collect { strict -> isStrictModeActive = strict }
        }
        serviceScope.launch {
            prefs.isUltraFocusStrict.collect { v -> ultraStrict = v }
        }
        serviceScope.launch {
            prefs.isUltraFocusYtStudy.collect { v -> ultraYtStudy = v }
        }
        serviceScope.launch {
            prefs.isUltraFocusBlockHomeScreen.collect { v -> ultraBlockHome = v }
        }
        serviceScope.launch {
            prefs.youTubeMode.collect { mode -> youTubeMode = mode }
        }
        serviceScope.launch {
            prefs.browserMode.collect { mode -> browserMode = mode }
        }
        serviceScope.launch {
            prefs.youTubeStudyKeywords.collect { kw -> ytStudyKeywords = kw }
        }
        serviceScope.launch {
            prefs.browserStudyDomains.collect { dom -> browserStudyDomains = dom }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val eventType = event.eventType
        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) {
            return
        }

        val root = try { rootInActiveWindow } catch (_: Exception) { null }
        val pkg = root?.packageName?.toString() ?: event.packageName?.toString() ?: return
        if (pkg == applicationContext.packageName) return
        if (BlockCooldownTracker.isOverlayCurrentlyVisible) return
        if (BlockCooldownTracker.isTemporarilyUnlocked(pkg)) return

        val timer = FocusTimerManager.timerState.value
        val isFocusSessionActive = timer.isRunning && !timer.isPaused
        val isStrictNow = isStrictModeActive || (isFocusSessionActive && timer.isUltraFocus && ultraStrict)

        // 1. Ultra Focus: Block Home Screen (snap back to active focus session)
        if (isFocusSessionActive && timer.isUltraFocus && ultraBlockHome && isLauncherPackage(pkg)) {
            if (BlockCooldownTracker.tryAcquireBlockSlot("home_lock", 1400L)) {
                val intent = Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra("open_active_focus", true)
                }
                runCatching { startActivity(intent) }
            }
            return
        }

        // 2. Strict Mode Protection against disabling FocusGuard
        if (isStrictNow && isTamperAttempt(pkg, event, root)) {
            if (BlockCooldownTracker.tryAcquireBlockSlot("strict_settings", 1200L)) {
                performGlobalAction(GLOBAL_ACTION_BACK)
                showBlockOverlay(
                    packageName = pkg,
                    appName = "System Settings",
                    reason = "Strict Mode Active: FocusGuard settings cannot be changed until your focus timer ends.",
                    isStrict = true
                )
            }
            return
        }

        if (whitelistPackages.contains(pkg)) return

        // 3. Special Handling for YouTube (Block completely / Study Mode / Allow)
        if (pkg == YOUTUBE_PKG) {
            handleYouTubeEvent(eventType, root, isFocusSessionActive, timer.isUltraFocus)
            return
        }

        // 4. Special Handling for Browsers (Block completely / Study Mode / Domain Block)
        if (isBrowserPackage(pkg)) {
            if (browserMode == SpecialAppMode.BLOCK && (blockedPackages.contains(pkg) || isFocusSessionActive)) {
                triggerAppBlock(pkg, "Browser is blocked during focus", isStrictNow)
                return
            }
            if (root != null) {
                checkBrowserUrlBar(root, pkg, isFocusSessionActive, isStrictNow)
            }
            return
        }

        // 5. Direct Blocked Apps (global block rule)
        if (blockedPackages.contains(pkg)) {
            triggerAppBlock(
                pkg = pkg,
                reason = if (isFocusSessionActive) "Blocked during your focus session" else "Blocked by your FocusGuard rules",
                isStrict = isStrictNow
            )
            return
        }

        // 6. Active Schedule Check (async so Accessibility thread never stalls)
        if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val app = application as? FocusGuardApp ?: return
            serviceScope.launch {
                val scheduleReason = app.appBlockingRepository.getActiveScheduleReasonForPackage(pkg)
                if (scheduleReason != null) {
                    triggerAppBlock(pkg, scheduleReason, isStrictNow)
                }
            }
        }

        // 7. Short-Form Video Interception (Instagram Reels, Facebook Reels, Snapchat Spotlight, TikTok)
        val now = System.currentTimeMillis()
        if (now - lastShortsCheckAt >= 450L && root != null) {
            lastShortsCheckAt = now
            val matchingRules = activeRules.filter { it.packageName == pkg }
            for (rule in matchingRules) {
                if (isShortFormActiveOnScreen(root, rule)) {
                    if (BlockCooldownTracker.tryAcquireBlockSlot("shorts_${rule.id}", 1500L)) {
                        performGlobalAction(GLOBAL_ACTION_BACK)
                        recordBlockStat(rule.packageName)
                        showBlockOverlay(
                            packageName = rule.packageName,
                            appName = rule.displayName,
                            reason = "${rule.displayName} blocked — stay focused on your goals.",
                            isStrict = isStrictNow
                        )
                    }
                    break
                }
            }
        }
    }

    private fun handleYouTubeEvent(
        eventType: Int,
        root: AccessibilityNodeInfo?,
        isFocusSessionActive: Boolean,
        isUltraFocus: Boolean
    ) {
        val effectiveYtMode = when {
            blockedPackages.contains(YOUTUBE_PKG) && youTubeMode == SpecialAppMode.BLOCK -> SpecialAppMode.BLOCK
            isFocusSessionActive && isUltraFocus && ultraYtStudy -> SpecialAppMode.STUDY_MODE
            else -> youTubeMode
        }

        // A. Full YouTube Block
        if (effectiveYtMode == SpecialAppMode.BLOCK && (blockedPackages.contains(YOUTUBE_PKG) || isFocusSessionActive)) {
            triggerAppBlock(
                pkg = YOUTUBE_PKG,
                reason = "YouTube is blocked during focus",
                isStrict = isStrictModeActive || (isFocusSessionActive && isUltraFocus && ultraStrict)
            )
            return
        }

        if (root == null) return
        val now = System.currentTimeMillis()

        // B. Shorts Blocker (if YouTube Shorts rule enabled OR Study Mode active)
        val shortsRule = activeRules.firstOrNull { it.packageName == YOUTUBE_PKG }
        val shouldBlockShorts = (shortsRule != null) || (effectiveYtMode == SpecialAppMode.STUDY_MODE)
        if (shouldBlockShorts && now - lastShortsCheckAt >= 400L) {
            lastShortsCheckAt = now
            if (isYouTubeShortsPlayerActive(root)) {
                if (BlockCooldownTracker.tryAcquireBlockSlot("yt_shorts", 1400L)) {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    recordBlockStat(YOUTUBE_PKG)
                    showBlockOverlay(
                        packageName = YOUTUBE_PKG,
                        appName = "YouTube Shorts",
                        reason = "YouTube Shorts blocked — watch full study lectures instead.",
                        isStrict = false,
                        isYouTube = true
                    )
                }
                return
            }
        }

        // C. Study Mode Video/Channel Check (when a non-Shorts video is actively playing in watch screen)
        if (effectiveYtMode == SpecialAppMode.STUDY_MODE &&
            (isFocusSessionActive || blockedPackages.contains(YOUTUBE_PKG)) &&
            now - lastStudyCheckAt >= 900L
        ) {
            lastStudyCheckAt = now
            val watchMetadata = extractYouTubeWatchTitleAndChannel(root)
            if (watchMetadata != null) {
                val combined = watchMetadata.lowercase()
                val keywords = ytStudyKeywords.ifEmpty {
                    com.focusguard.app.data.repository.PreferencesRepository.DEFAULT_YT_STUDY_KEYWORDS
                }
                val isEducational = keywords.any { kw -> combined.contains(kw) }
                if (!isEducational && BlockCooldownTracker.tryAcquireBlockSlot("yt_study_mode", 2000L)) {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    recordBlockStat(YOUTUBE_PKG)
                    showBlockOverlay(
                        packageName = YOUTUBE_PKG,
                        appName = "YouTube Study Mode",
                        reason = "Non-study video paused. Allowed keywords: PW, Unacademy, NCERT, NEET, JEE, UPSC, Coding.",
                        isStrict = isStrictModeActive,
                        isYouTube = true
                    )
                }
            }
        }
    }

    /**
     * Only returns true when the actual Shorts vertical player is open OR the Shorts bottom tab is actively selected.
     * Prevents false positives when a Shorts shelf thumbnail merely exists on the Home screen.
     */
    private fun isYouTubeShortsPlayerActive(root: AccessibilityNodeInfo): Boolean {
        return traverseNodes(root, maxDepth = 18) { node ->
            val id = node.viewIdResourceName?.lowercase() ?: ""
            val desc = node.contentDescription?.toString()?.lowercase() ?: ""
            when {
                id.contains("reel_watch_fragment") ||
                    id.contains("reel_recycler") ||
                    id.contains("shorts_video_player") ||
                    id.contains("shorts_player") -> true
                (desc == "shorts" || desc.startsWith("shorts,")) && node.isSelected -> true
                else -> false
            }
        }
    }

    /**
     * Checks if YouTube's main video watch player is currently open and extracts visible title/channel text.
     * Returns null when browsing Home/Search/Subscriptions so users can search for lectures.
     */
    private fun extractYouTubeWatchTitleAndChannel(root: AccessibilityNodeInfo): String? {
        var hasWatchPlayer = false
        val collectedTexts = StringBuilder()

        fun scan(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 18) return
            val id = node.viewIdResourceName?.lowercase() ?: ""
            if (id.contains("watch_player") || id.contains("player_view") || id.contains("video_metadata")) {
                hasWatchPlayer = true
            }
            if (id.contains("title") || id.contains("channel") || id.contains("owner") || id.contains("video_title")) {
                node.text?.toString()?.let { t ->
                    if (t.length in 3..140) collectedTexts.append(' ').append(t)
                }
            }
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                scan(child, depth + 1)
                child.recycle()
            }
        }
        scan(root, 0)
        if (!hasWatchPlayer) return null
        val result = collectedTexts.toString().trim()
        return if (result.length >= 4) result else null
    }

    private fun isShortFormActiveOnScreen(root: AccessibilityNodeInfo, rule: ShortContentRuleEntity): Boolean {
        val resourceIds = rule.targetResourceIdsCsv.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        val contentDescs = rule.targetContentDescriptionsCsv.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }

        return traverseNodes(root, maxDepth = 20) { node ->
            val viewId = node.viewIdResourceName?.lowercase() ?: ""
            val desc = node.contentDescription?.toString()?.lowercase() ?: ""

            // Only match full viewer containers unconditionally, or tabs only when selected
            val idMatch = resourceIds.any { target ->
                if (!viewId.contains(target)) false
                else if (target.contains("tab")) node.isSelected
                else true
            }
            val descMatch = contentDescs.any { target ->
                (desc == target || desc == "$target tab") && node.isSelected
            }
            idMatch || descMatch
        }
    }

    private fun checkBrowserUrlBar(
        root: AccessibilityNodeInfo,
        browserPackage: String,
        isFocusSessionActive: Boolean,
        isStrictNow: Boolean
    ) {
        val urlNode = findUrlBarNode(root) ?: return
        val urlText = urlNode.text?.toString()?.lowercase()?.trim() ?: return
        if (urlText.isBlank() || !urlText.contains(".")) return

        // 1. Always block explicitly blocked domains
        for (domain in blockedDomains) {
            if (urlText.contains(domain.lowercase())) {
                if (BlockCooldownTracker.tryAcquireBlockSlot("web_$domain", 1500L)) {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    recordBlockStat(browserPackage)
                    showBlockOverlay(
                        packageName = browserPackage,
                        appName = "Web Browser",
                        reason = "Access to $domain is blocked by your FocusGuard rules.",
                        isStrict = isStrictNow
                    )
                }
                return
            }
        }

        // 2. Browser Study Mode during focus
        if (browserMode == SpecialAppMode.STUDY_MODE && isFocusSessionActive) {
            val allowed = browserStudyDomains.ifEmpty {
                com.focusguard.app.data.repository.PreferencesRepository.DEFAULT_BROWSER_STUDY_DOMAINS
            }
            val isStudySite = allowed.any { urlText.contains(it) } ||
                urlText.contains("google.com/search") ||
                urlText.contains("scholar.google")
            if (!isStudySite && BlockCooldownTracker.tryAcquireBlockSlot("web_study", 1800L)) {
                performGlobalAction(GLOBAL_ACTION_BACK)
                recordBlockStat(browserPackage)
                showBlockOverlay(
                    packageName = browserPackage,
                    appName = "Browser Study Mode",
                    reason = "Only study sites (NCERT, Khan Academy, PW, Wikipedia, GitHub) are allowed during focus.",
                    isStrict = isStrictNow
                )
            }
        }
    }

    private fun triggerAppBlock(pkg: String, reason: String, isStrict: Boolean) {
        if (!BlockCooldownTracker.tryAcquireBlockSlot("app_$pkg", 1400L)) return
        performGlobalAction(GLOBAL_ACTION_HOME)
        recordBlockStat(pkg)
        val label = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (_: Exception) {
            pkg.substringAfterLast('.')
        }
        showBlockOverlay(
            packageName = pkg,
            appName = label,
            reason = reason,
            isStrict = isStrict,
            isYouTube = (pkg == YOUTUBE_PKG)
        )
    }

    private fun recordBlockStat(pkg: String) {
        val app = application as? FocusGuardApp ?: return
        serviceScope.launch {
            app.usageStatsRepository.recordBlockEvent(pkg)
        }
    }

    private fun findUrlBarNode(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        val id = node.viewIdResourceName?.lowercase() ?: ""
        if (id.contains("url_bar") || id.contains("search_box") || id.contains("location_bar") || id.contains("url_field")) {
            return node
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findUrlBarNode(child)
            if (found != null) return found
            child.recycle()
        }
        return null
    }

    private fun traverseNodes(
        node: AccessibilityNodeInfo?,
        depth: Int = 0,
        maxDepth: Int = 20,
        predicate: (AccessibilityNodeInfo) -> Boolean
    ): Boolean {
        if (node == null || depth > maxDepth) return false
        if (predicate(node)) return true
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val matched = traverseNodes(child, depth + 1, maxDepth, predicate)
            child.recycle()
            if (matched) return true
        }
        return false
    }

    private fun isTamperAttempt(
        packageName: String,
        event: AccessibilityEvent,
        root: AccessibilityNodeInfo?
    ): Boolean {
        if (packageName != "com.android.settings" && !packageName.contains("packageinstaller")) return false
        val className = event.className?.toString()?.lowercase() ?: ""
        val text = event.text.joinToString(" ").lowercase()
        if (text.contains("focusguard") || className.contains("deviceadmin")) return true
        if (root != null && (className.contains("accessibility") || text.contains("accessibility"))) {
            return traverseNodes(root, maxDepth = 10) { n ->
                val t = n.text?.toString()?.lowercase() ?: ""
                t.contains("focusguard") || t.contains("stop") || t.contains("uninstall")
            }
        }
        return false
    }

    private fun isLauncherPackage(pkg: String): Boolean {
        return pkg.contains("launcher") ||
            pkg == "com.miui.home" ||
            pkg == "com.oppo.launcher" ||
            pkg == "com.coloros.launcher" ||
            pkg == "com.android.launcher" ||
            pkg == "com.android.launcher3"
    }

    private fun isBrowserPackage(pkg: String): Boolean {
        return pkg.contains("chrome") ||
            pkg.contains("firefox") ||
            pkg.contains("browser") ||
            pkg.contains("opera") ||
            pkg.contains("brave") ||
            pkg.contains("edge")
    }

    private fun showBlockOverlay(
        packageName: String,
        appName: String,
        reason: String,
        isStrict: Boolean = false,
        isYouTube: Boolean = false
    ) {
        val intent = Intent(this, BlockOverlayActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            putExtra(BlockOverlayActivity.EXTRA_PACKAGE_NAME, packageName)
            putExtra(BlockOverlayActivity.EXTRA_APP_NAME, appName)
            putExtra(BlockOverlayActivity.EXTRA_BLOCK_REASON, reason)
            putExtra(BlockOverlayActivity.EXTRA_IS_STRICT, isStrict)
            putExtra(BlockOverlayActivity.EXTRA_IS_YOUTUBE, isYouTube)
        }
        runCatching { startActivity(intent) }
    }

    override fun onInterrupt() {
        Log.w(TAG, "FocusAccessibilityService interrupted.")
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    companion object {
        private const val TAG = "FocusAccessibility"
        private const val YOUTUBE_PKG = "com.google.android.youtube"
    }
}
