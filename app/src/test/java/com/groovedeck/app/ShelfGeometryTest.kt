package com.groovedeck.app

import com.groovedeck.app.ui.components.ShelfGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ShelfGeometryTest {

    @Test
    fun computeCardTransform_centerTiltedAndFlatSpinesMatchSpec() {
        val center = ShelfGeometry.computeCardTransform(0f)
        assertEquals(0f, center.rotationYDeg, 0.01f)
        assertEquals(1.0f, center.scale, 0.01f)

        val rightNeighbor = ShelfGeometry.computeCardTransform(1f)
        assertEquals(-54f, rightNeighbor.rotationYDeg, 0.1f)
        assertTrue(rightNeighbor.translationXFactor > 0.7f)

        val leftNeighbor = ShelfGeometry.computeCardTransform(-1f)
        assertEquals(54f, leftNeighbor.rotationYDeg, 0.1f)
        assertTrue(leftNeighbor.translationXFactor < -0.7f)

        val farRightSpine = ShelfGeometry.computeCardTransform(3f)
        assertEquals(-82f, farRightSpine.rotationYDeg, 0.1f)
        assertTrue(farRightSpine.zIndex < rightNeighbor.zIndex)
    }

    @Test
    fun computeFlingDeltaIndex_fastSwipeSpinsRouletteStyle() {
        val gentle = ShelfGeometry.computeFlingDeltaIndex(
            velocityPxPerSec = -500f,
            coverSizePx = 300f,
            randomSeedFraction = 0.5f
        )
        assertEquals(1f, gentle, 0.01f)

        val fastRoulette = ShelfGeometry.computeFlingDeltaIndex(
            velocityPxPerSec = -2600f,
            coverSizePx = 300f,
            randomSeedFraction = 0.7f
        )
        assertTrue("Fast flick should advance many covers, got $fastRoulette", fastRoulette >= 5f)
    }

    @Test
    fun circularOffset_wrapsShortestPathAroundRing() {
        val offset = ShelfGeometry.circularOffset(itemIndex = 0, centerPosition = 6.9f, count = 7)
        assertTrue("Expected wrap-around near +0.1, got $offset", abs(offset - 0.1f) < 0.05f)
    }
}
