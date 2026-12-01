package com.oriondev.moneywallet.ui.adapter.recycler

import android.app.Activity
import android.database.MatrixCursor
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView

import androidx.test.core.app.ActivityScenario

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.wrapper.DebtHeaderCursor
import com.oriondev.moneywallet.ui.activity.BackupListActivity
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.MoneyFormatter

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import org.junit.Assert.assertEquals

@RunWith(RobolectricTestRunner::class)
class DebtCursorAdapterTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"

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
                Contract.Debt.PLACE_NAME
        )
    }

    private lateinit var mScenario: ActivityScenario<BackupListActivity>
    private lateinit var mActivity: Activity

    @Before
    fun setUp() {
        mScenario = ActivityScenario.launch(BackupListActivity::class.java)
        mScenario.onActivity { activity -> mActivity = activity }
    }

    @After
    fun tearDown() {
        mScenario.close()
    }

    @Test
    fun aCreditStoredAtZeroShowsNoProgressLineAndOffersReceiveWithoutReceiveInFull() {
        val card = bindOne(row(Contract.DebtType.CREDIT, 0L, 0L))
        assertEquals(View.GONE, progressLine(card).visibility)
        assertEquals(View.VISIBLE, card.findViewById<View>(R.id.receive_button).visibility)
        assertEquals(View.GONE, card.findViewById<View>(R.id.receive_in_full_button).visibility)
    }

    @Test
    fun aDebtStoredAtZeroShowsNoProgressLineAndOffersPayWithoutPayInFull() {
        val card = bindOne(row(Contract.DebtType.DEBT, 0L, 0L))
        assertEquals(View.GONE, progressLine(card).visibility)
        assertEquals(View.VISIBLE, card.findViewById<View>(R.id.pay_button).visibility)
        assertEquals(View.GONE, card.findViewById<View>(R.id.pay_in_full_button).visibility)
    }

    @Test
    fun aCreditStoredAtZeroWithAPaymentReceivedStillShowsNoProgressLine() {
        val card = bindOne(row(Contract.DebtType.CREDIT, 0L, 500L))
        assertEquals(View.GONE, progressLine(card).visibility)
        assertEquals(View.GONE, card.findViewById<View>(R.id.receive_in_full_button).visibility)
    }

    @Test
    fun aCreditOfTenWithNothingReceivedSaysWhatIsLeftToReceive() {
        val card = bindOne(row(Contract.DebtType.CREDIT, 1000L, 0L))
        assertEquals(View.VISIBLE, progressLine(card).visibility)
        assertEquals(mActivity.getString(R.string.relative_string_money_to_collect_credit, money(1000L)),
                progressLine(card).text.toString())
        assertEquals(View.VISIBLE, card.findViewById<View>(R.id.receive_in_full_button).visibility)
    }

    @Test
    fun aDebtOfTenPaidInFullSaysTheDebtIsCompleted() {
        val card = bindOne(row(Contract.DebtType.DEBT, 1000L, -1000L))
        assertEquals(View.VISIBLE, progressLine(card).visibility)
        assertEquals(mActivity.getString(R.string.relative_string_debt_completed),
                progressLine(card).text.toString())
    }

    @Test
    fun aCardBoundAtZeroAndThenAtTenShowsTheProgressLineAgain() {
        val cursor = MatrixCursor(COLUMNS)
        cursor.addRow(row(Contract.DebtType.CREDIT, 0L, 0L))
        cursor.addRow(row(Contract.DebtType.CREDIT, 1000L, 0L))
        val adapter = adapter(cursor)
        val holder = adapter.onCreateViewHolder(FrameLayout(mActivity), DebtHeaderCursor.TYPE_ITEM)
        adapter.onBindViewHolder(holder, 0)
        adapter.onBindViewHolder(holder, 1)
        assertEquals(View.VISIBLE, progressLine(holder.itemView).visibility)
    }

    private fun row(debtType: Contract.DebtType, money: Long, progress: Long): Array<Any?> {
        return arrayOf(1L, debtType.value, ICON, "Loan", money, progress, 0L, "EUR", null, 0, null, null)
    }

    private fun adapter(cursor: MatrixCursor): DebtCursorAdapter {
        val adapter = DebtCursorAdapter(null)
        adapter.changeCursor(cursor)
        return adapter
    }

    private fun bindOne(values: Array<Any?>): View {
        val cursor = MatrixCursor(COLUMNS)
        cursor.addRow(values)
        val adapter = adapter(cursor)
        val holder = adapter.onCreateViewHolder(FrameLayout(mActivity), DebtHeaderCursor.TYPE_ITEM)
        adapter.onBindViewHolder(holder, 0)
        return holder.itemView
    }

    private fun progressLine(card: View): TextView {
        return card.findViewById(R.id.money_progress_text_view)
    }

    private fun money(money: Long): String {
        val currency = CurrencyManager.getCurrency("EUR")
        return MoneyFormatter.getInstance().getNotTintedString(currency, money)
    }
}
