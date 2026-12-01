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

package com.oriondev.moneywallet.ui.activity

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.picker.MoneyPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.SplitLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.database.TransferContentValuesBuilder
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowDialog

import java.util.Calendar

import org.junit.Assert.assertEquals

@RunWith(RobolectricTestRunner::class)
class HiddenAmountsEditorTest {

    companion object {

        private const val HIDDEN = "••••"
        private const val MONEY_PICKER = "NewEditTransactionActivity::Tag::MoneyPicker"
    }

    private lateinit var mContext: Context

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        SplitLedger.build(mContext)
        PreferenceManager.setHideAmountsEnabled(true)
    }

    private fun editTransactionIntent(transactionId: Long): Intent {
        val intent = Intent(mContext, NewEditTransactionActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.EDIT_ITEM)
        intent.putExtra(NewEditItemActivity.ID, transactionId)
        return intent
    }

    private fun insert(uri: Uri, values: ContentValues): Long {
        return ContentUris.parseId(mContext.contentResolver.insert(uri, values)!!)
    }

    private fun <T : NewEditItemActivity> shownFigure(editor: Class<T>, id: Long, view: Int): String {
        val intent = Intent(mContext, editor)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.EDIT_ITEM)
        intent.putExtra(NewEditItemActivity.ID, id)
        var text = ""
        ActivityScenario.launch<T>(intent).use { scenario ->
            scenario.onActivity { activity ->
                text = activity.findViewById<TextView>(view).text.toString()
            }
        }
        return text
    }

    @Test
    fun theTransactionEditorShowsTheRealAmountOfAStoredTransaction() {
        ActivityScenario.launch<NewEditTransactionActivity>(editTransactionIntent(SplitLedger.RECEIPT)).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals("100.00", activity.findViewById<TextView>(R.id.money_text_view).text.toString())
            }
        }
    }

    @Test
    fun theTransactionEditorShowsTheRealDigitsOfEachSplitPart() {
        ActivityScenario.launch<NewEditTransactionActivity>(editTransactionIntent(SplitLedger.RECEIPT)).use { scenario ->
            scenario.onActivity { activity ->
                val parts = activity.findViewById<ViewGroup>(R.id.split_parts_layout)
                val lines: MutableSet<String> = HashSet()
                for (index in 0 until parts.childCount) {
                    lines.add((parts.getChildAt(index) as TextView).text.toString())
                }
                assertEquals(setOf("€ 20.00", "€ 30.00"), lines)
            }
        }
    }

    @Test
    fun theBudgetEditorHidesTheAverageLimitHint() {
        PreferenceManager.setCurrentWallet(mContext, SplitLedger.CASH)
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.MONTH, -1)
        SplitLedger.database(mContext).execSQL("INSERT INTO transactions (transaction_id, " +
                        "transaction_money, transaction_date, transaction_description, " +
                        "transaction_category, transaction_direction, transaction_type, transaction_wallet, " +
                        "transaction_confirmed, transaction_count_in_total, uuid, last_edit, deleted) VALUES " +
                        "(1600, 3000, ?, 'last month', ?, ?, ?, ?, 1, 1, 'transaction_1600', 1, 0)",
                arrayOf<Any>(DateUtils.getSQLDateString(calendar.time) + " 12:00:00", SplitLedger.GROCERIES,
                        Contract.Direction.EXPENSE, Contract.TransactionType.STANDARD, SplitLedger.CASH))
        val intent = Intent(mContext, NewEditBudgetActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)
        ActivityScenario.launch<NewEditBudgetActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<CheckBox>(R.id.repeat_checkbox).performClick()
                val hint = activity.findViewById<TextView>(R.id.average_limit_text_view)
                assertEquals(View.VISIBLE, hint.visibility)
                assertEquals(activity.getString(R.string.hint_budget_average_limit, "€ " + HIDDEN), hint.text.toString())
            }
        }
    }

    @Test
    fun theSavingWithdrawCeilingInTheRefusalIsHidden() {
        val values = ContentValues()
        values.put(Contract.Saving.DESCRIPTION, "Trip")
        values.put(Contract.Saving.ICON, SplitLedger.ICON)
        values.put(Contract.Saving.START_MONEY, 1000L)
        values.put(Contract.Saving.END_MONEY, 50000L)
        values.put(Contract.Saving.WALLET_ID, SplitLedger.CASH)
        values.put(Contract.Saving.COMPLETE, false)
        val saving = ContentUris.parseId(mContext.contentResolver.insert(DataContentProvider.CONTENT_SAVINGS, values)!!)
        val intent = Intent(mContext, NewEditTransactionActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)
        intent.putExtra(NewEditTransactionActivity.TYPE, NewEditTransactionActivity.TYPE_SAVING)
        intent.putExtra(NewEditTransactionActivity.SAVING_ID, saving)
        intent.putExtra(NewEditTransactionActivity.SAVING_ACTION, NewEditTransactionActivity.SAVING_WITHDRAW)
        ActivityScenario.launch<NewEditTransactionActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                (activity.supportFragmentManager.findFragmentByTag(MONEY_PICKER) as MoneyPicker).setMoney(2000L)
                val toolbar = activity.findViewById<Toolbar>(R.id.primary_toolbar)
                activity.onMenuItemClick(toolbar.menu.findItem(R.id.action_save_changes))
                val message = (ShadowDialog.getLatestDialog() as AlertDialog).findViewById<TextView>(android.R.id.message)!!
                assertEquals(activity.getString(R.string.error_saving_withdraw_over_balance, "€ " + HIDDEN),
                        message.text.toString())
            }
        }
    }

    @Test
    fun theCurrencyConverterShowsTheRealDigitsOfTheResult() {
        PreferenceManager.setCurrencyConverterLastCurrency1("EUR")
        PreferenceManager.setCurrencyConverterLastCurrency2("EUR")
        ActivityScenario.launch(CurrencyConverterActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.findViewById<View>(R.id.keyboard_button_1).performClick()
                activity.findViewById<View>(R.id.keyboard_button_2).performClick()
                assertEquals("12.00", activity.findViewById<TextView>(R.id.money_currency_to).text.toString())
            }
        }
    }

    @Test
    fun theDebtEditorShowsTheRealDigitsOfAStoredDebt() {
        val values = ContentValues()
        values.put(Contract.Debt.TYPE, Contract.DebtType.DEBT.getValue())
        values.put(Contract.Debt.ICON, SplitLedger.ICON)
        values.put(Contract.Debt.DESCRIPTION, "Loan")
        values.put(Contract.Debt.DATE, SplitLedger.DATE)
        values.put(Contract.Debt.WALLET_ID, SplitLedger.CASH)
        values.put(Contract.Debt.MONEY, 20000L)
        values.put(Contract.Debt.ARCHIVED, false)
        values.put(Contract.Debt.INSERT_MASTER_TRANSACTION, false)
        val debt = insert(DataContentProvider.CONTENT_DEBTS, values)
        assertEquals("200.00", shownFigure(NewEditDebtActivity::class.java, debt, R.id.money_text_view))
    }

    @Test
    fun theSavingEditorShowsTheRealDigitsOfAStoredSaving() {
        val values = ContentValues()
        values.put(Contract.Saving.DESCRIPTION, "Trip")
        values.put(Contract.Saving.ICON, SplitLedger.ICON)
        values.put(Contract.Saving.START_MONEY, 1000L)
        values.put(Contract.Saving.END_MONEY, 50000L)
        values.put(Contract.Saving.WALLET_ID, SplitLedger.CASH)
        values.put(Contract.Saving.COMPLETE, false)
        val saving = insert(DataContentProvider.CONTENT_SAVINGS, values)
        assertEquals("500.00", shownFigure(NewEditSavingActivity::class.java, saving, R.id.money_text_view))
    }

    @Test
    fun theWalletEditorShowsTheRealDigitsOfTheStoredStartMoney() {
        val values = ContentValues()
        values.put(Contract.Wallet.NAME, "Purse")
        values.put(Contract.Wallet.ICON, SplitLedger.ICON)
        values.put(Contract.Wallet.CURRENCY, "EUR")
        values.put(Contract.Wallet.START_MONEY, 1250L)
        values.put(Contract.Wallet.COUNT_IN_TOTAL, true)
        values.put(Contract.Wallet.ARCHIVED, false)
        val wallet = insert(DataContentProvider.CONTENT_WALLETS, values)
        assertEquals("€ 12.50", shownFigure(NewEditWalletActivity::class.java, wallet, R.id.start_money_edit_text))
    }

    @Test
    fun theBudgetEditorShowsTheRealDigitsOfAStoredBudget() {
        val values = ContentValues()
        values.put(Contract.Budget.TYPE, Contract.BudgetType.EXPENSES.getValue())
        values.put(Contract.Budget.MONEY, 90000L)
        values.put(Contract.Budget.CURRENCY, "EUR")
        values.put(Contract.Budget.WALLET_IDS, "<" + SplitLedger.CASH + ">")
        values.put(Contract.Budget.START_DATE, "2026-01-01")
        values.put(Contract.Budget.END_DATE, "2026-01-31")
        val budget = insert(DataContentProvider.CONTENT_BUDGETS, values)
        assertEquals("900.00", shownFigure(NewEditBudgetActivity::class.java, budget, R.id.money_text_view))
    }

    @Test
    fun theTransferEditorShowsTheRealDigitsOfAStoredTransfer() {
        val values = TransferContentValuesBuilder()
                .description("Stored transfer")
                .date(SplitLedger.DATE)
                .fromWalletId(SplitLedger.CASH)
                .toWalletId(SplitLedger.BANK)
                .taxWalletId(SplitLedger.CASH)
                .fromMoney(4500L)
                .toMoney(4500L)
                .taxMoney(0L)
                .note("")
                .confirmed(true)
                .countInTotal(true)
                .build()
        val transfer = insert(DataContentProvider.CONTENT_TRANSFERS, values)
        assertEquals("45.00", shownFigure(NewEditTransferActivity::class.java, transfer, R.id.money_text_view))
    }

    @Test
    fun theTransferModelEditorShowsTheRealDigitsOfAStoredModel() {
        val values = ContentValues()
        values.put(Contract.TransferModel.DESCRIPTION, "Rent share")
        values.put(Contract.TransferModel.WALLET_FROM_ID, SplitLedger.CASH)
        values.put(Contract.TransferModel.WALLET_TO_ID, SplitLedger.BANK)
        values.put(Contract.TransferModel.MONEY_FROM, 3000L)
        values.put(Contract.TransferModel.MONEY_TO, 3000L)
        values.put(Contract.TransferModel.MONEY_TAX, 0L)
        values.put(Contract.TransferModel.CONFIRMED, true)
        values.put(Contract.TransferModel.COUNT_IN_TOTAL, true)
        val model = insert(DataContentProvider.CONTENT_TRANSFER_MODELS, values)
        assertEquals("30.00", shownFigure(NewEditTransferModelActivity::class.java, model, R.id.money_text_view))
    }

    @Test
    fun theTransactionModelEditorShowsTheRealDigitsOfAStoredModel() {
        val values = ContentValues()
        values.put(Contract.TransactionModel.MONEY, 1500L)
        values.put(Contract.TransactionModel.DESCRIPTION, "Weekly shop")
        values.put(Contract.TransactionModel.CATEGORY_ID, SplitLedger.GROCERIES)
        values.put(Contract.TransactionModel.DIRECTION, Contract.Direction.EXPENSE)
        values.put(Contract.TransactionModel.WALLET_ID, SplitLedger.CASH)
        values.put(Contract.TransactionModel.CONFIRMED, true)
        values.put(Contract.TransactionModel.COUNT_IN_TOTAL, true)
        val model = insert(DataContentProvider.CONTENT_TRANSACTION_MODELS, values)
        assertEquals("15.00", shownFigure(NewEditTransactionModelActivity::class.java, model, R.id.money_text_view))
    }

    @Test
    fun theRecurringTransactionEditorShowsTheRealDigitsOfAStoredRecurrence() {
        val values = ContentValues()
        values.put(Contract.RecurrentTransaction.MONEY, 1000L)
        values.put(Contract.RecurrentTransaction.DESCRIPTION, "Rent")
        values.put(Contract.RecurrentTransaction.CATEGORY_ID, SplitLedger.GROCERIES)
        values.put(Contract.RecurrentTransaction.DIRECTION, Contract.Direction.EXPENSE)
        values.put(Contract.RecurrentTransaction.WALLET_ID, SplitLedger.CASH)
        values.put(Contract.RecurrentTransaction.CONFIRMED, true)
        values.put(Contract.RecurrentTransaction.COUNT_IN_TOTAL, true)
        values.put(Contract.RecurrentTransaction.START_DATE, "2099-01-01")
        values.put(Contract.RecurrentTransaction.RULE, "FREQ=MONTHLY")
        val recurrence = insert(DataContentProvider.CONTENT_RECURRENT_TRANSACTIONS, values)
        assertEquals("10.00", shownFigure(NewEditRecurrentTransactionActivity::class.java, recurrence, R.id.money_text_view))
    }

    @Test
    fun theRecurringTransferEditorShowsTheRealDigitsOfAStoredRecurrence() {
        val values = ContentValues()
        values.put(Contract.RecurrentTransfer.DESCRIPTION, "Rent share")
        values.put(Contract.RecurrentTransfer.WALLET_FROM_ID, SplitLedger.CASH)
        values.put(Contract.RecurrentTransfer.WALLET_TO_ID, SplitLedger.BANK)
        values.put(Contract.RecurrentTransfer.MONEY_FROM, 2500L)
        values.put(Contract.RecurrentTransfer.MONEY_TO, 2500L)
        values.put(Contract.RecurrentTransfer.MONEY_TAX, 0L)
        values.put(Contract.RecurrentTransfer.CONFIRMED, true)
        values.put(Contract.RecurrentTransfer.COUNT_IN_TOTAL, true)
        values.put(Contract.RecurrentTransfer.START_DATE, "2099-01-01")
        values.put(Contract.RecurrentTransfer.RULE, "FREQ=MONTHLY")
        val recurrence = insert(DataContentProvider.CONTENT_RECURRENT_TRANSFERS, values)
        assertEquals("25.00", shownFigure(NewEditRecurrentTransferActivity::class.java, recurrence, R.id.money_text_view))
    }
}
