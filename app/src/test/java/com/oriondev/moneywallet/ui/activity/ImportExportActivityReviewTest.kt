package com.oriondev.moneywallet.ui.activity

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import android.view.View

import androidx.appcompat.widget.Toolbar
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.DataFormat
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.picker.ImportExportFormatPicker
import com.oriondev.moneywallet.picker.WalletPicker
import com.oriondev.moneywallet.service.ImportExportIntentService
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.database.data.csv.CsvImportMapping
import com.oriondev.moneywallet.storage.database.data.csv.ImportReviewFixture
import com.oriondev.moneywallet.storage.database.data.csv.ImportReviewFixture.Companion.HEADER
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.utils.CurrencyManager

import org.junit.After
import org.junit.Assert.assertArrayEquals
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
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowActivity
import org.robolectric.shadows.ShadowDialog

import java.io.File

@RunWith(RobolectricTestRunner::class)
class ImportExportActivityReviewTest {

    companion object {

        private const val SS_IMPORT_FILE = "ImportExportActivity::SavedState::ImportFile"
        private const val SS_IMPORT_MAPPING = "ImportExportActivity::SavedState::ImportMapping"
        private const val TAG_DATA_FORMAT_PICKER = "ImportExportActivity::Tag::DataFormatPicker"
        private const val TAG_IMPORT_WALLET_PICKER = "ImportExportActivity::Tag::ImportWalletPicker"
    }

    private lateinit var mApplication: Application
    private lateinit var mFile: File
    private val mControllers = ArrayList<ActivityController<ImportExportActivity>>()

    @Before
    fun setUp() {
        mApplication = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(mApplication)
        TestDatabases.useFreshDatabase(mApplication)
        mFile = ImportReviewFixture(mApplication).write(HEADER + "Cash,EUR,Food,2026-01-02 10:00:00,-5.00,Shop\n")
    }

    @After
    fun tearDown() {
        for (controller in mControllers) {
            if (!controller.get().isDestroyed) {
                controller.destroy()
            }
        }
    }

    @Test
    fun aValidImportActionOpensTheReviewWithTheStagedFileAndStartsNoImportAndShowsNoWarning() {
        val activity = readyScreen()

        val review = tapImport(activity)

        assertEquals(ImportReviewActivity::class.java.name, review.intent.component!!.className)
        assertEquals(mFile.absolutePath, review.intent.getStringExtra(ImportReviewActivity.FILE))
        assertNull(nextImport())
        assertNull(ShadowDialog.getLatestDialog())
    }

    @Test
    fun aReviewedResultStartsTheImportWithTheSkippedRowsItReturned() {
        val activity = readyScreen()
        val review = tapImport(activity)
        val skippedRowsOneAndThree = intArrayOf(1, 3)

        shadowOf(activity).receiveResult(review.intent, Activity.RESULT_OK,
                Intent().putExtra(ImportReviewActivity.SKIPPED_ROWS, skippedRowsOneAndThree))
        idle()

        val import = nextImport()
        assertNotNull(import)
        assertEquals(mFile, import!!.getSerializableExtra(ImportExportIntentService.FILE))
        assertArrayEquals(skippedRowsOneAndThree, import.getIntArrayExtra(ImportExportIntentService.SKIPPED_ROWS))
    }

    @Test
    fun anImportWithoutReviewResultStartsTheImportWithNoSkippedRows() {
        val activity = readyScreen()
        val review = tapImport(activity)

        shadowOf(activity).receiveResult(review.intent, Activity.RESULT_OK,
                Intent().putExtra(ImportReviewActivity.WITHOUT_REVIEW, true))
        idle()

        val import = nextImport()
        assertNotNull(import)
        assertFalse(import!!.hasExtra(ImportExportIntentService.SKIPPED_ROWS))
    }

    @Test
    fun aCancelledReviewStartsNothing() {
        val activity = readyScreen()
        val review = tapImport(activity)

        shadowOf(activity).receiveResult(review.intent, Activity.RESULT_CANCELED, null)
        idle()

        assertNull(nextImport())
    }

    @Test
    fun aMappedFileOpensTheReviewWithTheMappingCompletedFromTheScreen() {
        val fixture = ImportReviewFixture(mApplication)
        val card = fixture.wallet("Card", "USD")
        val cardIsTheFirstWallet = 1L
        assertEquals(cardIsTheFirstWallet, card)
        mFile = fixture.write("Date;Description;Amount\n01/02/2026;Shop;5.00\n")
        val remembered = fixture.mapping(0L)
        assertEquals(',', remembered.separator)
        assertFalse(remembered.spendingPositive)
        val activity = readyScreen(remembered)
        val picker = activity.supportFragmentManager.findFragmentByTag(TAG_IMPORT_WALLET_PICKER) as WalletPicker
        picker.onWalletSelected(Wallet(card, "Card", null, CurrencyManager.getCurrency("USD"), 0L, 0L))
        activity.findViewById<View>(R.id.import_spending_positive_checkbox).performClick()
        idle()

        val review = tapImport(activity)

        val mapping = review.intent.getSerializableExtra(ImportReviewActivity.MAPPING) as CsvImportMapping?
        assertNotNull("the review was handed the mapping", mapping)
        assertEquals(cardIsTheFirstWallet, mapping!!.walletId)
        assertEquals(';', mapping.separator)
        assertTrue(mapping.spendingPositive)
    }

    private fun readyScreen(mapping: CsvImportMapping? = null): ImportExportActivity {
        val state = Bundle()
        state.putString(SS_IMPORT_FILE, mFile.absolutePath)
        if (mapping != null) {
            state.putSerializable(SS_IMPORT_MAPPING, mapping)
        }
        val intent = Intent(mApplication as Context, ImportExportActivity::class.java)
                .putExtra(ImportExportActivity.MODE, ImportExportActivity.MODE_IMPORT)
        val controller = Robolectric.buildActivity(ImportExportActivity::class.java, intent)
        mControllers.add(controller)
        val activity = controller.setup(state).get()
        val picker = activity.supportFragmentManager.findFragmentByTag(TAG_DATA_FORMAT_PICKER) as ImportExportFormatPicker
        picker.setCurrentFormat(DataFormat.CSV)
        idle()
        return activity
    }

    private fun tapImport(activity: ImportExportActivity): ShadowActivity.IntentForResult {
        activity.findViewById<Toolbar>(R.id.primary_toolbar).menu.performIdentifierAction(R.id.action_import_data, 0)
        idle()
        val started = shadowOf(activity).nextStartedActivityForResult
        assertNotNull("the review screen was opened", started)
        return started
    }

    private fun nextImport(): Intent? {
        while (true) {
            val intent = shadowOf(mApplication).nextStartedService ?: return null
            if (ImportExportIntentService::class.java.name == intent.component?.className) {
                return intent
            }
        }
    }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
    }
}
