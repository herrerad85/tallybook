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

import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.SyncContentProvider
import com.oriondev.moneywallet.ui.activity.ItemIcons.Item
import com.oriondev.moneywallet.ui.activity.ItemIcons.Kind

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

internal class ItemIconsLedger(context: Context) {

    companion object {

        const val ABACUS = "{\"type\":\"resource\",\"resource\":\"ic_icon_abacus\"}"
        const val PINK_ABACUS = "{\"type\":\"resource\",\"resource\":\"ic_icon_abacus\",\"color\":\"#E91E63\"}"
        const val FLAMINGO = "{\"type\":\"resource\",\"resource\":\"ic_icon_flamingo_float\"}"
        const val PINK_FLAMINGO = "{\"type\":\"resource\",\"resource\":\"ic_icon_flamingo_float\",\"color\":\"#E91E63\"}"
        const val EMOJI = "{\"type\":\"color\",\"color\":\"#E91E63\",\"name\":\"🍕\",\"emoji\":true}"

        const val UNTOUCHED = 1L

        fun letters(color: String, name: String) = "{\"type\":\"color\",\"color\":\"$color\",\"name\":\"$name\"}"
    }

    private val mResolver = context.contentResolver

    fun insertWallet(name: String, icon: String?, archived: Boolean = false): Item = insert(Kind.WALLET, ContentValues().apply {
        put(Contract.Wallet.NAME, name)
        put(Contract.Wallet.ICON, icon)
        put(Contract.Wallet.CURRENCY, "EUR")
        put(Contract.Wallet.START_MONEY, 1250L)
        put(Contract.Wallet.COUNT_IN_TOTAL, true)
        put(Contract.Wallet.ARCHIVED, archived)
        put(Contract.Wallet.NOTE, "wallet note")
        put(Contract.Wallet.GROUP, "Home")
        put(Contract.Wallet.TAG, "wallet tag")
    })

    fun insertCategory(name: String, icon: String): Item = insert(Kind.CATEGORY, ContentValues().apply {
        put(Contract.Category.NAME, name)
        put(Contract.Category.ICON, icon)
        put(Contract.Category.TYPE, Contract.CategoryType.EXPENSE.value)
        put(Contract.Category.SHOW_REPORT, true)
        put(Contract.Category.TAG, "category tag")
    })

    fun insertEvent(name: String, icon: String): Item = insert(Kind.EVENT, ContentValues().apply {
        put(Contract.Event.NAME, name)
        put(Contract.Event.ICON, icon)
        put(Contract.Event.NOTE, "event note")
        put(Contract.Event.START_DATE, "2026-01-05")
        put(Contract.Event.END_DATE, "2026-02-05")
        put(Contract.Event.TAG, "event tag")
    })

    fun insertPlace(name: String, icon: String, latitude: Double?, longitude: Double?): Item {
        val place = insert(Kind.PLACE, ContentValues().apply {
            put(Contract.Place.NAME, name)
            put(Contract.Place.ICON, icon)
            put(Contract.Place.ADDRESS, "1 Main Street")
            put(Contract.Place.TAG, "place tag")
        })
        assertEquals(1, mResolver.update(rawUri(place.kind), ContentValues().apply {
            put("place_latitude", latitude)
            put("place_longitude", longitude)
        }, "place_id = ?", arrayOf(place.id.toString())))
        return place
    }

    fun insertPerson(name: String, icon: String): Item = insert(Kind.PERSON, ContentValues().apply {
        put(Contract.Person.NAME, name)
        put(Contract.Person.ICON, icon)
        put(Contract.Person.NOTE, "person note")
        put(Contract.Person.TAG, "person tag")
    })

    fun insertDebt(description: String, icon: String, wallet: Item, person: Item? = null): Item = insert(Kind.DEBT, ContentValues().apply {
        put(Contract.Debt.TYPE, Contract.DebtType.DEBT.value)
        put(Contract.Debt.DESCRIPTION, description)
        put(Contract.Debt.ICON, icon)
        put(Contract.Debt.DATE, "2026-01-05")
        put(Contract.Debt.EXPIRATION_DATE, "2026-06-05")
        put(Contract.Debt.WALLET_ID, wallet.id)
        put(Contract.Debt.NOTE, "debt note")
        put(Contract.Debt.MONEY, 5000L)
        put(Contract.Debt.ARCHIVED, true)
        put(Contract.Debt.TAG, "debt tag")
        put(Contract.Debt.INSERT_MASTER_TRANSACTION, true)
        if (person != null) {
            put(Contract.Debt.PEOPLE_IDS, "<${person.id}>")
        }
    })

    fun insertSaving(description: String, icon: String, wallet: Item): Item = insert(Kind.SAVING, ContentValues().apply {
        put(Contract.Saving.DESCRIPTION, description)
        put(Contract.Saving.ICON, icon)
        put(Contract.Saving.START_MONEY, 100L)
        put(Contract.Saving.END_MONEY, 9000L)
        put(Contract.Saving.WALLET_ID, wallet.id)
        put(Contract.Saving.END_DATE, "2026-06-05")
        put(Contract.Saving.NOTE, "saving note")
        put(Contract.Saving.COMPLETE, true)
        put(Contract.Saving.TAG, "saving tag")
    })

    fun rename(person: Item, name: String) {
        mResolver.update(ContentUris.withAppendedId(person.kind.uri, person.id), ContentValues().apply {
            put(Contract.Person.NAME, name)
            put(Contract.Person.ICON, iconOf(person))
            put(Contract.Person.NOTE, "new note")
        }, null, null)
    }

    fun delete(item: Item) {
        assertEquals(1, mResolver.delete(ContentUris.withAppendedId(item.kind.uri, item.id), null, null))
    }

    fun iconOf(item: Item): String? = row(item)[iconColumn(item)] as String?

    fun iconColumn(item: Item): String = item.kind.name.lowercase() + "_icon"

    fun row(item: Item): Map<String, Any?> = rows(rawUri(item.kind)).single { it[item.kind.name.lowercase() + "_id"] == item.id }

    fun rowWithoutIcon(item: Item): Map<String, Any?> = row(item) - iconColumn(item) - "last_edit"

    fun peopleOf(debt: Item): String? = mResolver.query(ContentUris.withAppendedId(debt.kind.uri, debt.id),
            arrayOf(Contract.Debt.PEOPLE_IDS), null, null, null)!!.use { cursor ->
        assertTrue(cursor.moveToFirst())
        cursor.getString(0)
    }

    fun transactions(): List<Map<String, Any?>> = rows(SyncContentProvider.CONTENT_TRANSACTION)

    fun everything(): Map<Kind, List<Map<String, Any?>>> = Kind.values().associateWith { rows(rawUri(it)) }

    fun markUntouched() {
        for (uri in Kind.values().map { rawUri(it) } + SyncContentProvider.CONTENT_TRANSACTION) {
            mResolver.update(uri, ContentValues().apply { put("last_edit", UNTOUCHED) }, null, null)
        }
    }

    private fun insert(kind: Kind, values: ContentValues): Item =
            Item(kind, ContentUris.parseId(mResolver.insert(kind.uri, values)!!))

    private fun rawUri(kind: Kind): Uri = when (kind) {
        Kind.WALLET -> SyncContentProvider.CONTENT_WALLETS
        Kind.CATEGORY -> SyncContentProvider.CONTENT_CATEGORIES
        Kind.EVENT -> SyncContentProvider.CONTENT_EVENTS
        Kind.PLACE -> SyncContentProvider.CONTENT_PLACES
        Kind.PERSON -> SyncContentProvider.CONTENT_PEOPLE
        Kind.DEBT -> SyncContentProvider.CONTENT_DEBT
        Kind.SAVING -> SyncContentProvider.CONTENT_SAVING
    }

    private fun rows(uri: Uri): List<Map<String, Any?>> = mResolver.query(uri, null, null, null, null)!!.use { cursor ->
        val rows = mutableListOf<Map<String, Any?>>()
        while (cursor.moveToNext()) {
            rows.add(cursor.columnNames.indices.associate { cursor.getColumnName(it) to valueAt(cursor, it) })
        }
        assertTrue("no column was read from $uri", rows.all { it.size > 3 })
        rows
    }

    private fun valueAt(cursor: Cursor, index: Int): Any? = when (cursor.getType(index)) {
        Cursor.FIELD_TYPE_NULL -> null
        Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(index)
        Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(index)
        else -> cursor.getString(index)
    }
}
