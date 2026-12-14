package com.oriondev.moneywallet.ui.activity

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import android.view.View
import android.widget.CheckBox

import androidx.appcompat.widget.Toolbar
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.DataFormat
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.picker.ImportExportFormatPicker
import com.oriondev.moneywallet.picker.WalletPicker
import com.oriondev.moneywallet.service.ImportExportIntentService
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.database.data.pdf.PdfReportParts
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.view.text.MaterialEditText
import com.oriondev.moneywallet.utils.CurrencyManager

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
import org.robolectric.android.controller.ActivityController

@RunWith(RobolectricTestRunner::class)
class ImportExportActivityPdfPartsTest {

    companion object {

        private const val SS_EXPORT_FOLDER_URI = "ImportExportActivity::SavedState::ExportFolderUri"
        private const val TAG_DATA_FORMAT_PICKER = "ImportExportActivity::Tag::DataFormatPicker"
        private const val TAG_WALLET_PICKER = "ImportExportActivity::Tag::WalletPicker"
        private const val FOLDER = "content://com.android.externalstorage.documents/tree/primary%3ADownload"
    }

    private lateinit var mApplication: Application
    private val mControllers = ArrayList<ActivityController<ImportExportActivity>>()

    @Before
    fun setUp() {
        mApplication = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(mApplication)
        TestDatabases.useFreshDatabase(mApplication)
    }

    @After
    fun tearDown() {
        for (controller in mControllers) {
            if (!controller.get().isDestroyed) {
                controller.destroy()
            }
        }
    }

    private fun launch(mode: Int, state: Bundle? = null): ActivityController<ImportExportActivity> {
        val intent = Intent(mApplication as Context, ImportExportActivity::class.java)
                .putExtra(ImportExportActivity.MODE, mode)
        val controller = Robolectric.buildActivity(ImportExportActivity::class.java, intent)
        mControllers.add(controller)
        if (state != null) {
            controller.setup(state)
        } else {
            controller.setup()
        }
        return controller
    }

    private fun pickFormat(activity: ImportExportActivity, format: DataFormat) {
        val picker = activity.supportFragmentManager.findFragmentByTag(TAG_DATA_FORMAT_PICKER) as ImportExportFormatPicker
        picker.setCurrentFormat(format)
        idle()
    }

    private fun summary(activity: ImportExportActivity): CheckBox {
        return activity.findViewById(R.id.export_pdf_summary_checkbox)
    }

    private fun transactions(activity: ImportExportActivity): CheckBox {
        return activity.findViewById(R.id.export_pdf_transactions_checkbox)
    }

    private fun bothShown(activity: ImportExportActivity): Boolean {
        val summaryShown = summary(activity).visibility == View.VISIBLE
        assertEquals(summaryShown, transactions(activity).visibility == View.VISIBLE)
        return summaryShown
    }

    private fun readyExport(): ImportExportActivity {
        val state = Bundle()
        state.putString(SS_EXPORT_FOLDER_URI, FOLDER)
        val activity = launch(ImportExportActivity.MODE_EXPORT, state).get()
        pickFormat(activity, DataFormat.PDF)
        val wallets = activity.supportFragmentManager.findFragmentByTag(TAG_WALLET_PICKER) as WalletPicker
        wallets.onWalletsSelected(arrayOf(Wallet(1L, "Cash", null, CurrencyManager.getCurrency("EUR"), 0L, 0L)))
        idle()
        return activity
    }

    private fun tapExport(activity: ImportExportActivity) {
        activity.findViewById<Toolbar>(R.id.primary_toolbar).menu.performIdentifierAction(R.id.action_export_data, 0)
        idle()
    }

    private fun formatFieldShowsAnError(activity: ImportExportActivity): Boolean {
        val error = MaterialEditText::class.java.getDeclaredField("mError")
        error.isAccessible = true
        return error.getBoolean(activity.findViewById<MaterialEditText>(R.id.export_format_edit_text))
    }

    private fun nextExport(): Intent? {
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

    @Test
    fun theTwoCheckboxesShowOnlyForAPdfExport() {
        val activity = launch(ImportExportActivity.MODE_EXPORT).get()
        assertFalse(bothShown(activity))

        pickFormat(activity, DataFormat.PDF)
        assertTrue(bothShown(activity))
        pickFormat(activity, DataFormat.CSV)
        assertFalse(bothShown(activity))
        pickFormat(activity, DataFormat.XLS)
        assertFalse(bothShown(activity))

        val importer = launch(ImportExportActivity.MODE_IMPORT).get()
        pickFormat(importer, DataFormat.PDF)
        assertFalse(bothShown(importer))
    }

    @Test
    fun bothAreCheckedTheFirstTimeAndTheLastChoiceIsRestoredOnAFreshLaunch() {
        val first = launch(ImportExportActivity.MODE_EXPORT)
        assertTrue(summary(first.get()).isChecked)
        assertTrue(transactions(first.get()).isChecked)
        summary(first.get()).performClick()
        first.pause().stop().destroy()

        val second = launch(ImportExportActivity.MODE_EXPORT)
        assertFalse(summary(second.get()).isChecked)
        assertTrue(transactions(second.get()).isChecked)
        summary(second.get()).performClick()
        transactions(second.get()).performClick()
        second.pause().stop().destroy()

        val third = launch(ImportExportActivity.MODE_EXPORT).get()
        assertTrue(summary(third).isChecked)
        assertFalse(transactions(third).isChecked)
    }

    @Test
    fun aPdfExportWithNeitherPartCheckedIsRefused() {
        val activity = readyExport()
        categories(activity).performClick()
        summary(activity).performClick()
        transactions(activity).performClick()

        tapExport(activity)

        assertNull(nextExport())
    }

    @Test
    fun tickingEitherPartAfterARefusedExportClearsTheError() {
        val activity = readyExport()
        categories(activity).performClick()
        summary(activity).performClick()
        transactions(activity).performClick()
        tapExport(activity)
        assertTrue(formatFieldShowsAnError(activity))

        transactions(activity).performClick()

        assertFalse(formatFieldShowsAnError(activity))
        transactions(activity).performClick()
        tapExport(activity)
        assertTrue(formatFieldShowsAnError(activity))
        summary(activity).performClick()
        assertFalse(formatFieldShowsAnError(activity))
    }

    @Test
    fun tickingAndUntickingThePartsNeverShowsAnError() {
        val activity = readyExport()

        summary(activity).performClick()
        assertFalse(formatFieldShowsAnError(activity))
        transactions(activity).performClick()
        assertFalse(formatFieldShowsAnError(activity))
        transactions(activity).performClick()
        assertFalse(formatFieldShowsAnError(activity))
        summary(activity).performClick()
        assertFalse(formatFieldShowsAnError(activity))
    }

    @Test
    fun theCheckedPartsTravelWithTheExport() {
        val activity = readyExport()
        categories(activity).performClick()
        tapExport(activity)
        assertEquals(PdfReportParts(true, false, true), nextExport()!!.getSerializableExtra(ImportExportIntentService.PDF_PARTS))

        summary(activity).performClick()
        tapExport(activity)
        assertEquals(PdfReportParts(false, false, true), nextExport()!!.getSerializableExtra(ImportExportIntentService.PDF_PARTS))

        summary(activity).performClick()
        transactions(activity).performClick()
        tapExport(activity)
        val export = nextExport()
        assertNotNull(export)
        assertEquals(PdfReportParts(true, false, false), export!!.getSerializableExtra(ImportExportIntentService.PDF_PARTS))
    }

    @Test
    fun aCsvExportIgnoresTheTwoCheckboxes() {
        val activity = readyExport()
        categories(activity).performClick()
        summary(activity).performClick()
        transactions(activity).performClick()
        pickFormat(activity, DataFormat.CSV)

        tapExport(activity)

        assertNotNull(nextExport())
    }

    private fun categories(activity: ImportExportActivity): CheckBox {
        return activity.findViewById(R.id.export_pdf_categories_checkbox)
    }

    private fun shownBoxes(activity: ImportExportActivity): List<Boolean> {
        return listOf(summary(activity), categories(activity), transactions(activity)).map { it.visibility == View.VISIBLE }
    }

    private fun checkedBoxes(activity: ImportExportActivity): List<Boolean> {
        return listOf(summary(activity), categories(activity), transactions(activity)).map { it.isChecked }
    }

    @Test
    fun theThreeCheckboxesShowOnlyForAPdfExport() {
        val activity = launch(ImportExportActivity.MODE_EXPORT).get()
        assertEquals(listOf(false, false, false), shownBoxes(activity))

        pickFormat(activity, DataFormat.PDF)
        assertEquals(listOf(true, true, true), shownBoxes(activity))
        pickFormat(activity, DataFormat.CSV)
        assertEquals(listOf(false, false, false), shownBoxes(activity))
        pickFormat(activity, DataFormat.XLS)
        assertEquals(listOf(false, false, false), shownBoxes(activity))

        val importer = launch(ImportExportActivity.MODE_IMPORT).get()
        pickFormat(importer, DataFormat.PDF)
        assertEquals(listOf(false, false, false), shownBoxes(importer))
    }

    @Test
    fun allThreeAreCheckedTheFirstTimeAndTheLastChoiceOfEachIsRestoredOnAFreshLaunch() {
        val first = launch(ImportExportActivity.MODE_EXPORT)
        assertEquals(listOf(true, true, true), checkedBoxes(first.get()))
        categories(first.get()).performClick()
        first.pause().stop().destroy()

        val second = launch(ImportExportActivity.MODE_EXPORT)
        assertEquals(listOf(true, false, true), checkedBoxes(second.get()))
        categories(second.get()).performClick()
        summary(second.get()).performClick()
        second.pause().stop().destroy()

        val third = launch(ImportExportActivity.MODE_EXPORT).get()
        assertEquals(listOf(false, true, true), checkedBoxes(third))
    }

    @Test
    fun aPdfExportWithNoneOfTheThreeCheckedIsRefused() {
        val activity = readyExport()
        summary(activity).performClick()
        categories(activity).performClick()
        transactions(activity).performClick()

        tapExport(activity)

        assertNull(nextExport())
        assertTrue(formatFieldShowsAnError(activity))
    }

    @Test
    fun tickingCategoriesAfterARefusedExportClearsTheError() {
        val activity = readyExport()
        summary(activity).performClick()
        categories(activity).performClick()
        transactions(activity).performClick()
        tapExport(activity)
        assertTrue(formatFieldShowsAnError(activity))

        categories(activity).performClick()

        assertFalse(formatFieldShowsAnError(activity))
    }

    @Test
    fun theCheckedPartsOfAllThreeTravelWithTheExport() {
        val activity = readyExport()
        tapExport(activity)
        assertEquals(PdfReportParts(true, true, true), nextExport()!!.getSerializableExtra(ImportExportIntentService.PDF_PARTS))

        summary(activity).performClick()
        transactions(activity).performClick()
        tapExport(activity)
        val export = nextExport()
        assertNotNull(export)
        assertEquals(PdfReportParts(false, true, false), export!!.getSerializableExtra(ImportExportIntentService.PDF_PARTS))
    }
}
