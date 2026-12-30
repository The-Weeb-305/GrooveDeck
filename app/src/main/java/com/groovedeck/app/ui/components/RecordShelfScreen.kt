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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Screen 1 — Clean 3D Cover-Flow / Record Shelf Browser:
 * - Center square album/playlist cover
 * - Immediate left/right neighbors tilted inward (~54 deg)
 * - Outer neighbors stacked edge-on ("flat/side" vinyl spines)
 * - Swipe horizontally to browse; flick fast to spin almost randomly with haptic ticks
 * - Tap centered cover for clean Album Info overlay
 * - Tap + Hold centered cover to drop onto the Picture-Disc Turntable
 */
@Composable
fun RecordShelfScreen(
    state: TurntableUiState,
    onSelectFilter: (ShelfFilter) -> Unit,
    onCenteredIndexChanged: (Int) -> Unit,
    onToggleAlbumInfo: () -> Unit,
    onDismissAlbumInfo: () -> Unit,
    onOpenTurntableForAlbum: (VinylAlbum) -> Unit,
    onOpenSettings: () -> Unit,
    onRefreshSpotify: () -> Unit,
    modifier: Modifier = Modifier
) {
    val items = state.visibleShelfItems
    val itemCount = items.size.coerceAtLeast(1)
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current

    val shelfPosition = remember { Animatable(state.shelfIndex.toFloat()) }
    var lastTickIndex by remember { mutableIntStateOf(state.shelfIndex) }

    // Keep animatable synced if filter changes or library reloads
    LaunchedEffect(state.shelfFilter, items.size) {
        val clamped = state.shelfIndex.coerceIn(0, (itemCount - 1).coerceAtLeast(0))
        shelfPosition.snapTo(clamped.toFloat())
        lastTickIndex = clamped
    }

    // Track current visually centered index for ambient glow + haptic ticks during fast spins
    val liveCenterWrapped = ShelfGeometry.wrapIndex(shelfPosition.value.roundToInt(), itemCount)
    LaunchedEffect(liveCenterWrapped) {
        if (liveCenterWrapped != lastTickIndex) {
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

    // Hold-to-play progress state on the centered cover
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
            .background(Color(0xFF09090B))
    ) {
        // Dynamic Album Ambient Glow Backdrop
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ambientAccent.copy(alpha = 0.24f),
                        ambientSecondary.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.48f),
                    radius = maxOf(size.width, size.height) * 0.62f
                ),
                radius = maxOf(size.width, size.height) * 0.62f,
                center = Offset(size.width * 0.5f, size.height * 0.48f)
            )
        }

        // Minimal Top Filter Pill & Corner Settings Icon
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 18.dp)
                .align(Alignment.TopCenter)
                .zIndex(200f)
        ) {
            // Subtle Brand Wordmark on left
            Text(
                text = "GROOVEDECK",
                color = Color.White.copy(alpha = 0.55f),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 2.2.sp,
                modifier = Modifier.align(Alignment.CenterStart)
            )

            // Clean Minimal Filter Pill (All / Albums / Playlists / Demo)
            ShelfFilterBar(
                selectedFilter = state.shelfFilter,
                onSelectFilter = {
                    onDismissAlbumInfo()
                    onSelectFilter(it)
                },
                modifier = Modifier.align(Alignment.Center)
            )

            // Right corner controls (Refresh + Settings/Spotify indicator)
            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (state.isLoadingSpotifyLibrary) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = GrooveColors.SpotifyGreen
                    )
                } else if (state.spotifyState is SpotifyConnectionState.Connected) {
                    IconButton(
                        onClick = onRefreshSpotify,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.06f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh Spotify Library",
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.07f))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                        .clickable(onClick = onOpenSettings),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Spotify Settings",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                    if (state.spotifyState is SpotifyConnectionState.Connected) {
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
        }

        // Main 3D Record Shelf Stage
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 68.dp, bottom = 52.dp),
            contentAlignment = Alignment.Center
        ) {
            val coverSizeDp = minOf(maxWidth * 0.42f, maxHeight * 0.72f).coerceIn(200.dp, 370.dp)
            val coverSizePx = with(density) { coverSizeDp.toPx() }
            val cameraDistPx = with(density) { 14f * density.density }

            // Horizontal swipe + high-velocity roulette fling container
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
                                            .coerceIn(0f, (itemCount - 1).toFloat())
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
                                        // Smooth decelerating roulette wheel glide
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

                    // Render visible center + tilted + outer stacked spines
                    if (abs(signedOffset) <= 4.6f) {
                        val tf = ShelfGeometry.computeCardTransform(signedOffset)
                        val isCenter = abs(signedOffset) < 0.35f
                        val holdScale by animateFloatAsState(
                            targetValue = if (isCenter && isHoldingCenter) 1.045f else 1f,
                            animationSpec = spring(dampingRatio = 0.7f, stiffness = 360f),
                            label = "holdScale"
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
                                }
                                .shadow(
                                    elevation = if (isCenter) 28.dp else 8.dp,
                                    shape = RoundedCornerShape(14.dp),
                                    ambientColor = ambientAccent,
                                    spotColor = Color.Black
                                )
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = if (isCenter) 1.2.dp else 0.8.dp,
                                    color = Color.White.copy(alpha = if (isCenter) 0.24f else 0.14f),
                                    shape = RoundedCornerShape(14.dp)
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
                                                    if (isCenter) {
                                                        onToggleAlbumInfo()
                                                    }
                                                } else if (!moved && !isCenter && duration < 340L) {
                                                    // Tapping a tilted/side cover smoothly brings it to center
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

                            // Subtle directional shading on tilted & side-edge vinyl sleeves
                            if (!isCenter) {
                                val dimAlpha = (abs(signedOffset) * 0.22f).coerceIn(0f, 0.62f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = dimAlpha))
                                )
                            }

                            // Hold-to-drop-vinyl luminous progress ring
                            if (isCenter && holdProgress > 0.04f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.32f * holdProgress)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Canvas(modifier = Modifier.size(86.dp)) {
                                        drawCircle(
                                            color = Color.White.copy(alpha = 0.2f),
                                            style = Stroke(width = 4.dp.toPx())
                                        )
                                        drawArc(
                                            color = Color.White,
                                            startAngle = -90f,
                                            sweepAngle = 360f * holdProgress,
                                            useCenter = false,
                                            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Minimalist Bottom Caption + Subtle Gesture Hint (clean & unobtrusive)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 22.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = centeredAlbum.title,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${centeredAlbum.artist}  •  Tap for info  •  Hold to spin",
                color = Color.White.copy(alpha = 0.52f),
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Tap-for-Album-Info Frosted Minimalist Overlay Card
        AnimatedVisibility(
            visible = state.showAlbumInfoOverlay,
            enter = fadeIn(tween(200)) + slideInVertically(tween(240)) { it / 4 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { it / 4 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 20.dp, start = 24.dp, end = 24.dp)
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
private fun ShelfFilterBar(
    selectedFilter: ShelfFilter,
    onSelectFilter: (ShelfFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(999.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ShelfFilter.entries.forEach { filter ->
            val selected = filter == selectedFilter
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (selected) Color.White else Color.Transparent)
                    .clickable { onSelectFilter(filter) }
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = filter.label.uppercase(),
                    color = if (selected) Color(0xFF0A0A0B) else Color.White.copy(alpha = 0.65f),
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
    val accent = Color(album.accentColor)
    Row(
        modifier = Modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xE8131215))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(20.dp))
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
                    color = Color.White.copy(alpha = 0.55f),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp
                )
            }
            Text(
                text = album.title,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${album.artist} — ${album.genre}",
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Quick Spin button (complements Tap+Hold gesture)
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White)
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
                    tint = Color(0xFF0A0A0B),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "SPIN",
                    color = Color(0xFF0A0A0B),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.sp,
                    letterSpacing = 0.8.sp
                )
            }
        }
    }
}
