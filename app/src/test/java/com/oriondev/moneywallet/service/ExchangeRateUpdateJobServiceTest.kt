package com.oriondev.moneywallet.service

import android.app.NotificationManager
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Looper
import android.util.Log
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.App
import com.oriondev.moneywallet.broadcast.BootBroadcastReceiver
import com.oriondev.moneywallet.broadcast.LocalAction
import com.oriondev.moneywallet.service.currencyapi.CurrencyApiCurrencyRateDownloadIntentService
import com.oriondev.moneywallet.storage.cache.ExchangeRateCache
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.DeletedLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.utils.CurrencyManager

import com.sun.net.httpserver.HttpServer

import org.junit.After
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
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog

import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.nio.charset.StandardCharsets
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExchangeRateUpdateJobServiceTest {

    companion object {

        private const val JOB_ID = 3566
        private const val AUTO_BACKUP_JOB_ID = 3565
        private const val RATES = "{\"date\":\"2026-12-07\",\"usd\":{\"usd\":1,\"eur\":0.5,\"jpy\":150}}"
        private const val HOUR = 60L * 60L * 1000L
    }

    private lateinit var context: Context
    private lateinit var ledger: DeletedLedger
    private lateinit var server: HttpServer
    private lateinit var cache: ExchangeRateCache
    private lateinit var scheduler: JobScheduler
    private lateinit var notifications: NotificationManager
    private val requests = AtomicInteger()
    private var status = 200
    private var beforeAnswer: () -> Unit = {}
    private var originalUrls: List<String> = emptyList()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(context)
        TestDatabases.useFreshDatabase(context)
        ledger = DeletedLedger(context)
        cache = CurrencyManager.getExchangeRateCache()
        forgetStoredRates()
        scheduler = context.getSystemService(JobScheduler::class.java)
        scheduler.cancelAll()
        notifications = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notifications.cancelAll()
        ShadowLog.clear()
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            requests.incrementAndGet()
            beforeAnswer()
            val body = RATES.toByteArray(StandardCharsets.UTF_8)
            exchange.sendResponseHeaders(status, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        originalUrls = CurrencyApiCurrencyRateDownloadIntentService.urls
        CurrencyApiCurrencyRateDownloadIntentService.urls = listOf(url("/primary"), url("/fallback"))
    }

    @After
    fun tearDown() {
        CurrencyApiCurrencyRateDownloadIntentService.urls = originalUrls
        server.stop(0)
        forgetStoredRates()
        scheduler.cancelAll()
        notifications.cancelAll()
    }

    @Test
    fun withTheSwitchOffNothingIsDownloadedEvenWithTwoCurrenciesNeverUpdated() {
        ledger.insertWallet("Cash", "EUR")
        ledger.insertWallet("Bank", "USD")

        assertFalse(ExchangeRateUpdateJobService.runUpdate(context))

        assertEquals(0, requests.get())
        assertEquals(0L, PreferenceManager.getLastExchangeRateUpdateTimestamp())
    }

    @Test
    fun withEveryWalletInOneCurrencyNothingIsDownloaded() {
        PreferenceManager.setExchangeRateDailyUpdateEnabled(true)
        ledger.insertWallet("Cash", "EUR")
        ledger.insertWallet("Bank", "EUR")

        assertFalse(ExchangeRateUpdateJobService.runUpdate(context))

        assertEquals(0, requests.get())
        assertEquals(0L, PreferenceManager.getLastExchangeRateUpdateTimestamp())
    }

    @Test
    fun ratesUpdatedElevenHoursAgoAreNotDownloadedAgain() {
        PreferenceManager.setExchangeRateDailyUpdateEnabled(true)
        ledger.insertWallet("Cash", "EUR")
        ledger.insertWallet("Bank", "USD")
        val updated = System.currentTimeMillis() - 11L * HOUR
        PreferenceManager.setLastExchangeRateUpdateTimestamp(updated)

        assertFalse(ExchangeRateUpdateJobService.runUpdate(context))

        assertEquals(0, requests.get())
        assertEquals(updated, PreferenceManager.getLastExchangeRateUpdateTimestamp())
    }

    @Test
    fun ratesUpdatedThirteenHoursAgoAreDownloadedStoredAndAnnouncedWithoutANotification() {
        PreferenceManager.setExchangeRateDailyUpdateEnabled(true)
        ledger.insertWallet("Cash", "EUR")
        ledger.insertWallet("Bank", "USD")
        PreferenceManager.setLastExchangeRateUpdateTimestamp(System.currentTimeMillis() - 13L * HOUR)
        val broadcasts = AtomicInteger()
        val receiver = object : BroadcastReceiver() {

            override fun onReceive(context: Context, intent: Intent) {
                broadcasts.incrementAndGet()
            }

        }
        LocalBroadcastManager.getInstance(context).registerReceiver(receiver, IntentFilter(LocalAction.ACTION_EXCHANGE_RATES_UPDATED))
        try {
            val before = System.currentTimeMillis()

            assertFalse(ExchangeRateUpdateJobService.runUpdate(context))
            shadowOf(Looper.getMainLooper()).idle()

            assertEquals(1, requests.get())
            assertEquals(0.5, cache.getExchangeRate("USD", "EUR").getRate(), 0.0)
            assertEquals(150.0, cache.getExchangeRate("USD", "JPY").getRate(), 0.0)
            assertTrue(PreferenceManager.getLastExchangeRateUpdateTimestamp() >= before)
            assertEquals(1, broadcasts.get())
            assertEquals(0, shadowOf(notifications).allNotifications.size)
        } finally {
            LocalBroadcastManager.getInstance(context).unregisterReceiver(receiver)
        }
    }

    @Test
    fun withEveryWalletInEurosAndDollarsAsMainCurrencyRatesThirteenHoursOldAreDownloaded() {
        PreferenceManager.setExchangeRateDailyUpdateEnabled(true)
        PreferenceManager.setMainCurrency(context, "USD")
        ledger.insertWallet("Cash", "EUR")
        ledger.insertWallet("Bank", "EUR")
        PreferenceManager.setLastExchangeRateUpdateTimestamp(System.currentTimeMillis() - 13L * HOUR)

        assertFalse(ExchangeRateUpdateJobService.runUpdate(context))

        assertEquals(1, requests.get())
    }

    @Test
    fun withEveryWalletInEurosAndEurosAsMainCurrencyNothingIsDownloaded() {
        PreferenceManager.setExchangeRateDailyUpdateEnabled(true)
        PreferenceManager.setMainCurrency(context, "EUR")
        ledger.insertWallet("Cash", "EUR")
        ledger.insertWallet("Bank", "EUR")
        PreferenceManager.setLastExchangeRateUpdateTimestamp(System.currentTimeMillis() - 13L * HOUR)

        assertFalse(ExchangeRateUpdateJobService.runUpdate(context))

        assertEquals(0, requests.get())
    }

    @Test
    fun aMainCurrencyTheTableDoesNotKnowDoesNotCount() {
        PreferenceManager.setExchangeRateDailyUpdateEnabled(true)
        assertNull(CurrencyManager.getCurrency("XYZ"))
        PreferenceManager.setMainCurrency(context, "XYZ")
        ledger.insertWallet("Cash", "EUR")
        ledger.insertWallet("Bank", "EUR")
        PreferenceManager.setLastExchangeRateUpdateTimestamp(System.currentTimeMillis() - 13L * HOUR)

        assertFalse(ExchangeRateUpdateJobService.runUpdate(context))

        assertEquals(0, requests.get())
    }

    @Test
    fun aDeletedWalletInASecondCurrencyDoesNotCount() {
        PreferenceManager.setExchangeRateDailyUpdateEnabled(true)
        ledger.insertWallet("Cash", "EUR")
        val bank = ledger.insertWallet("Bank", "USD")
        ledger.database().execSQL("UPDATE wallets SET deleted = 1 WHERE wallet_id = $bank")

        assertFalse(ExchangeRateUpdateJobService.runUpdate(context))

        assertEquals(0, requests.get())
    }

    @Test
    fun anArchivedWalletInASecondCurrencyCounts() {
        PreferenceManager.setExchangeRateDailyUpdateEnabled(true)
        ledger.insertWallet("Cash", "EUR")
        val bank = ledger.insertWallet("Bank", "USD")
        val archived = ContentValues()
        archived.put(Contract.Wallet.ARCHIVED, true)
        assertEquals(1, context.contentResolver.update(ContentUris.withAppendedId(DataContentProvider.CONTENT_WALLETS, bank), archived, null, null))

        assertFalse(ExchangeRateUpdateJobService.runUpdate(context))

        assertEquals(1, requests.get())
    }

    @Test
    fun whenBothMirrorsFailTheJobAsksForARetryAndStoresAndShowsNothing() {
        PreferenceManager.setExchangeRateDailyUpdateEnabled(true)
        ledger.insertWallet("Cash", "EUR")
        ledger.insertWallet("Bank", "USD")
        status = 500
        CurrencyApiCurrencyRateDownloadIntentService.urls = listOf(url("/primary"), closedPortUrl())
        PreferenceManager.setLastExchangeRateUpdateTimestamp(1700000000000L)

        assertTrue(ExchangeRateUpdateJobService.runUpdate(context))
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(1, requests.get())
        assertEquals(1700000000000L, PreferenceManager.getLastExchangeRateUpdateTimestamp())
        assertNull(cache.getExchangeRate("USD", "EUR"))
        assertEquals(0, shadowOf(notifications).allNotifications.size)
        assertEquals(listOf("Exchange rate update failed: network connection"), warnings())
    }

    @Test
    fun onOpenExchangeRatesWithNoKeyTheJobAsksForARetryWithoutARequestOrANotification() {
        PreferenceManager.setExchangeRateDailyUpdateEnabled(true)
        PreferenceManager.setCurrentExchangeRateService(PreferenceManager.SERVICE_OPEN_EXCHANGE_RATE)
        assertFalse(PreferenceManager.hasCurrentExchangeRateServiceDefaultApiKey())
        ledger.insertWallet("Cash", "EUR")
        ledger.insertWallet("Bank", "USD")

        assertTrue(ExchangeRateUpdateJobService.runUpdate(context))
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(0, requests.get())
        assertEquals(0L, PreferenceManager.getLastExchangeRateUpdateTimestamp())
        assertEquals(0, shadowOf(notifications).allNotifications.size)
        assertEquals(listOf("Exchange rate update failed: missing or invalid api key, please update the api key in settings in order to use this service"), warnings())
    }

    @Test
    fun aJobStartedWhileAnUpdateIsStillRunningReturnsFalse() {
        PreferenceManager.setExchangeRateDailyUpdateEnabled(true)
        ledger.insertWallet("Cash", "EUR")
        ledger.insertWallet("Bank", "USD")
        val reached = CountDownLatch(1)
        val release = CountDownLatch(1)
        beforeAnswer = {
            reached.countDown()
            release.await(5, TimeUnit.SECONDS)
        }
        val service = Robolectric.buildService(ExchangeRateUpdateJobService::class.java).create().get()
        var worker: Thread? = null
        try {
            assertTrue(service.onStartJob(null))
            assertTrue("the first run never reached the server", reached.await(5, TimeUnit.SECONDS))
            worker = Thread.getAllStackTraces().keys.single { it.name == "exchange-rate-update" }

            assertFalse(service.onStartJob(null))
        } finally {
            release.countDown()
            worker?.join(5_000)
        }
        assertFalse("the update thread outlived the test", worker!!.isAlive)
        assertEquals(1, requests.get())
        assertTrue(shadowOf(service).getIsJobFinished())
        assertFalse(shadowOf(service).getIsRescheduleNeeded())
    }

    @Test
    fun aJobWhoseDownloadFailsAsksTheSchedulerForARetry() {
        PreferenceManager.setExchangeRateDailyUpdateEnabled(true)
        ledger.insertWallet("Cash", "EUR")
        ledger.insertWallet("Bank", "USD")
        status = 500
        CurrencyApiCurrencyRateDownloadIntentService.urls = listOf(url("/primary"), closedPortUrl())
        val reached = CountDownLatch(1)
        val release = CountDownLatch(1)
        beforeAnswer = {
            reached.countDown()
            release.await(5, TimeUnit.SECONDS)
        }
        val service = Robolectric.buildService(ExchangeRateUpdateJobService::class.java).create().get()
        var worker: Thread? = null
        try {
            assertTrue(service.onStartJob(null))
            assertTrue("the run never reached the server", reached.await(5, TimeUnit.SECONDS))
            worker = Thread.getAllStackTraces().keys.single { it.name == "exchange-rate-update" }
        } finally {
            release.countDown()
            worker?.join(5_000)
        }
        assertFalse("the update thread outlived the test", worker!!.isAlive)
        assertEquals(1, requests.get())
        assertTrue(shadowOf(service).getIsJobFinished())
        assertTrue(shadowOf(service).getIsRescheduleNeeded())
    }

    @Test
    fun aJobStartedAfterAnEarlierRunFinishedDownloadsAgain() {
        PreferenceManager.setExchangeRateDailyUpdateEnabled(true)
        ledger.insertWallet("Cash", "EUR")
        ledger.insertWallet("Bank", "USD")
        val firstReached = CountDownLatch(1)
        val firstRelease = CountDownLatch(1)
        beforeAnswer = {
            firstReached.countDown()
            firstRelease.await(5, TimeUnit.SECONDS)
        }
        val service = Robolectric.buildService(ExchangeRateUpdateJobService::class.java).create().get()
        var firstWorker: Thread? = null
        try {
            assertTrue(service.onStartJob(null))
            assertTrue("the first run never reached the server", firstReached.await(5, TimeUnit.SECONDS))
            firstWorker = Thread.getAllStackTraces().keys.single { it.name == "exchange-rate-update" }
        } finally {
            firstRelease.countDown()
            firstWorker?.join(5_000)
        }
        assertFalse("the first update thread outlived the test", firstWorker!!.isAlive)
        PreferenceManager.setLastExchangeRateUpdateTimestamp(System.currentTimeMillis() - 13L * HOUR)
        val secondReached = CountDownLatch(1)
        val secondRelease = CountDownLatch(1)
        beforeAnswer = {
            secondReached.countDown()
            secondRelease.await(5, TimeUnit.SECONDS)
        }
        var secondWorker: Thread? = null
        try {
            assertTrue(service.onStartJob(null))
            assertTrue("the second run never reached the server", secondReached.await(5, TimeUnit.SECONDS))
            secondWorker = Thread.getAllStackTraces().keys.single { it.name == "exchange-rate-update" }
        } finally {
            secondRelease.countDown()
            secondWorker?.join(5_000)
        }
        assertFalse("the second update thread outlived the test", secondWorker!!.isAlive)
        assertEquals(2, requests.get())
    }

    @Test
    fun stoppingARunningJobAsksForItToBeRescheduled() {
        val service = Robolectric.buildService(ExchangeRateUpdateJobService::class.java).create().get()

        assertTrue(service.onStopJob(null))
    }

    @Test
    fun schedulingWithTheSwitchOnQueuesADailyPersistedJobOnAnyNetworkWithBatteryNotLow() {
        assertEquals(35, Build.VERSION.SDK_INT)
        PreferenceManager.setExchangeRateDailyUpdateEnabled(true)

        ExchangeRateUpdateJobService.scheduleExchangeRateUpdateTask(context)

        val job = scheduler.getPendingJob(JOB_ID)
        assertNotNull("no job was queued", job)
        assertEquals(ComponentName(context, ExchangeRateUpdateJobService::class.java), job!!.service)
        assertTrue(job.isPeriodic)
        assertEquals(86400000L, job.intervalMillis)
        assertTrue(job.isPersisted)
        assertEquals(JobInfo.NETWORK_TYPE_ANY, job.networkType)
        assertTrue(job.isRequireBatteryNotLow)
        assertEquals(1800000L, job.initialBackoffMillis)
        assertEquals(JobInfo.BACKOFF_POLICY_EXPONENTIAL, job.backoffPolicy)
    }

    @Test
    fun schedulingWithTheSwitchOffCancelsTheJob() {
        PreferenceManager.setExchangeRateDailyUpdateEnabled(true)
        ExchangeRateUpdateJobService.scheduleExchangeRateUpdateTask(context)
        assertNotNull(scheduler.getPendingJob(JOB_ID))
        PreferenceManager.setExchangeRateDailyUpdateEnabled(false)

        ExchangeRateUpdateJobService.scheduleExchangeRateUpdateTask(context)

        assertNull(scheduler.getPendingJob(JOB_ID))
    }

    @Test
    fun ensuringWithTheSwitchOnAndNoJobQueuesOne() {
        PreferenceManager.setExchangeRateDailyUpdateEnabled(true)

        ExchangeRateUpdateJobService.ensureExchangeRateUpdateTaskScheduled(context)

        assertEquals(86400000L, scheduler.getPendingJob(JOB_ID)!!.intervalMillis)
    }

    @Test
    fun ensuringWithTheSwitchOnLeavesAQueuedJobAsItWas() {
        PreferenceManager.setExchangeRateDailyUpdateEnabled(true)
        scheduler.schedule(JobInfo.Builder(JOB_ID, ComponentName(context, ExchangeRateUpdateJobService::class.java))
                .setPeriodic(172800000L)
                .build())

        ExchangeRateUpdateJobService.ensureExchangeRateUpdateTaskScheduled(context)

        assertEquals(172800000L, scheduler.getPendingJob(JOB_ID)!!.intervalMillis)
    }

    @Test
    fun ensuringWithTheSwitchOffCancelsALeftoverJob() {
        scheduler.schedule(JobInfo.Builder(JOB_ID, ComponentName(context, ExchangeRateUpdateJobService::class.java))
                .setPeriodic(86400000L)
                .build())

        ExchangeRateUpdateJobService.ensureExchangeRateUpdateTaskScheduled(context)

        assertNull(scheduler.getPendingJob(JOB_ID))
    }

    @Test
    fun aRebootWithTheSwitchOnQueuesTheJob() {
        PreferenceManager.setExchangeRateDailyUpdateEnabled(true)

        BootBroadcastReceiver().onReceive(context, Intent("android.intent.action.BOOT_COMPLETED"))

        assertEquals(86400000L, scheduler.getPendingJob(JOB_ID)!!.intervalMillis)
    }

    @Test
    fun theAppStartingWithTheSwitchOnQueuesTheJob() {
        PreferenceManager.setExchangeRateDailyUpdateEnabled(true)

        (context as App).onCreate()

        assertEquals(86400000L, scheduler.getPendingJob(JOB_ID)!!.intervalMillis)
    }

    @Test
    fun aRebootWithTheSwitchOnLeavesAQueuedJobAsItWas() {
        PreferenceManager.setExchangeRateDailyUpdateEnabled(true)
        scheduler.schedule(JobInfo.Builder(JOB_ID, ComponentName(context, ExchangeRateUpdateJobService::class.java))
                .setPeriodic(172800000L)
                .build())

        BootBroadcastReceiver().onReceive(context, Intent("android.intent.action.BOOT_COMPLETED"))

        assertEquals(172800000L, scheduler.getPendingJob(JOB_ID)!!.intervalMillis)
    }

    @Test
    fun theAppStartingWithTheSwitchOnLeavesAQueuedJobAsItWas() {
        PreferenceManager.setExchangeRateDailyUpdateEnabled(true)
        scheduler.schedule(JobInfo.Builder(JOB_ID, ComponentName(context, ExchangeRateUpdateJobService::class.java))
                .setPeriodic(172800000L)
                .build())

        (context as App).onCreate()

        assertEquals(172800000L, scheduler.getPendingJob(JOB_ID)!!.intervalMillis)
    }

    @Test
    fun schedulingCancellingAndEnsuringLeaveTheAutoBackupJobAlone() {
        scheduler.schedule(JobInfo.Builder(AUTO_BACKUP_JOB_ID, ComponentName(context, AutoBackupJobService::class.java))
                .setMinimumLatency(60000L)
                .build())
        PreferenceManager.setExchangeRateDailyUpdateEnabled(true)
        ExchangeRateUpdateJobService.scheduleExchangeRateUpdateTask(context)
        PreferenceManager.setExchangeRateDailyUpdateEnabled(false)
        ExchangeRateUpdateJobService.scheduleExchangeRateUpdateTask(context)
        scheduler.schedule(JobInfo.Builder(JOB_ID, ComponentName(context, ExchangeRateUpdateJobService::class.java))
                .setPeriodic(86400000L)
                .build())
        ExchangeRateUpdateJobService.ensureExchangeRateUpdateTaskScheduled(context)

        assertNull(scheduler.getPendingJob(JOB_ID))
        val backup = scheduler.getPendingJob(AUTO_BACKUP_JOB_ID)
        assertNotNull("the auto backup job is gone", backup)
        assertEquals(ComponentName(context, AutoBackupJobService::class.java), backup!!.service)
        assertEquals(60000L, backup.minLatencyMillis)
    }

    private fun warnings(): List<String> = ShadowLog.getLogsForTag("ExchangeRateUpdate")
            .filter { it.type == Log.WARN }
            .map { it.msg }

    private fun url(path: String): String = "http://127.0.0.1:" + server.address.port + path

    private fun closedPortUrl(): String {
        val socket = ServerSocket(0, 0, InetAddress.getByName("127.0.0.1"))
        val port = socket.localPort
        socket.close()
        return "http://127.0.0.1:$port/fallback"
    }

    private fun forgetStoredRates() {
        val field = cache.javaClass.getDeclaredField("mCacheMemory")
        field.isAccessible = true
        (field.get(cache) as MutableMap<*, *>).clear()
    }
}
