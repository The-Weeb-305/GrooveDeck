package com.groovedeck.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.groovedeck.app.audio.TurntablePhysics
import com.groovedeck.app.model.PlaybackSource
import com.groovedeck.app.model.RpmMode
import com.groovedeck.app.model.SpotifyConnectionState
import com.groovedeck.app.model.TurntableUiState
import com.groovedeck.app.model.VinylTrack
import com.groovedeck.app.ui.theme.GrooveColors
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Screen 2 — Ultra-Clean Full-Bleed Picture-Disc Turntable ("After Tap + Hold"):
 * - Oversized spinning Picture-Disc vinyl on the left/center with realistic glossy grooves & spindle hole
 * - Bottom-right articulated tonearm sweeping cleanly onto the lower-right groove
 * - Only minimal corner icons (Back to Shelf & Settings) on the main stage
 * - Bottom-right pull-up tab (^) expanding into a frosted Tracklist + Deck Controls drawer
 */
@Composable
fun MinimalTurntableScreen(
    state: TurntableUiState,
    onBackToShelf: () -> Unit,
    onOpenSettings: () -> Unit,
    onPlatterTouchStart: () -> Unit,
    onPlatterRotateDrag: (deltaDeg: Float, dtSec: Float) -> Unit,
    onPlatterTouchEnd: () -> Unit,
    onTonearmToggle: () -> Unit,
    onTonearmDragStart: () -> Unit,
    onTonearmDragProgress: (Float) -> Unit,
    onTonearmDragEnd: (droppedOnRecord: Boolean) -> Unit,
    onToggleStartStop: () -> Unit,
    onSelectRpm: (RpmMode) -> Unit,
    onPitchChange: (Float) -> Unit,
    onResetPitch: () -> Unit,
    onCrackleChange: (Float) -> Unit,
    onSelectTrack: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var isDrawerOpen by remember { mutableStateOf(false) }

    val latestPlatterStart by rememberUpdatedState(onPlatterTouchStart)
    val latestPlatterDrag by rememberUpdatedState(onPlatterRotateDrag)
    val latestPlatterEnd by rememberUpdatedState(onPlatterTouchEnd)
    val latestTonearmToggle by rememberUpdatedState(onTonearmToggle)
    val latestTonearmDragStart by rememberUpdatedState(onTonearmDragStart)
    val latestTonearmDragProgress by rememberUpdatedState(onTonearmDragProgress)
    val latestTonearmDragEnd by rememberUpdatedState(onTonearmDragEnd)

    val album = state.selectedAlbum
    val ambientAccent by animateColorAsState(
        targetValue = Color(album.accentColor),
        animationSpec = tween(550),
        label = "playerAmbientAccent"
    )
    val ambientSecondary by animateColorAsState(
        targetValue = Color(album.secondaryColor),
        animationSpec = tween(550),
        label = "playerAmbientSecondary"
    )

    val boundaries = remember(album.id, album.tracks.size) {
        TurntablePhysics.trackGrooveBoundaries(album)
    }

    // Bottom-right tonearm sweeps counter-clockwise from resting (+18 deg) onto outer (-10 deg) to inner (-36 deg)
    val targetArmAngle = if (!state.isTonearmOnRecord) {
        20f
    } else {
        -10f - 28f * state.grooveProgress.coerceIn(0f, 1f)
    }
    val smoothArmAngle by animateFloatAsState(
        targetValue = targetArmAngle,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 240f),
        label = "bottomRightTonearm"
    )
    val displayArmAngle = if (state.isDraggingTonearm) targetArmAngle else smoothArmAngle

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF08080A))
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val isLandscapeWide = maxWidth >= 720.dp

        // Oversized vinyl disc positioned dramatically on the left (matching sketch 2)
        val vinylRadiusPx = if (isLandscapeWide) {
            minOf(heightPx * 0.445f, widthPx * 0.34f).coerceAtLeast(140f)
        } else {
            minOf(widthPx * 0.43f, heightPx * 0.33f).coerceAtLeast(120f)
        }
        val vinylCenter = if (isLandscapeWide) {
            Offset(x = widthPx * 0.355f, y = heightPx * 0.50f)
        } else {
            Offset(x = widthPx * 0.47f, y = heightPx * 0.40f)
        }
        val innerSpindleLimitPx = vinylRadiusPx * 0.22f

        // Bottom-right tonearm pivot right beside the lower-right edge of the giant vinyl
        val pivotCenter = if (isLandscapeWide) {
            Offset(
                x = (vinylCenter.x + vinylRadiusPx * 1.18f).coerceAtMost(widthPx - 120f),
                y = (vinylCenter.y + vinylRadiusPx * 0.74f).coerceAtMost(heightPx - 64f)
            )
        } else {
            Offset(
                x = (widthPx - 68f),
                y = (vinylCenter.y + vinylRadiusPx * 0.88f).coerceAtMost(heightPx - 120f)
            )
        }
        val armLengthPx = vinylRadiusPx * 1.12f

        // 1. Dynamic Ambient Glow Backdrop
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ambientAccent.copy(alpha = 0.26f),
                        ambientSecondary.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = vinylCenter,
                    radius = vinylRadiusPx * 1.85f
                ),
                radius = vinylRadiusPx * 1.85f,
                center = vinylCenter
            )
        }

        // 2. Interactive Vinyl & Bottom-Right Tonearm Gesture Layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(vinylCenter, vinylRadiusPx, pivotCenter) {
                    var mode = PlayerTouchMode.NONE
                    var lastAngleRad = 0f
                    var lastEventNs = 0L
                    var lastGroove = state.grooveProgress

                    detectDragGestures(
                        onDragStart = { start ->
                            val distFromVinyl = hypot(start.x - vinylCenter.x, start.y - vinylCenter.y)
                            val distFromPivot = hypot(start.x - pivotCenter.x, start.y - pivotCenter.y)
                            val isTonearmZone =
                                (start.x > vinylCenter.x + vinylRadiusPx * 0.62f &&
                                    start.y > vinylCenter.y - vinylRadiusPx * 0.15f &&
                                    distFromPivot < armLengthPx * 1.15f)

                            if (isTonearmZone) {
                                mode = PlayerTouchMode.TONEARM
                                latestTonearmDragStart()
                                val g = mapRadialGroove(start, vinylCenter, vinylRadiusPx, innerSpindleLimitPx)
                                lastGroove = g
                                if (g >= 0f) latestTonearmDragProgress(g)
                            } else if (distFromVinyl <= vinylRadiusPx * 1.05f) {
                                mode = PlayerTouchMode.VINYL
                                lastAngleRad = atan2(start.y - vinylCenter.y, start.x - vinylCenter.x)
                                lastEventNs = System.nanoTime()
                                latestPlatterStart()
                            } else {
                                mode = PlayerTouchMode.NONE
                            }
                        },
                        onDrag = { change, _ ->
                            when (mode) {
                                PlayerTouchMode.VINYL -> {
                                    change.consume()
                                    val now = System.nanoTime()
                                    val dt = ((now - lastEventNs) / 1_000_000_000.0).toFloat().coerceAtLeast(0.004f)
                                    val currRad = atan2(
                                        change.position.y - vinylCenter.y,
                                        change.position.x - vinylCenter.x
                                    )
                                    val deltaDeg = TurntablePhysics.normalizeAngleDeltaDegrees(lastAngleRad, currRad)
                                    lastAngleRad = currRad
                                    lastEventNs = now
                                    latestPlatterDrag(deltaDeg, dt)
                                }
                                PlayerTouchMode.TONEARM -> {
                                    change.consume()
                                    val g = mapRadialGroove(change.position, vinylCenter, vinylRadiusPx, innerSpindleLimitPx)
                                    lastGroove = g
                                    if (g >= 0f) latestTonearmDragProgress(g)
                                }
                                PlayerTouchMode.NONE -> Unit
                            }
                        },
                        onDragEnd = {
                            when (mode) {
                                PlayerTouchMode.VINYL -> latestPlatterEnd()
                                PlayerTouchMode.TONEARM -> latestTonearmDragEnd(lastGroove >= 0f)
                                PlayerTouchMode.NONE -> Unit
                            }
                            mode = PlayerTouchMode.NONE
                        },
                        onDragCancel = {
                            when (mode) {
                                PlayerTouchMode.VINYL -> latestPlatterEnd()
                                PlayerTouchMode.TONEARM -> latestTonearmDragEnd(lastGroove >= 0f)
                                PlayerTouchMode.NONE -> Unit
                            }
                            mode = PlayerTouchMode.NONE
                        }
                    )
                }
                .pointerInput(vinylCenter, vinylRadiusPx, pivotCenter) {
                    detectTapGestures { tap ->
                        val distFromPivot = hypot(tap.x - pivotCenter.x, tap.y - pivotCenter.y)
                        val isTonearmTap = tap.x > vinylCenter.x + vinylRadiusPx * 0.68f &&
                            distFromPivot < armLengthPx * 1.15f
                        if (isTonearmTap) {
                            latestTonearmToggle()
                        } else {
                            val dist = hypot(tap.x - vinylCenter.x, tap.y - vinylCenter.y)
                            if (dist in innerSpindleLimitPx..(vinylRadiusPx * 0.98f)) {
                                val g = mapRadialGroove(tap, vinylCenter, vinylRadiusPx, innerSpindleLimitPx)
                                if (g >= 0f) {
                                    latestTonearmDragProgress(g)
                                    latestTonearmDragEnd(true)
                                }
                            } else if (dist < innerSpindleLimitPx) {
                                // Tapping center spindle toggles Play/Pause cleanly
                                onToggleStartStop()
                            }
                        }
                    }
                }
        ) {
            // Soft outer drop shadow & thin machined platter rim beneath the Picture Disc
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xDD000000), Color.Transparent),
                        center = Offset(vinylCenter.x + 8f, vinylCenter.y + 14f),
                        radius = vinylRadiusPx * 1.10f
                    ),
                    radius = vinylRadiusPx * 1.10f,
                    center = Offset(vinylCenter.x + 8f, vinylCenter.y + 14f)
                )
                // Sleek dark anodized platter edge ring
                drawCircle(
                    color = Color(0xFF1A191D),
                    radius = vinylRadiusPx * 1.022f,
                    center = vinylCenter
                )
            }

            // Full-Bleed Spinning Picture-Disc Artwork!
            val discDiameterDp = with(density) { (vinylRadiusPx * 2f).toDp() }
            val discOffsetX = (vinylCenter.x - vinylRadiusPx).roundToInt()
            val discOffsetY = (vinylCenter.y - vinylRadiusPx).roundToInt()

            Box(
                modifier = Modifier
                    .offset { IntOffset(discOffsetX, discOffsetY) }
                    .size(discDiameterDp)
                    .rotate(state.platterAngleDeg)
                    .clip(CircleShape)
            ) {
                AlbumArtworkSurface(
                    album = album,
                    showTextOverlay = album.coverUrl.isNullOrBlank(),
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Translucent Vinyl Micro-Grooves, Glossy Sheen, Active Track Groove & Center Spindle Hole (`o`)
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawPictureDiscGroovesAndSpindle(
                    center = vinylCenter,
                    vinylRadius = vinylRadiusPx,
                    innerLimit = innerSpindleLimitPx,
                    angleDeg = state.platterAngleDeg,
                    trackBoundaries = boundaries,
                    activeGroove = if (state.isTonearmOnRecord || state.isDraggingTonearm) state.grooveProgress else null,
                    isScratching = state.isScratching,
                    accentColor = ambientAccent
                )
            }

            // Articulated Bottom-Right Tonearm (matching Sketch 2's lower-right pivot & inward sweep)
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawBottomRightTonearm(
                    pivot = pivotCenter,
                    armLength = armLengthPx,
                    angleDeg = displayArmAngle,
                    isNeedleActive = state.isActivelyPlaying,
                    isDragging = state.isDraggingTonearm,
                    accentColor = ambientAccent
                )
            }
        }

        // 3. Minimal Corner Navigation Icons ONLY (Ultra-clean aesthetic!)
        // Top-Left: Back to Shelf
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(20.dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.07f))
                .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                .clickable(onClick = onBackToShelf)
                .zIndex(100f),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back to Record Shelf",
                tint = Color.White.copy(alpha = 0.88f),
                modifier = Modifier.size(20.dp)
            )
        }

        // Top-Right: Settings / Spotify
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(20.dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.07f))
                .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                .clickable(onClick = onOpenSettings)
                .zIndex(100f),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = "Spotify Settings",
                tint = Color.White.copy(alpha = 0.88f),
                modifier = Modifier.size(19.dp)
            )
            if (state.spotifyState is SpotifyConnectionState.Connected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(GrooveColors.SpotifyGreen)
                )
            }
        }

        // Subtle live scratch indicator only while actively scratching
        AnimatedVisibility(
            visible = state.isScratching || state.isDraggingTonearm,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 24.dp)
                .zIndex(110f)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xCC121114))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                val badge = if (state.isScratching) {
                    "SCRATCH  ${"%+.2f".format(state.scratchRate)}x"
                } else {
                    "DROP ON  ${state.currentTrack?.title ?: "TRACK ${state.currentTrackIndex + 1}"}"
                }
                Text(
                    text = badge,
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 0.9.sp
                )
            }
        }

        // 4. Bottom-Right "Swipe up for track list" Handle (^) matching Sketch 2!
        if (!isDrawerOpen) {
            var swipeDragAcc by remember { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 24.dp)
                    .width(if (isLandscapeWide) 240.dp else 210.dp)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(Color(0xCC161519))
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                    )
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { swipeDragAcc = 0f },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                swipeDragAcc += dragAmount
                                if (swipeDragAcc < -36f) {
                                    isDrawerOpen = true
                                }
                            }
                        )
                    }
                    .clickable { isDrawerOpen = true }
                    .padding(horizontal = 18.dp, vertical = 12.dp)
                    .zIndex(120f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = "Swipe up for tracklist",
                        tint = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = state.currentTrack?.title ?: album.title,
                        color = Color.White.copy(alpha = 0.88f),
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "TRACKS & DECK",
                        color = Color.White.copy(alpha = 0.42f),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        letterSpacing = 1.2.sp
                    )
                }
            }
        }

        // 5. Swipe-Up Tracklist & Deck Controls Glass Drawer (anchored right on tablets)
        AnimatedVisibility(
            visible = isDrawerOpen,
            enter = fadeIn(tween(180)) + slideInVertically(tween(260)) { it },
            exit = fadeOut(tween(160)) + slideOutVertically(tween(220)) { it },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    top = if (isLandscapeWide) 76.dp else 110.dp,
                    end = if (isLandscapeWide) 20.dp else 0.dp,
                    start = if (isLandscapeWide) 0.dp else 0.dp
                )
                .width(if (isLandscapeWide) 390.dp else maxWidth)
                .fillMaxHeight()
                .zIndex(180f)
        ) {
            SwipeUpTracklistDrawer(
                state = state,
                accentColor = ambientAccent,
                onDismiss = { isDrawerOpen = false },
                onSelectTrack = { idx ->
                    onSelectTrack(idx)
                },
                onToggleStartStop = onToggleStartStop,
                onSelectRpm = onSelectRpm,
                onPitchChange = onPitchChange,
                onResetPitch = onResetPitch,
                onCrackleChange = onCrackleChange
            )
        }
    }
}

private enum class PlayerTouchMode { NONE, VINYL, TONEARM }

private fun mapRadialGroove(
    touch: Offset,
    center: Offset,
    vinylRadius: Float,
    innerLimit: Float
): Float {
    val dist = hypot(touch.x - center.x, touch.y - center.y)
    if (dist > vinylRadius * 1.08f) return -1f
    val outer = vinylRadius * 0.94f
    val inner = innerLimit * 1.25f
    return ((outer - dist) / (outer - inner)).coerceIn(0f, 0.99f)
}

private fun DrawScope.drawPictureDiscGroovesAndSpindle(
    center: Offset,
    vinylRadius: Float,
    innerLimit: Float,
    angleDeg: Float,
    trackBoundaries: List<Float>,
    activeGroove: Float?,
    isScratching: Boolean,
    accentColor: Color
) {
    val outerGroove = vinylRadius * 0.95f
    val innerGroove = innerLimit * 1.25f
    val span = outerGroove - innerGroove

    // Subtle dark vignette edge so picture disc feels physically pressed in glossy vinyl
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to Color.Transparent,
            0.78f to Color.Transparent,
            0.96f to Color.Black.copy(alpha = 0.28f),
            1.0f to Color.Black.copy(alpha = 0.58f),
            center = center,
            radius = vinylRadius
        ),
        radius = vinylRadius,
        center = center
    )

    // Dynamic glossy studio light reflections sweeping across the picture disc
    val sheenAngle = -38f + sin(Math.toRadians(angleDeg.toDouble())).toFloat() * 4.5f
    rotate(degrees = sheenAngle, pivot = center) {
        drawArc(
            brush = Brush.sweepGradient(
                0.00f to Color.Transparent,
                0.07f to Color.White.copy(alpha = 0.20f),
                0.15f to Color.Transparent,
                0.50f to Color.Transparent,
                0.57f to Color.White.copy(alpha = 0.16f),
                0.65f to Color.Transparent,
                1.00f to Color.Transparent,
                center = center
            ),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = true,
            topLeft = Offset(center.x - vinylRadius, center.y - vinylRadius),
            size = Size(vinylRadius * 2f, vinylRadius * 2f)
        )
    }

    // Translucent pressed micro-grooves over the picture disc
    val grooveCount = 42
    for (i in 0..grooveCount) {
        val r = innerGroove + span * (i.toFloat() / grooveCount)
        drawCircle(
            color = if (i % 3 == 0) Color.Black.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
            radius = r,
            center = center,
            style = Stroke(width = 1.0f)
        )
    }

    // Lead-in track separator rings between songs
    trackBoundaries.forEach { boundary ->
        val r = outerGroove - span * boundary
        drawCircle(
            color = Color.Black.copy(alpha = 0.45f),
            radius = r,
            center = center,
            style = Stroke(width = 2.8f)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.16f),
            radius = r + 1.6f,
            center = center,
            style = Stroke(width = 0.8f)
        )
    }

    // Active groove luminous hairline indicator
    if (activeGroove != null) {
        val activeR = outerGroove - span * activeGroove.coerceIn(0f, 1f)
        drawCircle(
            color = if (isScratching) GrooveColors.StrobeRed.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.55f),
            radius = activeR,
            center = center,
            style = Stroke(width = if (isScratching) 3.0f else 1.6f)
        )
    }

    // Outer specular vinyl rim
    drawCircle(
        color = Color.White.copy(alpha = 0.22f),
        radius = vinylRadius,
        center = center,
        style = Stroke(width = 1.5f)
    )

    // Subtle inner run-out groove ring around center hole
    drawCircle(
        color = Color.Black.copy(alpha = 0.42f),
        radius = innerGroove * 0.94f,
        center = center,
        style = Stroke(width = 2.0f)
    )

    // Crisp Center Spindle Hole (`o`) & Brushed Chrome Spindle Pin
    val holeRadius = (vinylRadius * 0.072f).coerceIn(13f, 24f)
    drawCircle(
        color = Color(0xFF0A0A0C),
        radius = holeRadius,
        center = center
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.26f),
        radius = holeRadius,
        center = center,
        style = Stroke(width = 1.5f)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFF4F1EC), Color(0xFF8C8782), Color(0xFF28262A)),
            center = Offset(center.x - 2f, center.y - 2f),
            radius = holeRadius * 0.55f
        ),
        radius = holeRadius * 0.45f,
        center = center
    )

    // Minimal rotating angular reference tick near spindle so motion reads crisp even on minimal covers
    val tickRad = Math.toRadians(angleDeg.toDouble())
    drawCircle(
        color = accentColor.copy(alpha = 0.9f),
        radius = 3.2f,
        center = Offset(
            x = center.x + (cos(tickRad) * (holeRadius * 1.45f)).toFloat(),
            y = center.y + (sin(tickRad) * (holeRadius * 1.45f)).toFloat()
        )
    )
}

/**
 * Draws the minimalist bottom-right tonearm matching Sketch 2:
 * gimbal base in lower-right, sleek curved brushed-metal arm sweeping UP-LEFT onto the vinyl.
 */
private fun DrawScope.drawBottomRightTonearm(
    pivot: Offset,
    armLength: Float,
    angleDeg: Float,
    isNeedleActive: Boolean,
    isDragging: Boolean,
    accentColor: Color
) {
    // 1. Minimal machined gimbal base
    drawCircle(
        color = Color.Black.copy(alpha = 0.65f),
        radius = 34f,
        center = Offset(pivot.x + 3f, pivot.y + 5f)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF3E3D42), Color(0xFF18171B)),
            center = pivot,
            radius = 32f
        ),
        radius = 32f,
        center = pivot
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.20f),
        radius = 31f,
        center = pivot,
        style = Stroke(width = 1.2f)
    )

    // 2. Rotating arm extending UP-LEFT from the bottom-right pivot
    rotate(degrees = angleDeg, pivot = pivot) {
        // Rear counterweight below/right of pivot
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(Color(0xFF47464C), Color(0xFFA09DA4), Color(0xFF2D2C31))),
            topLeft = Offset(pivot.x - 10f, pivot.y + 12f),
            size = Size(20f, 28f),
            cornerRadius = CornerRadius(5f, 5f)
        )

        // Sleek curved arm sweeping upward and slightly left into the vinyl groove
        val tipPos = Offset(pivot.x - armLength * 0.42f, pivot.y - armLength * 0.88f)
        val armPath = Path().apply {
            moveTo(pivot.x, pivot.y)
            cubicTo(
                pivot.x - armLength * 0.04f, pivot.y - armLength * 0.42f,
                pivot.x - armLength * 0.16f, pivot.y - armLength * 0.68f,
                tipPos.x, tipPos.y
            )
        }
        drawPath(
            path = armPath,
            color = Color.Black.copy(alpha = 0.55f),
            style = Stroke(width = 10f, cap = StrokeCap.Round)
        )
        drawPath(
            path = armPath,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFF2F0EC), Color(0xFFA5A2A8), Color(0xFF5A585E)),
                startY = tipPos.y,
                endY = pivot.y
            ),
            style = Stroke(width = 6.2f, cap = StrokeCap.Round)
        )

        // Minimal matte headshell & glowing stylus tip
        rotate(degrees = -26f, pivot = tipPos) {
            drawRoundRect(
                color = Color(0xFF141417),
                topLeft = Offset(tipPos.x - 9f, tipPos.y - 22f),
                size = Size(18f, 30f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.35f),
                topLeft = Offset(tipPos.x - 9f, tipPos.y - 22f),
                size = Size(18f, 30f),
                cornerRadius = CornerRadius(4f, 4f),
                style = Stroke(width = 1.2f)
            )
            val stylus = Offset(tipPos.x, tipPos.y - 20f)
            if (isNeedleActive || isDragging) {
                drawCircle(
                    color = (if (isDragging) accentColor else GrooveColors.StrobeRed).copy(alpha = 0.45f),
                    radius = 12f,
                    center = stylus
                )
            }
            drawCircle(
                color = if (isNeedleActive) GrooveColors.StrobeRed else Color.White,
                radius = 3.8f,
                center = stylus
            )
        }
    }

    // Gimbal center cap
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFEAE8E4), Color(0xFF6A686E)),
            center = pivot,
            radius = 11f
        ),
        radius = 11f,
        center = pivot
    )
}

@Composable
private fun SwipeUpTracklistDrawer(
    state: TurntableUiState,
    accentColor: Color,
    onDismiss: () -> Unit,
    onSelectTrack: (Int) -> Unit,
    onToggleStartStop: () -> Unit,
    onSelectRpm: (RpmMode) -> Unit,
    onPitchChange: (Float) -> Unit,
    onResetPitch: () -> Unit,
    onCrackleChange: (Float) -> Unit
) {
    var downDragAcc by remember { mutableFloatStateOf(0f) }
    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(Color(0xEE121115))
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            )
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Drag-down header handle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { downDragAcc = 0f },
                        onVerticalDrag = { change, amount ->
                            change.consume()
                            downDragAcc += amount
                            if (downDragAcc > 42f) onDismiss()
                        }
                    )
                }
                .clickable(onClick = onDismiss)
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.selectedAlbum.title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${state.selectedAlbum.artist} • ${formatDurationMs(state.positionMs)} / ${formatDurationMs(state.durationMs)}",
                    color = Color.White.copy(alpha = 0.56f),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Close Tracklist",
                    tint = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = accentColor,
            trackColor = Color.White.copy(alpha = 0.10f)
        )

        // Tracklist
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(state.selectedAlbum.tracks) { index, track ->
                DrawerTrackRow(
                    track = track,
                    isSelected = index == state.currentTrackIndex,
                    isPlaying = index == state.currentTrackIndex && state.isActivelyPlaying,
                    accentColor = accentColor,
                    onClick = { onSelectTrack(index) }
                )
            }
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

        // Tucked-away Deck Controls (Start/Stop, RPM, Pitch, Crackle, Stereo VU bars)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Start / Stop button
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White)
                        .clickable(onClick = onToggleStartStop)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (state.isActivelyPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isActivelyPlaying) "Pause" else "Play",
                        tint = Color(0xFF0A0A0B),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (state.isActivelyPlaying) "STOP" else "SPIN",
                        color = Color(0xFF0A0A0B),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp
                    )
                }

                // 33 1/3 & 45 RPM toggle pills
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    RpmMode.entries.forEach { mode ->
                        val active = state.rpmMode == mode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (active) accentColor else Color.Transparent)
                                .clickable { onSelectRpm(mode) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = mode.label,
                                color = if (active) Color(0xFF0B0A0C) else Color.White.copy(alpha = 0.65f),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                    }
                }

                // Compact live stereo VU bars
                Column(
                    modifier = Modifier.width(64.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MiniVuBar(level = state.vuLeft, color = accentColor)
                    MiniVuBar(level = state.vuRight, color = accentColor)
                }
            }

            // Pitch slider
            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "PITCH TEMPO",
                        color = Color.White.copy(alpha = 0.52f),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        letterSpacing = 0.9.sp
                    )
                    Text(
                        text = if (state.pitchPercent == 0f) "QUARTZ 0.0%" else "%+.1f%% (TAP RESET)".format(state.pitchPercent),
                        color = if (state.pitchPercent == 0f) accentColor else Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        modifier = Modifier.clickable(onClick = onResetPitch)
                    )
                }
                Slider(
                    value = state.pitchPercent,
                    onValueChange = onPitchChange,
                    valueRange = -16f..16f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = accentColor,
                        inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier.height(26.dp)
                )
            }

            // Wax Crackle slider (Demo Deck)
            if (state.playbackSource == PlaybackSource.DEMO_ENGINE) {
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "VINYL WARMTH",
                            color = Color.White.copy(alpha = 0.52f),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            letterSpacing = 0.9.sp
                        )
                        Text(
                            text = "${(state.crackleLevel * 100).toInt()}%",
                            color = Color.White.copy(alpha = 0.7f),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp
                        )
                    }
                    Slider(
                        value = state.crackleLevel,
                        onValueChange = onCrackleChange,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = accentColor.copy(alpha = 0.85f),
                            inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                        ),
                        modifier = Modifier.height(26.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniVuBar(level: Float, color: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color.White.copy(alpha = 0.10f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(level.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(2.dp))
                .background(if (level > 0.82f) GrooveColors.StrobeRed else color)
        )
    }
}

@Composable
private fun DrawerTrackRow(
    track: VinylTrack,
    isSelected: Boolean,
    isPlaying: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSelected) Color.White.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(modifier = Modifier.width(22.dp), contentAlignment = Alignment.Center) {
            if (isPlaying) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = "Playing",
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Text(
                    text = "%02d".format(track.trackNumber),
                    color = if (isSelected) accentColor else Color.White.copy(alpha = 0.42f),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.82f),
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (track.artist.isNotBlank()) {
                Text(
                    text = track.artist,
                    color = Color.White.copy(alpha = 0.46f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Text(
            text = formatDurationMs(track.durationMs),
            color = Color.White.copy(alpha = 0.48f),
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp
        )
    }
}
