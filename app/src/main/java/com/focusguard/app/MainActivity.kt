package com.focusguard.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.focusguard.app.service.AppBlockerForegroundService
import com.focusguard.app.service.BlockCooldownTracker
import com.focusguard.app.service.FocusTimerManager
import com.focusguard.app.ui.navigation.FocusNavGraph
import com.focusguard.app.ui.theme.FocusGuardTheme

class MainActivity : ComponentActivity() {

    private var openActiveFocusRequest by mutableStateOf(false)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val status = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            if (status != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        openActiveFocusRequest = intent?.getBooleanExtra("open_active_focus", false) == true

        AppBlockerForegroundService.start(this)
        FocusTimerManager.restoreIfNeeded(this)

        val app = application as FocusGuardApp

        setContent {
            FocusGuardTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    FocusNavGraph(
                        preferencesRepository = app.preferencesRepository,
                        openActiveFocusRequest = openActiveFocusRequest,
                        onConsumedActiveFocusRequest = { openActiveFocusRequest = false }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra("open_active_focus", false)) {
            openActiveFocusRequest = true
        }
    }

    override fun onResume() {
        super.onResume()
        BlockCooldownTracker.isFocusGuardForeground = true
    }

    override fun onPause() {
        super.onPause()
        BlockCooldownTracker.isFocusGuardForeground = false
    }
}
