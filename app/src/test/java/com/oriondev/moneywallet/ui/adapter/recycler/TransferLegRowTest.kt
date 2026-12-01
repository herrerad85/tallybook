package com.oriondev.moneywallet.ui.adapter.recycler

import android.database.MatrixCursor
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.TextView

import androidx.core.text.BidiFormatter
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.view.theme.ThemeEngine

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.Date

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
class TransferLegRowTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
        private const val DATE = "2020-03-01 12:00:00"
        private const val PERSIAN_NAME = "پس انداز"

        private val COLUMNS = arrayOf(
                Contract.Transaction.ID,
                Contract.Transaction.TYPE,
                Contract.Transaction.DATE,
                Contract.Transaction.DIRECTION,
                Contract.Transaction.MONEY,
                Contract.Transaction.WALLET_CURRENCY,
                Contract.Transaction.CATEGORY_NAME,
                Contract.Transaction.CATEGORY_ICON,
                Contract.Transaction.DESCRIPTION,
                Contract.Transaction.CONFIRMED,
                Contract.Transaction.TRANSFER_WALLET_NAME,
                Contract.Transaction.TRANSFER_DIRECTION
        )
    }

    private fun row(id: Long, type: Int, direction: Int, money: Long, category: String,
                    transferWallet: String?, transferDirection: Int?): Array<Any?> {
        return arrayOf(id, type, DATE, direction, money, "EUR", category, ICON, "Move", 1,
                transferWallet, transferDirection)
    }

    private fun listOfAllKinds(toWallet: String): RecyclerView {
        val cursor = MatrixCursor(COLUMNS)
        cursor.addRow(row(1L, Contract.TransactionType.TRANSFER, Contract.Direction.EXPENSE, 5000L,
                "Transfer", toWallet, Contract.Direction.EXPENSE))
        cursor.addRow(row(2L, Contract.TransactionType.TRANSFER, Contract.Direction.INCOME, 5000L,
                "Transfer", "Cash", Contract.Direction.INCOME))
        cursor.addRow(row(3L, Contract.TransactionType.TRANSFER, Contract.Direction.EXPENSE, 150L,
                "Transfer tax", null, null))
        cursor.addRow(row(4L, Contract.TransactionType.STANDARD, Contract.Direction.EXPENSE, 1000L,
                "Groceries", null, null))
        return listOf(cursor)
    }

    private fun listOf(cursor: MatrixCursor): RecyclerView {
        val adapter = TransactionCursorAdapter(object : TransactionCursorAdapter.ActionListener {

            override fun onHeaderClick(startDate: Date, endDate: Date) {
            }

            override fun onTransactionClick(id: Long) {
            }

            override fun onSelectionChanged(count: Int) {
            }
        })
        adapter.changeCursor(cursor)
        val recyclerView = RecyclerView(ContextThemeWrapper(
                ApplicationProvider.getApplicationContext(), R.style.MoneyWalletAppTheme))
        recyclerView.layoutManager = LinearLayoutManager(recyclerView.context)
        recyclerView.adapter = adapter
        recyclerView.measure(
                View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY))
        recyclerView.layout(0, 0, 1080, 2400)
        return recyclerView
    }

    private fun textAt(recyclerView: RecyclerView, position: Int, id: Int): TextView {
        val row = recyclerView.layoutManager!!.findViewByPosition(position)
        assertNotNull("nothing was laid out at position " + position, row)
        return row!!.findViewById(id)
    }

    private fun colorOf(textView: TextView): Int {
        val text = textView.text
        assertTrue("the amount carries no span", text is Spanned)
        val spans = (text as Spanned).getSpans(0, text.length, ForegroundColorSpan::class.java)
        assertEquals(1, spans.size)
        return spans[0].foregroundColor
    }

    private fun expenseColor(): Int {
        return ThemeEngine.getTheme().getVisibleColor(PreferenceManager.getCurrentExpenseColor(),
                PreferenceManager.getDefaultColorExpense())
    }

    @Test
    fun eachLegReadsTheWalletOnItsOtherSide() {
        val list = listOfAllKinds("Savings")
        assertEquals(list.context.getString(R.string.adapter_transfer_to_wallet, "Savings"),
                textAt(list, 0, R.id.primary_text_view).text.toString())
        assertEquals("To Savings", textAt(list, 0, R.id.primary_text_view).text.toString())
        assertEquals("From Cash", textAt(list, 1, R.id.primary_text_view).text.toString())
        assertEquals("Transfer tax", textAt(list, 2, R.id.primary_text_view).text.toString())
        assertEquals("Groceries", textAt(list, 3, R.id.primary_text_view).text.toString())
    }

    @Test
    fun eachLegReadsItsSideInTheTransferAndNotTheDirectionItStores() {
        val cursor = MatrixCursor(COLUMNS)
        cursor.addRow(row(1L, Contract.TransactionType.TRANSFER, Contract.Direction.INCOME, 5000L,
                "Transfer", "Savings", Contract.Direction.EXPENSE))
        cursor.addRow(row(2L, Contract.TransactionType.TRANSFER, Contract.Direction.EXPENSE, 5000L,
                "Transfer", "Cash", Contract.Direction.INCOME))
        val list = listOf(cursor)
        assertEquals("To Savings", textAt(list, 0, R.id.primary_text_view).text.toString())
        assertEquals("From Cash", textAt(list, 1, R.id.primary_text_view).text.toString())
    }

    @Test
    fun aRightToLeftWalletNameIsWrappedForTheDirectionOfTheRow() {
        val wrapped = BidiFormatter.getInstance().unicodeWrap(PERSIAN_NAME)
        assertNotEquals(PERSIAN_NAME, wrapped)
        val list = listOfAllKinds(PERSIAN_NAME)
        assertEquals(list.context.getString(R.string.adapter_transfer_to_wallet, wrapped),
                textAt(list, 0, R.id.primary_text_view).text.toString())
    }

    @Test
    fun legAmountsAreSignedByDirectionWhenThePlusAndMinusSettingIsOn() {
        PreferenceManager.setCurrencyEnabled(false)
        PreferenceManager.setShowPlusMinusSymbolEnabled(true)
        val list = listOfAllKinds("Savings")
        assertEquals("-50.00", textAt(list, 0, R.id.money_text_view).text.toString())
        assertEquals("+50.00", textAt(list, 1, R.id.money_text_view).text.toString())
    }

    @Test
    fun legAmountsCarryNoSignWhenThePlusAndMinusSettingIsOff() {
        PreferenceManager.setCurrencyEnabled(false)
        PreferenceManager.setShowPlusMinusSymbolEnabled(false)
        val list = listOfAllKinds("Savings")
        assertEquals("50.00", textAt(list, 0, R.id.money_text_view).text.toString())
        assertEquals("50.00", textAt(list, 1, R.id.money_text_view).text.toString())
    }

    @Test
    fun legAmountsAreInThePrimaryTextColorAndTheTaxAndAnExpenseInTheExpenseColor() {
        val list = listOfAllKinds("Savings")
        val primary = ThemeEngine.getTheme().textColorPrimary
        assertNotEquals(expenseColor(), primary)
        assertEquals(primary, colorOf(textAt(list, 0, R.id.money_text_view)))
        assertEquals(primary, colorOf(textAt(list, 1, R.id.money_text_view)))
        assertEquals(expenseColor(), colorOf(textAt(list, 2, R.id.money_text_view)))
        assertEquals(expenseColor(), colorOf(textAt(list, 3, R.id.money_text_view)))
    }
}
