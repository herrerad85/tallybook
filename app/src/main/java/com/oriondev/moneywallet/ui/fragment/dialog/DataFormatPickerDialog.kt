package com.oriondev.moneywallet.ui.fragment.dialog

import android.app.Activity
import android.app.Dialog
import android.os.Bundle
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager

import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.DataFormat
import com.oriondev.moneywallet.ui.adapter.recycler.DataFormatSelectorAdapter
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog

/**
 * Created by andrea on 20/12/18.
 */

class DataFormatPickerDialog : DialogFragment(), DataFormatSelectorAdapter.Controller {

    companion object {

        private const val SS_DATA_FORMATS = "DataFormatPickerDialog::SavedState::DataFormats"
        private const val SS_CURRENT_INDEX = "DataFormatPickerDialog::SavedState::CurrentIndex"

        @JvmStatic
        fun newInstance(): DataFormatPickerDialog {
            return DataFormatPickerDialog()
        }
    }

    private var mCallback: DataFormatPickerDialog.Callback? = null
    private var mDataFormats: Array<DataFormat?>? = null
    private var mIndex: Int = -1

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val activity: Activity? = activity
        if (activity == null) {
            return super.onCreateDialog(savedInstanceState)
        }
        if (savedInstanceState != null) {
            mDataFormats = savedInstanceState.getSerializable(SS_DATA_FORMATS) as Array<DataFormat?>?
            mIndex = savedInstanceState.getInt(SS_CURRENT_INDEX, -1)
        }
        val recyclerView = layoutInflater.inflate(R.layout.dialog_recycler_view, null) as RecyclerView
        recyclerView.layoutManager = LinearLayoutManager(activity)
        recyclerView.adapter = DataFormatSelectorAdapter(mDataFormats as Array<DataFormat>?, this)
        return ThemedDialog.buildMaterialDialog(activity)
                .setTitle(R.string.dialog_data_format_picker_title)
                .setView(recyclerView)
                .show()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putSerializable(SS_DATA_FORMATS, mDataFormats)
        outState.putInt(SS_CURRENT_INDEX, mIndex)
    }

    fun setCallback(callback: DataFormatPickerDialog.Callback?) {
        mCallback = callback
    }

    fun showPicker(fragmentManager: FragmentManager, tag: String?, dataFormats: Array<DataFormat?>?, index: Int) {
        mDataFormats = dataFormats
        mIndex = index
        show(fragmentManager, tag)
    }

    override fun onDataFormatSelected(dataFormat: DataFormat) {
        mCallback!!.onDataFormatSelected(dataFormat)
        dismiss()
    }

    override fun isDataFormatSelected(dataFormat: DataFormat): Boolean {
        return mDataFormats != null && mIndex >= 0 && mIndex < mDataFormats!!.size && mDataFormats!![mIndex] == dataFormat
    }

    interface Callback {

        fun onDataFormatSelected(dataFormat: DataFormat?)
    }
}
