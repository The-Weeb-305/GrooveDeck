package com.groovedeck.app.ui.components

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.groovedeck.app.audio.TurntablePhysics
import com.groovedeck.app.lyrics.LrcParser
import com.groovedeck.app.lyrics.SongLyrics
import com.groovedeck.app.model.DeskClockMode
import com.groovedeck.app.model.LyricsUiState
import com.groovedeck.app.model.PlaybackSource
import com.groovedeck.app.model.PlinthSurface
import com.groovedeck.app.model.RepeatMode
import com.groovedeck.app.model.RpmMode
import com.groovedeck.app.model.SleepTimerOption
import com.groovedeck.app.model.SpotifyConnectionState
import com.groovedeck.app.model.TurntableUiState
import com.groovedeck.app.model.VinylAlbum
import com.groovedeck.app.model.VinylItemType
import com.groovedeck.app.model.VinylStyle
import com.groovedeck.app.model.VinylTrack
import com.groovedeck.app.ui.theme.GrooveColors
import com.groovedeck.app.ui.theme.GroovePalette
import com.groovedeck.app.ui.theme.LocalGroovePalette
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Screen 2 — Scratchify Minimalist Turntable & Immersive Desk Display:
 * - Full Album Theme: dynamic extracted cover colors tint glow, sliders, active pills, VU bars & tonearm ring
 * - Vinyl Lock + Clear Acrylic Dust-Cover sheen (locks platter & tonearm against accidental bumps)
 * - Right-side "Now Spinning" Mini Sleeve Stand that flips 180° into live Time-Synced Lyrics (tap line to seek)
 * - Night-Desk Idle Dimmer, Desk Clock, Plinth Finishes, Sleep Timer & Live Queue drawer
 */
@Composable
fun MinimalTurntableScreen(
    state: TurntableUiState,
    onBackToShelf: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleVinylLock: () -> Unit,
    onToggleSleeveLyrics: () -> Unit,
    onSeekToLyricLine: (Long) -> Unit,
    onPlatterTouchStart: () -> Unit,
    onPlatterRotateDrag: (deltaDeg: Float, dtSec: Float) -> Unit,
    onPlatterTouchEnd: () -> Unit,
    onTonearmToggle: () -> Unit,
    onTonearmDragStart: () -> Unit,
    onTonearmDragProgress: (Float) -> Unit,
    onTonearmDragEnd: (droppedOnRecord: Boolean) -> Unit,
    onSeekPositionMs: (positionMs: Long, commitRemote: Boolean) -> Unit,
    onToggleStartStop: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onVolumeChange: (Float, Boolean) -> Unit,
    onSelectDevice: (String) -> Unit,
    onRefreshDevices: () -> Unit,
    onWakeThisDevice: () -> Unit,
    onSelectRpm: (RpmMode) -> Unit,
    onPitchChange: (Float) -> Unit,
    onResetPitch: () -> Unit,
    onCrackleChange: (Float) -> Unit,
    onSelectTrack: (Int) -> Unit,
    onToggleSaveAlbum: (VinylAlbum) -> Unit,
    onRequestAlbumColors: (VinylAlbum) -> Unit,
    onSelectSleepTimer: (SleepTimerOption) -> Unit,
    onRefreshQueue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGroovePalette.current
    val context = LocalContext.current
    val view = LocalView.current
    var isDrawerOpen by remember { mutableStateOf(false) }

    val keepAwake = state.settings.keepScreenAwake
    val immersive = state.settings.immersiveFullScreen
    val deskClockMode = state.settings.deskClockMode
    val nightDimmerEnabled = state.settings.nightDeskDimmer

    // 1. Configurable Keep Screen Awake + Immersive Full-Screen Mode while on the Turntable
    DisposableEffect(view, context, keepAwake, immersive) {
        val window = (context as? Activity)?.window
        view.keepScreenOn = keepAwake
        if (keepAwake) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        val insetsController = window?.let { WindowCompat.getInsetsController(it, view) }
        insetsController?.apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (immersive) {
                hide(WindowInsetsCompat.Type.systemBars())
            } else {
                show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            view.keepScreenOn = false
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // 2. Idle Desk Mode timer (fades corner chrome after 5s of no touch & shows subtle clock whisper)
    var lastTouchMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var isDeskIdle by remember { mutableStateOf(false) }
    var deskClockText by remember(deskClockMode) { mutableStateOf(formatDeskClock(deskClockMode)) }

    LaunchedEffect(lastTouchMs, isDrawerOpen, state.showSettingsDialog) {
        if (isDrawerOpen || state.showSettingsDialog) {
            isDeskIdle = false
        } else {
            isDeskIdle = false
            delay(5000L)
            isDeskIdle = true
        }
    }

    // Night-Desk Idle Dimmer: gently lowers hardware window brightness when idle
    DisposableEffect(context, nightDimmerEnabled, isDeskIdle) {
        val window = (context as? Activity)?.window
        if (window != null) {
            val lp = window.attributes
            lp.screenBrightness = if (nightDimmerEnabled && isDeskIdle) {
                0.08f
            } else {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
            window.attributes = lp
        }
        onDispose {
            val win = (context as? Activity)?.window
            if (win != null) {
                val lp = win.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                win.attributes = lp
            }
        }
    }

    LaunchedEffect(deskClockMode) {
        while (true) {
            deskClockText = formatDeskClock(deskClockMode)
            delay(15_000L)
        }
    }

    LaunchedEffect(isDrawerOpen) {
        if (isDrawerOpen) {
            onRefreshQueue()
        }
    }

    val cornerChromeAlpha by animateFloatAsState(
        targetValue = if (isDeskIdle) 0.16f else 1f,
        animationSpec = tween(durationMillis = 650),
        label = "deskChromeAlpha"
    )
    val lockButtonAlpha by animateFloatAsState(
        targetValue = if (isDeskIdle) (if (state.isVinylLocked) 0.48f else 0.16f) else 1f,
        animationSpec = tween(durationMillis = 650),
        label = "lockButtonAlpha"
    )
    val dustCoverAlpha by animateFloatAsState(
        targetValue = if (state.isVinylLocked) 1f else 0f,
        animationSpec = tween(durationMillis = 360),
        label = "acrylicDustCoverAlpha"
    )
    val nightDimVeilAlpha by animateFloatAsState(
        targetValue = if (nightDimmerEnabled && isDeskIdle) 0.42f else 0f,
        animationSpec = tween(durationMillis = 900),
        label = "nightDeskVeilAlpha"
    )

    val latestIsVinylLocked by rememberUpdatedState(state.isVinylLocked)
    val latestPlatterStart by rememberUpdatedState(onPlatterTouchStart)
    val latestPlatterDrag by rememberUpdatedState(onPlatterRotateDrag)
    val latestPlatterEnd by rememberUpdatedState(onPlatterTouchEnd)
    val latestTonearmToggle by rememberUpdatedState(onTonearmToggle)
    val latestTonearmDragStart by rememberUpdatedState(onTonearmDragStart)
    val latestTonearmDragProgress by rememberUpdatedState(onTonearmDragProgress)
    val latestTonearmDragEnd by rememberUpdatedState(onTonearmDragEnd)

    val album = state.selectedAlbum
    LaunchedEffect(album.id, album.coverUrl) {
        onRequestAlbumColors(album)
    }

    val resolvedAccentArgb = state.resolveAccentArgb(album)
    val resolvedSecondaryArgb = state.resolveSecondaryArgb(album)

    val ambientAccent by animateColorAsState(
        targetValue = Color(resolvedAccentArgb),
        animationSpec = tween(500),
        label = "playerAmbientAccent"
    )
    val ambientSecondary by animateColorAsState(
        targetValue = Color(resolvedSecondaryArgb),
        animationSpec = tween(500),
        label = "playerAmbientSecondary"
    )
    val onAccentText = if (ambientAccent.luminance() > 0.52f) Color(0xFF0B0A0C) else Color.White

    val boundaries = remember(album.id, album.tracks.size) {
        TurntablePhysics.trackGrooveBoundaries(album)
    }

    // Precision tonearm angles: Resting +4 deg -> Outer groove -18 deg -> Inner groove -47 deg
    val targetArmAngle = if (!state.isTonearmOnRecord) {
        4f
    } else {
        -18f - 29f * state.grooveProgress.coerceIn(0f, 1f)
    }
    val smoothArmAngle by animateFloatAsState(
        targetValue = targetArmAngle,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 230f),
        label = "blockyTonearmAngle"
    )
    val displayArmAngle = if (state.isDraggingTonearm) targetArmAngle else smoothArmAngle

    val isSpotifyConnected = state.spotifyState is SpotifyConnectionState.Connected
    val canSaveAlbum = isSpotifyConnected &&
        !album.isDemo &&
        album.itemType != VinylItemType.PLAYLIST &&
        album.id != "sp-liked-songs"

    val activeTrack = state.currentTrack
    val subtitleArtist = activeTrack?.artist?.takeIf { it.isNotBlank() } ?: album.artist

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            // Any touch anywhere wakes Desk Mode & Night Dimmer cleanly without consuming child gestures
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                        lastTouchMs = System.currentTimeMillis()
                    }
                }
            }
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val isLandscapeWide = maxWidth >= 720.dp

        val vinylRadiusPx = if (isLandscapeWide) {
            minOf(heightPx * 0.44f, widthPx * 0.315f).coerceAtLeast(140f)
        } else {
            minOf(widthPx * 0.42f, heightPx * 0.30f).coerceAtLeast(120f)
        }
        val vinylCenter = if (isLandscapeWide) {
            Offset(x = widthPx * 0.325f, y = heightPx * 0.50f)
        } else {
            Offset(x = widthPx * 0.46f, y = heightPx * 0.52f)
        }
        val innerSpindleLimitPx = vinylRadiusPx * 0.24f

        val pivotCenter = if (isLandscapeWide) {
            Offset(
                x = (vinylCenter.x + vinylRadiusPx * 1.15f).coerceAtMost(widthPx - with(density) { 80.dp.toPx() }),
                y = (vinylCenter.y + vinylRadiusPx * 0.68f).coerceAtMost(heightPx - with(density) { 64.dp.toPx() })
            )
        } else {
            Offset(
                x = (widthPx - with(density) { 66.dp.toPx() }),
                y = (vinylCenter.y + vinylRadiusPx * 0.84f).coerceAtMost(heightPx - with(density) { 116.dp.toPx() })
            )
        }
        val armLengthPx = vinylRadiusPx * 1.12f

        // 1. Dynamic Album Ambient Glow + Plinth Surface Backdrop
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ambientAccent.copy(alpha = palette.ambientAlphaPrimary),
                        ambientSecondary.copy(alpha = palette.ambientAlphaSecondary),
                        Color.Transparent
                    ),
                    center = vinylCenter,
                    radius = vinylRadiusPx * 1.85f
                ),
                radius = vinylRadiusPx * 1.85f,
                center = vinylCenter
            )

            drawPlinthSurfaceBackdrop(
                surface = state.settings.plinthSurface,
                vinylCenter = vinylCenter,
                vinylRadiusPx = vinylRadiusPx,
                pivotCenter = pivotCenter,
                accentColor = ambientAccent,
                palette = palette
            )
        }

        // 2. Interactive Vinyl & Blocky Tonearm Stage (protected when Vinyl Lock / Dust Cover is closed)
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
                            if (latestIsVinylLocked) {
                                mode = PlayerTouchMode.NONE
                                return@detectDragGestures
                            }
                            val distFromVinyl = hypot(start.x - vinylCenter.x, start.y - vinylCenter.y)
                            val distFromPivot = hypot(start.x - pivotCenter.x, start.y - pivotCenter.y)
                            val isTonearmZone =
                                (start.x > vinylCenter.x + vinylRadiusPx * 0.56f &&
                                    start.y > vinylCenter.y - vinylRadiusPx * 0.55f &&
                                    distFromPivot < armLengthPx * 1.18f)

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
                            if (latestIsVinylLocked) {
                                mode = PlayerTouchMode.NONE
                                return@detectDragGestures
                            }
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
                        if (latestIsVinylLocked) return@detectTapGestures
                        val distFromPivot = hypot(tap.x - pivotCenter.x, tap.y - pivotCenter.y)
                        val isTonearmTap = tap.x > vinylCenter.x + vinylRadiusPx * 0.62f &&
                            tap.y > vinylCenter.y - vinylRadiusPx * 0.50f &&
                            distFromPivot < armLengthPx * 1.18f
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
                                onToggleStartStop()
                            }
                        }
                    }
                }
        ) {
            // Platter shadow & outer rim
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = if (palette.isDark) 0.85f else 0.30f),
                            Color.Transparent
                        ),
                        center = Offset(vinylCenter.x + 8.dp.toPx(), vinylCenter.y + 12.dp.toPx()),
                        radius = vinylRadiusPx * 1.09f
                    ),
                    radius = vinylRadiusPx * 1.09f,
                    center = Offset(vinylCenter.x + 8.dp.toPx(), vinylCenter.y + 12.dp.toPx())
                )
                drawCircle(
                    color = if (palette.isDark) Color(0xFF1A191D) else Color(0xFF2B2A2F),
                    radius = vinylRadiusPx * 1.022f,
                    center = vinylCenter
                )
                drawCircle(
                    color = ambientAccent.copy(alpha = 0.22f),
                    radius = vinylRadiusPx * 1.022f,
                    center = vinylCenter,
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }

            // Vinyl Disc Visual (Picture Disc OR Classic Grooved Vinyl + Center Label)
            val discDiameterDp = with(density) { (vinylRadiusPx * 2f).toDp() }
            val discOffsetX = (vinylCenter.x - vinylRadiusPx).roundToInt()
            val discOffsetY = (vinylCenter.y - vinylRadiusPx).roundToInt()

            if (state.vinylStyle == VinylStyle.PICTURE_DISC) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset(discOffsetX, discOffsetY) }
                        .size(discDiameterDp)
                        .rotate(state.platterAngleDeg)
                        .clip(CircleShape)
                ) {
                    AlbumArtworkSurface(
                        album = album,
                        showTextOverlay = false,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawClassicWaxBody(
                        center = vinylCenter,
                        vinylRadius = vinylRadiusPx,
                        album = album
                    )
                }
            }

            // Grooves, track bands, studio sheen & spindle
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawVinylGroovesAndSheen(
                    center = vinylCenter,
                    vinylRadius = vinylRadiusPx,
                    innerLimit = if (state.vinylStyle == VinylStyle.CLASSIC_VINYL) vinylRadiusPx * 0.36f else innerSpindleLimitPx,
                    angleDeg = state.platterAngleDeg,
                    trackBoundaries = boundaries,
                    activeGroove = if (state.isTonearmOnRecord || state.isDraggingTonearm) state.grooveProgress else null,
                    isScratching = state.isScratching,
                    isClassicVinyl = state.vinylStyle == VinylStyle.CLASSIC_VINYL,
                    waxSheenColor = Color(album.vinylSheenColor),
                    accentColor = ambientAccent
                )
            }

            // Rotating Center Album Label when in Classic Vinyl mode
            if (state.vinylStyle == VinylStyle.CLASSIC_VINYL) {
                val labelRadiusPx = vinylRadiusPx * 0.37f
                val labelDiameterDp = with(density) { (labelRadiusPx * 2f).toDp() }
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (vinylCenter.x - labelRadiusPx).roundToInt(),
                                (vinylCenter.y - labelRadiusPx).roundToInt()
                            )
                        }
                        .size(labelDiameterDp)
                        .rotate(state.platterAngleDeg)
                        .clip(CircleShape)
                        .border(2.dp, Color(0xFF0A0A0C), CircleShape)
                ) {
                    AlbumArtworkSurface(
                        album = album,
                        showTextOverlay = false,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Center Spindle Hole & Chrome Pin
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCenterSpindle(
                    center = vinylCenter,
                    vinylRadius = vinylRadiusPx,
                    angleDeg = state.platterAngleDeg,
                    accentColor = ambientAccent
                )
            }

            // Blocky Architectural Tonearm Assembly
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawBlockyArchitecturalTonearm(
                    pivot = pivotCenter,
                    armLength = armLengthPx,
                    angleDeg = displayArmAngle,
                    isNeedleActive = state.isActivelyPlaying,
                    isDragging = state.isDraggingTonearm,
                    accentColor = ambientAccent,
                    palette = palette
                )
            }

            // Clear Acrylic Turntable Dust-Cover Reflection when Vinyl Lock is ON
            if (dustCoverAlpha > 0.01f) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawAcrylicDustCoverOverlay(
                        alphaFraction = dustCoverAlpha,
                        vinylCenter = vinylCenter,
                        vinylRadiusPx = vinylRadiusPx,
                        pivotCenter = pivotCenter,
                        accentColor = ambientAccent,
                        palette = palette
                    )
                }
            }
        }

        // 3. Right-Side Column: Now Playing Controls + Flippable "Now Spinning" Sleeve Stand / Synced Lyrics
        val rightPanelWidth = if (isLandscapeWide) {
            (maxWidth * 0.34f).coerceIn(265.dp, 420.dp)
        } else {
            (maxWidth - 120.dp).coerceAtLeast(190.dp)
        }

        val nowPlayingAlpha by animateFloatAsState(
            targetValue = if (isDrawerOpen) 0f else 1f,
            animationSpec = tween(durationMillis = 200),
            label = "nowPlayingDrawerFade"
        )

        if (isLandscapeWide) {
            val sleeveSizeDp: Dp = ((maxHeight - 365.dp) * 0.68f).coerceIn(112.dp, 168.dp)
            val showRightCompanion = maxHeight >= 470.dp && !isDrawerOpen

            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 72.dp, end = 34.dp, bottom = 84.dp)
                    .width(rightPanelWidth)
                    .fillMaxHeight()
                    .alpha(nowPlayingAlpha)
                    .zIndex(90f),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                NowPlayingMinimalBlock(
                    trackTitle = activeTrack?.title ?: album.title,
                    albumSubtitle = "${album.title}  ·  $subtitleArtist",
                    positionMs = state.positionMs,
                    durationMs = state.durationMs,
                    isPlaying = state.isActivelyPlaying,
                    accentColor = ambientAccent,
                    canSaveAlbum = canSaveAlbum,
                    isAlbumSaved = state.isAlbumSavedInSpotify(album),
                    onToggleSaveAlbum = { onToggleSaveAlbum(album) },
                    onSeek = onSeekPositionMs,
                    onSkipPrevious = onSkipPrevious,
                    onTogglePlayPause = onToggleStartStop,
                    onSkipNext = onSkipNext,
                    modifier = Modifier.fillMaxWidth()
                )

                if (showRightCompanion) {
                    Spacer(modifier = Modifier.height(10.dp))
                    NowSpinningSleeveOrLyricsPanel(
                        album = album,
                        nextTrack = state.nextTrackPreview,
                        positionMs = state.positionMs,
                        showLyrics = state.showLyricsOnSleeve,
                        lyricsState = state.lyricsState,
                        accentColor = ambientAccent,
                        sleeveSize = sleeveSizeDp,
                        sleepTimerLabel = formatSleepBadge(state.sleepTimerOption, state.sleepTimerRemainingMs),
                        onToggleFlip = onToggleSleeveLyrics,
                        onSeekToLyric = onSeekToLyricLine,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
            }
        } else {
            NowPlayingMinimalBlock(
                trackTitle = activeTrack?.title ?: album.title,
                albumSubtitle = "${album.title}  ·  $subtitleArtist",
                positionMs = state.positionMs,
                durationMs = state.durationMs,
                isPlaying = state.isActivelyPlaying,
                accentColor = ambientAccent,
                canSaveAlbum = canSaveAlbum,
                isAlbumSaved = state.isAlbumSavedInSpotify(album),
                onToggleSaveAlbum = { onToggleSaveAlbum(album) },
                onSeek = onSeekPositionMs,
                onSkipPrevious = onSkipPrevious,
                onTogglePlayPause = onToggleStartStop,
                onSkipNext = onSkipNext,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 16.dp, start = 68.dp, end = 68.dp)
                    .fillMaxWidth()
                    .alpha(nowPlayingAlpha)
                    .zIndex(90f)
            )
        }

        // 4. Top-Left Corner Controls: Back to Shelf + Vinyl Lock (Dust Cover) Toggle
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(20.dp)
                .zIndex(100f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .alpha(cornerChromeAlpha)
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(palette.surfacePill)
                    .border(1.dp, palette.borderSubtle, CircleShape)
                    .clickable(onClick = onBackToShelf),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to Record Shelf",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Vinyl & Tonearm Lock Icon Button
            Box(
                modifier = Modifier
                    .alpha(lockButtonAlpha)
                    .height(42.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (state.isVinylLocked) ambientAccent else palette.surfacePill)
                    .border(
                        width = 1.dp,
                        color = if (state.isVinylLocked) ambientAccent else palette.borderSubtle,
                        shape = RoundedCornerShape(999.dp)
                    )
                    .clickable(onClick = onToggleVinylLock)
                    .padding(horizontal = if (state.isVinylLocked) 13.dp else 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (state.isVinylLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                        contentDescription = if (state.isVinylLocked) "Unlock Vinyl & Tonearm" else "Lock Vinyl & Tonearm",
                        tint = if (state.isVinylLocked) onAccentText else palette.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    if (state.isVinylLocked) {
                        Text(
                            text = "LOCKED",
                            color = onAccentText,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.sp,
                            letterSpacing = 0.8.sp
                        )
                    }
                }
            }
        }

        // Subtle Desk Clock Whisper in Top-Right when idle on the turntable
        AnimatedVisibility(
            visible = isDeskIdle && isLandscapeWide && deskClockMode != DeskClockMode.OFF,
            enter = fadeIn(tween(700)),
            exit = fadeOut(tween(260)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 26.dp, end = 74.dp)
                .zIndex(95f)
        ) {
            Text(
                text = deskClockText,
                color = palette.textMuted.copy(alpha = 0.75f),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                letterSpacing = 1.4.sp
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(20.dp)
                .alpha(cornerChromeAlpha)
                .size(42.dp)
                .clip(CircleShape)
                .background(palette.surfacePill)
                .border(1.dp, palette.borderSubtle, CircleShape)
                .clickable(onClick = onOpenSettings)
                .zIndex(100f),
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
                        .padding(8.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(GrooveColors.SpotifyGreen)
                )
            }
        }

        // Live Scratch / Tonearm Cue Floating Pill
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
                    .background(palette.surfaceGlassStrong)
                    .border(1.dp, ambientAccent.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                val badge = if (state.isScratching) {
                    "SCRATCH  ${"%+.2f".format(state.scratchRate)}x"
                } else {
                    "DROP ON  ${activeTrack?.title ?: "TRACK ${state.currentTrackIndex + 1}"}"
                }
                Text(
                    text = badge,
                    color = palette.textPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 0.9.sp
                )
            }
        }

        // 5. Bottom-Right "Swipe up for track list" Handle (^)
        if (!isDrawerOpen) {
            var swipeDragAcc by remember { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 24.dp)
                    .alpha(if (isDeskIdle) 0.48f else 1f)
                    .width(if (isLandscapeWide) 248.dp else 210.dp)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(palette.surfaceGlass)
                    .border(
                        width = 1.dp,
                        color = ambientAccent.copy(alpha = 0.32f),
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                    )
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { swipeDragAcc = 0f },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                swipeDragAcc += dragAmount
                                if (swipeDragAcc < -36f) isDrawerOpen = true
                            }
                        )
                    }
                    .clickable { isDrawerOpen = true }
                    .padding(horizontal = 18.dp, vertical = 11.dp)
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
                        tint = ambientAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = activeTrack?.title ?: album.title,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "TRACKS · QUEUE · DECK",
                        color = palette.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        letterSpacing = 1.1.sp
                    )
                }
            }
        }

        // 6. Swipe-Up Tracklist, Live Queue, Sleep Timer, Volume, Device Picker & Deck Drawer
        AnimatedVisibility(
            visible = isDrawerOpen,
            enter = fadeIn(tween(180)) + slideInVertically(tween(260)) { it },
            exit = fadeOut(tween(160)) + slideOutVertically(tween(220)) { it },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    top = if (isLandscapeWide) 54.dp else 82.dp,
                    end = if (isLandscapeWide) 20.dp else 0.dp
                )
                .width(if (isLandscapeWide) 420.dp else maxWidth)
                .fillMaxHeight()
                .zIndex(180f)
        ) {
            SwipeUpTracklistDrawer(
                state = state,
                accentColor = ambientAccent,
                canSaveAlbum = canSaveAlbum,
                isAlbumSaved = state.isAlbumSavedInSpotify(album),
                onToggleSaveAlbum = { onToggleSaveAlbum(album) },
                onDismiss = { isDrawerOpen = false },
                onSelectTrack = onSelectTrack,
                onToggleShuffle = onToggleShuffle,
                onCycleRepeat = onCycleRepeat,
                onVolumeChange = onVolumeChange,
                onSelectDevice = onSelectDevice,
                onRefreshDevices = onRefreshDevices,
                onWakeThisDevice = onWakeThisDevice,
                onSelectRpm = onSelectRpm,
                onPitchChange = onPitchChange,
                onResetPitch = onResetPitch,
                onCrackleChange = onCrackleChange,
                onSelectSleepTimer = onSelectSleepTimer,
                onRefreshQueue = onRefreshQueue
            )
        }

        // 7. Night-Desk Idle Dimmer Veil (non-blocking—any touch wakes full brightness immediately)
        if (nightDimVeilAlpha > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = nightDimVeilAlpha))
                    .zIndex(210f)
            )
        }
    }
}

/**
 * Right-side companion space that flips 180° in 3D between:
 * - Front: "Now Spinning" Mini Vinyl Sleeve Stand + "Up Next" whisper (with a glowing LYRICS badge when available)
 * - Back: Live Time-Synced Lyrics Sheet (auto-scrolls active line; tap any timestamped line to drop the needle there)
 */
@Composable
private fun NowSpinningSleeveOrLyricsPanel(
    album: VinylAlbum,
    nextTrack: VinylTrack?,
    positionMs: Long,
    showLyrics: Boolean,
    lyricsState: LyricsUiState,
    accentColor: Color,
    sleeveSize: Dp,
    sleepTimerLabel: String?,
    onToggleFlip: () -> Unit,
    onSeekToLyric: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val cameraDistPx = with(density) { 16f * density.density }
    val flipDeg by animateFloatAsState(
        targetValue = if (showLyrics) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "sleeveToLyricsFlip"
    )
    val showingLyricsFace = flipDeg > 90f

    Box(
        modifier = modifier.graphicsLayer {
            rotationY = flipDeg
            cameraDistance = cameraDistPx
        },
        contentAlignment = if (showingLyricsFace) Alignment.Center else Alignment.BottomEnd
    ) {
        if (!showingLyricsFace) {
            NowSpinningSleeveStand(
                album = album,
                nextTrack = nextTrack,
                lyricsState = lyricsState,
                accentColor = accentColor,
                sleeveSize = sleeveSize,
                sleepTimerLabel = sleepTimerLabel,
                onClick = onToggleFlip
            )
        } else {
            SyncedLyricsSleeveCard(
                lyricsState = lyricsState,
                positionMs = positionMs,
                accentColor = accentColor,
                onFlipBackToSleeve = onToggleFlip,
                onSeekToLyric = onSeekToLyric,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { scaleX = -1f }
            )
        }
    }
}

@Composable
private fun NowSpinningSleeveStand(
    album: VinylAlbum,
    nextTrack: VinylTrack?,
    lyricsState: LyricsUiState,
    accentColor: Color,
    sleeveSize: Dp,
    sleepTimerLabel: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGroovePalette.current
    val hasLyrics = lyricsState is LyricsUiState.Loaded

    Column(
        modifier = modifier
            .width((sleeveSize + 82.dp).coerceAtLeast(210.dp))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // Header whisper + LYRICS badge
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (hasLyrics) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(accentColor.copy(alpha = 0.18f))
                        .border(1.dp, accentColor.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(10.dp)
                    )
                    Text(
                        text = "LYRICS",
                        color = accentColor,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 8.sp,
                        letterSpacing = 0.8.sp
                    )
                }
            } else if (sleepTimerLabel != null) {
                Text(
                    text = sleepTimerLabel,
                    color = accentColor,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    letterSpacing = 0.8.sp
                )
            }

            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Text(
                text = "NOW SPINNING",
                color = palette.textMuted,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                fontSize = 9.sp,
                letterSpacing = 1.4.sp
            )
        }

        // Square LP sleeve leaning at -5.5 deg on a minimal display stand ledge
        Box(
            modifier = Modifier.padding(end = 6.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            // Soft contact shadow under the stand
            Box(
                modifier = Modifier
                    .width(sleeveSize + 24.dp)
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = if (palette.isDark) 0.55f else 0.18f),
                                Color.Transparent
                            )
                        )
                    )
            )

            // Leaning square cover jacket
            Box(
                modifier = Modifier
                    .padding(bottom = 5.dp)
                    .size(sleeveSize)
                    .graphicsLayer {
                        rotationZ = -5.5f
                    }
                    .shadow(
                        elevation = 16.dp,
                        shape = RoundedCornerShape(10.dp),
                        ambientColor = accentColor,
                        spotColor = Color.Black
                    )
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            ) {
                AlbumArtworkSurface(
                    album = album,
                    showTextOverlay = album.coverUrl.isNullOrBlank(),
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Minimal machined display stand ledge
            Box(
                modifier = Modifier
                    .width(sleeveSize + 18.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                palette.borderSubtle,
                                accentColor.copy(alpha = 0.65f),
                                palette.borderStrong
                            )
                        )
                    )
            )
        }

        // Subtle "Up Next" whisper
        val upNextText = if (nextTrack != null) {
            "Up Next  ·  ${nextTrack.title}"
        } else if (hasLyrics) {
            "Tap sleeve for synced lyrics"
        } else {
            "End of Side  ·  ${album.year}"
        }
        Text(
            text = upNextText,
            color = palette.textMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SyncedLyricsSleeveCard(
    lyricsState: LyricsUiState,
    positionMs: Long,
    accentColor: Color,
    onFlipBackToSleeve: () -> Unit,
    onSeekToLyric: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGroovePalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(palette.surfaceGlass)
            .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Lyrics insert header + flip-back button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(13.dp)
                )
                val headerLabel = when (lyricsState) {
                    is LyricsUiState.Loaded -> if (lyricsState.lyrics.isSynced) "SYNCED LYRICS · TAP TO CUE" else "LINER LYRICS"
                    is LyricsUiState.Loading -> "FINDING LYRICS..."
                    else -> "SLEEVE INSERT"
                }
                Text(
                    text = headerLabel,
                    color = accentColor,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    letterSpacing = 0.9.sp
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.surfacePill)
                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(999.dp))
                    .clickable(onClick = onFlipBackToSleeve)
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Album,
                    contentDescription = "Flip back to sleeve",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = "SLEEVE",
                    color = palette.textSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp
                )
            }
        }

        when (lyricsState) {
            is LyricsUiState.Loading, is LyricsUiState.Idle -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clickable(onClick = onFlipBackToSleeve),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = accentColor
                        )
                        Text(
                            text = "Reading lyric sheet...",
                            color = palette.textMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            is LyricsUiState.Unavailable -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clickable(onClick = onFlipBackToSleeve),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (lyricsState.isInstrumental) "Instrumental Pressing" else "No synced lyrics found",
                            color = palette.textSecondary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "Tap to flip back to album stand",
                            color = palette.textMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            is LyricsUiState.Loaded -> {
                SyncedLyricsScrollList(
                    lyrics = lyricsState.lyrics,
                    positionMs = positionMs,
                    accentColor = accentColor,
                    onSeekToLyric = onSeekToLyric,
                    onTapUnsynced = onFlipBackToSleeve,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun SyncedLyricsScrollList(
    lyrics: SongLyrics,
    positionMs: Long,
    accentColor: Color,
    onSeekToLyric: (Long) -> Unit,
    onTapUnsynced: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGroovePalette.current
    val listState = rememberLazyListState()
    val activeIdx = remember(lyrics.trackKey, lyrics.lines, positionMs, lyrics.isSynced) {
        if (lyrics.isSynced) LrcParser.activeLineIndex(lyrics.lines, positionMs) else -1
    }

    LaunchedEffect(lyrics.trackKey) {
        listState.scrollToItem(0)
    }

    LaunchedEffect(activeIdx, lyrics.trackKey) {
        if (lyrics.isSynced && activeIdx >= 0) {
            val targetIdx = (activeIdx - 1).coerceAtLeast(0)
            runCatching { listState.animateScrollToItem(targetIdx) }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        itemsIndexed(lyrics.lines) { index, line ->
            val isActive = lyrics.isSynced && index == activeIdx
            val isPast = lyrics.isSynced && activeIdx >= 0 && index < activeIdx
            val lineColor = when {
                isActive -> accentColor
                !lyrics.isSynced -> palette.textPrimary
                isPast -> palette.textMuted.copy(alpha = 0.65f)
                else -> palette.textSecondary
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isActive) accentColor.copy(alpha = 0.13f) else Color.Transparent)
                    .clickable {
                        if (lyrics.isSynced && line.timeMs >= 0L) {
                            onSeekToLyric(line.timeMs)
                        } else {
                            onTapUnsynced()
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = line.text,
                    color = lineColor,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    fontSize = if (isActive) 15.sp else 13.sp,
                    lineHeight = if (isActive) 20.sp else 18.sp
                )
            }
        }
    }
}

/**
 * Draws a subtle, realistic clear-acrylic turntable dust-cover reflection & chamfered glass rim
 * over the platter and tonearm assembly when Vinyl Lock is engaged.
 */
private fun DrawScope.drawAcrylicDustCoverOverlay(
    alphaFraction: Float,
    vinylCenter: Offset,
    vinylRadiusPx: Float,
    pivotCenter: Offset,
    accentColor: Color,
    palette: GroovePalette
) {
    val margin = 14.dp.toPx()
    val left = (vinylCenter.x - vinylRadiusPx * 1.15f).coerceAtLeast(margin)
    val right = (pivotCenter.x + 50.dp.toPx()).coerceAtMost(size.width - margin)
    val top = (vinylCenter.y - vinylRadiusPx * 1.12f).coerceAtLeast(margin)
    val bottom = (vinylCenter.y + vinylRadiusPx * 1.12f).coerceAtMost(size.height - margin)
    if (right <= left + 80f || bottom <= top + 80f) return

    val lidTopLeft = Offset(left, top)
    val lidSize = Size(right - left, bottom - top)
    val corner = CornerRadius(26.dp.toPx(), 26.dp.toPx())

    val clipRounded = Path().apply {
        addRoundRect(
            androidx.compose.ui.geometry.RoundRect(
                left = left,
                top = top,
                right = right,
                bottom = bottom,
                cornerRadius = corner
            )
        )
    }

    clipPath(clipRounded) {
        // Ultra-clear acrylic tint + diagonal specular studio reflections
        drawRect(
            brush = Brush.linearGradient(
                0.00f to Color.White.copy(alpha = 0.055f * alphaFraction),
                0.24f to Color.Transparent,
                0.44f to Color.White.copy(alpha = 0.085f * alphaFraction),
                0.52f to accentColor.copy(alpha = 0.045f * alphaFraction),
                0.62f to Color.Transparent,
                0.86f to Color.White.copy(alpha = 0.04f * alphaFraction),
                1.00f to Color.Transparent,
                start = lidTopLeft,
                end = Offset(right, bottom)
            ),
            topLeft = lidTopLeft,
            size = lidSize
        )

        // Subtle inner bevel highlight along top & left acrylic edges
        drawLine(
            color = Color.White.copy(alpha = (if (palette.isDark) 0.22f else 0.42f) * alphaFraction),
            start = Offset(left + 20.dp.toPx(), top + 1.5.dp.toPx()),
            end = Offset(right - 20.dp.toPx(), top + 1.5.dp.toPx()),
            strokeWidth = 1.5.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    // Machined rear dust-cover hinge accents
    val hingeW = 28.dp.toPx()
    val hingeH = 6.dp.toPx()
    listOf(left + lidSize.width * 0.22f, left + lidSize.width * 0.78f).forEach { hx ->
        drawRoundRect(
            color = palette.tonearmMetalMid.copy(alpha = 0.60f * alphaFraction),
            topLeft = Offset(hx - hingeW / 2f, top - 2.dp.toPx()),
            size = Size(hingeW, hingeH),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        )
    }

    // Crisp clear-acrylic chamfered outer rim
    drawRoundRect(
        color = Color.White.copy(alpha = (if (palette.isDark) 0.18f else 0.36f) * alphaFraction),
        topLeft = lidTopLeft,
        size = lidSize,
        cornerRadius = corner,
        style = Stroke(width = 1.4.dp.toPx())
    )
}

private fun formatDeskClock(mode: DeskClockMode): String {
    if (mode == DeskClockMode.OFF) return ""
    val pattern = when (mode) {
        DeskClockMode.HOURS_24 -> "HH:mm  ·  EEE MMM d"
        DeskClockMode.HOURS_12, DeskClockMode.OFF -> "h:mm a  ·  EEE MMM d"
    }
    val fmt = SimpleDateFormat(pattern, Locale.getDefault())
    return fmt.format(Date()).uppercase(Locale.getDefault())
}

private fun formatSleepBadge(option: SleepTimerOption, remainingMs: Long): String? {
    return when (option) {
        SleepTimerOption.OFF -> null
        SleepTimerOption.END_OF_ALBUM -> "SLEEP: END LP"
        else -> "SLEEP ${formatDurationMs(remainingMs)}"
    }
}

private fun DrawScope.drawPlinthSurfaceBackdrop(
    surface: PlinthSurface,
    vinylCenter: Offset,
    vinylRadiusPx: Float,
    pivotCenter: Offset,
    accentColor: Color,
    palette: GroovePalette
) {
    if (surface == PlinthSurface.MINIMAL_MATTE) return

    val margin = 16.dp.toPx()
    val left = (vinylCenter.x - vinylRadiusPx * 1.14f).coerceAtLeast(margin)
    val right = (pivotCenter.x + 48.dp.toPx()).coerceAtMost(size.width - margin)
    val top = (vinylCenter.y - vinylRadiusPx * 1.11f).coerceAtLeast(margin)
    val bottom = (vinylCenter.y + vinylRadiusPx * 1.11f).coerceAtMost(size.height - margin)
    if (right <= left + 80f || bottom <= top + 80f) return

    val plinthTopLeft = Offset(left, top)
    val plinthSize = Size(right - left, bottom - top)
    val corner = CornerRadius(26.dp.toPx(), 26.dp.toPx())

    drawRoundRect(
        color = Color.Black.copy(alpha = if (palette.isDark) 0.55f else 0.22f),
        topLeft = Offset(left + 6.dp.toPx(), top + 10.dp.toPx()),
        size = plinthSize,
        cornerRadius = corner
    )

    val clipRounded = Path().apply {
        addRoundRect(
            androidx.compose.ui.geometry.RoundRect(
                left = left,
                top = top,
                right = right,
                bottom = bottom,
                cornerRadius = corner
            )
        )
    }

    when (surface) {
        PlinthSurface.DARK_WALNUT -> {
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF332015),
                        Color(0xFF22140C),
                        Color(0xFF2D1B11),
                        Color(0xFF1B100A)
                    ),
                    start = plinthTopLeft,
                    end = Offset(right, bottom)
                ),
                topLeft = plinthTopLeft,
                size = plinthSize,
                cornerRadius = corner
            )

            clipPath(clipRounded) {
                val stripeCount = 46
                for (i in 0..stripeCount) {
                    val frac = i.toFloat() / stripeCount
                    val y = top + plinthSize.height * frac
                    val wave = sin(frac * 19f) * 4.dp.toPx()
                    val grainColor = if (i % 3 == 0) {
                        Color(0xFF120A06).copy(alpha = 0.40f)
                    } else {
                        Color(0xFF533523).copy(alpha = 0.20f)
                    }
                    drawLine(
                        color = grainColor,
                        start = Offset(left, y + wave),
                        end = Offset(right, y - wave * 0.7f),
                        strokeWidth = if (i % 4 == 0) 2.2.dp.toPx() else 1.1.dp.toPx()
                    )
                }
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.10f),
                            Color.Transparent
                        ),
                        startY = top,
                        endY = top + plinthSize.height * 0.4f
                    ),
                    topLeft = plinthTopLeft,
                    size = plinthSize
                )
            }

            drawRoundRect(
                color = Color(0xFF5A3B28).copy(alpha = 0.65f),
                topLeft = plinthTopLeft,
                size = plinthSize,
                cornerRadius = corner,
                style = Stroke(width = 1.4.dp.toPx())
            )
        }

        PlinthSurface.BRUSHED_SILVER -> {
            val baseColors = if (palette.isDark) {
                listOf(
                    Color(0xFF3A3E45),
                    Color(0xFF505660),
                    Color(0xFF34383F),
                    Color(0xFF474C55)
                )
            } else {
                listOf(
                    Color(0xFFD5D9E0),
                    Color(0xFFE7EBF0),
                    Color(0xFFC5CAD3),
                    Color(0xFFDCE0E7)
                )
            }
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = baseColors,
                    start = plinthTopLeft,
                    end = Offset(right, bottom)
                ),
                topLeft = plinthTopLeft,
                size = plinthSize,
                cornerRadius = corner
            )

            clipPath(clipRounded) {
                val lineCount = 72
                for (i in 0..lineCount) {
                    val y = top + plinthSize.height * (i.toFloat() / lineCount)
                    val highlight = i % 2 == 0
                    drawLine(
                        color = if (highlight) {
                            Color.White.copy(alpha = if (palette.isDark) 0.06f else 0.22f)
                        } else {
                            Color.Black.copy(alpha = if (palette.isDark) 0.14f else 0.05f)
                        },
                        start = Offset(left, y),
                        end = Offset(right, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }

            drawRoundRect(
                color = Color.White.copy(alpha = if (palette.isDark) 0.22f else 0.65f),
                topLeft = plinthTopLeft,
                size = plinthSize,
                cornerRadius = corner,
                style = Stroke(width = 1.3.dp.toPx())
            )
        }

        PlinthSurface.MINIMAL_MATTE -> Unit
    }
}

@Composable
private fun NowPlayingMinimalBlock(
    trackTitle: String,
    albumSubtitle: String,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    accentColor: Color,
    canSaveAlbum: Boolean,
    isAlbumSaved: Boolean,
    onToggleSaveAlbum: () -> Unit,
    onSeek: (Long, Boolean) -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGroovePalette.current
    val onAccentText = if (accentColor.luminance() > 0.52f) Color(0xFF0C0C0E) else Color.White
    val safeDuration = durationMs.coerceAtLeast(1L)
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    val displayFraction = if (isScrubbing) {
        scrubFraction
    } else {
        (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    }
    val displayPosMs = if (isScrubbing) (scrubFraction * safeDuration).toLong() else positionMs

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = trackTitle,
            color = palette.textPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 26.sp,
            lineHeight = 30.sp,
            letterSpacing = (-0.4).sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = albumSubtitle,
            color = palette.textSecondary,
            fontWeight = FontWeight.Medium,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = formatDurationMs(displayPosMs),
                color = palette.textSecondary,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp
            )

            Slider(
                value = displayFraction,
                onValueChange = { frac ->
                    isScrubbing = true
                    scrubFraction = frac.coerceIn(0f, 1f)
                    onSeek((scrubFraction * safeDuration).toLong(), false)
                },
                onValueChangeFinished = {
                    isScrubbing = false
                    onSeek((scrubFraction * safeDuration).toLong(), true)
                },
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = accentColor,
                    activeTrackColor = accentColor,
                    inactiveTrackColor = palette.borderStrong
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(24.dp)
            )

            Text(
                text = formatDurationMs(durationMs),
                color = palette.textMuted,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp
            )
        }

        Row(
            modifier = Modifier.padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(palette.surfacePill)
                    .border(1.dp, palette.borderSubtle, CircleShape)
                    .clickable(onClick = onSkipPrevious),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous Track",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(accentColor)
                    .clickable(onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = onAccentText,
                    modifier = Modifier.size(26.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(palette.surfacePill)
                    .border(1.dp, palette.borderSubtle, CircleShape)
                    .clickable(onClick = onSkipNext),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next Track",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }

            if (canSaveAlbum) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (isAlbumSaved) accentColor.copy(alpha = 0.18f) else palette.surfacePill
                        )
                        .border(
                            width = 1.dp,
                            color = if (isAlbumSaved) accentColor else palette.borderSubtle,
                            shape = CircleShape
                        )
                        .clickable(onClick = onToggleSaveAlbum),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isAlbumSaved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isAlbumSaved) "Remove from Spotify Library" else "Save to Spotify Library",
                        tint = if (isAlbumSaved) accentColor else palette.textSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

private enum class PlayerTouchMode { NONE, VINYL, TONEARM }

private enum class DrawerListTab(val label: String) {
    ALBUM_TRACKS("TRACKLIST"),
    UP_NEXT("UP NEXT")
}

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

private fun DrawScope.drawClassicWaxBody(
    center: Offset,
    vinylRadius: Float,
    album: VinylAlbum
) {
    val base = Color(album.vinylColor)
    val sheen = Color(album.vinylSheenColor)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(sheen.copy(alpha = 0.45f), base, Color(0xFF08080A)),
            center = center,
            radius = vinylRadius
        ),
        radius = vinylRadius,
        center = center
    )
}

private fun DrawScope.drawVinylGroovesAndSheen(
    center: Offset,
    vinylRadius: Float,
    innerLimit: Float,
    angleDeg: Float,
    trackBoundaries: List<Float>,
    activeGroove: Float?,
    isScratching: Boolean,
    isClassicVinyl: Boolean,
    waxSheenColor: Color,
    accentColor: Color
) {
    val outerGroove = vinylRadius * 0.95f
    val innerGroove = innerLimit * 1.15f
    val span = (outerGroove - innerGroove).coerceAtLeast(10f)

    if (!isClassicVinyl) {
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
    }

    val sheenAngle = -38f + sin(Math.toRadians(angleDeg.toDouble())).toFloat() * 4.5f
    rotate(degrees = sheenAngle, pivot = center) {
        drawArc(
            brush = Brush.sweepGradient(
                0.00f to Color.Transparent,
                0.07f to Color.White.copy(alpha = if (isClassicVinyl) 0.16f else 0.20f),
                0.15f to Color.Transparent,
                0.50f to Color.Transparent,
                0.57f to Color.White.copy(alpha = if (isClassicVinyl) 0.13f else 0.16f),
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

    val grooveCount = 42
    for (i in 0..grooveCount) {
        val r = innerGroove + span * (i.toFloat() / grooveCount)
        val col = if (isClassicVinyl) {
            if (i % 3 == 0) waxSheenColor.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.06f)
        } else {
            if (i % 3 == 0) Color.Black.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.07f)
        }
        drawCircle(
            color = col,
            radius = r,
            center = center,
            style = Stroke(width = 1.0f)
        )
    }

    trackBoundaries.forEach { boundary ->
        val r = outerGroove - span * boundary
        drawCircle(
            color = Color.Black.copy(alpha = if (isClassicVinyl) 0.50f else 0.24f),
            radius = r,
            center = center,
            style = Stroke(width = 2.4f)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.12f),
            radius = r + 1.5f,
            center = center,
            style = Stroke(width = 0.8f)
        )
    }

    if (activeGroove != null) {
        val activeR = outerGroove - span * activeGroove.coerceIn(0f, 1f)
        drawCircle(
            color = if (isScratching) GrooveColors.StrobeRed.copy(alpha = 0.85f) else accentColor.copy(alpha = 0.72f),
            radius = activeR,
            center = center,
            style = Stroke(width = if (isScratching) 3.0f else 1.8f)
        )
    }

    drawCircle(
        color = Color.White.copy(alpha = 0.22f),
        radius = vinylRadius,
        center = center,
        style = Stroke(width = 1.5f)
    )
}

private fun DrawScope.drawCenterSpindle(
    center: Offset,
    vinylRadius: Float,
    angleDeg: Float,
    accentColor: Color
) {
    val holeRadius = (vinylRadius * 0.068f).coerceIn(12.dp.toPx(), 22.dp.toPx())
    drawCircle(color = Color(0xFF0A0A0C), radius = holeRadius, center = center)
    drawCircle(
        color = Color.White.copy(alpha = 0.28f),
        radius = holeRadius,
        center = center,
        style = Stroke(width = 1.4.dp.toPx())
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFF4F1EC), Color(0xFF8C8782), Color(0xFF28262A)),
            center = Offset(center.x - 1.5.dp.toPx(), center.y - 1.5.dp.toPx()),
            radius = holeRadius * 0.55f
        ),
        radius = holeRadius * 0.45f,
        center = center
    )
    val tickRad = Math.toRadians(angleDeg.toDouble())
    drawCircle(
        color = accentColor.copy(alpha = 0.95f),
        radius = 2.6.dp.toPx(),
        center = Offset(
            x = center.x + (cos(tickRad) * (holeRadius * 1.45f)).toFloat(),
            y = center.y + (sin(tickRad) * (holeRadius * 1.45f)).toFloat()
        )
    )
}

private fun DrawScope.drawBlockyArchitecturalTonearm(
    pivot: Offset,
    armLength: Float,
    angleDeg: Float,
    isNeedleActive: Boolean,
    isDragging: Boolean,
    accentColor: Color,
    palette: GroovePalette
) {
    val baseSize = 58.dp.toPx()
    val baseCorner = 15.dp.toPx()
    val boomWidth = 11.dp.toPx()
    val counterweightW = 24.dp.toPx()
    val counterweightH = 32.dp.toPx()
    val headshellW = 26.dp.toPx()
    val headshellH = 44.dp.toPx()

    val restPos = Offset(pivot.x + 14.dp.toPx(), pivot.y - armLength * 0.46f)
    drawRoundRect(
        color = palette.tonearmBaseDark.copy(alpha = 0.85f),
        topLeft = Offset(restPos.x - 7.dp.toPx(), restPos.y - 10.dp.toPx()),
        size = Size(14.dp.toPx(), 20.dp.toPx()),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
    )
    drawRoundRect(
        color = palette.borderSubtle,
        topLeft = Offset(restPos.x - 7.dp.toPx(), restPos.y - 10.dp.toPx()),
        size = Size(14.dp.toPx(), 20.dp.toPx()),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        style = Stroke(width = 1.dp.toPx())
    )

    drawRoundRect(
        color = Color.Black.copy(alpha = if (palette.isDark) 0.65f else 0.25f),
        topLeft = Offset(pivot.x - baseSize / 2f + 4.dp.toPx(), pivot.y - baseSize / 2f + 6.dp.toPx()),
        size = Size(baseSize, baseSize),
        cornerRadius = CornerRadius(baseCorner, baseCorner)
    )
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(palette.tonearmBaseLight, palette.tonearmBaseDark),
            start = Offset(pivot.x - baseSize / 2f, pivot.y - baseSize / 2f),
            end = Offset(pivot.x + baseSize / 2f, pivot.y + baseSize / 2f)
        ),
        topLeft = Offset(pivot.x - baseSize / 2f, pivot.y - baseSize / 2f),
        size = Size(baseSize, baseSize),
        cornerRadius = CornerRadius(baseCorner, baseCorner)
    )
    drawRoundRect(
        color = palette.borderStrong,
        topLeft = Offset(pivot.x - baseSize / 2f, pivot.y - baseSize / 2f),
        size = Size(baseSize, baseSize),
        cornerRadius = CornerRadius(baseCorner, baseCorner),
        style = Stroke(width = 1.2.dp.toPx())
    )

    val boltOff = baseSize * 0.34f
    listOf(-1f to -1f, 1f to -1f, -1f to 1f, 1f to 1f).forEach { (sx, sy) ->
        drawCircle(
            color = palette.tonearmMetalMid.copy(alpha = 0.55f),
            radius = 2.dp.toPx(),
            center = Offset(pivot.x + sx * boltOff, pivot.y + sy * boltOff)
        )
    }

    drawCircle(color = Color(0xFF0E0D11), radius = baseSize * 0.34f, center = pivot)
    drawCircle(
        color = accentColor.copy(alpha = 0.65f),
        radius = baseSize * 0.34f,
        center = pivot,
        style = Stroke(width = 1.6.dp.toPx())
    )

    rotate(degrees = angleDeg, pivot = pivot) {
        val straightLen = armLength * 0.84f
        val headPivot = Offset(pivot.x, pivot.y - straightLen)

        val cwTop = pivot.y + 12.dp.toPx()
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.45f),
            topLeft = Offset(pivot.x - counterweightW / 2f + 2.dp.toPx(), cwTop + 3.dp.toPx()),
            size = Size(counterweightW, counterweightH),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        )
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(palette.tonearmMetalDark, palette.tonearmMetalLight, palette.tonearmMetalDark),
                startX = pivot.x - counterweightW / 2f,
                endX = pivot.x + counterweightW / 2f
            ),
            topLeft = Offset(pivot.x - counterweightW / 2f, cwTop),
            size = Size(counterweightW, counterweightH),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        )
        drawRect(
            color = accentColor,
            topLeft = Offset(pivot.x - counterweightW / 2f, cwTop + 6.dp.toPx()),
            size = Size(counterweightW, 3.5.dp.toPx())
        )
        for (k in 0..2) {
            val ky = cwTop + 15.dp.toPx() + k * 4.5.dp.toPx()
            drawLine(
                color = Color.Black.copy(alpha = 0.38f),
                start = Offset(pivot.x - counterweightW * 0.38f, ky),
                end = Offset(pivot.x + counterweightW * 0.38f, ky),
                strokeWidth = 1.4.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        drawRoundRect(
            color = Color.Black.copy(alpha = if (palette.isDark) 0.55f else 0.22f),
            topLeft = Offset(pivot.x - boomWidth / 2f + 4.dp.toPx(), headPivot.y + 4.dp.toPx()),
            size = Size(boomWidth, straightLen + 14.dp.toPx()),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    palette.tonearmMetalDark,
                    palette.tonearmMetalLight,
                    palette.tonearmMetalMid,
                    palette.tonearmMetalDark
                ),
                startX = pivot.x - boomWidth / 2f,
                endX = pivot.x + boomWidth / 2f
            ),
            topLeft = Offset(pivot.x - boomWidth / 2f, headPivot.y),
            size = Size(boomWidth, straightLen + 12.dp.toPx()),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )
        drawLine(
            color = Color.Black.copy(alpha = 0.24f),
            start = Offset(pivot.x, pivot.y - 16.dp.toPx()),
            end = Offset(pivot.x, headPivot.y + 12.dp.toPx()),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round
        )

        val collarW = boomWidth + 5.dp.toPx()
        val collarH = 12.dp.toPx()
        drawRoundRect(
            color = palette.headshellBody,
            topLeft = Offset(pivot.x - collarW / 2f, headPivot.y - 4.dp.toPx()),
            size = Size(collarW, collarH),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        )

        rotate(degrees = -20f, pivot = headPivot) {
            val hsTopLeft = Offset(headPivot.x - headshellW / 2f, headPivot.y - headshellH + 6.dp.toPx())
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.50f),
                topLeft = Offset(hsTopLeft.x + 3.dp.toPx(), hsTopLeft.y + 4.dp.toPx()),
                size = Size(headshellW, headshellH),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            drawRoundRect(
                color = palette.headshellBody,
                topLeft = hsTopLeft,
                size = Size(headshellW, headshellH),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF3A3940), palette.headshellBody)
                ),
                topLeft = Offset(hsTopLeft.x + 3.dp.toPx(), hsTopLeft.y + 4.dp.toPx()),
                size = Size(headshellW - 6.dp.toPx(), headshellH - 12.dp.toPx()),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
            drawRoundRect(
                color = palette.headshellBorder,
                topLeft = hsTopLeft,
                size = Size(headshellW, headshellH),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                style = Stroke(width = 1.2.dp.toPx())
            )

            drawCircle(
                color = palette.tonearmMetalLight,
                radius = 2.2.dp.toPx(),
                center = Offset(headPivot.x - 5.5.dp.toPx(), hsTopLeft.y + 15.dp.toPx())
            )
            drawCircle(
                color = palette.tonearmMetalLight,
                radius = 2.2.dp.toPx(),
                center = Offset(headPivot.x + 5.5.dp.toPx(), hsTopLeft.y + 15.dp.toPx())
            )

            drawRoundRect(
                color = palette.tonearmMetalLight,
                topLeft = Offset(hsTopLeft.x + headshellW - 1.dp.toPx(), hsTopLeft.y + 18.dp.toPx()),
                size = Size(16.dp.toPx(), 5.dp.toPx()),
                cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())
            )

            val cueCenter = Offset(headPivot.x, hsTopLeft.y + 4.5.dp.toPx())
            val cueColor = when {
                isDragging || isNeedleActive -> accentColor
                else -> palette.tonearmMetalMid
            }
            if (isNeedleActive || isDragging) {
                drawCircle(color = cueColor.copy(alpha = 0.45f), radius = 12.dp.toPx(), center = cueCenter)
            }
            drawRoundRect(
                color = cueColor,
                topLeft = Offset(headPivot.x - 6.dp.toPx(), hsTopLeft.y + 2.5.dp.toPx()),
                size = Size(12.dp.toPx(), 3.8.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
        }
    }

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(palette.tonearmMetalLight, palette.tonearmMetalDark),
            center = Offset(pivot.x - 2.dp.toPx(), pivot.y - 2.dp.toPx()),
            radius = 13.dp.toPx()
        ),
        radius = 12.dp.toPx(),
        center = pivot
    )
    drawCircle(color = palette.headshellBody, radius = 4.dp.toPx(), center = pivot)
}

@Composable
private fun SwipeUpTracklistDrawer(
    state: TurntableUiState,
    accentColor: Color,
    canSaveAlbum: Boolean,
    isAlbumSaved: Boolean,
    onToggleSaveAlbum: () -> Unit,
    onDismiss: () -> Unit,
    onSelectTrack: (Int) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onVolumeChange: (Float, Boolean) -> Unit,
    onSelectDevice: (String) -> Unit,
    onRefreshDevices: () -> Unit,
    onWakeThisDevice: () -> Unit,
    onSelectRpm: (RpmMode) -> Unit,
    onPitchChange: (Float) -> Unit,
    onResetPitch: () -> Unit,
    onCrackleChange: (Float) -> Unit,
    onSelectSleepTimer: (SleepTimerOption) -> Unit,
    onRefreshQueue: () -> Unit
) {
    val palette = LocalGroovePalette.current
    val onAccentText = if (accentColor.luminance() > 0.52f) Color(0xFF0B0A0C) else Color.White
    var downDragAcc by remember { mutableFloatStateOf(0f) }
    var activeTab by remember { mutableStateOf(DrawerListTab.ALBUM_TRACKS) }

    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(palette.surfaceGlassStrong)
            .border(
                width = 1.dp,
                color = palette.borderStrong,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            )
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        // Drag-down header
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
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onDismiss)
            ) {
                Text(
                    text = state.selectedAlbum.title,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${state.selectedAlbum.artist} • ${formatDurationMs(state.positionMs)} / ${formatDurationMs(state.durationMs)}",
                    color = palette.textMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (canSaveAlbum) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(
                                if (isAlbumSaved) accentColor.copy(alpha = 0.20f) else palette.surfacePill
                            )
                            .border(
                                width = 1.dp,
                                color = if (isAlbumSaved) accentColor else palette.borderSubtle,
                                shape = CircleShape
                            )
                            .clickable(onClick = onToggleSaveAlbum),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isAlbumSaved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = if (isAlbumSaved) "Remove from Library" else "Save to Library",
                            tint = if (isAlbumSaved) accentColor else palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(palette.surfacePill)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Close Tracklist",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = accentColor,
            trackColor = palette.borderSubtle
        )

        val connectedSpotify = state.spotifyState as? SpotifyConnectionState.Connected
        if (connectedSpotify != null) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Devices,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "SPOTIFY CONNECT DEVICE",
                            color = palette.textMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            letterSpacing = 0.8.sp
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh Devices",
                        tint = palette.textMuted,
                        modifier = Modifier
                            .size(15.dp)
                            .clickable(onClick = onRefreshDevices)
                    )
                }

                val hasLocalMobileDevice = connectedSpotify.devices.any {
                    it.type.equals("Tablet", ignoreCase = true) ||
                        it.type.equals("Smartphone", ignoreCase = true)
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(end = 4.dp)
                ) {
                    if (!hasLocalMobileDevice) {
                        item(key = "wake-this-tablet") {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(palette.surfacePill)
                                    .border(1.dp, accentColor.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                                    .clickable(onClick = onWakeThisDevice)
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "+ Wake This Tablet",
                                    color = accentColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    items(connectedSpotify.devices, key = { it.id }) { dev ->
                        val isSelected = dev.id == state.selectedDeviceId || dev.isActive
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (isSelected) accentColor else palette.surfacePill)
                                .clickable { onSelectDevice(dev.id) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = dev.name,
                                color = if (isSelected) onAccentText else palette.textSecondary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Tracklist / Live Queue ("Up Next") Switcher Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.surfacePill)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DrawerListTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    val labelText = if (tab == DrawerListTab.UP_NEXT && state.upNextQueue.isNotEmpty()) {
                        "UP NEXT (${state.upNextQueue.size})"
                    } else {
                        tab.label
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) accentColor else Color.Transparent)
                            .clickable {
                                activeTab = tab
                                if (tab == DrawerListTab.UP_NEXT) {
                                    onRefreshQueue()
                                }
                            }
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = labelText,
                            color = if (selected) onAccentText else palette.textSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 0.7.sp
                        )
                    }
                }
            }

            if (activeTab == DrawerListTab.UP_NEXT) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onRefreshQueue)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "REFRESH",
                        color = palette.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                }
            }
        }

        // Scrollable Tracklist OR Live Queue ("Up Next")
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (activeTab == DrawerListTab.ALBUM_TRACKS) {
                if (state.liveSpotifyTrackOverride != null) {
                    item(key = "live-override-playing") {
                        DrawerTrackRow(
                            track = state.liveSpotifyTrackOverride,
                            isSelected = true,
                            isPlaying = state.isActivelyPlaying,
                            accentColor = accentColor,
                            onClick = {}
                        )
                    }
                }
                itemsIndexed(state.selectedAlbum.tracks) { index, track ->
                    val isThisSelected = state.liveSpotifyTrackOverride == null && index == state.currentTrackIndex
                    DrawerTrackRow(
                        track = track,
                        isSelected = isThisSelected,
                        isPlaying = isThisSelected && state.isActivelyPlaying,
                        accentColor = accentColor,
                        onClick = { onSelectTrack(index) }
                    )
                }
            } else {
                if (state.upNextQueue.isEmpty()) {
                    item(key = "empty-queue") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "End of record — no more queued tracks",
                                color = palette.textMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            )
                        }
                    }
                } else {
                    itemsIndexed(state.upNextQueue) { queueIndex, queueTrack ->
                        val albumMatchIdx = state.selectedAlbum.tracks.indexOfFirst {
                            it.id == queueTrack.id || (it.uri.isNotBlank() && it.uri == queueTrack.uri)
                        }
                        DrawerTrackRow(
                            track = queueTrack.copy(trackNumber = queueIndex + 1),
                            isSelected = false,
                            isPlaying = false,
                            accentColor = accentColor,
                            onClick = {
                                if (albumMatchIdx >= 0) {
                                    onSelectTrack(albumMatchIdx)
                                }
                            }
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = palette.borderSubtle)

        // Deck Controls Section: Sleep Timer, Shuffle/Repeat, RPM, VU, Volume, Pitch & Warmth
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = null,
                            tint = if (state.sleepTimerOption != SleepTimerOption.OFF) accentColor else palette.textMuted,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "SLEEP TIMER",
                            color = palette.textMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            letterSpacing = 0.9.sp
                        )
                    }
                    val sleepStatus = when (state.sleepTimerOption) {
                        SleepTimerOption.OFF -> "OFF"
                        SleepTimerOption.END_OF_ALBUM -> "STOPS AT END OF LP"
                        else -> "${formatDurationMs(state.sleepTimerRemainingMs)} LEFT"
                    }
                    Text(
                        text = sleepStatus,
                        color = if (state.sleepTimerOption != SleepTimerOption.OFF) accentColor else palette.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    SleepTimerOption.entries.forEach { opt ->
                        val active = state.sleepTimerOption == opt
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (active) accentColor else palette.surfacePill)
                                .border(
                                    width = 1.dp,
                                    color = if (active) accentColor else palette.borderSubtle,
                                    shape = RoundedCornerShape(999.dp)
                                )
                                .clickable { onSelectSleepTimer(opt) }
                                .padding(vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = opt.label.uppercase(),
                                color = if (active) onAccentText else palette.textSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (state.isShuffled) accentColor else palette.surfacePill)
                            .clickable(onClick = onToggleShuffle),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (state.isShuffled) onAccentText else palette.textSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (state.repeatMode != RepeatMode.OFF) accentColor else palette.surfacePill)
                            .clickable(onClick = onCycleRepeat),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (state.repeatMode == RepeatMode.TRACK) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            contentDescription = "Repeat ${state.repeatMode.label}",
                            tint = if (state.repeatMode != RepeatMode.OFF) onAccentText else palette.textSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.surfacePill)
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
                                color = if (active) onAccentText else palette.textSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.width(64.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MiniVuBar(level = state.vuLeft, color = accentColor)
                    MiniVuBar(level = state.vuRight, color = accentColor)
                }
            }

            val activeSpotifyDevice = connectedSpotify?.devices?.firstOrNull {
                it.id == state.selectedDeviceId || it.isActive
            }
            val volumeSupported = state.playbackSource == PlaybackSource.DEMO_ENGINE ||
                (activeSpotifyDevice?.supportsVolume != false)
            var localVol by remember(state.volume) { mutableFloatStateOf(state.volume) }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = "Volume",
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
                Slider(
                    value = localVol,
                    enabled = volumeSupported,
                    onValueChange = {
                        localVol = it
                        onVolumeChange(it, false)
                    },
                    onValueChangeFinished = { onVolumeChange(localVol, true) },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = accentColor,
                        activeTrackColor = accentColor,
                        inactiveTrackColor = palette.borderStrong
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(22.dp)
                )
                Text(
                    text = if (volumeSupported) "${(localVol * 100).toInt()}%" else "REMOTE",
                    color = palette.textMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp
                )
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "PITCH TEMPO",
                        color = palette.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        letterSpacing = 0.9.sp
                    )
                    Text(
                        text = if (state.pitchPercent == 0f) "QUARTZ 0.0%" else "%+.1f%% (RESET)".format(state.pitchPercent),
                        color = if (state.pitchPercent == 0f) accentColor else palette.textPrimary,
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
                        thumbColor = accentColor,
                        activeTrackColor = accentColor,
                        inactiveTrackColor = palette.borderStrong
                    ),
                    modifier = Modifier.height(22.dp)
                )
            }

            if (state.playbackSource == PlaybackSource.DEMO_ENGINE) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "VINYL WARMTH",
                            color = palette.textMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            letterSpacing = 0.9.sp
                        )
                        Text(
                            text = "${(state.crackleLevel * 100).toInt()}%",
                            color = palette.textSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp
                        )
                    }
                    Slider(
                        value = state.crackleLevel,
                        onValueChange = onCrackleChange,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = accentColor,
                            activeTrackColor = accentColor.copy(alpha = 0.85f),
                            inactiveTrackColor = palette.borderStrong
                        ),
                        modifier = Modifier.height(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniVuBar(level: Float, color: Color) {
    val palette = LocalGroovePalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(palette.surfacePill)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(level.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(2.dp))
                .background(if (level > 0.88f) GrooveColors.StrobeRed else color)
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
    val palette = LocalGroovePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSelected) accentColor.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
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
                    color = if (isSelected) accentColor else palette.textMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                color = if (isSelected) palette.textPrimary else palette.textSecondary,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (track.artist.isNotBlank()) {
                Text(
                    text = track.artist,
                    color = palette.textMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(4.dp))

        Text(
            text = formatDurationMs(track.durationMs),
            color = palette.textMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp
        )
    }
}
