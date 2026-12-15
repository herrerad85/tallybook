package com.oriondev.moneywallet.utils

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class IconRecolorTest {

    companion object {

        private const val WHITE = 0xFFFFFF
        private const val BLACK = 0x000000

        private val DISC_COLORS = intArrayOf(0x4A90A4, 0xC0392B, 0x3A7BD5, 0xE67E22)
        private val FULL_CHANNEL_DISC_COLORS = intArrayOf(0xFFC107, 0x3AFFD5, 0x5B6BFF)
    }

    @Test
    fun blackWithAWhiteGlyphMapsTheDiscToBlackAndWhiteToWhite() {
        assertRecolors(0x000000, WHITE)
    }

    @Test
    fun yellowWithABlackGlyphMapsTheDiscToYellowAndWhiteToBlack() {
        assertRecolors(0xFFEB3B, BLACK)
    }

    @Test
    fun pinkWithAWhiteGlyphMapsTheDiscToPinkAndWhiteToWhite() {
        assertRecolors(0xE91E63, WHITE)
    }

    @Test
    fun pinkWithAWhiteGlyphRecolorsADiscThatHasAChannelAtFullStrength() {
        assertRecolors(0xE91E63, WHITE, FULL_CHANNEL_DISC_COLORS)
    }

    @Test
    fun yellowWithABlackGlyphRecolorsADiscThatHasAChannelAtFullStrength() {
        assertRecolors(0xFFEB3B, BLACK, FULL_CHANNEL_DISC_COLORS)
    }

    @Test
    fun aWhiteDiscIsLeftAsItIs() {
        val identity = floatArrayOf(
                1f, 0f, 0f, 0f, 0f,
                0f, 1f, 0f, 0f, 0f,
                0f, 0f, 1f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f)
        assertArrayEquals(identity, IconRecolor.matrix(WHITE, 0xE91E63, WHITE), 0f)
    }

    @Test
    fun alphaPassesThroughUnchanged() {
        val matrix = IconRecolor.matrix(0x4A90A4, 0xFFEB3B, BLACK)
        assertArrayEquals(floatArrayOf(0f, 0f, 0f, 1f, 0f), matrix.copyOfRange(15, 20), 0f)
    }

    private fun assertRecolors(color: Int, glyph: Int, discs: IntArray = DISC_COLORS) {
        for (disc in discs) {
            val matrix = IconRecolor.matrix(disc, color, glyph)
            assertEquals(20, matrix.size)
            val label = String.format("disc #%06X to #%06X", disc, color)
            assertColor("$label, disc", rgb(color), apply(matrix, rgb(disc)))
            assertColor("$label, glyph", rgb(glyph), apply(matrix, rgb(WHITE)))
            assertColor("$label, half way", blend(color, glyph), apply(matrix, blend(disc, WHITE)))
        }
    }

    private fun assertColor(label: String, expected: FloatArray, actual: FloatArray) {
        for (c in 0..2) {
            assertEquals("$label, channel $c", expected[c], actual[c], 1f)
        }
    }

    private fun apply(matrix: FloatArray, rgb: FloatArray): FloatArray {
        val out = FloatArray(3)
        for (row in 0..2) {
            val value = matrix[row * 5] * rgb[0] + matrix[row * 5 + 1] * rgb[1] +
                    matrix[row * 5 + 2] * rgb[2] + matrix[row * 5 + 4]
            out[row] = Math.max(0f, Math.min(255f, value))
        }
        return out
    }

    private fun rgb(color: Int): FloatArray {
        return floatArrayOf(((color shr 16) and 0xFF).toFloat(), ((color shr 8) and 0xFF).toFloat(), (color and 0xFF).toFloat())
    }

    private fun blend(first: Int, second: Int): FloatArray {
        val a = rgb(first)
        val b = rgb(second)
        return floatArrayOf((a[0] + b[0]) / 2f, (a[1] + b[1]) / 2f, (a[2] + b[2]) / 2f)
    }
}
