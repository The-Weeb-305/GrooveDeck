package com.groovedeck.app.ui.components

import kotlin.math.abs
import kotlin.math.sign

data class ShelfCardTransform(
    val translationXFactor: Float, // Multiplied by center cover size
    val rotationYDeg: Float,       // 3D Y-axis perspective rotation
    val scale: Float,
    val alpha: Float,
    val zIndex: Float
)

/**
 * Pure 3D Cover-Flow / Record-Shelf layout math matching the sketch:
 * - offset = 0: Front-facing square album/playlist cover
 * - |offset| = 1: "Next one tilted" (~52 deg perspective angle)
 * - |offset| >= 2: "Flat / side" (~82 deg edge-on record spines stacked tightly)
 */
object ShelfGeometry {

    fun computeCardTransform(signedOffset: Float): ShelfCardTransform {
        val absOff = abs(signedOffset)
        val dir = sign(signedOffset)

        // Smooth piecewise interpolation across:
        // [0..1] Center -> Tilted neighbor
        // [1..2] Tilted neighbor -> Edge-on spine
        // [2..5] Tightly stacked vertical spines
        val xFactor = when {
            absOff <= 1f -> dir * (absOff * 0.78f)
            absOff <= 2f -> dir * (0.78f + (absOff - 1f) * 0.34f)
            else -> dir * (1.12f + (absOff - 2f) * 0.145f)
        }

        // Left covers tilt right (+deg), right covers tilt left (-deg) so they face inward
        val rotY = when {
            absOff <= 1f -> -dir * (absOff * 54f)
            absOff <= 2f -> -dir * (54f + (absOff - 1f) * 28f)
            else -> -dir * 82f
        }

        val scale = when {
            absOff <= 1f -> 1.0f - absOff * 0.14f
            absOff <= 2f -> 0.86f - (absOff - 1f) * 0.08f
            else -> (0.78f - (absOff - 2f) * 0.025f).coerceAtLeast(0.66f)
        }

        val alpha = when {
            absOff <= 1.5f -> 1f
            absOff <= 4.5f -> (1f - (absOff - 1.5f) * 0.22f).coerceIn(0.25f, 1f)
            else -> 0f
        }

        val zIndex = (100f - absOff * 10f).coerceAtLeast(0f)

        return ShelfCardTransform(
            translationXFactor = xFactor,
            rotationYDeg = rotY,
            scale = scale,
            alpha = alpha,
            zIndex = zIndex
        )
    }

    /**
     * Converts horizontal swipe velocity (px/sec) into target index travel distance.
     * Gentle swipes move 1-2 covers; fast flicks spin the shelf like a roulette wheel ("almost random").
     */
    fun computeFlingDeltaIndex(
        velocityPxPerSec: Float,
        coverSizePx: Float,
        randomSeedFraction: Float
    ): Float {
        val normalizedSpeed = abs(velocityPxPerSec) / coverSizePx.coerceAtLeast(120f)
        val direction = -sign(velocityPxPerSec) // Swiping left advances forward (+index)

        return when {
            normalizedSpeed < 0.7f -> 0f
            normalizedSpeed < 2.4f -> direction * 1f
            normalizedSpeed < 4.5f -> direction * (2f + (normalizedSpeed - 2.4f) * 0.9f)
            else -> {
                // High-velocity roulette fling: dramatic spin + subtle organic landing variance
                val baseSpin = 4.5f + (normalizedSpeed - 4.5f) * 1.45f
                val variance = (randomSeedFraction.coerceIn(0f, 1f) - 0.5f) * 3.5f
                direction * (baseSpin + variance).coerceIn(4f, 18f)
            }
        }
    }

    /**
     * Computes shortest circular offset from [centerPosition] to [itemIndex] in a ring of [count] items.
     */
    fun circularOffset(itemIndex: Int, centerPosition: Float, count: Int): Float {
        if (count <= 0) return 0f
        val normalizedCenter = ((centerPosition % count) + count) % count
        var diff = itemIndex - normalizedCenter
        val half = count / 2f
        if (diff > half) diff -= count
        if (diff < -half) diff += count
        return diff
    }

    fun wrapIndex(rawIndex: Int, count: Int): Int {
        if (count <= 0) return 0
        return ((rawIndex % count) + count) % count
    }
}
