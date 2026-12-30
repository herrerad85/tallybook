package com.oriondev.moneywallet.ui.activity

import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.MenuRes
import androidx.documentfile.provider.DocumentFile
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.CompoundButton

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.broadcast.LocalAction
import com.oriondev.moneywallet.model.DataFormat
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.picker.DateTimePicker
import com.oriondev.moneywallet.picker.ExportColumnsPicker
import com.oriondev.moneywallet.picker.ImportExportFormatPicker
import com.oriondev.moneywallet.picker.WalletPicker
import com.oriondev.moneywallet.service.ImportExportIntentService
import com.oriondev.moneywallet.storage.database.data.csv.CsvImportMapping
import com.oriondev.moneywallet.storage.database.data.pdf.PdfReportParts
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.base.SinglePanelActivity
import com.oriondev.moneywallet.ui.fragment.dialog.GenericProgressDialog
import com.oriondev.moneywallet.ui.view.text.MaterialEditText
import com.oriondev.moneywallet.ui.view.text.Validator
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.DateFormatter

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.ArrayList
import java.util.Date
import java.util.Arrays
import java.util.Locale
import java.util.Objects
import java.util.UUID
import java.util.function.BooleanSupplier
import java.util.function.IntConsumer

/**
 * Created by andrea on 19/12/18.
 */
class ImportExportActivity : SinglePanelActivity(), ImportExportFormatPicker.Controller, DateTimePicker.Controller, WalletPicker.MultiWalletController, WalletPicker.SingleWalletController, ExportColumnsPicker.Controller {

    companion object {

        const val MODE = "ImportExportActivity::Argument::Mode"

        const val MODE_EXPORT = 0
        const val MODE_IMPORT = 1

        private const val TAG_DATA_FORMAT_PICKER = "ImportExportActivity::Tag::DataFormatPicker"
        private const val TAG_START_DATE_TIME_PICKER = "ImportExportActivity::Tag::StartDateTimePicker"
        private const val TAG_END_DATE_TIME_PICKER = "ImportExportActivity::Tag::EndDateTimePicker"
        private const val TAG_WALLET_PICKER = "ImportExportActivity::Tag::WalletPicker"
        private const val TAG_IMPORT_WALLET_PICKER = "ImportExportActivity::Tag::ImportWalletPicker"
        private const val TAG_COLUMNS_PICKER = "ImportExportActivity::Tag::ColumnsPicker"
        private const val TAG_PROGRESS_DIALOG = "ImportExportActivity::tag::GenericProgressDialog"

        private const val SS_IMPORT_FILE = "ImportExportActivity::SavedState::ImportFile"
        private const val SS_EXPORT_FOLDER_URI = "ImportExportActivity::SavedState::ExportFolderUri"
        private const val SS_IMPORT_MAPPING = "ImportExportActivity::SavedState::ImportMapping"
        const val SS_TOKEN = "ImportExportActivity::SavedState::Token"

        // data files are small, so the copy runs synchronously on the calling thread
        @Throws(IOException::class)
        private fun copyStream(input: InputStream, output: OutputStream) {
            val buffer = ByteArray(8192)
            var read = input.read(buffer)
            while (read != -1) {
                output.write(buffer, 0, read)
                read = input.read(buffer)
            }
            output.flush()
        }
    }

    private lateinit var mImportFormatEditText: MaterialEditText
    private lateinit var mExportFormatEditText: MaterialEditText
    private lateinit var mExportCsvNoTransfersTextView: View
    private lateinit var mStartDateEditText: MaterialEditText
    private lateinit var mEndDateEditText: MaterialEditText
    private lateinit var mWalletsEditText: MaterialEditText
    private lateinit var mImportFileEditText: MaterialEditText
    private lateinit var mExportFolderEditText: MaterialEditText
    private lateinit var mExportColumnsEditText: MaterialEditText
    private lateinit var mUniqueWalletCheckbox: CheckBox
    private lateinit var mPdfSummaryCheckbox: CheckBox
    private lateinit var mPdfCategoriesCheckbox: CheckBox
    private lateinit var mPdfTransactionsCheckbox: CheckBox
    private lateinit var mPdfLandscapeCheckbox: CheckBox
    private lateinit var mImportMappingLayout: View
    private lateinit var mImportWalletEditText: MaterialEditText
    private lateinit var mDateColumnEditText: MaterialEditText
    private lateinit var mAmountColumnEditText: MaterialEditText
    private lateinit var mDescriptionColumnEditText: MaterialEditText
    private lateinit var mNoteColumnEditText: MaterialEditText
    private lateinit var mCategoryColumnEditText: MaterialEditText
    private lateinit var mDateFormatEditText: MaterialEditText
    private lateinit var mDecimalSeparatorEditText: MaterialEditText
    private lateinit var mSpendingPositiveCheckbox: CheckBox

    private var mDataFormatPicker: ImportExportFormatPicker? = null
    private var mStartDateTimePicker: DateTimePicker? = null
    private var mEndDateTimePicker: DateTimePicker? = null
    private var mWalletPicker: WalletPicker? = null
    private var mExportColumnsPicker: ExportColumnsPicker? = null
    private var mImportWalletPicker: WalletPicker? = null

    // Scoped-storage file access: the user picks files and folders through the Storage
    // Access Framework instead of a raw filesystem browser. Imports are staged into app
    // storage so the File-based importer can read them; exports are written into app
    // storage and then copied into the picked folder through a content uri.
    private lateinit var mImportFileLauncher: ActivityResultLauncher<Array<String>>
    private lateinit var mExportFolderLauncher: ActivityResultLauncher<Uri?>
    private lateinit var mImportReviewLauncher: ActivityResultLauncher<Intent>
    private var mImportFile: File? = null
    private var mExportFolderUri: Uri? = null

    // The header of the staged import file, and the choices made on the mapping section for a
    // file this app did not write. The wallet is held by its own picker.
    private var mImportHeader: CsvImportMapping.Header? = null
    private var mImportMapping = CsvImportMapping()

    private var mMode = 0

    private var mTokens: ArrayList<String?> = ArrayList()

    private var mProgressDialog: GenericProgressDialog? = null
    private var mLocalBroadcastManager: LocalBroadcastManager? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mImportFileLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument(),
                object : ActivityResultCallback<Uri?> {

                    override fun onActivityResult(uri: Uri?) {
                        if (uri != null) {
                            onImportFileSelected(uri)
                        }
                    }

                })
        mExportFolderLauncher = registerForActivityResult(ActivityResultContracts.OpenDocumentTree(),
                object : ActivityResultCallback<Uri?> {

                    override fun onActivityResult(uri: Uri?) {
                        if (uri != null) {
                            onExportFolderSelected(uri)
                        }
                    }

                })
        mImportReviewLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult(),
                object : ActivityResultCallback<ActivityResult> {

                    override fun onActivityResult(result: ActivityResult) {
                        val data = result.data
                        if (result.resultCode == RESULT_OK && data != null) {
                            importData(if (data.getBooleanExtra(ImportReviewActivity.WITHOUT_REVIEW, false))
                                    null else data.getIntArrayExtra(ImportReviewActivity.SKIPPED_ROWS))
                        }
                    }

                })
        if (savedInstanceState != null) {
            val tokens: ArrayList<String?>? = savedInstanceState.getStringArrayList(SS_TOKEN)
            if (tokens != null) {
                mTokens = tokens
            }
            val importPath = savedInstanceState.getString(SS_IMPORT_FILE)
            if (importPath != null) {
                mImportFile = File(importPath)
                mImportFileEditText.setText(mImportFile!!.name)
                try {
                    mImportHeader = CsvImportMapping.readHeader(mImportFile)
                    onImportHeaderRead(savedInstanceState.getSerializable(SS_IMPORT_MAPPING) as CsvImportMapping?)
                } catch (e: IOException) {
                    // the staged copy can no longer be read, so ask for the file again
                    mImportFile = null
                    mImportFileEditText.setText(null)
                } catch (e: RuntimeException) {
                    // the staged copy can no longer be read, so ask for the file again
                    mImportFile = null
                    mImportFileEditText.setText(null)
                }
            }
            val exportFolderUri = savedInstanceState.getString(SS_EXPORT_FOLDER_URI)
            if (exportFolderUri != null) {
                mExportFolderUri = Uri.parse(exportFolderUri)
                val folder = DocumentFile.fromTreeUri(this, mExportFolderUri!!)
                mExportFolderEditText.setText(if (folder != null) folder.name else null)
            }
        }
        val intentFilter = IntentFilter()
        intentFilter.addAction(LocalAction.ACTION_IMPORT_SERVICE_STARTED)
        intentFilter.addAction(LocalAction.ACTION_IMPORT_SERVICE_FINISHED)
        intentFilter.addAction(LocalAction.ACTION_IMPORT_SERVICE_FAILED)
        intentFilter.addAction(LocalAction.ACTION_EXPORT_SERVICE_STARTED)
        intentFilter.addAction(LocalAction.ACTION_EXPORT_SERVICE_FINISHED)
        intentFilter.addAction(LocalAction.ACTION_EXPORT_SERVICE_FAILED)
        mLocalBroadcastManager = LocalBroadcastManager.getInstance(this)
        mLocalBroadcastManager!!.registerReceiver(mLocalBroadcastReceiver, intentFilter)
    }

    public override fun onDestroy() {
        super.onDestroy()
        if (mLocalBroadcastManager != null) {
            mLocalBroadcastManager!!.unregisterReceiver(mLocalBroadcastReceiver)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (mImportFile != null) {
            outState.putString(SS_IMPORT_FILE, mImportFile!!.absolutePath)
        }
        if (mExportFolderUri != null) {
            outState.putString(SS_EXPORT_FOLDER_URI, mExportFolderUri!!.toString())
        }
        outState.putSerializable(SS_IMPORT_MAPPING, mImportMapping)
        outState.putStringArrayList(SS_TOKEN, mTokens)
    }

    override fun onCreatePanelView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        val view = inflater!!.inflate(R.layout.layout_panel_import_export, parent, true)
        mImportFormatEditText = view.findViewById(R.id.import_format_edit_text)
        mExportFormatEditText = view.findViewById(R.id.export_format_edit_text)
        mExportCsvNoTransfersTextView = view.findViewById(R.id.export_csv_no_transfers_text_view)
        mStartDateEditText = view.findViewById(R.id.start_date_edit_text)
        mEndDateEditText = view.findViewById(R.id.end_date_edit_text)
        mWalletsEditText = view.findViewById(R.id.wallets_edit_text)
        mImportFileEditText = view.findViewById(R.id.import_file_edit_text)
        mExportFolderEditText = view.findViewById(R.id.export_folder_edit_text)
        mExportColumnsEditText = view.findViewById(R.id.export_optional_columns_edit_text)
        mUniqueWalletCheckbox = view.findViewById(R.id.export_unique_wallet_checkbox)
        mPdfSummaryCheckbox = view.findViewById(R.id.export_pdf_summary_checkbox)
        mPdfCategoriesCheckbox = view.findViewById(R.id.export_pdf_categories_checkbox)
        mPdfTransactionsCheckbox = view.findViewById(R.id.export_pdf_transactions_checkbox)
        mPdfLandscapeCheckbox = view.findViewById(R.id.export_pdf_landscape_checkbox)
        mImportMappingLayout = view.findViewById(R.id.import_mapping_layout)
        mImportWalletEditText = view.findViewById(R.id.import_wallet_edit_text)
        mDateColumnEditText = view.findViewById(R.id.import_date_column_edit_text)
        mAmountColumnEditText = view.findViewById(R.id.import_amount_column_edit_text)
        mDescriptionColumnEditText = view.findViewById(R.id.import_description_column_edit_text)
        mNoteColumnEditText = view.findViewById(R.id.import_note_column_edit_text)
        mCategoryColumnEditText = view.findViewById(R.id.import_category_column_edit_text)
        mDateFormatEditText = view.findViewById(R.id.import_date_format_edit_text)
        mDecimalSeparatorEditText = view.findViewById(R.id.import_decimal_separator_edit_text)
        mSpendingPositiveCheckbox = view.findViewById(R.id.import_spending_positive_checkbox)
        // check activity mode and update ui
        mMode = getActivityMode()
        mImportFormatEditText.visibility = if (mMode == MODE_IMPORT) View.VISIBLE else View.GONE
        mExportFormatEditText.visibility = if (mMode == MODE_EXPORT) View.VISIBLE else View.GONE
        mStartDateEditText.visibility = if (mMode == MODE_EXPORT) View.VISIBLE else View.GONE
        mEndDateEditText.visibility = if (mMode == MODE_EXPORT) View.VISIBLE else View.GONE
        mWalletsEditText.visibility = if (mMode == MODE_EXPORT) View.VISIBLE else View.GONE
        mImportFileEditText.visibility = if (mMode == MODE_IMPORT) View.VISIBLE else View.GONE
        mExportFolderEditText.visibility = if (mMode == MODE_EXPORT) View.VISIBLE else View.GONE
        mExportColumnsEditText.visibility = if (mMode == MODE_EXPORT) View.VISIBLE else View.GONE
        mUniqueWalletCheckbox.visibility = if (mMode == MODE_EXPORT) View.VISIBLE else View.GONE
        mPdfSummaryCheckbox.isChecked = PreferenceManager.isExportPdfSummaryEnabled()
        mPdfCategoriesCheckbox.isChecked = PreferenceManager.isExportPdfCategoriesEnabled()
        mPdfTransactionsCheckbox.isChecked = PreferenceManager.isExportPdfTransactionsEnabled()
        mPdfLandscapeCheckbox.isChecked = PreferenceManager.isExportPdfLandscapeEnabled()
        // attach listeners to views
        mPdfSummaryCheckbox.setOnCheckedChangeListener(object : CompoundButton.OnCheckedChangeListener {

            override fun onCheckedChanged(buttonView: CompoundButton, isChecked: Boolean) {
                PreferenceManager.setExportPdfSummaryEnabled(isChecked)
                if (isChecked) {
                    mExportFormatEditText.validate()
                }
            }

        })
        mPdfCategoriesCheckbox.setOnCheckedChangeListener(object : CompoundButton.OnCheckedChangeListener {

            override fun onCheckedChanged(buttonView: CompoundButton, isChecked: Boolean) {
                PreferenceManager.setExportPdfCategoriesEnabled(isChecked)
                if (isChecked) {
                    mExportFormatEditText.validate()
                }
            }

        })
        mPdfTransactionsCheckbox.setOnCheckedChangeListener(object : CompoundButton.OnCheckedChangeListener {

            override fun onCheckedChanged(buttonView: CompoundButton, isChecked: Boolean) {
                PreferenceManager.setExportPdfTransactionsEnabled(isChecked)
                if (isChecked) {
                    mExportFormatEditText.validate()
                }
            }

        })
        mPdfLandscapeCheckbox.setOnCheckedChangeListener(object : CompoundButton.OnCheckedChangeListener {

            override fun onCheckedChanged(buttonView: CompoundButton, isChecked: Boolean) {
                PreferenceManager.setExportPdfLandscapeEnabled(isChecked)
            }

        })
        mImportFormatEditText.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                val dataFormats = arrayOf<DataFormat?>(
                        DataFormat.CSV
                )
                mDataFormatPicker!!.showPicker(dataFormats)
            }

        })
        mExportFormatEditText.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                val dataFormats = arrayOf<DataFormat?>(
                        DataFormat.CSV,
                        DataFormat.XLS,
                        DataFormat.PDF
                )
                mDataFormatPicker!!.showPicker(dataFormats)
            }

        })
        mStartDateEditText.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mStartDateTimePicker!!.showDatePicker()
            }

        })
        mStartDateEditText.setOnCancelButtonClickListener(object : MaterialEditText.CancelButtonListener {

            override fun onCancelButtonClick(materialEditText: MaterialEditText): Boolean {
                mStartDateTimePicker!!.setCurrentDateTime(null)
                return false
            }

        })
        mEndDateEditText.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mEndDateTimePicker!!.showDatePicker()
            }

        })
        mEndDateEditText.setOnCancelButtonClickListener(object : MaterialEditText.CancelButtonListener {

            override fun onCancelButtonClick(materialEditText: MaterialEditText): Boolean {
                mEndDateTimePicker!!.setCurrentDateTime(null)
                return false
            }

        })
        mWalletsEditText.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mWalletPicker!!.showMultiWalletPicker()
            }

        })
        mImportFileEditText.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                // accept any mime type: csv files are reported inconsistently by providers
                mImportFileLauncher.launch(arrayOf("*/*"))
            }

        })
        mExportFolderEditText.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mExportFolderLauncher.launch(null)
            }

        })
        // disable edit texts
        mImportFormatEditText.setTextViewMode(true)
        mExportFormatEditText.setTextViewMode(true)
        mStartDateEditText.setTextViewMode(true)
        mEndDateEditText.setTextViewMode(true)
        mWalletsEditText.setTextViewMode(true)
        mImportFileEditText.setTextViewMode(true)
        mExportFolderEditText.setTextViewMode(true)
        mExportColumnsEditText.setTextViewMode(true)
        mImportWalletEditText.setTextViewMode(true)
        mDateColumnEditText.setTextViewMode(true)
        mAmountColumnEditText.setTextViewMode(true)
        mDescriptionColumnEditText.setTextViewMode(true)
        mNoteColumnEditText.setTextViewMode(true)
        mCategoryColumnEditText.setTextViewMode(true)
        mDateFormatEditText.setTextViewMode(true)
        mDecimalSeparatorEditText.setTextViewMode(true)
        mImportWalletEditText.setOnClickListener { v -> mImportWalletPicker!!.showSingleWalletPicker() }
        mDateColumnEditText.setOnClickListener { v -> showColumnPicker(mDateColumnEditText, false,
                mImportMapping.date, { column -> mImportMapping.date = column }) }
        mAmountColumnEditText.setOnClickListener { v -> showColumnPicker(mAmountColumnEditText, false,
                mImportMapping.amount, { column -> mImportMapping.amount = column }) }
        mDescriptionColumnEditText.setOnClickListener { v -> showColumnPicker(mDescriptionColumnEditText, true,
                mImportMapping.description, { column -> mImportMapping.description = column }) }
        mNoteColumnEditText.setOnClickListener { v -> showColumnPicker(mNoteColumnEditText, true,
                mImportMapping.note, { column -> mImportMapping.note = column }) }
        mCategoryColumnEditText.setOnClickListener { v -> showColumnPicker(mCategoryColumnEditText, true,
                mImportMapping.category, { column -> mImportMapping.category = column }) }
        mDateFormatEditText.setOnClickListener { v -> showChoicePicker(mDateFormatEditText,
                CsvImportMapping.DATE_PATTERNS,
                Arrays.asList(*CsvImportMapping.DATE_PATTERNS).indexOf(mImportMapping.datePattern),
                { which -> mImportMapping.datePattern = CsvImportMapping.DATE_PATTERNS[which] }) }
        mDecimalSeparatorEditText.setOnClickListener { v -> showChoicePicker(mDecimalSeparatorEditText,
                arrayOf(getString(R.string.csv_import_decimal_dot), getString(R.string.csv_import_decimal_comma)),
                if (mImportMapping.decimalComma) 1 else 0,
                { which -> mImportMapping.decimalComma = which == 1 }) }
        addRequiredValidator(mImportWalletEditText, R.string.error_input_missing_wallet,
                { mImportWalletPicker!!.isSelected() })
        addRequiredValidator(mDateColumnEditText, R.string.csv_import_error_missing_date_column,
                { mImportMapping.date != CsvImportMapping.NONE })
        addRequiredValidator(mAmountColumnEditText, R.string.csv_import_error_missing_amount_column,
                { mImportMapping.amount != CsvImportMapping.NONE })
        addRequiredValidator(mDateFormatEditText, R.string.csv_import_error_missing_date_format,
                { mImportMapping.datePattern != null })
        // attach validators
        mImportFormatEditText.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_missing_format)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                return mDataFormatPicker!!.isSelected()
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
        mExportFormatEditText.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_missing_format)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                return mDataFormatPicker!!.isSelected()
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
        mExportFormatEditText.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_missing_export_parts)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                return mDataFormatPicker!!.getCurrentFormat() != DataFormat.PDF
                        || mPdfSummaryCheckbox.isChecked || mPdfCategoriesCheckbox.isChecked
                        || mPdfTransactionsCheckbox.isChecked
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
        mWalletsEditText.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_missing_multiple_wallets)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                return mWalletPicker!!.isSelected()
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
        mImportFileEditText.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_missing_input_file)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                return mImportFile != null
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
        mExportFolderEditText.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(R.string.error_input_missing_output_folder)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                return mExportFolderUri != null
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
        mExportColumnsEditText.setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                mExportColumnsPicker!!.showPicker()
            }

        })
        // initialize pickers
        val fragmentManager = supportFragmentManager
        mDataFormatPicker = ImportExportFormatPicker.createPicker(fragmentManager, TAG_DATA_FORMAT_PICKER)
        mStartDateTimePicker = DateTimePicker.createPicker(fragmentManager, TAG_START_DATE_TIME_PICKER, null)
        mEndDateTimePicker = DateTimePicker.createPicker(fragmentManager, TAG_END_DATE_TIME_PICKER, null)
        mWalletPicker = WalletPicker.createPicker(fragmentManager, TAG_WALLET_PICKER, null as Array<Wallet?>?)
        mExportColumnsPicker = ExportColumnsPicker.createPicker(fragmentManager, TAG_COLUMNS_PICKER)
        mImportWalletPicker = WalletPicker.createPicker(fragmentManager, TAG_IMPORT_WALLET_PICKER, null as Wallet?)
        mProgressDialog = fragmentManager.findFragmentByTag(TAG_PROGRESS_DIALOG) as GenericProgressDialog?
    }

    private fun getActivityMode(): Int {
        val intent = intent
        if (intent != null) {
            return intent.getIntExtra(MODE, MODE_EXPORT)
        }
        return MODE_EXPORT
    }

    override fun getActivityTitleRes(): Int {
        when (mMode) {
            MODE_EXPORT ->
                return R.string.title_activity_export_data
            MODE_IMPORT ->
                return R.string.title_activity_import_data
        }
        return 0
    }

    @MenuRes
    override fun onInflateMenu(): Int {
        return R.menu.menu_import_export
    }

    override fun onMenuCreated(menu: Menu) {
        when (mMode) {
            MODE_IMPORT -> {
                menu.findItem(R.id.action_import_data).setVisible(true)
                menu.findItem(R.id.action_export_data).setVisible(false)
            }
            MODE_EXPORT -> {
                menu.findItem(R.id.action_import_data).setVisible(false)
                menu.findItem(R.id.action_export_data).setVisible(true)
            }
        }
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        val itemId = item.itemId
        if (itemId == R.id.action_import_data) {
            if (mImportFormatEditText.validate() && mImportFileEditText.validate() && (!isImportMappingShown() || validateImportMapping())) {
                val intent = Intent(this, ImportReviewActivity::class.java)
                intent.putExtra(ImportReviewActivity.FILE, mImportFile!!.absolutePath)
                if (isImportMappingShown()) {
                    completeImportMapping()
                    intent.putExtra(ImportReviewActivity.MAPPING, mImportMapping)
                }
                mImportReviewLauncher.launch(intent)
            }
        } else if (itemId == R.id.action_export_data) {
            if (mExportFormatEditText.validate() && mWalletsEditText.validate() && mExportFolderEditText.validate()) {
                exportData()
            }
        }
        return false
    }

    fun importData() {
        importData(null)
    }

    private fun importData(skippedRows: IntArray?) {
        val intent = Intent(this, ImportExportIntentService::class.java)
        intent.putExtra(ImportExportIntentService.MODE, ImportExportIntentService.MODE_IMPORT)
        intent.putExtra(ImportExportIntentService.FORMAT, mDataFormatPicker!!.getCurrentFormat())
        intent.putExtra(ImportExportIntentService.FILE, mImportFile)
        if (isImportMappingShown()) {
            completeImportMapping()
            intent.putExtra(ImportExportIntentService.MAPPING, mImportMapping)
        }
        if (skippedRows != null) {
            intent.putExtra(ImportExportIntentService.SKIPPED_ROWS, skippedRows)
        }
        val token = UUID.randomUUID().toString()
        mTokens.add(token)
        intent.putExtra(ImportExportIntentService.TOKEN, token)
        startService(intent)
    }

    private fun completeImportMapping() {
        mImportMapping.separator = mImportHeader!!.separator
        mImportMapping.spendingPositive = mSpendingPositiveCheckbox.isChecked
        PreferenceManager.setCsvImportMapping(CsvImportMapping.signature(mImportHeader!!.cells), mImportMapping.encode())
        val wallet = mImportWalletPicker!!.getCurrentWallet()
        mImportMapping.walletId = wallet!!.getId()
    }

    fun exportData() {
        val intent = Intent(this, ImportExportIntentService::class.java)
        intent.putExtra(ImportExportIntentService.MODE, ImportExportIntentService.MODE_EXPORT)
        intent.putExtra(ImportExportIntentService.FORMAT, mDataFormatPicker!!.getCurrentFormat())
        intent.putExtra(ImportExportIntentService.START_DATE, mStartDateTimePicker!!.getCurrentDateTime())
        intent.putExtra(ImportExportIntentService.END_DATE, mEndDateTimePicker!!.getCurrentDateTime())
        intent.putExtra(ImportExportIntentService.WALLETS, mWalletPicker!!.getCurrentWallets())
        // the exporter writes into app storage; the result is copied to the picked
        // folder once the service reports the export finished
        intent.putExtra(ImportExportIntentService.FOLDER, getExportCacheDir())
        intent.putExtra(ImportExportIntentService.UNIQUE_WALLET, mUniqueWalletCheckbox.isChecked)
        intent.putExtra(ImportExportIntentService.OPTIONAL_COLUMNS, mExportColumnsPicker!!.getCurrentServiceColumns())
        intent.putExtra(ImportExportIntentService.PDF_PARTS, PdfReportParts(mPdfSummaryCheckbox.isChecked,
                mPdfCategoriesCheckbox.isChecked, mPdfTransactionsCheckbox.isChecked))
        intent.putExtra(ImportExportIntentService.PDF_LANDSCAPE, mPdfLandscapeCheckbox.isChecked)
        val token = UUID.randomUUID().toString()
        mTokens.add(token)
        intent.putExtra(ImportExportIntentService.TOKEN, token)
        startService(intent)
    }

    private fun onImportFileSelected(uri: Uri) {
        // a wallet picked for the previous file must not carry over to this one
        mImportWalletPicker!!.onWalletSelected(null)
        try {
            var displayName = queryDisplayName(uri)
            if (TextUtils.isEmpty(displayName)) {
                displayName = "import"
            }
            // stage the selected content into app storage so the File-based importer can read it
            val staged = File(cacheDir, "import_" + displayName!!.replace('/', '_'))
            contentResolver.openInputStream(uri).use { input ->
                FileOutputStream(staged).use { output ->
                    if (input == null) {
                        throw IOException("unable to open the selected file")
                    }
                    copyStream(input, output)
                }
            }
            mImportFile = staged
            mImportFileEditText.setText(displayName)
            try {
                mImportHeader = CsvImportMapping.readHeader(staged)
            } catch (e: RuntimeException) {
                // a file with nothing in it, reported the same way as a file that cannot be read
                throw IOException(e.message, e)
            }
            onImportHeaderRead(null)
            // try to detect the file type starting from the file extension
            if (!mDataFormatPicker!!.isSelected()) {
                val dot = displayName.lastIndexOf('.')
                if (dot >= 0) {
                    val extension = displayName.substring(dot).lowercase(Locale.ENGLISH)
                    if (extension == ".csv") {
                        mDataFormatPicker!!.setCurrentFormat(DataFormat.CSV)
                    }
                }
            }
        } catch (e: IOException) {
            mImportFile = null
            mImportFileEditText.setText(null)
            mImportHeader = null
            onImportHeaderRead(null)
            ThemedDialog.buildMaterialDialog(this)
                    .setTitle(R.string.title_failed)
                    .setMessage(getString(R.string.message_data_import_failed, e.message))
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
        }
    }

    /**
     * Shows the mapping section when the staged file was not written by this app, and hides it
     * when it was. A file just picked is filled in from what was last used for a file with the
     * same header, when that still fits it. The wallet never is, since a remembered wallet id can
     * name a different wallet once a backup has been restored.
     *
     * @param chosen the choices to show, which is what a restored screen passes back, or null to
     *               look up the remembered ones.
     */
    private fun onImportHeaderRead(chosen: CsvImportMapping?) {
        var chosen = chosen
        val mapped = mImportHeader != null && !mImportHeader!!.nativeHeader
        mImportMappingLayout.visibility = if (mapped) View.VISIBLE else View.GONE
        if (!mapped) {
            return
        }
        if (chosen == null) {
            chosen = getRememberedImportMapping()
            mSpendingPositiveCheckbox.isChecked = chosen.spendingPositive
        }
        mImportMapping = chosen
        updateImportMappingFields()
    }

    private fun getRememberedImportMapping(): CsvImportMapping {
        val signature = CsvImportMapping.signature(mImportHeader!!.cells)
        val remembered = CsvImportMapping.decode(PreferenceManager.getCsvImportMapping(signature))
        val columns = mImportHeader!!.cells.size
        if (remembered != null && remembered.date < columns && remembered.amount < columns
                && remembered.description < columns && remembered.note < columns
                && remembered.category < columns) {
            return remembered
        }
        return CsvImportMapping()
    }

    private fun isImportMappingShown(): Boolean {
        return mImportMappingLayout.visibility == View.VISIBLE
    }

    private fun validateImportMapping(): Boolean {
        return mImportWalletEditText.validate() && mDateColumnEditText.validate()
                && mAmountColumnEditText.validate() && mDateFormatEditText.validate()
    }

    private fun updateImportMappingFields() {
        mDateColumnEditText.setText(getColumnName(mImportMapping.date))
        mAmountColumnEditText.setText(getColumnName(mImportMapping.amount))
        mDescriptionColumnEditText.setText(getColumnName(mImportMapping.description))
        mNoteColumnEditText.setText(getColumnName(mImportMapping.note))
        mCategoryColumnEditText.setText(getColumnName(mImportMapping.category))
        mDateFormatEditText.setText(mImportMapping.datePattern)
        mDecimalSeparatorEditText.setText(if (mImportMapping.decimalComma)
                R.string.csv_import_decimal_comma else R.string.csv_import_decimal_dot)
    }

    /** The header cell of a column, or its position when the cell is blank and would show nothing. */
    private fun getColumnName(column: Int): String? {
        if (column == CsvImportMapping.NONE) {
            return null
        }
        val name = mImportHeader!!.cells[column].trim { it <= ' ' }
        return if (name.isEmpty()) getString(R.string.csv_import_column_unnamed, column + 1) else name
    }

    private fun showColumnPicker(field: MaterialEditText, optional: Boolean, current: Int, onPicked: IntConsumer) {
        val offset = if (optional) 1 else 0
        val items = arrayOfNulls<String>(mImportHeader!!.cells.size + offset)
        if (optional) {
            items[0] = getString(R.string.csv_import_column_none)
        }
        for (i in 0 until mImportHeader!!.cells.size) {
            items[i + offset] = getColumnName(i)
        }
        showChoicePicker(field, items, current + offset, { which -> onPicked.accept(which - offset) })
    }

    private fun showChoicePicker(field: MaterialEditText, items: Array<String?>, checked: Int, onPicked: IntConsumer) {
        ThemedDialog.buildMaterialDialog(this)
                .setTitle(field.hint)
                .setSingleChoiceItems(items, checked) { dialog, which ->
                    onPicked.accept(which)
                    updateImportMappingFields()
                    dialog.dismiss()
                }
                .show()
    }

    private fun addRequiredValidator(field: MaterialEditText, errorRes: Int, isValid: BooleanSupplier) {
        field.addValidator(object : Validator {

            override fun getErrorMessage(): String {
                return getString(errorRes)
            }

            override fun isValid(charSequence: CharSequence): Boolean {
                return isValid.getAsBoolean()
            }

            override fun autoValidate(): Boolean {
                return false
            }

        })
    }

    private fun onExportFolderSelected(uri: Uri) {
        // the tree grant is valid for this process, which covers the export that follows
        mExportFolderUri = uri
        val folder = DocumentFile.fromTreeUri(this, uri)
        mExportFolderEditText.setText(if (folder != null) folder.name else null)
    }

    private fun getExportCacheDir(): File {
        val directory = File(cacheDir, "export")
        if (!directory.exists()) {
            directory.mkdirs()
        }
        return directory
    }

    @Throws(IOException::class)
    private fun saveExportToSelectedFolder(sourceUri: Uri?, type: String?) {
        if (mExportFolderUri == null || sourceUri == null) {
            throw IOException("missing export destination")
        }
        val folder = DocumentFile.fromTreeUri(this, mExportFolderUri!!)
        if (folder == null) {
            throw IOException("unable to open the destination folder")
        }
        var name = queryDisplayName(sourceUri)
        if (TextUtils.isEmpty(name)) {
            name = sourceUri.lastPathSegment
        }
        // the display name already carries the right extension, so use a neutral mime
        // type to keep the provider from rewriting the file name
        val target = folder.createFile("application/octet-stream", Objects.toString(name, null))
        if (target == null) {
            throw IOException("unable to create the file in the destination folder")
        }
        contentResolver.openInputStream(sourceUri).use { input ->
            contentResolver.openOutputStream(target.uri).use { output ->
                if (input == null || output == null) {
                    throw IOException("unable to copy the export to the destination")
                }
                copyStream(input, output)
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null).use { cursor ->
            if (cursor != null && cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) {
                    return cursor.getString(index)
                }
            }
        }
        return null
    }

    override fun isFloatingActionButtonEnabled(): Boolean {
        // the floating action button is not required here
        return false
    }

    override fun onFormatChanged(tag: String?, format: DataFormat?) {
        if (format != null) {
            when (format) {
                DataFormat.CSV -> {
                    mImportFormatEditText.setText(R.string.hint_data_format_csv)
                    mExportFormatEditText.setText(R.string.hint_data_format_csv)
                    if (mMode == MODE_EXPORT) {
                        mExportColumnsEditText.visibility = View.VISIBLE
                        mExportCsvNoTransfersTextView.visibility = View.VISIBLE
                        setPdfPartsVisibility(View.GONE)
                    }
                }
                DataFormat.XLS -> {
                    mImportFormatEditText.setText(R.string.hint_data_format_xls)
                    mExportFormatEditText.setText(R.string.hint_data_format_xls)
                    if (mMode == MODE_EXPORT) {
                        mExportColumnsEditText.visibility = View.VISIBLE
                        mExportCsvNoTransfersTextView.visibility = View.GONE
                        setPdfPartsVisibility(View.GONE)
                    }
                }
                DataFormat.PDF -> {
                    mImportFormatEditText.setText(R.string.hint_data_format_pdf)
                    mExportFormatEditText.setText(R.string.hint_data_format_pdf)
                    if (mMode == MODE_EXPORT) {
                        mExportColumnsEditText.visibility = View.VISIBLE
                        mExportCsvNoTransfersTextView.visibility = View.GONE
                        setPdfPartsVisibility(View.VISIBLE)
                    }
                }
            }
        } else {
            mImportFormatEditText.setText(null)
            mExportFormatEditText.setText(null)
            mExportColumnsEditText.visibility = View.GONE
            mExportCsvNoTransfersTextView.visibility = View.GONE
            setPdfPartsVisibility(View.GONE)
        }
        onFormatOrWalletChanged()
    }

    private fun setPdfPartsVisibility(visibility: Int) {
        mPdfSummaryCheckbox.visibility = visibility
        mPdfCategoriesCheckbox.visibility = visibility
        mPdfTransactionsCheckbox.visibility = visibility
        mPdfLandscapeCheckbox.visibility = visibility
    }

    override fun onDateTimeChanged(tag: String?, date: Date?) {
        when (tag) {
            TAG_START_DATE_TIME_PICKER -> {
                if (date != null) {
                    DateFormatter.applyDate(mStartDateEditText, date)
                } else {
                    mStartDateEditText.setText(null)
                }
            }
            TAG_END_DATE_TIME_PICKER -> {
                if (date != null) {
                    DateFormatter.applyDate(mEndDateEditText, date)
                } else {
                    mEndDateEditText.setText(null)
                }
            }
        }
    }

    override fun onWalletChanged(tag: String?, wallet: Wallet?) {
        mImportWalletEditText.setText(if (wallet != null) wallet.name else null)
    }

    override fun onWalletListChanged(tag: String?, wallets: Array<Wallet?>?) {
        if (wallets != null && wallets.size > 0) {
            val builder = StringBuilder()
            for (i in 0 until wallets.size) {
                if (i != 0) {
                    builder.append(", ")
                }
                builder.append(wallets[i]!!.name)
            }
            mWalletsEditText.setText(builder)
        } else {
            mWalletsEditText.setText(null)
        }
        onFormatOrWalletChanged()
    }

    private fun onFormatOrWalletChanged() {
        if (mMode == MODE_EXPORT) {
            if (mWalletPicker!!.isSelected()) {
                val wallets = mWalletPicker!!.getCurrentWallets()
                if (wallets != null && wallets.size > 1) {
                    val dataFormat = mDataFormatPicker!!.getCurrentFormat()
                    if (dataFormat != null) {
                        when (dataFormat) {
                            DataFormat.CSV -> {
                                mUniqueWalletCheckbox.visibility = View.GONE
                            }
                            DataFormat.XLS, DataFormat.PDF -> {
                                mUniqueWalletCheckbox.visibility = View.VISIBLE
                            }
                        }
                        return
                    }
                }
            }
        }
        mUniqueWalletCheckbox.visibility = View.GONE
    }

    override fun onExportColumnsChanged(tag: String?, columns: Array<String?>?) {
        if (columns != null && columns.size > 0) {
            val builder = StringBuilder()
            for (i in 0 until columns.size) {
                if (i != 0) {
                    builder.append(", ")
                }
                builder.append(columns[i])
            }
            mExportColumnsEditText.setText(builder)
        } else {
            mExportColumnsEditText.setText(null)
        }
    }

    private val mLocalBroadcastReceiver: BroadcastReceiver = object : BroadcastReceiver() {

        override fun onReceive(context: Context, intent: Intent?) {
            // another import or export screen can be alive underneath and must not react to this one's work
            if (!mTokens.contains(intent!!.getStringExtra(ImportExportIntentService.TOKEN))) {
                return
            }
            val action = intent.action
            if (action != null) {
                when (action) {
                    LocalAction.ACTION_IMPORT_SERVICE_STARTED -> {
                        if (mProgressDialog == null) {
                            mProgressDialog = GenericProgressDialog.newInstance(R.string.title_data_importing, R.string.message_data_import_running, true)
                        }
                        mProgressDialog!!.show(supportFragmentManager, TAG_PROGRESS_DIALOG)
                    }
                    LocalAction.ACTION_IMPORT_SERVICE_FINISHED -> {
                        if (mProgressDialog != null) {
                            mProgressDialog!!.dismissAllowingStateLoss()
                            mProgressDialog = null
                        }
                        // An amount a file carries more precisely than its currency can hold is
                        // rounded on the way in, so the screen that says the import worked says
                        // that too rather than leaving the user to find it in the ledger.
                        val roundedAmounts = intent.getIntExtra(ImportExportIntentService.ROUNDED_AMOUNTS, 0)
                        var message = if (roundedAmounts > 0)
                                getString(R.string.message_data_import_success_rounded, roundedAmounts)
                                else getString(R.string.message_data_import_success)
                        val alreadySavedRows = intent.getIntExtra(ImportExportIntentService.ALREADY_SAVED_ROWS, 0)
                        if (alreadySavedRows > 0) {
                            message += " " + getString(R.string.message_data_import_already_saved, alreadySavedRows)
                        }
                        ThemedDialog.buildMaterialDialog(this@ImportExportActivity)
                                .setTitle(R.string.title_success)
                                .setMessage(message)
                                .setPositiveButton(android.R.string.ok, null)
                                .show()
                    }
                    LocalAction.ACTION_IMPORT_SERVICE_FAILED -> {
                        if (mProgressDialog != null) {
                            mProgressDialog!!.dismissAllowingStateLoss()
                            mProgressDialog = null
                        }
                        val exception = intent.getSerializableExtra(ImportExportIntentService.EXCEPTION) as Exception?
                        ThemedDialog.buildMaterialDialog(this@ImportExportActivity)
                                .setTitle(R.string.title_failed)
                                .setMessage(getString(R.string.message_data_import_failed, exception!!.message))
                                .setPositiveButton(android.R.string.ok, null)
                                .show()
                    }
                    LocalAction.ACTION_EXPORT_SERVICE_STARTED -> {
                        if (mProgressDialog == null) {
                            mProgressDialog = GenericProgressDialog.newInstance(R.string.title_data_exporting, R.string.message_data_export_running, true)
                        }
                        mProgressDialog!!.show(supportFragmentManager, TAG_PROGRESS_DIALOG)
                    }
                    LocalAction.ACTION_EXPORT_SERVICE_FINISHED -> {
                        if (mProgressDialog != null) {
                            mProgressDialog!!.dismissAllowingStateLoss()
                            mProgressDialog = null
                        }
                        val resultUri: Uri? = intent.getParcelableExtra(ImportExportIntentService.RESULT_FILE_URI)
                        val resultType = intent.getStringExtra(ImportExportIntentService.RESULT_FILE_TYPE)
                        try {
                            saveExportToSelectedFolder(resultUri, resultType)
                        } catch (e: IOException) {
                            ThemedDialog.buildMaterialDialog(this@ImportExportActivity)
                                    .setTitle(R.string.title_failed)
                                    .setMessage(getString(R.string.message_data_export_failed, e.message))
                                    .setPositiveButton(android.R.string.ok, null)
                                    .show()
                            return
                        }
                        ThemedDialog.buildMaterialDialog(this@ImportExportActivity)
                                .setTitle(R.string.title_success)
                                .setMessage(R.string.message_data_export_success)
                                .setPositiveButton(android.R.string.ok, object : DialogInterface.OnClickListener {

                                    override fun onClick(dialog: DialogInterface?, which: Int) {
                                        if (resultUri != null) {
                                            val target = Intent(Intent.ACTION_VIEW)
                                            target.setDataAndType(resultUri, resultType)
                                            target.setFlags(Intent.FLAG_ACTIVITY_NO_HISTORY)
                                            target.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            val chooser = Intent.createChooser(target, getString(R.string.action_open))
                                            try {
                                                startActivity(chooser)
                                            } catch (ignore: ActivityNotFoundException) {
                                                // no activity to handle this type of file
                                            }
                                        }
                                    }

                                })
                                .setNegativeButton(android.R.string.cancel, null)
                                .show()
                    }
                    LocalAction.ACTION_EXPORT_SERVICE_FAILED -> {
                        if (mProgressDialog != null) {
                            mProgressDialog!!.dismissAllowingStateLoss()
                            mProgressDialog = null
                        }
                        val exception = intent.getSerializableExtra(ImportExportIntentService.EXCEPTION) as Exception?
                        ThemedDialog.buildMaterialDialog(this@ImportExportActivity)
                                .setTitle(R.string.title_failed)
                                .setMessage(getString(R.string.message_data_export_failed, exception!!.message))
                                .setPositiveButton(android.R.string.ok, null)
                                .show()
                    }
                }
            }
        }

    }
}
