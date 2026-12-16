package com.oriondev.moneywallet.ui.drawable

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.Drawable
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.ui.view.theme.ThemeEngine

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DotMatrixDrawableTest {

    companion object {

        private const val ICON = "ic_icon_abacus"
        private const val THRESHOLD_ICON = "ic_icon_cat"
        private const val SPILL_ICON = "ic_icon_barcode"
        private const val LIGHT_TILE = 0xFFF4EDE0.toInt()
        private const val LIGHT_INK = 0xFFD4541E.toInt()
        private const val DARK_TILE = 0xFF2B2622.toInt()
        private const val DARK_INK = 0xFFE8743A.toInt()
        private const val UNLIT_ALPHA = 26
    }

    private lateinit var mContext: Context
    private lateinit var mLevels: Array<IntArray>

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        ThemeEngine.setMode(ThemeEngine.Mode.LIGHT)
        mLevels = levels(ICON)
    }

    @After
    fun restoreTheDefaultMode() {
        ThemeEngine.setMode(ThemeEngine.Mode.LIGHT)
    }

    @Test
    fun aFullyCoveredCellIsAFullInkDotAt105() {
        assertEquals(0xff, mLevels[10][5])
        val bitmap = draw(picture(), 105)
        for (x in 39..40) {
            for (y in 59..60) {
                assertColor("($x, $y)", LIGHT_INK, bitmap.getPixel(x, y), 0)
            }
        }
    }

    @Test
    fun anEmptyCellInsideTheTileIsAFaintInkDotAt105() {
        assertEquals(0x00, mLevels[7][11])
        val bitmap = draw(picture(), 105)
        for (x in 63..64) {
            for (y in 47..48) {
                assertColor("($x, $y)", over(LIGHT_INK, UNLIT_ALPHA, LIGHT_TILE), bitmap.getPixel(x, y), 2)
            }
        }
    }

    @Test
    fun aDotGrowsWithItsCellsCoverageAt105() {
        assertEquals(0xff, mLevels[10][5])
        assertEquals(0x54, mLevels[12][6])
        val bitmap = draw(picture(), 105)
        assertColor("full cell", LIGHT_INK, bitmap.getPixel(40, 60), 0)
        assertNotEquals("partial cell", LIGHT_INK, bitmap.getPixel(44, 68))
        assertEquals("full cell area", 8.87, inkArea(bitmap, 38, 58), 0.6)
        assertEquals("partial cell area", 3.80, inkArea(bitmap, 42, 66), 0.6)
    }

    @Test
    fun aLitCellIsARoundDotEvenAtAPitchOfTwo() {
        assertEquals(0xff, mLevels[10][5])
        val bitmap = draw(picture(), 60)
        val pixel = bitmap.getPixel(23, 33)
        assertNotEquals("top left pixel of the cell", LIGHT_INK, pixel)
        assertTrue("no ink in the top left pixel of the cell", Color.blue(pixel) < Color.blue(LIGHT_TILE) - 40)
    }

    @Test
    fun anEmptyCellIsAFaintSquareAtAPitchOfTwo() {
        assertEquals(0x00, mLevels[7][11])
        val bitmap = draw(picture(), 60)
        assertColor("the cell's pixel", over(LIGHT_INK, UNLIT_ALPHA, LIGHT_TILE), bitmap.getPixel(35, 27), 2)
        assertColor("the gap beside it", LIGHT_TILE, bitmap.getPixel(36, 27), 0)
    }

    @Test
    fun aSmallTileDrawsNothingOutsideItsCircle() {
        val bitmap = draw(picture(SPILL_ICON), 36)
        for (x in 0 until 36) {
            for (y in 0 until 36) {
                val dx = x + 0.5 - 18
                val dy = y + 0.5 - 18
                if (dx * dx + dy * dy > 19.0 * 19.0) {
                    assertEquals("($x, $y)", 0, Color.alpha(bitmap.getPixel(x, y)))
                }
            }
        }
    }

    @Test
    fun aCellAtThirtyIsFaintAndOneAtThirtyOneIsLit() {
        val levels = levels(THRESHOLD_ICON)
        assertEquals(30, levels[5][4])
        assertEquals(31, levels[11][6])
        val bitmap = draw(picture(THRESHOLD_ICON), 105)
        val faint = over(LIGHT_INK, UNLIT_ALPHA, LIGHT_TILE)
        assertColor("level 30", faint, bitmap.getPixel(35, 39), 2)
        assertTrue("level 31", Color.blue(bitmap.getPixel(43, 63)) < Color.blue(faint) - 20)
    }

    @Test
    fun boundsAwayFromTheOriginDrawTheSameIconShifted() {
        for (side in intArrayOf(60, 36)) {
            val square = draw(picture(), side)
            val bitmap = Bitmap.createBitmap(110, 90, Bitmap.Config.ARGB_8888)
            val drawable = picture()
            drawable.setBounds(37, 11, 37 + side, 11 + side + 12)
            drawable.draw(Canvas(bitmap))
            val inside = side / 2.0 - 2
            for (x in 0 until side) {
                for (y in 0 until side) {
                    val dx = x + 0.5 - side / 2.0
                    val dy = y + 0.5 - side / 2.0
                    if (dx * dx + dy * dy < inside * inside) {
                        assertColor("$side ($x, $y)", square.getPixel(x, y), bitmap.getPixel(x + 37, y + 17), 1)
                    }
                }
            }
        }
    }

    @Test
    fun theDarkThemeDrawsTheSameDotsInItsOwnColors() {
        ThemeEngine.setMode(ThemeEngine.Mode.DARK)
        val bitmap = draw(picture(), 105)
        assertColor("full cell", DARK_INK, bitmap.getPixel(40, 60), 0)
        assertColor("empty cell", over(DARK_INK, UNLIT_ALPHA, DARK_TILE), bitmap.getPixel(64, 48), 2)
    }

    @Test
    fun aLetterIconKeepsItsSmallDotsAndNoFaintOnes() {
        val tile = 0xFFF6EDBC.toInt()
        val ink = 0xFF877E20.toInt()
        val letter: Drawable = DotMatrixDrawable.forText("A", 0xFFFFEB3B.toInt()) ?: throw AssertionError("no drawable for A")
        val bitmap = draw(letter, 105)
        assertColor("lit cell", ink, bitmap.getPixel(47, 32), 0)
        assertColor("beside the lit dot", tile, bitmap.getPixel(49, 32), 0)
        assertColor("empty cell", tile, bitmap.getPixel(37, 32), 0)
        assertColor("empty cell", tile, bitmap.getPixel(38, 33), 0)
    }

    private fun picture(icon: String = ICON): Drawable {
        return DotMatrixDrawable.forResource(mContext, icon, null) ?: throw AssertionError("no drawable for $icon")
    }

    private fun levels(icon: String): Array<IntArray> {
        val lines = String(Files.readAllBytes(File("src/main/assets", DotMatrixDrawable.ASSET).toPath()), StandardCharsets.UTF_8).split("\n")
        val first = lines.indexOf(icon.substring(DotMatrixDrawable.RESOURCE_PREFIX.length))
        return Array(17) { r -> IntArray(17) { c -> Integer.parseInt(lines[first + 1 + r].substring(2 * c, 2 * c + 2), 16) } }
    }

    private fun draw(drawable: Drawable, side: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, side, side)
        drawable.draw(Canvas(bitmap))
        return bitmap
    }

    private fun inkArea(bitmap: Bitmap, left: Int, top: Int): Double {
        var area = 0.0
        for (x in left until left + 4) {
            for (y in top until top + 4) {
                area += (Color.blue(LIGHT_TILE) - Color.blue(bitmap.getPixel(x, y))).toDouble() / (Color.blue(LIGHT_TILE) - Color.blue(LIGHT_INK))
            }
        }
        return area
    }

    private fun over(color: Int, alpha: Int, below: Int): Int {
        val outAlpha = alpha + Color.alpha(below) * (255 - alpha) / 255f
        if (outAlpha == 0f) {
            return 0
        }
        val channel = { shift: Int ->
            val top = (color shr shift) and 0xFF
            val bottom = (below shr shift) and 0xFF
            Math.round((top * alpha + bottom * Color.alpha(below) * (255 - alpha) / 255f) / outAlpha)
        }
        return Color.argb(Math.round(outAlpha), channel(16), channel(8), channel(0))
    }

    private fun assertColor(message: String, expected: Int, actual: Int, tolerance: Int) {
        for (shift in 0..24 step 8) {
            val e = (expected shr shift) and 0xFF
            val a = (actual shr shift) and 0xFF
            if (Math.abs(e - a) > tolerance) {
                throw AssertionError(String.format("%s: expected #%08X, was #%08X", message, expected, actual))
            }
        }
    }
}
