package com.oriondev.moneywallet.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EmojiIconTextTest {

    companion object {

        private const val GRINNING = "😀"
        private const val FLAG_MEXICO = "🇲🇽"
        private const val FLAG_UNITED_STATES = "🇺🇸"
        private const val FAMILY = "👨‍👩‍👧"
        private const val THUMBS_UP_MEDIUM = "👍🏽"
        private const val KEYCAP_ONE = "1️⃣"
        private const val ZERO_WIDTH_JOINER = "\u200D"
    }

    @Test
    fun aSingleEmojiIsAccepted() {
        assertTrue(EmojiIconText.isSingleSymbol(GRINNING))
    }

    @Test
    fun aFlagIsAccepted() {
        assertTrue(EmojiIconText.isSingleSymbol(FLAG_MEXICO))
    }

    @Test
    fun aFamilyJoinedByZeroWidthJoinersIsAccepted() {
        assertTrue(EmojiIconText.isSingleSymbol(FAMILY))
    }

    @Test
    fun anEmojiWithASkinToneIsAccepted() {
        assertTrue(EmojiIconText.isSingleSymbol(THUMBS_UP_MEDIUM))
    }

    @Test
    fun aKeycapIsAcceptedAlthoughItStartsWithADigit() {
        assertTrue(EmojiIconText.isSingleSymbol(KEYCAP_ONE))
    }

    @Test
    fun aCurrencySymbolIsAccepted() {
        assertTrue(EmojiIconText.isSingleSymbol("€"))
    }

    @Test
    fun aLetterIsRefused() {
        assertFalse(EmojiIconText.isSingleSymbol("A"))
    }

    @Test
    fun aDigitIsRefused() {
        assertFalse(EmojiIconText.isSingleSymbol("7"))
    }

    @Test
    fun anAccentedLetterIsRefused() {
        assertFalse(EmojiIconText.isSingleSymbol("é"))
    }

    @Test
    fun aHanCharacterIsRefused() {
        assertFalse(EmojiIconText.isSingleSymbol("中"))
    }

    @Test
    fun twoEmojiAreRefused() {
        assertFalse(EmojiIconText.isSingleSymbol(GRINNING + GRINNING))
    }

    @Test
    fun twoFlagsInARowAreRefused() {
        assertFalse(EmojiIconText.isSingleSymbol(FLAG_UNITED_STATES + FLAG_MEXICO))
    }

    @Test
    fun twoEmojiLinkedByAJoinerThatStillDrawAsTwoAreRefused() {
        assertFalse(EmojiIconText.isSingleSymbol(GRINNING + ZERO_WIDTH_JOINER + GRINNING))
    }

    @Test
    fun anEmojiFollowedByALetterIsRefused() {
        assertFalse(EmojiIconText.isSingleSymbol(GRINNING + "A"))
    }

    @Test
    fun aSpaceIsRefused() {
        assertFalse(EmojiIconText.isSingleSymbol(" "))
    }

    @Test
    fun emptyTextIsRefused() {
        assertFalse(EmojiIconText.isSingleSymbol(""))
    }

    @Test
    fun noTextIsRefused() {
        assertFalse(EmojiIconText.isSingleSymbol(null))
    }
}
