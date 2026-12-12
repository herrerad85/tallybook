package com.oriondev.moneywallet.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Looper

import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.broadcast.LocalAction
import com.oriondev.moneywallet.model.DataFormat
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.database.data.csv.ImportReviewFixture
import com.oriondev.moneywallet.storage.database.data.csv.ImportReviewFixture.Companion.HEADER
import com.oriondev.moneywallet.storage.preference.PreferenceManager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.util.ReflectionHelpers

import java.io.File

@RunWith(RobolectricTestRunner::class)
class ImportExportIntentServiceSkippedRowsTest {

    private lateinit var mContext: Context
    private lateinit var mFixture: ImportReviewFixture
    private var mFinished: Intent? = null
    private val mReceiver = object : BroadcastReceiver() {

        override fun onReceive(context: Context, intent: Intent) {
            mFinished = intent
        }

    }

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(mContext)
        TestDatabases.useFreshDatabase(mContext)
        mFixture = ImportReviewFixture(mContext)
        LocalBroadcastManager.getInstance(mContext).registerReceiver(mReceiver,
                IntentFilter(LocalAction.ACTION_IMPORT_SERVICE_FINISHED))
    }

    @After
    fun tearDown() {
        LocalBroadcastManager.getInstance(mContext).unregisterReceiver(mReceiver)
    }

    @Test
    fun theSkippedRowsExtraReachesTheImporterAndTheFinishedBroadcastCarriesTheUsualCounts() {
        val file = heldShopThenRoundedBakeryThenDeli()

        run(importIntent(file).putExtra(ImportExportIntentService.SKIPPED_ROWS, intArrayOf(2)))

        val bakeryTwoPointZeroZeroFiveRoundedHalfToEven = "Bakery 200"
        assertEquals(listOf("Shop 500", bakeryTwoPointZeroZeroFiveRoundedHalfToEven), mFixture.saved())
        val finished = mFinished
        assertNotNull(finished)
        assertEquals(1, finished!!.getIntExtra(ImportExportIntentService.ROUNDED_AMOUNTS, -1))
        assertEquals(1, finished.getIntExtra(ImportExportIntentService.ALREADY_SAVED_ROWS, -1))
    }

    @Test
    fun anImportWithoutTheSkippedRowsExtraSavesEveryRowItDidBefore() {
        val file = heldShopThenRoundedBakeryThenDeli()

        run(importIntent(file))

        val bakeryTwoPointZeroZeroFiveRoundedHalfToEven = "Bakery 200"
        assertEquals(listOf("Shop 500", bakeryTwoPointZeroZeroFiveRoundedHalfToEven, "Deli 700"), mFixture.saved())
        val finished = mFinished
        assertNotNull(finished)
        assertEquals(1, finished!!.getIntExtra(ImportExportIntentService.ROUNDED_AMOUNTS, -1))
        assertEquals(1, finished.getIntExtra(ImportExportIntentService.ALREADY_SAVED_ROWS, -1))
    }

    private fun heldShopThenRoundedBakeryThenDeli(): File {
        val checking = mFixture.wallet("Checking", "EUR")
        mFixture.expense(checking, "2026-01-02 10:00:00", 500L, "Shop")
        return mFixture.write(HEADER +
                "Checking,EUR,Food,2026-01-02 10:00:00,-5.00,Shop\n" +
                "Checking,EUR,Food,2026-01-03 10:00:00,-2.005,Bakery\n" +
                "Checking,EUR,Food,2026-01-04 10:00:00,-7.00,Deli\n")
    }

    private fun importIntent(file: File): Intent = Intent(mContext, ImportExportIntentService::class.java)
            .putExtra(ImportExportIntentService.MODE, ImportExportIntentService.MODE_IMPORT)
            .putExtra(ImportExportIntentService.FORMAT, DataFormat.CSV)
            .putExtra(ImportExportIntentService.FILE, file)
            .putExtra(ImportExportIntentService.TOKEN, "t")

    private fun run(intent: Intent) {
        ReflectionHelpers.callInstanceMethod<Any>(Robolectric.setupService(ImportExportIntentService::class.java),
                "onHandleIntent", ReflectionHelpers.ClassParameter.from(Intent::class.java, intent))
        shadowOf(Looper.getMainLooper()).idle()
    }
}
