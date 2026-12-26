package com.oriondev.moneywallet.ui.activity

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.os.Looper

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar

import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.RecurrenceSetting
import com.oriondev.moneywallet.picker.MoneyPicker
import com.oriondev.moneywallet.picker.RecurrencePicker

import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.SplitLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.testing.JalaliInTehran
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

import java.util.Date

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf

/**
 * Opens the recurrent transaction editor against the real content provider over a fresh database,
 * the same way the transfer editor test does.
 */
@RunWith(RobolectricTestRunner::class)
class NewEditRecurrentTransactionActivityTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"

        private const val DAY = 24L * 60L * 60L * 1000L

        private const val MONTHLY_31_JALALI = "RSCALE=PERSIAN;FREQ=MONTHLY;BYMONTHDAY=31;SKIP=BACKWARD;UNTIL=20260420"
    }

    private lateinit var mResolver: ContentResolver
    private var mWallet = 0L
    private var mCategory = 0L

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(context)
        mResolver = context.contentResolver
        mWallet = insertWallet("Cash")
        mCategory = insertCategory("Groceries")
    }

    @Test
    @Config(sdk = [33])
    fun aNewRecurrenceAsksForTheNotificationPermissionOnce() {
        ActivityScenario.launch<NewEditRecurrentTransactionActivity>(newIntent()).use { scenario ->
            scenario.onActivity { activity ->
                val request = shadowOf(activity).lastRequestedPermission
                assertNotNull(request)
                assertEquals(1, request.requestedPermissions.size)
                assertEquals(Manifest.permission.POST_NOTIFICATIONS, request.requestedPermissions[0])
            }
        }
    }

    @Test
    @Config(sdk = [33])
    fun anEditedRecurrenceDoesNotAskForTheNotificationPermission() {
        val recurrence = insertRecurrentTransaction()
        ActivityScenario.launch<NewEditRecurrentTransactionActivity>(editIntent(recurrence)).use { scenario ->
            scenario.onActivity { activity -> assertNull(shadowOf(activity).lastRequestedPermission) }
        }
    }

    @Test
    @Config(sdk = [33])
    fun aRecreatedNewRecurrenceDoesNotAskAgain() {
        ActivityScenario.launch<NewEditRecurrentTransactionActivity>(newIntent()).use { scenario ->
            scenario.onActivity { activity -> assertNotNull(shadowOf(activity).lastRequestedPermission) }
            scenario.recreate()
            scenario.onActivity { activity -> assertNull(shadowOf(activity).lastRequestedPermission) }
        }
    }

    @Test
    @Config(sdk = [32])
    fun aNewRecurrenceDoesNotAskBeforeAndroid13() {
        ActivityScenario.launch<NewEditRecurrentTransactionActivity>(newIntent()).use { scenario ->
            scenario.onActivity { activity -> assertNull(shadowOf(activity).lastRequestedPermission) }
        }
    }

    @Test
    @Config(sdk = [33])
    fun aSecondNewRecurrenceDoesNotAskAgain() {
        ActivityScenario.launch<NewEditRecurrentTransactionActivity>(newIntent()).use { scenario ->
            scenario.onActivity { activity -> assertNotNull(shadowOf(activity).lastRequestedPermission) }
        }
        ActivityScenario.launch<NewEditRecurrentTransactionActivity>(newIntent()).use { scenario ->
            scenario.onActivity { activity -> assertNull(shadowOf(activity).lastRequestedPermission) }
        }
    }

    private fun insertWallet(name: String): Long {
        val values = ContentValues()
        values.put(Contract.Wallet.NAME, name)
        values.put(Contract.Wallet.ICON, ICON)
        values.put(Contract.Wallet.CURRENCY, "EUR")
        values.put(Contract.Wallet.START_MONEY, 0L)
        values.put(Contract.Wallet.COUNT_IN_TOTAL, true)
        values.put(Contract.Wallet.ARCHIVED, false)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_WALLETS, values)!!)
    }

    private fun insertCategory(name: String): Long {
        val values = ContentValues()
        values.put(Contract.Category.NAME, name)
        values.put(Contract.Category.ICON, ICON)
        values.put(Contract.Category.TYPE, Contract.CategoryType.EXPENSE.value)
        values.put(Contract.Category.SHOW_REPORT, true)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_CATEGORIES, values)!!)
    }

    // the start date is ahead, so the insert writes no occurrence into the transaction table
    private fun insertRecurrentTransaction(): Long {
        val values = ContentValues()
        values.put(Contract.RecurrentTransaction.MONEY, 1000L)
        values.put(Contract.RecurrentTransaction.DESCRIPTION, "Rent")
        values.put(Contract.RecurrentTransaction.CATEGORY_ID, mCategory)
        values.put(Contract.RecurrentTransaction.DIRECTION, Contract.Direction.EXPENSE)
        values.put(Contract.RecurrentTransaction.WALLET_ID, mWallet)
        values.put(Contract.RecurrentTransaction.CONFIRMED, true)
        values.put(Contract.RecurrentTransaction.COUNT_IN_TOTAL, true)
        values.put(Contract.RecurrentTransaction.START_DATE,
                DateUtils.getSQLDateString(Date(System.currentTimeMillis() + 30L * DAY)))
        values.put(Contract.RecurrentTransaction.RULE, "FREQ=MONTHLY")
        return ContentUris.parseId(
                mResolver.insert(DataContentProvider.CONTENT_RECURRENT_TRANSACTIONS, values)!!)
    }

    private fun newIntent(): Intent {
        val intent = Intent(ApplicationProvider.getApplicationContext(),
                NewEditRecurrentTransactionActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)
        return intent
    }

    private fun editIntent(recurrenceId: Long): Intent {
        val intent = Intent(ApplicationProvider.getApplicationContext(),
                NewEditRecurrentTransactionActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.EDIT_ITEM)
        intent.putExtra(NewEditItemActivity.ID, recurrenceId)
        return intent
    }

    @Test
    fun anEditOfTheAmountKeepsAGregorianRepeatWithTheJalaliCalendarChosen() {
        JalaliInTehran.run {
            assertAnEditOfTheAmountKeeps("FREQ=MONTHLY;BYMONTHDAY=22;UNTIL=20260422", "2026-02-22", "2026-03-22")
        }
    }

    @Test
    fun anEditOfTheAmountKeepsAJalaliRepeatWithTheGregorianCalendarChosen() {
        assertAnEditOfTheAmountKeeps(MONTHLY_31_JALALI, "2026-02-19", "2026-03-20")
    }

    @Test
    fun okInTheRepeatDialogMovesARepeatToTheCalendarChosen() {
        val recurrence = insertStartedRepeat(MONTHLY_31_JALALI, "2026-02-19", "2026-03-20")
        ActivityScenario.launch<NewEditRecurrentTransactionActivity>(editIntent(recurrence)).use { scenario ->
            scenario.onActivity { activity ->
                pressInTheRepeatDialog(recurrencePicker(activity), DialogInterface.BUTTON_POSITIVE)
                saveChanges(activity)
            }
        }
        assertEquals(listOf("1000", "FREQ=MONTHLY;BYMONTHDAY=22;UNTIL=20260420", "2025-09-22", "2026-02-19", null),
                storedRepeat(recurrence))
    }

    @Test
    fun cancelInTheRepeatDialogAfterARotationKeepsTheRepeat() {
        JalaliInTehran.run {
            val rule = "FREQ=MONTHLY;BYMONTHDAY=22;UNTIL=20260422"
            val recurrence = insertStartedRepeat(rule, "2026-02-22", "2026-03-22")
            ActivityScenario.launch<NewEditRecurrentTransactionActivity>(editIntent(recurrence)).use { scenario ->
                scenario.onActivity { activity ->
                    recurrencePicker(activity).showPicker()
                    shadowOf(Looper.getMainLooper()).idle()
                }
                scenario.recreate()
                shadowOf(Looper.getMainLooper()).idle()
                scenario.onActivity { activity ->
                    (ShadowDialog.getLatestDialog() as AlertDialog).getButton(DialogInterface.BUTTON_NEGATIVE).performClick()
                    shadowOf(Looper.getMainLooper()).idle()
                    saveChanges(activity)
                }
            }
            assertEquals(listOf("1000", rule, "2025-09-22", "2026-02-22", "2026-03-22"), storedRepeat(recurrence))
        }
    }

    @Test
    fun aMarkedRuleThatNamesNoDayOpens() {
        val recurrence = insertStartedRepeat(MONTHLY_31_JALALI, "2026-02-19", "2026-03-20")
        SplitLedger.database(ApplicationProvider.getApplicationContext()).execSQL(
                "UPDATE recurrent_transactions SET recurrent_transaction_rule = 'RSCALE=PERSIAN;FREQ=MONTHLY'")
        ActivityScenario.launch<NewEditRecurrentTransactionActivity>(editIntent(recurrence)).use { scenario ->
            scenario.onActivity { activity -> assertEquals(RecurrenceSetting.TYPE_DAILY,
                    recurrencePicker(activity).getCurrentSettings()!!.getType()) }
        }
    }

    private fun assertAnEditOfTheAmountKeeps(rule: String, lastOccurrence: String, nextOccurrence: String) {
        val recurrence = insertStartedRepeat(rule, lastOccurrence, nextOccurrence)
        ActivityScenario.launch<NewEditRecurrentTransactionActivity>(editIntent(recurrence)).use { scenario ->
            scenario.onActivity { activity ->
                (activity.supportFragmentManager
                        .findFragmentByTag("NewEditRecurrentTransactionActivity::Tag::MoneyPicker") as MoneyPicker).setMoney(2000L)
                saveChanges(activity)
            }
        }
        assertEquals(listOf("2000", rule, "2025-09-22", lastOccurrence, nextOccurrence), storedRepeat(recurrence))
    }

    private fun insertStartedRepeat(rule: String, lastOccurrence: String, nextOccurrence: String): Long {
        val values = ContentValues()
        values.put(Contract.RecurrentTransaction.MONEY, 1000L)
        values.put(Contract.RecurrentTransaction.DESCRIPTION, "Rent")
        values.put(Contract.RecurrentTransaction.CATEGORY_ID, mCategory)
        values.put(Contract.RecurrentTransaction.DIRECTION, Contract.Direction.EXPENSE)
        values.put(Contract.RecurrentTransaction.WALLET_ID, mWallet)
        values.put(Contract.RecurrentTransaction.CONFIRMED, true)
        values.put(Contract.RecurrentTransaction.COUNT_IN_TOTAL, true)
        values.put(Contract.RecurrentTransaction.START_DATE, "2025-09-22")
        values.put(Contract.RecurrentTransaction.RULE, rule)
        val uri = mResolver.insert(DataContentProvider.CONTENT_RECURRENT_TRANSACTIONS, values)
        val occurrences = ContentValues()
        occurrences.put(Contract.RecurrentTransaction.LAST_OCCURRENCE, lastOccurrence)
        occurrences.put(Contract.RecurrentTransaction.NEXT_OCCURRENCE, nextOccurrence)
        assertEquals(1, mResolver.update(uri!!, occurrences, null, null))
        return ContentUris.parseId(uri)
    }

    private fun storedRepeat(recurrence: Long): List<String?> {
        val projection = arrayOf(Contract.RecurrentTransaction.MONEY, Contract.RecurrentTransaction.RULE,
                Contract.RecurrentTransaction.START_DATE, Contract.RecurrentTransaction.LAST_OCCURRENCE,
                Contract.RecurrentTransaction.NEXT_OCCURRENCE)
        val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_RECURRENT_TRANSACTIONS, recurrence)
        mResolver.query(uri, projection, null, null, null)!!.use { cursor ->
            assertTrue(cursor.moveToFirst())
            return listOf(cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getString(3), cursor.getString(4))
        }
    }

    private fun recurrencePicker(activity: NewEditRecurrentTransactionActivity): RecurrencePicker {
        return activity.supportFragmentManager
                .findFragmentByTag("NewEditRecurrentTransactionActivity::Tag::RecurrencePicker") as RecurrencePicker
    }

    private fun pressInTheRepeatDialog(picker: RecurrencePicker, button: Int) {
        picker.showPicker()
        shadowOf(Looper.getMainLooper()).idle()
        (ShadowDialog.getLatestDialog() as AlertDialog).getButton(button).performClick()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun saveChanges(activity: NewEditRecurrentTransactionActivity) {
        val toolbar = activity.findViewById<Toolbar>(R.id.primary_toolbar)
        toolbar.menu.performIdentifierAction(R.id.action_save_changes, 0)
        assertTrue(activity.isFinishing)
    }
}
