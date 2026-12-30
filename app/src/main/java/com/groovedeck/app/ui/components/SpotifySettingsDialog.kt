package com.groovedeck.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.groovedeck.app.model.SpotifyConnectionState
import com.groovedeck.app.spotify.SpotifyAuthManager
import com.groovedeck.app.ui.theme.GrooveColors

@Composable
fun SpotifySettingsDialog(
    currentClientId: String,
    spotifyState: SpotifyConnectionState,
    onSaveClientId: (String) -> Unit,
    onLaunchSpotifyLogin: () -> Unit,
    onDisconnectSpotify: () -> Unit,
    onDismiss: () -> Unit
) {
    var clientIdInput by remember(currentClientId) { mutableStateOf(currentClientId) }
    val clipboard = LocalClipboardManager.current
    var copiedRedirect by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GrooveColors.DeckPanel,
        titleContentColor = GrooveColors.IvoryText,
        textContentColor = GrooveColors.IvoryText,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Spotify Connect Setup",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Text(
                    text = "OAuth 2.0 PKCE • No Client Secret Required",
                    color = GrooveColors.ChampagneBrass,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "1. Create an app at developer.spotify.com/dashboard.\n" +
                        "2. Add the Redirect URI below to your app settings.\n" +
                        "3. Paste your Client ID and sign in with your Spotify Premium account.",
                    color = GrooveColors.MutedText,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )

                // Copyable Redirect URI chip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(GrooveColors.StudioVoid)
                        .border(1.dp, GrooveColors.PlinthTrim, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "REDIRECT URI",
                            color = GrooveColors.MutedText,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp
                        )
                        Text(
                            text = SpotifyAuthManager.REDIRECT_URI,
                            color = GrooveColors.ChampagneBrass,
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
                    placeholder = { Text("e.g. 9f2c8d1e4a5b6c7d8e9f...", fontSize = 12.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GrooveColors.ChampagneBrass,
                        unfocusedBorderColor = GrooveColors.PlinthTrim,
                        focusedTextColor = GrooveColors.IvoryText,
                        unfocusedTextColor = GrooveColors.IvoryText,
                        focusedLabelColor = GrooveColors.ChampagneBrass,
                        unfocusedLabelColor = GrooveColors.MutedText
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // Connection status details
                when (spotifyState) {
                    is SpotifyConnectionState.Connected -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF102417))
                                .border(1.dp, GrooveColors.SpotifyGreen.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .padding(10.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Connected as ${spotifyState.user.displayName} (${spotifyState.user.product})",
                                    color = GrooveColors.SpotifyGreen,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "Active device: ${spotifyState.activeDeviceName ?: "None (open Spotify app to start playback)"}",
                                    color = GrooveColors.IvoryText.copy(alpha = 0.8f),
                                    fontSize = 11.sp
                                )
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

                Text(
                    text = "Note: Spotify's Personal tier requires Spotify Premium for playback control and limits apps to 5 dashboard-allowlisted users. Demo Deck works offline anytime with zero setup.",
                    color = GrooveColors.MutedText.copy(alpha = 0.8f),
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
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
                        text = if (spotifyState is SpotifyConnectionState.Connected) "Reconnect Spotify" else "Sign In with Spotify",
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
                Text("Close", color = GrooveColors.MutedText)
            }
        }
    )
}
