package com.groovedeck.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.groovedeck.app.model.AppScreen
import com.groovedeck.app.ui.components.MinimalTurntableScreen
import com.groovedeck.app.ui.components.RecordShelfScreen
import com.groovedeck.app.ui.components.SpotifySettingsDialog
import com.groovedeck.app.viewmodel.TurntableViewModel

@Composable
fun GrooveDeckScreen(
    viewModel: TurntableViewModel
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    // System Back button smoothly returns from Turntable -> Record Shelf
    BackHandler(enabled = state.activeScreen == AppScreen.TURNTABLE) {
        viewModel.returnToShelf()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF09090B))
            .safeDrawingPadding()
    ) {
        AnimatedContent(
            targetState = state.activeScreen,
            transitionSpec = {
                if (targetState == AppScreen.TURNTABLE) {
                    (fadeIn(tween(340)) + scaleIn(tween(380), initialScale = 0.92f))
                        .togetherWith(fadeOut(tween(240)) + scaleOut(tween(280), targetScale = 1.06f))
                } else {
                    (fadeIn(tween(300)) + scaleIn(tween(340), initialScale = 1.05f))
                        .togetherWith(fadeOut(tween(220)) + scaleOut(tween(260), targetScale = 0.94f))
                }
            },
            label = "screenTransition",
            modifier = Modifier.fillMaxSize()
        ) { screen ->
            when (screen) {
                AppScreen.SHELF -> {
                    RecordShelfScreen(
                        state = state,
                        onSelectFilter = viewModel::selectShelfFilter,
                        onCenteredIndexChanged = viewModel::onShelfIndexChanged,
                        onToggleAlbumInfo = viewModel::toggleAlbumInfoOverlay,
                        onDismissAlbumInfo = viewModel::dismissAlbumInfoOverlay,
                        onOpenTurntableForAlbum = viewModel::openTurntableForAlbum,
                        onOpenSettings = viewModel::openSettings,
                        onRefreshSpotify = viewModel::refreshSpotifyLibrary
                    )
                }

                AppScreen.TURNTABLE -> {
                    MinimalTurntableScreen(
                        state = state,
                        onBackToShelf = viewModel::returnToShelf,
                        onOpenSettings = viewModel::openSettings,
                        onPlatterTouchStart = viewModel::onPlatterTouchStart,
                        onPlatterRotateDrag = viewModel::onPlatterRotateDrag,
                        onPlatterTouchEnd = viewModel::onPlatterTouchEnd,
                        onTonearmToggle = viewModel::toggleTonearm,
                        onTonearmDragStart = viewModel::onTonearmDragStart,
                        onTonearmDragProgress = viewModel::onTonearmDragProgress,
                        onTonearmDragEnd = viewModel::onTonearmDragEnd,
                        onToggleStartStop = viewModel::toggleMotorAndPlay,
                        onSelectRpm = viewModel::setRpmMode,
                        onPitchChange = viewModel::setPitchPercent,
                        onResetPitch = viewModel::resetPitchQuartzLock,
                        onCrackleChange = viewModel::setCrackleLevel,
                        onSelectTrack = viewModel::selectTrack
                    )
                }
            }
        }

        // Minimal floating toast notification
        AnimatedVisibility(
            visible = state.statusToast != null,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(220)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 68.dp)
                .zIndex(300f)
        ) {
            state.statusToast?.let { toastText ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xEE18171C))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 18.dp, vertical = 9.dp)
                ) {
                    Text(
                        text = toastText,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        if (state.showSettingsDialog) {
            SpotifySettingsDialog(
                currentClientId = state.spotifyClientId,
                spotifyState = state.spotifyState,
                onSaveClientId = viewModel::saveSpotifyClientId,
                onLaunchSpotifyLogin = { viewModel.startSpotifyLogin(context) },
                onDisconnectSpotify = viewModel::disconnectSpotify,
                onDismiss = viewModel::dismissSettings
            )
        }
    }
}
