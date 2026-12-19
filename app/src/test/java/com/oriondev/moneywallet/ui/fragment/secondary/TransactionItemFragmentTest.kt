package com.oriondev.moneywallet.ui.fragment.secondary

import android.app.Activity
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.os.Looper
import android.text.TextUtils
import android.view.View
import android.widget.TextView

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.SplitLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.database.TransferContentValuesBuilder
import com.oriondev.moneywallet.ui.activity.BackupListActivity
import com.oriondev.moneywallet.ui.activity.NewEditItemActivity
import com.oriondev.moneywallet.ui.activity.NewEditTransactionActivity
import com.oriondev.moneywallet.ui.fragment.base.DeletedItemScreen
import com.oriondev.moneywallet.ui.fragment.base.SecondaryPanelFragment
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateUtils
import com.oriondev.moneywallet.utils.MoneyFormatter

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowActivity
import org.robolectric.shadows.ShadowDialog

import java.util.Date

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf

/**
 * The delete behind the panel's trash menu item runs on a worker thread. Every case parks that
 * worker behind a latch before the click, so the delete the click submits waits in the worker
 * queue and can neither touch the database nor post anything back until the test counts the latch
 * down. That fixes the order instead of leaving it to timing.
 *
 * The cases pin these things. The row is still stored when the click returns, and the panel is
 * blank once the posted callback runs. A fragment taken off the screen before the callback lands
 * keeps the item it was showing. A panel pointed at a second item before the callback lands keeps
 * that second item and stays on the main layout. The toolbar menu ignores an edit tap while the
 * delete is going, and lets one through when nothing is going. Selecting the very same row again
 * while its delete is in flight leaves the toolbar menu dead, since that row is still doomed.
 * Selecting a second row and then the doomed row again leaves the menu dead too, so the panel
 * cannot queue a second delete of the row already going. The menu comes back on the second row
 * once the delete lands, and the panel keeps that second row. A delete the database refuses
 * reports its error even when the panel has since been pointed at another item.
 *
 * Every parked case releases the worker and waits for a marker inside a finally block, and asserts
 * on the result of that wait after the block, so a case that fails an assertion still reports the
 * assertion it failed.
 *
 * The fragment has no MultiPanelController parent here, so navigateBackSafely does nothing and no
 * panel is closed in any of these cases.
 */
@RunWith(RobolectricTestRunner::class)
class TransactionItemFragmentTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
        private const val TAG_FRAGMENT = "TransactionItemFragmentTest::Fragment"
    }

    private lateinit var mResolver: ContentResolver
    private var mWalletId = 0L
    private var mCategoryId = 0L
    private var mTransactionId = 0L
    private var mSecondTransactionId = 0L

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(context)
        mResolver = context.contentResolver
        mWalletId = insertWallet("Cash")
        mCategoryId = insertCategory()
        mTransactionId = insertTransaction(mWalletId, mCategoryId, "Bread")
        mSecondTransactionId = insertTransaction(mWalletId, mCategoryId, "Milk")
    }

    @Test
    fun theRowGoesAwayOffTheMainThreadAndThePanelBlanksWhenTheCallbackRuns() {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = showTransaction(activity, mTransactionId)
                val fragmentView = fragment.requireView()
                DeletedItemScreen.whileParked(DeletedItemScreen.executorOf(SecondaryPanelFragment::class.java)) {
                    clickDelete(fragment)
                    assertTrue("the row went away inside the click", rowExists(mTransactionId))
                }
                assertFalse("the row was still stored after the callback", rowExists(mTransactionId))
                assertEquals(0L, fragment.itemId)
                assertEquals(View.VISIBLE, fragmentView
                        .findViewById<View>(R.id.empty_screen_secondary_panel_layout).visibility)
            }
        }
    }

    @Test
    fun aFragmentTakenOffTheScreenBeforeTheCallbackKeepsItsItem() {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = showTransaction(activity, mTransactionId)
                DeletedItemScreen.whileParked(DeletedItemScreen.executorOf(SecondaryPanelFragment::class.java)) {
                    clickDelete(fragment)
                    activity.supportFragmentManager
                            .beginTransaction()
                            .remove(fragment)
                            .commitNow()
                }
                assertEquals(mTransactionId, fragment.itemId)
            }
        }
    }

    @Test
    fun aPanelPointedAtAnotherItemBeforeTheCallbackKeepsThatItem() {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = showTransaction(activity, mTransactionId)
                val fragmentView = fragment.requireView()
                DeletedItemScreen.whileParked(DeletedItemScreen.executorOf(SecondaryPanelFragment::class.java)) {
                    clickDelete(fragment)
                    fragment.showItemId(mSecondTransactionId)
                    idleMainLooper()
                }
                assertEquals(mSecondTransactionId, fragment.itemId)
                assertTrue("the second row went away", rowExists(mSecondTransactionId))
                assertFalse("the first row was still stored", rowExists(mTransactionId))
                assertEquals(View.VISIBLE, fragmentView
                        .findViewById<View>(R.id.main_screen_secondary_panel_scroll_view).visibility)
            }
        }
    }

    @Test
    fun theToolbarMenuIgnoresAnEditWhileTheDeleteIsInFlight() {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = showTransaction(activity, mTransactionId)
                val toolbar = fragment.requireView().findViewById<Toolbar>(R.id.secondary_toolbar)
                assertNotNull(toolbar)
                DeletedItemScreen.whileParked(DeletedItemScreen.executorOf(SecondaryPanelFragment::class.java)) {
                    clickDelete(fragment)
                    toolbar.menu.performIdentifierAction(R.id.action_edit_item, 0)
                    idleMainLooper()
                    assertNull("the edit went through while the delete was in flight",
                            shadowOf(activity).nextStartedActivity)
                }
                assertFalse("the row was still stored after the callback", rowExists(mTransactionId))
            }
        }
    }

    @Test
    fun theSameRowSelectedAgainDuringTheDeleteKeepsTheToolbarDead() {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = showTransaction(activity, mTransactionId)
                val toolbar = fragment.requireView().findViewById<Toolbar>(R.id.secondary_toolbar)
                assertNotNull(toolbar)
                DeletedItemScreen.whileParked(DeletedItemScreen.executorOf(SecondaryPanelFragment::class.java)) {
                    clickDelete(fragment)
                    fragment.showItemId(mTransactionId)
                    idleMainLooper()
                    toolbar.menu.performIdentifierAction(R.id.action_edit_item, 0)
                    idleMainLooper()
                    assertNull("the edit went through on the row whose delete was in flight",
                            shadowOf(activity).nextStartedActivity)
                }
                assertFalse("the row was still stored after the callback", rowExists(mTransactionId))
                assertEquals(0L, fragment.itemId)
            }
        }
    }

    @Test
    fun theDoomedRowSelectedAgainAfterAnotherOneKeepsTheToolbarDead() {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = showTransaction(activity, mTransactionId)
                val toolbar = fragment.requireView().findViewById<Toolbar>(R.id.secondary_toolbar)
                assertNotNull(toolbar)
                DeletedItemScreen.whileParked(DeletedItemScreen.executorOf(SecondaryPanelFragment::class.java)) {
                    clickDelete(fragment)
                    fragment.showItemId(mSecondTransactionId)
                    idleMainLooper()
                    fragment.showItemId(mTransactionId)
                    idleMainLooper()
                    toolbar.menu.performIdentifierAction(R.id.action_edit_item, 0)
                    idleMainLooper()
                    assertNull("the edit went through on the row whose delete was in flight",
                            shadowOf(activity).nextStartedActivity)
                }
                assertFalse("the row was still stored after the callback", rowExists(mTransactionId))
                assertEquals(0L, fragment.itemId)
            }
        }
    }

    @Test
    fun theToolbarMenuComesBackOnTheOtherItemOnceTheDeleteLands() {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = showTransaction(activity, mTransactionId)
                val toolbar = fragment.requireView().findViewById<Toolbar>(R.id.secondary_toolbar)
                assertNotNull(toolbar)
                DeletedItemScreen.whileParked(DeletedItemScreen.executorOf(SecondaryPanelFragment::class.java)) {
                    clickDelete(fragment)
                    fragment.showItemId(mSecondTransactionId)
                    idleMainLooper()
                }
                toolbar.menu.performIdentifierAction(R.id.action_edit_item, 0)
                idleMainLooper()
                val started = shadowOf(activity).nextStartedActivity
                assertNotNull("the edit was still ignored after the delete landed", started)
                assertNotNull(started.component)
                assertEquals(NewEditTransactionActivity::class.java.name,
                        started.component!!.className)
                assertEquals(mSecondTransactionId, fragment.itemId)
                assertTrue("the second row went away", rowExists(mSecondTransactionId))
            }
        }
    }

    @Test
    fun aRefusedDeleteIsReportedWhenThePanelHasMovedOn() {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val secondWalletId = insertWallet("Bank")
                val transferId = insertTransfer(mWalletId, secondWalletId)
                val legId = transferFromTransactionId(transferId)
                val fragment = showTransaction(activity, legId)
                DeletedItemScreen.whileParked(DeletedItemScreen.executorOf(SecondaryPanelFragment::class.java)) {
                    clickDelete(fragment)
                    fragment.showItemId(mSecondTransactionId)
                    idleMainLooper()
                }
                assertTrue("the leg of the transfer was deleted", rowExists(legId))
                assertEquals(mSecondTransactionId, fragment.itemId)
                val reported = ShadowDialog.getLatestDialog() as AlertDialog?
                assertNotNull(reported)
                assertEquals("a confirm dialog was put up", 1, ShadowDialog.getShownDialogs().size)
                assertTrue("the error dialog was not showing", reported!!.isShowing)
                val message = reported.findViewById<TextView>(android.R.id.message)
                assertNotNull(message)
                assertEquals(activity.getString(R.string.message_error_delete_transaction_of_transfer),
                        message!!.text.toString())
            }
        }
    }

    @Test
    fun theToolbarMenuOpensTheEditorWhenNoDeleteIsInFlight() {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = showTransaction(activity, mTransactionId)
                val toolbar = fragment.requireView().findViewById<Toolbar>(R.id.secondary_toolbar)
                assertNotNull(toolbar)
                toolbar.menu.performIdentifierAction(R.id.action_edit_item, 0)
                idleMainLooper()
                val started = shadowOf(activity).nextStartedActivity
                assertNotNull("the toolbar menu never reached the fragment", started)
                assertNotNull(started.component)
                assertEquals(NewEditTransactionActivity::class.java.name,
                        started.component!!.className)
            }
        }
    }

    /**
     * RECEIPT is 10000 under Groceries with parts of 2000 in Household and 3000 in Fuel, and a
     * part flagged deleted that is not listed.
     */
    @Test
    fun aSplitRowListsItsPartsAndWhatIsLeftUnderTheMainCategory() {
        val context: Context = ApplicationProvider.getApplicationContext()
        SplitLedger.build(context)
        SplitLedger.database(context).execSQL("UPDATE transaction_splits SET split_note = 'soap' WHERE split_id = 930")
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = showTransaction(activity, SplitLedger.RECEIPT)
                assertEquals(activity.getString(R.string.split_part_with_note, "Household", euro(2000L), "soap") + "\n" +
                        activity.getString(R.string.split_part, "Fuel", euro(3000L)) + "\n" +
                        activity.getString(R.string.split_remainder, "Groceries", euro(10000L - 2000L - 3000L)),
                        awaitSplitText(fragment))
            }
        }
    }

    /** CROSSED holds a Salary part on an expense, which no total counts. */
    @Test
    fun invalidPartsAreListedWithALineSayingTheyAreNotCounted() {
        SplitLedger.build(ApplicationProvider.getApplicationContext())
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = showTransaction(activity, SplitLedger.CROSSED)
                assertEquals(activity.getString(R.string.split_part, "Salary", euro(500L)) + "\n" +
                        activity.getString(R.string.split_not_counted), awaitSplitText(fragment))
            }
        }
    }

    /**
     * Coming back to the foreground, the loader hands the fragment the same parts cursor it
     * already read to the end, the way it does when the user backs out of the editor.
     */
    @Test
    fun thePartsStayListedWhenTheScreenComesBackToTheForeground() {
        SplitLedger.build(ApplicationProvider.getApplicationContext())
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            val shown = arrayOfNulls<String>(1)
            scenario.onActivity { activity -> shown[0] = awaitSplitText(showTransaction(activity, SplitLedger.RECEIPT)) }
            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.moveToState(Lifecycle.State.RESUMED)
            scenario.onActivity { activity ->
                idleMainLooper()
                val fragment = activity.supportFragmentManager.findFragmentByTag(TAG_FRAGMENT) as TransactionItemFragment?
                assertNotNull(fragment)
                val split = fragment!!.requireView().findViewById<TextView>(R.id.split_text_view)
                assertEquals(View.VISIBLE, split.visibility)
                assertEquals(shown[0], split.text.toString())
            }
        }
    }

    @Test
    fun aSavedCopyIsShownInThePanel() {
        val copyId = insertTransaction(mWalletId, mCategoryId, "Bread", 4300L, daysAgo(3))
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = showTransaction(activity, mTransactionId)
                assertEquals(money(1250L), awaitMoneyText(fragment))
                val originalDate = dateTimeText(fragment)
                val started = clickDuplicate(activity, fragment)
                shadowOf(activity).receiveResult(started.intent, Activity.RESULT_OK, copyResult(copyId))
                idleMainLooper()
                assertEquals(copyId, fragment.itemId)
                assertEquals(money(4300L), awaitMoneyText(fragment))
                assertNotEquals(originalDate, dateTimeText(fragment))
            }
        }
    }

    @Test
    fun aCanceledCopyLeavesTheOriginalInThePanel() {
        val copyId = insertTransaction(mWalletId, mCategoryId, "Bread", 4300L, daysAgo(3))
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = showTransaction(activity, mTransactionId)
                assertEquals(money(1250L), awaitMoneyText(fragment))
                val originalDate = dateTimeText(fragment)
                val started = clickDuplicate(activity, fragment)
                shadowOf(activity).receiveResult(started.intent, Activity.RESULT_CANCELED, null)
                idleMainLooper()
                assertEquals(mTransactionId, fragment.itemId)
                assertEquals(money(1250L), awaitMoneyText(fragment))
                assertEquals(originalDate, dateTimeText(fragment))
                assertTrue("the second row went away", rowExists(copyId))
            }
        }
    }

    @Test
    fun aCopySavedWhileTheScreenIsRecreatedIsShownInThePanel() {
        val copyId = insertTransaction(mWalletId, mCategoryId, "Bread", 4300L, daysAgo(3))
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            val requestCode = IntArray(1)
            scenario.onActivity { activity ->
                val fragment = showTransaction(activity, mTransactionId)
                assertEquals(money(1250L), awaitMoneyText(fragment))
                requestCode[0] = clickDuplicate(activity, fragment).requestCode
            }
            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.recreate()
            scenario.moveToState(Lifecycle.State.STARTED)
            scenario.onActivity { activity ->
                assertEquals(Lifecycle.State.STARTED, activity.lifecycle.currentState)
                assertTrue("the result did not reach the recreated screen", activity.activityResultRegistry
                        .dispatchResult(requestCode[0], Activity.RESULT_OK, copyResult(copyId)))
            }
            scenario.moveToState(Lifecycle.State.RESUMED)
            scenario.onActivity { activity ->
                idleMainLooper()
                val fragment = activity.supportFragmentManager.findFragmentByTag(TAG_FRAGMENT) as TransactionItemFragment?
                assertNotNull(fragment)
                assertEquals(copyId, fragment!!.itemId)
                assertEquals(money(4300L), awaitMoneyText(fragment))
            }
        }
    }

    @Test
    fun eachLegOfATransferNamesTheWalletOnItsOtherSide() {
        val bankId = insertWallet("Bank")
        val transferId = insertTransfer(mWalletId, bankId)
        val fromId = transferLegId(transferId, Contract.Transfer.TRANSACTION_FROM_ID)
        val toId = transferLegId(transferId, Contract.Transfer.TRANSACTION_TO_ID)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val from = showTransaction(activity, fromId)
                awaitMoneyText(from)
                assertEquals("Transfer to Bank", categoryText(from))
                val to = showTransaction(activity, toId)
                awaitMoneyText(to)
                assertEquals("Transfer from Cash", categoryText(to))
                val plain = showTransaction(activity, mTransactionId)
                awaitMoneyText(plain)
                assertEquals("Groceries", categoryText(plain))
            }
        }
    }

    @Test
    fun aLegNamesItsSideInTheTransferAndNotTheDirectionItStores() {
        val bankId = insertWallet("Bank")
        val transferId = insertTransfer(mWalletId, bankId)
        val fromId = transferLegId(transferId, Contract.Transfer.TRANSACTION_FROM_ID)
        val toId = transferLegId(transferId, Contract.Transfer.TRANSACTION_TO_ID)
        val context: Context = ApplicationProvider.getApplicationContext()
        SplitLedger.database(context).execSQL("UPDATE transactions SET transaction_direction = " +
                Contract.Direction.INCOME + " WHERE transaction_id = " + fromId)
        SplitLedger.database(context).execSQL("UPDATE transactions SET transaction_direction = " +
                Contract.Direction.EXPENSE + " WHERE transaction_id = " + toId)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val from = showTransaction(activity, fromId)
                awaitMoneyText(from)
                assertEquals("Transfer to Bank", categoryText(from))
                val to = showTransaction(activity, toId)
                awaitMoneyText(to)
                assertEquals("Transfer from Cash", categoryText(to))
            }
        }
    }

    /** The parts and the row come back through two loaders, so this waits for the line to fill. */
    private fun awaitSplitText(fragment: TransactionItemFragment): String {
        val split = fragment.requireView().findViewById<TextView>(R.id.split_text_view)
        var i = 0
        while (i < 200 && split.visibility != View.VISIBLE) {
            idleMainLooper()
            try {
                Thread.sleep(25)
            } catch (e: InterruptedException) {
                throw AssertionError(e)
            }
            i++
        }
        assertEquals("the parts never showed", View.VISIBLE, split.visibility)
        return split.text.toString()
    }

    private fun euro(money: Long): String {
        return MoneyFormatter.getInstance().getNotTintedString(CurrencyManager.getCurrency("EUR"), money)
    }

    private fun awaitMoneyText(fragment: TransactionItemFragment): String {
        val money = fragment.requireView().findViewById<TextView>(R.id.money_text_view)
        var i = 0
        while (i < 200 && TextUtils.isEmpty(money.text)) {
            idleMainLooper()
            try {
                Thread.sleep(25)
            } catch (e: InterruptedException) {
                throw AssertionError(e)
            }
            i++
        }
        assertFalse("the row never showed", TextUtils.isEmpty(money.text))
        return money.text.toString()
    }

    private fun categoryText(fragment: TransactionItemFragment): String {
        val category = fragment.requireView().findViewById<TextView>(R.id.category_text_view)
        return category.text.toString()
    }

    private fun dateTimeText(fragment: TransactionItemFragment): String {
        val dateTime = fragment.requireView().findViewById<TextView>(R.id.date_time_text_view)
        return dateTime.text.toString()
    }

    private fun clickDuplicate(activity: FragmentActivity, fragment: TransactionItemFragment): ShadowActivity.IntentForResult {
        val toolbar = fragment.requireView().findViewById<Toolbar>(R.id.secondary_toolbar)
        assertNotNull(toolbar)
        val duplicate = toolbar.menu.findItem(R.id.action_duplicate_item)
        assertNotNull(duplicate)
        assertTrue("the copy was not offered", duplicate.isVisible)
        fragment.onMenuItemClick(duplicate)
        idleMainLooper()
        val started = shadowOf(activity).nextStartedActivityForResult
        assertNotNull("the editor was not started", started)
        assertTrue("the editor was not started for a result", started.requestCode >= 0)
        assertNotNull(started.intent.component)
        assertEquals(NewEditTransactionActivity::class.java.name, started.intent.component!!.className)
        assertEquals(NewEditItemActivity.Mode.NEW_ITEM, started.intent.getSerializableExtra(NewEditItemActivity.MODE))
        assertEquals(mTransactionId, started.intent.getLongExtra(NewEditTransactionActivity.DUPLICATE_ID, 0L))
        return started
    }

    private fun copyResult(copyId: Long): Intent {
        val data = Intent()
        data.putExtra(NewEditItemActivity.ID, copyId)
        return data
    }

    private fun money(money: Long): String {
        return MoneyFormatter.getInstance().getNotTintedString(CurrencyManager.getCurrency("EUR"), money,
                MoneyFormatter.CurrencyMode.ALWAYS_HIDDEN)
    }

    private fun daysAgo(days: Int): Date {
        return Date(System.currentTimeMillis() - days * 24L * 60L * 60L * 1000L)
    }

    private fun idleMainLooper() {
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun showTransaction(activity: FragmentActivity, transactionId: Long): TransactionItemFragment {
        val fragment = TransactionItemFragment()
        activity.supportFragmentManager
                .beginTransaction()
                .add(android.R.id.content, fragment, TAG_FRAGMENT)
                .commitNow()
        fragment.showItemId(transactionId)
        idleMainLooper()
        return fragment
    }

    private fun clickDelete(fragment: TransactionItemFragment) {
        val toolbar = fragment.requireView().findViewById<Toolbar>(R.id.secondary_toolbar)
        assertNotNull(toolbar)
        val delete = toolbar.menu.findItem(R.id.action_delete_item)
        assertNotNull(delete)
        fragment.onMenuItemClick(delete)
        idleMainLooper()
    }

    private fun rowExists(transactionId: Long): Boolean {
        val cursor: Cursor? = mResolver.query(
                ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSACTIONS, transactionId),
                arrayOf("*"), null, null, null)
        if (cursor == null) {
            return false
        }
        val exists = cursor.moveToFirst()
        cursor.close()
        return exists
    }

    /**
     * Reads the id of the transaction the transfer takes the money from. The transfer query
     * exposes it as Contract.Transfer.TRANSACTION_FROM_ID, so no guess about which of the
     * transfer type transactions belongs to this transfer is needed.
     */
    private fun transferFromTransactionId(transferId: Long): Long {
        val cursor: Cursor? = mResolver.query(
                ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSFERS, transferId),
                arrayOf(Contract.Transfer.TRANSACTION_FROM_ID), null, null, null)
        assertNotNull(cursor)
        assertTrue("the transfer row was not stored", cursor!!.moveToFirst())
        val transactionId = cursor.getLong(
                cursor.getColumnIndex(Contract.Transfer.TRANSACTION_FROM_ID))
        cursor.close()
        return transactionId
    }

    private fun transferLegId(transferId: Long, column: String): Long {
        val cursor: Cursor? = mResolver.query(
                ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSFERS, transferId),
                arrayOf(column), null, null, null)
        assertNotNull(cursor)
        assertTrue("the transfer row was not stored", cursor!!.moveToFirst())
        val transactionId = cursor.getLong(0)
        cursor.close()
        return transactionId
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

    private fun insertCategory(): Long {
        val values = ContentValues()
        values.put(Contract.Category.NAME, "Groceries")
        values.put(Contract.Category.ICON, ICON)
        values.put(Contract.Category.TYPE, Contract.CategoryType.EXPENSE.value)
        values.put(Contract.Category.SHOW_REPORT, true)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_CATEGORIES, values)!!)
    }

    private fun insertTransaction(walletId: Long, categoryId: Long, description: String): Long {
        return insertTransaction(walletId, categoryId, description, 1250L, Date())
    }

    private fun insertTransaction(walletId: Long, categoryId: Long, description: String, money: Long, date: Date): Long {
        val values = ContentValues()
        values.put(Contract.Transaction.MONEY, money)
        values.put(Contract.Transaction.DATE, DateUtils.getSQLDateTimeString(date))
        values.put(Contract.Transaction.DESCRIPTION, description)
        values.put(Contract.Transaction.CATEGORY_ID, categoryId)
        values.put(Contract.Transaction.DIRECTION, Contract.Direction.EXPENSE)
        values.put(Contract.Transaction.TYPE, NewEditTransactionActivity.TYPE_STANDARD)
        values.put(Contract.Transaction.WALLET_ID, walletId)
        values.put(Contract.Transaction.CONFIRMED, true)
        values.put(Contract.Transaction.COUNT_IN_TOTAL, true)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_TRANSACTIONS, values)!!)
    }

    /**
     * Inserts a transfer the same way the editor does, through the builder that owns the column
     * set. The tax amount has to be written even when it is zero, since insertTransfer reads it
     * as a long to decide whether a tax transaction is needed.
     */
    private fun insertTransfer(fromWalletId: Long, toWalletId: Long): Long {
        val values = TransferContentValuesBuilder()
                .description("Move")
                .date(DateUtils.getSQLDateTimeString(Date()))
                .fromWalletId(fromWalletId)
                .toWalletId(toWalletId)
                .taxWalletId(fromWalletId)
                .fromMoney(500L)
                .toMoney(500L)
                .taxMoney(0L)
                .note("")
                .confirmed(true)
                .countInTotal(true)
                .build()
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_TRANSFERS, values)!!)
    }
}
