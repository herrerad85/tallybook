package com.oriondev.moneywallet.ui.activity

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.util.DisplayMetrics
import android.view.View
import android.widget.TextView

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Category
import com.oriondev.moneywallet.picker.CategoryPicker
import com.oriondev.moneywallet.picker.MoneyPicker
import com.oriondev.moneywallet.picker.WalletPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.DeletedLedger
import com.oriondev.moneywallet.storage.database.SplitPartsCodec
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.ui.fragment.dialog.WalletPickerDialog
import com.oriondev.moneywallet.ui.fragment.secondary.DebtItemFragment
import com.oriondev.moneywallet.ui.view.text.MaterialEditText

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog
import org.robolectric.util.ReflectionHelpers

import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class TransactionEditorDebtFieldTest {

    companion object {

        private const val MONEY_PICKER = "NewEditTransactionActivity::Tag::MoneyPicker"
        private const val CATEGORY_PICKER = "NewEditTransactionActivity::Tag::CategoryPicker"
        private const val WALLET_PICKER = "NewEditTransactionActivity::Tag::WalletPicker"
        private const val PART_CATEGORY_PICKER = "NewEditTransactionActivity::Tag::PartCategoryPicker"
        private const val PART_MONEY_PICKER = "NewEditTransactionActivity::Tag::PartMoneyPicker"

        private const val DELETED_AT = 1765000000000L
    }

    private lateinit var context: Context
    private lateinit var ledger: DeletedLedger
    private var cash = 0L
    private var card = 0L
    private var bank = 0L
    private var groceries = 0L
    private var household = 0L
    private var salary = 0L
    private var ann = 0L
    private var bob = 0L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(context)
        ledger = DeletedLedger(context)
        cash = ledger.insertWallet("Cash", "EUR")
        card = ledger.insertWallet("Card", "EUR")
        bank = ledger.insertWallet("Bank", "USD")
        groceries = ledger.insertCategory("Groceries", Contract.CategoryType.EXPENSE)
        household = ledger.insertCategory("Household", Contract.CategoryType.EXPENSE)
        salary = ledger.insertCategory("Salary", Contract.CategoryType.INCOME)
        ann = ledger.insertPerson("Ann")
        bob = ledger.insertPerson("Bob")
    }

    @Test
    fun theDebtFieldIsHiddenUntilADebtOfTheWalletsCurrencyCanBeLinked() {
        insertDebt("Old dollars", bank, archived = true)
        ActivityScenario.launch<NewEditTransactionActivity>(newIntent(bank)).use { scenario ->
            scenario.onActivity { activity -> assertEquals(View.GONE, debtField(activity).visibility) }
        }

        insertDebt("Dollars", bank)

        ActivityScenario.launch<NewEditTransactionActivity>(newIntent(bank)).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(View.VISIBLE, debtField(activity).visibility)
                assertEquals("", debtField(activity).getTextAsString())
            }
        }
    }

    @Test
    fun thePickerOffersOnlyEligibleDebtsWithTheOnesSharingAPickedPersonFirst() {
        insertDebt("Zeta loan", cash, people = listOf(ann))
        insertDebt("alpha", cash)
        insertDebt("Beta", cash, people = listOf(bob))
        insertDebt("Archived", cash, archived = true, people = listOf(ann))
        insertDebt("Dollars", bank, people = listOf(ann))
        val gone = insertDebt("Gone", cash, people = listOf(ann))
        assertEquals(1, ledger.resolver.delete(ContentUris.withAppendedId(DataContentProvider.CONTENT_DEBTS, gone), null, null))
        val intent = newIntent(cash).putExtra(NewEditTransactionActivity.PERSON_ID, ann)

        ActivityScenario.launch<NewEditTransactionActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(listOf("Zeta loan", "alpha", "Beta"), offeredDebts(openDebtPicker(activity)))
            }
        }
    }

    @Test
    fun aPickedDebtIsSavedOnAPlainExpenseThatKeepsItsCategoryAndPaysTheDebtDown() {
        val debt = insertDebt("Loan", cash)
        assertEquals(null, progressOf(debt))

        ActivityScenario.launch<NewEditTransactionActivity>(newIntent(cash)).use { scenario ->
            scenario.onActivity { activity ->
                categoryPicker(activity).setCategory(Category(groceries, "Groceries", null, Contract.CategoryType.EXPENSE))
                moneyPicker(activity).setMoney(3000L)
                pick(openDebtPicker(activity), "Loan")
                assertEquals("Loan", debtField(activity).getTextAsString())
                save(activity)
                assertTrue(activity.isFinishing)
            }
        }

        val row = newestRow()
        assertEquals(Contract.TransactionType.STANDARD.toLong(), row["transaction_type"])
        assertEquals(groceries, row["transaction_category"])
        assertEquals(Contract.Direction.EXPENSE.toLong(), row["transaction_direction"])
        assertEquals(debt, row["transaction_debt"])
        assertEquals(-3000L, progressOf(debt))
    }

    @Test
    fun aLinkedRowReopensOnItsDebtAndClearingTheFieldWritesNoDebt() {
        val debt = insertDebt("Loan", cash)
        val linked = ledger.insertTransaction(ledger.transaction(cash, groceries, 3000L).apply {
            put(Contract.Transaction.DEBT_ID, debt)
        })

        ActivityScenario.launch<NewEditTransactionActivity>(editIntent(linked)).use { scenario ->
            scenario.onActivity { activity ->
                val field = debtField(activity)
                assertEquals(View.VISIBLE, field.visibility)
                assertEquals("Loan", field.getTextAsString())
                ReflectionHelpers.getField<MaterialEditText.CancelButtonListener>(field, "mCancelButtonListener")
                        .onCancelButtonClick(field)
                assertEquals("", field.getTextAsString())
                save(activity)
                assertTrue(activity.isFinishing)
            }
        }

        val row = ledger.rows("transactions", "transaction_id = $linked").single()
        assertNull(row["transaction_debt"])
        assertEquals(groceries, row["transaction_category"])
    }

    @Test
    fun backAsksBeforeDiscardingAPickedOrAClearedDebtAndNotWhenTheDebtIsUntouched() {
        val debt = insertDebt("Loan", cash)
        val plain = ledger.insertTransaction(ledger.transaction(cash, groceries, 3000L))
        val linked = ledger.insertTransaction(ledger.transaction(cash, groceries, 3000L).apply {
            put(Contract.Transaction.DEBT_ID, debt)
        })

        ActivityScenario.launch<NewEditTransactionActivity>(editIntent(plain)).use { scenario ->
            scenario.onActivity { activity ->
                pick(openDebtPicker(activity), "Loan")
                assertBackAsks(activity)
            }
        }
        ActivityScenario.launch<NewEditTransactionActivity>(editIntent(linked)).use { scenario ->
            scenario.onActivity { activity ->
                val field = debtField(activity)
                ReflectionHelpers.getField<MaterialEditText.CancelButtonListener>(field, "mCancelButtonListener")
                        .onCancelButtonClick(field)
                assertBackAsks(activity)
            }
        }
        ActivityScenario.launch<NewEditTransactionActivity>(editIntent(linked)).use { scenario ->
            scenario.onActivity { activity ->
                activity.onBackPressedDispatcher.onBackPressed()
                assertTrue("back asked on a linked row nobody changed", activity.isFinishing)
            }
        }
    }

    @Test
    fun aPickedDebtSurvivesARecreate() {
        val debt = insertDebt("Loan", cash)

        ActivityScenario.launch<NewEditTransactionActivity>(newIntent(cash)).use { scenario ->
            scenario.onActivity { activity ->
                categoryPicker(activity).setCategory(Category(salary, "Salary", null, Contract.CategoryType.INCOME))
                moneyPicker(activity).setMoney(1500L)
                pick(openDebtPicker(activity), "Loan")
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                assertEquals("Loan", debtField(activity).getTextAsString())
                save(activity)
                assertTrue(activity.isFinishing)
            }
        }

        val row = newestRow()
        assertEquals(debt, row["transaction_debt"])
        assertEquals(salary, row["transaction_category"])
        assertEquals(Contract.Direction.INCOME.toLong(), row["transaction_direction"])
    }

    @Test
    fun withADebtPickedTheWalletPickerOffersOnlyTheDebtsCurrency() {
        insertDebt("Loan", cash)

        ActivityScenario.launch<NewEditTransactionActivity>(newIntent(cash)).use { scenario ->
            scenario.onActivity { activity ->
                pick(openDebtPicker(activity), "Loan")
                activity.findViewById<View>(R.id.wallet_edit_text).performClick()
                shadowOf(Looper.getMainLooper()).idle()
                assertEquals(setOf("Cash", "Card"), walletPickerNames(activity).toSet())
            }
        }
    }

    @Test
    fun theDebtFieldIsHiddenOnATransferLegADebtRowASavingRowARecurringRowAndASplitRow() {
        val debt = insertDebt("Loan", cash)
        val saving = ledger.insertSaving(cash)
        val transfer = ledger.insertTransfer(cash, card, null, emptyList(), emptyList(), null)
        val leg = ledger.legsOf(transfer).first()
        val recurring = ledger.insertTransaction(ledger.transaction(cash, groceries, 1000L))
        ledger.database().execSQL("INSERT INTO recurrent_transactions (recurrent_transaction_id, " +
                "recurrent_transaction_money, recurrent_transaction_category, recurrent_transaction_direction, " +
                "recurrent_transaction_wallet, recurrent_transaction_start_date, " +
                "recurrent_transaction_last_occurrence, recurrent_transaction_rule, uuid, last_edit, deleted) " +
                "VALUES (960, 1000, ?, ?, ?, '2026-01-15', '2026-01-15', 'FREQ=MONTHLY', 'recurrence-960', 0, 0)",
                arrayOf<Any>(groceries, Contract.Direction.EXPENSE, cash))
        ledger.database().execSQL("UPDATE transactions SET transaction_recurrence = 960 WHERE transaction_id = $recurring")
        val split = ledger.insertTransaction(ledger.transaction(cash, groceries, 1000L).apply {
            put(Contract.Transaction.SPLIT_PARTS, SplitPartsCodec.encode(listOf(SplitPartsCodec.Part(household, 300L, null))))
        })
        val payment = newIntent(cash)
                .putExtra(NewEditTransactionActivity.TYPE, NewEditTransactionActivity.TYPE_DEBT)
                .putExtra(NewEditTransactionActivity.DEBT_ID, debt)
                .putExtra(NewEditTransactionActivity.DEBT_ACTION, NewEditTransactionActivity.DEBT_PAY)
        val deposit = newIntent(cash)
                .putExtra(NewEditTransactionActivity.TYPE, NewEditTransactionActivity.TYPE_SAVING)
                .putExtra(NewEditTransactionActivity.SAVING_ID, saving)
                .putExtra(NewEditTransactionActivity.SAVING_ACTION, NewEditTransactionActivity.SAVING_DEPOSIT)

        val handedOver = Robolectric.buildActivity(NewEditTransactionActivity::class.java, editIntent(leg)).create()
        assertTrue(handedOver.get().isFinishing)
        assertEquals(View.GONE, debtField(handedOver.get()).visibility)
        handedOver.destroy()
        for (intent in listOf(payment, deposit, editIntent(recurring), editIntent(split))) {
            val controller = Robolectric.buildActivity(NewEditTransactionActivity::class.java, intent).setup()
            assertEquals(View.GONE, debtField(controller.get()).visibility)
            controller.pause().stop().destroy()
        }

        ActivityScenario.launch<NewEditTransactionActivity>(newIntent(cash)).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(View.VISIBLE, debtField(activity).visibility)
                categoryPicker(activity).setCategory(Category(groceries, "Groceries", null, Contract.CategoryType.EXPENSE))
                moneyPicker(activity).setMoney(1000L)
                activity.findViewById<View>(R.id.split_edit_text).performClick()
                partCategoryPicker(activity).setCategory(Category(household, "Household", null, Contract.CategoryType.EXPENSE))
                partMoneyPicker(activity).setMoney(300L)
                assertEquals(View.GONE, debtField(activity).visibility)
            }
        }
    }

    @Test
    fun settlingInFullOpensOnTheOpeningAmountPlusWhatWasAddedLessWhatWasPaid() {
        val debt = insertDebt("Loan", cash, money = 100L)
        ledger.insertTransaction(ledger.transaction(cash, salary, 40L).apply {
            put(Contract.Transaction.DIRECTION, Contract.Direction.INCOME)
            put(Contract.Transaction.DEBT_ID, debt)
        })
        ledger.insertTransaction(ledger.transaction(cash, ledger.systemCategory(Contract.CategoryTag.PAID_DEBT), 30L).apply {
            put(Contract.Transaction.TYPE, Contract.TransactionType.DEBT)
            put(Contract.Transaction.DEBT_ID, debt)
        })
        val intent = newIntent(cash)
                .putExtra(NewEditTransactionActivity.TYPE, NewEditTransactionActivity.TYPE_DEBT)
                .putExtra(NewEditTransactionActivity.DEBT_ID, debt)
                .putExtra(NewEditTransactionActivity.DEBT_ACTION, NewEditTransactionActivity.DEBT_PAY_IN_FULL)

        ActivityScenario.launch<NewEditTransactionActivity>(intent).use { scenario ->
            scenario.onActivity { activity -> assertEquals(110L, moneyPicker(activity).getCurrentMoney()) }
        }
    }

    @Test
    fun theDeleteDialogOfADebtWithNoLinkedRowsIsTheMessageAlone() {
        val debt = insertDebt("Loan", cash)

        assertEquals(context.getString(R.string.message_delete_debt), deleteDialogMessage(debt))
    }

    @Test
    fun theDeleteDialogCountsTheLiveLinkedRowsThatWillBeKept() {
        val debt = insertDebt("Loan", cash)
        repeat(2) {
            ledger.insertTransaction(ledger.transaction(cash, groceries, 1000L).apply {
                put(Contract.Transaction.DEBT_ID, debt)
            })
        }
        ledger.flagTransactionDeleted(ledger.insertTransaction(ledger.transaction(cash, groceries, 1000L).apply {
            put(Contract.Transaction.DEBT_ID, debt)
        }), DELETED_AT)

        val message = deleteDialogMessage(debt)

        assertEquals(context.getString(R.string.message_delete_debt) + "\n\n" +
                "2 transactions linked to this debt from the editor will be kept and unlinked.", message)
    }

    private fun insertDebt(description: String, wallet: Long, archived: Boolean = false, money: Long = 20000L,
                           people: List<Long> = emptyList()): Long =
            ContentUris.parseId(ledger.resolver.insert(DataContentProvider.CONTENT_DEBTS, ContentValues().apply {
                put(Contract.Debt.TYPE, Contract.DebtType.DEBT.value)
                put(Contract.Debt.ICON, DeletedLedger.ICON)
                put(Contract.Debt.DESCRIPTION, description)
                put(Contract.Debt.DATE, LocalDate.now().minusDays(3).toString())
                put(Contract.Debt.WALLET_ID, wallet)
                put(Contract.Debt.MONEY, money)
                put(Contract.Debt.ARCHIVED, archived)
                put(Contract.Debt.PEOPLE_IDS, if (people.isEmpty()) null else ledger.ids(people))
                put(Contract.Debt.INSERT_MASTER_TRANSACTION, true)
            })!!)

    private fun progressOf(debt: Long): Any? =
            ledger.view(ContentUris.withAppendedId(DataContentProvider.CONTENT_DEBTS, debt)).single()[Contract.Debt.PROGRESS]

    private fun newestRow(): Map<String, Any?> =
            ledger.rows("transactions", "transaction_id = (SELECT MAX(transaction_id) FROM transactions)").single()

    private fun newIntent(wallet: Long): Intent =
            Intent(context, NewEditTransactionActivity::class.java)
                    .putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)
                    .putExtra(NewEditTransactionActivity.WALLET_ID, wallet)

    private fun editIntent(transaction: Long): Intent =
            Intent(context, NewEditTransactionActivity::class.java)
                    .putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.EDIT_ITEM)
                    .putExtra(NewEditItemActivity.ID, transaction)

    private fun debtField(activity: NewEditTransactionActivity): MaterialEditText = activity.findViewById(R.id.debt_edit_text)

    private fun moneyPicker(activity: NewEditTransactionActivity): MoneyPicker =
            activity.supportFragmentManager.findFragmentByTag(MONEY_PICKER) as MoneyPicker

    private fun categoryPicker(activity: NewEditTransactionActivity): CategoryPicker =
            activity.supportFragmentManager.findFragmentByTag(CATEGORY_PICKER) as CategoryPicker

    private fun partCategoryPicker(activity: NewEditTransactionActivity): CategoryPicker =
            activity.supportFragmentManager.findFragmentByTag(PART_CATEGORY_PICKER) as CategoryPicker

    private fun partMoneyPicker(activity: NewEditTransactionActivity): MoneyPicker =
            activity.supportFragmentManager.findFragmentByTag(PART_MONEY_PICKER) as MoneyPicker

    private fun save(activity: NewEditTransactionActivity) {
        val toolbar = activity.findViewById<Toolbar>(R.id.primary_toolbar)
        activity.onMenuItemClick(toolbar.menu.findItem(R.id.action_save_changes))
    }

    private fun assertBackAsks(activity: NewEditTransactionActivity) {
        activity.onBackPressedDispatcher.onBackPressed()
        assertFalse("back closed the editor without asking", activity.isFinishing)
        val dialog = ShadowDialog.getLatestDialog() as AlertDialog
        assertTrue(dialog.isShowing)
        assertEquals(activity.getString(R.string.action_discard), dialog.getButton(AlertDialog.BUTTON_POSITIVE).text.toString())
    }

    private fun openDebtPicker(activity: NewEditTransactionActivity): AlertDialog {
        val before = ShadowDialog.getLatestDialog()
        debtField(activity).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        val dialog = ShadowDialog.getLatestDialog()
        assertTrue("the debt picker did not open", dialog !== before && dialog is AlertDialog)
        return dialog as AlertDialog
    }

    private fun offeredDebts(dialog: AlertDialog): List<String> {
        val adapter = dialog.listView.adapter
        return (0 until adapter.count).map { adapter.getItem(it).toString() }
    }

    private fun pick(dialog: AlertDialog, description: String) {
        val index = offeredDebts(dialog).indexOf(description)
        assertTrue("$description is not offered", index >= 0)
        dialog.listView.performItemClick(null, index, index.toLong())
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(dialog.isShowing)
    }

    private fun walletPickerNames(activity: NewEditTransactionActivity): List<String> {
        val picker = activity.supportFragmentManager.findFragmentByTag(WALLET_PICKER) as WalletPicker
        val dialog = picker.childFragmentManager.findFragmentByTag("$WALLET_PICKER::DialogFragment") as WalletPickerDialog
        val list = dialog.dialog!!.findViewById<RecyclerView>(R.id.recycler_view)
        for (i in 0 until 200) {
            if (list.visibility == View.VISIBLE) {
                break
            }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(25)
        }
        assertEquals("the wallets never loaded", View.VISIBLE, list.visibility)
        val decor = dialog.dialog!!.window!!.decorView
        val metrics: DisplayMetrics = decor.resources.displayMetrics
        decor.measure(View.MeasureSpec.makeMeasureSpec(metrics.widthPixels, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(metrics.heightPixels, View.MeasureSpec.AT_MOST))
        decor.layout(0, 0, decor.measuredWidth, decor.measuredHeight)
        assertEquals(list.adapter!!.itemCount, list.childCount)
        return (0 until list.childCount).map {
            list.getChildAt(it).findViewById<TextView>(R.id.name_text_view).text.toString()
        }
    }

    private fun deleteDialogMessage(debt: Long): String {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            var message: String? = null
            scenario.onActivity { activity ->
                val fragment = DebtItemFragment()
                activity.supportFragmentManager.beginTransaction()
                        .add(android.R.id.content, fragment, "TransactionEditorDebtFieldTest::Fragment")
                        .commitNow()
                fragment.showItemId(debt)
                val wheel = fragment.requireView().findViewById<View>(R.id.secondary_panel_progress_wheel)
                for (i in 0 until 200) {
                    if (wheel.visibility == View.GONE) {
                        break
                    }
                    shadowOf(Looper.getMainLooper()).idle()
                    Thread.sleep(25)
                }
                assertEquals("the debt never loaded", View.GONE, wheel.visibility)
                val toolbar = fragment.requireView().findViewById<Toolbar>(R.id.secondary_toolbar)
                val before = ShadowDialog.getLatestDialog()
                fragment.onMenuItemClick(toolbar.menu.findItem(R.id.action_delete_item))
                for (i in 0 until 200) {
                    if (ShadowDialog.getLatestDialog() !== before) {
                        break
                    }
                    shadowOf(Looper.getMainLooper()).idle()
                    Thread.sleep(25)
                }
                val dialog = ShadowDialog.getLatestDialog()
                assertTrue("the delete dialog never opened", dialog !== before && dialog is AlertDialog)
                val text = dialog.findViewById<TextView>(android.R.id.message)
                assertNotNull(text)
                message = text.text.toString()
            }
            return message!!
        }
    }
}
