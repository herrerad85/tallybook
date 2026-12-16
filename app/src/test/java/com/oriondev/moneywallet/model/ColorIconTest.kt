package com.oriondev.moneywallet.model

import android.os.Parcel

import com.oriondev.moneywallet.utils.IconLoader

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ColorIconTest {

    companion object {

        private const val LETTERS = "{\"type\":\"color\",\"color\":\"#E91E63\",\"name\":\"AB\"}"
        private const val EMOJI = "{\"type\":\"color\",\"color\":\"#E91E63\",\"name\":\"😀\",\"emoji\":true}"
        private const val SMILE = "😀"
    }

    @Test
    fun aLetterIconWritesBackExactlyWhatItWasReadFrom() {
        assertEquals(LETTERS, IconLoader.parse(LETTERS).toString())
    }

    @Test
    fun aLetterIconBuiltInCodeWritesNoEmojiKey() {
        assertEquals(LETTERS, ColorIcon("#E91E63", "AB").toString())
    }

    @Test
    fun anEmojiIconWritesTheEmojiKeyAfterTheName() {
        assertEquals(EMOJI, ColorIcon("#E91E63", SMILE, true).toString())
    }

    @Test
    fun anEmojiIconParsesBackAsAnEmojiWithItsName() {
        val icon = IconLoader.parse(ColorIcon("#E91E63", SMILE, true).toString())
        assertTrue("not a color icon: $icon", icon is ColorIcon)
        assertTrue((icon as ColorIcon).isEmoji())
        assertEquals(SMILE, icon.getName())
        assertEquals(0xFFE91E63.toInt(), icon.getColor())
    }

    @Test
    fun jsonWithoutTheEmojiKeyReadsAsNotAnEmoji() {
        val icon = IconLoader.parse(LETTERS)
        assertTrue("not a color icon: $icon", icon is ColorIcon)
        assertFalse((icon as ColorIcon).isEmoji())
    }

    @Test
    fun aParcelRoundTripKeepsTheEmojiFlag() {
        val back = roundTrip(ColorIcon(JSONObject(EMOJI)))
        assertTrue(back.isEmoji())
        assertEquals(SMILE, back.getName())
        assertEquals(EMOJI, back.toString())
    }

    @Test
    fun aParcelRoundTripKeepsALetterIconAsNotAnEmoji() {
        val back = roundTrip(ColorIcon(JSONObject(LETTERS)))
        assertFalse(back.isEmoji())
        assertEquals(LETTERS, back.toString())
    }

    @Test
    fun aNewNameOnAnEmojiIconGivesALetterIconOnTheSameColor() {
        val icon = ColorIcon(ColorIcon(JSONObject(EMOJI)), "AB")
        assertFalse(icon.isEmoji())
        assertEquals(LETTERS, icon.toString())
    }

    private fun roundTrip(icon: ColorIcon): ColorIcon {
        val parcel = Parcel.obtain()
        icon.writeToParcel(parcel, 0)
        parcel.setDataPosition(0)
        val back = ColorIcon.CREATOR.createFromParcel(parcel)
        parcel.recycle()
        return back
    }
}
