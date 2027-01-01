package com.oriondev.moneywallet.ui.activity

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.widget.EditText
import android.widget.TextView

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.picker.MoneyPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowDialog

import java.util.Date

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class NewEditDebtActivityTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"

        private const val MONEY_PICKER = "NewEditDebtActivity::Tag::MoneyPicker"
    }

    private lateinit var mResolver: ContentResolver
    private var mWallet = 0L

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(context)
        mResolver = context.contentResolver
        mWallet = insertWallet()
    }

    @Test
    fun aNewCreditAtNothingIsRefusedAsMissingItsAmountWithoutAskingForTheMasterTransaction() {
        assertNewItemAtNothingRefused(Contract.DebtType.CREDIT)
    }

    @Test
    fun aNewDebtAtNothingIsRefusedAsMissingItsAmountWithoutAskingForTheMasterTransaction() {
        assertNewItemAtNothingRefused(Contract.DebtType.DEBT)
    }

    @Test
    fun aNewCreditWithAnAmountAsksForTheMasterTransactionAndIsSavedWithThatAmount() {
        ActivityScenario.launch<NewEditDebtActivity>(newItemIntent(Contract.DebtType.CREDIT)).use { scenario ->
            scenario.onActivity { activity ->
                description(activity).setText("Loan")
                moneyPicker(activity).setMoney(5000L)
                save(activity)
                val dialog = ShadowDialog.getLatestDialog() as AlertDialog
                assertTrue(dialog.isShowing)
                assertEquals(activity.getString(R.string.message_debt_insert_master_transaction),
                        message(dialog))
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                shadowOf(Looper.getMainLooper()).idle()
                assertTrue(activity.isFinishing)
            }
        }
        assertEquals(1, countDebts())
        assertEquals(1, countTransactions())
        mResolver.query(DataContentProvider.CONTENT_DEBTS,
                arrayOf(Contract.Debt.TYPE, Contract.Debt.MONEY), null, null, null)!!.use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(Contract.DebtType.CREDIT.value,
                    cursor.getInt(cursor.getColumnIndexOrThrow(Contract.Debt.TYPE)))
            assertEquals(5000L, cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Debt.MONEY)))
        }
    }

    @Test
    fun aStoredDebtSetToNothingIsRefusedAsMissingItsAmount() {
        val debt = insertDebt(20000L)
        ActivityScenario.launch<NewEditDebtActivity>(editIntent(debt)).use { scenario ->
            scenario.onActivity { activity ->
                moneyPicker(activity).setMoney(0L)
                save(activity)
                assertFalse(activity.isFinishing)
                val dialog = ShadowDialog.getLatestDialog() as AlertDialog
                assertTrue(dialog.isShowing)
                assertEquals(activity.getString(R.string.error_input_missing_amount), message(dialog))
            }
        }
        assertEquals("20000", storedColumn(debt, Contract.Debt.MONEY))
    }

    @Test
    fun aStoredDebtCanBeSavedAtANewAmount() {
        val debt = insertDebt(20000L)
        ActivityScenario.launch<NewEditDebtActivity>(editIntent(debt)).use { scenario ->
            scenario.onActivity { activity ->
                moneyPicker(activity).setMoney(30000L)
                save(activity)
                assertTrue(activity.isFinishing)
            }
        }
        assertEquals("30000", storedColumn(debt, Contract.Debt.MONEY))
    }

    @Test
    fun aDebtStoredAtNothingCanStillHaveItsDescriptionCorrected() {
        val debt = insertDebt(0L)
        ActivityScenario.launch<NewEditDebtActivity>(editIntent(debt)).use { scenario ->
            scenario.onActivity { activity ->
                description(activity).setText("Corrected")
                save(activity)
                assertTrue(activity.isFinishing)
            }
        }
        assertEquals("Corrected", storedColumn(debt, Contract.Debt.DESCRIPTION))
        assertEquals("0", storedColumn(debt, Contract.Debt.MONEY))
    }

    @Test
    fun anArchivedDebtSavedWithoutChangesStaysArchived() {
        val debt = insertDebt(20000L)
        archive(debt)
        assertEquals("1", storedColumn(debt, Contract.Debt.ARCHIVED))
        ActivityScenario.launch<NewEditDebtActivity>(editIntent(debt)).use { scenario ->
            scenario.onActivity { activity ->
                save(activity)
                assertTrue(activity.isFinishing)
            }
        }
        assertEquals("1", storedColumn(debt, Contract.Debt.ARCHIVED))
    }

    @Test
    fun aNewDebtIsSavedNotArchived() {
        ActivityScenario.launch<NewEditDebtActivity>(newItemIntent(Contract.DebtType.DEBT)).use { scenario ->
            scenario.onActivity { activity ->
                description(activity).setText("Loan")
                moneyPicker(activity).setMoney(5000L)
                save(activity)
                val dialog = ShadowDialog.getLatestDialog() as AlertDialog
                dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
                shadowOf(Looper.getMainLooper()).idle()
                assertTrue(activity.isFinishing)
            }
        }
        mResolver.query(DataContentProvider.CONTENT_DEBTS,
                arrayOf(Contract.Debt.ARCHIVED), null, null, null)!!.use { cursor ->
            assertEquals(1, cursor.count)
            assertTrue(cursor.moveToFirst())
            assertEquals(0, cursor.getInt(cursor.getColumnIndexOrThrow(Contract.Debt.ARCHIVED)))
        }
    }

    @Test
    fun aNewDebtOpenedForAPersonShowsThemAndIsSavedWithThem() {
        insertPerson("Bob")
        val ann = insertPerson("Ann")
        ActivityScenario.launch<NewEditDebtActivity>(newItemIntent(Contract.DebtType.DEBT)
                .putExtra(NewEditDebtActivity.PERSON_ID, ann)).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals("Ann", people(activity))
                saveNewDebt(activity)
            }
        }
        assertEquals("<$ann>", storedPeople())
    }

    @Test
    fun aNewDebtOpenedForAPersonDeletedSinceIsSavedWithNobody() {
        val ann = insertPerson("Ann")
        mResolver.delete(ContentUris.withAppendedId(DataContentProvider.CONTENT_PEOPLE, ann), null, null)
        ActivityScenario.launch<NewEditDebtActivity>(newItemIntent(Contract.DebtType.DEBT)
                .putExtra(NewEditDebtActivity.PERSON_ID, ann)).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals("", people(activity))
                saveNewDebt(activity)
            }
        }
        assertEquals(null, storedPeople())
    }

    @Test
    fun aNewDebtOpenedWithoutAPersonIsSavedWithNobody() {
        insertPerson("Ann")
        ActivityScenario.launch<NewEditDebtActivity>(newItemIntent(Contract.DebtType.DEBT)).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals("", people(activity))
                saveNewDebt(activity)
            }
        }
        assertEquals(null, storedPeople())
    }

    @Test
    fun aStoredDebtSavedWithoutChangesKeepsAllItsPeople() {
        val debt = insertDebt(20000L)
        val people = "<${insertPerson("Ann")}>,<${insertPerson("Bob")}>"
        val values = ContentValues()
        values.put(Contract.Debt.PEOPLE_IDS, people)
        mResolver.update(ContentUris.withAppendedId(DataContentProvider.CONTENT_DEBTS, debt), values, null, null)
        ActivityScenario.launch<NewEditDebtActivity>(editIntent(debt)).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals("Ann, Bob", people(activity))
                save(activity)
                assertTrue(activity.isFinishing)
            }
        }
        assertEquals(people, storedPeople())
    }

    private fun assertNewItemAtNothingRefused(type: Contract.DebtType) {
        ActivityScenario.launch<NewEditDebtActivity>(newItemIntent(type)).use { scenario ->
            scenario.onActivity { activity ->
                description(activity).setText("Loan")
                save(activity)
                assertFalse(activity.isFinishing)
                val dialog = ShadowDialog.getLatestDialog() as AlertDialog
                assertTrue(dialog.isShowing)
                assertEquals(activity.getString(R.string.error_input_missing_amount), message(dialog))
                for (shown in ShadowDialog.getShownDialogs()) {
                    assertNotEquals(activity.getString(R.string.message_debt_insert_master_transaction),
                            message(shown as AlertDialog))
                }
            }
        }
        assertEquals(0, countDebts())
        assertEquals(0, countTransactions())
    }

    private fun newItemIntent(type: Contract.DebtType): Intent {
        val intent = Intent(ApplicationProvider.getApplicationContext(), NewEditDebtActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)
        intent.putExtra(NewEditDebtActivity.TYPE, type)
        return intent
    }

    private fun editIntent(debt: Long): Intent {
        val intent = Intent(ApplicationProvider.getApplicationContext(), NewEditDebtActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.EDIT_ITEM)
        intent.putExtra(NewEditItemActivity.ID, debt)
        return intent
    }

    private fun moneyPicker(activity: NewEditDebtActivity): MoneyPicker {
        return activity.supportFragmentManager.findFragmentByTag(MONEY_PICKER) as MoneyPicker
    }

    private fun description(activity: NewEditDebtActivity): EditText {
        return activity.findViewById(R.id.description_edit_text)
    }

    private fun message(dialog: AlertDialog): String {
        val text = dialog.findViewById<TextView>(android.R.id.message)
        return text!!.text.toString()
    }

    private fun save(activity: NewEditDebtActivity) {
        val toolbar = activity.findViewById<Toolbar>(R.id.primary_toolbar)
        activity.onMenuItemClick(toolbar.menu.findItem(R.id.action_save_changes))
    }

    private fun saveNewDebt(activity: NewEditDebtActivity) {
        description(activity).setText("Loan")
        moneyPicker(activity).setMoney(5000L)
        save(activity)
        (ShadowDialog.getLatestDialog() as AlertDialog).getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(activity.isFinishing)
    }

    private fun people(activity: NewEditDebtActivity): String {
        return activity.findViewById<EditText>(R.id.people_edit_text).text.toString()
    }

    private fun storedPeople(): String? {
        mResolver.query(DataContentProvider.CONTENT_DEBTS, arrayOf(Contract.Debt.PEOPLE_IDS), null, null, null)!!.use { cursor ->
            assertTrue(cursor.moveToFirst())
            return cursor.getString(0)
        }
    }

    private fun insertPerson(name: String): Long {
        val values = ContentValues()
        values.put(Contract.Person.NAME, name)
        values.put(Contract.Person.ICON, ICON)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_PEOPLE, values)!!)
    }

    private fun countDebts(): Int {
        mResolver.query(DataContentProvider.CONTENT_DEBTS,
                arrayOf(Contract.Debt.ID), null, null, null)!!.use { cursor ->
            return cursor.count
        }
    }

    private fun countTransactions(): Int {
        mResolver.query(DataContentProvider.CONTENT_TRANSACTIONS,
                arrayOf(Contract.Transaction.ID), null, null, null)!!.use { cursor ->
            return cursor.count
        }
    }

    private fun storedColumn(debt: Long, column: String): String? {
        val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_DEBTS, debt)
        mResolver.query(uri, arrayOf(column), null, null, null)!!.use { cursor ->
            assertTrue(cursor.moveToFirst())
            return cursor.getString(cursor.getColumnIndexOrThrow(column))
        }
    }

    private fun archive(debt: Long) {
        val values = ContentValues()
        values.put(Contract.Debt.ARCHIVED, true)
        val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_DEBTS, debt)
        assertEquals(1, mResolver.update(uri, values, null, null))
    }

    private fun insertWallet(): Long {
        val values = ContentValues()
        values.put(Contract.Wallet.NAME, "Cash")
        values.put(Contract.Wallet.ICON, ICON)
        values.put(Contract.Wallet.CURRENCY, "EUR")
        values.put(Contract.Wallet.START_MONEY, 0L)
        values.put(Contract.Wallet.COUNT_IN_TOTAL, true)
        values.put(Contract.Wallet.ARCHIVED, false)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_WALLETS, values)!!)
    }

    private fun insertDebt(money: Long): Long {
        val values = ContentValues()
        values.put(Contract.Debt.TYPE, Contract.DebtType.DEBT.value)
        values.put(Contract.Debt.ICON, ICON)
        values.put(Contract.Debt.DESCRIPTION, "Loan")
        values.put(Contract.Debt.DATE, DateUtils.getSQLDateString(Date()))
        values.put(Contract.Debt.WALLET_ID, mWallet)
        values.put(Contract.Debt.MONEY, money)
        values.put(Contract.Debt.ARCHIVED, false)
        values.put(Contract.Debt.INSERT_MASTER_TRANSACTION, false)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_DEBTS, values)!!)
    }
}
