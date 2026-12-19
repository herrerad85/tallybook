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

import android.content.DialogInterface
import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.annotation.CallSuper
import androidx.annotation.MenuRes
import androidx.annotation.StringRes
import android.view.MenuItem
import android.widget.Toast

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.ui.activity.base.SinglePanelScrollActivity
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog

import java.util.Arrays
import java.util.Date

/**
 * This activity is an abstract implementation that act as a base for every
 * activity that is capable to insert or modify an item of the application.
 * It simplifies the development creating a much easier api to use.
 */
abstract class NewEditItemActivity : SinglePanelScrollActivity() {

    companion object {

        const val MODE = "NewEditItemActivity::Mode"
        const val ID = "NewEditItemActivity::Id"

        private const val SS_FILLED_VALUES = "NewEditItemActivity::SavedState::FilledValues"
    }

    enum class Mode {

        /**
         * This mode indicates that a new item must be created.
         */
        NEW_ITEM,

        /**
         *  When the mode is EDIT_ITEM, the caller MUST set a valid item id or a RuntimeException
         *  is thrown.
         */
        EDIT_ITEM
    }

    private var mMode: Mode? = null
    private var mId: Long? = null

    private var mFilledValues: Array<String?>? = null

    @CallSuper
    override fun onViewCreated(savedInstanceState: Bundle?) {
        val intent = intent
        if (intent != null) {
            mMode = intent.getSerializableExtra(MODE) as Mode?
            if (mMode != null) {
                if (mMode == Mode.EDIT_ITEM) {
                    mId = intent.getLongExtra(ID, 0L)
                    if (mId!! <= 0L) {
                        throw RuntimeException("Trying to edit an item with an invalid id")
                    }
                } else if (mMode == Mode.NEW_ITEM) {
                    mId = -1L
                }
            } else {
                mMode = Mode.NEW_ITEM
                mId = -1L
            }
        }
    }

    @CallSuper
    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        if (savedInstanceState == null) {
            onFieldsFilled()
        } else {
            mFilledValues = savedInstanceState.getStringArray(SS_FILLED_VALUES)
        }
        if (getFieldValues() != null) {
            onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {

                override fun handleOnBackPressed() {
                    if (!Arrays.equals(mFilledValues, getFieldValues())) {
                        ThemedDialog.buildMaterialDialog(this@NewEditItemActivity)
                                .setTitle(R.string.title_discard_changes)
                                .setPositiveButton(R.string.action_discard, object : DialogInterface.OnClickListener {

                                    override fun onClick(dialog: DialogInterface?, which: Int) {
                                        onDiscardChanges()
                                        finish()
                                    }

                                })
                                .setNegativeButton(R.string.action_keep_editing, null)
                                .show()
                    } else {
                        onDiscardChanges()
                        finish()
                    }
                }

            })
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArray(SS_FILLED_VALUES, mFilledValues)
    }

    @StringRes
    override fun getActivityTitleRes(): Int {
        return getActivityTileRes(mMode)
    }

    protected fun getMode(): Mode? {
        return mMode
    }

    protected fun getItemId(): Long {
        return mId!!
    }

    /**
     * This method is an implementation of the standard {@link SinglePanelActivity#getActivityTitleRes()}
     * to let the sub activity return the correct title according to the current mode.
     * @param mode current mode of the activity.
     * @return the string to set as title.
     */
    @StringRes
    protected abstract fun getActivityTileRes(mode: Mode?): Int

    @MenuRes
    override fun onInflateMenu(): Int {
        return R.menu.menu_new_edit_item
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        val itemId = item.itemId
        if (itemId == R.id.action_save_changes) {
            onSaveChanges(mMode)
        }
        return false
    }

    /**
     * When this method is called, the sub activity should check for data consistency
     * and correctness, then modify the data inside the content provider.
     * @param mode current mode of the activity.
     */
    protected abstract fun onSaveChanges(mode: Mode?)

    /**
     * @return the values of every field the user can change, compared on back with the ones the
     *         editor was filled with to decide whether to ask before closing, or null when the
     *         editor closes without asking.
     */
    protected open fun getFieldValues(): Array<String?>? {
        return null
    }

    protected fun onFieldsFilled() {
        mFilledValues = getFieldValues()
    }

    protected open fun onDiscardChanges() {

    }

    /**
     * Ends a save, saying first that the item is not counted yet when the date it was saved with
     * is ahead of now. The per item lists, the overview and
     * every balance all filter on DATETIME(date) <= DATETIME('now', 'localtime'), so a row dated
     * ahead is written and then counts for nothing, and the save reads as though it did nothing.
     *
     * A toast rather than a dialog, because this activity is closing and a dialog would have to
     * hold it open to be read.
     *
     * The wording says what the balance does rather than where the row is. The editor can close
     * back to another application entirely, or to search, which carries no date filter and does
     * list the row.
     *
     * @param date the date the item was saved with.
     */
    protected fun finishSaveDatedAt(date: Date?) {
        if (date != null && date.after(Date())) {
            Toast.makeText(this, R.string.message_saved_dated_ahead, Toast.LENGTH_LONG).show()
        }
        finish()
    }
}
