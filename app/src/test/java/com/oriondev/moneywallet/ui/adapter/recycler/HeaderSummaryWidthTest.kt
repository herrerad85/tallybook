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

import android.app.Activity
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView

import androidx.test.core.app.ActivityScenario

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.ui.activity.BackupListActivity

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/**
 * The month header's summary boxes have to stay inside the room their Flow was given.
 * ConstraintLayout measures a wrap content child against the whole row, and the Flow draws it at
 * whatever width came back, so without a container bounding them a wide box runs under the fold
 * arrow and the report arrow and ellipsizes only at the far edge of the row.
 *
 * Native graphics is what makes these assertions mean anything, since the legacy shadow gives
 * every character one unit of width whatever its glyph.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-xhdpi")
class HeaderSummaryWidthTest {

    companion object {

        private const val THREE_CURRENCIES =
                "\$ 1,234,567.89 - € 987,654.32 - £ 121,212.00"
    }

    @Test
    fun aSummaryBoxTooWideForTheRowStaysInsideTheFlowAndSaysItWasCut() {
        onHeaderRow({ row ->
            row.findViewById<TextView>(R.id.income_text_view).text = THREE_CURRENCIES
            row.findViewById<TextView>(R.id.expense_text_view).text = "\$ 1.00"
            row.findViewById<View>(R.id.transfer_summary_layout).visibility = View.GONE
        }, { row ->
            val incomeBox = row.findViewById<View>(R.id.income_summary_layout)
            val toggle = row.findViewById<View>(R.id.period_toggle_image_view)
            val amount = row.findViewById<TextView>(R.id.income_text_view)

            // checked against the fold arrow for the reason the three box case below gives
            val endsAt = (incomeBox.parent as View).left + incomeBox.right
            assertTrue("the box ends at " + endsAt + " and the fold arrow starts at "
                            + toggle.left + ", so the arrow is painted over it",
                    endsAt <= toggle.left)
            assertTrue("the box overflowed with nothing saying so",
                    amount.layout.getEllipsisCount(0) > 0)
        })
    }

    /**
     * The word is never cut, because the weight in a box sits on the figure alone and an
     * unweighted child keeps the width it asked for. Weighting the word instead took the room off
     * the word until it reached 0px, where the platform drops the view from the accessibility tree
     * and draws nothing, leaving the row as three numbers a reader cannot tell apart. Weighting
     * both split the shortfall and cut the word to one letter and an ellipsis. A system font of
     * 1.5 with a Total wallet in several currencies is the box that showed all three.
     */
    @Test
    @Config(qualifiers = "w360dp-xhdpi", fontScale = 1.5f)
    fun theWordIsNeverCutBecauseTheWeightSitsOnTheFigure() {
        onHeaderRow({ row ->
            row.findViewById<TextView>(R.id.income_text_view).text = THREE_CURRENCIES
            row.findViewById<TextView>(R.id.expense_text_view).text = THREE_CURRENCIES
            row.findViewById<TextView>(R.id.transfer_text_view).text = THREE_CURRENCIES
        }, { row ->
            val labels = intArrayOf(R.id.income_label_text_view, R.id.expense_label_text_view,
                    R.id.transfer_label_text_view)
            for (id in labels) {
                val label = row.findViewById<TextView>(id)
                val cut = label.layout.getEllipsisCount(0)
                assertTrue(row.resources.getResourceEntryName(id) + " is "
                                + label.width + "px wide with " + cut + " characters cut,"
                                + " so the word is not whole",
                        label.width > 0 && cut == 0)
            }
        })
    }

    /**
     * Three boxes at once, which is the configuration the row was rebuilt for and the one the
     * case above cannot reach, since it hides the third. The Transfers box appears on a Total
     * wallet holding wallets in more than one currency, because the two sides of a transfer
     * between them do not cancel, and that is the same wallet whose figures are each several
     * currencies joined into one string. So all three are wide together, the Flow gives each a
     * line of its own, and not one of them may reach the fold arrow.
     */
    @Test
    fun everyBoxEndsBeforeTheFoldArrowWhenTheTransfersOneIsShownToo() {
        onHeaderRow({ row ->
            row.findViewById<TextView>(R.id.income_text_view).text = THREE_CURRENCIES
            row.findViewById<TextView>(R.id.expense_text_view).text = THREE_CURRENCIES
            row.findViewById<TextView>(R.id.transfer_text_view).text = THREE_CURRENCIES
        }, { row ->
            // checked against the fold arrow and not against the Flow, because an unbounded
            // Flow grows with the box that overflowed it, so a box checked against the Flow can
            // never come out wider than it. The arrow is drawn after the boxes and paints over
            // them
            val toggle = row.findViewById<View>(R.id.period_toggle_image_view)
            val boxes = intArrayOf(R.id.income_summary_layout, R.id.expense_summary_layout,
                    R.id.transfer_summary_layout)
            for (id in boxes) {
                val box = row.findViewById<View>(id)
                val endsAt = (box.parent as View).left + box.right
                assertTrue(row.resources.getResourceEntryName(id) + " ends at " + endsAt
                                + " and the fold arrow starts at " + toggle.left
                                + ", so the arrow is painted over it",
                        endsAt <= toggle.left)
            }
        })
    }

    @Test
    fun theAmountAndTheContainerEndBeforeTheEdgeOfTheRowWhenTheFoldArrowAndTheReportIconAreGone() {
        onHeaderRow({ row ->
            row.findViewById<View>(R.id.report_image_view).visibility = View.GONE
            row.findViewById<View>(R.id.period_toggle_image_view).visibility = View.GONE
        }, { row ->
            val container = row.findViewById<View>(R.id.income_summary_layout).parent as View
            assertEquals(688, row.findViewById<View>(R.id.right_text_view).right)
            assertEquals(688, container.right)
        })
    }

    private fun onHeaderRow(fill: Check, check: Check) {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val row = inflate(activity)
                fill.run(row)
                val widthPx = activity.resources.displayMetrics.widthPixels
                row.measure(View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
                row.layout(0, 0, row.measuredWidth, row.measuredHeight)
                check.run(row)
            }
        }
    }

    private fun inflate(activity: Activity): View {
        return LayoutInflater.from(activity)
                .inflate(R.layout.adapter_transaction_header_item, null)
    }

    private fun interface Check {

        fun run(row: View)
    }
}
