package com.focusguard.app.ui.overlay

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.lifecycleScope
import com.focusguard.app.FocusGuardApp
import com.focusguard.app.MainActivity
import com.focusguard.app.audio.FocusSfx
import com.focusguard.app.audio.HapticFeedbackHelper
import com.focusguard.app.data.repository.SpecialAppMode
import com.focusguard.app.service.BlockCooldownTracker
import com.focusguard.app.service.FocusTimerManager
import com.focusguard.app.ui.components.BreathingResetDialog
import com.focusguard.app.ui.components.FrictionWaitDialog
import com.focusguard.app.ui.components.MathUnlockChallengeDialog
import com.focusguard.app.ui.theme.AmoledBlack
import com.focusguard.app.ui.theme.CardBorderDark
import com.focusguard.app.ui.theme.CardDark
import com.focusguard.app.ui.theme.FocusGuardTheme
import com.focusguard.app.ui.theme.GuardGreen
import com.focusguard.app.ui.theme.GuardRed
import com.focusguard.app.ui.theme.TextMuted
import kotlinx.coroutines.launch

class BlockOverlayActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val packageName = intent.getStringExtra(EXTRA_PACKAGE_NAME) ?: "Distraction"
        val appName = intent.getStringExtra(EXTRA_APP_NAME) ?: "Blocked App"
        val reason = intent.getStringExtra(EXTRA_BLOCK_REASON) ?: "Stay focused on what matters today."
        val isStrict = intent.getBooleanExtra(EXTRA_IS_STRICT, false)
        val isYouTube = intent.getBooleanExtra(EXTRA_IS_YOUTUBE, packageName == "com.google.android.youtube")

        val app = application as? FocusGuardApp
        app?.sfxPlayer?.play(FocusSfx.ALERT)
        HapticFeedbackHelper.alert(this)
        app?.voiceEngine?.speakBlockReminder(appName)

        val appIconBitmap = runCatching {
            packageManager.getApplicationIcon(packageName).toBitmap(128, 128).asImageBitmap()
        }.getOrNull()

        setContent {
            FocusGuardTheme(darkTheme = true) {
                var showFrictionDialog by remember { mutableStateOf(false) }
                var showMathChallenge by remember { mutableStateOf(false) }
                var showBreathingReset by remember { mutableStateOf(false) }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = AmoledBlack
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Top Brand Pill
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.Shield, null, tint = GuardGreen, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "FocusGuard",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }

                        // Center Blocked App Icon + Message + YouTube Study Mode Card
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(contentAlignment = Alignment.BottomEnd) {
                                if (appIconBitmap != null) {
                                    Image(
                                        bitmap = appIconBitmap,
                                        contentDescription = appName,
                                        modifier = Modifier
                                            .size(84.dp)
                                            .clip(RoundedCornerShape(22.dp))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(84.dp)
                                            .background(Color(0xFF1E241E), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Shield, null, tint = GuardGreen, modifier = Modifier.size(42.dp))
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = GuardRed,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Block, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(22.dp))

                            Text(
                                text = "$appName is blocked\nduring focus",
                                color = Color.White,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                lineHeight = 31.sp
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = reason,
                                color = TextMuted,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 20.sp
                            )

                            if (isYouTube) {
                                Spacer(modifier = Modifier.height(26.dp))
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = CardDark,
                                    border = BorderStroke(1.dp, CardBorderDark),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            enableYouTubeStudyModeAndClose(app)
                                        }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "Want to study on YouTube?",
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "Enable Study Mode (block Shorts & non-study)",
                                                color = GuardGreen,
                                                fontWeight = FontWeight.Medium,
                                                fontSize = 12.sp
                                            )
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = null,
                                                tint = GuardGreen,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Bottom Stay in Focus CTA + Optional Friction Unlock
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { stayInFocus() },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = Color(0xFF0A0D0A)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                            ) {
                                Text(
                                    text = "Stay in Focus",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                            }

                            if (!isStrict) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    TextButton(onClick = { showBreathingReset = true }) {
                                        Text("Breathe 16s", color = GuardGreen, fontSize = 13.sp)
                                    }
                                    TextButton(onClick = { showFrictionDialog = true }) {
                                        Icon(Icons.Default.HourglassTop, null, tint = TextMuted, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Need 5 minutes?", color = TextMuted, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }

                    if (showBreathingReset) {
                        BreathingResetDialog(
                            onDismiss = { showBreathingReset = false },
                            onDone = {
                                showBreathingReset = false
                                stayInFocus()
                            }
                        )
                    }

                    if (showFrictionDialog) {
                        FrictionWaitDialog(
                            appName = appName,
                            totalSeconds = 5,
                            onDismiss = { showFrictionDialog = false },
                            onConfirmedUnlock = {
                                showFrictionDialog = false
                                showMathChallenge = true
                            }
                        )
                    }

                    if (showMathChallenge) {
                        MathUnlockChallengeDialog(
                            appName = appName,
                            onDismiss = { showMathChallenge = false },
                            onSolved = {
                                showMathChallenge = false
                                app?.sfxPlayer?.play(FocusSfx.UNLOCK)
                                BlockCooldownTracker.grantTemporaryUnlock(packageName, 5 * 60_000L)
                                finish()
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        BlockCooldownTracker.isOverlayCurrentlyVisible = true
    }

    override fun onPause() {
        super.onPause()
        BlockCooldownTracker.isOverlayCurrentlyVisible = false
    }

    override fun onDestroy() {
        super.onDestroy()
        BlockCooldownTracker.isOverlayCurrentlyVisible = false
    }

    private fun enableYouTubeStudyModeAndClose(app: FocusGuardApp?) {
        app?.let {
            lifecycleScope.launch {
                it.preferencesRepository.setYouTubeMode(SpecialAppMode.STUDY_MODE)
                it.appBlockingRepository.setAppBlocked("com.google.android.youtube", "YouTube", false)
            }
        }
        BlockCooldownTracker.grantTemporaryUnlock("com.google.android.youtube", 10_000L)
        finish()
    }

    private fun stayInFocus() {
        if (FocusTimerManager.timerState.value.isRunning) {
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra("open_active_focus", true)
            }
            runCatching { startActivity(intent) }
        } else {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            runCatching { startActivity(homeIntent) }
        }
        finish()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        stayInFocus()
    }

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_APP_NAME = "extra_app_name"
        const val EXTRA_BLOCK_REASON = "extra_block_reason"
        const val EXTRA_IS_STRICT = "extra_is_strict"
        const val EXTRA_IS_YOUTUBE = "extra_is_youtube"
    }
}
