package com.groovedeck.app.audio

import com.groovedeck.app.model.VinylAlbum
import kotlin.math.PI
import kotlin.math.abs

/**
 * Pure physics and groove geometry calculations for the GrooveDeck turntable.
 * Kept Android-free so every gesture, torque, and groove mapping rule is unit-testable.
 */
object TurntablePhysics {

    const val RESTING_TONEARM_ANGLE_DEG = -17f
    const val OUTER_GROOVE_TONEARM_ANGLE_DEG = 8f
    const val INNER_GROOVE_TONEARM_ANGLE_DEG = 33f

    /**
     * Computes signed shortest angular difference in degrees between two polar angles in radians.
     */
    fun normalizeAngleDeltaDegrees(previousRad: Float, currentRad: Float): Float {
        var delta = currentRad - previousRad
        while (delta > PI) delta -= (2.0 * PI).toFloat()
        while (delta < -PI) delta += (2.0 * PI).toFloat()
        return Math.toDegrees(delta.toDouble()).toFloat()
    }

    /**
     * Simulates direct-drive turntable platter torque (fast spin-up, smooth brake coast-down).
     */
    fun stepPlatterVelocity(
        currentDegPerSec: Float,
        targetDegPerSec: Float,
        dtSeconds: Float,
        isMotorOn: Boolean
    ): Float {
        val dt = dtSeconds.coerceIn(0f, 0.1f)
        val effectiveTarget = if (isMotorOn) targetDegPerSec else 0f
        val responseRate = if (isMotorOn) 7.5f else 3.2f
        val next = currentDegPerSec + (effectiveTarget - currentDegPerSec) * (responseRate * dt).coerceAtMost(1f)
        return if (!isMotorOn && abs(next) < 0.8f) 0f else next
    }

    /**
     * Converts finger rotational drag into a signed playback rate (negative = reverse DJ scratch).
     */
    fun scratchDeltaToPlaybackRate(
        deltaDeg: Float,
        dtSeconds: Float,
        nominalDegPerSec: Float
    ): Float {
        if (dtSeconds <= 0.0001f || nominalDegPerSec <= 0.01f) return 0f
        val angularVelocity = deltaDeg / dtSeconds
        return (angularVelocity / nominalDegPerSec).coerceIn(-4.0f, 4.0f)
    }

    /**
     * Maps radial groove position [0f = outer rim, 1f = inner run-out] across an album's tracks.
     */
    fun grooveProgressToTrackPosition(
        album: VinylAlbum,
        grooveProgress: Float
    ): Pair<Int, Long> {
        if (album.tracks.isEmpty()) return 0 to 0L
        val clamped = grooveProgress.coerceIn(0f, 0.9999f)
        val totalMs = album.totalDurationMs.toDouble()
        val targetAlbumMs = (clamped * totalMs).toLong()

        var accumulated = 0L
        album.tracks.forEachIndexed { index, track ->
            val end = accumulated + track.durationMs
            if (targetAlbumMs < end || index == album.tracks.lastIndex) {
                val trackOffset = (targetAlbumMs - accumulated).coerceIn(0L, track.durationMs)
                return index to trackOffset
            }
            accumulated = end
        }
        return 0 to 0L
    }

    /**
     * Maps a track index and playback timestamp into a 0..1 radial groove ratio across the record.
     */
    fun trackPositionToGrooveProgress(
        album: VinylAlbum,
        trackIndex: Int,
        positionMs: Long
    ): Float {
        if (album.tracks.isEmpty()) return 0f
        val safeIndex = trackIndex.coerceIn(0, album.tracks.lastIndex)
        var beforeMs = 0L
        for (i in 0 until safeIndex) {
            beforeMs += album.tracks[i].durationMs
        }
        val currentTrackDuration = album.tracks[safeIndex].durationMs
        val albumPos = beforeMs + positionMs.coerceIn(0L, currentTrackDuration)
        return (albumPos.toFloat() / album.totalDurationMs.toFloat()).coerceIn(0f, 1f)
    }

    /**
     * Computes visual pivot angle for the S-shaped tonearm.
     */
    fun tonearmAngleForState(isOnRecord: Boolean, grooveProgress: Float): Float {
        if (!isOnRecord) return RESTING_TONEARM_ANGLE_DEG
        val clamped = grooveProgress.coerceIn(0f, 1f)
        return OUTER_GROOVE_TONEARM_ANGLE_DEG +
            (INNER_GROOVE_TONEARM_ANGLE_DEG - OUTER_GROOVE_TONEARM_ANGLE_DEG) * clamped
    }

    /**
     * Computes normalized boundary radii (0..1) where track lead-in gaps appear on the vinyl surface.
     */
    fun trackGrooveBoundaries(album: VinylAlbum): List<Float> {
        if (album.tracks.size <= 1) return emptyList()
        val total = album.totalDurationMs.toFloat()
        var acc = 0L
        val boundaries = mutableListOf<Float>()
        for (i in 0 until album.tracks.lastIndex) {
            acc += album.tracks[i].durationMs
            boundaries += (acc.toFloat() / total).coerceIn(0.05f, 0.95f)
        }
        return boundaries
    }
}
