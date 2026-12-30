package com.groovedeck.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.groovedeck.app.model.ShelfFilter
import com.groovedeck.app.model.SpotifyConnectionState
import com.groovedeck.app.model.TurntableUiState
import com.groovedeck.app.model.VinylAlbum
import com.groovedeck.app.ui.theme.GrooveColors
import com.groovedeck.app.ui.theme.LocalGroovePalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Screen 1 — Clean 3D Cover-Flow / Record Shelf Browser:
 * - Oversized hero square cover on tablets, inward-tilted neighbors, and edge-on stacked spines
 * - Top minimal Search Bar + Filter Pill (All / Albums / Playlists / Demo) + Settings icon
 * - High-velocity roulette fling with haptic ticks
 * - Tap centered cover for Album Info; Tap + Hold to drop onto the Picture-Disc Turntable
 */
@Composable
fun RecordShelfScreen(
    state: TurntableUiState,
    onSelectFilter: (ShelfFilter) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onCenteredIndexChanged: (Int) -> Unit,
    onToggleAlbumInfo: () -> Unit,
    onDismissAlbumInfo: () -> Unit,
    onOpenTurntableForAlbum: (VinylAlbum) -> Unit,
    onOpenSettings: () -> Unit,
    onRefreshSpotify: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGroovePalette.current
    val items = state.visibleShelfItems
    val itemCount = items.size
    val safeCount = itemCount.coerceAtLeast(1)
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current

    val shelfPosition = remember { Animatable(state.shelfIndex.toFloat()) }
    var lastTickIndex by remember { mutableIntStateOf(state.shelfIndex) }

    LaunchedEffect(state.shelfFilter, state.searchQuery, items.size) {
        val clamped = state.shelfIndex.coerceIn(0, (safeCount - 1).coerceAtLeast(0))
        shelfPosition.snapTo(clamped.toFloat())
        lastTickIndex = clamped
    }

    val liveCenterWrapped = if (itemCount > 0) {
        ShelfGeometry.wrapIndex(shelfPosition.value.roundToInt(), itemCount)
    } else 0

    LaunchedEffect(liveCenterWrapped, itemCount) {
        if (itemCount > 0 && liveCenterWrapped != lastTickIndex) {
            lastTickIndex = liveCenterWrapped
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onCenteredIndexChanged(liveCenterWrapped)
        }
    }

    val centeredAlbum = items.getOrElse(liveCenterWrapped) { state.selectedAlbum }
    val ambientAccent by animateColorAsState(
        targetValue = Color(centeredAlbum.accentColor),
        animationSpec = tween(durationMillis = 520),
        label = "shelfAmbientAccent"
    )
    val ambientSecondary by animateColorAsState(
        targetValue = Color(centeredAlbum.secondaryColor),
        animationSpec = tween(durationMillis = 520),
        label = "shelfAmbientSecondary"
    )

    var isHoldingCenter by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableFloatStateOf(0f) }

    val latestCenteredAlbum by rememberUpdatedState(centeredAlbum)
    val latestOpenTurntable by rememberUpdatedState(onOpenTurntableForAlbum)

    LaunchedEffect(isHoldingCenter) {
        if (isHoldingCenter) {
            val startMs = System.currentTimeMillis()
            val holdDurationMs = 360L
            while (isHoldingCenter) {
                val elapsed = System.currentTimeMillis() - startMs
                holdProgress = (elapsed.toFloat() / holdDurationMs).coerceIn(0f, 1f)
                if (holdProgress >= 1f) {
                    isHoldingCenter = false
                    holdProgress = 0f
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    latestOpenTurntable(latestCenteredAlbum)
                    break
                }
                delay(16L)
            }
        } else {
            holdProgress = 0f
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        // Dynamic Album Ambient Glow Backdrop
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ambientAccent.copy(alpha = palette.ambientAlphaPrimary),
                        ambientSecondary.copy(alpha = palette.ambientAlphaSecondary),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.50f),
                    radius = maxOf(size.width, size.height) * 0.65f
                ),
                radius = maxOf(size.width, size.height) * 0.65f,
                center = Offset(size.width * 0.5f, size.height * 0.50f)
            )
        }

        // Top Bar: Search Bar + Minimal Filter Pill + Settings Icon
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .align(Alignment.TopCenter)
                .zIndex(200f)
        ) {
            val isWideTop = maxWidth >= 780.dp
            if (isWideTop) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Sleek top-left Search Bar (searches library + full Spotify catalog when connected)
                    TopSearchPill(
                        query = state.searchQuery,
                        isSearching = state.isSearchingSpotify,
                        isSpotifyConnected = state.spotifyState is SpotifyConnectionState.Connected,
                        onQueryChange = {
                            onDismissAlbumInfo()
                            onSearchQueryChange(it)
                        },
                        modifier = Modifier.width(260.dp)
                    )

                    // Center Filter Pill
                    ShelfFilterBar(
                        selectedFilter = state.shelfFilter,
                        onSelectFilter = {
                            onDismissAlbumInfo()
                            onSelectFilter(it)
                        }
                    )

                    // Right corner Refresh + Settings
                    Row(
                        modifier = Modifier.width(260.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (state.isLoadingSpotifyLibrary) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .padding(end = 10.dp)
                                    .size(18.dp),
                                strokeWidth = 2.dp,
                                color = GrooveColors.SpotifyGreen
                            )
                        } else if (state.spotifyState is SpotifyConnectionState.Connected) {
                            IconButton(
                                onClick = onRefreshSpotify,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(palette.surfacePill)
                                    .border(1.dp, palette.borderSubtle, CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Refresh Spotify Library",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        SettingsCornerButton(
                            isSpotifyConnected = state.spotifyState is SpotifyConnectionState.Connected,
                            onClick = onOpenSettings
                        )
                    }
                }
            } else {
                // Compact portrait top bar
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TopSearchPill(
                            query = state.searchQuery,
                            isSearching = state.isSearchingSpotify,
                            isSpotifyConnected = state.spotifyState is SpotifyConnectionState.Connected,
                            onQueryChange = {
                                onDismissAlbumInfo()
                                onSearchQueryChange(it)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        SettingsCornerButton(
                            isSpotifyConnected = state.spotifyState is SpotifyConnectionState.Connected,
                            onClick = onOpenSettings
                        )
                    }
                    ShelfFilterBar(
                        selectedFilter = state.shelfFilter,
                        onSelectFilter = {
                            onDismissAlbumInfo()
                            onSelectFilter(it)
                        }
                    )
                }
            }
        }

        // Main Oversized 3D Record Shelf Stage
        if (items.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "No matching records",
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp
                    )
                    Text(
                        text = "Try a different search or filter",
                        color = palette.textMuted,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 66.dp, bottom = 58.dp),
                contentAlignment = Alignment.Center
            ) {
                // Generously sized hero cover for tablets ("Good Just make Bigger")
                val coverSizeDp = minOf(maxWidth * 0.45f, maxHeight * 0.84f).coerceIn(220.dp, 540.dp)
                val coverSizePx = with(density) { coverSizeDp.toPx() }
                val cameraDistPx = with(density) { 15f * density.density }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(itemCount, coverSizePx) {
                            val velocityTracker = VelocityTracker()
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    velocityTracker.resetTracking()
                                    isHoldingCenter = false
                                    onDismissAlbumInfo()
                                    scope.launch { shelfPosition.stop() }
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                                    val indexDelta = -dragAmount / (coverSizePx * 0.72f)
                                    scope.launch {
                                        if (itemCount >= 4) {
                                            shelfPosition.snapTo(shelfPosition.value + indexDelta)
                                        } else {
                                            val clamped = (shelfPosition.value + indexDelta)
                                                .coerceIn(0f, (itemCount - 1).coerceAtLeast(0).toFloat())
                                            shelfPosition.snapTo(clamped)
                                        }
                                    }
                                },
                                onDragEnd = {
                                    val velocityX = velocityTracker.calculateVelocity().x
                                    val deltaIdx = ShelfGeometry.computeFlingDeltaIndex(
                                        velocityPxPerSec = velocityX,
                                        coverSizePx = coverSizePx,
                                        randomSeedFraction = Random.nextFloat()
                                    )
                                    val rawTarget = (shelfPosition.value + deltaIdx).roundToInt()
                                    val finalTarget = if (itemCount >= 4) {
                                        rawTarget.toFloat()
                                    } else {
                                        rawTarget.coerceIn(0, (itemCount - 1).coerceAtLeast(0)).toFloat()
                                    }
                                    val spinDistance = abs(finalTarget - shelfPosition.value)
                                    scope.launch {
                                        if (spinDistance >= 3f) {
                                            val durationMs = (520 + (spinDistance * 85).toInt()).coerceIn(550, 1450)
                                            shelfPosition.animateTo(
                                                targetValue = finalTarget,
                                                animationSpec = tween(
                                                    durationMillis = durationMs,
                                                    easing = CubicBezierEasing(0.14f, 0.88f, 0.24f, 1.0f)
                                                )
                                            )
                                        } else {
                                            shelfPosition.animateTo(
                                                targetValue = finalTarget,
                                                animationSpec = spring(
                                                    dampingRatio = 0.78f,
                                                    stiffness = Spring.StiffnessMediumLow
                                                )
                                            )
                                        }
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    items.forEachIndexed { idx, album ->
                        val signedOffset = if (itemCount >= 4) {
                            ShelfGeometry.circularOffset(idx, shelfPosition.value, itemCount)
                        } else {
                            idx - shelfPosition.value
                        }

                        if (abs(signedOffset) <= 4.6f) {
                            val tf = ShelfGeometry.computeCardTransform(signedOffset)
                            val isCenter = abs(signedOffset) < 0.35f
                            val holdScale by animateFloatAsState(
                                targetValue = if (isCenter && isHoldingCenter) 1.045f else 1f,
                                animationSpec = spring(dampingRatio = 0.7f, stiffness = 360f),
                                label = "holdScale"
                            )

                            val slideVinylFraction by animateFloatAsState(
                                targetValue = if (isCenter && isHoldingCenter) holdProgress else 0f,
                                animationSpec = spring(dampingRatio = 0.78f, stiffness = 320f),
                                label = "vinylSlideOut"
                            )

                            Box(
                                modifier = Modifier
                                    .zIndex(tf.zIndex)
                                    .size(coverSizeDp)
                                    .graphicsLayer {
                                        translationX = tf.translationXFactor * coverSizePx
                                        rotationY = tf.rotationYDeg
                                        scaleX = tf.scale * holdScale
                                        scaleY = tf.scale * holdScale
                                        alpha = tf.alpha
                                        cameraDistance = cameraDistPx
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                // Tactile vinyl record sliding smoothly out of the right edge of the sleeve on Tap + Hold!
                                if (isCenter && slideVinylFraction > 0.01f) {
                                    Box(
                                        modifier = Modifier
                                            .size(coverSizeDp * 0.92f)
                                            .graphicsLayer {
                                                translationX = coverSizePx * 0.48f * slideVinylFraction
                                                rotationZ = 48f * slideVinylFraction
                                            }
                                            .clip(CircleShape)
                                    ) {
                                        if (state.vinylStyle == com.groovedeck.app.model.VinylStyle.PICTURE_DISC) {
                                            AlbumArtworkSurface(
                                                album = album,
                                                showTextOverlay = false,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val r = size.minDimension / 2f
                                            val c = Offset(size.width / 2f, size.height / 2f)
                                            if (state.vinylStyle == com.groovedeck.app.model.VinylStyle.CLASSIC_VINYL) {
                                                drawCircle(color = Color(album.vinylColor), radius = r, center = c)
                                                drawCircle(color = Color(album.accentColor), radius = r * 0.36f, center = c)
                                            }
                                            for (g in 1..10) {
                                                drawCircle(
                                                    color = Color.White.copy(alpha = 0.12f),
                                                    radius = r * (0.38f + g * 0.056f),
                                                    center = c,
                                                    style = Stroke(width = 1.dp.toPx())
                                                )
                                            }
                                            drawCircle(color = Color(0xFF0A0A0C), radius = r * 0.08f, center = c)
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .shadow(
                                            elevation = if (isCenter) 30.dp else 10.dp,
                                            shape = RoundedCornerShape(16.dp),
                                            ambientColor = ambientAccent,
                                            spotColor = Color.Black
                                        )
                                        .clip(RoundedCornerShape(16.dp))
                                        .border(
                                            width = if (isCenter) 1.3.dp else 0.9.dp,
                                            color = if (isCenter) palette.borderStrong else palette.borderSubtle,
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .pointerInput(idx, isCenter) {
                                            awaitEachGesture {
                                                val down = awaitFirstDown(requireUnconsumed = false)
                                                val downTime = System.currentTimeMillis()
                                                if (isCenter) {
                                                    isHoldingCenter = true
                                                }
                                                var moved = false
                                                while (true) {
                                                    val event = awaitPointerEvent()
                                                    val change = event.changes.firstOrNull { it.id == down.id }
                                                    if (change == null || !change.pressed) {
                                                        val duration = System.currentTimeMillis() - downTime
                                                        val wasHolding = isHoldingCenter
                                                        isHoldingCenter = false
                                                        if (!moved && duration < 340L && wasHolding) {
                                                            if (isCenter) onToggleAlbumInfo()
                                                        } else if (!moved && !isCenter && duration < 340L) {
                                                            onDismissAlbumInfo()
                                                            scope.launch {
                                                                shelfPosition.animateTo(
                                                                    targetValue = shelfPosition.value + signedOffset,
                                                                    animationSpec = spring(
                                                                        dampingRatio = 0.8f,
                                                                        stiffness = Spring.StiffnessMediumLow
                                                                    )
                                                                )
                                                            }
                                                        }
                                                        break
                                                    }
                                                    if ((change.position - down.position).getDistance() > 16f) {
                                                        moved = true
                                                        isHoldingCenter = false
                                                    }
                                                }
                                            }
                                        }
                                ) {
                                    AlbumArtworkSurface(
                                        album = album,
                                        showTextOverlay = album.coverUrl.isNullOrBlank(),
                                        modifier = Modifier.fillMaxSize()
                                    )

                                    if (!isCenter) {
                                        val dimAlpha = (abs(signedOffset) * (if (palette.isDark) 0.22f else 0.14f))
                                            .coerceIn(0f, if (palette.isDark) 0.62f else 0.42f)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color.Black.copy(alpha = dimAlpha))
                                        )
                                    }

                                    // Hold-to-spin circular progress ring
                                    if (isCenter && holdProgress > 0.04f) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color.Black.copy(alpha = 0.30f * holdProgress)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Canvas(modifier = Modifier.size(94.dp)) {
                                                drawCircle(
                                                    color = Color.White.copy(alpha = 0.22f),
                                                    style = Stroke(width = 4.5.dp.toPx())
                                                )
                                                drawArc(
                                                    color = Color.White,
                                                    startAngle = -90f,
                                                    sweepAngle = 360f * holdProgress,
                                                    useCenter = false,
                                                    style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Minimalist Bottom Caption
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp, start = 24.dp, end = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = centeredAlbum.title,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 19.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${centeredAlbum.artist}  •  Tap for info  •  Hold to spin",
                    color = palette.textMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Tap-for-Album-Info Frosted Glass Card
        AnimatedVisibility(
            visible = state.showAlbumInfoOverlay && items.isNotEmpty(),
            enter = fadeIn(tween(200)) + slideInVertically(tween(240)) { it / 4 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { it / 4 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp, start = 24.dp, end = 24.dp)
                .zIndex(250f)
        ) {
            AlbumInfoGlassCard(
                album = centeredAlbum,
                onSpinNow = { onOpenTurntableForAlbum(centeredAlbum) },
                onDismiss = onDismissAlbumInfo
            )
        }
    }
}

@Composable
private fun TopSearchPill(
    query: String,
    isSearching: Boolean,
    isSpotifyConnected: Boolean,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGroovePalette.current
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(palette.surfacePill)
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(999.dp))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = "Search",
            tint = palette.textMuted,
            modifier = Modifier.size(17.dp)
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (query.isEmpty()) {
                Text(
                    text = if (isSpotifyConnected) "Search all Spotify albums..." else "Search albums, playlists...",
                    color = palette.textMuted,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = palette.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                ),
                cursorBrush = SolidColor(palette.textPrimary),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (isSearching) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 1.8.dp,
                color = GrooveColors.SpotifyGreen
            )
        } else if (query.isNotEmpty()) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Clear search",
                tint = palette.textMuted,
                modifier = Modifier
                    .size(16.dp)
                    .clickable { onQueryChange("") }
            )
        }
    }
}

@Composable
private fun SettingsCornerButton(
    isSpotifyConnected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalGroovePalette.current
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(palette.surfacePill)
            .border(1.dp, palette.borderSubtle, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Settings,
            contentDescription = "Settings",
            tint = palette.textPrimary,
            modifier = Modifier.size(19.dp)
        )
        if (isSpotifyConnected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(7.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(GrooveColors.SpotifyGreen)
            )
        }
    }
}

@Composable
private fun ShelfFilterBar(
    selectedFilter: ShelfFilter,
    onSelectFilter: (ShelfFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGroovePalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(palette.surfacePill)
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(999.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ShelfFilter.entries.forEach { filter ->
            val selected = filter == selectedFilter
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (selected) palette.chipSelectedBg else Color.Transparent)
                    .clickable { onSelectFilter(filter) }
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = filter.label.uppercase(),
                    color = if (selected) palette.chipSelectedText else palette.textSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 0.9.sp
                )
            }
        }
    }
}

@Composable
private fun AlbumInfoGlassCard(
    album: VinylAlbum,
    onSpinNow: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalGroovePalette.current
    val accent = Color(album.accentColor)
    Row(
        modifier = Modifier
            .widthIn(max = 580.dp)
            .fillMaxWidth()
            .shadow(20.dp, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .background(palette.surfaceGlassStrong)
            .border(1.dp, palette.borderStrong, RoundedCornerShape(20.dp))
            .clickable(onClick = onDismiss)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = album.itemType.label.uppercase(),
                    color = accent,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "• ${album.year} • ${album.totalTrackCount} TRACKS • ${formatDurationMs(album.totalDurationMs)}",
                    color = palette.textMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp
                )
            }
            Text(
                text = album.title,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${album.artist} — ${album.genre}",
                color = palette.textSecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(palette.chipSelectedBg)
                .clickable(onClick = onSpinNow)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Spin Record",
                    tint = palette.chipSelectedText,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "SPIN",
                    color = palette.chipSelectedText,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.sp,
                    letterSpacing = 0.8.sp
                )
            }
        }
    }
}
