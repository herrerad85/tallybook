package com.oriondev.moneywallet.ui.activity

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.widget.TextView

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Category
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.picker.AttachmentPicker
import com.oriondev.moneywallet.picker.CategoryPicker
import com.oriondev.moneywallet.picker.MoneyPicker
import com.oriondev.moneywallet.picker.WalletPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.Contract.DebtType
import com.oriondev.moneywallet.storage.database.DebtLedger
import com.oriondev.moneywallet.storage.database.DeletedLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.utils.CurrencyManager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
class TransactionEditorOverpaymentTest {

    companion object {

        private const val MONEY_PICKER = "NewEditTransactionActivity::Tag::MoneyPicker"
        private const val CATEGORY_PICKER = "NewEditTransactionActivity::Tag::CategoryPicker"
        private const val WALLET_PICKER = "NewEditTransactionActivity::Tag::WalletPicker"
        private const val ATTACHMENT_PICKER = "NewEditTransactionActivity::Tag::AttachmentPicker"
    }

    private lateinit var context: Context
    private lateinit var debts: DebtLedger
    private lateinit var ledger: DeletedLedger
    private var cash = 0L
    private var bank = 0L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(context)
        debts = DebtLedger(context)
        ledger = debts.ledger
        cash = ledger.insertWallet("Cash", "EUR")
        bank = ledger.insertWallet("Bank", "USD")
    }

    @Test
    fun aPaymentWithinWhatIsLeftIsSavedWithoutAQuestion() {
        val debt = insertDebt(DebtType.DEBT)

        ActivityScenario.launchActivityForResult<NewEditTransactionActivity>(payIntent(debt, DebtType.DEBT)).use { scenario ->
            scenario.onActivity { activity ->
                moneyPicker(activity).setMoney(10000L)
                save(activity)
                assertNull(ShadowDialog.getLatestDialog())
                assertTrue(activity.isFinishing)
                assertNull(shadowOf(activity).nextStartedActivity)
            }
            assertEquals(Activity.RESULT_OK, scenario.result.resultCode)
            assertEquals(paymentsOf(debt).single()["transaction_id"],
                    scenario.result.resultData.getLongExtra(NewEditItemActivity.ID, 0L))
        }
    }

    @Test
    fun keepingAnOverpaymentAsPaidSavesItOnceInFullAndOpensNothing() {
        val debt = insertDebt(DebtType.DEBT)

        ActivityScenario.launchActivityForResult<NewEditTransactionActivity>(payIntent(debt, DebtType.DEBT)).use { scenario ->
            scenario.onActivity { activity ->
                moneyPicker(activity).setMoney(15000L)
                save(activity)
                val question = question(activity)
                assertEquals("You paid € 50.00 more than you owed. Open a credit for it?", message(question))
                assertEquals("Open a credit", question.getButton(AlertDialog.BUTTON_POSITIVE).text.toString())
                assertTrue(paymentsOf(debt).isEmpty())
                answer(question, AlertDialog.BUTTON_NEGATIVE)
                assertTrue(activity.isFinishing)
                assertNull(shadowOf(activity).nextStartedActivity)
            }
            assertEquals(Activity.RESULT_OK, scenario.result.resultCode)
            assertEquals(paymentsOf(debt).single()["transaction_id"],
                    scenario.result.resultData.getLongExtra(NewEditItemActivity.ID, 0L))
        }

        assertEquals(15000L, paymentsOf(debt).single()["transaction_money"])
    }

    @Test
    fun openingADebtForTooMuchReceivedSavesItOnceInFullAndStartsTheNewDebtScreenOnIt() {
        val credit = insertDebt(DebtType.CREDIT)
        var opened: Intent? = null

        ActivityScenario.launchActivityForResult<NewEditTransactionActivity>(payIntent(credit, DebtType.CREDIT)).use { scenario ->
            scenario.onActivity { activity ->
                moneyPicker(activity).setMoney(15000L)
                save(activity)
                val question = question(activity)
                assertEquals("You received € 50.00 more than you were owed. Open a debt for it?", message(question))
                assertEquals("Open a debt", question.getButton(AlertDialog.BUTTON_POSITIVE).text.toString())
                answer(question, AlertDialog.BUTTON_POSITIVE)
                assertTrue(activity.isFinishing)
                opened = shadowOf(activity).nextStartedActivity
            }
            assertEquals(Activity.RESULT_OK, scenario.result.resultCode)
        }

        val payment = paymentsOf(credit).single()
        assertEquals(15000L, payment["transaction_money"])
        assertOpensFor(payment["transaction_id"] as Long, opened)
    }

    @Test
    fun answeringTheSameQuestionTwiceWritesThePaymentOnce() {
        val debt = insertDebt(DebtType.DEBT)

        ActivityScenario.launch<NewEditTransactionActivity>(payIntent(debt, DebtType.DEBT)).use { scenario ->
            scenario.onActivity { activity ->
                moneyPicker(activity).setMoney(15000L)
                save(activity)
                val first = question(activity)
                save(activity)
                val second = question(activity)
                answer(second, AlertDialog.BUTTON_POSITIVE)
                answer(first, AlertDialog.BUTTON_POSITIVE)
                assertNotNull(shadowOf(activity).nextStartedActivity)
                assertNull(shadowOf(activity).nextStartedActivity)
            }
        }

        assertEquals(15000L, paymentsOf(debt).single()["transaction_money"])
    }

    @Test
    fun anOldOverpaymentAsksWhenItIsOpenedAndSavedAgain() {
        val debt = insertDebt(DebtType.DEBT)
        val payment = debts.pay(debt, DebtType.DEBT, cash, 15000L)

        ActivityScenario.launch<NewEditTransactionActivity>(editIntent(payment)).use { scenario ->
            scenario.onActivity { activity ->
                save(activity)
                assertEquals("You paid € 50.00 more than you owed. Open a credit for it?", message(question(activity)))
                answer(question(activity), AlertDialog.BUTTON_POSITIVE)
                assertTrue(activity.isFinishing)
                assertOpensFor(payment, shadowOf(activity).nextStartedActivity)
            }
        }
    }

    @Test
    fun goingBackFromTheQuestionWritesNothingAndLeavesTheEditorAsItWas() {
        val debt = insertDebt(DebtType.DEBT)
        val payment = debts.pay(debt, DebtType.DEBT, cash, 4000L)
        ledger.resolver.update(ledger.transactionUri(payment), ContentValues().apply {
            put(Contract.Transaction.ATTACHMENT_IDS, ledger.ids(listOf(ledger.insertAttachment("receipt"))))
        }, null, null)
        val before = ledger.transactionRows(payment)

        ActivityScenario.launch<NewEditTransactionActivity>(editIntent(payment)).use { scenario ->
            scenario.onActivity { activity ->
                attachmentPicker(activity).remove(attachmentPicker(activity).getCurrentAttachments().single())
                moneyPicker(activity).setMoney(15000L)
                save(activity)
                question(activity).onBackPressed()
                shadowOf(Looper.getMainLooper()).idle()

                assertFalse(activity.isFinishing)
                assertEquals(15000L, moneyPicker(activity).getCurrentMoney())
                assertNull(shadowOf(activity).nextStartedService)
                assertEquals(before, ledger.transactionRows(payment))

                save(activity)
                answer(question(activity), AlertDialog.BUTTON_NEGATIVE)
                assertNotNull(shadowOf(activity).nextStartedService)
            }
        }

        assertEquals(15000L, paymentsOf(debt).single()["transaction_money"])
    }

    @Test
    fun aSaveRefusedAfterTheAnswerOpensNothing() {
        val debt = insertDebt(DebtType.DEBT)

        ActivityScenario.launch<NewEditTransactionActivity>(payIntent(debt, DebtType.DEBT)).use { scenario ->
            scenario.onActivity { activity ->
                walletPicker(activity).onWalletSelected(Wallet(bank, "Bank", null, CurrencyManager.getCurrency("USD"), 0L, 0L))
                moneyPicker(activity).setMoney(15000L)
                save(activity)
                answer(question(activity), AlertDialog.BUTTON_POSITIVE)

                assertFalse(activity.isFinishing)
                assertEquals(activity.getString(R.string.error_debt_wallet_currency_not_consistent),
                        message(ShadowDialog.getLatestDialog() as AlertDialog))
                assertNull(shadowOf(activity).nextStartedActivity)
            }
        }

        assertTrue(paymentsOf(debt).isEmpty())
    }

    @Test
    fun aPlainExpenseLinkedToAPaidOffDebtAsksToo() {
        val debt = insertDebt(DebtType.DEBT)
        debts.pay(debt, DebtType.DEBT, cash, 10000L)
        val groceries = ledger.insertCategory("Groceries", Contract.CategoryType.EXPENSE)
        val linked = ledger.insertTransaction(ledger.transaction(cash, groceries, 4000L).apply {
            put(Contract.Transaction.DEBT_ID, debt)
        })

        ActivityScenario.launch<NewEditTransactionActivity>(editIntent(linked)).use { scenario ->
            scenario.onActivity { activity ->
                categoryPicker(activity).setCategory(Category(groceries, "Groceries", null, Contract.CategoryType.EXPENSE))
                save(activity)
                assertEquals("You paid € 40.00 more than you owed. Open a credit for it?", message(question(activity)))
            }
        }
    }

    private fun insertDebt(type: DebtType): Long = debts.insertDebt(type, cash, 10000L, emptyList())

    private fun paymentsOf(debt: Long): List<Map<String, Any?>> = ledger.rows("transactions", "transaction_debt = $debt")

    private fun assertOpensFor(payment: Long, started: Intent?) {
        assertEquals(NewEditDebtActivity::class.java.name, started!!.component!!.className)
        assertEquals(NewEditItemActivity.Mode.NEW_ITEM, started.getSerializableExtra(NewEditItemActivity.MODE))
        assertEquals(payment, started.getLongExtra(NewEditDebtActivity.OVERPAID_TRANSACTION_ID, 0L))
    }

    private fun payIntent(debt: Long, type: DebtType): Intent =
            Intent(context, NewEditTransactionActivity::class.java)
                    .putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)
                    .putExtra(NewEditTransactionActivity.TYPE, NewEditTransactionActivity.TYPE_DEBT)
                    .putExtra(NewEditTransactionActivity.DEBT_ID, debt)
                    .putExtra(NewEditTransactionActivity.DEBT_ACTION, if (type == DebtType.DEBT)
                            NewEditTransactionActivity.DEBT_PAY else NewEditTransactionActivity.DEBT_RECEIVE)

    private fun editIntent(transaction: Long): Intent =
            Intent(context, NewEditTransactionActivity::class.java)
                    .putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.EDIT_ITEM)
                    .putExtra(NewEditItemActivity.ID, transaction)

    private fun moneyPicker(activity: NewEditTransactionActivity): MoneyPicker =
            activity.supportFragmentManager.findFragmentByTag(MONEY_PICKER) as MoneyPicker

    private fun categoryPicker(activity: NewEditTransactionActivity): CategoryPicker =
            activity.supportFragmentManager.findFragmentByTag(CATEGORY_PICKER) as CategoryPicker

    private fun walletPicker(activity: NewEditTransactionActivity): WalletPicker =
            activity.supportFragmentManager.findFragmentByTag(WALLET_PICKER) as WalletPicker

    private fun attachmentPicker(activity: NewEditTransactionActivity): AttachmentPicker =
            activity.supportFragmentManager.findFragmentByTag(ATTACHMENT_PICKER) as AttachmentPicker

    private fun save(activity: NewEditTransactionActivity) {
        val toolbar = activity.findViewById<Toolbar>(R.id.primary_toolbar)
        activity.onMenuItemClick(toolbar.menu.findItem(R.id.action_save_changes))
    }

    private fun question(activity: NewEditTransactionActivity): AlertDialog {
        val dialog = ShadowDialog.getLatestDialog() as AlertDialog?
        assertTrue("no question was asked", dialog != null && dialog.isShowing)
        assertEquals(activity.getString(R.string.action_keep_as_paid),
                dialog!!.getButton(AlertDialog.BUTTON_NEGATIVE).text.toString())
        return dialog
    }

    private fun answer(question: AlertDialog, button: Int) {
        question.getButton(button).performClick()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun message(dialog: AlertDialog): String = dialog.findViewById<TextView>(android.R.id.message)!!.text.toString()
}
