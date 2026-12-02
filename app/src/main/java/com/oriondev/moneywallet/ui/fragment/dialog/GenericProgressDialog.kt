/*
 * Copyright (c) 2018.
 *
 * This file is part of MoneyWallet.
 *
 * MoneyWallet is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * MoneyWallet is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with MoneyWallet.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.oriondev.moneywallet.ui.fragment.dialog

import android.app.Activity
import android.app.Dialog
import android.os.Bundle
import android.view.View
import android.widget.TextView

import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment

import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.BaseProgressIndicator
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog

import java.text.NumberFormat

/**
 * Created by andre on 22/03/2018.
 */
class GenericProgressDialog : DialogFragment() {

    companion object {

        private const val ARG_TITLE_RES = "GenericProgressDialog::Arguments::TitleRes"
        private const val ARG_CONTENT_RES = "GenericProgressDialog::Arguments::ContentRes"
        private const val ARG_INDETERMINATE = "GenericProgressDialog::Arguments::Indeterminate"

        @JvmStatic
        fun newInstance(title: Int, content: Int, indeterminate: Boolean): GenericProgressDialog {
            val dialog = GenericProgressDialog()
            val arguments = Bundle()
            arguments.putInt(ARG_TITLE_RES, title)
            arguments.putInt(ARG_CONTENT_RES, content)
            arguments.putBoolean(ARG_INDETERMINATE, indeterminate)
            dialog.arguments = arguments
            dialog.isCancelable = false
            return dialog
        }
    }

    private var mProgressIndicator: BaseProgressIndicator<*>? = null
    private var mMessageTextView: TextView? = null
    private var mPercentageTextView: TextView? = null

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val activity: Activity? = activity
        if (activity == null) {
            return super.onCreateDialog(savedInstanceState)
        }
        val arguments: Bundle? = arguments
        val titleRes = if (arguments != null) arguments.getInt(ARG_TITLE_RES) else 0
        val contentRes = if (arguments != null) arguments.getInt(ARG_CONTENT_RES) else 0
        val indeterminate = arguments != null && arguments.getBoolean(ARG_INDETERMINATE)
        val layoutRes = if (indeterminate) R.layout.dialog_progress_indeterminate
                else R.layout.dialog_progress_determinate
        val builder: MaterialAlertDialogBuilder = ThemedDialog.buildMaterialDialog(activity)
        if (titleRes != 0) {
            builder.setTitle(titleRes)
        }
        val dialog: AlertDialog = builder.setCancelable(false).create()
        // The dialog's own context carries the light or dark dialog theme the factory picked, so
        // the layout's theme attributes have to resolve against it and not against the activity.
        // This is the same clone DialogFragment makes for a dialog it inflates a content view for,
        // and it has to be made by hand here because getLayoutInflater() hands back the plain
        // activity inflater while onCreateDialog is still running.
        val view: View = layoutInflater.cloneInContext(dialog.context).inflate(layoutRes, null)
        mProgressIndicator = view.findViewById(R.id.dialog_progress_indicator)
        mProgressIndicator!!.max = 100
        mProgressIndicator!!.setIndicatorColor(ThemedDialog.getAccentColor())
        if (!indeterminate) {
            mProgressIndicator!!.trackColor = ThemedDialog.getIdleColor()
        }
        mMessageTextView = view.findViewById(R.id.dialog_progress_message)
        // Only the determinate layout carries a percentage label.
        mPercentageTextView = view.findViewById(R.id.dialog_progress_percentage)
        setMessage(contentRes)
        setProgress(0)
        dialog.setView(view)
        return dialog
    }

    override fun onDestroyView() {
        super.onDestroyView()
        mProgressIndicator = null
        mMessageTextView = null
        mPercentageTextView = null
    }

    fun updateProgress(contentRes: Int, progress: Int) {
        if (mProgressIndicator == null) {
            return
        }
        setMessage(contentRes)
        setProgress(progress)
    }

    private fun setMessage(contentRes: Int) {
        mMessageTextView!!.setText(if (contentRes != 0) getText(contentRes) else null)
    }

    private fun setProgress(progress: Int) {
        mProgressIndicator!!.progress = progress
        if (mPercentageTextView != null) {
            // material-dialogs wrote this label through its default progressPercentFormat, which
            // is NumberFormat.getPercentInstance().
            val format: NumberFormat = NumberFormat.getPercentInstance()
            mPercentageTextView!!.setText(format.format((progress / mProgressIndicator!!.max.toFloat()).toDouble()))
        }
    }
}
