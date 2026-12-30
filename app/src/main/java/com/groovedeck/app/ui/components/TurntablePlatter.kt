package com.groovedeck.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.groovedeck.app.audio.TurntablePhysics
import com.groovedeck.app.model.TurntableUiState
import com.groovedeck.app.model.VinylAlbum
import com.groovedeck.app.ui.theme.GrooveColors
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun TurntablePlatterStage(
    state: TurntableUiState,
    onPlatterTouchStart: () -> Unit,
    onPlatterRotateDrag: (deltaDeg: Float, dtSec: Float) -> Unit,
    onPlatterTouchEnd: () -> Unit,
    onTonearmToggle: () -> Unit,
    onTonearmDragStart: () -> Unit,
    onTonearmDragProgress: (Float) -> Unit,
    onTonearmDragEnd: (droppedOnRecord: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestPlatterTouchStart by rememberUpdatedState(onPlatterTouchStart)
    val latestPlatterRotateDrag by rememberUpdatedState(onPlatterRotateDrag)
    val latestPlatterTouchEnd by rememberUpdatedState(onPlatterTouchEnd)
    val latestTonearmToggle by rememberUpdatedState(onTonearmToggle)
    val latestTonearmDragStart by rememberUpdatedState(onTonearmDragStart)
    val latestTonearmDragProgress by rememberUpdatedState(onTonearmDragProgress)
    val latestTonearmDragEnd by rememberUpdatedState(onTonearmDragEnd)

    val targetTonearmAngle = TurntablePhysics.tonearmAngleForState(
        isOnRecord = state.isTonearmOnRecord,
        grooveProgress = state.grooveProgress
    )
    val animatedTonearmAngle by animateFloatAsState(
        targetValue = targetTonearmAngle,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 260f),
        label = "tonearmAngle"
    )
    val displayTonearmAngle = if (state.isDraggingTonearm) targetTonearmAngle else animatedTonearmAngle

    val boundaries = remember(state.selectedAlbum.id, state.selectedAlbum.tracks.size) {
        TurntablePhysics.trackGrooveBoundaries(state.selectedAlbum)
    }

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        GrooveColors.WalnutHighlight,
                        GrooveColors.WalnutPlinth,
                        Color(0xFF130E0B)
                    )
                )
            )
            .border(1.5.dp, GrooveColors.PlinthTrim, RoundedCornerShape(22.dp))
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        // Platter sits slightly left of center to give generous room for the articulated tonearm on the right
        val platterRadiusPx = (minOf(widthPx * 0.41f, heightPx * 0.45f)).coerceAtLeast(100f)
        val platterCenter = Offset(
            x = (widthPx * 0.43f).coerceAtLeast(platterRadiusPx + 20f),
            y = heightPx * 0.50f
        )
        val vinylRadiusPx = platterRadiusPx * 0.91f
        val labelRadiusPx = vinylRadiusPx * 0.34f

        // Tonearm pivot mounted in upper-right plinth quadrant
        val pivotCenter = Offset(
            x = (platterCenter.x + platterRadiusPx * 1.15f).coerceAtMost(widthPx - 46f),
            y = (platterCenter.y - platterRadiusPx * 0.64f).coerceAtLeast(52f)
        )
        val tonearmLengthPx = platterRadiusPx * 1.38f

        // Interactive gesture canvas layer (vinyl spin + tonearm drag/tap)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(platterCenter, vinylRadiusPx, pivotCenter) {
                    var activeMode = GestureMode.NONE
                    var lastAngleRad = 0f
                    var lastEventTimeNs = 0L
                    var lastGroove = state.grooveProgress

                    detectDragGestures(
                        onDragStart = { startOffset ->
                            val distFromPlatter = hypot(
                                startOffset.x - platterCenter.x,
                                startOffset.y - platterCenter.y
                            )
                            val distFromPivot = hypot(
                                startOffset.x - pivotCenter.x,
                                startOffset.y - pivotCenter.y
                            )
                            // Determine whether user grabbed the tonearm area (right side) or the vinyl platter
                            val isRightSideTonearmZone =
                                startOffset.x > platterCenter.x + vinylRadiusPx * 0.58f &&
                                    distFromPivot < tonearmLengthPx * 1.15f

                            if (isRightSideTonearmZone) {
                                activeMode = GestureMode.TONEARM
                                latestTonearmDragStart()
                                val g = mapTouchToGrooveProgress(startOffset, platterCenter, vinylRadiusPx, labelRadiusPx)
                                lastGroove = g
                                if (g >= 0f) latestTonearmDragProgress(g)
                            } else if (distFromPlatter <= platterRadiusPx * 1.04f) {
                                activeMode = GestureMode.PLATTER
                                lastAngleRad = atan2(
                                    startOffset.y - platterCenter.y,
                                    startOffset.x - platterCenter.x
                                )
                                lastEventTimeNs = System.nanoTime()
                                latestPlatterTouchStart()
                            } else {
                                activeMode = GestureMode.NONE
                            }
                        },
                        onDrag = { change, _ ->
                            when (activeMode) {
                                GestureMode.PLATTER -> {
                                    change.consume()
                                    val nowNs = System.nanoTime()
                                    val dt = ((nowNs - lastEventTimeNs) / 1_000_000_000.0).toFloat()
                                        .coerceAtLeast(0.004f)
                                    val currentRad = atan2(
                                        change.position.y - platterCenter.y,
                                        change.position.x - platterCenter.x
                                    )
                                    val deltaDeg = TurntablePhysics.normalizeAngleDeltaDegrees(
                                        previousRad = lastAngleRad,
                                        currentRad = currentRad
                                    )
                                    lastAngleRad = currentRad
                                    lastEventTimeNs = nowNs
                                    latestPlatterRotateDrag(deltaDeg, dt)
                                }
                                GestureMode.TONEARM -> {
                                    change.consume()
                                    val g = mapTouchToGrooveProgress(
                                        change.position,
                                        platterCenter,
                                        vinylRadiusPx,
                                        labelRadiusPx
                                    )
                                    lastGroove = g
                                    if (g >= 0f) {
                                        latestTonearmDragProgress(g)
                                    }
                                }
                                GestureMode.NONE -> Unit
                            }
                        },
                        onDragEnd = {
                            when (activeMode) {
                                GestureMode.PLATTER -> latestPlatterTouchEnd()
                                GestureMode.TONEARM -> latestTonearmDragEnd(lastGroove >= 0f)
                                GestureMode.NONE -> Unit
                            }
                            activeMode = GestureMode.NONE
                        },
                        onDragCancel = {
                            when (activeMode) {
                                GestureMode.PLATTER -> latestPlatterTouchEnd()
                                GestureMode.TONEARM -> latestTonearmDragEnd(lastGroove >= 0f)
                                GestureMode.NONE -> Unit
                            }
                            activeMode = GestureMode.NONE
                        }
                    )
                }
                .pointerInput(pivotCenter, platterCenter, platterRadiusPx) {
                    detectTapGestures { tapOffset ->
                        // Tap near tonearm pivot or rest lifts/drops the needle cleanly
                        val isTonearmTap = tapOffset.x > platterCenter.x + vinylRadiusPx * 0.65f
                        if (isTonearmTap) {
                            latestTonearmToggle()
                        } else {
                            // Tapping directly on a groove jumps the needle to that groove!
                            val dist = hypot(tapOffset.x - platterCenter.x, tapOffset.y - platterCenter.y)
                            if (dist in (labelRadiusPx * 1.08f)..(vinylRadiusPx * 0.98f)) {
                                val groove = ((vinylRadiusPx * 0.96f - dist) /
                                    (vinylRadiusPx * 0.96f - labelRadiusPx * 1.08f)).coerceIn(0f, 0.99f)
                                latestTonearmDragProgress(groove)
                                latestTonearmDragEnd(true)
                            }
                        }
                    }
                }
        ) {
            // 1. Plinth details, Strobe lamp, Machined Platter & Spinning Vinyl Record Canvas
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawWoodGrainSubtleLines()
                drawStrobeIlluminator(
                    platterCenter = platterCenter,
                    platterRadius = platterRadiusPx,
                    isMotorOn = state.isMotorOn
                )
                drawMachinedPlatter(
                    center = platterCenter,
                    radius = platterRadiusPx,
                    angleDeg = state.platterAngleDeg,
                    isMotorOn = state.isMotorOn
                )
                drawVinylRecordSurface(
                    center = platterCenter,
                    vinylRadius = vinylRadiusPx,
                    labelRadius = labelRadiusPx,
                    album = state.selectedAlbum,
                    angleDeg = state.platterAngleDeg,
                    trackBoundaries = boundaries,
                    activeGrooveProgress = if (state.isTonearmOnRecord || state.isDraggingTonearm) {
                        state.grooveProgress
                    } else null,
                    isScratching = state.isScratching
                )
            }

            // 2. Rotating Center Paper Label (Real Spotify Album Artwork or Stylized Vintage Pressing)
            val labelDiameterDp = with(density) { (labelRadiusPx * 2f).toDp() }
            val labelOffsetX = (platterCenter.x - labelRadiusPx).roundToInt()
            val labelOffsetY = (platterCenter.y - labelRadiusPx).roundToInt()

            Box(
                modifier = Modifier
                    .offset { IntOffset(labelOffsetX, labelOffsetY) }
                    .size(labelDiameterDp)
                    .rotate(state.platterAngleDeg)
                    .clip(CircleShape)
                    .border(2.dp, Color(0xFF0E0E0E), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                VinylCenterLabel(album = state.selectedAlbum)
                // Brushed chrome center spindle cap
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFFF6F2EC), Color(0xFF7B756D), Color(0xFF2B2825))
                            )
                        )
                        .border(1.dp, Color(0xFF14110F), CircleShape)
                )
            }

            // 3. Articulated S-Shaped Brushed Metal Tonearm (rendered above the vinyl!)
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawTonearmAssembly(
                    pivot = pivotCenter,
                    armLength = tonearmLengthPx,
                    angleDeg = displayTonearmAngle,
                    isNeedleActive = state.isTonearmOnRecord && state.isMotorOn,
                    isDragging = state.isDraggingTonearm
                )
            }

            // 4. Tactile Gesture Hint Pill (top-left of plinth)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xAA120F0D))
                    .border(1.dp, GrooveColors.PlinthTrim.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                val hint = when {
                    state.isScratching -> "SCRATCHING • ${"%.2f".format(state.scratchRate)}x"
                    state.isDraggingTonearm -> "DROP NEEDLE • TRACK ${state.currentTrackIndex + 1}"
                    state.isActivelyPlaying -> "HOLD OR SPIN VINYL TO SCRUB • DRAG TONEARM"
                    else -> "TAP GROOVE OR PRESS START TO SPIN"
                }
                Text(
                    text = hint,
                    color = if (state.isScratching) GrooveColors.StrobeRed else GrooveColors.ChampagneBrass,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    letterSpacing = 0.8.sp
                )
            }

            // 5. Tonearm quick cue label (bottom-right of plinth)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(14.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x99120F0D))
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (state.isTonearmOnRecord) "TONEARM • ON GROOVE" else "TONEARM • RESTING",
                    color = GrooveColors.MutedText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    letterSpacing = 0.7.sp
                )
            }
        }
    }
}

private enum class GestureMode { NONE, PLATTER, TONEARM }

private fun mapTouchToGrooveProgress(
    touch: Offset,
    platterCenter: Offset,
    vinylRadius: Float,
    labelRadius: Float
): Float {
    val dist = hypot(touch.x - platterCenter.x, touch.y - platterCenter.y)
    if (dist > vinylRadius * 1.06f) return -1f // Off the record -> lifted to cradle
    val outer = vinylRadius * 0.95f
    val inner = labelRadius * 1.10f
    return ((outer - dist) / (outer - inner)).coerceIn(0f, 0.99f)
}

@Composable
private fun VinylCenterLabel(album: VinylAlbum) {
    val accent = Color(album.accentColor)
    val secondary = Color(album.secondaryColor)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(accent, secondary))),
        contentAlignment = Alignment.Center
    ) {
        if (!album.coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = album.coverUrl,
                contentDescription = "${album.title} center label",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Subtle vintage paper ring vignette over Spotify artwork
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            0.0f to Color(0x44000000),
                            0.55f to Color.Transparent,
                            1.0f to Color(0x88000000)
                        )
                    )
            )
        } else {
            // Mid-century vintage record pressing label for Demo Mode
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "GROOVEDECK HI-FI",
                    color = Color(0xFF1A1410),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 7.sp,
                    letterSpacing = 1.sp,
                    maxLines = 1
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = album.title.uppercase(),
                        color = Color(0xFFFDF8EE),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = album.artist,
                        color = Color(0xDD1A1410),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 8.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "SIDE A • ${album.year}",
                    color = Color(0xCC1A1410),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 7.sp,
                    maxLines = 1
                )
            }
        }
    }
}

private fun DrawScope.drawWoodGrainSubtleLines() {
    val lineCount = 14
    for (i in 0 until lineCount) {
        val y = size.height * (i + 0.5f) / lineCount
        drawLine(
            color = Color(0x14D9A66C),
            start = Offset(0f, y),
            end = Offset(size.width, y + (if (i % 2 == 0) 6f else -5f)),
            strokeWidth = 1.2f
        )
    }
}

private fun DrawScope.drawStrobeIlluminator(
    platterCenter: Offset,
    platterRadius: Float,
    isMotorOn: Boolean
) {
    // Classic Technics SL-1200 strobe tower at bottom-left of platter
    val lampPos = Offset(
        x = platterCenter.x - platterRadius * 0.86f,
        y = platterCenter.y + platterRadius * 0.72f
    )
    if (isMotorOn) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    GrooveColors.StrobeRed.copy(alpha = 0.55f),
                    GrooveColors.StrobeRed.copy(alpha = 0.12f),
                    Color.Transparent
                ),
                center = lampPos,
                radius = platterRadius * 0.34f
            ),
            radius = platterRadius * 0.34f,
            center = lampPos
        )
    }
    drawCircle(
        color = Color(0xFF2B2724),
        radius = 12f,
        center = lampPos
    )
    drawCircle(
        color = if (isMotorOn) GrooveColors.StrobeRed else Color(0xFF552620),
        radius = 5.5f,
        center = lampPos
    )
}

private fun DrawScope.drawMachinedPlatter(
    center: Offset,
    radius: Float,
    angleDeg: Float,
    isMotorOn: Boolean
) {
    // Soft deep drop shadow beneath heavy cast-aluminum platter
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xBB000000), Color.Transparent),
            center = Offset(center.x + 8f, center.y + 12f),
            radius = radius * 1.07f
        ),
        radius = radius * 1.07f,
        center = Offset(center.x + 8f, center.y + 12f)
    )

    // Machined brushed aluminum outer bevel
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF5C5854), Color(0xFF2B2928), Color(0xFF77716B)),
            start = Offset(center.x - radius, center.y - radius),
            end = Offset(center.x + radius, center.y + radius)
        ),
        radius = radius,
        center = center
    )

    // Recessed matte rubber slipmat ring
    drawCircle(
        color = Color(0xFF191818),
        radius = radius * 0.945f,
        center = center
    )

    // 72 rotating strobe dots around the aluminum rim
    val dotCount = 72
    val dotRingRadius = radius * 0.972f
    val angleOffsetRad = Math.toRadians(angleDeg.toDouble())
    for (i in 0 until dotCount) {
        val theta = angleOffsetRad + (2.0 * PI * i / dotCount)
        val dx = center.x + (cos(theta) * dotRingRadius).toFloat()
        val dy = center.y + (sin(theta) * dotRingRadius).toFloat()
        // Dots near bottom-left strobe illuminator catch warm red glow when motor is running
        val nearLamp = cos(theta - 2.35) > 0.72
        val dotColor = if (isMotorOn && nearLamp) {
            Color(0xFFFF886E)
        } else {
            Color(0xFFC5BEB6)
        }
        drawCircle(
            color = dotColor,
            radius = if (i % 2 == 0) 2.2f else 1.4f,
            center = Offset(dx, dy)
        )
    }
}

private fun DrawScope.drawVinylRecordSurface(
    center: Offset,
    vinylRadius: Float,
    labelRadius: Float,
    album: VinylAlbum,
    angleDeg: Float,
    trackBoundaries: List<Float>,
    activeGrooveProgress: Float?,
    isScratching: Boolean
) {
    val waxBase = Color(album.vinylColor)
    val waxSheen = Color(album.vinylSheenColor)

    // Main vinyl disc body
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(waxSheen.copy(alpha = 0.55f), waxBase, Color(0xFF09090B)),
            center = center,
            radius = vinylRadius
        ),
        radius = vinylRadius,
        center = center
    )

    // Anisotropic vinyl light reflection wedges (two opposing studio light reflections)
    val shimmerAngle = -35f + sin(Math.toRadians(angleDeg.toDouble())).toFloat() * 4.5f
    rotate(degrees = shimmerAngle, pivot = center) {
        drawArc(
            brush = Brush.sweepGradient(
                0.00f to Color.Transparent,
                0.08f to Color.White.copy(alpha = 0.13f),
                0.15f to Color.Transparent,
                0.50f to Color.Transparent,
                0.58f to Color.White.copy(alpha = 0.11f),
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

    // Concentric micro-grooves across playable vinyl surface
    val outerPlayable = vinylRadius * 0.95f
    val innerPlayable = labelRadius * 1.10f
    val grooveSpan = outerPlayable - innerPlayable
    val grooveRings = 34
    for (i in 0..grooveRings) {
        val frac = i.toFloat() / grooveRings
        val r = innerPlayable + grooveSpan * frac
        drawCircle(
            color = if (i % 3 == 0) waxSheen.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.055f),
            radius = r,
            center = center,
            style = Stroke(width = 1.0f)
        )
    }

    // Distinct wider dark "lead-in" track separator rings between songs on the album
    trackBoundaries.forEach { boundary ->
        val r = outerPlayable - grooveSpan * boundary
        drawCircle(
            color = Color(0xCC060607),
            radius = r,
            center = center,
            style = Stroke(width = 3.2f)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.10f),
            radius = r + 1.8f,
            center = center,
            style = Stroke(width = 0.8f)
        )
    }

    // Subtle glowing ring on the active groove being played / scratched
    if (activeGrooveProgress != null) {
        val activeRadius = outerPlayable - grooveSpan * activeGrooveProgress.coerceIn(0f, 1f)
        drawCircle(
            color = if (isScratching) {
                GrooveColors.StrobeRed.copy(alpha = 0.72f)
            } else {
                GrooveColors.ChampagneBrass.copy(alpha = 0.42f)
            },
            radius = activeRadius,
            center = center,
            style = Stroke(width = if (isScratching) 3.0f else 1.8f)
        )
    }

    // Subtle rotating groove marker notch on outer rim so visual spinning is crisp even on dark wax
    val markerRad = Math.toRadians(angleDeg.toDouble())
    val markerR = vinylRadius * 0.965f
    drawCircle(
        color = Color(album.accentColor).copy(alpha = 0.75f),
        radius = 3.0f,
        center = Offset(
            x = center.x + (cos(markerRad) * markerR).toFloat(),
            y = center.y + (sin(markerRad) * markerR).toFloat()
        )
    )

    // Crisp outer vinyl rim highlight
    drawCircle(
        color = Color.White.copy(alpha = 0.16f),
        radius = vinylRadius,
        center = center,
        style = Stroke(width = 1.5f)
    )
}

private fun DrawScope.drawTonearmAssembly(
    pivot: Offset,
    armLength: Float,
    angleDeg: Float,
    isNeedleActive: Boolean,
    isDragging: Boolean
) {
    // 1. Machined Gimbal Base Housing
    drawCircle(
        color = Color(0x99000000),
        radius = 42f,
        center = Offset(pivot.x + 4f, pivot.y + 6f)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF4B4641), Color(0xFF1F1C1A)),
            center = pivot,
            radius = 40f
        ),
        radius = 40f,
        center = pivot
    )
    drawCircle(
        color = GrooveColors.AluminumMuted.copy(alpha = 0.55f),
        radius = 37f,
        center = pivot,
        style = Stroke(width = 1.5f)
    )

    // Anti-skate micro dial next to gimbal
    drawCircle(
        color = Color(0xFF312C28),
        radius = 11f,
        center = Offset(pivot.x - 24f, pivot.y + 26f)
    )

    // 2. Rotating S-shaped Tonearm Tube, Counterweight, and Headshell
    rotate(degrees = angleDeg, pivot = pivot) {
        // Rear counterweight cylinder
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color(0xFF56514C), Color(0xFFAAA39B), Color(0xFF3C3834))
            ),
            topLeft = Offset(pivot.x - 13f, pivot.y - 46f),
            size = Size(26f, 34f),
            cornerRadius = CornerRadius(6f, 6f)
        )
        // Brass counterweight ring
        drawRect(
            color = GrooveColors.ChampagneBrass,
            topLeft = Offset(pivot.x - 13f, pivot.y - 26f),
            size = Size(26f, 4f)
        )

        // S-shaped chrome arm tube
        val armPath = Path().apply {
            moveTo(pivot.x, pivot.y)
            cubicTo(
                pivot.x + 4f, pivot.y + armLength * 0.42f,
                pivot.x + 22f, pivot.y + armLength * 0.64f,
                pivot.x - 26f, pivot.y + armLength * 0.94f
            )
        }
        // Subtle shadow beneath arm tube
        drawPath(
            path = armPath,
            color = Color(0x77000000),
            style = Stroke(width = 12f, cap = StrokeCap.Round)
        )
        drawPath(
            path = armPath,
            brush = Brush.horizontalGradient(
                colors = listOf(Color(0xFF8A847E), Color(0xFFF3EFEA), Color(0xFF6B6661))
            ),
            style = Stroke(width = 7.5f, cap = StrokeCap.Round)
        )

        // Cartridge Headshell + Finger Lift at tip
        val tipCenter = Offset(pivot.x - 28f, pivot.y + armLength * 0.95f)
        rotate(degrees = 24f, pivot = tipCenter) {
            drawRoundRect(
                color = Color(0xFF1A1817),
                topLeft = Offset(tipCenter.x - 11f, tipCenter.y - 16f),
                size = Size(22f, 38f),
                cornerRadius = CornerRadius(5f, 5f)
            )
            drawRoundRect(
                color = GrooveColors.AluminumLight,
                topLeft = Offset(tipCenter.x - 11f, tipCenter.y - 16f),
                size = Size(22f, 38f),
                cornerRadius = CornerRadius(5f, 5f),
                style = Stroke(width = 1.4f)
            )
            // Metallic finger lift lever sticking out the right side of the headshell
            drawLine(
                color = GrooveColors.ChampagneBrass,
                start = Offset(tipCenter.x + 10f, tipCenter.y + 4f),
                end = Offset(tipCenter.x + 25f, tipCenter.y + 10f),
                strokeWidth = 3.2f,
                cap = StrokeCap.Round
            )
            // Stylus / needle glowing cue LED
            val stylusTip = Offset(tipCenter.x, tipCenter.y + 17f)
            if (isNeedleActive || isDragging) {
                drawCircle(
                    color = (if (isDragging) GrooveColors.ChampagneBrass else GrooveColors.StrobeRed).copy(alpha = 0.45f),
                    radius = 13f,
                    center = stylusTip
                )
            }
            drawCircle(
                color = if (isNeedleActive) GrooveColors.StrobeRed else GrooveColors.ChampagneBrass,
                radius = 4.2f,
                center = stylusTip
            )
        }
    }

    // Center gimbal pivot cap
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFECE6DE), Color(0xFF756E66)),
            center = pivot,
            radius = 14f
        ),
        radius = 14f,
        center = pivot
    )
}
