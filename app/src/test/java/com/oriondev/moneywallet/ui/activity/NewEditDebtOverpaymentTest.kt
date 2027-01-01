package com.oriondev.moneywallet.ui.activity

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import android.widget.TextView

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.picker.DateTimePicker
import com.oriondev.moneywallet.picker.IconPicker
import com.oriondev.moneywallet.picker.MoneyPicker
import com.oriondev.moneywallet.picker.WalletPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.Contract.DebtType
import com.oriondev.moneywallet.storage.database.DebtLedger
import com.oriondev.moneywallet.storage.database.DeletedLedger
import com.oriondev.moneywallet.storage.database.TestDatabases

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

import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class NewEditDebtOverpaymentTest {

    companion object {

        private const val ICON_PICKER = "NewEditDebtActivity::Tag::IconPicker"
        private const val MONEY_PICKER = "NewEditDebtActivity::Tag::MoneyPicker"
        private const val WALLET_PICKER = "NewEditDebtActivity::Tag::WalletPicker"
        private const val DATE_PICKER = "NewEditDebtActivity::Tag::DatePicker"
    }

    private lateinit var context: Context
    private lateinit var debts: DebtLedger
    private lateinit var ledger: DeletedLedger
    private var cash = 0L
    private var bank = 0L
    private var ann = 0L
    private var bob = 0L
    private var cafe = 0L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(context)
        debts = DebtLedger(context)
        ledger = debts.ledger
        cash = ledger.insertWallet("Cash", "EUR")
        bank = ledger.insertWallet("Bank", "EUR")
        ann = ledger.insertPerson("Ann")
        bob = ledger.insertPerson("Bob")
        cafe = ledger.insertPlace("Cafe")
    }

    @Test
    fun theScreenOpensFilledInFromTheDebtAndItsPayment() {
        val payment = overpay(DebtType.DEBT)

        launch(payment).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals("Loan", text(activity, R.id.description_edit_text))
                assertEquals(DeletedLedger.ICON, iconPicker(activity).getCurrentIcon().toString())
                assertEquals(5000L, moneyPicker(activity).getCurrentMoney())
                assertEquals("Bank", text(activity, R.id.wallet_edit_text))
                assertEquals("Bob", text(activity, R.id.people_edit_text))
                assertEquals("Cafe", text(activity, R.id.place_edit_text))
                assertEquals("Paid in cash", text(activity, R.id.note_edit_text))
                assertEquals("", text(activity, R.id.expiration_date_edit_text))
                save(activity)
                assertTrue(activity.isFinishing)
            }
        }

        val credit = newestDebt()
        assertEquals(DebtType.CREDIT.value.toLong(), credit["debt_type"])
        assertEquals(LocalDate.now().minusDays(1).toString(), credit["debt_date"])
    }

    @Test
    fun savingMovesTheExtraWithoutAskingForAMasterTransaction() {
        val payment = overpay(DebtType.CREDIT)

        launch(payment).use { scenario ->
            scenario.onActivity { activity ->
                moneyPicker(activity).setMoney(3000L)
                save(activity)
                assertNull(ShadowDialog.getLatestDialog())
                assertTrue(activity.isFinishing)
            }
        }

        val debt = newestDebt()
        assertEquals(DebtType.DEBT.value.toLong(), debt["debt_type"])
        assertEquals(3000L, debt["debt_money"])
        assertEquals(3000L, ledger.rows("transactions", "transaction_debt = ${debt["debt_id"]}").single()["transaction_money"])
        assertEquals(12000L, moneyOf(payment))
    }

    @Test
    fun tappingSaveTwiceMovesTheExtraOnce() {
        val payment = overpay(DebtType.DEBT)

        launch(payment).use { scenario ->
            scenario.onActivity { activity ->
                save(activity)
                save(activity)
                assertNull(ShadowDialog.getLatestDialog())
            }
        }

        assertEquals(2L, ledger.count("debts", "1 = 1"))
        assertEquals(10000L, moneyOf(payment))
    }

    @Test
    fun aPaymentDeletedWhileTheScreenIsOpenRefusesTheSave() {
        val payment = overpay(DebtType.DEBT)

        launch(payment).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(1, ledger.resolver.delete(ledger.transactionUri(payment), null, null))
                save(activity)
                assertRefusedNaming(activity, "€ 0.00")
            }
        }
    }

    @Test
    fun aPaymentLoweredWhileTheScreenIsOpenOnlyGivesUpWhatIsStillExtra() {
        val payment = overpay(DebtType.DEBT)

        launch(payment).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(1, ledger.resolver.update(ledger.transactionUri(payment), ContentValues().apply {
                    put(Contract.Transaction.MONEY, 12000L)
                }, null, null))
                save(activity)
                assertRefusedNaming(activity, "€ 20.00")
                moneyPicker(activity).setMoney(2000L)
                save(activity)
                assertTrue(activity.isFinishing)
            }
        }

        assertEquals(2000L, newestDebt()["debt_money"])
        assertEquals(10000L, moneyOf(payment))
    }

    @Test
    fun theWalletShowsItsNameAndDoesNotOpen() {
        val payment = overpay(DebtType.DEBT)

        launch(payment).use { scenario ->
            scenario.onActivity { activity ->
                val wallet = activity.findViewById<View>(R.id.wallet_edit_text)
                assertEquals("Bank", text(activity, R.id.wallet_edit_text))
                assertFalse(wallet.createAccessibilityNodeInfo().isClickable)
                tap(wallet)
                assertNull(walletDialog(activity))
            }
        }
        ActivityScenario.launch<NewEditDebtActivity>(newItemIntent().putExtra(NewEditDebtActivity.TYPE, DebtType.DEBT)).use { scenario ->
            scenario.onActivity { activity ->
                val wallet = activity.findViewById<View>(R.id.wallet_edit_text)
                assertTrue(wallet.createAccessibilityNodeInfo().isClickable)
                tap(wallet)
                assertTrue(walletDialog(activity) != null)
            }
        }
    }

    @Test
    fun theDateStaysThePaymentsAndDoesNotOpenAlsoAfterARotation() {
        val payment = overpay(DebtType.DEBT)

        launch(payment).use { scenario ->
            scenario.onActivity { activity -> assertDateLocked(activity) }
            scenario.recreate()
            scenario.onActivity { activity -> assertDateLocked(activity) }
        }
        ActivityScenario.launch<NewEditDebtActivity>(newItemIntent().putExtra(NewEditDebtActivity.TYPE, DebtType.DEBT)).use { scenario ->
            scenario.onActivity { activity ->
                val date = activity.findViewById<View>(R.id.date_edit_text)
                assertTrue(date.createAccessibilityNodeInfo().isClickable)
                tap(date)
                assertNotNull(dateDialog(activity))
            }
        }
    }

    @Test
    fun anAmountOverTheExtraIsRefusedNamingTheMostAlsoAfterARotation() {
        val payment = overpay(DebtType.DEBT)

        launch(payment).use { scenario ->
            scenario.onActivity { activity -> assertRefusedOverTheExtra(activity) }
            scenario.recreate()
            scenario.onActivity { activity ->
                assertRefusedOverTheExtra(activity)
                assertFalse(activity.findViewById<View>(R.id.wallet_edit_text).isClickable)
                moneyPicker(activity).setMoney(5000L)
                save(activity)
                assertTrue(activity.isFinishing)
            }
        }

        assertEquals(DebtType.CREDIT.value.toLong(), newestDebt()["debt_type"])
        assertEquals(10000L, moneyOf(payment))
    }

    @Test
    fun leavingWithoutSavingClosesAtOnceAndKeepsThePayment() {
        val payment = overpay(DebtType.DEBT)

        launch(payment).use { scenario ->
            scenario.onActivity { activity ->
                activity.onBackPressedDispatcher.onBackPressed()
                assertNull(ShadowDialog.getLatestDialog())
                assertTrue(activity.isFinishing)
            }
        }

        assertEquals(1L, ledger.count("debts", "1 = 1"))
        assertEquals(15000L, moneyOf(payment))
    }

    @Test
    fun aPaymentDeletedSinceOpensAnOrdinaryNewDebt() {
        val payment = overpay(DebtType.DEBT)
        ledger.flagTransactionDeleted(payment)

        launch(payment).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals("", text(activity, R.id.description_edit_text))
                activity.findViewById<EditText>(R.id.description_edit_text).setText("Rent")
                moneyPicker(activity).setMoney(90000L)
                save(activity)
                val dialog = ShadowDialog.getLatestDialog() as AlertDialog
                assertEquals(activity.getString(R.string.message_debt_insert_master_transaction), message(dialog))
                dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
                shadowOf(Looper.getMainLooper()).idle()
                assertTrue(activity.isFinishing)
            }
        }

        assertEquals("Rent", newestDebt()["debt_description"])
        assertEquals(DebtType.DEBT.value.toLong(), newestDebt()["debt_type"])
    }

    private fun overpay(type: DebtType): Long {
        val payment = debts.pay(debts.insertDebt(type, cash, 10000L, listOf(ann)), type, bank, 15000L)
        assertEquals(1, ledger.resolver.update(ledger.transactionUri(payment), ContentValues().apply {
            put(Contract.Transaction.PLACE_ID, cafe)
            put(Contract.Transaction.PEOPLE_IDS, ledger.ids(listOf(bob)))
        }, null, null))
        return payment
    }

    private fun assertRefusedOverTheExtra(activity: NewEditDebtActivity) {
        moneyPicker(activity).setMoney(5001L)
        save(activity)
        assertRefusedNaming(activity, "€ 50.00")
    }

    private fun assertRefusedNaming(activity: NewEditDebtActivity, most: String) {
        assertFalse(activity.isFinishing)
        assertEquals("You cannot move more than $most from this payment.",
                message(ShadowDialog.getLatestDialog() as AlertDialog))
        assertEquals(1L, ledger.count("debts", "1 = 1"))
    }

    private fun assertDateLocked(activity: NewEditDebtActivity) {
        val date = activity.findViewById<View>(R.id.date_edit_text)
        assertFalse(text(activity, R.id.date_edit_text).isEmpty())
        assertFalse(date.createAccessibilityNodeInfo().isClickable)
        tap(date)
        assertNull(dateDialog(activity))
    }

    private fun newestDebt(): Map<String, Any?> = ledger.rows("debts", "debt_id = (SELECT MAX(debt_id) FROM debts)").single()

    private fun moneyOf(transaction: Long): Any? =
            ledger.rows("transactions", "transaction_id = $transaction").single()["transaction_money"]

    private fun launch(payment: Long): ActivityScenario<NewEditDebtActivity> =
            ActivityScenario.launch(newItemIntent().putExtra(NewEditDebtActivity.OVERPAID_TRANSACTION_ID, payment))

    private fun newItemIntent(): Intent = Intent(context, NewEditDebtActivity::class.java)
            .putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)

    private fun tap(view: View) {
        val time = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(time, time, action, 1f, 1f, 0)
            view.dispatchTouchEvent(event)
            event.recycle()
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun walletDialog(activity: NewEditDebtActivity): Any? =
            (activity.supportFragmentManager.findFragmentByTag(WALLET_PICKER) as WalletPicker)
                    .childFragmentManager.findFragmentByTag("$WALLET_PICKER::DialogFragment")

    private fun dateDialog(activity: NewEditDebtActivity): Any? =
            (activity.supportFragmentManager.findFragmentByTag(DATE_PICKER) as DateTimePicker)
                    .childFragmentManager.findFragmentByTag("$DATE_PICKER::DatePicker")

    private fun iconPicker(activity: NewEditDebtActivity): IconPicker =
            activity.supportFragmentManager.findFragmentByTag(ICON_PICKER) as IconPicker

    private fun moneyPicker(activity: NewEditDebtActivity): MoneyPicker =
            activity.supportFragmentManager.findFragmentByTag(MONEY_PICKER) as MoneyPicker

    private fun text(activity: NewEditDebtActivity, id: Int): String = activity.findViewById<EditText>(id).text.toString()

    private fun message(dialog: AlertDialog): String = dialog.findViewById<TextView>(android.R.id.message)!!.text.toString()

    private fun save(activity: NewEditDebtActivity) {
        val toolbar = activity.findViewById<Toolbar>(R.id.primary_toolbar)
        activity.onMenuItemClick(toolbar.menu.findItem(R.id.action_save_changes))
    }
}
