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

import android.database.MatrixCursor
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView

import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Group
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.wrapper.TransactionHeaderCursor

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/**
 * A Total wallet over several currencies used to join them into one string per figure, and three
 * of those do not fit a header at any width. Each currency now takes a line of its own, each box
 * a line of its own, and the fold arrow moves up to the date it folds. A header whose figures
 * hold one currency each is drawn as it was.
 *
 * Native graphics is what makes these assertions mean anything, since the legacy shadow gives
 * every character one unit of width whatever its glyph.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-xhdpi")
class HeaderStackedCurrenciesTest {

    companion object {

        private val COLUMNS = arrayOf(
                Contract.Transaction.ID,
                Contract.Transaction.DATE,
                Contract.Transaction.DIRECTION,
                Contract.Transaction.MONEY,
                Contract.Transaction.WALLET_CURRENCY,
                Contract.Transaction.CONFIRMED,
                Contract.Transaction.COUNT_IN_TOTAL,
                Contract.Transaction.CATEGORY_NAME,
                Contract.Transaction.CATEGORY_ICON,
                Contract.Transaction.CATEGORY_TAG,
                Contract.Transaction.DESCRIPTION
        )
    }

    @Test
    fun everyCurrencyIsShownWholeOnALineOfItsOwn() {
        // small amounts, so two boxes would fit on one line if they were allowed to share it
        val row = bindHeader(
                row(1L, Contract.Direction.INCOME, 10000L, "USD", null),
                row(2L, Contract.Direction.INCOME, 2000L, "EUR", null),
                row(3L, Contract.Direction.INCOME, 3000L, "GBP", null),
                row(4L, Contract.Direction.EXPENSE, 1000L, "USD", null),
                row(5L, Contract.Direction.EXPENSE, 500L, "EUR", null),
                row(6L, Contract.Direction.EXPENSE, 700L, "GBP", null),
                row(7L, Contract.Direction.EXPENSE, 500L, "USD", Contract.CategoryTag.TRANSFER),
                row(8L, Contract.Direction.INCOME, 400L, "EUR", Contract.CategoryTag.TRANSFER))

        val figures = intArrayOf(R.id.right_text_view, R.id.income_text_view,
                R.id.expense_text_view, R.id.transfer_text_view)
        val currencies = intArrayOf(3, 3, 3, 2)
        for (i in 0 until figures.size) {
            val figure = row.findViewById<TextView>(figures[i])
            val name = row.resources.getResourceEntryName(figures[i])
            assertEquals(name + " read " + figure.text,
                    currencies[i], figure.layout.lineCount)
            assertEquals(name + " was cut", 0,
                    figure.layout.getEllipsisCount(currencies[i] - 1))
        }

        // each box on a line of its own, in order
        val income = row.findViewById<View>(R.id.income_summary_layout)
        val expense = row.findViewById<View>(R.id.expense_summary_layout)
        val transfer = row.findViewById<View>(R.id.transfer_summary_layout)
        assertTrue(income.bottom <= expense.top)
        assertTrue(expense.bottom <= transfer.top)

        // the total is not drawn over the summary under it
        val total = row.findViewById<TextView>(R.id.right_text_view)
        val summary = income.parent as View
        assertTrue("the total ends at " + total.bottom + " and the summary starts at "
                + summary.top, total.bottom <= summary.top)

        // the fold arrow sits beside the date, not halfway down a row several lines tall
        val toggle = row.findViewById<View>(R.id.period_toggle_image_view)
        val date = row.findViewById<View>(R.id.left_text_view)
        assertTrue("the arrow spans " + toggle.top + " to " + toggle.bottom
                        + " and the date " + date.top + " to " + date.bottom,
                toggle.top <= date.top && toggle.bottom >= date.bottom)
    }

    /**
     * The same adapter binds the next period into the row it drew this one in, so a one
     * currency header after a stacked one has to get the whole arrangement back.
     */
    @Test
    fun aOneCurrencyHeaderIsDrawnAsItWas() {
        val adapter = adapter(
                row(1L, Contract.Direction.INCOME, 10000L, "USD", null),
                row(2L, Contract.Direction.EXPENSE, 2000L, "USD", null))
        val fresh = measure(bind(adapter, null).itemView)
        val freshTop = tops(fresh)

        val reused = bind(adapter(
                row(1L, Contract.Direction.INCOME, 123456789L, "USD", null),
                row(2L, Contract.Direction.EXPENSE, 98765432L, "EUR", null)), null)
        val row = measure(bind(adapter, reused).itemView)

        assertEquals(fresh.measuredHeight, row.measuredHeight)
        val rowTop = tops(row)
        for (i in 0 until rowTop.size) {
            assertEquals(freshTop[i], rowTop[i])
        }
        assertEquals(1, row.findViewById<TextView>(R.id.right_text_view).maxLines)
    }

    /**
     * A figure is capped at one line per currency, so one too wide for its box is cut, and it
     * has to end in an ellipsis. Cut without one it reads as a whole number and a currency it
     * still holds is simply not there.
     */
    @Test
    @Config(qualifiers = "w320dp-xhdpi", fontScale = 2.0f)
    fun aCappedFigureTooWideForItsLinesEndsInAnEllipsis() {
        val row = bindHeader(
                row(1L, Contract.Direction.INCOME, 12345678901L, "USD", null),
                row(2L, Contract.Direction.INCOME, 2345678901L, "EUR", null),
                row(3L, Contract.Direction.INCOME, 345678901L, "GBP", null),
                row(4L, Contract.Direction.EXPENSE, 12345678901L, "USD", null),
                row(5L, Contract.Direction.EXPENSE, 2345678901L, "EUR", null),
                row(6L, Contract.Direction.EXPENSE, 345678901L, "GBP", null))

        for (id in intArrayOf(R.id.income_text_view, R.id.expense_text_view)) {
            val figure = row.findViewById<TextView>(id)
            val name = row.resources.getResourceEntryName(id)
            assertEquals(name + " was laid out past its cap", 3, figure.layout.lineCount)
            assertTrue(name + " drew no ellipsis", figure.layout.getEllipsisCount(2) > 0)
        }
    }

    /**
     * The list of transactions opens a period's report from its header, and that arrow has to
     * stay beside the fold arrow when the row is several lines tall, not halfway down it.
     */
    @Test
    fun theReportArrowStaysBesideTheFoldArrow() {
        val row = measure(bind(adapter(true,
                row(1L, Contract.Direction.INCOME, 10000L, "USD", null),
                row(2L, Contract.Direction.INCOME, 2000L, "EUR", null),
                row(3L, Contract.Direction.INCOME, 3000L, "GBP", null)), null).itemView)

        val toggle = row.findViewById<View>(R.id.period_toggle_image_view)
        val report = row.findViewById<View>(R.id.report_image_view)
        assertEquals(View.VISIBLE, report.visibility)
        val toggleCenter = toggle.top + toggle.bottom
        assertTrue("the fold arrow was not lifted, so this cannot see the defect",
                row.measuredHeight - toggleCenter > 2)
        val offset = (report.top + report.bottom) - toggleCenter
        assertTrue("the report arrow is " + offset / 2 + "px off the fold arrow",
                Math.abs(offset) <= 2)
    }

    private fun tops(row: View): IntArray {
        val ids = intArrayOf(R.id.period_toggle_image_view, R.id.income_summary_layout,
                R.id.expense_summary_layout, R.id.right_text_view)
        val tops = IntArray(ids.size)
        for (i in 0 until ids.size) {
            val view = row.findViewById<View>(ids[i])
            tops[i] = view.top + (view.parent as View).top
        }
        return tops
    }

    private fun row(id: Long, direction: Int, money: Long, currency: String, tag: String?): Array<Any?> {
        return arrayOf(
                id, "2019-03-15 10:00:00", direction, money, currency,
                1, 1, "Category", null, tag, "Description"
        )
    }

    private fun bindHeader(vararg rows: Array<Any?>): View {
        return measure(bind(adapter(*rows), null).itemView)
    }

    private fun adapter(vararg rows: Array<Any?>): TransactionCursorAdapter {
        return adapter(false, *rows)
    }

    private fun adapter(opensReport: Boolean, vararg rows: Array<Any?>): TransactionCursorAdapter {
        val bare = MatrixCursor(COLUMNS)
        for (row in rows) {
            bare.addRow(row)
        }
        val adapter = TransactionCursorAdapter(null, opensReport)
        adapter.changeCursor(TransactionHeaderCursor(bare, Group.DAILY, null, null))
        return adapter
    }

    private fun bind(adapter: TransactionCursorAdapter,
                     holder: RecyclerView.ViewHolder?): RecyclerView.ViewHolder {
        var holder = holder
        if (holder == null) {
            // the application context carries the platform theme, and the row's ripple is an
            // AppCompat attribute that only the app theme resolves
            val parent = FrameLayout(ContextThemeWrapper(
                    ApplicationProvider.getApplicationContext(), R.style.MoneyWalletAppTheme))
            holder = adapter.onCreateViewHolder(parent, TransactionHeaderCursor.TYPE_HEADER)
        }
        adapter.onBindViewHolder(holder, 0)
        return holder
    }

    private fun measure(row: View): View {
        val widthPx = row.resources.displayMetrics.widthPixels
        row.measure(View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        row.layout(0, 0, row.measuredWidth, row.measuredHeight)
        return row
    }
}
