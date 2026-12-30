package com.groovedeck.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.groovedeck.app.ui.GrooveDeckScreen
import com.groovedeck.app.ui.theme.GrooveDeckTheme
import com.groovedeck.app.viewmodel.TurntableViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: TurntableViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleSpotifyRedirectIntent(intent)

        setContent {
            GrooveDeckTheme {
                GrooveDeckScreen(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleSpotifyRedirectIntent(intent)
    }

    private fun handleSpotifyRedirectIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "groovedeck" && data.host == "callback") {
            viewModel.handleSpotifyCallback(data)
        }
    }
}
