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

package com.oriondev.moneywallet.background

import android.content.Context
import android.net.Uri

import androidx.annotation.StringRes

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Icon
import com.oriondev.moneywallet.model.VectorIcon
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.ui.activity.ItemIcons
import com.oriondev.moneywallet.ui.drawable.DotMatrixDrawable
import com.oriondev.moneywallet.utils.IconLoader

/**
 * Every item with an icon in one section per kind, after a section with the icons the app cannot
 * draw. That one has a row for each missing picture, shared by the items that store the same
 * text, and a row for each item that stores no icon at all.
 */
internal class ItemIconLoader(context: Context) : AbstractGenericLoader<List<ItemIconLoader.Section>>(context) {

    class Section(@StringRes val title: Int, val rows: List<Row>)

    class Row(val title: String?, val usedBy: String?, val icon: Icon?, val items: List<ItemIcons.Item>)

    private class StoredIcon(val item: ItemIcons.Item, val name: String?, val text: String?, val icon: Icon?)

    override fun getObservedUri(): Uri? {
        return DataContentProvider.CONTENT_ALL
    }

    override fun loadInBackground(): List<Section>? {
        val sections: MutableList<Section> = ArrayList()
        val missing: MutableList<StoredIcon> = ArrayList()
        for (kind in ItemIcons.Kind.values()) {
            val (missingOfKind, drawable) = readIcons(kind).partition { isMissing(it.icon) }
            missing.addAll(missingOfKind)
            if (drawable.isNotEmpty()) {
                sections.add(Section(kind.title, drawable.map { Row(it.name, null, it.icon, listOf(it.item)) }))
            }
        }
        if (missing.isNotEmpty()) {
            sections.add(0, Section(R.string.title_missing_icons, buildMissingRows(missing)))
        }
        return sections
    }

    private fun readIcons(kind: ItemIcons.Kind): List<StoredIcon> {
        val icons: MutableList<StoredIcon> = ArrayList()
        val projection = arrayOf(kind.idColumn, kind.nameColumn, kind.iconColumn)
        context.contentResolver.query(kind.uri, projection, null, null, kind.sortOrder)?.use { cursor ->
            while (cursor.moveToNext()) {
                val text = cursor.getString(2)
                icons.add(StoredIcon(ItemIcons.Item(kind, cursor.getLong(0)), cursor.getString(1), text, IconLoader.parse(text)))
            }
        }
        return icons
    }

    private fun isMissing(icon: Icon?): Boolean {
        return icon == null || icon is VectorIcon && icon.getResource(context) == 0
    }

    private fun buildMissingRows(missing: List<StoredIcon>): List<Row> {
        return missing.groupBy { if (it.icon != null) it.text else it.item }.values.map { group ->
            val icon = group[0].icon
            val items = group.map { it.item }
            if (icon is VectorIcon) {
                Row(getPlainName(icon), group.joinToString(", ") { it.name.orEmpty() }, null, items)
            } else {
                Row(group[0].name, null, null, items)
            }
        }
    }

    private fun getPlainName(icon: VectorIcon): String {
        return icon.getResourceName().orEmpty().removePrefix(DotMatrixDrawable.RESOURCE_PREFIX).replace('_', ' ')
    }
}
