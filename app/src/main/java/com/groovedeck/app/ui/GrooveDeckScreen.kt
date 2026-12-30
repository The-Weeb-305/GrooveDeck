package com.groovedeck.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.groovedeck.app.model.TurntableUiState
import com.groovedeck.app.ui.components.AnalogDeckControlStrip
import com.groovedeck.app.ui.components.SpotifySettingsDialog
import com.groovedeck.app.ui.components.TurntablePlatterStage
import com.groovedeck.app.ui.components.VinylCratePanel
import com.groovedeck.app.ui.components.formatDurationMs
import com.groovedeck.app.ui.theme.GrooveColors
import com.groovedeck.app.viewmodel.TurntableViewModel

@Composable
fun GrooveDeckScreen(
    viewModel: TurntableViewModel
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GrooveColors.StudioVoid)
            .safeDrawingPadding()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
        ) {
            // Tablet / Large-Screen Landscape Studio Layout (>= 800dp wide)
            val isTabletWide = maxWidth >= 800.dp

            if (isTabletWide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // LEFT/CENTER STUDIO DECK (~63% width)
                    Column(
                        modifier = Modifier
                            .weight(0.63f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        NowSpinningHeaderBar(state = state)

                        TurntablePlatterStage(
                            state = state,
                            onPlatterTouchStart = viewModel::onPlatterTouchStart,
                            onPlatterRotateDrag = viewModel::onPlatterRotateDrag,
                            onPlatterTouchEnd = viewModel::onPlatterTouchEnd,
                            onTonearmToggle = viewModel::toggleTonearm,
                            onTonearmDragStart = viewModel::onTonearmDragStart,
                            onTonearmDragProgress = viewModel::onTonearmDragProgress,
                            onTonearmDragEnd = viewModel::onTonearmDragEnd,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )

                        AnalogDeckControlStrip(
                            state = state,
                            onToggleStartStop = viewModel::toggleMotorAndPlay,
                            onSelectRpm = viewModel::setRpmMode,
                            onPitchChange = viewModel::setPitchPercent,
                            onResetPitch = viewModel::resetPitchQuartzLock,
                            onCrackleChange = viewModel::setCrackleLevel
                        )
                    }

                    // RIGHT VINYL CRATE & TRACKLIST DRAWER (~37% width)
                    VinylCratePanel(
                        state = state,
                        onSwitchSource = viewModel::switchPlaybackSource,
                        onSelectAlbum = { viewModel.selectAlbum(it, autoPlay = true) },
                        onSelectTrack = viewModel::selectTrack,
                        onOpenSettings = viewModel::openSettings,
                        onRefreshSpotify = viewModel::refreshSpotifyLibrary,
                        modifier = Modifier
                            .weight(0.37f)
                            .fillMaxHeight()
                    )
                }
            } else {
                // Compact / Portrait Phone & Small Tablet Layout
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NowSpinningHeaderBar(state = state)

                    TurntablePlatterStage(
                        state = state,
                        onPlatterTouchStart = viewModel::onPlatterTouchStart,
                        onPlatterRotateDrag = viewModel::onPlatterRotateDrag,
                        onPlatterTouchEnd = viewModel::onPlatterTouchEnd,
                        onTonearmToggle = viewModel::toggleTonearm,
                        onTonearmDragStart = viewModel::onTonearmDragStart,
                        onTonearmDragProgress = viewModel::onTonearmDragProgress,
                        onTonearmDragEnd = viewModel::onTonearmDragEnd,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.52f)
                    )

                    AnalogDeckControlStrip(
                        state = state,
                        onToggleStartStop = viewModel::toggleMotorAndPlay,
                        onSelectRpm = viewModel::setRpmMode,
                        onPitchChange = viewModel::setPitchPercent,
                        onResetPitch = viewModel::resetPitchQuartzLock,
                        onCrackleChange = viewModel::setCrackleLevel
                    )

                    VinylCratePanel(
                        state = state,
                        onSwitchSource = viewModel::switchPlaybackSource,
                        onSelectAlbum = { viewModel.selectAlbum(it, autoPlay = true) },
                        onSelectTrack = viewModel::selectTrack,
                        onOpenSettings = viewModel::openSettings,
                        onRefreshSpotify = viewModel::refreshSpotifyLibrary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.48f)
                    )
                }
            }
        }

        // Floating status toast pill
        AnimatedVisibility(
            visible = state.statusToast != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 18.dp)
        ) {
            state.statusToast?.let { toastText ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(GrooveColors.DeckCardElevated)
                        .border(1.dp, GrooveColors.ChampagneBrass.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                ) {
                    Text(
                        text = toastText,
                        color = GrooveColors.IvoryText,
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

@Composable
private fun NowSpinningHeaderBar(state: TurntableUiState) {
    val trackTitle = state.currentTrack?.title ?: state.selectedAlbum.title
    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(GrooveColors.DeckPanel)
            .border(1.dp, GrooveColors.PlinthTrim, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "GROOVEDECK",
                        color = GrooveColors.ChampagneBrass,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp,
                        letterSpacing = 1.6.sp
                    )
                    Text(
                        text = "• ${state.rpmMode.label} RPM • ${state.playbackSource.label.uppercase()}",
                        color = GrooveColors.MutedText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                }
                Text(
                    text = "$trackTitle — ${state.selectedAlbum.artist}",
                    color = GrooveColors.IvoryText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Digital OLED-style time readout
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF0B0908))
                    .border(1.dp, GrooveColors.PlinthTrim, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = formatDurationMs(state.positionMs),
                    color = GrooveColors.ChampagneBrass,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Text(
                    text = "/ ${formatDurationMs(state.durationMs)}",
                    color = GrooveColors.MutedText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
            }
        }

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = Color(state.selectedAlbum.accentColor),
            trackColor = GrooveColors.PlinthTrim.copy(alpha = 0.5f)
        )
    }
}
