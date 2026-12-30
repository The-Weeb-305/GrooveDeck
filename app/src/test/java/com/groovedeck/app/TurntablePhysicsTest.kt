package com.groovedeck.app

import com.groovedeck.app.audio.TurntablePhysics
import com.groovedeck.app.model.DemoCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

class TurntablePhysicsTest {

    @Test
    fun normalizeAngleDelta_handlesWrapAroundAcrossPiBoundary() {
        val prev = (PI - 0.1).toFloat()
        val curr = (-PI + 0.1).toFloat()
        val deltaDeg = TurntablePhysics.normalizeAngleDeltaDegrees(prev, curr)
        // Crossing from +174.3 deg to -174.3 deg is a small positive clockwise delta (~+11.46 deg)
        assertTrue("Expected small positive delta, got $deltaDeg", deltaDeg in 10f..13f)

        val reverseDelta = TurntablePhysics.normalizeAngleDeltaDegrees(curr, prev)
        assertTrue("Expected small negative delta, got $reverseDelta", reverseDelta in -13f..-10f)
    }

    @Test
    fun stepPlatterVelocity_spinsUpAndCoastsDownSmoothly() {
        var v = 0f
        repeat(40) {
            v = TurntablePhysics.stepPlatterVelocity(v, 200f, 0.016f, isMotorOn = true)
        }
        assertTrue("Platter should spin up close to 200 deg/s, was $v", v > 190f)

        repeat(100) {
            v = TurntablePhysics.stepPlatterVelocity(v, 200f, 0.016f, isMotorOn = false)
        }
        assertEquals(0f, v, 1.5f)
    }

    @Test
    fun grooveProgress_roundTripsAcrossAlbumTracks() {
        val album = DemoCatalog.albums.first()
        val targetTrackIndex = 2
        val targetOffsetMs = 60_000L

        val groove = TurntablePhysics.trackPositionToGrooveProgress(album, targetTrackIndex, targetOffsetMs)
        val (resolvedTrack, resolvedOffset) = TurntablePhysics.grooveProgressToTrackPosition(album, groove)

        assertEquals(targetTrackIndex, resolvedTrack)
        assertEquals(targetOffsetMs.toDouble(), resolvedOffset.toDouble(), 1500.0)
    }

    @Test
    fun scratchDeltaToPlaybackRate_supportsReverseScratchAndClamping() {
        val reverseRate = TurntablePhysics.scratchDeltaToPlaybackRate(
            deltaDeg = -20f,
            dtSeconds = 0.05f,
            nominalDegPerSec = 200f
        )
        assertEquals(-2.0f, reverseRate, 0.01f)

        val clamped = TurntablePhysics.scratchDeltaToPlaybackRate(
            deltaDeg = 900f,
            dtSeconds = 0.02f,
            nominalDegPerSec = 200f
        )
        assertEquals(4.0f, clamped, 0.001f)
    }

    @Test
    fun trackGrooveBoundaries_matchesTrackCountMinusOne() {
        val album = DemoCatalog.albums.first()
        val boundaries = TurntablePhysics.trackGrooveBoundaries(album)
        assertEquals(album.tracks.size - 1, boundaries.size)
        assertTrue(boundaries.zipWithNext().all { (a, b) -> a < b })
    }
}
