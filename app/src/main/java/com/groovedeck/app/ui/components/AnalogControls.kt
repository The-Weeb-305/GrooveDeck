package com.groovedeck.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.groovedeck.app.model.PlaybackSource
import com.groovedeck.app.model.RpmMode
import com.groovedeck.app.model.TurntableUiState
import com.groovedeck.app.ui.theme.GrooveColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AnalogDeckControlStrip(
    state: TurntableUiState,
    onToggleStartStop: () -> Unit,
    onSelectRpm: (RpmMode) -> Unit,
    onPitchChange: (Float) -> Unit,
    onResetPitch: () -> Unit,
    onCrackleChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(GrooveColors.DeckPanel)
            .border(1.dp, GrooveColors.PlinthTrim, RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Heavy Tactile Start / Stop Deck Button
        StartStopDeckButton(
            isPlaying = state.isActivelyPlaying,
            onClick = onToggleStartStop
        )

        // 2. 33 1/3 & 45 RPM Speed Selector
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "SPEED",
                color = GrooveColors.MutedText,
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                letterSpacing = 1.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RpmButton(
                    label = RpmMode.RPM_33.label,
                    selected = state.rpmMode == RpmMode.RPM_33,
                    onClick = { onSelectRpm(RpmMode.RPM_33) }
                )
                RpmButton(
                    label = RpmMode.RPM_45.label,
                    selected = state.rpmMode == RpmMode.RPM_45,
                    onClick = { onSelectRpm(RpmMode.RPM_45) }
                )
            }
        }

        // 3. Quartz-Lock Pitch Tempo Fader (-16% .. +16%)
        Column(
            modifier = Modifier.weight(1.2f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PITCH TEMPO",
                    color = GrooveColors.MutedText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    letterSpacing = 0.8.sp
                )
                val pitchText = "%+.1f%%".format(state.pitchPercent)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (state.pitchPercent == 0f) GrooveColors.ChampagneBrass.copy(alpha = 0.2f)
                            else GrooveColors.DeckCardElevated
                        )
                        .clickable { onResetPitch() }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (state.pitchPercent == 0f) "QUARTZ 0.0%" else pitchText,
                        color = if (state.pitchPercent == 0f) GrooveColors.ChampagneBrass else GrooveColors.IvoryText,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp
                    )
                }
            }
            Slider(
                value = state.pitchPercent,
                onValueChange = onPitchChange,
                valueRange = -16f..16f,
                colors = SliderDefaults.colors(
                    thumbColor = GrooveColors.AluminumLight,
                    activeTrackColor = GrooveColors.ChampagneBrass,
                    inactiveTrackColor = GrooveColors.PlinthTrim
                ),
                modifier = Modifier.height(28.dp)
            )
        }

        // 4. Analog Vinyl Crackle Warmth Slider (Demo Deck)
        Column(
            modifier = Modifier.weight(0.95f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "WAX WARMTH",
                    color = GrooveColors.MutedText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    letterSpacing = 0.8.sp
                )
                Text(
                    text = if (state.playbackSource == PlaybackSource.DEMO_ENGINE) {
                        "${(state.crackleLevel * 100).toInt()}%"
                    } else {
                        "SPOTIFY"
                    },
                    color = GrooveColors.MutedText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp
                )
            }
            Slider(
                value = state.crackleLevel,
                onValueChange = onCrackleChange,
                enabled = state.playbackSource == PlaybackSource.DEMO_ENGINE,
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = GrooveColors.ChampagneBrass,
                    activeTrackColor = GrooveColors.TungstenGlow,
                    inactiveTrackColor = GrooveColors.PlinthTrim
                ),
                modifier = Modifier.height(28.dp)
            )
        }

        // 5. Dual Analog VU Meters
        DualVuMeter(
            leftLevel = state.vuLeft,
            rightLevel = state.vuRight,
            isLit = state.isMotorOn || state.isTonearmOnRecord
        )
    }
}

@Composable
private fun StartStopDeckButton(
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val ledColor = if (isPlaying) GrooveColors.SpotifyGreen else GrooveColors.StrobeRed
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 74.dp, height = 46.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF3A3532), Color(0xFF221F1D))
                    )
                )
                .border(
                    width = 1.5.dp,
                    color = if (isPlaying) GrooveColors.ChampagneBrass else GrooveColors.PlinthTrim,
                    shape = RoundedCornerShape(10.dp)
                )
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(ledColor)
                )
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Stop Turntable" else "Start Turntable",
                    tint = GrooveColors.IvoryText,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Text(
            text = "START / STOP",
            color = GrooveColors.MutedText,
            fontFamily = FontFamily.Monospace,
            fontSize = 8.sp,
            letterSpacing = 0.7.sp
        )
    }
}

@Composable
private fun RpmButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) GrooveColors.ChampagneBrass else GrooveColors.DeckCard)
            .border(
                1.dp,
                if (selected) GrooveColors.TungstenGlow else GrooveColors.PlinthTrim,
                RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF1A1208) else GrooveColors.IvoryText,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp
        )
    }
}

@Composable
fun DualVuMeter(
    leftLevel: Float,
    rightLevel: Float,
    isLit: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF110D0A))
            .border(1.dp, GrooveColors.PlinthTrim, RoundedCornerShape(10.dp))
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SingleVuGauge(label = "L", level = leftLevel, isLit = isLit)
        SingleVuGauge(label = "R", level = rightLevel, isLit = isLit)
    }
}

@Composable
private fun SingleVuGauge(
    label: String,
    level: Float,
    isLit: Boolean
) {
    Box(
        modifier = Modifier
            .size(width = 66.dp, height = 44.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (isLit) {
                    Brush.verticalGradient(listOf(Color(0xFF3E301B), Color(0xFF231A0F)))
                } else {
                    Brush.verticalGradient(listOf(Color(0xFF1D1916), Color(0xFF13110F)))
                }
            )
            .border(1.dp, Color(0xFF473A2B), RoundedCornerShape(6.dp))
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val pivot = Offset(size.width * 0.5f, size.height * 1.12f)
            val arcRadius = size.width * 0.44f

            // Scale arc (-20dB .. 0dB amber, 0..+3dB red)
            drawArc(
                color = GrooveColors.ChampagneBrass.copy(alpha = if (isLit) 0.8f else 0.3f),
                startAngle = 215f,
                sweepAngle = 78f,
                useCenter = false,
                topLeft = Offset(pivot.x - arcRadius, pivot.y - arcRadius),
                size = Size(arcRadius * 2f, arcRadius * 2f),
                style = Stroke(width = 2.2f)
            )
            drawArc(
                color = GrooveColors.StrobeRed.copy(alpha = if (isLit) 0.9f else 0.35f),
                startAngle = 293f,
                sweepAngle = 32f,
                useCenter = false,
                topLeft = Offset(pivot.x - arcRadius, pivot.y - arcRadius),
                size = Size(arcRadius * 2f, arcRadius * 2f),
                style = Stroke(width = 2.6f)
            )

            // Needle deflection angle (-52 deg .. +52 deg from vertical)
            val clamped = level.coerceIn(0f, 1f)
            val deg = -50f + clamped * 100f
            val rad = Math.toRadians((deg - 90f).toDouble())
            val needleLen = arcRadius * 1.06f
            val tip = Offset(
                x = pivot.x + (cos(rad) * needleLen).toFloat(),
                y = pivot.y + (sin(rad) * needleLen).toFloat()
            )
            drawLine(
                color = if (clamped > 0.78f) GrooveColors.StrobeRed else Color(0xFFF6EFE4),
                start = pivot,
                end = tip,
                strokeWidth = 2.0f,
                cap = StrokeCap.Round
            )
        }
        Text(
            text = "VU $label",
            color = GrooveColors.ChampagneBrass.copy(alpha = 0.85f),
            fontFamily = FontFamily.Monospace,
            fontSize = 7.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 2.dp)
        )
    }
}
