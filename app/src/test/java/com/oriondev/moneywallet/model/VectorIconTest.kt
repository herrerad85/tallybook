package com.oriondev.moneywallet.model

import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.os.Parcel
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.drawable.DotMatrixDrawable
import com.oriondev.moneywallet.utils.IconLoader
import com.oriondev.moneywallet.utils.IconRecolor

import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class VectorIconTest {

    companion object {

        private const val UNCOLORED = "{\"type\":\"resource\",\"resource\":\"ic_icon_abacus\"}"
        private const val COLORED = "{\"type\":\"resource\",\"resource\":\"ic_icon_abacus\",\"color\":\"#E91E63\"}"
        private const val UNSHIPPED = "{\"type\":\"resource\",\"resource\":\"ic_icon_dollar_bill\"}"
        private const val COLORED_UNSHIPPED = "{\"type\":\"resource\",\"resource\":\"ic_icon_dollar_bill\",\"color\":\"#E91E63\"}"
        private const val UNMATCHED = "{\"type\":\"resource\",\"resource\":\"ic_icon_paidpack_test\"}"
    }

    @Test
    fun anUncoloredIconWritesBackExactlyWhatItWasReadFrom() {
        assertEquals(UNCOLORED, VectorIcon(JSONObject(UNCOLORED)).toString())
    }

    @Test
    fun aColoredIconKeepsItsColor() {
        val icon = VectorIcon(JSONObject(COLORED))
        assertEquals("#E91E63", icon.getColor())
        assertEquals(COLORED, icon.toString())
    }

    @Test
    fun anEmptyColorReadsAsNoColor() {
        val icon = VectorIcon(JSONObject("{\"type\":\"resource\",\"resource\":\"ic_icon_abacus\",\"color\":\"\"}"))
        assertNull(icon.getColor())
        assertEquals(UNCOLORED, icon.toString())
    }

    @Test
    fun theLoaderReadsAColoredIconAsAVectorIconWithItsColor() {
        val icon = IconLoader.parse(COLORED)
        assertTrue("not a vector icon: $icon", icon is VectorIcon)
        assertEquals("ic_icon_abacus", (icon as VectorIcon).getResourceName())
        assertEquals("#E91E63", icon.getColor())
    }

    @Test
    fun aColorGivenToAnIconKeepsItsResource() {
        val icon = VectorIcon(VectorIcon(JSONObject(UNCOLORED)), "#FFEB3B")
        assertEquals("{\"type\":\"resource\",\"resource\":\"ic_icon_abacus\",\"color\":\"#FFEB3B\"}", icon.toString())
    }

    @Test
    fun aParcelRoundTripKeepsTheColor() {
        val back = roundTrip(VectorIcon(JSONObject(COLORED)))
        assertEquals("ic_icon_abacus", back.getResourceName())
        assertEquals("#E91E63", back.getColor())
    }

    @Test
    fun aParcelRoundTripKeepsNoColorAsNoColor() {
        val back = roundTrip(VectorIcon(JSONObject(UNCOLORED)))
        assertEquals("ic_icon_abacus", back.getResourceName())
        assertNull(back.getColor())
        assertEquals(UNCOLORED, back.toString())
    }

    @Test
    fun aColoredIconIsDrawnWithAFilterAndAnUncoloredOneWithout() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val colored = VectorIcon(JSONObject(COLORED)).getDrawable(context)
        assertNotNull(colored)
        assertNotNull("the colored icon has no filter", colored!!.colorFilter)
        val plain = VectorIcon(JSONObject(UNCOLORED)).getDrawable(context)
        assertNotNull(plain)
        assertNull("the uncolored icon has a filter", plain!!.colorFilter)
    }

    @Test
    fun aLightColorIsDrawnWithTheMatrixThatTurnsTheDiscIntoItUnderABlackGlyph() {
        val icon = VectorIcon(VectorIcon(JSONObject(UNCOLORED)), "#FFEB3B")
        assertDrawnWith(IconRecolor.matrix(0x4A90A4, 0xFFEB3B, 0x000000), icon)
    }

    @Test
    fun aDarkColorIsDrawnWithTheMatrixThatTurnsTheDiscIntoItUnderAWhiteGlyph() {
        assertDrawnWith(IconRecolor.matrix(0x4A90A4, 0xE91E63, 0xFFFFFF), VectorIcon(JSONObject(COLORED)))
    }

    @Test
    fun anIconTheAppLacksIsDrawnAsTheClosestOneAndKeepsItsStoredName() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val icon = VectorIcon(JSONObject(UNSHIPPED))
        assertEquals(R.drawable.ic_icon_money, icon.getResource(context))
        assertEquals(R.drawable.ic_icon_money, shadowOf(icon.getDrawable(context)).createdFromResId)
        assertEquals("ic_icon_dollar_bill", icon.getResourceName())
        assertEquals(UNSHIPPED, icon.toString())
    }

    @Test
    fun anIconTheAppLacksIsColoredFromTheDiscOfTheClosestOne() {
        assertDrawnWith(IconRecolor.matrix(0x8E44AD, 0xE91E63, 0xFFFFFF), VectorIcon(JSONObject(COLORED_UNSHIPPED)))
    }

    @Test
    fun anIconTheAppLacksHasTheClosestDotMatrixGrid() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        PreferenceManager.initialize(context)
        PreferenceManager.setDotMatrixIconsEnabled(true)
        try {
            assertTrue(VectorIcon(JSONObject(UNSHIPPED)).getDrawable(context) is DotMatrixDrawable)
            assertNull(VectorIcon(JSONObject(UNMATCHED)).getDrawable(context))
        } finally {
            PreferenceManager.setDotMatrixIconsEnabled(false)
        }
    }

    @Test
    fun anIconWithNothingCloseIsNotDrawn() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val icon = VectorIcon(JSONObject(UNMATCHED))
        assertEquals(0, icon.getResource(context))
        assertNull(icon.getDrawable(context))
    }

    private fun assertDrawnWith(expected: FloatArray, icon: VectorIcon) {
        val drawable = icon.getDrawable(ApplicationProvider.getApplicationContext<Context>())
        assertNotNull(drawable)
        val filter = drawable!!.colorFilter
        assertTrue("not a color matrix filter: $filter", filter is ColorMatrixColorFilter)
        val matrix = ColorMatrix()
        (filter as ColorMatrixColorFilter).getColorMatrix(matrix)
        assertArrayEquals(expected, matrix.array, 1e-4f)
    }

    private fun roundTrip(icon: VectorIcon): VectorIcon {
        val parcel = Parcel.obtain()
        icon.writeToParcel(parcel, 0)
        parcel.setDataPosition(0)
        val back = VectorIcon.CREATOR.createFromParcel(parcel)
        parcel.recycle()
        return back
    }
}
