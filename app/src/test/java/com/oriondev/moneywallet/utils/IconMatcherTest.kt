package com.oriondev.moneywallet.utils

import android.content.Context
import androidx.test.core.app.ApplicationProvider

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.io.File

@RunWith(RobolectricTestRunner::class)
class IconMatcherTest {

    private val mContext = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun everyMissingNameFromTheRequestGetsItsIcon() {
        val expected = mapOf(
                "abacus_2" to "abacus",
                "baby_1" to "baby",
                "car_14" to "car",
                "cat_14" to "cat",
                "coin_stack" to "coins",
                "creditcard" to "credit_card",
                "deal" to "handshake",
                "dollar_bill" to "money",
                "dollar_bills" to "money",
                "dollar_bills_coins" to "money",
                "internet_modem" to "router",
                "line_chart_08" to "chart_line_up",
                "piggybank" to "piggy_bank",
                "pill_34" to "pill",
                "pizza_1" to "pizza",
                "school_bus" to "bus",
                "strawberry_cake_1" to "cake",
                "suitcase" to "briefcase",
                "thermometer_1" to "thermometer_2",
                "uniform" to "shirt",
                "wallet" to "wallet_2")
        for ((name, icon) in expected) {
            assertEquals(name, "ic_icon_$icon", IconMatcher.resolve(mContext, "ic_icon_$name"))
        }
    }

    @Test
    fun anIconTheAppHasIsNeverSwapped() {
        for (name in readIconNames()) {
            assertEquals("ic_icon_$name", IconMatcher.resolve(mContext, "ic_icon_$name"))
        }
    }

    @Test
    fun aNameWithNothingCloseIsLeftAlone() {
        assertEquals("ic_icon_paidpack_test", IconMatcher.resolve(mContext, "ic_icon_paidpack_test"))
        assertEquals("ic_icon_12", IconMatcher.resolve(mContext, "ic_icon_12"))
        assertEquals("ic_icon_usb3_key", IconMatcher.resolve(mContext, "ic_icon_usb3_key"))
        assertNull(IconMatcher.resolve(mContext, null))
    }

    @Test
    fun everyHandMatchPointsAtAnIconAndReplacesNone() {
        val names = readIconNames()
        for ((name, icon) in IconMatcher.HAND_MATCHES) {
            assertTrue("$name points at $icon, which is not an icon", names.contains(icon))
            assertTrue("$name is an icon already", !names.contains(name))
        }
    }

    @Test
    fun aNameThatOnlyDiffersByItsNumberWinsOverAShorterOne() {
        assertEquals("books", IconMatcher.findClosest("books_3", linkedSetOf("book", "books")))
    }

    @Test
    fun aNameWrittenAsOneWordIsFoundWhenAPartEndsInS() {
        assertEquals("ic_icon_gas_pump", IconMatcher.resolve(mContext, "ic_icon_gaspump"))
        assertEquals("ic_icon_gas_pump", IconMatcher.resolve(mContext, "ic_icon_gaspumps_7"))
    }

    @Test
    fun aPluralInsideTheNameIsIgnored() {
        assertEquals("ic_icon_game_controller", IconMatcher.resolve(mContext, "ic_icon_games_controller"))
        assertEquals("ic_icon_game_controller", IconMatcher.resolve(mContext, "ic_icon_games_controller_2"))
    }

    @Test
    fun theShortestNameWinsATie() {
        assertEquals("car", IconMatcher.findClosest("cars", linkedSetOf("car_2", "car")))
    }

    private fun readIconNames(): Set<String> {
        val drawables = File("src/main/res/drawable").listFiles()
        assertTrue("drawable folder not found", drawables != null)
        val names = drawables!!.map { it.name }
                .filter { it.startsWith("ic_icon_") && it.endsWith(".xml") }
                .map { it.removePrefix("ic_icon_").removeSuffix(".xml") }
                .toSet()
        assertEquals(591, names.size)
        return names
    }
}
