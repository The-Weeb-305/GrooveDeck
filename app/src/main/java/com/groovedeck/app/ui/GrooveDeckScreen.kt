package com.groovedeck.app.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.groovedeck.app.model.AppScreen
import com.groovedeck.app.model.ThemeMode
import com.groovedeck.app.ui.components.MinimalTurntableScreen
import com.groovedeck.app.ui.components.RecordShelfScreen
import com.groovedeck.app.ui.components.SpotifySettingsDialog
import com.groovedeck.app.ui.theme.GrooveDeckTheme
import com.groovedeck.app.ui.theme.LocalGroovePalette
import com.groovedeck.app.viewmodel.TurntableViewModel

@Suppress("DEPRECATION")
@Composable
fun GrooveDeckScreen(
    viewModel: TurntableViewModel
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isDark = state.themeMode == ThemeMode.DARK

    // Auto-refresh Spotify Connect devices when returning to Scratchify (e.g. after waking Spotify on this tablet)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onAppResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Sync system status bar icon contrast with Light/Dark theme
    SideEffect {
        val window = (context as? Activity)?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !isDark
        controller.isAppearanceLightNavigationBars = !isDark
    }

    val activeAlbum = if (state.activeScreen == AppScreen.TURNTABLE) {
        state.selectedAlbum
    } else {
        state.centeredShelfItem
    }
    val activeAccentColor by animateColorAsState(
        targetValue = Color(state.resolveAccentArgb(activeAlbum)),
        animationSpec = tween(450),
        label = "activeGlobalAccent"
    )

    GrooveDeckTheme(isDarkTheme = isDark) {
        val palette = LocalGroovePalette.current

        BackHandler(enabled = state.activeScreen == AppScreen.TURNTABLE) {
            viewModel.returnToShelf()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .then(
                    if (state.activeScreen == AppScreen.SHELF) Modifier.safeDrawingPadding()
                    else Modifier
                )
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
                            onSearchQueryChange = viewModel::setSearchQuery,
                            onCenteredIndexChanged = viewModel::onShelfIndexChanged,
                            onToggleSleeveFlip = viewModel::toggleSleeveFlip,
                            onResetSleeveFlip = viewModel::resetSleeveFlip,
                            onToggleSaveAlbum = viewModel::toggleSaveAlbum,
                            onRequestAlbumColors = viewModel::requestAlbumColors,
                            onRandomSpin = viewModel::triggerRandomSpin,
                            onOpenTurntableForAlbum = viewModel::openTurntableForAlbum,
                            onResumeTurntable = viewModel::resumeTurntableFromShelf,
                            onTogglePlayPause = viewModel::toggleMotorAndPlay,
                            onOpenSettings = viewModel::openSettings,
                            onRefreshSpotify = viewModel::refreshSpotifyLibrary
                        )
                    }

                    AppScreen.TURNTABLE -> {
                        MinimalTurntableScreen(
                            state = state,
                            onBackToShelf = viewModel::returnToShelf,
                            onOpenSettings = viewModel::openSettings,
                            onToggleVinylLock = viewModel::toggleVinylLock,
                            onToggleSleeveLyrics = viewModel::toggleSleeveLyricsView,
                            onSeekToLyricLine = viewModel::seekToLyricLine,
                            onPlatterTouchStart = viewModel::onPlatterTouchStart,
                            onPlatterRotateDrag = viewModel::onPlatterRotateDrag,
                            onPlatterTouchEnd = viewModel::onPlatterTouchEnd,
                            onTonearmToggle = viewModel::toggleTonearm,
                            onTonearmDragStart = viewModel::onTonearmDragStart,
                            onTonearmDragProgress = viewModel::onTonearmDragProgress,
                            onTonearmDragEnd = viewModel::onTonearmDragEnd,
                            onSeekPositionMs = viewModel::seekToPositionMs,
                            onToggleStartStop = viewModel::toggleMotorAndPlay,
                            onSkipPrevious = viewModel::skipPreviousTrack,
                            onSkipNext = viewModel::skipNextTrack,
                            onToggleShuffle = viewModel::toggleShuffle,
                            onCycleRepeat = viewModel::cycleRepeatMode,
                            onVolumeChange = viewModel::setVolume,
                            onSelectDevice = viewModel::selectSpotifyDevice,
                            onRefreshDevices = viewModel::refreshSpotifyDevices,
                            onWakeThisDevice = { viewModel.wakeSpotifyOnThisDevice(context) },
                            onSelectRpm = viewModel::setRpmMode,
                            onPitchChange = viewModel::setPitchPercent,
                            onResetPitch = viewModel::resetPitchQuartzLock,
                            onCrackleChange = viewModel::setCrackleLevel,
                            onSelectTrack = viewModel::selectTrack,
                            onToggleSaveAlbum = viewModel::toggleSaveAlbum,
                            onRequestAlbumColors = viewModel::requestAlbumColors,
                            onSelectSleepTimer = viewModel::setSleepTimer,
                            onRefreshQueue = viewModel::refreshUpNextQueue
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = state.statusToast != null,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(220)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (state.activeScreen == AppScreen.TURNTABLE) 20.dp else 72.dp)
                    .zIndex(300f)
            ) {
                state.statusToast?.let { toastText ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.surfaceGlassStrong)
                            .border(1.dp, activeAccentColor.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 18.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = toastText,
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            if (state.showSettingsDialog) {
                SpotifySettingsDialog(
                    currentClientId = state.spotifyClientId,
                    settings = state.settings,
                    spinLog = state.spinLog,
                    accentColor = activeAccentColor,
                    selectedDeviceId = state.selectedDeviceId,
                    spotifyState = state.spotifyState,
                    onSelectThemeMode = viewModel::setThemeMode,
                    onSelectVinylStyle = viewModel::setVinylStyle,
                    onSelectPlinthSurface = viewModel::setPlinthSurface,
                    onSelectDeckHandedness = viewModel::setDeckHandedness,
                    onSelectSpinSpeedFeel = viewModel::setSpinSpeedFeel,
                    onSelectDeskClockMode = viewModel::setDeskClockMode,
                    onToggleHideDemoTracks = viewModel::setHideDemoTracks,
                    onToggleKeepScreenAwake = viewModel::setKeepScreenAwake,
                    onToggleImmersiveFullScreen = viewModel::setImmersiveFullScreen,
                    onToggleHaptics = viewModel::setHapticsEnabled,
                    onToggleNeedleDropSfx = viewModel::setNeedleDropSfxEnabled,
                    onToggleAutoPlayOnLoad = viewModel::setAutoPlayOnLoad,
                    onToggleAutoLockVinyl = viewModel::setAutoLockVinylOnPlay,
                    onToggleNightDeskDimmer = viewModel::setNightDeskDimmer,
                    onResetSpinLog = viewModel::resetSpinLog,
                    onSelectDevice = viewModel::selectSpotifyDevice,
                    onRefreshDevices = viewModel::refreshSpotifyDevices,
                    onWakeThisDevice = { viewModel.wakeSpotifyOnThisDevice(context) },
                    onSaveClientId = viewModel::saveSpotifyClientId,
                    onLaunchSpotifyLogin = { viewModel.startSpotifyLogin(context) },
                    onDisconnectSpotify = viewModel::disconnectSpotify,
                    onDismiss = viewModel::dismissSettings
                )
            }
        }
    }
}
