package com.livescope.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.livescope.app.domain.ThemePreference
import com.livescope.app.recorder.ScreenRecordingService
import com.livescope.app.ui.LiveScopeApp
import com.livescope.app.ui.SettingsViewModel
import com.livescope.app.ui.theme.LiveScopeTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private var pendingIncludeMicrophone = false
    private var pendingLiveUsername by mutableStateOf<String?>(null)

    private val projectionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data
        if (result.resultCode == RESULT_OK && data != null) {
            ContextCompat.startForegroundService(
                this,
                ScreenRecordingService.startIntent(this, result.resultCode, data, pendingIncludeMicrophone)
            )
        }
    }

    private val microphonePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchProjectionRequest()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingLiveUsername = intent?.getStringExtra(EXTRA_LIVE_USERNAME)
        enableEdgeToEdge()
        setContent {
            val settingsViewModel: SettingsViewModel = hiltViewModel()
            val preferences by settingsViewModel.preferences.collectAsState()
            val darkTheme = when (preferences.theme) {
                ThemePreference.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
                ThemePreference.DARK -> true
                ThemePreference.LIGHT -> false
            }
            val systemLanguage = LocalConfiguration.current.locales[0]?.language
            val isRtl = preferences.languageCode == "ar" || (preferences.languageCode == "system" && systemLanguage == "ar")
            LiveScopeTheme(
                darkTheme = darkTheme,
                isRtl = isRtl,
                useDynamicColor = preferences.dynamicColorEnabled
            ) {
                LiveScopeApp(
                    onRequestScreenCapture = ::requestScreenRecording,
                    initialLiveUsername = pendingLiveUsername,
                    onInitialLiveHandled = { pendingLiveUsername = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingLiveUsername = intent.getStringExtra(EXTRA_LIVE_USERNAME)
    }

    private fun requestScreenRecording(includeMicrophone: Boolean) {
        pendingIncludeMicrophone = includeMicrophone
        if (includeMicrophone && ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            microphonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            launchProjectionRequest()
        }
    }

    private fun launchProjectionRequest() {
        val manager = getSystemService(MediaProjectionManager::class.java)
        projectionLauncher.launch(manager.createScreenCaptureIntent())
    }

    companion object {
        const val EXTRA_LIVE_USERNAME = "com.livescope.app.extra.LIVE_USERNAME"
    }
}
