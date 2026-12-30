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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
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
import com.groovedeck.app.model.VinylItemType
import com.groovedeck.app.model.VinylStyle
import com.groovedeck.app.ui.theme.GrooveColors
import com.groovedeck.app.ui.theme.LocalGroovePalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Screen 1 — Clean 3D Cover-Flow / Record Shelf Browser:
 * - Structured 3-band non-overlapping layout (Top Header, Weighted 3D Shelf Stage, Bottom Footer)
 * - Top minimal Search Bar (Albums, Songs, Playlists) + Filter Pill + Random Spin + Settings
 * - High-velocity roulette fling with optional haptic ticks
 * - Tap centered cover for 180° 3D back-cover sleeve flip (tracklist + Save ♥ + Spin)
 * - Tap + Hold to slide vinyl out of sleeve and drop onto the Turntable
 * - Non-overlapping "Now Spinning" mini-bar to jump right back to an active record
 */
@Composable
fun RecordShelfScreen(
    state: TurntableUiState,
    onSelectFilter: (ShelfFilter) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onCenteredIndexChanged: (Int) -> Unit,
    onToggleSleeveFlip: () -> Unit,
    onResetSleeveFlip: () -> Unit,
    onToggleSaveAlbum: (VinylAlbum) -> Unit,
    onRequestAlbumColors: (VinylAlbum) -> Unit,
    onRandomSpin: () -> Unit,
    onOpenTurntableForAlbum: (VinylAlbum) -> Unit,
    onResumeTurntable: () -> Unit,
    onTogglePlayPause: () -> Unit,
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
    val hapticsEnabled by rememberUpdatedState(state.settings.hapticsEnabled)

    val shelfPosition = remember { Animatable(state.shelfIndex.toFloat()) }
    var lastTickIndex by remember { mutableIntStateOf(state.shelfIndex) }

    LaunchedEffect(state.shelfFilter, state.searchQuery, items.size) {
        val clamped = state.shelfIndex.coerceIn(0, (safeCount - 1).coerceAtLeast(0))
        shelfPosition.snapTo(clamped.toFloat())
        lastTickIndex = clamped
    }

    // Random Spin Roulette Trigger
    var handledSpinNonce by remember { mutableIntStateOf(state.randomSpinNonce) }
    LaunchedEffect(state.randomSpinNonce) {
        if (state.randomSpinNonce != handledSpinNonce) {
            handledSpinNonce = state.randomSpinNonce
            if (itemCount >= 4) {
                val direction = if (Random.nextBoolean()) 1 else -1
                val delta = Random.nextInt(9, 19) * direction
                val target = (shelfPosition.value.roundToInt() + delta).toFloat()
                val durationMs = (900 + abs(delta) * 55).coerceIn(950, 1750)
                shelfPosition.animateTo(
                    targetValue = target,
                    animationSpec = tween(
                        durationMillis = durationMs,
                        easing = CubicBezierEasing(0.12f, 0.86f, 0.22f, 1.0f)
                    )
                )
            } else if (itemCount in 2..3) {
                val currentIdx = ShelfGeometry.wrapIndex(shelfPosition.value.roundToInt(), itemCount)
                val candidates = (0 until itemCount).filter { it != currentIdx }
                val target = candidates[Random.nextInt(candidates.size)].toFloat()
                shelfPosition.animateTo(
                    targetValue = target,
                    animationSpec = spring(
                        dampingRatio = 0.72f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
        }
    }

    val liveCenterWrapped = if (itemCount > 0) {
        ShelfGeometry.wrapIndex(shelfPosition.value.roundToInt(), itemCount)
    } else 0

    LaunchedEffect(liveCenterWrapped, itemCount) {
        if (itemCount > 0) {
            for (offset in -1..1) {
                val neighborIdx = ShelfGeometry.wrapIndex(liveCenterWrapped + offset, itemCount)
                items.getOrNull(neighborIdx)?.let(onRequestAlbumColors)
            }
            if (liveCenterWrapped != lastTickIndex) {
                lastTickIndex = liveCenterWrapped
                if (hapticsEnabled) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onCenteredIndexChanged(liveCenterWrapped)
            }
        }
    }

    val centeredAlbum = items.getOrElse(liveCenterWrapped) { state.selectedAlbum }
    val resolvedAccentArgb = state.resolveAccentArgb(centeredAlbum)
    val resolvedSecondaryArgb = state.resolveSecondaryArgb(centeredAlbum)

    val ambientAccent by animateColorAsState(
        targetValue = Color(resolvedAccentArgb),
        animationSpec = tween(durationMillis = 480),
        label = "shelfAmbientAccent"
    )
    val ambientSecondary by animateColorAsState(
        targetValue = Color(resolvedSecondaryArgb),
        animationSpec = tween(durationMillis = 480),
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
                    if (hapticsEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    latestOpenTurntable(latestCenteredAlbum)
                    break
                }
                delay(16L)
            }
        } else {
            holdProgress = 0f
        }
    }

    val isSpotifyConnected = state.spotifyState is SpotifyConnectionState.Connected
    val showNowSpinningMiniBar = state.hasActiveDeckSession &&
        (state.isActivelyPlaying || state.positionMs > 0L)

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

        // Strict 3-Band Non-Overlapping Column: Top Bar -> Weighted 3D Stage -> Bottom Footer
        Column(modifier = Modifier.fillMaxSize()) {
            // Band 1: Top Search + Filter + Actions Bar
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp)
                    .zIndex(200f)
            ) {
                val isWideTop = maxWidth >= 900.dp
                if (isWideTop) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TopSearchPill(
                            query = state.searchQuery,
                            isSearching = state.isSearchingSpotify,
                            isSpotifyConnected = isSpotifyConnected,
                            accentColor = ambientAccent,
                            onQueryChange = {
                                onResetSleeveFlip()
                                onSearchQueryChange(it)
                            },
                            modifier = Modifier.widthIn(min = 180.dp, max = 235.dp)
                        )

                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            ShelfFilterBar(
                                filters = state.availableFilters,
                                selectedFilter = state.shelfFilter,
                                accentColor = ambientAccent,
                                onSelectFilter = {
                                    onResetSleeveFlip()
                                    onSelectFilter(it)
                                }
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (items.size > 1) {
                                IconButton(
                                    onClick = onRandomSpin,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(palette.surfacePill)
                                        .border(1.dp, palette.borderSubtle, CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Casino,
                                        contentDescription = "Random Roulette Spin",
                                        tint = ambientAccent,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }

                            if (state.isLoadingSpotifyLibrary) {
                                Box(
                                    modifier = Modifier.size(40.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = ambientAccent
                                    )
                                }
                            } else if (isSpotifyConnected) {
                                IconButton(
                                    onClick = onRefreshSpotify,
                                    modifier = Modifier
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
                                isSpotifyConnected = isSpotifyConnected,
                                onClick = onOpenSettings
                            )
                        }
                    }
                } else {
                    // Compact / Portrait 2-row Top Bar (never overlaps covers below!)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TopSearchPill(
                                query = state.searchQuery,
                                isSearching = state.isSearchingSpotify,
                                isSpotifyConnected = isSpotifyConnected,
                                accentColor = ambientAccent,
                                onQueryChange = {
                                    onResetSleeveFlip()
                                    onSearchQueryChange(it)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            if (items.size > 1) {
                                IconButton(
                                    onClick = onRandomSpin,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(palette.surfacePill)
                                        .border(1.dp, palette.borderSubtle, CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Casino,
                                        contentDescription = "Random Roulette Spin",
                                        tint = ambientAccent,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            if (isSpotifyConnected && !state.isLoadingSpotifyLibrary) {
                                IconButton(
                                    onClick = onRefreshSpotify,
                                    modifier = Modifier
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
                                isSpotifyConnected = isSpotifyConnected,
                                onClick = onOpenSettings
                            )
                        }
                        ShelfFilterBar(
                            filters = state.availableFilters,
                            selectedFilter = state.shelfFilter,
                            accentColor = ambientAccent,
                            onSelectFilter = {
                                onResetSleeveFlip()
                                onSelectFilter(it)
                            }
                        )
                    }
                }
            }

            // Band 2: Main Oversized 3D Record Shelf Stage (weighted to exact remaining middle height)
            if (items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val demoHiddenWithoutSpotify = state.settings.hideDemoTracks && !isSpotifyConnected
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (demoHiddenWithoutSpotify) "Connect Spotify in Settings" else "No matching records",
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = if (demoHiddenWithoutSpotify) {
                                "Demo records are hidden — sign in to Spotify or re-enable Demo tracks in Settings"
                            } else {
                                "Try a different search or filter"
                            },
                            color = palette.textMuted,
                            fontSize = 13.sp
                        )
                        if (demoHiddenWithoutSpotify) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(GrooveColors.SpotifyGreen)
                                    .clickable(onClick = onOpenSettings)
                                    .padding(horizontal = 20.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "OPEN SETTINGS",
                                    color = Color(0xFF0A0A0C),
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    letterSpacing = 0.9.sp
                                )
                            }
                        }
                    }
                }
            } else {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val coverSizeDp = minOf(maxWidth * 0.45f, maxHeight * 0.90f).coerceIn(190.dp, 540.dp)
                    val isCompactJacket = coverSizeDp < 300.dp
                    val coverSizePx = with(density) { coverSizeDp.toPx() }
                    val cameraDistPx = with(density) { 16f * density.density }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(itemCount, coverSizePx) {
                                val velocityTracker = VelocityTracker()
                                detectHorizontalDragGestures(
                                    onDragStart = {
                                        velocityTracker.resetTracking()
                                        isHoldingCenter = false
                                        onResetSleeveFlip()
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
                                val cardAccent = Color(state.resolveAccentArgb(album))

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

                                val flipAngleDeg by animateFloatAsState(
                                    targetValue = if (isCenter && state.isSleeveFlipped) 180f else 0f,
                                    animationSpec = spring(
                                        dampingRatio = 0.82f,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    label = "sleeveFlipAngle"
                                )
                                val showingBackFace = flipAngleDeg > 90f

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
                                            if (state.vinylStyle == VinylStyle.PICTURE_DISC) {
                                                AlbumArtworkSurface(
                                                    album = album,
                                                    showTextOverlay = false,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                            Canvas(modifier = Modifier.fillMaxSize()) {
                                                val r = size.minDimension / 2f
                                                val c = Offset(size.width / 2f, size.height / 2f)
                                                if (state.vinylStyle == VinylStyle.CLASSIC_VINYL) {
                                                    drawCircle(color = Color(album.vinylColor), radius = r, center = c)
                                                    drawCircle(color = cardAccent, radius = r * 0.36f, center = c)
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

                                    // 3D Flippable Record Jacket
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                rotationY = flipAngleDeg
                                                cameraDistance = cameraDistPx
                                            }
                                            .shadow(
                                                elevation = if (isCenter) 30.dp else 10.dp,
                                                shape = RoundedCornerShape(16.dp),
                                                ambientColor = ambientAccent,
                                                spotColor = Color.Black
                                            )
                                            .clip(RoundedCornerShape(16.dp))
                                            .border(
                                                width = if (isCenter) 1.3.dp else 0.9.dp,
                                                color = if (isCenter) ambientAccent.copy(alpha = 0.55f) else palette.borderSubtle,
                                                shape = RoundedCornerShape(16.dp)
                                            )
                                            .pointerInput(idx, isCenter, state.isSleeveFlipped) {
                                                awaitEachGesture {
                                                    val down = awaitFirstDown(requireUnconsumed = false)
                                                    val downTime = System.currentTimeMillis()
                                                    if (isCenter && !state.isSleeveFlipped) {
                                                        isHoldingCenter = true
                                                    }
                                                    var moved = false
                                                    var childConsumed = down.isConsumed
                                                    while (true) {
                                                        val event = awaitPointerEvent()
                                                        if (event.changes.any { it.isConsumed }) {
                                                            childConsumed = true
                                                            isHoldingCenter = false
                                                        }
                                                        val change = event.changes.firstOrNull { it.id == down.id }
                                                        if (change == null || !change.pressed) {
                                                            val duration = System.currentTimeMillis() - downTime
                                                            isHoldingCenter = false
                                                            if (!moved && !childConsumed && duration < 340L) {
                                                                if (isCenter) {
                                                                    onToggleSleeveFlip()
                                                                } else {
                                                                    onResetSleeveFlip()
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
                                        if (!showingBackFace) {
                                            AlbumArtworkSurface(
                                                album = album,
                                                showTextOverlay = album.coverUrl.isNullOrBlank(),
                                                modifier = Modifier.fillMaxSize()
                                            )

                                            if (album.itemType == VinylItemType.SONG) {
                                                Row(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(12.dp)
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .background(Color(0xCC0D0D10))
                                                        .border(1.dp, cardAccent.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.MusicNote,
                                                        contentDescription = null,
                                                        tint = cardAccent,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Text(
                                                        text = "SONG",
                                                        color = Color.White,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 9.sp,
                                                        letterSpacing = 0.8.sp
                                                    )
                                                }
                                            }

                                            if (!isCenter) {
                                                val dimAlpha = (abs(signedOffset) * (if (palette.isDark) 0.22f else 0.14f))
                                                    .coerceIn(0f, if (palette.isDark) 0.62f else 0.42f)
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(Color.Black.copy(alpha = dimAlpha))
                                                )
                                            }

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
                                                            color = cardAccent,
                                                            startAngle = -90f,
                                                            sweepAngle = 360f * holdProgress,
                                                            useCenter = false,
                                                            style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            val canSaveToLibrary = isSpotifyConnected &&
                                                !album.isDemo &&
                                                album.itemType != VinylItemType.PLAYLIST &&
                                                album.id != "sp-liked-songs"
                                            AlbumBackCoverSurface(
                                                album = album,
                                                accentColor = cardAccent,
                                                secondaryColor = Color(state.resolveSecondaryArgb(album)),
                                                isCompact = isCompactJacket,
                                                canSaveToLibrary = canSaveToLibrary,
                                                isSavedInLibrary = state.isAlbumSavedInSpotify(album),
                                                onToggleSave = { onToggleSaveAlbum(album) },
                                                onSpinNow = { onOpenTurntableForAlbum(album) },
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .graphicsLayer { scaleX = -1f }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Band 3: Non-Overlapping Bottom Footer (Centered Caption + "Now Spinning" Mini-Bar)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 12.dp)
            ) {
                val sideBySideFooter = maxWidth >= 920.dp
                if (sideBySideFooter) {
                    val captionMaxWidth = if (showNowSpinningMiniBar) {
                        (maxWidth - 580.dp).coerceAtLeast(220.dp)
                    } else {
                        (maxWidth - 48.dp).coerceAtLeast(260.dp)
                    }
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (items.isNotEmpty()) {
                            ShelfBottomCaption(
                                album = centeredAlbum,
                                isSleeveFlipped = state.isSleeveFlipped,
                                isSpotifyConnected = isSpotifyConnected,
                                isSaved = state.isAlbumSavedInSpotify(centeredAlbum),
                                accentColor = ambientAccent,
                                onToggleSave = { onToggleSaveAlbum(centeredAlbum) },
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .widthIn(max = captionMaxWidth)
                            )
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = showNowSpinningMiniBar,
                            enter = fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 2 },
                            exit = fadeOut(tween(180)) + slideOutVertically(tween(220)) { it / 2 },
                            modifier = Modifier.align(Alignment.CenterEnd)
                        ) {
                            val spinningAccent = Color(state.resolveAccentArgb(state.selectedAlbum))
                            NowSpinningShelfMiniBar(
                                album = state.selectedAlbum,
                                trackTitle = state.currentTrack?.title ?: state.selectedAlbum.title,
                                isPlaying = state.isActivelyPlaying,
                                platterAngleDeg = state.platterAngleDeg,
                                accentColor = spinningAccent,
                                onResumeTurntable = onResumeTurntable,
                                onTogglePlayPause = onTogglePlayPause
                            )
                        }
                    }
                } else {
                    // Portrait / compact landscape: stack caption and mini-bar cleanly with zero overlap
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (items.isNotEmpty()) {
                            ShelfBottomCaption(
                                album = centeredAlbum,
                                isSleeveFlipped = state.isSleeveFlipped,
                                isSpotifyConnected = isSpotifyConnected,
                                isSaved = state.isAlbumSavedInSpotify(centeredAlbum),
                                accentColor = ambientAccent,
                                onToggleSave = { onToggleSaveAlbum(centeredAlbum) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        AnimatedVisibility(
                            visible = showNowSpinningMiniBar,
                            enter = fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 2 },
                            exit = fadeOut(tween(180)) + slideOutVertically(tween(220)) { it / 2 }
                        ) {
                            val spinningAccent = Color(state.resolveAccentArgb(state.selectedAlbum))
                            NowSpinningShelfMiniBar(
                                album = state.selectedAlbum,
                                trackTitle = state.currentTrack?.title ?: state.selectedAlbum.title,
                                isPlaying = state.isActivelyPlaying,
                                platterAngleDeg = state.platterAngleDeg,
                                accentColor = spinningAccent,
                                onResumeTurntable = onResumeTurntable,
                                onTogglePlayPause = onTogglePlayPause
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShelfBottomCaption(
    album: VinylAlbum,
    isSleeveFlipped: Boolean,
    isSpotifyConnected: Boolean,
    isSaved: Boolean,
    accentColor: Color,
    onToggleSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGroovePalette.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = album.title,
                color = palette.textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (isSpotifyConnected &&
                !album.isDemo &&
                album.itemType != VinylItemType.PLAYLIST &&
                album.id != "sp-liked-songs"
            ) {
                Icon(
                    imageVector = if (isSaved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isSaved) "Remove from Spotify Library" else "Save to Spotify Library",
                    tint = if (isSaved) accentColor else palette.textMuted,
                    modifier = Modifier
                        .size(19.dp)
                        .clickable(onClick = onToggleSave)
                )
            }
        }
        Text(
            text = if (isSleeveFlipped) {
                "${album.artist}  •  Tap jacket to flip front  •  Tap SPIN to play"
            } else {
                "${album.artist}  •  Tap to flip sleeve  •  Hold to spin"
            },
            color = palette.textMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun NowSpinningShelfMiniBar(
    album: VinylAlbum,
    trackTitle: String,
    isPlaying: Boolean,
    platterAngleDeg: Float,
    accentColor: Color,
    onResumeTurntable: () -> Unit,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGroovePalette.current
    val onAccentText = if (accentColor.luminance() > 0.52f) Color(0xFF0B0A0C) else Color.White

    Row(
        modifier = modifier
            .widthIn(min = 205.dp, max = 268.dp)
            .shadow(
                elevation = 14.dp,
                shape = RoundedCornerShape(999.dp),
                ambientColor = accentColor,
                spotColor = Color.Black
            )
            .clip(RoundedCornerShape(999.dp))
            .background(palette.surfaceGlassStrong)
            .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
            .clickable(onClick = onResumeTurntable)
            .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .rotate(platterAngleDeg)
                .clip(CircleShape)
                .border(1.dp, accentColor.copy(alpha = 0.7f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            AlbumArtworkSurface(
                album = album,
                showTextOverlay = false,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0A0A0C))
                    .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = if (isPlaying) "NOW SPINNING" else "ON PLATTER",
                color = accentColor,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 8.sp,
                letterSpacing = 1.sp,
                maxLines = 1
            )
            Text(
                text = trackTitle,
                color = palette.textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(accentColor)
                .clickable(onClick = onTogglePlayPause),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = onAccentText,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
private fun AlbumBackCoverSurface(
    album: VinylAlbum,
    accentColor: Color,
    secondaryColor: Color,
    isCompact: Boolean,
    canSaveToLibrary: Boolean,
    isSavedInLibrary: Boolean,
    onToggleSave: () -> Unit,
    onSpinNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGroovePalette.current
    val onAccentText = if (accentColor.luminance() > 0.52f) Color(0xFF101012) else Color.White
    val isLoadingTracks = !album.isDemo &&
        album.tracks.size <= 1 &&
        album.tracks.firstOrNull()?.id?.endsWith("-loading") == true

    val jacketBg = if (palette.isDark) Color(0xFF131317) else Color(0xFFF6F4EF)

    Box(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        jacketBg,
                        secondaryColor.copy(alpha = if (palette.isDark) 0.40f else 0.14f),
                        jacketBg
                    )
                )
            )
            .padding(if (isCompact) 14.dp else 22.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 7.dp else 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "${album.itemType.label.uppercase()}  •  ${album.year}  •  ${album.totalTrackCount} TRACKS",
                        color = accentColor,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        letterSpacing = 0.8.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = album.title,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isCompact) 15.sp else 18.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = album.artist,
                        color = palette.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (canSaveToLibrary) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSavedInLibrary) accentColor.copy(alpha = 0.20f)
                                    else palette.surfacePill
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isSavedInLibrary) accentColor else palette.borderSubtle,
                                    shape = CircleShape
                                )
                                .clickable(onClick = onToggleSave),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isSavedInLibrary) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = if (isSavedInLibrary) "Remove from Library" else "Save to Library",
                                tint = if (isSavedInLibrary) accentColor else palette.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(accentColor)
                            .clickable(onClick = onSpinNow)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Spin Record",
                                tint = onAccentText,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "SPIN",
                                color = onAccentText,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp,
                                letterSpacing = 0.7.sp
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = accentColor.copy(alpha = 0.28f), thickness = 1.dp)

            if (isLoadingTracks) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = accentColor
                        )
                        Text(
                            text = "Reading sleeve tracklist...",
                            color = palette.textMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    album.tracks.forEachIndexed { idx, track ->
                        val isHighlightedSong = (album.itemType == VinylItemType.SONG || album.catalogCode == "RECENTLY SPUN") &&
                            idx == album.initialTrackIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isHighlightedSong) accentColor.copy(alpha = 0.14f)
                                    else Color.Transparent
                                )
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "%02d".format(idx + 1),
                                    color = if (isHighlightedSong) accentColor else palette.textMuted,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = track.title,
                                    color = if (isHighlightedSong) accentColor else palette.textPrimary,
                                    fontWeight = if (isHighlightedSong) FontWeight.SemiBold else FontWeight.Normal,
                                    fontSize = if (isCompact) 12.sp else 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = formatDurationMs(track.durationMs),
                                color = palette.textMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.borderSubtle, thickness = 1.dp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = album.catalogCode,
                    color = palette.textMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    letterSpacing = 0.9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "TOTAL ${formatDurationMs(album.totalDurationMs)}",
                    color = palette.textMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    letterSpacing = 0.8.sp
                )
            }
        }
    }
}

@Composable
private fun TopSearchPill(
    query: String,
    isSearching: Boolean,
    isSpotifyConnected: Boolean,
    accentColor: Color,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGroovePalette.current
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(palette.surfacePill)
            .border(
                width = 1.dp,
                color = if (query.isNotEmpty()) accentColor.copy(alpha = 0.6f) else palette.borderSubtle,
                shape = RoundedCornerShape(999.dp)
            )
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = "Search",
            tint = if (query.isNotEmpty()) accentColor else palette.textMuted,
            modifier = Modifier.size(17.dp)
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (query.isEmpty()) {
                Text(
                    text = if (isSpotifyConnected) "Search albums, songs..." else "Search records...",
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
                cursorBrush = SolidColor(accentColor),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (isSearching) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 1.8.dp,
                color = accentColor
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
    filters: List<ShelfFilter>,
    selectedFilter: ShelfFilter,
    accentColor: Color,
    onSelectFilter: (ShelfFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGroovePalette.current
    val onAccentText = if (accentColor.luminance() > 0.52f) Color(0xFF101012) else Color.White
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(palette.surfacePill)
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(999.dp))
            .horizontalScroll(rememberScrollState())
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        filters.forEach { filter ->
            val selected = filter == selectedFilter
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (selected) accentColor else Color.Transparent)
                    .clickable { onSelectFilter(filter) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = filter.label.uppercase(),
                    color = if (selected) onAccentText else palette.textSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 0.8.sp
                )
            }
        }
    }
}
