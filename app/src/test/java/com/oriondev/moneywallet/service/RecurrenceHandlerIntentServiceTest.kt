package com.oriondev.moneywallet.service

import android.app.Notification
import android.app.NotificationManager
import android.app.job.JobScheduler
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri

import androidx.core.app.JobIntentService
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.LockMode
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.SQLDatabaseImporter
import com.oriondev.moneywallet.storage.database.SQLiteDataException
import com.oriondev.moneywallet.storage.database.SplitLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.database.backup.DefaultBackupExporter
import com.oriondev.moneywallet.storage.database.backup.DefaultBackupImporter
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.testing.JalaliInTehran
import com.oriondev.moneywallet.ui.notification.NotificationContract
import com.oriondev.moneywallet.utils.DateUtils

import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowNotificationManager
import org.robolectric.util.ReflectionHelpers

import java.io.File
import java.util.ArrayList
import java.util.Calendar
import java.util.Date
import java.util.zip.ZipFile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf

/**
 * Runs the recurrence task against the real content provider over a fresh database. The provider
 * insert posts every row a recurrence has due when it is saved and moves its pointer past today,
 * so each recurrence here starts in the future and has its pointer moved back afterwards, which
 * is the state the task finds when a row comes due after the save.
 */
@RunWith(RobolectricTestRunner::class)
class RecurrenceHandlerIntentServiceTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"

        private const val DAY = 24L * 60L * 60L * 1000L

        private const val MONTHLY_31_JALALI = "RSCALE=PERSIAN;FREQ=MONTHLY;BYMONTHDAY=31;SKIP=BACKWARD"
    }

    private lateinit var mContext: Context
    private lateinit var mResolver: ContentResolver
    private lateinit var mNotifications: ShadowNotificationManager
    private var mWalletA: Long = 0
    private var mWalletB: Long = 0
    private var mCategory: Long = 0

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        mResolver = mContext.contentResolver
        PreferenceManager.setCurrentLockMode(LockMode.NONE)
        val manager = mContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancelAll()
        mNotifications = shadowOf(manager)
        mWalletA = insertWallet("A")
        mWalletB = insertWallet("B")
        mCategory = insertCategory("Groceries")
    }

    @After
    fun tearDown() {
        PreferenceManager.setCurrentLockMode(LockMode.NONE)
        (mContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancelAll()
    }

    @Test
    fun oneDueTransactionNotifiesOnceWithItsDescription() {
        makeDue(insertRecurrentTransaction("Rent"), 5, true)
        runTask()
        assertEquals(1, mNotifications.allNotifications.size)
        val notification = recurrenceNotification()
        assertEquals(NotificationContract.NOTIFICATION_CHANNEL_RECURRENCE, notification.channelId)
        assertEquals(NotificationManager.IMPORTANCE_LOW, (mContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .getNotificationChannel(NotificationContract.NOTIFICATION_CHANNEL_RECURRENCE).importance)
        assertEquals(mContext.getString(R.string.notification_title_recurrence_added), title(notification))
        assertEquals("Rent", text(notification))
    }

    @Test
    fun aDueTransactionWithoutDescriptionShowsItsCategory() {
        makeDue(insertRecurrentTransaction(""), 5, true)
        runTask()
        assertEquals("Groceries", text(recurrenceNotification()))
    }

    @Test
    fun aDueTransferWithoutDescriptionShowsItsWallets() {
        makeDue(insertRecurrentTransfer(""), 5, false)
        runTask()
        val notification = recurrenceNotification()
        assertEquals(mContext.getString(R.string.notification_title_recurrence_added), title(notification))
        assertEquals("Transfer: A -> B", text(notification))
    }

    @Test
    fun twoDueRowsInOneRunShowTheCountAndNoLabel() {
        // weekly from ten days back is due ten and three days ago
        makeDue(insertRecurrentTransaction("Rent", "FREQ=WEEKLY"), 10, true)
        runTask()
        val notification = recurrenceNotification()
        assertEquals(plural(2), title(notification))
        assertNull(text(notification))
    }

    @Test
    fun aSecondRunAddsToTheNotificationStillShowing() {
        makeDue(insertRecurrentTransaction("Rent"), 5, true)
        runTask()
        assertEquals("Rent", text(recurrenceNotification()))
        makeDue(insertRecurrentTransaction("Gym"), 5, true)
        runTask()
        assertEquals(1, mNotifications.allNotifications.size)
        val notification = recurrenceNotification()
        assertEquals(plural(2), title(notification))
        assertNull(text(notification))
        makeDue(insertRecurrentTransaction("Phone"), 5, true)
        runTask()
        assertEquals(plural(3), title(recurrenceNotification()))
    }

    @Test
    fun oneServiceRunTwiceCountsOnlyWhatEachRunPosted() {
        // the system reuses one service instance for every piece of queued work
        val service = Robolectric.buildService(RecurrenceHandlerIntentService::class.java).create().get()
        makeDue(insertRecurrentTransaction("Rent"), 5, true)
        ReflectionHelpers.callInstanceMethod<Any>(service, "onHandleWork", ReflectionHelpers.ClassParameter.from(Intent::class.java, Intent()))
        val before = recurrenceNotification()
        assertEquals("Rent", text(before))
        ReflectionHelpers.callInstanceMethod<Any>(service, "onHandleWork", ReflectionHelpers.ClassParameter.from(Intent::class.java, Intent()))
        assertSame(before, recurrenceNotification())
    }

    @Test
    fun theLockHidesTheLabel() {
        PreferenceManager.setCurrentLockMode(LockMode.PIN)
        makeDue(insertRecurrentTransaction("Rent"), 5, true)
        runTask()
        val notification = recurrenceNotification()
        assertEquals(mContext.getString(R.string.notification_title_recurrence_added), title(notification))
        assertNull(text(notification))
    }

    @Test
    fun withoutTheLockThePublicVersionCarriesNoLabel() {
        makeDue(insertRecurrentTransaction("Rent"), 5, true)
        runTask()
        val notification = recurrenceNotification()
        assertEquals(Notification.VISIBILITY_PRIVATE, notification.visibility)
        assertNotNull(notification.publicVersion)
        assertEquals(mContext.getString(R.string.notification_title_recurrence_added), title(notification.publicVersion))
        assertNull(text(notification.publicVersion))
    }

    @Test
    fun nothingDueLeavesTheNotificationAlone() {
        runTask()
        assertTrue(mNotifications.allNotifications.isEmpty())
        makeDue(insertRecurrentTransaction("Rent"), 5, true)
        runTask()
        val before = recurrenceNotification()
        runTask()
        assertSame(before, recurrenceNotification())
        assertEquals(1, mNotifications.allNotifications.size)
    }

    @Test
    fun aDueBudgetPeriodAlonePostsNoNotification() {
        val start = DateUtils.getSQLDateString(Date(System.currentTimeMillis() - 70L * DAY))
        val end = DateUtils.getSQLDateString(Date(System.currentTimeMillis() - 40L * DAY))
        val values = ContentValues()
        values.put(Contract.Budget.TYPE, Contract.BudgetType.EXPENSES.value)
        values.put(Contract.Budget.MONEY, 100000L)
        values.put(Contract.Budget.WALLET_IDS, "<" + mWalletA + ">")
        values.put(Contract.Budget.START_DATE, start)
        values.put(Contract.Budget.END_DATE, end)
        values.put(Contract.Budget.RULE, "FREQ=MONTHLY")
        values.put(Contract.Budget.RULE_START, start)
        mResolver.insert(DataContentProvider.CONTENT_BUDGETS, values)
        val before = countRows(DataContentProvider.CONTENT_BUDGETS)
        runTask()
        // the run did open a period, so the silence is not a run that did nothing
        assertTrue(countRows(DataContentProvider.CONTENT_BUDGETS) > before)
        assertTrue(mNotifications.allNotifications.isEmpty())
    }

    @Test
    fun aDueTransferThatNeedsARateIsHeldAndNotified() {
        val dollars = insertWallet("Dollars", "USD")
        val euros = insertWallet("Euros", "EUR")
        val id = insertRecurrentTransfer("Savings", dollars, euros, 1000L, 0L, "FREQ=DAILY")
        makeDue(id, 3, false)
        val last = readString(recurrentTransferUri(id), Contract.RecurrentTransfer.LAST_OCCURRENCE)
        val next = readString(recurrentTransferUri(id), Contract.RecurrentTransfer.NEXT_OCCURRENCE)
        val before = countRows(DataContentProvider.CONTENT_TRANSFERS)
        runTask()
        assertEquals(before, countRows(DataContentProvider.CONTENT_TRANSFERS))
        assertTrue(postedTransfers(dollars).isEmpty())
        assertEquals(last, readString(recurrentTransferUri(id), Contract.RecurrentTransfer.LAST_OCCURRENCE))
        assertEquals(next, readString(recurrentTransferUri(id), Contract.RecurrentTransfer.NEXT_OCCURRENCE))
        assertNull(mNotifications.getNotification(NotificationContract.NOTIFICATION_ID_RECURRENCE))
        assertEquals(1, mNotifications.allNotifications.size)
        assertEquals(23461, NotificationContract.NOTIFICATION_ID_RECURRENCE_NEEDS_RATE)
        val notification = needsRateNotification()
        assertEquals(NotificationContract.NOTIFICATION_CHANNEL_RECURRENCE, notification.channelId)
        assertEquals("A recurring transfer needs an exchange rate", title(notification))
        assertEquals(mContext.getString(R.string.notification_title_recurrence_needs_rate), title(notification))
        assertEquals("Savings", text(notification))
    }

    @Test
    fun aHeldTransferGivenARatePostsEveryHeldDateOnTheNextRun() {
        val dollars = insertWallet("Dollars", "USD")
        val euros = insertWallet("Euros", "EUR")
        val id = insertRecurrentTransfer("Savings", dollars, euros, 1000L, 0L, "FREQ=DAILY")
        val daysAgo = 3
        makeDue(id, daysAgo, false)
        val next = readString(recurrentTransferUri(id), Contract.RecurrentTransfer.NEXT_OCCURRENCE)
        runTask()
        assertTrue(postedTransfers(dollars).isEmpty())
        val values = ContentValues()
        values.put(Contract.RecurrentTransfer.DESCRIPTION, "Savings")
        values.put(Contract.RecurrentTransfer.WALLET_FROM_ID, dollars)
        values.put(Contract.RecurrentTransfer.WALLET_TO_ID, euros)
        values.put(Contract.RecurrentTransfer.MONEY_FROM, 1000L)
        values.put(Contract.RecurrentTransfer.MONEY_TO, 920L)
        values.put(Contract.RecurrentTransfer.MONEY_TAX, 0L)
        values.put(Contract.RecurrentTransfer.CONFIRMED, true)
        values.put(Contract.RecurrentTransfer.COUNT_IN_TOTAL, true)
        values.put(Contract.RecurrentTransfer.START_DATE, readString(recurrentTransferUri(id), Contract.RecurrentTransfer.START_DATE))
        values.put(Contract.RecurrentTransfer.RULE, "FREQ=DAILY")
        assertEquals(1, mResolver.update(recurrentTransferUri(id), values, null, null))
        assertEquals(next, readString(recurrentTransferUri(id), Contract.RecurrentTransfer.NEXT_OCCURRENCE))
        runTask()
        val expected = dailyRows(next, 920L)
        assertEquals(expected, postedTransfers(dollars))
        val today = DateUtils.getSQLDateString(Date())
        assertTrue(readString(recurrentTransferUri(id), Contract.RecurrentTransfer.NEXT_OCCURRENCE)!!.compareTo(today) > 0)
    }

    @Test
    fun twoTransfersThatNeedARateShowTheCountAndNoLabel() {
        val dollars = insertWallet("Dollars", "USD")
        val euros = insertWallet("Euros", "EUR")
        makeDue(insertRecurrentTransfer("Savings", dollars, euros, 1000L, 0L, "FREQ=DAILY"), 3, false)
        makeDue(insertRecurrentTransfer("Rent", dollars, euros, 5000L, 0L, "FREQ=DAILY"), 3, false)
        runTask()
        val notification = needsRateNotification()
        assertEquals("2 recurring transfers need an exchange rate", title(notification))
        assertEquals(mContext.resources.getQuantityString(R.plurals.notification_title_recurrences_need_rate, 2, 2), title(notification))
        assertNull(text(notification))
    }

    @Test
    fun theLockHidesTheLabelOfATransferThatNeedsARate() {
        PreferenceManager.setCurrentLockMode(LockMode.PIN)
        val dollars = insertWallet("Dollars", "USD")
        val euros = insertWallet("Euros", "EUR")
        makeDue(insertRecurrentTransfer("Savings", dollars, euros, 1000L, 0L, "FREQ=DAILY"), 3, false)
        runTask()
        val notification = needsRateNotification()
        assertEquals(mContext.getString(R.string.notification_title_recurrence_needs_rate), title(notification))
        assertNull(text(notification))
        if (notification.publicVersion != null) {
            assertNull(text(notification.publicVersion))
        }
    }

    @Test
    fun withoutTheLockThePublicVersionOfTheRateNotificationCarriesNoLabel() {
        val dollars = insertWallet("Dollars", "USD")
        val euros = insertWallet("Euros", "EUR")
        makeDue(insertRecurrentTransfer("Savings", dollars, euros, 1000L, 0L, "FREQ=DAILY"), 3, false)
        runTask()
        val notification = needsRateNotification()
        assertEquals("Savings", text(notification))
        assertEquals(Notification.VISIBILITY_PRIVATE, notification.visibility)
        assertNotNull(notification.publicVersion)
        assertEquals(mContext.getString(R.string.notification_title_recurrence_needs_rate), title(notification.publicVersion))
        assertNull(text(notification.publicVersion))
    }

    @Test
    fun aSameCurrencyTransferOfNothingStillPosts() {
        val id = insertRecurrentTransfer("Nothing", mWalletA, mWalletB, 0L, 0L, "FREQ=DAILY")
        assertDailyTransferPosts(id, mWalletA, 0L)
    }

    @Test
    fun aSameCurrencyTransferThatReceivesNothingStillPosts() {
        val id = insertRecurrentTransfer("Nothing back", mWalletA, mWalletB, 1000L, 0L, "FREQ=DAILY")
        assertDailyTransferPosts(id, mWalletA, 0L)
    }

    @Test
    fun aCrossCurrencyTransferOfNothingStillPosts() {
        val dollars = insertWallet("Dollars", "USD")
        val id = insertRecurrentTransfer("Nothing", dollars, insertWallet("Euros", "EUR"), 0L, 0L, "FREQ=DAILY")
        assertDailyTransferPosts(id, dollars, 0L)
    }

    @Test
    fun aCrossCurrencyTransferWithAnAmountReceivedStillPosts() {
        val dollars = insertWallet("Dollars", "USD")
        val id = insertRecurrentTransfer("Savings", dollars, insertWallet("Euros", "EUR"), 1000L, 920L, "FREQ=DAILY")
        assertDailyTransferPosts(id, dollars, 920L)
    }

    @Test
    fun aTransferThatNeedsARateDoesNotHoldTheOthers() {
        val dollars = insertWallet("Dollars", "USD")
        val euros = insertWallet("Euros", "EUR")
        val held = insertRecurrentTransfer("Savings", dollars, euros, 1000L, 0L, "FREQ=DAILY")
        val normal = insertRecurrentTransfer("Rent", mWalletA, mWalletB, 1000L, 1000L, "FREQ=DAILY")
        val daysAgo = 3
        makeDue(held, daysAgo, false)
        makeDue(normal, daysAgo, false)
        val heldLast = readString(recurrentTransferUri(held), Contract.RecurrentTransfer.LAST_OCCURRENCE)
        val heldNext = readString(recurrentTransferUri(held), Contract.RecurrentTransfer.NEXT_OCCURRENCE)
        val expected = dailyRows(readString(recurrentTransferUri(normal), Contract.RecurrentTransfer.NEXT_OCCURRENCE), 1000L)
        runTask()
        assertEquals(expected, postedTransfers(mWalletA))
        val today = DateUtils.getSQLDateString(Date())
        assertTrue(readString(recurrentTransferUri(normal), Contract.RecurrentTransfer.NEXT_OCCURRENCE)!!.compareTo(today) > 0)
        assertTrue(postedTransfers(dollars).isEmpty())
        assertEquals(heldLast, readString(recurrentTransferUri(held), Contract.RecurrentTransfer.LAST_OCCURRENCE))
        assertEquals(heldNext, readString(recurrentTransferUri(held), Contract.RecurrentTransfer.NEXT_OCCURRENCE))
        assertEquals(2, mNotifications.allNotifications.size)
        assertEquals(plural(expected.size), title(recurrenceNotification()))
        assertEquals("Savings", text(needsRateNotification()))
    }

    @Test
    fun aNormalTransferNextToOneThatNeedsARateStillPosts() {
        val held = insertRecurrentTransfer("Savings", insertWallet("Dollars", "USD"), insertWallet("Euros", "EUR"), 1000L, 0L, "FREQ=DAILY")
        val normal = insertRecurrentTransfer("Rent", mWalletA, mWalletB, 1000L, 1000L, "FREQ=DAILY")
        val daysAgo = 3
        makeDue(held, daysAgo, false)
        makeDue(normal, daysAgo, false)
        val expected = dailyRows(readString(recurrentTransferUri(normal), Contract.RecurrentTransfer.NEXT_OCCURRENCE), 1000L)
        runTask()
        assertEquals(expected, postedTransfers(mWalletA))
        val today = DateUtils.getSQLDateString(Date())
        assertTrue(readString(recurrentTransferUri(normal), Contract.RecurrentTransfer.NEXT_OCCURRENCE)!!.compareTo(today) > 0)
        assertNotNull(mNotifications.getNotification(NotificationContract.NOTIFICATION_ID_RECURRENCE))
    }

    @Test
    fun aRunWithOnlyATransferThatNeedsARateDoesNotStartItselfAgain() {
        ReflectionHelpers.getStaticField<MutableMap<*, *>>(JobIntentService::class.java, "sClassWorkEnqueuer").clear()
        val scheduler = mContext.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
        makeDue(insertRecurrentTransfer("Savings", insertWallet("Dollars", "USD"), insertWallet("Euros", "EUR"), 1000L, 0L, "FREQ=DAILY"), 3, false)
        var runs = 0
        do {
            scheduler.cancelAll()
            runTask()
            runs++
        } while (!scheduler.allPendingJobs.isEmpty() && runs < 5)
        assertEquals(1, runs)
        assertTrue(scheduler.allPendingJobs.isEmpty())
    }

    @Test
    fun aRunWithOnlyAHeldTransferDueTodayNotifiesItAndDoesNotStartItselfAgain() {
        ReflectionHelpers.getStaticField<MutableMap<*, *>>(JobIntentService::class.java, "sClassWorkEnqueuer").clear()
        val scheduler = mContext.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
        val id = insertRecurrentTransfer("Savings", insertWallet("Dollars", "USD"), insertWallet("Euros", "EUR"), 1000L, 0L, "FREQ=DAILY")
        val today = DateUtils.getSQLDateString(Date())
        val values = ContentValues()
        values.put(Contract.RecurrentTransfer.LAST_OCCURRENCE, today)
        values.put(Contract.RecurrentTransfer.NEXT_OCCURRENCE, today)
        assertEquals(1, mResolver.update(recurrentTransferUri(id), values, null, null))
        var runs = 0
        do {
            scheduler.cancelAll()
            runTask()
            runs++
        } while (!scheduler.allPendingJobs.isEmpty() && runs < 5)
        assertEquals(1, runs)
        assertTrue(scheduler.allPendingJobs.isEmpty())
        assertEquals("Savings", text(needsRateNotification()))
        assertEquals(today, readString(recurrentTransferUri(id), Contract.RecurrentTransfer.LAST_OCCURRENCE))
        assertEquals(today, readString(recurrentTransferUri(id), Contract.RecurrentTransfer.NEXT_OCCURRENCE))
    }

    @Test
    fun savingARateClearsTheRateNotificationOnTheNextRun() {
        val dollars = insertWallet("Dollars", "USD")
        val euros = insertWallet("Euros", "EUR")
        val id = insertRecurrentTransfer("Savings", dollars, euros, 1000L, 0L, "FREQ=DAILY")
        makeDue(id, 3, false)
        runTask()
        needsRateNotification()
        val values = ContentValues()
        values.put(Contract.RecurrentTransfer.DESCRIPTION, "Savings")
        values.put(Contract.RecurrentTransfer.WALLET_FROM_ID, dollars)
        values.put(Contract.RecurrentTransfer.WALLET_TO_ID, euros)
        values.put(Contract.RecurrentTransfer.MONEY_FROM, 1000L)
        values.put(Contract.RecurrentTransfer.MONEY_TO, 920L)
        values.put(Contract.RecurrentTransfer.MONEY_TAX, 0L)
        values.put(Contract.RecurrentTransfer.CONFIRMED, true)
        values.put(Contract.RecurrentTransfer.COUNT_IN_TOTAL, true)
        values.put(Contract.RecurrentTransfer.START_DATE, readString(recurrentTransferUri(id), Contract.RecurrentTransfer.START_DATE))
        values.put(Contract.RecurrentTransfer.RULE, "FREQ=DAILY")
        assertEquals(1, mResolver.update(recurrentTransferUri(id), values, null, null))
        runTask()
        assertNull(mNotifications.getNotification(NotificationContract.NOTIFICATION_ID_RECURRENCE_NEEDS_RATE))
        recurrenceNotification()
    }

    @Test
    fun oneServiceRunTwiceWithAHeldTransferNamesItOnce() {
        val service = Robolectric.buildService(RecurrenceHandlerIntentService::class.java).create().get()
        val dollars = insertWallet("Dollars", "USD")
        val euros = insertWallet("Euros", "EUR")
        makeDue(insertRecurrentTransfer("Savings", dollars, euros, 1000L, 0L, "FREQ=DAILY"), 3, false)
        ReflectionHelpers.callInstanceMethod<Any>(service, "onHandleWork", ReflectionHelpers.ClassParameter.from(Intent::class.java, Intent()))
        ReflectionHelpers.callInstanceMethod<Any>(service, "onHandleWork", ReflectionHelpers.ClassParameter.from(Intent::class.java, Intent()))
        val notification = needsRateNotification()
        assertEquals(mContext.getString(R.string.notification_title_recurrence_needs_rate), title(notification))
        assertEquals("Savings", text(notification))
    }

    @Test
    fun aHeldTransferDueInTwoDaysIsNotNotified() {
        val dollars = insertWallet("Dollars", "USD")
        val euros = insertWallet("Euros", "EUR")
        val id = insertRecurrentTransfer("Savings", dollars, euros, 1000L, 0L, "FREQ=DAILY")
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_MONTH, 2)
        val pointer = DateUtils.getSQLDateString(calendar.time)
        val values = ContentValues()
        values.put(Contract.RecurrentTransfer.LAST_OCCURRENCE, pointer)
        values.put(Contract.RecurrentTransfer.NEXT_OCCURRENCE, pointer)
        assertEquals(1, mResolver.update(recurrentTransferUri(id), values, null, null))
        runTask()
        assertNull(mNotifications.getNotification(NotificationContract.NOTIFICATION_ID_RECURRENCE_NEEDS_RATE))
        assertEquals(pointer, readString(recurrentTransferUri(id), Contract.RecurrentTransfer.LAST_OCCURRENCE))
        assertEquals(pointer, readString(recurrentTransferUri(id), Contract.RecurrentTransfer.NEXT_OCCURRENCE))
    }

    @Test
    fun aHeldTransferWithoutDescriptionShowsItsWalletsInOrder() {
        val dollars = insertWallet("Dollars", "USD")
        val euros = insertWallet("Euros", "EUR")
        makeDue(insertRecurrentTransfer("", dollars, euros, 1000L, 0L, "FREQ=DAILY"), 3, false)
        runTask()
        assertEquals(mContext.getString(R.string.notification_text_recurrence_transfer, "Dollars", "Euros"), text(needsRateNotification()))
    }

    @Test
    fun everyTransferADueRecurrencePostsIsLinkedToThatRecurrence() {
        val decoy = insertRecurrentTransfer("Decoy", mWalletB, mWalletA, 500L, 500L, "FREQ=DAILY")
        val id = insertRecurrentTransfer("Rent", mWalletA, mWalletB, 1000L, 1000L, "FREQ=DAILY")
        makeDue(id, 3, false)
        val expected = dailyRows(readString(recurrentTransferUri(id), Contract.RecurrentTransfer.NEXT_OCCURRENCE), 1000L)
        runTask()
        assertTrue(expected.size >= 2)
        assertEquals(expected, postedTransfers(mWalletA))
        assertTrue(postedTransfers(mWalletB).isEmpty())
        assertNotEquals(1L, id)
        assertNotEquals(decoy, id)
        val recurrences = storedTransferRecurrences()
        assertEquals(expected.size, recurrences.size)
        for (recurrence in recurrences) {
            assertEquals(id, recurrence)
        }
    }

    @Test
    fun aTransferPostedAgainAfterAStoppedRunMovesTheMoneyOnce() {
        assertPostedAgainMovesTheMoneyOnce(0L, 2)
    }

    @Test
    fun aTransferWithAFeePostedAgainAfterAStoppedRunMovesTheMoneyOnce() {
        assertPostedAgainMovesTheMoneyOnce(50L, 3)
    }

    @Test
    fun aTransactionSetToRepeatThreeTimesPostsItsLastTwoAndStops() {
        val id = insertRecurrentTransaction("Rent", "FREQ=DAILY;COUNT=3")
        startDaysAgo(id, 5, true)
        makeDue(id, 4, true)
        runTask()
        assertEquals(2, countRows(DataContentProvider.CONTENT_TRANSACTIONS))
        assertNull(readString(recurrentTransactionUri(id), Contract.RecurrentTransaction.NEXT_OCCURRENCE))
    }

    @Test
    fun aTransactionPastItsThreeTimesPostsNothingAndStops() {
        val id = insertRecurrentTransaction("Rent", "FREQ=DAILY;COUNT=3")
        startDaysAgo(id, 5, true)
        makeDue(id, 2, true)
        runTask()
        assertEquals(0, countRows(DataContentProvider.CONTENT_TRANSACTIONS))
        assertNull(readString(recurrentTransactionUri(id), Contract.RecurrentTransaction.NEXT_OCCURRENCE))
        assertTrue(mNotifications.allNotifications.isEmpty())
    }

    @Test
    fun aTransferSetToRepeatThreeTimesPostsItsLastTwoAndStops() {
        val id = insertRecurrentTransfer("Rent", mWalletA, mWalletB, 1000L, 1000L, "FREQ=DAILY;COUNT=3")
        startDaysAgo(id, 5, false)
        makeDue(id, 4, false)
        runTask()
        assertEquals(listOf("${daysAgo(4)} 1000", "${daysAgo(3)} 1000"), postedTransfers(mWalletA))
        assertNull(readString(recurrentTransferUri(id), Contract.RecurrentTransfer.NEXT_OCCURRENCE))
    }

    @Test
    fun aTransferPastItsThreeTimesPostsNothingAndStops() {
        val id = insertRecurrentTransfer("Rent", mWalletA, mWalletB, 1000L, 1000L, "FREQ=DAILY;COUNT=3")
        startDaysAgo(id, 5, false)
        makeDue(id, 2, false)
        runTask()
        assertTrue(postedTransfers(mWalletA).isEmpty())
        assertNull(readString(recurrentTransferUri(id), Contract.RecurrentTransfer.NEXT_OCCURRENCE))
        assertTrue(mNotifications.allNotifications.isEmpty())
    }

    @Test
    fun aTransactionThatHasNotStartedMovedToTodayPostsToday() {
        val id = insertRecurrentTransaction("Rent", "FREQ=DAILY;COUNT=3")
        moveTransactionStart(id, "FREQ=DAILY;COUNT=3", dayFromToday(0))
        runTask()
        assertEquals(1, countRows(DataContentProvider.CONTENT_TRANSACTIONS))
        assertEquals(dayFromToday(0), readString(recurrentTransactionUri(id), Contract.RecurrentTransaction.LAST_OCCURRENCE))
        assertEquals(dayFromToday(1), readString(recurrentTransactionUri(id), Contract.RecurrentTransaction.NEXT_OCCURRENCE))
    }

    @Test
    fun aRunningTransactionWithItsStartMovedPostsNothingAgain() {
        val id = insertRecurrentTransaction("Rent", "FREQ=DAILY")
        moveTransactionStart(id, "FREQ=DAILY", dayFromToday(-2))
        runTask()
        assertEquals(3, countRows(DataContentProvider.CONTENT_TRANSACTIONS))
        for (start in listOf(-4, -1)) {
            moveTransactionStart(id, "FREQ=DAILY", dayFromToday(start))
            assertEquals(dayFromToday(1), readString(recurrentTransactionUri(id), Contract.RecurrentTransaction.NEXT_OCCURRENCE))
            assertEquals(dayFromToday(0), readString(recurrentTransactionUri(id), Contract.RecurrentTransaction.LAST_OCCURRENCE))
        }
        runTask()
        assertEquals(3, countRows(DataContentProvider.CONTENT_TRANSACTIONS))
    }

    @Test
    fun aTransactionMovedLaterAndThenBackPostsFromItsNewStart() {
        val id = insertRecurrentTransaction("Rent", "FREQ=DAILY;COUNT=3")
        moveTransactionStart(id, "FREQ=DAILY;COUNT=3", dayFromToday(40))
        moveTransactionStart(id, "FREQ=DAILY;COUNT=3", dayFromToday(-1))
        runTask()
        assertEquals(2, countRows(DataContentProvider.CONTENT_TRANSACTIONS))
        assertEquals(dayFromToday(1), readString(recurrentTransactionUri(id), Contract.RecurrentTransaction.NEXT_OCCURRENCE))
    }

    @Test
    fun aTransactionWhoseFirstDateIsAfterItsStartPostsFromItsNewStart() {
        val id = insertRecurrentTransaction("Rent", weeklyOnTheDayAfterTheFutureStart())
        moveTransactionStart(id, "FREQ=DAILY", dayFromToday(-1))
        runTask()
        assertEquals(2, countRows(DataContentProvider.CONTENT_TRANSACTIONS))
    }

    @Test
    fun aTransferThatHasNotStartedMovedBackPostsFromItsNewStart() {
        val id = insertRecurrentTransfer("Rent", mWalletA, mWalletB, 1000L, 1000L, "FREQ=DAILY")
        moveTransferStart(id, dayFromToday(-2))
        runTask()
        assertEquals(listOf("${dayFromToday(-2)} 1000", "${dayFromToday(-1)} 1000", "${dayFromToday(0)} 1000"), postedTransfers(mWalletA))
        assertEquals(dayFromToday(1), readString(recurrentTransferUri(id), Contract.RecurrentTransfer.NEXT_OCCURRENCE))
    }

    @Test
    fun aTransferMovedLaterAndThenBackPostsFromItsNewStart() {
        val id = insertRecurrentTransfer("Rent", mWalletA, mWalletB, 1000L, 1000L, "FREQ=DAILY")
        moveTransferStart(id, dayFromToday(40))
        moveTransferStart(id, dayFromToday(-1))
        runTask()
        assertEquals(listOf("${dayFromToday(-1)} 1000", "${dayFromToday(0)} 1000"), postedTransfers(mWalletA))
    }

    @Test
    fun aTransferWhoseFirstDateIsAfterItsStartPostsFromItsNewStart() {
        val id = insertRecurrentTransfer("Rent", mWalletA, mWalletB, 1000L, 1000L, weeklyOnTheDayAfterTheFutureStart())
        moveTransferStart(id, dayFromToday(-1))
        runTask()
        assertEquals(listOf("${dayFromToday(-1)} 1000", "${dayFromToday(0)} 1000"), postedTransfers(mWalletA))
    }

    @Test
    fun aRunningTransferWithItsStartMovedPostsNothingAgain() {
        val id = insertRecurrentTransfer("Rent", mWalletA, mWalletB, 1000L, 1000L, "FREQ=DAILY")
        moveTransferStart(id, dayFromToday(-2))
        runTask()
        val transactions = countRows(DataContentProvider.CONTENT_TRANSACTIONS)
        for (start in listOf(-4, -1)) {
            moveTransferStart(id, dayFromToday(start))
            assertEquals(dayFromToday(1), readString(recurrentTransferUri(id), Contract.RecurrentTransfer.NEXT_OCCURRENCE))
            assertEquals(dayFromToday(0), readString(recurrentTransferUri(id), Contract.RecurrentTransfer.LAST_OCCURRENCE))
        }
        runTask()
        assertEquals(3, postedTransfers(mWalletA).size)
        assertEquals(transactions, countRows(DataContentProvider.CONTENT_TRANSACTIONS))
        assertEquals(dayFromToday(1), readString(recurrentTransferUri(id), Contract.RecurrentTransfer.NEXT_OCCURRENCE))
    }

    private fun weeklyOnTheDayAfterTheFutureStart(): String {
        val calendar = DateUtils.getCalendar(DateUtils.getDateFromSQLDateString(futureStart()))
        calendar.add(Calendar.DAY_OF_MONTH, 1)
        val days = listOf("SU", "MO", "TU", "WE", "TH", "FR", "SA")
        return "FREQ=WEEKLY;BYDAY=" + days[calendar.get(Calendar.DAY_OF_WEEK) - 1]
    }

    private fun moveTransferStart(id: Long, start: String) {
        val values = ContentValues()
        values.put(Contract.RecurrentTransfer.DESCRIPTION, "Rent")
        values.put(Contract.RecurrentTransfer.WALLET_FROM_ID, mWalletA)
        values.put(Contract.RecurrentTransfer.WALLET_TO_ID, mWalletB)
        values.put(Contract.RecurrentTransfer.MONEY_FROM, 1000L)
        values.put(Contract.RecurrentTransfer.MONEY_TO, 1000L)
        values.put(Contract.RecurrentTransfer.MONEY_TAX, 0L)
        values.put(Contract.RecurrentTransfer.CONFIRMED, true)
        values.put(Contract.RecurrentTransfer.COUNT_IN_TOTAL, true)
        values.put(Contract.RecurrentTransfer.START_DATE, start)
        values.put(Contract.RecurrentTransfer.RULE, "FREQ=DAILY")
        assertEquals(1, mResolver.update(recurrentTransferUri(id), values, null, null))
    }

    private fun moveTransactionStart(id: Long, rule: String, start: String) {
        val values = ContentValues()
        values.put(Contract.RecurrentTransaction.MONEY, 1000L)
        values.put(Contract.RecurrentTransaction.DESCRIPTION, "Rent")
        values.put(Contract.RecurrentTransaction.CATEGORY_ID, mCategory)
        values.put(Contract.RecurrentTransaction.DIRECTION, Contract.Direction.EXPENSE)
        values.put(Contract.RecurrentTransaction.WALLET_ID, mWalletA)
        values.put(Contract.RecurrentTransaction.CONFIRMED, true)
        values.put(Contract.RecurrentTransaction.COUNT_IN_TOTAL, true)
        values.put(Contract.RecurrentTransaction.START_DATE, start)
        values.put(Contract.RecurrentTransaction.RULE, rule)
        assertEquals(1, mResolver.update(recurrentTransactionUri(id), values, null, null))
    }

    private fun dayFromToday(days: Int): String {
        return DateUtils.getSQLDateString(DateUtils.addDays(Calendar.getInstance(), days))
    }

    private fun dailyRows(from: String?, moneyTo: Long): List<String> {
        val rows: MutableList<String> = ArrayList()
        val today = DateUtils.getSQLDateString(Date())
        val calendar = Calendar.getInstance()
        calendar.time = DateUtils.getDateFromSQLDateString(from)
        while (DateUtils.getSQLDateString(calendar.time).compareTo(today) <= 0) {
            rows.add(DateUtils.getSQLDateString(calendar.time) + " " + moneyTo)
            calendar.add(Calendar.DAY_OF_MONTH, 1)
        }
        return rows
    }

    private fun assertDailyTransferPosts(id: Long, fromWalletId: Long, moneyTo: Long) {
        val daysAgo = 3
        makeDue(id, daysAgo, false)
        val expected = dailyRows(readString(recurrentTransferUri(id), Contract.RecurrentTransfer.NEXT_OCCURRENCE), moneyTo)
        runTask()
        assertEquals(expected, postedTransfers(fromWalletId))
        val today = DateUtils.getSQLDateString(Date())
        assertTrue(readString(recurrentTransferUri(id), Contract.RecurrentTransfer.NEXT_OCCURRENCE)!!.compareTo(today) > 0)
        assertEquals(plural(expected.size), title(recurrenceNotification()))
        assertEquals(1, mNotifications.allNotifications.size)
    }

    @Test
    fun aRolledExpensesPeriodKeepsFollowingTheCategoryBudgetsInsideIt() {
        val start = DateUtils.getSQLDateString(Date(System.currentTimeMillis() - 70L * DAY))
        val end = DateUtils.getSQLDateString(Date(System.currentTimeMillis() - 40L * DAY))
        val expenses = monthlyBudget(Contract.BudgetType.EXPENSES, 100000L, start, end)
        expenses.put(Contract.Budget.TAG, Contract.Budget.TAG_FOLLOWS_CATEGORIES)
        mResolver.insert(DataContentProvider.CONTENT_BUDGETS, expenses)
        val category = monthlyBudget(Contract.BudgetType.CATEGORY, 30000L, start, end)
        category.put(Contract.Budget.CATEGORY_IDS, "<" + mCategory + ">")
        mResolver.insert(DataContentProvider.CONTENT_BUDGETS, category)
        runTask()
        SplitLedger.database(mContext).execSQL("UPDATE budgets SET budget_money = 45000 WHERE budget_type = ? " +
                "AND budget_start_date > ?", arrayOf<Any>(Contract.BudgetType.CATEGORY.value, start))
        val cursor = mResolver.query(DataContentProvider.CONTENT_BUDGETS,
                arrayOf(Contract.Budget.START_DATE, Contract.Budget.TAG, Contract.Budget.SHOWN_MONEY),
                Contract.Budget.TYPE + " = ? AND " + Contract.Budget.RULE + " IS NOT NULL",
                arrayOf(Contract.BudgetType.EXPENSES.value.toString()), null)
        assertNotNull(cursor)
        try {
            assertEquals(1, cursor!!.count)
            assertTrue(cursor.moveToFirst())
            assertTrue(start.compareTo(cursor.getString(cursor.getColumnIndexOrThrow(Contract.Budget.START_DATE))) < 0)
            assertEquals(Contract.Budget.TAG_FOLLOWS_CATEGORIES, cursor.getString(cursor.getColumnIndexOrThrow(Contract.Budget.TAG)))
            assertEquals(45000L, cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Budget.SHOWN_MONEY)))
        } finally {
            cursor!!.close()
        }
    }

    @Test
    fun aRolledExpensesPeriodThatFollowsKeepsItsTypedLimitAndShowsTheSum() {
        val start = DateUtils.getSQLDateString(Date(System.currentTimeMillis() - 70L * DAY))
        val end = DateUtils.getSQLDateString(Date(System.currentTimeMillis() - 40L * DAY))
        val expenses = monthlyBudget(Contract.BudgetType.EXPENSES, 100000L, start, end)
        expenses.put(Contract.Budget.TAG, Contract.Budget.TAG_FOLLOWS_CATEGORIES)
        mResolver.insert(DataContentProvider.CONTENT_BUDGETS, expenses)
        val category = monthlyBudget(Contract.BudgetType.CATEGORY, 30000L, start, end)
        category.put(Contract.Budget.CATEGORY_IDS, "<" + mCategory + ">")
        mResolver.insert(DataContentProvider.CONTENT_BUDGETS, category)
        runTask()
        val cursor = mResolver.query(DataContentProvider.CONTENT_BUDGETS,
                arrayOf(Contract.Budget.START_DATE, Contract.Budget.RULE, Contract.Budget.MONEY,
                        Contract.Budget.SHOWN_MONEY),
                Contract.Budget.TYPE + " = ?", arrayOf(Contract.BudgetType.EXPENSES.value.toString()),
                Contract.Budget.START_DATE + " ASC")
        assertNotNull(cursor)
        try {
            assertTrue(cursor!!.count >= 2)
            var repeating = 0
            var i = 0
            while (cursor.moveToPosition(i)) {
                if (i == 0) {
                    assertEquals(start, cursor.getString(cursor.getColumnIndexOrThrow(Contract.Budget.START_DATE)))
                    assertTrue(cursor.isNull(cursor.getColumnIndexOrThrow(Contract.Budget.RULE)))
                }
                if (!cursor.isNull(cursor.getColumnIndexOrThrow(Contract.Budget.RULE))) {
                    repeating++
                }
                assertEquals(100000L, cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Budget.MONEY)))
                assertEquals(30000L, cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Budget.SHOWN_MONEY)))
                i++
            }
            assertEquals(1, repeating)
        } finally {
            cursor!!.close()
        }
    }

    private fun monthlyBudget(type: Contract.BudgetType, money: Long, start: String, end: String): ContentValues {
        val values = ContentValues()
        values.put(Contract.Budget.TYPE, type.value)
        values.put(Contract.Budget.MONEY, money)
        values.put(Contract.Budget.WALLET_IDS, "<" + mWalletA + ">")
        values.put(Contract.Budget.START_DATE, start)
        values.put(Contract.Budget.END_DATE, end)
        values.put(Contract.Budget.RULE, "FREQ=MONTHLY")
        values.put(Contract.Budget.RULE_START, start)
        return values
    }

    private fun assertPostedAgainMovesTheMoneyOnce(fee: Long, rowsPerDay: Int) {
        val id = insertRecurrentTransfer("Rent", mWalletA, mWalletB, 1000L, 1000L, "FREQ=DAILY", fee)
        makeDue(id, 3, false)
        runTask()
        val posted = postedTransfers(mWalletA)
        val days = posted.size
        assertTrue(days >= 2)
        assertMoneyMoved(days, fee, rowsPerDay)
        (mContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancelAll()
        makeDue(id, 3, false)
        runTask()
        assertEquals(posted, postedTransfers(mWalletA))
        assertMoneyMoved(days, fee, rowsPerDay)
        assertTrue(mNotifications.allNotifications.isEmpty())
        removeLastTransfer()
        assertEquals(posted.dropLast(1), postedTransfers(mWalletA))
        assertMoneyMoved(days - 1, fee, rowsPerDay)
        makeDue(id, 3, false)
        runTask()
        assertEquals(posted, postedTransfers(mWalletA))
        assertMoneyMoved(days, fee, rowsPerDay)
        assertEquals(mContext.getString(R.string.notification_title_recurrence_added), title(recurrenceNotification()))
        assertTrue(readString(recurrentTransferUri(id), Contract.RecurrentTransfer.NEXT_OCCURRENCE)!!.compareTo(dayFromToday(0)) > 0)
    }

    private fun assertMoneyMoved(days: Int, fee: Long, rowsPerDay: Int) {
        assertEquals((days * rowsPerDay).toString(), storedValue("SELECT COUNT(*) FROM transactions"))
        assertEquals((-days * (1000L + fee)).toString(), walletBalance(mWalletA))
        assertEquals((days * 1000L).toString(), walletBalance(mWalletB))
    }

    private fun removeLastTransfer() {
        val last = arrayOf<Any?>(storedValue("SELECT MAX(transfer_id) FROM transfers"))
        val database = SplitLedger.database(mContext)
        database.execSQL("DELETE FROM transactions WHERE transaction_id IN (" +
                "SELECT transfer_transaction_from FROM transfers WHERE transfer_id = ?1 UNION " +
                "SELECT transfer_transaction_to FROM transfers WHERE transfer_id = ?1 UNION " +
                "SELECT transfer_transaction_tax FROM transfers WHERE transfer_id = ?1)", last)
        database.execSQL("DELETE FROM transfers WHERE transfer_id = ?", last)
    }

    private fun walletBalance(id: Long): String? {
        return readString(ContentUris.withAppendedId(DataContentProvider.CONTENT_WALLETS, id), Contract.Wallet.TOTAL_MONEY)
    }

    private fun storedValue(sql: String): String? {
        val cursor = SplitLedger.database(mContext).rawQuery(sql, null)
        try {
            assertTrue(cursor.moveToFirst())
            return cursor.getString(0)
        } finally {
            cursor.close()
        }
    }

    private fun runTask() {
        val service = Robolectric.buildService(RecurrenceHandlerIntentService::class.java).create().get()
        ReflectionHelpers.callInstanceMethod<Any>(service, "onHandleWork", ReflectionHelpers.ClassParameter.from(Intent::class.java, Intent()))
    }

    private fun recurrenceNotification(): Notification {
        val notification = mNotifications.getNotification(NotificationContract.NOTIFICATION_ID_RECURRENCE)
        assertNotNull(notification)
        return notification
    }

    private fun needsRateNotification(): Notification {
        val notification = mNotifications.getNotification(NotificationContract.NOTIFICATION_ID_RECURRENCE_NEEDS_RATE)
        assertNotNull(notification)
        return notification
    }

    private fun recurrentTransactionUri(id: Long): Uri {
        return ContentUris.withAppendedId(DataContentProvider.CONTENT_RECURRENT_TRANSACTIONS, id)
    }

    private fun recurrentTransferUri(id: Long): Uri {
        return ContentUris.withAppendedId(DataContentProvider.CONTENT_RECURRENT_TRANSFERS, id)
    }

    private fun postedTransfers(fromWalletId: Long): List<String> {
        val cursor = mResolver.query(DataContentProvider.CONTENT_TRANSFERS,
                arrayOf(Contract.Transfer.DATE, Contract.Transfer.TRANSACTION_TO_MONEY),
                Contract.Transfer.TRANSACTION_FROM_WALLET_ID + " = ?", arrayOf(fromWalletId.toString()),
                Contract.Transfer.DATE + " ASC")
        assertNotNull(cursor)
        val rows: MutableList<String> = ArrayList()
        try {
            while (cursor!!.moveToNext()) {
                rows.add(cursor.getString(0).substring(0, 10) + " " + cursor.getLong(1))
            }
        } finally {
            cursor!!.close()
        }
        return rows
    }

    private fun storedTransferRecurrences(): List<Long?> {
        val cursor = SplitLedger.database(mContext).rawQuery("SELECT transaction_recurrence FROM transfers", null)
        assertNotNull(cursor)
        val recurrences: MutableList<Long?> = ArrayList()
        try {
            while (cursor.moveToNext()) {
                recurrences.add(if (cursor.isNull(0)) null else cursor.getLong(0))
            }
        } finally {
            cursor.close()
        }
        return recurrences
    }

    private fun plural(count: Int): String {
        return mContext.resources.getQuantityString(R.plurals.notification_title_recurrences_added, count, count)
    }

    private fun title(notification: Notification): String? {
        val title = notification.extras.getCharSequence(Notification.EXTRA_TITLE)
        return if (title != null) title.toString() else null
    }

    private fun text(notification: Notification): String? {
        val text = notification.extras.getCharSequence(Notification.EXTRA_TEXT)
        return if (text != null) text.toString() else null
    }

    /**
     * Moves the pointer of a recurrence the given number of days back through the provider, the
     * way the task itself writes it, and checks it landed there.
     */
    private fun makeDue(id: Long, daysAgo: Int, transaction: Boolean) {
        val uri = ContentUris.withAppendedId(if (transaction) DataContentProvider.CONTENT_RECURRENT_TRANSACTIONS
                else DataContentProvider.CONTENT_RECURRENT_TRANSFERS, id)
        val pointer = DateUtils.getSQLDateString(Date(System.currentTimeMillis() - daysAgo * DAY))
        val values = ContentValues()
        values.put(if (transaction) Contract.RecurrentTransaction.LAST_OCCURRENCE else Contract.RecurrentTransfer.LAST_OCCURRENCE, pointer)
        values.put(if (transaction) Contract.RecurrentTransaction.NEXT_OCCURRENCE else Contract.RecurrentTransfer.NEXT_OCCURRENCE, pointer)
        assertEquals(1, mResolver.update(uri, values, null, null))
        val stored = readString(uri, if (transaction) Contract.RecurrentTransaction.NEXT_OCCURRENCE else Contract.RecurrentTransfer.NEXT_OCCURRENCE)
        assertEquals(pointer, stored)
        assertTrue(DateUtils.getDateFromSQLDateString(stored).time < System.currentTimeMillis() - DAY)
    }

    /** Moves the start date back in the table itself, since the provider would post every date due. */
    private fun startDaysAgo(id: Long, days: Int, transaction: Boolean) {
        val name = if (transaction) "recurrent_transaction" else "recurrent_transfer"
        SplitLedger.database(mContext).execSQL("UPDATE ${name}s SET ${name}_start_date = ? WHERE ${name}_id = ?",
                arrayOf<Any>(daysAgo(days), id))
        val uri = if (transaction) recurrentTransactionUri(id) else recurrentTransferUri(id)
        val column = if (transaction) Contract.RecurrentTransaction.START_DATE else Contract.RecurrentTransfer.START_DATE
        assertEquals(daysAgo(days), readString(uri, column))
    }

    private fun readString(uri: Uri, column: String): String? {
        val cursor = mResolver.query(uri, null, null, null, null)
        assertNotNull(cursor)
        try {
            assertTrue(cursor!!.moveToFirst())
            return cursor.getString(cursor.getColumnIndex(column))
        } finally {
            cursor!!.close()
        }
    }

    private fun countRows(uri: Uri): Int {
        val cursor = mResolver.query(uri, null, null, null, null)
        assertNotNull(cursor)
        try {
            return cursor!!.count
        } finally {
            cursor!!.close()
        }
    }

    private fun daysAgo(days: Int): String {
        return DateUtils.getSQLDateString(Date(System.currentTimeMillis() - days * DAY))
    }

    private fun futureStart(): String {
        return DateUtils.getSQLDateString(Date(System.currentTimeMillis() + 30L * DAY))
    }

    private fun insertWallet(name: String): Long {
        return insertWallet(name, "EUR")
    }

    private fun insertWallet(name: String, currency: String): Long {
        val values = ContentValues()
        values.put(Contract.Wallet.NAME, name)
        values.put(Contract.Wallet.ICON, ICON)
        values.put(Contract.Wallet.CURRENCY, currency)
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

    private fun insertRecurrentTransaction(description: String): Long {
        return insertRecurrentTransaction(description, "FREQ=MONTHLY")
    }

    private fun insertRecurrentTransaction(description: String, rule: String): Long {
        val values = ContentValues()
        values.put(Contract.RecurrentTransaction.MONEY, 1000L)
        values.put(Contract.RecurrentTransaction.DESCRIPTION, description)
        values.put(Contract.RecurrentTransaction.CATEGORY_ID, mCategory)
        values.put(Contract.RecurrentTransaction.DIRECTION, Contract.Direction.EXPENSE)
        values.put(Contract.RecurrentTransaction.WALLET_ID, mWalletA)
        values.put(Contract.RecurrentTransaction.CONFIRMED, true)
        values.put(Contract.RecurrentTransaction.COUNT_IN_TOTAL, true)
        values.put(Contract.RecurrentTransaction.START_DATE, futureStart())
        values.put(Contract.RecurrentTransaction.RULE, rule)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_RECURRENT_TRANSACTIONS, values)!!)
    }

    private fun insertRecurrentTransfer(description: String): Long {
        return insertRecurrentTransfer(description, mWalletA, mWalletB, 1000L, 1000L, "FREQ=MONTHLY")
    }

    private fun insertRecurrentTransfer(description: String, from: Long, to: Long, moneyFrom: Long, moneyTo: Long, rule: String, fee: Long = 0L): Long {
        val values = ContentValues()
        values.put(Contract.RecurrentTransfer.DESCRIPTION, description)
        values.put(Contract.RecurrentTransfer.WALLET_FROM_ID, from)
        values.put(Contract.RecurrentTransfer.WALLET_TO_ID, to)
        values.put(Contract.RecurrentTransfer.MONEY_FROM, moneyFrom)
        values.put(Contract.RecurrentTransfer.MONEY_TO, moneyTo)
        values.put(Contract.RecurrentTransfer.MONEY_TAX, fee)
        values.put(Contract.RecurrentTransfer.CONFIRMED, true)
        values.put(Contract.RecurrentTransfer.COUNT_IN_TOTAL, true)
        values.put(Contract.RecurrentTransfer.START_DATE, futureStart())
        values.put(Contract.RecurrentTransfer.RULE, rule)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_RECURRENT_TRANSFERS, values)!!)
    }

    @Test
    fun aJalaliTransactionPostsOnTheSameJalaliDayOnInsertAndOnALaterRun() {
        var id = 0L
        JalaliInTehran.run {
            id = insertStartedTransaction("$MONTHLY_31_JALALI;UNTIL=20260420")
        }
        assertEquals(listOf("2025-09-22", "2025-10-22", "2025-11-21", "2025-12-21", "2026-01-20", "2026-02-19", "2026-03-20", "2026-04-20"),
                postedTransactionDays())
        assertEquals("2026-04-20", readString(recurrentTransactionUri(id), Contract.RecurrentTransaction.LAST_OCCURRENCE))
        assertNull(readString(recurrentTransactionUri(id), Contract.RecurrentTransaction.NEXT_OCCURRENCE))
        SplitLedger.database(mContext).execSQL("DELETE FROM transactions WHERE transaction_date > '2026-02-20'")
        setOccurrences(recurrentTransactionUri(id), Contract.RecurrentTransaction.LAST_OCCURRENCE, "2026-02-19",
                Contract.RecurrentTransaction.NEXT_OCCURRENCE, "2026-03-20")
        runTask()
        assertEquals(listOf("2025-09-22", "2025-10-22", "2025-11-21", "2025-12-21", "2026-01-20", "2026-02-19", "2026-03-20", "2026-04-20"),
                postedTransactionDays())
        assertEquals("2026-04-20", readString(recurrentTransactionUri(id), Contract.RecurrentTransaction.LAST_OCCURRENCE))
        assertNull(readString(recurrentTransactionUri(id), Contract.RecurrentTransaction.NEXT_OCCURRENCE))
    }

    @Test
    fun aJalaliTransferPostsOnTheSameJalaliDayOnInsertAndOnALaterRun() {
        var id = 0L
        JalaliInTehran.run {
            id = insertStartedTransfer("$MONTHLY_31_JALALI;COUNT=8")
        }
        val expected = listOf("2025-09-22 900", "2025-10-22 900", "2025-11-21 900", "2025-12-21 900",
                "2026-01-20 900", "2026-02-19 900", "2026-03-20 900", "2026-04-20 900")
        assertEquals(expected, postedTransfers(mWalletA))
        assertNull(readString(recurrentTransferUri(id), Contract.RecurrentTransfer.NEXT_OCCURRENCE))
        SplitLedger.database(mContext).execSQL("DELETE FROM transfers WHERE transfer_date > '2026-02-20'")
        setOccurrences(recurrentTransferUri(id), Contract.RecurrentTransfer.LAST_OCCURRENCE, "2026-02-19",
                Contract.RecurrentTransfer.NEXT_OCCURRENCE, "2026-03-20")
        runTask()
        assertEquals(expected, postedTransfers(mWalletA))
        assertEquals("2026-04-20", readString(recurrentTransferUri(id), Contract.RecurrentTransfer.LAST_OCCURRENCE))
        assertNull(readString(recurrentTransferUri(id), Contract.RecurrentTransfer.NEXT_OCCURRENCE))
    }

    @Test
    fun aJalaliRepeatEveryFiftyYearsIsNextDueOnTheSameJalaliDay() {
        val rule = "RSCALE=PERSIAN;FREQ=YEARLY;INTERVAL=50;BYMONTH=6;BYMONTHDAY=31;SKIP=BACKWARD"
        val transaction = insertStartedTransaction(rule)
        val transfer = insertStartedTransfer(rule)
        assertEquals("2025-09-22", readString(recurrentTransactionUri(transaction), Contract.RecurrentTransaction.LAST_OCCURRENCE))
        assertEquals("2075-09-22", readString(recurrentTransactionUri(transaction), Contract.RecurrentTransaction.NEXT_OCCURRENCE))
        assertEquals("2025-09-22", readString(recurrentTransferUri(transfer), Contract.RecurrentTransfer.LAST_OCCURRENCE))
        assertEquals("2075-09-22", readString(recurrentTransferUri(transfer), Contract.RecurrentTransfer.NEXT_OCCURRENCE))
    }

    @Test
    fun aJalaliBudgetOpensEveryPeriodWithNoDayMissingOrCoveredTwice() {
        insertJalaliBudget(MONTHLY_31_JALALI)
        runTask()
        assertJalaliPeriods()
    }

    @Test
    fun aMarkedRuleThatNamesNoDayStopsWithoutACrash() {
        val rule = "RSCALE=PERSIAN;FREQ=MONTHLY"
        assertThrows(SQLiteDataException::class.java) { insertStartedTransaction(rule) }
        assertThrows(SQLiteDataException::class.java) { insertStartedTransfer(rule) }
        val transaction = insertRecurrentTransaction("Rent")
        val transfer = insertRecurrentTransfer("Rent")
        makeDue(transaction, 5, true)
        makeDue(transfer, 5, false)
        SplitLedger.database(mContext).execSQL("UPDATE recurrent_transactions SET recurrent_transaction_rule = '$rule'")
        SplitLedger.database(mContext).execSQL("UPDATE recurrent_transfers SET recurrent_transfer_rule = '$rule'")
        insertJalaliBudget(rule)
        runTask()
        assertEquals(0, countRows(DataContentProvider.CONTENT_TRANSACTIONS))
        assertEquals(0, countRows(DataContentProvider.CONTENT_TRANSFERS))
        assertNull(readString(recurrentTransactionUri(transaction), Contract.RecurrentTransaction.NEXT_OCCURRENCE))
        assertNull(readString(recurrentTransferUri(transfer), Contract.RecurrentTransfer.NEXT_OCCURRENCE))
        assertEquals(listOf("2025-09-22 2025-10-21 null"), storedPeriods())
    }

    @Test
    fun aJalaliRuleGoesThroughABackup() {
        val transactionRule = "$MONTHLY_31_JALALI;UNTIL=20260420"
        val transferRule = "RSCALE=PERSIAN;FREQ=YEARLY;INTERVAL=2;BYMONTH=6;BYMONTHDAY=31;SKIP=BACKWARD;COUNT=1"
        val transaction = insertStartedTransaction(transactionRule)
        insertStartedTransfer(transferRule)
        insertJalaliBudget(MONTHLY_31_JALALI)
        SplitLedger.database(mContext).execSQL("DELETE FROM transactions WHERE transaction_type = ? AND transaction_date > '2026-02-20'",
                arrayOf<Any>(Contract.TransactionType.STANDARD))
        setOccurrences(recurrentTransactionUri(transaction), Contract.RecurrentTransaction.LAST_OCCURRENCE, "2026-02-19",
                Contract.RecurrentTransaction.NEXT_OCCURRENCE, "2026-03-20")
        assertEquals(7, exportedVersion())
        exportAndRestore()
        assertEquals(transactionRule, readString(DataContentProvider.CONTENT_RECURRENT_TRANSACTIONS, Contract.RecurrentTransaction.RULE))
        assertEquals(transferRule, readString(DataContentProvider.CONTENT_RECURRENT_TRANSFERS, Contract.RecurrentTransfer.RULE))
        assertEquals(listOf("2025-09-22 2025-10-21 $MONTHLY_31_JALALI"), storedPeriods())
        runTask()
        assertEquals("2026-04-20", readString(DataContentProvider.CONTENT_RECURRENT_TRANSACTIONS, Contract.RecurrentTransaction.LAST_OCCURRENCE))
        assertJalaliPeriods()
    }

    @Test
    fun aJalaliBudgetAloneMarksTheBackup() {
        insertJalaliBudget(MONTHLY_31_JALALI)
        assertEquals(7, exportedVersion())
    }

    @Test
    fun aJalaliTransactionAloneMarksTheBackup() {
        insertStartedTransaction(MONTHLY_31_JALALI)
        assertEquals(7, exportedVersion())
    }

    @Test
    fun aJalaliTransferAloneMarksTheBackup() {
        insertStartedTransfer(MONTHLY_31_JALALI)
        assertEquals(7, exportedVersion())
    }

    @Test
    fun aBackupWithOnlyGregorianRulesKeepsTheOlderVersion() {
        assertEquals(6, exportedVersion())
        insertJalaliBudget("FREQ=MONTHLY")
        insertStartedTransaction("FREQ=MONTHLY")
        insertStartedTransfer("FREQ=MONTHLY")
        assertEquals(6, exportedVersion())
    }

    @Test
    fun aDeletedJalaliRuleDoesNotMarkTheBackup() {
        insertJalaliBudget(MONTHLY_31_JALALI)
        insertStartedTransaction(MONTHLY_31_JALALI)
        insertStartedTransfer(MONTHLY_31_JALALI)
        for (table in listOf("budgets", "recurrent_transactions", "recurrent_transfers")) {
            assertEquals(7, exportedVersion())
            SplitLedger.database(mContext).execSQL("UPDATE $table SET deleted = 1")
        }
        assertEquals(6, exportedVersion())
    }

    private fun exportedVersion(): Int {
        val backup = File(mContext.cacheDir, "version.mwbx")
        val folder = File(mContext.cacheDir, "version_export")
        assertTrue(folder.mkdirs() || folder.isDirectory)
        DefaultBackupExporter(mResolver, backup, null).exportDatabase(folder)
        val json = ZipFile(backup).use { zip ->
            zip.getInputStream(zip.getEntry("databases/database.json")).use { it.reader().readText() }
        }
        assertTrue(backup.delete())
        return JSONObject(json).getJSONObject("header").getInt("version_code")
    }

    private fun exportAndRestore() {
        val backup = File(mContext.cacheDir, "jalali.mwbx")
        val exportFolder = File(mContext.cacheDir, "jalali_export")
        val importFolder = File(mContext.cacheDir, "jalali_import")
        assertTrue(exportFolder.mkdirs() && importFolder.mkdirs())
        DefaultBackupExporter(mResolver, backup, null).exportDatabase(exportFolder)
        SplitLedger.database(mContext).execSQL("DELETE FROM recurrent_transactions")
        SplitLedger.database(mContext).execSQL("DELETE FROM recurrent_transfers")
        SplitLedger.database(mContext).execSQL("DELETE FROM budgets")
        try {
            DefaultBackupImporter(mContext, backup, null).importDatabase(importFolder,
                    mContext.getDatabasePath(SQLDatabaseImporter.DATABASE_NAME).parentFile!!)
        } finally {
            DataContentProvider.closeStagingDatabase()
        }
    }

    private fun assertJalaliPeriods() {
        val periods = storedPeriods().map { it.split(" ") }
        val starts = listOf("2025-09-22", "2025-10-22", "2025-11-21", "2025-12-21", "2026-01-20", "2026-02-19", "2026-03-20", "2026-04-20",
                "2026-05-21", "2026-06-21", "2026-07-22", "2026-08-22", "2026-09-22", "2026-10-22", "2026-11-21", "2026-12-21")
        assertTrue(periods.size >= 8)
        assertEquals(starts.take(periods.size), periods.take(starts.size).map { it[0] })
        for ((period, next) in periods.zipWithNext()) {
            assertEquals(next[0], DateUtils.getSQLDateString(DateUtils.addDays(DateUtils.getCalendar(DateUtils.getDateFromSQLDateString(period[1])), 1)))
            assertEquals("null", period[2])
        }
        assertEquals(MONTHLY_31_JALALI, periods.last()[2])
        assertTrue(periods.last()[1] >= DateUtils.getSQLDateString(Date()))
    }

    private fun storedPeriods(): List<String> {
        val periods: MutableList<String> = ArrayList()
        mResolver.query(DataContentProvider.CONTENT_BUDGETS, arrayOf(Contract.Budget.START_DATE, Contract.Budget.END_DATE, Contract.Budget.RULE),
                null, null, Contract.Budget.START_DATE + " ASC")!!.use {
            while (it.moveToNext()) {
                periods.add("${it.getString(0)} ${it.getString(1)} ${it.getString(2)}")
            }
        }
        return periods
    }

    private fun postedTransactionDays(): List<String> {
        val days: MutableList<String> = ArrayList()
        mResolver.query(DataContentProvider.CONTENT_TRANSACTIONS, arrayOf(Contract.Transaction.DATE), null, null,
                Contract.Transaction.DATE + " ASC")!!.use {
            while (it.moveToNext()) {
                days.add(it.getString(0).substring(0, 10))
            }
        }
        return days
    }

    private fun setOccurrences(uri: Uri, lastColumn: String, last: String, nextColumn: String, next: String) {
        val values = ContentValues()
        values.put(lastColumn, last)
        values.put(nextColumn, next)
        assertEquals(1, mResolver.update(uri, values, null, null))
    }

    private fun insertJalaliBudget(rule: String) {
        val values = monthlyBudget(Contract.BudgetType.EXPENSES, 100000L, "2025-09-22", "2025-10-21")
        values.put(Contract.Budget.RULE, rule)
        mResolver.insert(DataContentProvider.CONTENT_BUDGETS, values)
    }

    private fun insertStartedTransaction(rule: String): Long {
        val values = ContentValues()
        values.put(Contract.RecurrentTransaction.MONEY, 1000L)
        values.put(Contract.RecurrentTransaction.DESCRIPTION, "Rent")
        values.put(Contract.RecurrentTransaction.CATEGORY_ID, mCategory)
        values.put(Contract.RecurrentTransaction.DIRECTION, Contract.Direction.EXPENSE)
        values.put(Contract.RecurrentTransaction.WALLET_ID, mWalletA)
        values.put(Contract.RecurrentTransaction.CONFIRMED, true)
        values.put(Contract.RecurrentTransaction.COUNT_IN_TOTAL, true)
        values.put(Contract.RecurrentTransaction.START_DATE, "2025-09-22")
        values.put(Contract.RecurrentTransaction.RULE, rule)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_RECURRENT_TRANSACTIONS, values)!!)
    }

    private fun insertStartedTransfer(rule: String): Long {
        val values = ContentValues()
        values.put(Contract.RecurrentTransfer.DESCRIPTION, "Rent")
        values.put(Contract.RecurrentTransfer.WALLET_FROM_ID, mWalletA)
        values.put(Contract.RecurrentTransfer.WALLET_TO_ID, mWalletB)
        values.put(Contract.RecurrentTransfer.MONEY_FROM, 900L)
        values.put(Contract.RecurrentTransfer.MONEY_TO, 900L)
        values.put(Contract.RecurrentTransfer.MONEY_TAX, 0L)
        values.put(Contract.RecurrentTransfer.CONFIRMED, true)
        values.put(Contract.RecurrentTransfer.COUNT_IN_TOTAL, true)
        values.put(Contract.RecurrentTransfer.START_DATE, "2025-09-22")
        values.put(Contract.RecurrentTransfer.RULE, rule)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_RECURRENT_TRANSFERS, values)!!)
    }
}
