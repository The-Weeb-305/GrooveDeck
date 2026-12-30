package com.groovedeck.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.groovedeck.app.model.DeckHandedness
import com.groovedeck.app.model.DeckSettings
import com.groovedeck.app.model.DeskClockMode
import com.groovedeck.app.model.PlinthSurface
import com.groovedeck.app.model.SpinSpeedFeel
import com.groovedeck.app.model.SpotifyConnectionState
import com.groovedeck.app.model.ThemeMode
import com.groovedeck.app.model.VinylStyle
import com.groovedeck.app.spotify.SpotifyAuthManager
import com.groovedeck.app.stats.SpinLogLogic
import com.groovedeck.app.stats.SpinLogSummary
import com.groovedeck.app.ui.theme.GrooveColors
import com.groovedeck.app.ui.theme.LocalGroovePalette

@Composable
fun SpotifySettingsDialog(
    currentClientId: String,
    settings: DeckSettings,
    spinLog: SpinLogSummary,
    accentColor: Color,
    selectedDeviceId: String?,
    spotifyState: SpotifyConnectionState,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectVinylStyle: (VinylStyle) -> Unit,
    onSelectPlinthSurface: (PlinthSurface) -> Unit,
    onSelectDeckHandedness: (DeckHandedness) -> Unit,
    onSelectSpinSpeedFeel: (SpinSpeedFeel) -> Unit,
    onSelectDeskClockMode: (DeskClockMode) -> Unit,
    onToggleHideDemoTracks: (Boolean) -> Unit,
    onToggleKeepScreenAwake: (Boolean) -> Unit,
    onToggleImmersiveFullScreen: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleNeedleDropSfx: (Boolean) -> Unit,
    onToggleAutoPlayOnLoad: (Boolean) -> Unit,
    onToggleAutoLockVinyl: (Boolean) -> Unit,
    onToggleNightDeskDimmer: (Boolean) -> Unit,
    onResetSpinLog: () -> Unit,
    onSelectDevice: (String) -> Unit,
    onRefreshDevices: () -> Unit,
    onWakeThisDevice: () -> Unit,
    onSaveClientId: (String) -> Unit,
    onLaunchSpotifyLogin: () -> Unit,
    onDisconnectSpotify: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalGroovePalette.current
    val onAccentText = if (accentColor.luminance() > 0.52f) Color(0xFF0C0C0E) else Color.White
    var clientIdInput by remember(currentClientId) { mutableStateOf(currentClientId) }
    val clipboard = LocalClipboardManager.current
    var copiedRedirect by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceGlassStrong,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textPrimary,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Scratchify Settings",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
                Text(
                    text = "DECK DESIGN · TACTILE AUDIO · SPOTIFY CONNECT",
                    color = accentColor,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 0.9.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Light / Dark Appearance Toggle
                SettingsSectionHeader("APPEARANCE")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surfacePill)
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        val selected = mode == settings.themeMode
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) accentColor else Color.Transparent)
                                .clickable { onSelectThemeMode(mode) }
                                .padding(vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (mode == ThemeMode.DARK) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                contentDescription = mode.label,
                                tint = if (selected) onAccentText else palette.textSecondary,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .size(16.dp)
                            )
                            Text(
                                text = "${mode.label} Mode",
                                color = if (selected) onAccentText else palette.textSecondary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                // 2. Vinyl Pressing Style (Picture Disc vs Classic Grooved Vinyl)
                SettingsSectionHeader("VINYL STYLE")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surfacePill)
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VinylStyle.entries.forEach { style ->
                        val selected = style == settings.vinylStyle
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) accentColor else Color.Transparent)
                                .clickable { onSelectVinylStyle(style) }
                                .padding(vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Album,
                                contentDescription = style.label,
                                tint = if (selected) onAccentText else palette.textSecondary,
                                modifier = Modifier
                                    .padding(end = 5.dp)
                                    .size(15.dp)
                            )
                            Text(
                                text = style.label,
                                color = if (selected) onAccentText else palette.textSecondary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                // 3. Plinth Surface (Minimal Matte / Dark Walnut / Brushed Silver)
                SettingsSectionHeader("PLINTH SURFACE")
                SegmentedChoiceRow(
                    items = PlinthSurface.entries,
                    selected = settings.plinthSurface,
                    labelOf = { it.label },
                    accentColor = accentColor,
                    onAccentText = onAccentText,
                    onSelect = onSelectPlinthSurface
                )

                // 4. Left / Right Turntable Layout Side
                SettingsSectionHeader("TURNTABLE DESK SIDE (LANDSCAPE)")
                SegmentedChoiceRow(
                    items = DeckHandedness.entries,
                    selected = settings.deckHandedness,
                    labelOf = { it.label },
                    accentColor = accentColor,
                    onAccentText = onAccentText,
                    onSelect = onSelectDeckHandedness
                )

                // 5. Spin Speed Feel (Realistic vs Slow Aesthetic Drift)
                SettingsSectionHeader("PLATTER SPIN FEEL")
                SegmentedChoiceRow(
                    items = SpinSpeedFeel.entries,
                    selected = settings.spinSpeedFeel,
                    labelOf = { it.label },
                    accentColor = accentColor,
                    onAccentText = onAccentText,
                    onSelect = onSelectSpinSpeedFeel
                )

                // 6. Idle Desk Clock (Off / 12h / 24h)
                SettingsSectionHeader("IDLE DESK CLOCK")
                SegmentedChoiceRow(
                    items = DeskClockMode.entries,
                    selected = settings.deskClockMode,
                    labelOf = { it.label },
                    accentColor = accentColor,
                    onAccentText = onAccentText,
                    onSelect = onSelectDeskClockMode
                )

                HorizontalDivider(color = palette.borderSubtle)

                // 7. Minimal Spin Log Card
                MinimalSpinLogCard(
                    spinLog = spinLog,
                    accentColor = accentColor,
                    onReset = onResetSpinLog
                )

                HorizontalDivider(color = palette.borderSubtle)

                // 8. Tactile, Display & Library Switch Toggles
                SettingsSectionHeader("TURNTABLE & LIBRARY OPTIONS")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsToggleRow(
                        title = "Hide Demo Tracks & Tab",
                        subtitle = "Show only your Spotify library & catalog",
                        checked = settings.hideDemoTracks,
                        accentColor = accentColor,
                        onCheckedChange = onToggleHideDemoTracks
                    )
                    SettingsToggleRow(
                        title = "Needle-Drop Sound Effect",
                        subtitle = "Subtle analog stylus thump & crackle when dropping arm",
                        checked = settings.needleDropSfxEnabled,
                        accentColor = accentColor,
                        onCheckedChange = onToggleNeedleDropSfx
                    )
                    SettingsToggleRow(
                        title = "Auto-Play on Record Load",
                        subtitle = "Start platter motor & drop needle as soon as LP loads",
                        checked = settings.autoPlayOnLoad,
                        accentColor = accentColor,
                        onCheckedChange = onToggleAutoPlayOnLoad
                    )
                    SettingsToggleRow(
                        title = "Haptic Feedback",
                        subtitle = "Tactile ticks while flipping & spinning the record shelf",
                        checked = settings.hapticsEnabled,
                        accentColor = accentColor,
                        onCheckedChange = onToggleHaptics
                    )
                    SettingsToggleRow(
                        title = "Auto-Lock Vinyl on Play",
                        subtitle = "Automatically lock platter & dust cover when loading a record",
                        checked = settings.autoLockVinylOnPlay,
                        accentColor = accentColor,
                        onCheckedChange = onToggleAutoLockVinyl
                    )
                    SettingsToggleRow(
                        title = "Night-Desk Idle Dimmer",
                        subtitle = "Gently dim screen brightness after 5s idle for late-night listening",
                        checked = settings.nightDeskDimmer,
                        accentColor = accentColor,
                        onCheckedChange = onToggleNightDeskDimmer
                    )
                    SettingsToggleRow(
                        title = "Keep Screen Awake",
                        subtitle = "Prevent tablet display from dimming on the turntable",
                        checked = settings.keepScreenAwake,
                        accentColor = accentColor,
                        onCheckedChange = onToggleKeepScreenAwake
                    )
                    SettingsToggleRow(
                        title = "Immersive Full-Screen",
                        subtitle = "Auto-hide Android system bars in turntable desk mode",
                        checked = settings.immersiveFullScreen,
                        accentColor = accentColor,
                        onCheckedChange = onToggleImmersiveFullScreen
                    )
                }

                HorizontalDivider(color = palette.borderSubtle)

                // 7. Spotify Connect Setup & Device Picker
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsSectionHeader("SPOTIFY CONNECT (OAUTH 2.0 PKCE)")

                    Text(
                        text = "Add the Redirect URI below in developer.spotify.com/dashboard, paste your Client ID, and sign in. (groovedeck://callback is also supported.)",
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(accentColor.copy(alpha = 0.12f))
                            .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 11.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "New in v3.0: Tap Reconnect once to grant permissions for Recently Played & saving albums to your Spotify Library.",
                            color = palette.textPrimary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surfacePill)
                            .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "REDIRECT URI",
                                color = palette.textMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp
                            )
                            Text(
                                text = SpotifyAuthManager.REDIRECT_URI,
                                color = palette.textPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                        TextButton(onClick = {
                            clipboard.setText(AnnotatedString(SpotifyAuthManager.REDIRECT_URI))
                            copiedRedirect = true
                        }) {
                            Text(
                                text = if (copiedRedirect) "COPIED" else "COPY",
                                color = GrooveColors.SpotifyGreen,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }

                    OutlinedTextField(
                        value = clientIdInput,
                        onValueChange = { clientIdInput = it },
                        label = { Text("Spotify Client ID", fontSize = 12.sp) },
                        placeholder = { Text("Paste Client ID from Spotify Dashboard", fontSize = 12.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            unfocusedBorderColor = palette.borderStrong,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            focusedLabelColor = accentColor,
                            unfocusedLabelColor = palette.textMuted
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    when (spotifyState) {
                        is SpotifyConnectionState.Connected -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(GrooveColors.SpotifyGreen.copy(alpha = 0.12f))
                                    .border(1.dp, GrooveColors.SpotifyGreen.copy(alpha = 0.40f), RoundedCornerShape(12.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Connected: ${spotifyState.user.displayName}",
                                        color = if (palette.isDark) GrooveColors.SpotifyGreen else Color(0xFF0E7D36),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Refresh Devices",
                                        tint = palette.textSecondary,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable(onClick = onRefreshDevices)
                                    )
                                }

                                val hasMobile = spotifyState.devices.any {
                                    it.type.equals("Tablet", ignoreCase = true) ||
                                        it.type.equals("Smartphone", ignoreCase = true)
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    if (!hasMobile) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(palette.surfacePill)
                                                .border(1.dp, GrooveColors.SpotifyGreen.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                                .clickable(onClick = onWakeThisDevice)
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Devices,
                                                contentDescription = null,
                                                tint = if (palette.isDark) GrooveColors.SpotifyGreen else Color(0xFF0E7D36),
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = "+ Wake Spotify on This Tablet",
                                                color = if (palette.isDark) GrooveColors.SpotifyGreen else Color(0xFF0E7D36),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                    spotifyState.devices.forEach { dev ->
                                        val isSelected = dev.id == selectedDeviceId || dev.isActive
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    if (isSelected) GrooveColors.SpotifyGreen else palette.surfacePill
                                                )
                                                .clickable { onSelectDevice(dev.id) }
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Devices,
                                                contentDescription = null,
                                                tint = if (isSelected) Color(0xFF061B0D) else palette.textSecondary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = "${dev.name} (${dev.type})",
                                                color = if (isSelected) Color(0xFF061B0D) else palette.textPrimary,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        is SpotifyConnectionState.Error -> {
                            Text(
                                text = spotifyState.message,
                                color = GrooveColors.StrobeRed,
                                fontSize = 12.sp
                            )
                        }
                        else -> Unit
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (spotifyState is SpotifyConnectionState.Connected) {
                    OutlinedButton(onClick = onDisconnectSpotify) {
                        Text("Disconnect", color = GrooveColors.StrobeRed)
                    }
                }
                Button(
                    onClick = {
                        onSaveClientId(clientIdInput)
                        onLaunchSpotifyLogin()
                    },
                    enabled = clientIdInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GrooveColors.SpotifyGreen,
                        contentColor = Color(0xFF061B0D)
                    )
                ) {
                    Text(
                        text = if (spotifyState is SpotifyConnectionState.Connected) "Reconnect" else "Sign In with Spotify",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = {
                if (clientIdInput.isNotBlank()) onSaveClientId(clientIdInput)
                onDismiss()
            }) {
                Text("Close", color = palette.textMuted)
            }
        }
    )
}

@Composable
private fun SettingsSectionHeader(title: String) {
    val palette = LocalGroovePalette.current
    Text(
        text = title,
        color = palette.textMuted,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        letterSpacing = 1.sp
    )
}

@Composable
private fun <T> SegmentedChoiceRow(
    items: List<T>,
    selected: T,
    labelOf: (T) -> String,
    accentColor: Color,
    onAccentText: Color,
    onSelect: (T) -> Unit
) {
    val palette = LocalGroovePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surfacePill)
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items.forEach { item ->
            val isSelected = item == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) accentColor else Color.Transparent)
                    .clickable { onSelect(item) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = labelOf(item),
                    color = if (isSelected) onAccentText else palette.textSecondary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalGroovePalette.current
    val onAccentText = if (accentColor.luminance() > 0.52f) Color(0xFF0C0C0E) else Color.White
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfacePill)
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                color = palette.textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )
            Text(
                text = subtitle,
                color = palette.textMuted,
                fontSize = 11.sp,
                lineHeight = 14.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = onAccentText,
                checkedTrackColor = accentColor,
                uncheckedThumbColor = palette.textSecondary,
                uncheckedTrackColor = palette.background,
                uncheckedBorderColor = palette.borderStrong
            )
        )
    }
}

@Composable
private fun MinimalSpinLogCard(
    spinLog: SpinLogSummary,
    accentColor: Color,
    onReset: () -> Unit
) {
    val palette = LocalGroovePalette.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SettingsSectionHeader("MINIMAL SPIN LOG")
            if (spinLog.totalSpins > 0 || spinLog.totalListenMs > 0L) {
                Text(
                    text = "RESET",
                    color = palette.textMuted,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.clickable(onClick = onReset)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.surfacePill)
                .border(1.dp, accentColor.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "RECORDS SPUN",
                        color = palette.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = "${spinLog.totalSpins} LPs",
                        color = accentColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "NEEDLE TIME",
                        color = palette.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = SpinLogLogic.formatListeningTime(spinLog.totalListenMs),
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                }
            }

            if (spinLog.topRecords.isNotEmpty()) {
                HorizontalDivider(color = palette.borderSubtle)
                Text(
                    text = "MOST-SPUN RECORDS",
                    color = palette.textMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    letterSpacing = 0.8.sp
                )
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    spinLog.topRecords.forEachIndexed { idx, rec ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "#${idx + 1}",
                                    color = accentColor,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = if (rec.artist.isNotBlank()) "${rec.title} — ${rec.artist}" else rec.title,
                                    color = palette.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "×${rec.spinCount}",
                                color = palette.textSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
