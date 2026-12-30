package com.groovedeck.app.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class ExtractedAlbumColors(
    val accentArgb: Long,
    val secondaryArgb: Long
)

/**
 * Fast, zero-dependency dominant & vibrant color extractor for Spotify album/playlist cover art.
 * Pure pixel-scoring logic is separated so it runs identically on Android and JVM unit tests.
 */
object AlbumColorExtractor {

    private val cache = ConcurrentHashMap<String, ExtractedAlbumColors>()

    fun getCached(coverUrl: String): ExtractedAlbumColors? = cache[coverUrl]

    suspend fun extractFromUrl(
        context: Context,
        coverUrl: String
    ): ExtractedAlbumColors? {
        cache[coverUrl]?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val loader = ImageLoader(context)
                val request = ImageRequest.Builder(context)
                    .data(coverUrl)
                    .size(64)
                    .allowHardware(false)
                    .build()
                val result = loader.execute(request) as? SuccessResult ?: return@runCatching null
                val bitmap = (result.drawable as? BitmapDrawable)?.bitmap ?: return@runCatching null
                val scaled = if (bitmap.width > 48 || bitmap.height > 48) {
                    Bitmap.createScaledBitmap(bitmap, 48, 48, true)
                } else bitmap
                val pixels = IntArray(scaled.width * scaled.height)
                scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
                val extracted = extractColorsFromPixels(pixels)
                cache[coverUrl] = extracted
                extracted
            }.getOrNull()
        }
    }

    /**
     * Pure JVM-safe HSV hue-bucketed dominant vibrant + deep secondary color extractor.
     */
    fun extractColorsFromPixels(pixels: IntArray): ExtractedAlbumColors {
        if (pixels.isEmpty()) {
            return ExtractedAlbumColors(0xFFE5A952, 0xFF282220)
        }

        // 24 hue buckets (15 degrees each)
        val bucketCount = 24
        val bucketWeight = FloatArray(bucketCount)
        val bucketR = FloatArray(bucketCount)
        val bucketG = FloatArray(bucketCount)
        val bucketB = FloatArray(bucketCount)

        var fallbackR = 0f
        var fallbackG = 0f
        var fallbackB = 0f
        var fallbackCount = 0f

        for (px in pixels) {
            val a = (px ushr 24) and 0xFF
            if (a < 160) continue
            val r = ((px ushr 16) and 0xFF) / 255f
            val g = ((px ushr 8) and 0xFF) / 255f
            val b = (px and 0xFF) / 255f

            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val delta = maxC - minC
            val sat = if (maxC <= 0.0001f) 0f else delta / maxC
            val lum = (maxC + minC) * 0.5f

            fallbackR += r
            fallbackG += g
            fallbackB += b
            fallbackCount += 1f

            // Skip near-black, blown-out white, and colorless grays when scoring vibrant accent buckets
            if (sat < 0.16f || lum < 0.10f || lum > 0.92f) continue

            val hueDeg = computeHueDegrees(r, g, b, maxC, delta)
            val bucket = ((hueDeg / 360f) * bucketCount).toInt().coerceIn(0, bucketCount - 1)
            // Favor rich saturation and balanced mid-luminance
            val lumScore = 1f - abs(lum - 0.52f) * 1.4f
            val weight = (sat * sat * 2.2f + 0.25f) * lumScore.coerceAtLeast(0.15f)
            bucketWeight[bucket] += weight
            bucketR[bucket] += r * weight
            bucketG[bucket] += g * weight
            bucketB[bucket] += b * weight
        }

        var bestIdx = -1
        var bestWeight = 0f
        for (i in 0 until bucketCount) {
            if (bucketWeight[i] > bestWeight) {
                bestWeight = bucketWeight[i]
                bestIdx = i
            }
        }

        val (accentR, accentG, accentB) = if (bestIdx >= 0 && bestWeight > 0.5f) {
            val w = bucketWeight[bestIdx]
            tuneAccentRgb(bucketR[bestIdx] / w, bucketG[bestIdx] / w, bucketB[bestIdx] / w)
        } else if (fallbackCount > 0f) {
            // Monochrome/B&W album cover -> tasteful silver/warm slate accent
            val avg = ((fallbackR + fallbackG + fallbackB) / (3f * fallbackCount)).coerceIn(0.42f, 0.78f)
            Triple(avg, avg, (avg + 0.04f).coerceAtMost(1f))
        } else {
            Triple(0.85f, 0.68f, 0.42f)
        }

        // Secondary color: pick second distinct hue bucket (>= 45 deg away), or a deepened shade of accent
        var secondIdx = -1
        var secondWeight = 0f
        if (bestIdx >= 0) {
            for (i in 0 until bucketCount) {
                val dist = min(abs(i - bestIdx), bucketCount - abs(i - bestIdx))
                if (dist >= 3 && bucketWeight[i] > secondWeight) {
                    secondWeight = bucketWeight[i]
                    secondIdx = i
                }
            }
        }

        val (secR, secG, secB) = if (secondIdx >= 0 && secondWeight > bestWeight * 0.22f) {
            val w = bucketWeight[secondIdx]
            Triple(
                (bucketR[secondIdx] / w * 0.42f).coerceIn(0.06f, 0.45f),
                (bucketG[secondIdx] / w * 0.42f).coerceIn(0.06f, 0.45f),
                (bucketB[secondIdx] / w * 0.42f).coerceIn(0.06f, 0.45f)
            )
        } else {
            Triple(
                (accentR * 0.28f).coerceIn(0.05f, 0.35f),
                (accentG * 0.28f).coerceIn(0.05f, 0.35f),
                (accentB * 0.28f).coerceIn(0.05f, 0.35f)
            )
        }

        return ExtractedAlbumColors(
            accentArgb = packArgb(accentR, accentG, accentB),
            secondaryArgb = packArgb(secR, secG, secB)
        )
    }

    private fun computeHueDegrees(r: Float, g: Float, b: Float, maxC: Float, delta: Float): Float {
        if (delta <= 0.0001f) return 0f
        var h = when (maxC) {
            r -> ((g - b) / delta) % 6f
            g -> ((b - r) / delta) + 2f
            else -> ((r - g) / delta) + 4f
        } * 60f
        if (h < 0f) h += 360f
        return h
    }

    /**
     * Ensures extracted accent stays visually vibrant and readable on both Dark & Light surfaces.
     */
    private fun tuneAccentRgb(r: Float, g: Float, b: Float): Triple<Float, Float, Float> {
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val delta = maxC - minC
        val h = computeHueDegrees(r, g, b, maxC, delta)
        val rawSat = if (maxC <= 0.0001f) 0f else delta / maxC
        val rawVal = maxC

        val tunedSat = rawSat.coerceIn(0.45f, 0.86f)
        val tunedVal = rawVal.coerceIn(0.66f, 0.94f)
        return hsvToRgb(h, tunedSat, tunedVal)
    }

    private fun hsvToRgb(h: Float, s: Float, v: Float): Triple<Float, Float, Float> {
        val c = v * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = v - c
        val (rp, gp, bp) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Triple(rp + m, gp + m, bp + m)
    }

    private fun packArgb(r: Float, g: Float, b: Float): Long {
        val ri = (r.coerceIn(0f, 1f) * 255f).toInt()
        val gi = (g.coerceIn(0f, 1f) * 255f).toInt()
        val bi = (b.coerceIn(0f, 1f) * 255f).toInt()
        return (0xFFL shl 24) or (ri.toLong() shl 16) or (gi.toLong() shl 8) or bi.toLong()
    }
}
