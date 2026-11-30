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

import android.text.Layout
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Money
import com.oriondev.moneywallet.model.PeriodDetailSummaryData
import com.oriondev.moneywallet.model.PeriodMoney

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

import java.util.Arrays
import java.util.Calendar
import java.util.Collections
import java.util.Date

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/**
 * The summary screen's two bar series leave transfers out and the figure beside each period
 * counts them, so a period that only moved money between the user's own wallets draws both bars
 * at nothing over a net that moved. The Transfers line is what says why, and a period that moved
 * none must not grow one, because that is nearly every period and the row is one line.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-xhdpi")
class PeriodSummaryTransferRowTest {

    companion object {

        private const val USD = "USD"
    }

    @Test
    fun aPeriodThatMovedMoneyNamesItAndSaysWhichWay() {
        // earned, sent and received, so the net and the Transfers figure are different numbers
        // and each assertion below can only be met by the one it names
        val period = PeriodMoney(Date(0), Date(0))
        period.addIncome(USD, 100000)
        period.addTransfer(USD, 40000, false)
        period.addTransfer(USD, 10000, true)
        val row = bind(period)

        val transfer = row.findViewById<View>(R.id.transfer_text_view)
        assertEquals(View.VISIBLE, transfer.visibility)
        val text = (transfer as android.widget.TextView).text.toString()
        assertTrue("the Transfers line read " + text, text.startsWith("Transfers "))
        assertTrue("the Transfers line read " + text, text.contains("-300.00"))

        val name = row.findViewById<View>(R.id.name_text_view)
        val money = row.findViewById<View>(R.id.money_text_view)
        val net = (money as android.widget.TextView).text.toString()
        // the net counts a transfer in both directions, because a wallet that sent money holds
        // less of it afterwards and one that received it holds more
        assertTrue("the net read " + net, net.contains("700.00"))
        assertEquals("the name is not centered on the amount",
                money.top + money.bottom, name.top + name.bottom)
    }

    /**
     * The row was a fixed height before the Transfers line went in and is a wrap_content with
     * a minimum now, so a period with no transfers has to come out at exactly the height it had.
     */
    @Test
    fun aPeriodThatMovedNothingStaysOneLine() {
        val period = PeriodMoney(Date(0), Date(0))
        period.addExpense(USD, 40000)
        val row = bind(period)

        assertEquals(View.GONE, row.findViewById<View>(R.id.transfer_text_view).visibility)
        val oneLine = row.resources.getDimensionPixelSize(
                R.dimen.material_component_lists_one_line_with_avatar_height)
        assertEquals(oneLine, row.measuredHeight)

        // and it sits where a one line row sits. The amount shares a chain with the Transfers
        // line, so room kept for that line on one side only leaves the whole row hanging low
        // against every other list in the app, on the periods that are most of them.
        val money = row.findViewById<View>(R.id.money_text_view)
        val offCenter = (money.top + money.bottom) - row.measuredHeight
        assertTrue("the amount is " + offCenter + " off the row's center",
                Math.abs(offCenter) <= 1)
    }

    /**
     * A period that ended down prints its minus. With the plus and minus setting off, which is
     * the default, a tinted amount drops the sign and leaves the color to carry it, on a figure
     * the Transfers line below it signs unconditionally.
     */
    @Test
    fun aPeriodThatEndedDownPrintsItsMinus() {
        val period = PeriodMoney(Date(0), Date(0))
        period.addExpense(USD, 29236)
        val row = bind(period)

        val text = (row.findViewById<View>(
                R.id.money_text_view) as android.widget.TextView).text.toString()
        assertTrue("the net read " + text, text.contains("-292.36"))
    }

    /**
     * The name takes the room the amount leaves, so at the largest system font on a narrow
     * screen it wraps to more lines than the amount has. The Transfers line is right aligned
     * across the whole row, so a name allowed to overflow its own band is drawn straight
     * through it and both are unreadable.
     */
    @Test
    @Config(qualifiers = "de-rDE-w320dp-420dpi", fontScale = 2.0f)
    fun aWrappedNameIsNotDrawnOverTheTransfersLine() {
        val calendar = Calendar.getInstance()
        calendar.set(2026, Calendar.SEPTEMBER, 1, 0, 0, 0)
        val start = calendar.time
        calendar.add(Calendar.DAY_OF_MONTH, 29)
        val period = PeriodMoney(start, calendar.time)
        period.addIncome(USD, 100000)
        period.addTransfer(USD, 40000, false)
        period.addTransfer(USD, 10000, true)
        val row = bind(period)

        val name = row.findViewById<TextView>(R.id.name_text_view)
        val transfer = row.findViewById<TextView>(R.id.transfer_text_view)
        assertEquals(View.VISIBLE, transfer.visibility)
        val nameLayout: Layout = name.layout
        assertTrue("the name took one line, so this cannot see the defect",
                nameLayout.lineCount > 1)

        val nameLastBottom = name.top + name.paddingTop +
                nameLayout.getLineBottom(nameLayout.lineCount - 1)
        val transferTextTop = transfer.top + transfer.paddingTop +
                transfer.layout.getLineTop(0)
        assertTrue("the name's last line ends at " + nameLastBottom
                        + " and the Transfers line starts at " + transferTextTop,
                nameLastBottom <= transferTextTop)
    }

    @Test
    fun aPeriodWhoseTransfersCancelledStaysOneLine() {
        val period = PeriodMoney(Date(0), Date(0))
        period.addTransfer(USD, 40000, false)
        period.addTransfer(USD, 40000, true)
        val row = bind(period)

        assertEquals(View.GONE, row.findViewById<View>(R.id.transfer_text_view).visibility)
    }

    /**
     * A Total wallet over several currencies prints one currency per line, and the name is the
     * one that gives way when an amount is wide. Left to itself it resolves to nothing wide and
     * lays its date range out one character per line, which on a phone is a row taller than the
     * screen.
     */
    @Test
    fun aMultiCurrencyAmountDoesNotSqueezeThePeriodNameAway() {
        val calendar = Calendar.getInstance()
        calendar.set(2026, Calendar.SEPTEMBER, 1, 0, 0, 0)
        val start = calendar.time
        calendar.add(Calendar.DAY_OF_MONTH, 29)
        val period = PeriodMoney(start, calendar.time)
        period.addIncome(USD, 123456789)
        period.addIncome("EUR", 123456789)
        period.addIncome("GBP", 123456789)
        val row = bind(period)

        val name = row.findViewById<TextView>(R.id.name_text_view)
        val floor = (80 * row.resources.displayMetrics.density).toInt()
        assertTrue("the period name is " + name.measuredWidth + "px wide",
                name.measuredWidth >= floor)

        // three lines of name is the worst this fixture reaches, and the row was 873px here
        // before the amount was made to give way
        val oneLine = row.resources.getDimensionPixelSize(
                R.dimen.material_component_lists_one_line_with_avatar_height)
        assertTrue("the row is " + row.measuredHeight + "px tall",
                row.measuredHeight <= 3 * oneLine)

        val money = row.findViewById<TextView>(R.id.money_text_view)
        assertTrue("the amount ends at " + money.right + " on a row "
                        + row.measuredWidth + " wide",
                money.right <= row.measuredWidth)
        val layout: Layout = money.layout
        assertEquals("the amount took " + layout.lineCount + " lines for three currencies",
                3, layout.lineCount)
        assertEquals("the amount was cut", 0, layout.getEllipsisCount(2))
        // the name is as tall as the amount, so the Transfers line hung off it clears all three
        assertEquals(money.height, name.height)
    }

    /**
     * The Transfers line spans the whole row and is aligned to the far side, so it only reaches
     * the near one when it is long enough to be cut, which a large amount at the largest system
     * font makes it. It then starts inside the margin every other line on the row starts at.
     * Right to left is the worse half and it is not only the long lines, the end margin is the
     * only one that survives the direction swap, so the line runs to the screen edge on every
     * period.
     */
    @Test
    @Config(qualifiers = "w320dp-420dpi", fontScale = 2.0f)
    fun theTransfersLineStartsWhereThePeriodNameStarts() {
        val calendar = Calendar.getInstance()
        calendar.set(2026, Calendar.SEPTEMBER, 1, 0, 0, 0)
        val start = calendar.time
        calendar.add(Calendar.DAY_OF_MONTH, 29)
        val period = PeriodMoney(start, calendar.time)
        period.addTransfer(USD, 123456789012L, false)
        val row = bind(period)

        val name = row.findViewById<TextView>(R.id.name_text_view)
        val transfer = row.findViewById<TextView>(R.id.transfer_text_view)
        assertTrue("the fixture left the line short enough to fit, so this cannot see the defect",
                transfer.layout.getEllipsisCount(0) > 0)
        val textStart = transfer.left + transfer.layout.getLineLeft(0).toInt()
        assertTrue("the Transfers line starts at " + textStart + " and the period name at "
                + name.left, textStart >= name.left)

        // the same margin on the other side once the direction swaps, where the line reaches the
        // edge whatever its length, so the view's own edge is what there is to assert
        row.layoutDirection = View.LAYOUT_DIRECTION_RTL
        measure(row)
        assertEquals("the Transfers line ends at " + transfer.right
                + " and the period name at " + name.right,
                name.right, transfer.right)
    }

    /**
     * The adapter binds the next period into a row it drew another one in, so a one currency
     * period after a stacked one has to get its single line back.
     */
    @Test
    fun aOneCurrencyPeriodAfterAStackedOneIsOneLineAgain() {
        val single = PeriodMoney(Date(0), Date(0))
        single.addIncome(USD, 12345)
        val fresh = bind(single).measuredHeight

        val stacked = PeriodMoney(Date(0), Date(0))
        stacked.addIncome(USD, 100000)
        stacked.addIncome("EUR", 100000)
        stacked.addIncome("GBP", 100000)
        stacked.addTransfer(USD, 40000, false)
        stacked.addTransfer("EUR", 40000, false)
        val adapter = adapter(stacked, single)
        val holder = adapter.onCreateViewHolder(parent(), 0)
        adapter.onBindViewHolder(holder, 0)
        assertTrue("the stacked period was not taller, so this cannot see the defect",
                measure(holder.itemView).measuredHeight > fresh)
        val transfers: Layout = holder.itemView.findViewById<TextView>(
                R.id.transfer_text_view).layout
        assertEquals("the Transfers line took " + transfers.lineCount
                + " lines for two currencies", 2, transfers.lineCount)
        assertEquals("the Transfers line was cut", 0, transfers.getEllipsisCount(1))
        adapter.onBindViewHolder(holder, 1)

        assertEquals(fresh, measure(holder.itemView).measuredHeight)
    }

    private fun bind(period: PeriodMoney): View {
        val adapter = adapter(period)
        val holder = adapter.onCreateViewHolder(parent(), 0)
        adapter.onBindViewHolder(holder, 0)
        return measure(holder.itemView)
    }

    private fun adapter(vararg periods: PeriodMoney): PeriodDetailSummaryAdapter {
        val list: MutableList<PeriodMoney> = Arrays.asList(*periods)
        val data = PeriodDetailSummaryData(
                Money(), Collections.emptyList<com.github.mikephil.charting.data.BarData>(),
                Collections.emptyList<com.oriondev.moneywallet.model.CurrencyUnit>(), list)
        val adapter = PeriodDetailSummaryAdapter(null)
        adapter.setData(data)
        return adapter
    }

    private fun parent(): FrameLayout {
        return FrameLayout(ContextThemeWrapper(
                ApplicationProvider.getApplicationContext(), R.style.MoneyWalletAppTheme))
    }

    private fun measure(row: View): View {
        val widthPx = row.resources.displayMetrics.widthPixels
        row.measure(View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        row.layout(0, 0, row.measuredWidth, row.measuredHeight)
        return row
    }
}
