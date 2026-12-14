package com.oriondev.moneywallet.storage.database.data.pdf

import android.content.ContentResolver

import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider

object TopCategoryNameQuery {

    @JvmStatic
    fun read(resolver: ContentResolver): Map<Long, String> {
        val names = HashMap<Long, String>()
        val projection = arrayOf(Contract.Category.ID, Contract.Category.NAME)
        resolver.query(DataContentProvider.CONTENT_CATEGORIES, projection, Contract.Category.PARENT + " IS NULL",
                null, null)?.use { cursor ->
            val id = cursor.getColumnIndexOrThrow(Contract.Category.ID)
            val name = cursor.getColumnIndexOrThrow(Contract.Category.NAME)
            while (cursor.moveToNext()) {
                names[cursor.getLong(id)] = cursor.getString(name).orEmpty()
            }
        }
        return names
    }
}
