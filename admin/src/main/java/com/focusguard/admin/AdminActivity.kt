package com.focusguard.admin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.UUID

private val AdminBg = Color(0xFF070907)
private val AdminCard = Color(0xFF121613)
private val AdminBorder = Color(0xFF232B24)
private val AdminGreen = Color(0xFF7EE73C)
private val AdminGold = Color(0xFFFFD02F)
private val AdminRed = Color(0xFFFF5A5A)
private val AdminMuted = Color(0xFF8C968E)

class AdminActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = AdminRepository(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = AdminGreen, background = AdminBg, surface = AdminCard)) {
                var unlocked by remember { mutableStateOf(false) }
                if (!unlocked) {
                    AdminPasscodeLockScreen(onUnlocked = { unlocked = true })
                } else {
                    AdminDashboardScreen(repo = repo, onLock = { unlocked = false })
                }
            }
        }
    }
}

@Composable
private fun AdminPasscodeLockScreen(onUnlocked: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AdminBg)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = Color(0xFF182A14),
            border = BorderStroke(1.dp, AdminGreen.copy(alpha = 0.5f)),
            modifier = Modifier.size(76.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.AdminPanelSettings, null, tint = AdminGreen, modifier = Modifier.size(38.dp))
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text("FocusGuard Admin", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
        Text("Enter Admin Passcode to control JSON Database", color = AdminMuted, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(22.dp))

        OutlinedTextField(
            value = pin,
            onValueChange = {
                pin = it.filter { ch -> ch.isDigit() }.take(8)
                error = false
                if (pin == "2010") onUnlocked()
            },
            label = { Text("Passcode", color = AdminMuted) },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = AdminGreen,
                unfocusedBorderColor = AdminBorder
            ),
            modifier = Modifier.fillMaxWidth(0.75f)
        )
        if (error) {
            Spacer(modifier = Modifier.height(6.dp))
            Text("Incorrect passcode!", color = AdminRed, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(16.dp))
        // Numeric Quick Keypad
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("C", "0", "OK")).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(vertical = 5.dp)) {
                row.forEach { key ->
                    Surface(
                        shape = CircleShape,
                        color = AdminCard,
                        border = BorderStroke(1.dp, AdminBorder),
                        modifier = Modifier
                            .size(64.dp)
                            .clickable {
                                when (key) {
                                    "C" -> { pin = ""; error = false }
                                    "OK" -> if (pin == "2010") onUnlocked() else error = true
                                    else -> {
                                        if (pin.length < 8) pin += key
                                        error = false
                                        if (pin == "2010") onUnlocked()
                                    }
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = key,
                                color = if (key == "OK") AdminGreen else Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminDashboardScreen(repo: AdminRepository, onLock: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var config by remember { mutableStateOf(FocusGuardAdminConfig()) }
    var endpointUrl by remember { mutableStateOf("") }
    var authToken by remember { mutableStateOf("") }
    var statusBanner by remember { mutableStateOf("Local JSON DB ready") }
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddUserDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val (u, t) = repo.loadEndpoint()
        endpointUrl = u
        authToken = t
        config = repo.loadLocalConfig()
    }

    val tabs = listOf("Overview & Sync", "Banners & Defaults", "Feature Flags", "Blocking Rules", "Exam Overrides", "Users & Raw JSON")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AdminBg)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("FocusGuard Admin", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text(statusBanner, color = AdminGreen, fontSize = 11.sp)
            }
            Row {
                IconButton(onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("FocusGuard JSON", config.toJsonString()))
                    Toast.makeText(context, "JSON copied to clipboard", Toast.LENGTH_SHORT).show()
                }) {
                    Icon(Icons.Default.ContentCopy, "Copy JSON", tint = Color.White)
                }
                IconButton(onClick = onLock) {
                    Icon(Icons.Default.Lock, "Lock", tint = AdminGold)
                }
            }
        }

        // Scrollable Tab Strip
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(tabs) { idx, title ->
                val sel = selectedTab == idx
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (sel) AdminGreen else AdminCard,
                    border = BorderStroke(1.dp, if (sel) AdminGreen else AdminBorder),
                    modifier = Modifier.clickable { selectedTab = idx }
                ) {
                    Text(
                        text = title,
                        color = if (sel) Color.Black else Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Quick Action Save / Push Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    scope.launch {
                        repo.saveEndpoint(endpointUrl, authToken)
                        config = repo.saveLocalConfig(config)
                        statusBanner = "Saved locally & Documents/FocusGuard/focusguard_db.json"
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = AdminCard),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Save, null, tint = AdminGreen, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save", color = Color.White, fontSize = 12.sp)
            }
            Button(
                onClick = {
                    scope.launch {
                        repo.saveEndpoint(endpointUrl, authToken)
                        statusBanner = "Pulling JSON..."
                        repo.pullFromRemote(endpointUrl, authToken).onSuccess {
                            config = it
                            statusBanner = "Pulled JSON (${it.users.size} users)"
                        }.onFailure {
                            statusBanner = "Pull error: ${it.message}"
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A2B2E)),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.CloudDownload, null, tint = Color(0xFF56D4FF), modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pull", color = Color.White, fontSize = 12.sp)
            }
            Button(
                onClick = {
                    scope.launch {
                        repo.saveEndpoint(endpointUrl, authToken)
                        statusBanner = "Pushing JSON..."
                        repo.pushToRemote(endpointUrl, authToken, config).onSuccess {
                            config = it
                            statusBanner = "Pushed live JSON to Cloud!"
                        }.onFailure {
                            statusBanner = it.message ?: "Push failed"
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = AdminGreen),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.CloudUpload, null, tint = Color.Black, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Push Live", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }

        // Content Body
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    item {
                        AdminSectionCard("Cloud JSON Database Endpoint") {
                            AdminTextField("Firebase RTDB / REST JSON URL", endpointUrl) { endpointUrl = it }
                            Spacer(modifier = Modifier.height(8.dp))
                            AdminTextField("Optional Bearer / Auth Token", authToken) { authToken = it }
                        }
                    }
                    item {
                        AdminSectionCard("App Health & Kill Switch") {
                            AdminSwitchRow("Maintenance Mode (Lock App)", config.maintenanceMode) {
                                config = config.copy(maintenanceMode = it)
                            }
                            AdminTextField("Maintenance Message", config.maintenanceMessage) {
                                config = config.copy(maintenanceMessage = it)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            AdminTextField("Minimum Version Code", config.minVersionCode.toString()) {
                                config = config.copy(minVersionCode = it.toIntOrNull() ?: config.minVersionCode)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            AdminTextField("Force Update APK URL", config.forceUpdateUrl) {
                                config = config.copy(forceUpdateUrl = it)
                            }
                        }
                    }
                    item {
                        AdminSectionCard("Live Telemetry Summary") {
                            Text("Registered Users in JSON: ${config.users.size}", color = Color.White, fontSize = 14.sp)
                            Text("Banned Users: ${config.users.count { it.isBanned }}", color = AdminRed, fontSize = 14.sp)
                            Text("Exam Overrides Configured: ${config.examOverrides.size}", color = AdminGreen, fontSize = 14.sp)
                        }
                    }
                }

                1 -> {
                    item {
                        AdminSectionCard("Home Dashboard Banner") {
                            AdminSwitchRow("Show Banner", config.bannerEnabled) { config = config.copy(bannerEnabled = it) }
                            AdminTextField("Banner Title", config.bannerTitle) { config = config.copy(bannerTitle = it) }
                            Spacer(modifier = Modifier.height(8.dp))
                            AdminTextField("Banner Subtitle", config.bannerSubtitle) { config = config.copy(bannerSubtitle = it) }
                        }
                    }
                    item {
                        AdminSectionCard("Global Announcement Card") {
                            AdminSwitchRow("Enable Announcement", config.announcementEnabled) { config = config.copy(announcementEnabled = it) }
                            AdminTextField("Announcement Title", config.announcementTitle) { config = config.copy(announcementTitle = it) }
                            Spacer(modifier = Modifier.height(8.dp))
                            AdminTextField("Announcement Message", config.announcementMessage) { config = config.copy(announcementMessage = it) }
                        }
                    }
                    item {
                        AdminSectionCard("Default Timer & Live Study Cohort") {
                            AdminTextField("Default Daily Goal (minutes)", config.defaultDailyGoalMinutes.toString()) {
                                config = config.copy(defaultDailyGoalMinutes = it.toIntOrNull() ?: 240)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            AdminTextField("Default Pomodoro Work (minutes)", config.defaultPomodoroMinutes.toString()) {
                                config = config.copy(defaultPomodoroMinutes = it.toIntOrNull() ?: 25)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            AdminTextField("Live Base Focusing Count", config.liveBaseStudentsCount.toString()) {
                                config = config.copy(liveBaseStudentsCount = it.toIntOrNull() ?: 3840)
                            }
                        }
                    }
                }

                2 -> {
                    item {
                        AdminSectionCard("Remote Feature Flags (12 Controls)") {
                            AdminSwitchRow("Guardy Spoken Voice", config.voiceEnabled) { config = config.copy(voiceEnabled = it) }
                            AdminSwitchRow("Sound Effects (WAV Chimes)", config.sfxEnabled) { config = config.copy(sfxEnabled = it) }
                            AdminSwitchRow("Haptic Feedback", config.hapticsEnabled) { config = config.copy(hapticsEnabled = it) }
                            AdminSwitchRow("Exam Student Studying Animations", config.examAnimationsEnabled) { config = config.copy(examAnimationsEnabled = it) }
                            AdminSwitchRow("YouTube Study Mode", config.youtubeStudyModeEnabled) { config = config.copy(youtubeStudyModeEnabled = it) }
                            AdminSwitchRow("Browser Study Mode", config.browserStudyModeEnabled) { config = config.copy(browserStudyModeEnabled = it) }
                            AdminSwitchRow("Ultra Focus Mode", config.ultraFocusEnabled) { config = config.copy(ultraFocusEnabled = it) }
                            AdminSwitchRow("Floating Overlay Timer Pill", config.floatingPillEnabled) { config = config.copy(floatingPillEnabled = it) }
                            AdminSwitchRow("Live Focusing Counter", config.liveCounterEnabled) { config = config.copy(liveCounterEnabled = it) }
                            AdminSwitchRow("Require Sign Up / Login on Onboarding", config.authRequiredOnOnboarding) { config = config.copy(authRequiredOnOnboarding = it) }
                            AdminSwitchRow("Revision Flashcards", config.flashcardsEnabled) { config = config.copy(flashcardsEnabled = it) }
                            AdminSwitchRow("Breathing Reset Tool", config.breathingResetEnabled) { config = config.copy(breathingResetEnabled = it) }
                        }
                    }
                }

                3 -> {
                    item {
                        AdminSectionCard("Global Blocking & Study Mode Rules") {
                            AdminTextField("Global Blocked Packages CSV", config.globalBlockedPackagesCsv) {
                                config = config.copy(globalBlockedPackagesCsv = it)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            AdminTextField("Global Blocked Domains CSV", config.globalBlockedDomainsCsv) {
                                config = config.copy(globalBlockedDomainsCsv = it)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            AdminTextField("YouTube Study Mode Keywords CSV", config.youtubeStudyKeywordsCsv) {
                                config = config.copy(youtubeStudyKeywordsCsv = it)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            AdminTextField("Browser Study Mode Allowed Domains CSV", config.browserStudyDomainsCsv) {
                                config = config.copy(browserStudyDomainsCsv = it)
                            }
                        }
                    }
                }

                4 -> {
                    item {
                        val examIds = listOf("NEET", "IIT JEE", "UPSC", "Class 10", "Class 12", "Banking & SSC", "GATE / CAT", "College / Coding")
                        var activeExam by remember { mutableStateOf("NEET") }
                        val cur = config.examOverrides[activeExam] ?: AdminExamOverride(activeExam, "24,06,079", "64,121", "2.7%", "")

                        AdminSectionCard("Exam Stats & Funnel Override") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                itemsIndexed(examIds) { _, id ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (activeExam == id) AdminGreen else Color(0xFF1D231E),
                                        modifier = Modifier.clickable { activeExam = id }
                                    ) {
                                        Text(
                                            text = id,
                                            color = if (activeExam == id) Color.Black else Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            AdminTextField("Aspirants Label", cur.aspirantsFormatted) { v ->
                                val map = config.examOverrides.toMutableMap()
                                map[activeExam] = cur.copy(aspirantsFormatted = v)
                                config = config.copy(examOverrides = map)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            AdminTextField("Seats / Top Target Label", cur.seatsFormatted) { v ->
                                val map = config.examOverrides.toMutableMap()
                                map[activeExam] = cur.copy(seatsFormatted = v)
                                config = config.copy(examOverrides = map)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            AdminTextField("Selection %", cur.selectionPercent) { v ->
                                val map = config.examOverrides.toMutableMap()
                                map[activeExam] = cur.copy(selectionPercent = v)
                                config = config.copy(examOverrides = map)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            AdminTextField("Custom Tip", cur.customMessage) { v ->
                                val map = config.examOverrides.toMutableMap()
                                map[activeExam] = cur.copy(customMessage = v)
                                config = config.copy(examOverrides = map)
                            }
                        }
                    }
                }

                5 -> {
                    item {
                        AdminSectionCard("Registered Users (${config.users.size})") {
                            Button(
                                onClick = { showAddUserDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = AdminGreen)
                            ) {
                                Icon(Icons.Default.PersonAdd, null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add User to JSON DB", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            if (config.users.isEmpty()) {
                                Text("No users in JSON DB yet. Pull from Cloud or Add User.", color = AdminMuted, fontSize = 12.sp)
                            } else {
                                config.users.forEachIndexed { index, user ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF191E1A),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${user.name} (${user.exam})",
                                                    color = if (user.isBanned) AdminRed else Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp
                                                )
                                                Text("${user.email} • ${user.phone}", color = AdminMuted, fontSize = 11.sp)
                                                if (user.isBanned) {
                                                    Text("BANNED", color = AdminRed, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                            IconButton(onClick = {
                                                val list = config.users.toMutableList()
                                                list[index] = user.copy(isBanned = !user.isBanned)
                                                config = config.copy(users = list)
                                            }) {
                                                Icon(
                                                    imageVector = if (user.isBanned) Icons.Default.Warning else Icons.Default.Block,
                                                    contentDescription = "Ban/Unban",
                                                    tint = if (user.isBanned) AdminGreen else AdminGold
                                                )
                                            }
                                            IconButton(onClick = {
                                                val list = config.users.toMutableList()
                                                list.removeAt(index)
                                                config = config.copy(users = list)
                                            }) {
                                                Icon(Icons.Default.Delete, "Delete", tint = AdminRed)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        var rawText by remember(config.updatedAt) { mutableStateOf(config.toJsonString()) }
                        AdminSectionCard("Raw JSON Database Editor") {
                            OutlinedTextField(
                                value = rawText,
                                onValueChange = { rawText = it },
                                textStyle = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    color = AdminGreen,
                                    fontSize = 11.sp
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(260.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        runCatching { FocusGuardAdminConfig.fromJsonString(rawText) }
                                            .onSuccess {
                                                config = it
                                                statusBanner = "Applied Raw JSON!"
                                            }
                                            .onFailure {
                                                statusBanner = "JSON Error: ${it.message}"
                                            }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = AdminGreen),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Apply JSON", color = Color.Black, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = {
                                        config = FocusGuardAdminConfig()
                                        rawText = config.toJsonString()
                                        statusBanner = "Reset JSON to defaults"
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2B1818)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Reset Defaults", color = AdminRed, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(30.dp)) }
        }
    }

    if (showAddUserDialog) {
        var uName by remember { mutableStateOf("") }
        var uEmail by remember { mutableStateOf("") }
        var uPhone by remember { mutableStateOf("") }
        var uPass by remember { mutableStateOf("") }
        var uExam by remember { mutableStateOf("NEET") }

        AlertDialog(
            onDismissRequest = { showAddUserDialog = false },
            containerColor = AdminCard,
            title = { Text("Add User to JSON DB", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminTextField("Name", uName) { uName = it }
                    AdminTextField("Email", uEmail) { uEmail = it }
                    AdminTextField("Phone", uPhone) { uPhone = it }
                    AdminTextField("Password", uPass) { uPass = it }
                    AdminTextField("Exam (NEET / JEE / UPSC...)", uExam) { uExam = it }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (uName.isNotBlank() && uEmail.isNotBlank() && uPass.isNotBlank()) {
                        val rec = AdminUserRecord(
                            id = UUID.randomUUID().toString().take(10),
                            name = uName.trim(),
                            email = uEmail.trim().lowercase(),
                            phone = uPhone.trim(),
                            passwordHash = FocusGuardAdminConfig.sha256(uPass),
                            exam = uExam.ifBlank { "General" },
                            createdAt = System.currentTimeMillis()
                        )
                        config = config.copy(users = config.users + rec)
                        showAddUserDialog = false
                    }
                }) {
                    Text("Add", color = AdminGreen, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddUserDialog = false }) {
                    Text("Cancel", color = AdminMuted)
                }
            }
        )
    }
}

@Composable
private fun AdminSectionCard(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = AdminCard,
        border = BorderStroke(1.dp, AdminBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, color = AdminGreen, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun AdminTextField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = AdminMuted, fontSize = 11.sp) },
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = AdminGreen,
            unfocusedBorderColor = AdminBorder
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun AdminSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = AdminGreen)
        )
    }
}
