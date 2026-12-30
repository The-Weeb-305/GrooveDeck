package com.groovedeck.app.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.groovedeck.app.model.PlaybackSource
import com.groovedeck.app.model.SpotifyConnectionState
import com.groovedeck.app.model.TurntableUiState
import com.groovedeck.app.model.VinylAlbum
import com.groovedeck.app.model.VinylTrack
import com.groovedeck.app.ui.theme.GrooveColors

@Composable
fun VinylCratePanel(
    state: TurntableUiState,
    onSwitchSource: (PlaybackSource) -> Unit,
    onSelectAlbum: (VinylAlbum) -> Unit,
    onSelectTrack: (Int) -> Unit,
    onOpenSettings: () -> Unit,
    onRefreshSpotify: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(GrooveColors.DeckPanel)
            .border(1.5.dp, GrooveColors.PlinthTrim, RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Source Switcher + Spotify Settings Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SourceModeTabs(
                currentSource = state.playbackSource,
                isSpotifyConnected = state.spotifyState is SpotifyConnectionState.Connected,
                onSwitchSource = onSwitchSource
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.spotifyState is SpotifyConnectionState.Connected) {
                    IconButton(
                        onClick = onRefreshSpotify,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh Spotify Crate",
                            tint = GrooveColors.MutedText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Spotify & Deck Settings",
                        tint = GrooveColors.ChampagneBrass,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Spotify Status Banner (compact)
        SpotifyConnectionBanner(
            spotifyState = state.spotifyState,
            playbackSource = state.playbackSource,
            onOpenSettings = onOpenSettings
        )

        // 2. Vinyl Record Crate (Sleeves with peeking colored vinyl discs)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LibraryMusic,
                    contentDescription = null,
                    tint = GrooveColors.ChampagneBrass,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (state.playbackSource == PlaybackSource.DEMO_ENGINE) {
                        "DEMO VINYL CRATE"
                    } else {
                        "SPOTIFY SAVED LPs"
                    },
                    color = GrooveColors.ChampagneBrass,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 1.sp
                )
            }
            if (state.isLoadingSpotifyAlbums) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = GrooveColors.SpotifyGreen
                )
            } else {
                Text(
                    text = "${state.albums.size} PRESSINGS",
                    color = GrooveColors.MutedText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp
                )
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(end = 12.dp)
        ) {
            items(state.albums, key = { it.id }) { album ->
                VinylSleeveCard(
                    album = album,
                    isSelected = album.id == state.selectedAlbum.id,
                    onClick = { onSelectAlbum(album) }
                )
            }
        }

        HorizontalDivider(color = GrooveColors.PlinthTrim.copy(alpha = 0.65f))

        // 3. Active LP Header & Tracklist ("Side A / Grooves")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.selectedAlbum.title,
                    color = GrooveColors.IvoryText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${state.selectedAlbum.artist} • ${state.selectedAlbum.year}",
                    color = GrooveColors.MutedText,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = state.selectedAlbum.catalogCode,
                color = Color(state.selectedAlbum.accentColor),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(state.selectedAlbum.tracks) { index, track ->
                TrackGrooveRow(
                    track = track,
                    isSelected = index == state.currentTrackIndex,
                    isPlaying = index == state.currentTrackIndex && state.isActivelyPlaying,
                    accentColor = Color(state.selectedAlbum.accentColor),
                    onClick = { onSelectTrack(index) }
                )
            }
        }
    }
}

@Composable
private fun SourceModeTabs(
    currentSource: PlaybackSource,
    isSpotifyConnected: Boolean,
    onSwitchSource: (PlaybackSource) -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(GrooveColors.StudioVoid)
            .border(1.dp, GrooveColors.PlinthTrim, RoundedCornerShape(12.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        PlaybackSource.entries.forEach { source ->
            val selected = currentSource == source
            val activeBg = if (source == PlaybackSource.SPOTIFY_CONNECT) {
                GrooveColors.SpotifyGreen
            } else {
                GrooveColors.ChampagneBrass
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (selected) activeBg else Color.Transparent)
                    .clickable { onSwitchSource(source) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (source == PlaybackSource.SPOTIFY_CONNECT && isSpotifyConnected) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (selected) Color(0xFF06210E) else GrooveColors.SpotifyGreen)
                        )
                    }
                    Text(
                        text = source.label.uppercase(),
                        color = if (selected) Color(0xFF14110F) else GrooveColors.MutedText,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 0.6.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SpotifyConnectionBanner(
    spotifyState: SpotifyConnectionState,
    playbackSource: PlaybackSource,
    onOpenSettings: () -> Unit
) {
    val (dotColor, message) = when (spotifyState) {
        is SpotifyConnectionState.Disconnected -> {
            if (playbackSource == PlaybackSource.DEMO_ENGINE) {
                GrooveColors.ChampagneBrass to "Demo Deck active • Real-time scratch & crackle. Connect Spotify in Settings."
            } else {
                GrooveColors.StrobeRed to "Tap Settings to link your Spotify account."
            }
        }
        is SpotifyConnectionState.Connecting -> {
            GrooveColors.TungstenGlow to "Connecting to Spotify OAuth..."
        }
        is SpotifyConnectionState.Connected -> {
            val deviceSuffix = spotifyState.activeDeviceName?.let { " • $it" } ?: " • Open Spotify app to cast"
            GrooveColors.SpotifyGreen to "Spotify: ${spotifyState.user.displayName}$deviceSuffix"
        }
        is SpotifyConnectionState.Error -> {
            GrooveColors.StrobeRed to spotifyState.message
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(GrooveColors.DeckCard)
            .clickable(onClick = onOpenSettings)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = message,
            color = GrooveColors.IvoryText.copy(alpha = 0.88f),
            fontSize = 11.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun VinylSleeveCard(
    album: VinylAlbum,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val discPeekOffset by animateDpAsState(
        targetValue = if (isSelected) 28.dp else 14.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 320f),
        label = "discPeek"
    )
    val accent = Color(album.accentColor)
    val secondary = Color(album.secondaryColor)
    val waxColor = Color(album.vinylColor)
    val waxSheen = Color(album.vinylSheenColor)

    Column(
        modifier = Modifier
            .width(142.dp)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .width(140.dp)
                .height(112.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            // Peeking colored vinyl disc sticking out the right side of the cardboard sleeve
            Canvas(
                modifier = Modifier
                    .offset(x = discPeekOffset)
                    .size(104.dp)
            ) {
                val r = size.minDimension / 2f
                val c = Offset(size.width / 2f, size.height / 2f)
                drawCircle(color = waxColor, radius = r, center = c)
                drawCircle(
                    color = waxSheen.copy(alpha = 0.45f),
                    radius = r * 0.84f,
                    center = c,
                    style = Stroke(width = 1.5f)
                )
                drawCircle(
                    color = waxSheen.copy(alpha = 0.35f),
                    radius = r * 0.66f,
                    center = c,
                    style = Stroke(width = 1.2f)
                )
                drawCircle(color = accent, radius = r * 0.34f, center = c)
                drawCircle(color = Color(0xFF14110F), radius = r * 0.08f, center = c)
            }

            // Cardboard LP Sleeve Jacket
            Box(
                modifier = Modifier
                    .size(108.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Brush.linearGradient(listOf(accent, secondary)))
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) GrooveColors.ChampagneBrass else Color(0x44FFFFFF),
                        shape = RoundedCornerShape(8.dp)
                    )
            ) {
                if (!album.coverUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = album.coverUrl,
                        contentDescription = album.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    // Stylistic geometric mid-century LP cover art for Demo pressings
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.18f),
                            radius = size.width * 0.52f,
                            center = Offset(size.width * 0.82f, size.height * 0.25f)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.14f),
                            radius = size.width * 0.32f,
                            center = Offset(size.width * 0.22f, size.height * 0.82f)
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = album.year,
                            color = Color(0xCC14110F),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp
                        )
                        Column {
                            Text(
                                text = album.title,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                lineHeight = 14.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = album.genre,
                                color = Color(0xDDFFFFFF),
                                fontSize = 9.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Column(modifier = Modifier.padding(end = 8.dp)) {
            Text(
                text = album.title,
                color = if (isSelected) GrooveColors.ChampagneBrass else GrooveColors.IvoryText,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = album.artist,
                color = GrooveColors.MutedText,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TrackGrooveRow(
    track: VinylTrack,
    isSelected: Boolean,
    isPlaying: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isSelected) GrooveColors.DeckCardElevated else GrooveColors.DeckCard.copy(alpha = 0.55f))
            .border(
                width = 1.dp,
                color = if (isSelected) accentColor.copy(alpha = 0.55f) else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier.width(24.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isPlaying) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = "Playing",
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
            } else if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.Album,
                    contentDescription = "Loaded",
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Text(
                    text = "A${track.trackNumber}",
                    color = GrooveColors.MutedText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
            }
        }

        Text(
            text = track.title,
            color = if (isSelected) GrooveColors.IvoryText else GrooveColors.IvoryText.copy(alpha = 0.85f),
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Text(
            text = formatDurationMs(track.durationMs),
            color = GrooveColors.MutedText,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp
        )
    }
}

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSec / 60L
    val seconds = totalSec % 60L
    return "%d:%02d".format(minutes, seconds)
}
