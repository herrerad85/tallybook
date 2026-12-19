package com.oriondev.moneywallet.ui.fragment.secondary

import android.app.Notification
import android.app.NotificationManager
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.os.Looper
import android.view.View
import android.widget.TextView

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar
import androidx.core.app.JobIntentService
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.fragment.app.FragmentActivity
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.service.RecurrenceHandlerIntentService
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.database.TransferContentValuesBuilder
import com.oriondev.moneywallet.ui.activity.BackupListActivity
import com.oriondev.moneywallet.ui.fragment.base.DeletedItemScreen
import com.oriondev.moneywallet.ui.fragment.base.SecondaryPanelFragment
import com.oriondev.moneywallet.ui.notification.NotificationContract
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowAlarmManager
import org.robolectric.shadows.ShadowDialog
import org.robolectric.util.ReflectionHelpers

import java.util.ArrayList
import java.util.Date

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf

/**
 * The wallet detail panel shows the group a wallet belongs to, and draws no row at all for a
 * wallet in no group, the same way it treats the note.
 */
@RunWith(RobolectricTestRunner::class)
class WalletItemFragmentTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
        private const val TAG_FRAGMENT = "WalletItemFragmentTest::Fragment"

        private const val DAY = 24L * 60L * 60L * 1000L
    }

    private lateinit var mContext: Context
    private lateinit var mResolver: ContentResolver

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        mResolver = mContext.contentResolver
    }

    @Test
    fun aWalletInAGroupShowsTheGroup() {
        val wallet = insertWallet("Checking", "Savings")
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val group = showWallet(activity, wallet)
                assertEquals(View.VISIBLE, group.visibility)
                assertEquals("Savings", group.text.toString())
            }
        }
    }

    @Test
    fun aWalletInNoGroupDrawsNoGroupRow() {
        val wallet = insertWallet("Checking", null)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val group = showWallet(activity, wallet)
                assertEquals(View.GONE, group.visibility)
            }
        }
    }

    @Test
    fun aPanelReusedForAGroupedWalletShowsTheRowItHidForTheLastOne() {
        val ungrouped = insertWallet("Checking", null)
        val grouped = insertWallet("Brokerage", "Savings")
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = addPanel(activity)
                assertEquals(View.GONE, loadWallet(fragment, ungrouped).visibility)
                val group = loadWallet(fragment, grouped)
                assertEquals(View.VISIBLE, group.visibility)
                assertEquals("Savings", group.text.toString())
            }
        }
    }

    @Test
    fun deletingAWalletWithAHeldRecurrentTransferClearsTheRateNotification() {
        val dollars = insertWallet("Dollars", "USD", null)
        val euros = insertWallet("Euros", "EUR", null)
        insertHeldRecurrentTransfer(dollars, euros)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = addPanel(activity)
                loadWallet(fragment, dollars)
                clearRecurrenceSchedule()
                postNeedsRateNotification()
                DeletedItemScreen.whileParked(DeletedItemScreen.executorOf(SecondaryPanelFragment::class.java)) {
                    clickDeleteAndConfirm(fragment)
                }
                assertEquals(0, countRecurrentTransfers())
                assertNull(needsRateNotification())
                assertEquals(0L, fragment.itemId)
            }
        }
    }

    @Test
    fun aWalletDeletedAfterThePanelLostItsViewStillClearsTheRateNotification() {
        val dollars = insertWallet("Dollars", "USD", null)
        val euros = insertWallet("Euros", "EUR", null)
        insertHeldRecurrentTransfer(dollars, euros)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = addPanel(activity)
                loadWallet(fragment, dollars)
                clearRecurrenceSchedule()
                postNeedsRateNotification()
                val release = DeletedItemScreen.parkWorker(DeletedItemScreen.executorOf(SecondaryPanelFragment::class.java))
                val reached: Boolean
                try {
                    clickDeleteAndConfirm(fragment)
                } finally {
                    release.countDown()
                    reached = DeletedItemScreen.awaitWorker(DeletedItemScreen.executorOf(SecondaryPanelFragment::class.java))
                }
                assertTrue("the delete worker did not reach the marker within 5 seconds", reached)
                activity.supportFragmentManager
                        .beginTransaction()
                        .remove(fragment)
                        .commitNow()
                assertNull(fragment.view)
                idleMainLooper()
                assertEquals(dollars, fragment.itemId)
                assertEquals(0, countRecurrentTransfers())
                assertNull(needsRateNotification())
            }
        }
    }

    @Test
    fun aSecondHeldTransferOnOtherWalletsKeepsTheRateNotificationAfterAWalletDelete() {
        val dollars = insertWallet("Dollars", "USD", null)
        val euros = insertWallet("Euros", "EUR", null)
        val pounds = insertWallet("Pounds", "GBP", null)
        val yen = insertWallet("Yen", "JPY", null)
        insertHeldRecurrentTransfer(dollars, euros)
        insertHeldRecurrentTransfer(pounds, yen)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = addPanel(activity)
                loadWallet(fragment, dollars)
                clearRecurrenceSchedule()
                postNeedsRateNotification()
                DeletedItemScreen.whileParked(DeletedItemScreen.executorOf(SecondaryPanelFragment::class.java)) {
                    clickDeleteAndConfirm(fragment)
                }
                assertEquals(1, countRecurrentTransfers())
                assertNotNull(needsRateNotification())
                assertEquals(1, recurrenceJobs().size)
            }
        }
    }

    @Test
    fun aWalletDeletedAfterThePanelIsRemovedBeforeTheWorkerRunsStillClearsTheRateNotification() {
        val dollars = insertWallet("Dollars", "USD", null)
        val euros = insertWallet("Euros", "EUR", null)
        insertHeldRecurrentTransfer(dollars, euros)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = addPanel(activity)
                loadWallet(fragment, dollars)
                clearRecurrenceSchedule()
                postNeedsRateNotification()
                DeletedItemScreen.whileParked(DeletedItemScreen.executorOf(SecondaryPanelFragment::class.java)) {
                    clickDeleteAndConfirm(fragment)
                    activity.supportFragmentManager
                            .beginTransaction()
                            .remove(fragment)
                            .commitNow()
                    assertNull(fragment.context)
                }
                assertEquals(0, countRecurrentTransfers())
                assertNull(needsRateNotification())
            }
        }
    }

    @Test
    fun aRefusedWalletDeleteLeavesTheRateNotification() {
        val dollars = insertWallet("Dollars", "USD", null)
        val euros = insertWallet("Euros", "EUR", null)
        insertHeldRecurrentTransfer(dollars, euros)
        insertTransfer(dollars, euros)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = addPanel(activity)
                loadWallet(fragment, dollars)
                clearRecurrenceSchedule()
                postNeedsRateNotification()
                var confirm: AlertDialog? = null
                DeletedItemScreen.whileParked(DeletedItemScreen.executorOf(SecondaryPanelFragment::class.java)) {
                    confirm = clickDeleteAndConfirm(fragment)
                }
                assertEquals(1, countRecurrentTransfers())
                assertNotNull(needsRateNotification())
                assertTrue(recurrenceJobs().isEmpty())
                assertEquals(dollars, fragment.itemId)
                val reported = ShadowDialog.getLatestDialog() as AlertDialog?
                assertNotNull(reported)
                assertNotSame(confirm!!, reported)
                val message = reported!!.findViewById<TextView>(android.R.id.message)
                assertNotNull(message)
                assertEquals(activity.getString(R.string.message_error_delete_wallet_of_transfer),
                        message!!.text.toString())
            }
        }
    }

    private fun showWallet(activity: FragmentActivity, walletId: Long): TextView {
        return loadWallet(addPanel(activity), walletId)
    }

    private fun addPanel(activity: FragmentActivity): WalletItemFragment {
        val fragment = WalletItemFragment()
        activity.supportFragmentManager
                .beginTransaction()
                .add(android.R.id.content, fragment, TAG_FRAGMENT)
                .commitNow()
        return fragment
    }

    private fun loadWallet(fragment: WalletItemFragment, walletId: Long): TextView {
        fragment.showItemId(walletId)
        // the query runs on a background thread, and the wheel goes away only once its result lands
        val wheel = fragment.view!!.findViewById<View>(R.id.secondary_panel_progress_wheel)
        var i = 0
        while (i < 200 && wheel.visibility != View.GONE) {
            shadowOf(Looper.getMainLooper()).idle()
            try {
                Thread.sleep(25)
            } catch (e: InterruptedException) {
                throw AssertionError(e)
            }
            i++
        }
        assertEquals("the wallet never loaded", View.GONE, wheel.visibility)
        return fragment.view!!.findViewById(R.id.group_text_view)
    }

    private fun clickDeleteAndConfirm(fragment: WalletItemFragment): AlertDialog {
        val toolbar = fragment.requireView().findViewById<Toolbar>(R.id.secondary_toolbar)
        assertNotNull(toolbar)
        val delete = toolbar.menu.findItem(R.id.action_delete_item)
        assertNotNull(delete)
        fragment.onMenuItemClick(delete)
        val dialog = ShadowDialog.getLatestDialog() as AlertDialog?
        assertNotNull(dialog)
        dialog!!.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idleMainLooper()
        return dialog
    }

    private fun idleMainLooper() {
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun clearRecurrenceSchedule() {
        ReflectionHelpers.getStaticField<MutableMap<*, *>>(JobIntentService::class.java, "sClassWorkEnqueuer").clear()
        (mContext.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler).cancelAll()
        ShadowAlarmManager.reset()
    }

    private fun recurrenceJobs(): List<JobInfo> {
        val jobs: MutableList<JobInfo> = ArrayList()
        for (job in (mContext.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler).allPendingJobs) {
            if (RecurrenceHandlerIntentService::class.java.name == job.service.className) {
                jobs.add(job)
            }
        }
        return jobs
    }

    private fun postNeedsRateNotification() {
        NotificationManagerCompat.from(mContext).notify(NotificationContract.NOTIFICATION_ID_RECURRENCE_NEEDS_RATE,
                NotificationCompat.Builder(mContext, NotificationContract.NOTIFICATION_CHANNEL_RECURRENCE)
                        .setSmallIcon(R.drawable.ic_notification)
                        .setContentTitle(mContext.getString(R.string.notification_title_recurrence_needs_rate))
                        .build())
        assertNotNull(needsRateNotification())
    }

    private fun needsRateNotification(): Notification? {
        val manager = mContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return shadowOf(manager).getNotification(NotificationContract.NOTIFICATION_ID_RECURRENCE_NEEDS_RATE)
    }

    private fun countRecurrentTransfers(): Int {
        val cursor: Cursor? = mResolver.query(DataContentProvider.CONTENT_RECURRENT_TRANSFERS, null, null, null, null)
        assertNotNull(cursor)
        try {
            return cursor!!.count
        } finally {
            cursor!!.close()
        }
    }

    private fun insertHeldRecurrentTransfer(from: Long, to: Long) {
        val values = ContentValues()
        values.put(Contract.RecurrentTransfer.DESCRIPTION, "Savings")
        values.put(Contract.RecurrentTransfer.WALLET_FROM_ID, from)
        values.put(Contract.RecurrentTransfer.WALLET_TO_ID, to)
        values.put(Contract.RecurrentTransfer.MONEY_FROM, 1000L)
        values.put(Contract.RecurrentTransfer.MONEY_TO, 0L)
        values.put(Contract.RecurrentTransfer.MONEY_TAX, 0L)
        values.put(Contract.RecurrentTransfer.CONFIRMED, true)
        values.put(Contract.RecurrentTransfer.COUNT_IN_TOTAL, true)
        values.put(Contract.RecurrentTransfer.START_DATE, DateUtils.getSQLDateString(Date(System.currentTimeMillis() + 30 * DAY)))
        values.put(Contract.RecurrentTransfer.RULE, "FREQ=DAILY")
        val id = ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_RECURRENT_TRANSFERS, values)!!)
        val pointer = DateUtils.getSQLDateString(Date(System.currentTimeMillis() - 3 * DAY))
        val pointers = ContentValues()
        pointers.put(Contract.RecurrentTransfer.LAST_OCCURRENCE, pointer)
        pointers.put(Contract.RecurrentTransfer.NEXT_OCCURRENCE, pointer)
        assertEquals(1, mResolver.update(ContentUris.withAppendedId(DataContentProvider.CONTENT_RECURRENT_TRANSFERS, id), pointers, null, null))
    }

    private fun insertTransfer(fromWalletId: Long, toWalletId: Long) {
        val values = TransferContentValuesBuilder()
                .description("Move")
                .date(DateUtils.getSQLDateTimeString(Date()))
                .fromWalletId(fromWalletId)
                .toWalletId(toWalletId)
                .taxWalletId(fromWalletId)
                .fromMoney(500L)
                .toMoney(460L)
                .taxMoney(0L)
                .note("")
                .confirmed(true)
                .countInTotal(true)
                .build()
        mResolver.insert(DataContentProvider.CONTENT_TRANSFERS, values)
    }

    private fun insertWallet(name: String, group: String?): Long {
        return insertWallet(name, "EUR", group)
    }

    private fun insertWallet(name: String, currency: String, group: String?): Long {
        val values = ContentValues()
        values.put(Contract.Wallet.NAME, name)
        values.put(Contract.Wallet.ICON, ICON)
        values.put(Contract.Wallet.CURRENCY, currency)
        values.put(Contract.Wallet.START_MONEY, 0L)
        values.put(Contract.Wallet.COUNT_IN_TOTAL, true)
        values.put(Contract.Wallet.ARCHIVED, false)
        values.put(Contract.Wallet.GROUP, group)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_WALLETS, values)!!)
    }
}
