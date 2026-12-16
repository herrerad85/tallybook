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

package com.oriondev.moneywallet.ui.activity

import android.content.ContentUris
import android.content.ContentValues
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Icon
import com.oriondev.moneywallet.picker.IconPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.ui.view.text.MaterialEditText
import com.oriondev.moneywallet.ui.view.text.NonEmptyTextValidator
import com.oriondev.moneywallet.utils.IconLoader

/**
 * Created by andrea on 06/03/18.
 */
class NewEditPersonActivity : NewEditItemActivity(), IconPicker.Controller {

    companion object {

        private const val TAG_ICON_PICKER = "NewEditPersonActivity::Tag::IconPicker"
    }

    private var mIconView: ImageView? = null
    private var mNameEditText: MaterialEditText? = null
    private var mNoteEditText: MaterialEditText? = null

    private var mIconPicker: IconPicker? = null

    override fun onCreateHeaderView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        val view = inflater!!.inflate(R.layout.layout_header_new_edit_icon_name_item, parent, true)
        mIconView = view.findViewById(R.id.icon_image_view)
        mNameEditText = view.findViewById(R.id.name_edit_text)
        mNameEditText!!.addValidator(NonEmptyTextValidator(this, R.string.error_input_name_not_valid))
        // attach a listener to the views
        mIconView!!.setOnClickListener(object : View.OnClickListener {

            override fun onClick(view: View) {
                mIconPicker!!.showPicker()
            }

        })
    }

    override fun onCreatePanelView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        val view = inflater!!.inflate(R.layout.layout_panel_new_edit_person, parent, true)
        mNoteEditText = view.findViewById(R.id.note_edit_text)
    }

    override fun onViewCreated(savedInstanceState: Bundle?) {
        super.onViewCreated(savedInstanceState)
        var icon: Icon? = null
        if (savedInstanceState == null) {
            if (getMode() == Mode.EDIT_ITEM) {
                val contentResolver = contentResolver
                val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_PEOPLE, getItemId())
                val projection = arrayOf(
                        Contract.Person.ID,
                        Contract.Person.NAME,
                        Contract.Person.ICON,
                        Contract.Person.NOTE
                )
                val cursor = contentResolver.query(uri, projection, null, null, null)
                if (cursor != null) {
                    if (cursor.moveToFirst()) {
                        mNameEditText!!.setText(cursor.getString(cursor.getColumnIndex(Contract.Person.NAME)))
                        icon = IconLoader.parse(cursor.getString(cursor.getColumnIndex(Contract.Person.ICON)))
                        mNoteEditText!!.setText(cursor.getString(cursor.getColumnIndex(Contract.Person.NOTE)))
                    }
                    cursor.close()
                }
            }
        }
        // now we can create pickers with default values or existing item parameters
        // and update all the views according to the data
        val fragmentManager = supportFragmentManager
        mIconPicker = IconPicker.createPicker(fragmentManager, TAG_ICON_PICKER, icon)
        // configure pickers
        mIconPicker!!.listenOn(mNameEditText)
    }

    override fun getActivityTileRes(mode: Mode?): Int {
        when (mode) {
            Mode.NEW_ITEM ->
                return R.string.title_activity_new_person
            Mode.EDIT_ITEM ->
                return R.string.title_activity_edit_person
            else ->
                return -1
        }
    }

    override fun getFieldValues(): Array<String?>? {
        return arrayOf(
                mNameEditText!!.getTextAsString(),
                mIconPicker!!.getCurrentIconWithoutLetters().toString(),
                mNoteEditText!!.getTextAsString()
        )
    }

    override fun onSaveChanges(mode: Mode?) {
        if (mNameEditText!!.validate()) {
            val contentResolver = contentResolver
            val contentValues = ContentValues()
            contentValues.put(Contract.Person.NAME, mNameEditText!!.getTextAsString())
            contentValues.put(Contract.Person.ICON, mIconPicker!!.getCurrentIcon()!!.toString())
            contentValues.put(Contract.Person.NOTE, mNoteEditText!!.getTextAsString())
            when (mode!!) {
                Mode.NEW_ITEM -> {
                    contentResolver.insert(DataContentProvider.CONTENT_PEOPLE, contentValues)
                }
                Mode.EDIT_ITEM -> {
                    val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_PEOPLE, getItemId())
                    contentResolver.update(uri, contentValues, null, null)
                }
            }
            setResult(RESULT_OK)
            finish()
        }
    }

    override fun onIconChanged(tag: String?, icon: Icon?) {
        IconLoader.loadInto(icon, mIconView)
    }
}
