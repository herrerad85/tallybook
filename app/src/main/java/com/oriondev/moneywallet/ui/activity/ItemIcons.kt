/*
 * Copyright (c) 2026.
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
import android.content.Context
import android.database.Cursor
import android.net.Uri

import androidx.annotation.StringRes

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.background.SearchRailLoader
import com.oriondev.moneywallet.model.ColorIcon
import com.oriondev.moneywallet.model.Icon
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.ui.fragment.dialog.MultiCategoryPickerDialog
import com.oriondev.moneywallet.utils.IconLoader

import java.io.Serializable

internal object ItemIcons {

    /**
     * The kinds of items that store an icon, in the order they are listed. An update of a kind
     * clears each of its [clearedColumns] that the values lack.
     */
    enum class Kind(@StringRes val title: Int, val uri: Uri, val idColumn: String, val nameColumn: String,
                    val iconColumn: String, val sortOrder: String, vararg val clearedColumns: String) {

        WALLET(R.string.hint_wallets, DataContentProvider.CONTENT_WALLETS, Contract.Wallet.ID,
                Contract.Wallet.NAME, Contract.Wallet.ICON, SearchRailLoader.WALLET_SORT_ORDER),
        CATEGORY(R.string.menu_category, DataContentProvider.CONTENT_CATEGORIES, Contract.Category.ID,
                Contract.Category.NAME, Contract.Category.ICON, MultiCategoryPickerDialog.SORT_ORDER),
        EVENT(R.string.menu_event, DataContentProvider.CONTENT_EVENTS, Contract.Event.ID,
                Contract.Event.NAME, Contract.Event.ICON, Contract.Event.END_DATE + " DESC",
                Contract.Event.NAME, Contract.Event.NOTE, Contract.Event.START_DATE, Contract.Event.END_DATE),
        PLACE(R.string.menu_place, DataContentProvider.CONTENT_PLACES, Contract.Place.ID,
                Contract.Place.NAME, Contract.Place.ICON, Contract.Place.NAME + " COLLATE LOCALIZED ASC",
                Contract.Place.NAME, Contract.Place.ADDRESS, Contract.Place.LATITUDE, Contract.Place.LONGITUDE),
        PERSON(R.string.menu_people, DataContentProvider.CONTENT_PEOPLE, Contract.Person.ID,
                Contract.Person.NAME, Contract.Person.ICON, SearchRailLoader.PEOPLE_SORT_ORDER,
                Contract.Person.NAME, Contract.Person.NOTE),
        DEBT(R.string.menu_debt, DataContentProvider.CONTENT_DEBTS, Contract.Debt.ID,
                Contract.Debt.DESCRIPTION, Contract.Debt.ICON, Contract.Debt.DATE + " DESC"),
        SAVING(R.string.menu_saving, DataContentProvider.CONTENT_SAVINGS, Contract.Saving.ID,
                Contract.Saving.DESCRIPTION, Contract.Saving.ICON, Contract.Saving.ID + " DESC")
    }

    data class Item(val kind: Kind, val id: Long) : Serializable

    /**
     * The text each changed item stored before. An item that is gone, or that already stores the
     * same text, is left out. A letter icon gets its letters from the name of each item.
     */
    fun change(context: Context, items: Collection<Item>, icon: Icon): Map<Item, String?> {
        return write(context, items) { _, name ->
            if (icon is ColorIcon && !icon.isEmoji()) {
                ColorIcon(icon, IconLoader.getColorIconString(name)).toString()
            } else {
                icon.toString()
            }
        }
    }

    fun restore(context: Context, icons: Map<Item, String?>) {
        write(context, icons.keys) { item, _ -> icons[item] }
    }

    private fun write(context: Context, items: Collection<Item>, iconOf: (Item, String?) -> String?): Map<Item, String?> {
        return DataContentProvider.runInOneTransaction(context) {
            val replaced: MutableMap<Item, String?> = LinkedHashMap()
            for (item in items) {
                val kind = item.kind
                val uri = ContentUris.withAppendedId(kind.uri, item.id)
                val projection = arrayOf(kind.iconColumn, kind.nameColumn, *kind.clearedColumns)
                context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val stored = cursor.getString(0)
                        val icon = iconOf(item, cursor.getString(1))
                        if (icon != stored) {
                            val values = readClearedColumns(cursor, kind)
                            values.put(kind.iconColumn, icon)
                            context.contentResolver.update(uri, values, null, null)
                            replaced[item] = stored
                        }
                    }
                }
            }
            replaced
        }
    }

    private fun readClearedColumns(cursor: Cursor, kind: Kind): ContentValues {
        val values = ContentValues()
        for (column in kind.clearedColumns) {
            val index = cursor.getColumnIndexOrThrow(column)
            if (cursor.getType(index) == Cursor.FIELD_TYPE_FLOAT) {
                values.put(column, cursor.getDouble(index))
            } else {
                values.put(column, cursor.getString(index))
            }
        }
        return values
    }
}
