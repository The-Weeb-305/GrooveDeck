package com.groovedeck.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import com.groovedeck.app.ui.GrooveDeckScreen
import com.groovedeck.app.viewmodel.TurntableViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: TurntableViewModel by viewModels()

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* MediaSession works regardless; MediaStyle notification displays when granted */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        maybeRequestMediaNotificationPermission()
        handleSpotifyRedirectIntent(intent)

        setContent {
            GrooveDeckScreen(viewModel = viewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleSpotifyRedirectIntent(intent)
    }

    private fun maybeRequestMediaNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                runCatching {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }

    private fun handleSpotifyRedirectIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if ((data.scheme == "scratchify" || data.scheme == "groovedeck") && data.host == "callback") {
            viewModel.handleSpotifyCallback(data)
        }
    }
}
