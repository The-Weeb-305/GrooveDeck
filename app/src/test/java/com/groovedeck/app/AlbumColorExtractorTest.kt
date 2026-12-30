package com.groovedeck.app

import com.groovedeck.app.ui.theme.AlbumColorExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AlbumColorExtractorTest {

    private fun argb(r: Int, g: Int, b: Int, a: Int = 255): Int {
        return ((a and 0xFF) shl 24) or
            ((r and 0xFF) shl 16) or
            ((g and 0xFF) shl 8) or
            (b and 0xFF)
    }

    private fun unpackRgb(color: Long): Triple<Int, Int, Int> {
        val r = ((color ushr 16) and 0xFFL).toInt()
        val g = ((color ushr 8) and 0xFFL).toInt()
        val b = (color and 0xFFL).toInt()
        return Triple(r, g, b)
    }

    @Test
    fun mostlyRedPixels_extractsRedDominantAccent() {
        val pixels = IntArray(100) { idx ->
            if (idx < 75) argb(218, 36, 52) else argb(24, 22, 26)
        }
        val result = AlbumColorExtractor.extractColorsFromPixels(pixels)
        val (r, g, b) = unpackRgb(result.accentArgb)
        val (sr, sg, sb) = unpackRgb(result.secondaryArgb)

        assertEquals(0xFFL, (result.accentArgb ushr 24) and 0xFFL)
        assertTrue("Expected red channel ($r) to dominate green ($g) and blue ($b)", r > g + 60 && r > b + 50)
        assertTrue("Expected secondary color ($sr,$sg,$sb) to be darker than accent", sr < r)
    }

    @Test
    fun mostlyCobaltBluePixels_extractsBlueDominantAccent() {
        val pixels = IntArray(100) { idx ->
            if (idx < 80) argb(32, 112, 230) else argb(240, 240, 242)
        }
        val result = AlbumColorExtractor.extractColorsFromPixels(pixels)
        val (r, g, b) = unpackRgb(result.accentArgb)

        assertTrue("Expected blue channel ($b) to dominate red ($r)", b > r + 60 && b >= g)
    }

    @Test
    fun grayscaleCover_extractsNearNeutralAccent() {
        val pixels = IntArray(64) { idx ->
            val v = 40 + (idx * 3) % 180
            argb(v, v, v)
        }
        val result = AlbumColorExtractor.extractColorsFromPixels(pixels)
        val (r, g, b) = unpackRgb(result.accentArgb)

        assertTrue("Expected near-neutral R/G/B for monochrome cover, got ($r, $g, $b)", abs(r - g) <= 4 && abs(b - r) <= 16)
        assertTrue("Expected readable mid-lightness accent, got $r", r in 100..210)
    }

    @Test
    fun emptyPixelArray_returnsFallbackColors() {
        val result = AlbumColorExtractor.extractColorsFromPixels(IntArray(0))
        assertEquals(0xFFE5A952L, result.accentArgb)
        assertEquals(0xFF282220L, result.secondaryArgb)
    }
}
