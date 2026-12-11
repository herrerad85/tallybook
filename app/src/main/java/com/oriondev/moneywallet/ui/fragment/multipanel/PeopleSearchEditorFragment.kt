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

package com.oriondev.moneywallet.ui.fragment.multipanel

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup

import androidx.loader.app.LoaderManager
import androidx.loader.content.Loader

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.background.SearchPeopleLoader

import java.text.NumberFormat
import java.util.Collections
import java.util.TreeSet

/**
 * The people on a transaction or a side of a transfer, each with the count it alone matches.
 */
class PeopleSearchEditorFragment : SearchEditorFragment(), LoaderManager.LoaderCallbacks<MutableList<SearchPeopleLoader.Person>> {

    companion object {

        private const val LOADER_ID = 1
    }

    private var mList: ViewGroup? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_search_editor_list, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        mList = view.findViewById<ViewGroup>(R.id.search_list_linear_layout)
        bindClear(view, { getFilter()!!.setPeopleIds(Collections.emptySet()) })
        LoaderManager.getInstance(this).initLoader(LOADER_ID, null, this)
    }

    override fun onCreateLoader(id: Int, args: Bundle?): Loader<MutableList<SearchPeopleLoader.Person>> {
        return SearchPeopleLoader(requireContext())
    }

    override fun onLoadFinished(loader: Loader<MutableList<SearchPeopleLoader.Person>>, people: MutableList<SearchPeopleLoader.Person>?) {
        mList!!.removeAllViews()
        val ticked: Set<Long> = getFilter()!!.getPeopleIds()
        val format = NumberFormat.getIntegerInstance()
        for (person in people!!) {
            val id = person.getId()
            val count = person.getCount()
            val checked = ticked.contains(id)
            // a ticked person stays listed, so the tick can be taken off
            if (count == 0 && !checked) {
                continue
            }
            val description = resources.getQuantityString(R.plurals.search_person_description, count, person.getName(), count)
            addCheckRow(mList, person.getIcon(), person.getName(), format.format(count.toLong()), description, false, checked, { button, isChecked ->
                val ids: MutableSet<Long> = TreeSet(getFilter()!!.getPeopleIds())
                if (isChecked) {
                    ids.add(id)
                } else {
                    ids.remove(id)
                }
                getFilter()!!.setPeopleIds(ids)
                onFilterChanged()
            })
        }
    }

    override fun onLoaderReset(loader: Loader<MutableList<SearchPeopleLoader.Person>>) {
    }
}
