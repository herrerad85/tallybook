/*
 * Copyright (c) 2026.
 *
 * This file is part of MoneyWallet.
 *
 * MoneyWallet is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * MoneyWallet is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with MoneyWallet.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.oriondev.moneywallet.ui.adapter.recycler

import android.content.Context
import android.content.res.Resources
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

import java.util.Locale

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CardLongTitleTest {

    companion object {

        private val LAYOUTS = intArrayOf(
                R.layout.adapter_budget_item,
                R.layout.adapter_debt_item,
                R.layout.adapter_saving_item,
                R.layout.adapter_model_transaction_item,
                R.layout.adapter_model_transfer_item
        )

        private const val CATEGORIES =
                "Groceries, Restaurants, Coffee, Transport, Fuel, Parking, Entertainment, Utilities"
        private const val DESCRIPTION =
                "Rent and shared bills for the flat, split with two friends, paid each first Monday"
        private const val SHORT_TITLE = "Rent"
        private const val MONEY = "€ 1,250.00"
        private const val WIDE_MONEY = "€ 1,250,000,000.00"
        private val WALLETS = String.format(Locale.ENGLISH, "%s -> %s",
                "Everyday Household Checking Account", "Long Term Emergency Savings Reserve")
        private const val TEXT_GUIDELINE_DP = 40
        private const val MARGIN_ABOVE_THE_BAR_DP = 8
        private const val MARGIN_ABOVE_THE_SECONDARY_TEXT_DP = 0
        private const val GAP_UNDER_THE_BAR_DP = 12
        private const val GAP_UNDER_THE_SECONDARY_TEXT_DP = 5
    }

    @Test
    @Config(qualifiers = "en-w360dp-xhdpi", fontScale = 0.8f)
    fun aLongTitleWrapsDownwardInsideTheTopSectionAtSmallText() {
        assertEveryLongTitleInside()
    }

    @Test
    @Config(qualifiers = "en-w360dp-xhdpi")
    fun aLongTitleWrapsDownwardInsideTheTopSectionAtDefaultText() {
        assertEveryLongTitleInside()
    }

    @Test
    @Config(qualifiers = "en-w360dp-xhdpi", fontScale = 1.3f)
    fun aLongTitleWrapsDownwardInsideTheTopSectionAtLargeText() {
        assertEveryLongTitleInside()
    }

    @Test
    @Config(qualifiers = "en-w360dp-xhdpi", fontScale = 2.0f)
    fun aLongTitleWrapsDownwardInsideTheTopSectionAtTheLargestText() {
        assertEveryLongTitleInside()
    }

    @Test
    @Config(qualifiers = "en-w360dp-xhdpi", fontScale = 2.0f)
    fun aWideAmountKeepsTheTitleBesideItInsideTheTopSectionAtTheLargestText() {
        for (layout in LAYOUTS) {
            val section = topSectionOf(layout, longTitleOf(layout), WIDE_MONEY)
            assertLongTitleInside(layout, section)
            assertTitleBeforeTheMoney(layout, section)
        }
    }

    @Test
    @Config(qualifiers = "en-w360dp-xhdpi")
    fun aOneLineTitleKeepsTheGapUnderTheViewBelowItWithTheAvatarInPlace() {
        for (layout in LAYOUTS) {
            val section = topSectionOf(layout, SHORT_TITLE, MONEY)
            assertTrue(nameOf(layout) + " section height " + section.height,
                    section.height >= pixels(R.dimen.material_component_lists_card_top_layout_height))
            assertGapUnderTheViewBelowTheTitle(layout, section)
            assertTitleAtTheAvatarTop(layout, section)
            assertAvatarAtTheTop(layout, section)
        }
    }

    @Test
    @Config(qualifiers = "en-w360dp-xhdpi", fontScale = 0.8f)
    fun aOneLineTitleAtSmallTextKeepsTheOneLineSectionWithTheViewBelowItUnderTheTextGuideline() {
        for (layout in LAYOUTS) {
            val section = topSectionOf(layout, SHORT_TITLE, MONEY)
            assertEquals(nameOf(layout) + " section height",
                    pixels(R.dimen.material_component_lists_card_top_layout_height), section.height)
            assertViewBelowTheTitleUnderTheTextGuideline(layout, section)
            assertTitleAtTheAvatarTop(layout, section)
            assertAvatarAtTheTop(layout, section)
        }
    }

    @Test
    @Config(qualifiers = "en-w360dp-xhdpi")
    fun aLongTransferWalletLineWrapsDownwardInsideTheTopSectionAtDefaultText() {
        assertTransferWalletLineInside()
    }

    @Test
    @Config(qualifiers = "en-w360dp-xhdpi", fontScale = 2.0f)
    fun aLongTransferWalletLineWrapsDownwardInsideTheTopSectionAtTheLargestText() {
        assertTransferWalletLineInside()
    }

    private fun assertEveryLongTitleInside() {
        for (layout in LAYOUTS) {
            assertLongTitleInside(layout, topSectionOf(layout, longTitleOf(layout), MONEY))
        }
    }

    private fun assertLongTitleInside(layout: Int, section: ViewGroup) {
        assertTitleInside(layout, section)
        assertTitleAtTheAvatarTop(layout, section)
        assertMoneyOnTheFirstLine(layout, section)
        assertViewBelowTheTitleInside(layout, section)
        assertTallerThanTheOneLineSection(layout, section)
        assertGapUnderTheViewBelowTheTitle(layout, section)
        assertAvatarAtTheTop(layout, section)
    }

    private fun assertTransferWalletLineInside() {
        val layout = R.layout.adapter_model_transfer_item
        val section = topSectionOf(layout,
                resources().getString(R.string.system_category_transfer), MONEY, WALLETS)
        assertOneLineTitleOverAWrappedWalletLine(layout, section)
        assertTitleAtTheAvatarTop(layout, section)
        assertMoneyOnTheFirstLine(layout, section)
        assertViewBelowTheTitleInside(layout, section)
        assertTallerThanTheOneLineSection(layout, section)
        assertGapUnderTheViewBelowTheTitle(layout, section)
        assertAvatarAtTheTop(layout, section)
    }

    private fun assertTitleInside(layout: Int, section: ViewGroup) {
        val title = section.findViewById<TextView>(R.id.primary_text_view)
        val name = nameOf(layout)
        assertTrue(name + " title lines " + title.lineCount, title.lineCount >= 2)
        assertTrue(name + " title top at " + title.top, title.top >= 0)
        assertTrue(name + " title bottom at " + title.bottom + " inside the section of "
                + section.height, title.bottom <= section.height)
        assertEveryLineShown(layout, "title", title)
    }

    private fun assertOneLineTitleOverAWrappedWalletLine(layout: Int, section: ViewGroup) {
        val title = section.findViewById<TextView>(R.id.primary_text_view)
        val wallets = section.findViewById<TextView>(R.id.secondary_text_view)
        val name = nameOf(layout)
        assertEquals(name + " title lines", 1, title.lineCount)
        assertTrue(name + " wallet line lines " + wallets.lineCount, wallets.lineCount >= 2)
        assertEveryLineShown(layout, "wallet line", wallets)
        assertEveryLineShown(layout, "title", title)
    }

    private fun assertEveryLineShown(layout: Int, view: String, text: TextView) {
        val textHeight = text.layout.getLineBottom(text.lineCount - 1) +
                text.compoundPaddingTop + text.compoundPaddingBottom
        assertTrue(nameOf(layout) + " " + view + " height " + text.height
                + " under its text of " + textHeight, text.height >= textHeight)
    }

    private fun assertTitleAtTheAvatarTop(layout: Int, section: ViewGroup) {
        assertEquals(nameOf(layout) + " title top", expectedAvatarTop(),
                section.findViewById<View>(R.id.primary_text_view).top)
    }

    private fun assertTitleBeforeTheMoney(layout: Int, section: ViewGroup) {
        val title = section.findViewById<View>(R.id.primary_text_view)
        val money = section.findViewById<View>(R.id.money_text_view)
        val name = nameOf(layout)
        assertTrue(name + " title ends at " + title.right + " past the money at "
                + money.left, title.right <= money.left)
        assertTrue(name + " money ends at " + money.right + " outside the section of "
                + section.width, money.right <= section.width)
    }

    private fun assertMoneyOnTheFirstLine(layout: Int, section: ViewGroup) {
        val title = section.findViewById<TextView>(R.id.primary_text_view)
        val money = section.findViewById<TextView>(R.id.money_text_view)
        val name = nameOf(layout)
        assertTrue(name + " money top at " + money.top, money.top >= 0)
        assertEquals(name + " money baseline", title.top + title.baseline,
                money.top + money.baseline)
    }

    private fun assertViewBelowTheTitleInside(layout: Int, section: ViewGroup) {
        val title = section.findViewById<View>(R.id.primary_text_view)
        val money = section.findViewById<View>(R.id.money_text_view)
        val below = viewBelowTheTitle(section)
        val name = nameOf(layout)
        val textBottom = Math.max(title.bottom, money.bottom)
        assertTrue(name + " view below the title at " + below.top + " above " + textBottom,
                below.top >= textBottom)
        assertTrue(name + " view below the title ends at " + below.bottom
                + " outside the section of " + section.height,
                below.bottom <= section.height)
    }

    private fun assertViewBelowTheTitleUnderTheTextGuideline(layout: Int, section: ViewGroup) {
        val below = viewBelowTheTitle(section)
        val margin = if (below.id == R.id.progress_bar)
            MARGIN_ABOVE_THE_BAR_DP else MARGIN_ABOVE_THE_SECONDARY_TEXT_DP
        assertEquals(nameOf(layout) + " view below the title top",
                dipPixels(TEXT_GUIDELINE_DP + margin), below.top)
    }

    private fun assertTallerThanTheOneLineSection(layout: Int, section: ViewGroup) {
        assertTrue(nameOf(layout) + " section height " + section.height,
                section.height > pixels(R.dimen.material_component_lists_card_top_layout_height))
    }

    private fun assertGapUnderTheViewBelowTheTitle(layout: Int, section: ViewGroup) {
        val below = viewBelowTheTitle(section)
        val gap = if (below.id == R.id.progress_bar)
            GAP_UNDER_THE_BAR_DP else GAP_UNDER_THE_SECONDARY_TEXT_DP
        assertEquals(nameOf(layout) + " gap under the view below the title", dipPixels(gap),
                section.height - below.bottom)
    }

    private fun assertAvatarAtTheTop(layout: Int, section: ViewGroup) {
        assertEquals(nameOf(layout) + " avatar top", expectedAvatarTop(),
                section.findViewById<View>(R.id.avatar_image_view).top)
    }

    private fun expectedAvatarTop(): Int {
        val margin = pixels(R.dimen.material_component_lists_card_avatar_top_margin)
        return margin + (pixels(R.dimen.material_component_lists_card_top_layout_height)
                - margin - pixels(R.dimen.material_component_lists_card_avatar_height)) / 2
    }

    private fun viewBelowTheTitle(section: ViewGroup): View {
        val progress: View? = section.findViewById(R.id.progress_bar)
        return if (progress != null) progress else section.findViewById(R.id.secondary_text_view)
    }

    private fun longTitleOf(layout: Int): String {
        return if (layout == R.layout.adapter_budget_item) CATEGORIES else DESCRIPTION
    }

    private fun topSectionOf(layout: Int, title: String, amount: String): ViewGroup {
        val context = ContextThemeWrapper(
                ApplicationProvider.getApplicationContext(), R.style.MoneyWalletAppTheme)
        val parent = FrameLayout(context)
        LayoutInflater.from(context).inflate(layout, parent, true)
        val primary = parent.findViewById<TextView>(R.id.primary_text_view)
        val money = parent.findViewById<TextView>(R.id.money_text_view)
        primary.text = title
        money.text = amount
        val width = context.resources.displayMetrics.widthPixels
        parent.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        parent.layout(0, 0, width, parent.measuredHeight)
        return primary.parent as ViewGroup
    }

    private fun topSectionOf(layout: Int, title: String, amount: String, secondary: String): ViewGroup {
        val section = topSectionOf(layout, title, amount)
        val secondaryText = section.findViewById<TextView>(R.id.secondary_text_view)
        secondaryText.text = secondary
        val parent = section.rootView
        parent.measure(
                View.MeasureSpec.makeMeasureSpec(parent.width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        parent.layout(0, 0, parent.width, parent.measuredHeight)
        return section
    }

    private fun nameOf(layout: Int): String {
        return resources().getResourceEntryName(layout)
    }

    private fun pixels(dimen: Int): Int {
        return resources().getDimensionPixelSize(dimen)
    }

    private fun dipPixels(dip: Int): Int {
        val complex = (dip shl TypedValue.COMPLEX_MANTISSA_SHIFT) or
                (TypedValue.COMPLEX_RADIX_23p0 shl TypedValue.COMPLEX_RADIX_SHIFT) or
                TypedValue.COMPLEX_UNIT_DIP
        return TypedValue.complexToDimensionPixelSize(complex, resources().displayMetrics)
    }

    private fun resources(): Resources {
        return ApplicationProvider.getApplicationContext<Context>().resources
    }
}
