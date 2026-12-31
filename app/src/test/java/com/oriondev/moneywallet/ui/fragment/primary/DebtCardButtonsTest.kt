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
import android.widget.TextView

import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.wrapper.DebtHeaderCursor
import com.oriondev.moneywallet.ui.activity.BackupListActivity
import com.oriondev.moneywallet.ui.activity.NewEditTransactionActivity
import com.oriondev.moneywallet.ui.adapter.recycler.DebtCursorAdapter
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.MoneyFormatter

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.robolectric.Shadows.shadowOf

/**
 * The debt card's own half of settling in full, which is the choice of which of its five buttons
 * a row shows and what the button a user taps sends to the editor. The amount the editor then
 * opens on is decided and pinned elsewhere, and nothing but the card decides these two things.
 *
 * A row is built here the way the list builds one, so a visibility rule that offered settling in
 * full on a debt already paid off, or a button wired to the wrong action constant, fails here.
 * Every visibility case reads all five buttons, so a rule that turned one on for the wrong kind
 * of row cannot pass by going unread.
 */
@RunWith(RobolectricTestRunner::class)
class DebtCardButtonsTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
        private const val TAG_FRAGMENT = "DebtCardButtonsTest::Fragment"

        private const val DEBT_ID = 42L
        private const val SECOND_DEBT_ID = 43L
        private const val THIRD_DEBT_ID = 44L

        /** The projection DebtListFragment loads, in its order, ending on the group expression. */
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
                DebtHeaderCursor.COLUMN_GROUP
        )
    }

    @Before
    fun setUp() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
    }

    // ---- visibility -------------------------------------------------------------------------

    @Test
    fun aDebtStillBeingPaidOffOffersPayAndPayInFull() {
        onCard(Contract.DebtType.DEBT, 10000L, -2500L, false, 1) { activity, card ->
            // a debt's payments sum negative and the card reads them as an amount paid
            assertButtons(card, View.VISIBLE, View.VISIBLE, View.VISIBLE, View.GONE, View.GONE)
        }
    }

    @Test
    fun aDebtPaidOffKeepsPayAndDropsPayInFull() {
        onCard(Contract.DebtType.DEBT, 10000L, -10000L, true, 1) { activity, card ->
            assertButtons(card, View.VISIBLE, View.VISIBLE, View.GONE, View.GONE, View.GONE)
        }
    }

    @Test
    fun aDebtPaidPastItsTargetDropsPayInFull() {
        onCard(Contract.DebtType.DEBT, 10000L, -12000L, true, 1) { activity, card ->
            assertButtons(card, View.VISIBLE, View.VISIBLE, View.GONE, View.GONE, View.GONE)
        }
    }

    @Test
    fun aCreditStillBeingRepaidOffersReceiveAndReceiveInFull() {
        onCard(Contract.DebtType.CREDIT, 10000L, 2500L, false, 1) { activity, card ->
            assertButtons(card, View.VISIBLE, View.GONE, View.GONE, View.VISIBLE, View.VISIBLE)
        }
    }

    @Test
    fun aCreditRepaidKeepsReceiveAndDropsReceiveInFull() {
        onCard(Contract.DebtType.CREDIT, 10000L, 10000L, true, 1) { activity, card ->
            assertButtons(card, View.VISIBLE, View.GONE, View.GONE, View.VISIBLE, View.GONE)
        }
    }

    @Test
    fun aDebtWithNoPaymentYetOffersPayAndPayInFull() {
        // the provider sums payments through a LEFT JOIN, so a debt nobody has paid against
        // reaches the card with no progress at all
        onCard(Contract.DebtType.DEBT, 10000L, null, false, 1) { activity, card ->
            assertButtons(card, View.VISIBLE, View.VISIBLE, View.VISIBLE, View.GONE, View.GONE)
        }
    }

    @Test
    fun anArchivedDebtHidesTheButtonBar() {
        onCard(Contract.DebtType.DEBT, 10000L, -10000L, -500L, true, true, 1) { activity, card ->
            assertEquals(View.GONE, card.findViewById<View>(R.id.button_bar_layout).visibility)
        }
    }

    @Test
    fun aDebtWithInterestShowsTheInterestPaid() {
        onCard(Contract.DebtType.DEBT, 10000L, -2500L, -420L, false, false, 1) { activity, card ->
            assertInterestLine(card, R.string.relative_string_debt_interest_paid, 420L)
        }
    }

    @Test
    fun aCreditWithInterestShowsTheInterestReceived() {
        onCard(Contract.DebtType.CREDIT, 10000L, 2500L, 250L, false, false, 1) { activity, card ->
            assertInterestLine(card, R.string.relative_string_credit_interest_received, 250L)
        }
    }

    @Test
    fun aDebtPaidOffStillShowsItsInterest() {
        onCard(Contract.DebtType.DEBT, 10000L, -10000L, -420L, false, true, 1) { activity, card ->
            assertInterestLine(card, R.string.relative_string_debt_interest_paid, 420L)
        }
    }

    @Test
    fun aDebtWithNoInterestHidesTheLine() {
        onCard(Contract.DebtType.DEBT, 10000L, -2500L, null, false, false, 1) { activity, card ->
            assertEquals(View.GONE, card.findViewById<View>(R.id.interest_text_view).visibility)
        }
    }

    @Test
    fun interestThatNetsToZeroHidesTheLine() {
        onCard(Contract.DebtType.CREDIT, 10000L, 2500L, 0L, false, false, 1) { activity, card ->
            assertEquals(View.GONE, card.findViewById<View>(R.id.interest_text_view).visibility)
        }
    }

    @Test
    fun aDebtStillBeingPaidOffSaysWhatIsLeftToSettle() {
        onCard(Contract.DebtType.DEBT, 10000L, -2500L, false, 1) { activity, card ->
            assertProgressLine(card, R.string.relative_string_money_to_settle_debt, 7500L)
        }
    }

    @Test
    fun aCreditStillBeingRepaidSaysWhatIsLeftToReceive() {
        onCard(Contract.DebtType.CREDIT, 10000L, 2500L, false, 1) { activity, card ->
            assertProgressLine(card, R.string.relative_string_money_to_collect_credit, 7500L)
        }
    }

    @Test
    fun aDebtPaidOffSaysTheDebtIsCompleted() {
        onCard(Contract.DebtType.DEBT, 10000L, -10000L, true, 1) { activity, card ->
            assertEquals(card.context.getString(R.string.relative_string_debt_completed),
                    progressLine(card))
        }
    }

    @Test
    fun aCreditRepaidSaysTheCreditIsCompleted() {
        onCard(Contract.DebtType.CREDIT, 10000L, 10000L, true, 1) { activity, card ->
            assertEquals(card.context.getString(R.string.relative_string_credit_completed),
                    progressLine(card))
        }
    }

    @Test
    fun aCreditRepaidPastItsTotalSaysTheCreditIsCompleted() {
        onCard(Contract.DebtType.CREDIT, 10000L, 12000L, true, 1) { activity, card ->
            assertEquals(card.context.getString(R.string.relative_string_credit_completed),
                    progressLine(card))
        }
    }

    // ---- what each button sends the editor --------------------------------------------------

    @Test
    fun addInterestOnADebtAsksForInterestPaid() {
        onCard(Contract.DebtType.DEBT, 10000L, -2500L, false, 2) { activity, card ->
            card.findViewById<View>(R.id.add_interest_button).performClick()
            assertEditorOpened(activity, NewEditTransactionActivity.DEBT_ADD_INTEREST_PAID)
        }
    }

    @Test
    fun addInterestOnACreditAsksForInterestReceived() {
        onCard(Contract.DebtType.CREDIT, 10000L, 2500L, false, 2) { activity, card ->
            card.findViewById<View>(R.id.add_interest_button).performClick()
            assertEditorOpened(activity, NewEditTransactionActivity.DEBT_ADD_INTEREST_RECEIVED)
        }
    }

    @Test
    fun payInFullOnADebtAsksTheEditorToSettleInFull() {
        onCard(Contract.DebtType.DEBT, 10000L, -2500L, false, 2) { activity, card ->
            card.findViewById<View>(R.id.pay_in_full_button).performClick()
            assertEditorOpened(activity, NewEditTransactionActivity.DEBT_PAY_IN_FULL)
        }
    }

    @Test
    fun receiveInFullOnACreditAsksTheEditorToSettleInFull() {
        onCard(Contract.DebtType.CREDIT, 10000L, 2500L, false, 2) { activity, card ->
            card.findViewById<View>(R.id.receive_in_full_button).performClick()
            assertEditorOpened(activity, NewEditTransactionActivity.DEBT_RECEIVE_IN_FULL)
        }
    }

    @Test
    fun payOnADebtStillAsksForAPlainPayment() {
        onCard(Contract.DebtType.DEBT, 10000L, -2500L, false, 2) { activity, card ->
            card.findViewById<View>(R.id.pay_button).performClick()
            assertEditorOpened(activity, NewEditTransactionActivity.DEBT_PAY)
        }
    }

    @Test
    fun receiveOnACreditStillAsksForAPlainRepayment() {
        onCard(Contract.DebtType.CREDIT, 10000L, 2500L, false, 2) { activity, card ->
            card.findViewById<View>(R.id.receive_button).performClick()
            assertEditorOpened(activity, NewEditTransactionActivity.DEBT_RECEIVE)
        }
    }

    // ---- the card under a real listener -----------------------------------------------------

    /**
     * Lays out three rows of the given kind and hands the card at that position to the check. The
     * listener is a real DebtListFragment attached to an activity, since the click handlers build
     * their intent from the activity they are hosted by. Position 0 holds the group header,
     * then positions 1, 2 and 3 the cards for DEBT_ID, SECOND_DEBT_ID and THIRD_DEBT_ID, for
     * settled rows as much as for ones that still need attention.
     */
    private fun onCard(debtType: Contract.DebtType, money: Long, progress: Long?, settled: Boolean,
                       position: Int, check: CardCheck) {
        onCard(debtType, money, progress, null, false, settled, position, check)
    }

    private fun onCard(debtType: Contract.DebtType, money: Long, progress: Long?, interest: Long?,
                       archived: Boolean, settled: Boolean, position: Int, check: CardCheck) {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = DebtListFragment.newInstance(debtType)
                activity.supportFragmentManager
                        .beginTransaction()
                        .add(android.R.id.content, fragment, TAG_FRAGMENT)
                        .commitNow()
                val adapter = DebtCursorAdapter(fragment)
                adapter.changeCursor(DebtHeaderCursor(
                        threeRows(debtType, money, progress, interest, archived, settled), debtType))
                check.run(activity, cardOf(adapter, position))
            }
        }
    }

    private fun interface CardCheck {

        fun run(activity: BackupListActivity, card: View)
    }

    /**
     * Three rows alike but for their id, grouping under a single header. The intent cases tap the
     * middle one, so a holder that read the first row, the last row, or the row the layout pass
     * bound last instead of the row that was tapped carries a different id and fails.
     */
    private fun threeRows(debtType: Contract.DebtType, money: Long, progress: Long?,
                          interest: Long?, archived: Boolean, settled: Boolean): MatrixCursor {
        val cursor = MatrixCursor(COLUMNS)
        for (id in longArrayOf(DEBT_ID, SECOND_DEBT_ID, THIRD_DEBT_ID)) {
            cursor.addRow(arrayOf<Any?>(
                    id, debtType.value, ICON, "Rent", money, progress, interest, "EUR", null,
                    if (archived) 1 else 0, null, null,
                    if (archived) DebtHeaderCursor.HEADER_ARCHIVED
                    else if (settled) DebtHeaderCursor.HEADER_PAID_OFF
                    else DebtHeaderCursor.HEADER_CURRENT
            ))
        }
        return cursor
    }

    private fun cardOf(adapter: DebtCursorAdapter, position: Int): View {
        val recyclerView = RecyclerView(ContextThemeWrapper(
                ApplicationProvider.getApplicationContext(), R.style.MoneyWalletAppTheme))
        recyclerView.layoutManager = LinearLayoutManager(recyclerView.context)
        recyclerView.adapter = adapter
        recyclerView.measure(
                View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY))
        recyclerView.layout(0, 0, 1080, 2400)
        val card = recyclerView.layoutManager!!.findViewByPosition(position)
        assertNotNull("nothing was laid out where the card belongs", card)
        return card!!
    }

    private fun assertButtons(card: View, addInterest: Int, pay: Int, payInFull: Int,
                              receive: Int, receiveInFull: Int) {
        assertEquals("add_interest_button", addInterest,
                card.findViewById<View>(R.id.add_interest_button).visibility)
        assertEquals("pay_button", pay, card.findViewById<View>(R.id.pay_button).visibility)
        assertEquals("pay_in_full_button", payInFull,
                card.findViewById<View>(R.id.pay_in_full_button).visibility)
        assertEquals("receive_button", receive,
                card.findViewById<View>(R.id.receive_button).visibility)
        assertEquals("receive_in_full_button", receiveInFull,
                card.findViewById<View>(R.id.receive_in_full_button).visibility)
    }

    private fun assertInterestLine(card: View, format: Int, interest: Long) {
        val line = card.findViewById<TextView>(R.id.interest_text_view)
        assertEquals(View.VISIBLE, line.visibility)
        val money = MoneyFormatter.getInstance().getNotTintedString(
                CurrencyManager.getCurrency("EUR"), interest)
        assertEquals(card.context.getString(format, money), line.text.toString())
    }

    private fun progressLine(card: View): String {
        val line = card.findViewById<TextView>(R.id.money_progress_text_view)
        return line.text.toString()
    }

    private fun assertProgressLine(card: View, format: Int, remaining: Long) {
        val money = MoneyFormatter.getInstance().getNotTintedString(
                CurrencyManager.getCurrency("EUR"), remaining)
        assertEquals(card.context.getString(format, money), progressLine(card))
    }

    private fun assertEditorOpened(activity: BackupListActivity, debtAction: Int) {
        val next = shadowOf(activity).nextStartedActivity
        assertNotNull("the tap started nothing", next)
        assertEquals(NewEditTransactionActivity::class.java.name,
                next.component!!.className)
        assertEquals("TYPE", NewEditTransactionActivity.TYPE_DEBT,
                next.getIntExtra(NewEditTransactionActivity.TYPE, -1))
        assertEquals("DEBT_ID", SECOND_DEBT_ID,
                next.getLongExtra(NewEditTransactionActivity.DEBT_ID, -1L))
        assertEquals("DEBT_ACTION", debtAction,
                next.getIntExtra(NewEditTransactionActivity.DEBT_ACTION, -1))
    }
}
