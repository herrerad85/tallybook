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

package com.oriondev.moneywallet.ui.fragment.primary

import android.database.MatrixCursor
import android.view.ContextThemeWrapper
import android.view.View
import android.view.ViewGroup
import android.widget.Button

import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.wrapper.DebtHeaderCursor
import com.oriondev.moneywallet.ui.activity.BackupListActivity
import com.oriondev.moneywallet.ui.adapter.recycler.DebtCursorAdapter

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DebtCardButtonBarWrapTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
        private const val TAG_FRAGMENT = "DebtCardButtonBarWrapTest::Fragment"

        private val COLUMNS = arrayOf(
                Contract.Debt.ID,
                Contract.Debt.TYPE,
                Contract.Debt.ICON,
                Contract.Debt.DESCRIPTION,
                Contract.Debt.MONEY,
                Contract.Debt.PROGRESS,
                Contract.Debt.INTEREST,
                Contract.Debt.WALLET_CURRENCY,
                Contract.Debt.EXPIRATION_DATE,
                Contract.Debt.ARCHIVED,
                Contract.Debt.PLACE_ID,
                Contract.Debt.PLACE_NAME,
                DebtHeaderCursor.COLUMN_IS_SETTLED
        )
    }

    @Before
    fun setUp() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
    }

    @Test
    @Config(qualifiers = "en-w360dp-xhdpi", fontScale = 1.3f)
    fun everyLabelIsWholeInEnglishAtLargeTextOnASmallScreen() {
        assertEveryLabelWhole(Contract.DebtType.DEBT)
        assertEveryLabelWhole(Contract.DebtType.CREDIT)
    }

    @Test
    @Config(qualifiers = "de-w411dp-xxhdpi", fontScale = 2.0f)
    fun everyLabelIsWholeInGermanAtTheLargestText() {
        assertEveryLabelWhole(Contract.DebtType.DEBT)
        assertEveryLabelWhole(Contract.DebtType.CREDIT)
    }

    @Test
    @Config(qualifiers = "ru-w411dp-xxhdpi", fontScale = 2.0f)
    fun everyLabelIsWholeInRussianAtTheLargestText() {
        assertEveryLabelWhole(Contract.DebtType.DEBT)
        assertEveryLabelWhole(Contract.DebtType.CREDIT)
    }

    @Test
    @Config(qualifiers = "fa-w360dp-xhdpi", fontScale = 2.0f)
    fun everyLabelIsWholeRightToLeftAtTheLargestText() {
        assertEveryLabelWhole(Contract.DebtType.DEBT)
        assertEveryLabelWhole(Contract.DebtType.CREDIT)
    }

    @Test
    @Config(qualifiers = "en-w360dp-xhdpi")
    fun buttonsThatFitStayOnOneRowAsHighAsBefore() {
        assertOneRowAgainstTheEnd()
    }

    @Test
    @Config(qualifiers = "fa-w360dp-xhdpi")
    fun buttonsThatFitStayOnOneRowRightToLeft() {
        assertOneRowAgainstTheEnd()
    }

    private fun assertOneRowAgainstTheEnd() {
        for (debtType in Contract.DebtType.values()) {
            onBar(debtType) { bar ->
                val rtl = bar.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
                val buttons = visibleButtons(bar)
                assertEquals("$debtType visible buttons", 3, buttons.size)
                assertEquals("$debtType bar height", bar.resources.getDimensionPixelSize(
                        R.dimen.material_component_lists_card_action_button_height), bar.height)
                for (button in buttons) {
                    assertEquals("$debtType ${button.text} top",
                            bar.paddingTop, button.top)
                    assertEquals("$debtType ${button.text} bottom",
                            bar.height - bar.paddingBottom, button.bottom)
                }
                val gap = bar.resources.getDimensionPixelSize(
                        R.dimen.material_component_lists_card_action_button_padding)
                for (i in 1 until buttons.size) {
                    val before = buttons[i - 1]
                    val after = buttons[i]
                    assertEquals("$debtType gap before ${after.text}",
                            if (rtl) before.left - gap else before.right + gap,
                            if (rtl) after.right else after.left)
                }
                val last = buttons[buttons.size - 1]
                assertEquals("$debtType last button against the end",
                        if (rtl) bar.paddingLeft else bar.width - bar.paddingRight,
                        if (rtl) last.left else last.right)
            }
        }
    }

    private fun assertEveryLabelWhole(debtType: Contract.DebtType) {
        onBar(debtType) { bar ->
            val buttons = visibleButtons(bar)
            assertEquals("$debtType visible buttons", 3, buttons.size)
            for (button in buttons) {
                val name = "$debtType ${button.text}"
                val layout = button.layout
                assertEquals(name + " lines", 1, layout.lineCount)
                assertEquals(name + " ellipsis", 0, layout.getEllipsisCount(0))
                val textWidth = button.width - button.compoundPaddingLeft -
                        button.compoundPaddingRight
                assertTrue(name + " text of " + layout.getLineWidth(0) + " fits in " + textWidth,
                        layout.getLineWidth(0) <= textWidth)
                val textHeight = button.height - button.extendedPaddingTop -
                        button.extendedPaddingBottom
                assertTrue(name + " text of height " + layout.height + " fits in " + textHeight,
                        layout.height <= textHeight)
                assertTrue(name + " starts at " + button.left + " inside the bar",
                        button.left >= bar.paddingLeft)
                assertTrue(name + " ends at " + button.right + " inside the bar of " +
                        bar.width, button.right <= bar.width - bar.paddingRight)
                assertTrue(name + " top at " + button.top + " inside the bar",
                        button.top >= bar.paddingTop)
                assertTrue(name + " bottom at " + button.bottom + " inside the bar of " +
                        bar.height, button.bottom <= bar.height - bar.paddingBottom)
            }
            for (i in 0 until buttons.size) {
                for (j in i + 1 until buttons.size) {
                    val a = buttons[i]
                    val b = buttons[j]
                    assertTrue("$debtType ${a.text} overlaps ${b.text}",
                            a.right <= b.left || b.right <= a.left ||
                                    a.bottom <= b.top || b.bottom <= a.top)
                }
            }
        }
    }

    private fun onBar(debtType: Contract.DebtType, check: BarCheck) {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = DebtListFragment.newInstance(debtType)
                activity.supportFragmentManager
                        .beginTransaction()
                        .add(android.R.id.content, fragment, TAG_FRAGMENT)
                        .commitNow()
                val adapter = DebtCursorAdapter(fragment)
                val cursor = MatrixCursor(COLUMNS)
                val progress = if (debtType == Contract.DebtType.DEBT) -2500L else 2500L
                cursor.addRow(arrayOf<Any?>(
                        42L, debtType.value, ICON, "Rent", 10000L, progress, null, "EUR",
                        null, 0, null, null, 0
                ))
                adapter.changeCursor(DebtHeaderCursor(cursor, debtType))
                val recyclerView = RecyclerView(ContextThemeWrapper(
                        activity, R.style.MoneyWalletAppTheme))
                recyclerView.layoutManager = LinearLayoutManager(recyclerView.context)
                recyclerView.adapter = adapter
                recyclerView.layoutDirection =
                        activity.resources.configuration.layoutDirection
                val width = activity.resources.displayMetrics.widthPixels
                recyclerView.measure(
                        View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(width * 4, View.MeasureSpec.EXACTLY))
                recyclerView.layout(0, 0, width, width * 4)
                val card = recyclerView.layoutManager!!.findViewByPosition(1)
                assertTrue("nothing was laid out where the card belongs", card != null)
                check.run(card!!.findViewById(R.id.button_bar_layout))
            }
        }
    }

    private fun interface BarCheck {

        fun run(bar: ViewGroup)
    }

    private fun visibleButtons(bar: ViewGroup): List<Button> {
        val buttons: MutableList<Button> = ArrayList()
        for (i in 0 until bar.childCount) {
            val child = bar.getChildAt(i)
            if (child is Button && child.visibility == View.VISIBLE) {
                buttons.add(child)
            }
        }
        return buttons
    }
}
