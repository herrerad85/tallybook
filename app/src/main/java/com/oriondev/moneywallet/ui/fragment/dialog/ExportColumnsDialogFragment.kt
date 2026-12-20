package com.oriondev.moneywallet.ui.fragment.dialog

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.DialogInterface
import android.os.Bundle
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.data.AbstractDataExporter
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog

/**
 * Created by andrea on 21/12/18.
 */
class ExportColumnsDialogFragment : DialogFragment() {

    companion object {

        private const val SS_CURRENT_INDICES = "ExportColumnsDialogFragment::SavedState::CurrentIndices"
        private const val SS_CHECKED = "ExportColumnsDialogFragment::SavedState::Checked"

        private val COLUMN_NAMES: IntArray = intArrayOf(
                R.string.hint_event,
                R.string.hint_people,
                R.string.hint_place,
                R.string.hint_note,
                R.string.hint_balance
        )

        private val SERVICE_COLUMNS: Array<String> = arrayOf(
                AbstractDataExporter.COLUMN_EVENT,
                AbstractDataExporter.COLUMN_PEOPLE,
                AbstractDataExporter.COLUMN_PLACE,
                AbstractDataExporter.COLUMN_NOTE,
                AbstractDataExporter.COLUMN_BALANCE
        )

        @JvmStatic
        fun newInstance(): ExportColumnsDialogFragment {
            return ExportColumnsDialogFragment()
        }

        @JvmStatic
        @SuppressLint("UseRequireInsteadOfGet")
        fun getColumnNameFromIndices(context: Context?, indices: Array<Int?>?): Array<String?>? {
            if (indices != null) {
                val columnNames = arrayOfNulls<String>(indices.size)
                for (i in 0 until indices.size) {
                    columnNames[i] = context!!.getString(COLUMN_NAMES[indices[i]!!])
                }
                return columnNames
            }
            return null
        }

        @JvmStatic
        fun getCursorColumnsFromIndices(indices: Array<Int?>?): Array<String?>? {
            if (indices != null) {
                val columnNames = arrayOfNulls<String>(indices.size)
                for (i in 0 until indices.size) {
                    columnNames[i] = SERVICE_COLUMNS[indices[i]!!]
                }
                return columnNames
            }
            return null
        }
    }

    private var mCallback: Callback? = null
    private var mIndices: Array<Int?>? = null
    private var mChecked: BooleanArray? = null

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val activity: Activity? = activity
        if (activity == null) {
            return super.onCreateDialog(savedInstanceState)
        }
        if (savedInstanceState != null) {
            mIndices = savedInstanceState.getSerializable(SS_CURRENT_INDICES) as Array<Int?>?
            mChecked = savedInstanceState.getBooleanArray(SS_CHECKED)
        } else {
            mChecked = null
        }
        val items = arrayOfNulls<String>(COLUMN_NAMES.size)
        for (i in 0 until COLUMN_NAMES.size) {
            items[i] = getString(COLUMN_NAMES[i])
        }
        if (mChecked == null || mChecked!!.size != items.size) {
            mChecked = BooleanArray(items.size)
            if (mIndices != null) {
                for (index in mIndices!!) {
                    mChecked!![index!!] = true
                }
            }
        }
        return ThemedDialog.buildMaterialDialog(activity)
                .setTitle(R.string.dialog_export_optional_columns_title)
                .setMultiChoiceItems(items, mChecked, object : DialogInterface.OnMultiChoiceClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int, isChecked: Boolean) {
                        mChecked!![which] = isChecked
                    }

                })
                .setPositiveButton(android.R.string.ok, object : DialogInterface.OnClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int) {
                        val indices: MutableList<Int?> = ArrayList()
                        for (i in 0 until mChecked!!.size) {
                            if (mChecked!![i]) {
                                indices.add(i)
                            }
                        }
                        mIndices = indices.toTypedArray()
                        mCallback!!.onExportColumnsSelected(mIndices)
                    }

                })
                .setNegativeButton(android.R.string.cancel, null)
                .show()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putSerializable(SS_CURRENT_INDICES, mIndices)
        outState.putBooleanArray(SS_CHECKED, mChecked)
    }

    fun setCallback(callback: Callback?) {
        mCallback = callback
    }

    fun showPicker(fragmentManager: FragmentManager, tag: String?, indices: Array<Int?>?) {
        mIndices = indices
        show(fragmentManager, tag)
    }

    interface Callback {

        fun onExportColumnsSelected(indices: Array<Int?>?)
    }
}
