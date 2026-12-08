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
import android.content.DialogInterface
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import androidx.loader.app.LoaderManager
import androidx.loader.content.CursorLoader
import androidx.loader.content.Loader
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import android.view.View
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Place
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.ui.activity.NewEditPlaceActivity
import com.oriondev.moneywallet.ui.adapter.recycler.PlaceSelectorCursorAdapter
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog

/**
 * Created by andre on 20/03/2018.
 */
class PlacePickerDialog : DialogFragment(), PlaceSelectorCursorAdapter.Controller, LoaderManager.LoaderCallbacks<Cursor> {

    companion object {

        private const val SS_SELECTED_PLACE = "PlacePickerDialog::SavedState::SelectedPlace"

        private const val DEFAULT_LOADER_ID = 1

        @JvmStatic
        fun newInstance(): PlacePickerDialog {
            return PlacePickerDialog()
        }
    }

    private var mPlace: Place? = null

    private var mCallback: Callback? = null

    private var mRecyclerView: RecyclerView? = null
    private var mMessageTextView: TextView? = null

    private var mCursorAdapter: PlaceSelectorCursorAdapter? = null

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val activity: Activity? = activity
        if (activity == null) {
            return super.onCreateDialog(savedInstanceState)
        }
        if (savedInstanceState != null) {
            mPlace = savedInstanceState.getParcelable(SS_SELECTED_PLACE)
        }
        val view = layoutInflater.inflate(R.layout.dialog_advanced_list, null)
        val dialog = ThemedDialog.buildMaterialDialog(activity)
                .setTitle(R.string.dialog_place_picker_title)
                .setPositiveButton(R.string.action_new, object : DialogInterface.OnClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int) {
                        startActivity(Intent(getActivity(), NewEditPlaceActivity::class.java))
                    }

                })
                .setNegativeButton(android.R.string.cancel, null)
                .setView(view)
                .create()
        mCursorAdapter = PlaceSelectorCursorAdapter(this)
        mRecyclerView = view.findViewById(R.id.recycler_view)
        mMessageTextView = view.findViewById(R.id.message_text_view)
        mRecyclerView!!.layoutManager = LinearLayoutManager(activity)
        mRecyclerView!!.adapter = mCursorAdapter
        mMessageTextView!!.setText(R.string.message_no_place_found)
        mRecyclerView!!.visibility = View.GONE
        mMessageTextView!!.visibility = View.GONE
        LoaderManager.getInstance(this).restartLoader(DEFAULT_LOADER_ID, null, this)
        return dialog
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putParcelable(SS_SELECTED_PLACE, mPlace)
    }

    fun setCallback(callback: Callback?) {
        mCallback = callback
    }

    fun showPicker(fragmentManager: FragmentManager, tag: String?, place: Place?) {
        mPlace = place
        show(fragmentManager, tag)
    }

    override fun onCreateLoader(id: Int, args: Bundle?): Loader<Cursor> {
        val activity: Activity? = activity
        if (activity != null) {
            val uri: Uri = DataContentProvider.CONTENT_PLACES
            val projection = arrayOf(
                    Contract.Place.ID,
                    Contract.Place.NAME,
                    Contract.Place.ICON,
                    Contract.Place.ADDRESS,
                    Contract.Place.LATITUDE,
                    Contract.Place.LONGITUDE
            )
            val sortOrder = Contract.Place.NAME + " COLLATE LOCALIZED"
            return CursorLoader(activity, uri, projection, null, null, sortOrder)
        }
        throw IllegalStateException("Activity is null")
    }

    override fun onLoadFinished(loader: Loader<Cursor>, data: Cursor?) {
        mCursorAdapter!!.swapCursor(data)
        if (data != null && data.count > 0) {
            mRecyclerView!!.visibility = View.VISIBLE
            mMessageTextView!!.visibility = View.GONE
        } else {
            mRecyclerView!!.visibility = View.GONE
            mMessageTextView!!.visibility = View.VISIBLE
        }
    }

    override fun onLoaderReset(loader: Loader<Cursor>) {
        mCursorAdapter!!.swapCursor(null)
    }

    override fun onPlaceSelected(place: Place) {
        mCallback!!.onPlaceSelected(place)
        dismiss()
    }

    override fun isPlaceSelected(id: Long): Boolean {
        return mPlace != null && mPlace!!.getId() == id
    }

    interface Callback {

        fun onPlaceSelected(place: Place?)
    }
}
