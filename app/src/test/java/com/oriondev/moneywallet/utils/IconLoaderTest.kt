package com.oriondev.moneywallet.utils

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class IconLoaderTest {

    @Test
    fun theLettersOfANameKeepAnEmojiWhole() {
        assertEquals("F🍕", IconLoader.getColorIconString("Food 🍕"))
        assertEquals("🍕F", IconLoader.getColorIconString("🍕 food"))
        assertEquals("🍕🍔", IconLoader.getColorIconString("🍕 🍔 food"))
        assertEquals("🍕", IconLoader.getColorIconString("🍕"))
        assertEquals("🍕", IconLoader.getColorIconString("🍕Pizza"))
        assertEquals("🇲🇽T", IconLoader.getColorIconString("🇲🇽 Trip"))
        assertEquals("👨‍👩‍👧F", IconLoader.getColorIconString("👨‍👩‍👧 Family"))
        assertEquals("1️⃣F", IconLoader.getColorIconString("1️⃣ First"))
        assertEquals("❤️H", IconLoader.getColorIconString("❤️ Health"))
        assertEquals("🅰️A", IconLoader.getColorIconString("🅰️ Alpha"))
    }

    @Test
    fun aLetterIsTakenWithoutTheSignsJoinedToIt() {
        assertEquals("ടട", IconLoader.getColorIconString("ട്രാൻസ്ഫർ ടാക്സ്"))
        assertEquals("ഭപ", IconLoader.getColorIconString("ഭക്ഷണവും പാനീയങ്ങളും"))
        assertEquals("𠮷", IconLoader.getColorIconString("𠮷野家"))
    }

    @Test
    fun theLettersOfAPlainNameAreTheFirstOfItsFirstTwoWords() {
        assertEquals("R", IconLoader.getColorIconString("rent"))
        assertEquals("EO", IconLoader.getColorIconString("  eating   out 🍕"))
        assertEquals("É", IconLoader.getColorIconString("école"))
    }

    @Test
    fun aNameWithNothingInItGivesAQuestionMark() {
        assertEquals("?", IconLoader.getColorIconString(null))
        assertEquals("?", IconLoader.getColorIconString(""))
        assertEquals("?", IconLoader.getColorIconString("   "))
    }
}
