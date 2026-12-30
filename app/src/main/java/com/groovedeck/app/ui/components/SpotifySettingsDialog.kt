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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.groovedeck.app.model.SpotifyConnectionState
import com.groovedeck.app.model.ThemeMode
import com.groovedeck.app.model.VinylStyle
import com.groovedeck.app.spotify.SpotifyAuthManager
import com.groovedeck.app.ui.theme.GrooveColors
import com.groovedeck.app.ui.theme.LocalGroovePalette

@Composable
fun SpotifySettingsDialog(
    currentClientId: String,
    currentThemeMode: ThemeMode,
    currentVinylStyle: VinylStyle,
    selectedDeviceId: String?,
    spotifyState: SpotifyConnectionState,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectVinylStyle: (VinylStyle) -> Unit,
    onSelectDevice: (String) -> Unit,
    onRefreshDevices: () -> Unit,
    onWakeThisDevice: () -> Unit,
    onSaveClientId: (String) -> Unit,
    onLaunchSpotifyLogin: () -> Unit,
    onDisconnectSpotify: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalGroovePalette.current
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
                    text = "APPEARANCE · VINYL STYLE · SPOTIFY CONNECT",
                    color = palette.textMuted,
                    fontFamily = FontFamily.Monospace,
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
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        text = "APPEARANCE",
                        color = palette.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp
                    )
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
                            val selected = mode == currentThemeMode
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) palette.chipSelectedBg else Color.Transparent)
                                    .clickable { onSelectThemeMode(mode) }
                                    .padding(vertical = 9.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (mode == ThemeMode.DARK) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                    contentDescription = mode.label,
                                    tint = if (selected) palette.chipSelectedText else palette.textSecondary,
                                    modifier = Modifier
                                        .padding(end = 6.dp)
                                        .size(16.dp)
                                )
                                Text(
                                    text = "${mode.label} Mode",
                                    color = if (selected) palette.chipSelectedText else palette.textSecondary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                // 2. Vinyl Pressing Style (Picture Disc vs Classic Grooved Vinyl)
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        text = "VINYL STYLE",
                        color = palette.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp
                    )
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
                            val selected = style == currentVinylStyle
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) palette.chipSelectedBg else Color.Transparent)
                                    .clickable { onSelectVinylStyle(style) }
                                    .padding(vertical = 9.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Album,
                                    contentDescription = style.label,
                                    tint = if (selected) palette.chipSelectedText else palette.textSecondary,
                                    modifier = Modifier
                                        .padding(end = 5.dp)
                                        .size(15.dp)
                                )
                                Text(
                                    text = style.label,
                                    color = if (selected) palette.chipSelectedText else palette.textSecondary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = palette.borderSubtle)

                // 3. Spotify Connect Setup & Device Picker
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "SPOTIFY CONNECT (OAUTH 2.0 PKCE)",
                        color = palette.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp
                    )

                    Text(
                        text = "Add the Redirect URI below in developer.spotify.com/dashboard, paste your Client ID, and sign in. (groovedeck://callback is also supported.)",
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )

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
                            focusedBorderColor = palette.textPrimary,
                            unfocusedBorderColor = palette.borderStrong,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            focusedLabelColor = palette.textPrimary,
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
