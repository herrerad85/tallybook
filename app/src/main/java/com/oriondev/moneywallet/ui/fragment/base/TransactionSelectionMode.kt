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

package com.oriondev.moneywallet.ui.fragment.base

import android.app.Activity
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.res.Resources
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MenuItem
import android.widget.Toast

import androidx.appcompat.widget.Toolbar
import androidx.fragment.app.Fragment

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Category
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.picker.CategoryPicker
import com.oriondev.moneywallet.picker.WalletPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.DeletedItems
import com.oriondev.moneywallet.storage.database.SQLiteDataException
import com.oriondev.moneywallet.storage.database.SyncContentProvider
import com.oriondev.moneywallet.ui.activity.ToolbarController
import com.oriondev.moneywallet.ui.adapter.recycler.TransactionCursorAdapter
import com.oriondev.moneywallet.ui.fragment.secondary.TransactionItemFragment
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.MoneyFormatter

import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.function.Supplier

/**
 * The selection of a transaction list, drawn on the primary toolbar of the multi panel fragment
 * the list sits in, which is not always the list's own fragment.
 */
open class TransactionSelectionMode : Toolbar.OnMenuItemClickListener {

    companion object {

        private const val SS_SELECTED_IDS = "TransactionSelectionMode::SavedState::SelectedIds"
        private const val TAG_WALLET_PICKER = "TransactionSelectionMode::Tag::WalletPicker"
        private const val TAG_CATEGORY_PICKER = "TransactionSelectionMode::Tag::CategoryPicker"

        private val sDeleteExecutor: Executor = Executors.newSingleThreadExecutor { r -> Thread(r, "TransactionSelectionDelete") }
        private val sMainHandler = Handler(Looper.getMainLooper())

        @JvmStatic
        /*package-local*/ fun deleteTransactions(resolver: ContentResolver, ids: LongArray, deletedAt: Long): DeletedRows {
            val selectionArgs = arrayOf(deletedAt.toString())
            val deleted: MutableList<Long> = ArrayList()
            val refused: MutableSet<Long> = HashSet()
            for (id in ids) {
                val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSACTIONS, id)
                try {
                    if (resolver.delete(DeletedItems.deletedUri(uri), null, selectionArgs) > 0) {
                        deleted.add(id)
                    }
                } catch (e: SQLiteDataException) {
                    refused.add(id)
                }
            }
            return DeletedRows(deleted, refused)
        }

        /**
         * Each reason a row was skipped gets its own sentence, so a split transaction is not sent to
         * a transfer, debt or saving screen it does not belong to.
         *
         * @return the message, or null when nothing was skipped.
         */
        @JvmStatic
        /*package-local*/ fun buildSkippedMessage(resources: Resources, skipped: SkippedRows): String? {
            val message = StringBuilder()
            if (skipped.mRefused > 0) {
                message.append(resources.getQuantityString(R.plurals.message_error_change_selected_transactions,
                        skipped.mRefused, skipped.mRefused))
            }
            if (skipped.mSplit > 0) {
                message.append(if (message.length > 0) "\n\n" else "").append(resources.getQuantityString(
                        R.plurals.message_error_change_split_transactions, skipped.mSplit, skipped.mSplit))
            }
            return if (message.length > 0) message.toString() else null
        }

        // the selection can have changed while the count waited behind a write
        @JvmStatic
        /*package-local*/ fun isSameSelection(selected: LongArray, snapshot: LongArray): Boolean {
            if (snapshot.size == 0 || selected.size != snapshot.size) {
                return false
            }
            val members: MutableSet<Long> = HashSet()
            for (id in selected) {
                members.add(id)
            }
            for (id in snapshot) {
                if (!members.contains(id)) {
                    return false
                }
            }
            return true
        }

        @JvmStatic
        /*package-local*/ fun buildMoveMessage(resources: Resources, resolver: ContentResolver, ids: LongArray,
                                               walletId: Long, walletName: String?, walletIso: String?): String {
            val to = if (walletIso != null) CurrencyManager.getCurrency(walletIso) else null
            var count = 0
            var otherCurrency = 0
            queryStored(resolver, ids, Contract.Transaction.TYPE, Contract.Transaction.WALLET_ID,
                    Contract.Transaction.WALLET_CURRENCY).use { rows ->
                while (rows != null && rows.moveToNext()) {
                    if (rows.getLong(rows.getColumnIndexOrThrow(Contract.Transaction.WALLET_ID)) == walletId) {
                        continue
                    }
                    val from = movableFrom(rows, to)
                    if (from != null) {
                        count++
                        if (from.iso != to!!.iso) {
                            otherCurrency++
                        }
                    }
                }
            }
            var message = resources.getQuantityString(R.plurals.message_move_selected_transactions,
                    count, count, walletName)
            if (otherCurrency > 0) {
                message += " " + resources.getQuantityString(R.plurals.message_move_selected_transactions_other_currency,
                        otherCurrency, otherCurrency)
            }
            return message
        }

        @JvmStatic
        /*package-local*/ fun buildCategoryMessage(resources: Resources, resolver: ContentResolver, ids: LongArray,
                                                   category: Category): String {
            var count = 0
            val split = querySplit(resolver, ids)
            queryStored(resolver, ids, Contract.Transaction.ID, Contract.Transaction.TYPE,
                    Contract.Transaction.CATEGORY_ID, Contract.Transaction.DIRECTION).use { rows ->
                while (rows != null && rows.moveToNext()) {
                    if (rows.getLong(rows.getColumnIndexOrThrow(Contract.Transaction.CATEGORY_ID)) != category.getId()
                            && isStandard(rows) && !keepsItsParts(rows, split, category)) {
                        count++
                    }
                }
            }
            return resources.getQuantityString(R.plurals.message_change_category_selected_transactions,
                    count, count, category.name)
        }

        private fun queryStored(resolver: ContentResolver, ids: LongArray, vararg projection: String): Cursor? {
            return resolver.query(DataContentProvider.CONTENT_TRANSACTIONS, projection,
                    idsIn(Contract.Transaction.ID, ids), null, null)
        }

        // the ids inlined and not bound, a select all can pass more than the 999 variables older SQLite allows
        private fun idsIn(column: String, ids: LongArray): String {
            val joined = StringBuilder()
            for (id in ids) {
                joined.append(if (joined.length > 0) "," else "").append(id)
            }
            return column + " IN (" + joined + ")"
        }

        /**
         * The rows among the ids that hold a live part, also a row whose parts are invalid and so read
         * as nothing, since a new direction can make them valid and move money off the main category.
         */
        private fun querySplit(resolver: ContentResolver, ids: LongArray): Set<Long> {
            val split: MutableSet<Long> = HashSet()
            resolver.query(SyncContentProvider.CONTENT_TRANSACTION_SPLIT,
                    arrayOf(Contract.TransactionSplit.TRANSACTION_ID),
                    idsIn(Contract.TransactionSplit.TRANSACTION_ID, ids) + " AND " +
                            Contract.TransactionSplit.DELETED + " = 0", null, null).use { parts ->
                while (parts != null && parts.moveToNext()) {
                    split.add(parts.getLong(0))
                }
            }
            return split
        }

        // anything but a plain transaction belongs to a transfer, a debt or a saving that owns its wallet
        private fun isStandard(row: Cursor): Boolean {
            return row.getInt(row.getColumnIndexOrThrow(Contract.Transaction.TYPE)) == Contract.TransactionType.STANDARD
        }

        // a split row keeps its category when the new one would turn its direction, since every part
        // has to stay in a category of the direction of its transaction
        private fun keepsItsParts(row: Cursor, split: Set<Long>, category: Category): Boolean {
            return split.contains(row.getLong(row.getColumnIndexOrThrow(Contract.Transaction.ID)))
                    && row.getInt(row.getColumnIndexOrThrow(Contract.Transaction.DIRECTION)) != category.direction
        }

        private fun movableFrom(row: Cursor, to: CurrencyUnit?): CurrencyUnit? {
            val from = CurrencyManager.getCurrency(row.getString(row.getColumnIndexOrThrow(Contract.Transaction.WALLET_CURRENCY)))
            return if (isStandard(row) && to != null) from else null
        }

        @JvmStatic
        /*package-local*/ fun moveTransactions(resolver: ContentResolver, ids: LongArray, walletId: Long,
                                               walletIso: String?): Int {
            val to = if (walletIso != null) CurrencyManager.getCurrency(walletIso) else null
            val projection = arrayOf(Contract.Transaction.TYPE, Contract.Transaction.WALLET_ID,
                    Contract.Transaction.WALLET_CURRENCY, Contract.Transaction.MONEY)
            var skipped = 0
            for (id in ids) {
                val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSACTIONS, id)
                // the stored row and not the list, which can be older than it
                try {
                    resolver.query(uri, projection, null, null, null).use { row ->
                        if (row == null || !row.moveToFirst()
                                || row.getLong(row.getColumnIndexOrThrow(Contract.Transaction.WALLET_ID)) == walletId) {
                            continue
                        }
                        val from = movableFrom(row, to)
                        if (from == null) {
                            skipped++
                            continue
                        }
                        val values = ContentValues()
                        values.put(Contract.Transaction.WALLET_ID, walletId)
                        if (from.decimals != to!!.decimals) {
                            val money = row.getLong(row.getColumnIndexOrThrow(Contract.Transaction.MONEY))
                            values.put(Contract.Transaction.MONEY, MoneyFormatter.normalize(money, from.decimals, to.decimals))
                            values.put(Contract.Transaction.FIX_SPLIT_DECIMALS, to.decimals - from.decimals)
                        }
                        resolver.update(uri, values, null, null)
                    }
                } catch (e: SQLiteDataException) {
                    skipped++
                }
            }
            return skipped
        }

        @JvmStatic
        /*package-local*/ fun changeCategory(resolver: ContentResolver, ids: LongArray, category: Category): SkippedRows {
            val projection = arrayOf(Contract.Transaction.ID, Contract.Transaction.TYPE,
                    Contract.Transaction.CATEGORY_ID, Contract.Transaction.DIRECTION)
            val split = querySplit(resolver, ids)
            var skipped = 0
            var splitSkipped = 0
            for (id in ids) {
                val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSACTIONS, id)
                try {
                    resolver.query(uri, projection, null, null, null).use { row ->
                        if (row == null || !row.moveToFirst()
                                || row.getLong(row.getColumnIndexOrThrow(Contract.Transaction.CATEGORY_ID)) == category.getId()) {
                            continue
                        }
                        if (!isStandard(row)) {
                            skipped++
                            continue
                        }
                        if (keepsItsParts(row, split, category)) {
                            splitSkipped++
                            continue
                        }
                        val values = ContentValues()
                        values.put(Contract.Transaction.CATEGORY_ID, category.getId())
                        values.put(Contract.Transaction.DIRECTION, category.direction)
                        resolver.update(uri, values, null, null)
                    }
                } catch (e: SQLiteDataException) {
                    skipped++
                }
            }
            return SkippedRows(skipped, splitSkipped)
        }
    }

    private val mListFragment: Fragment
    private val mOwner: MultiPanelFragment?
    private val mAdapter: TransactionCursorAdapter

    private val mHiddenItems: MutableList<MenuItem> = ArrayList()
    private var mTitle: CharSequence? = null
    private var mNavigationDescription: CharSequence? = null
    private var mShown: Boolean = false

    constructor(listFragment: Fragment, owner: MultiPanelFragment?, adapter: TransactionCursorAdapter) {
        mListFragment = listFragment
        mOwner = owner
        mAdapter = adapter
    }

    fun onSelectionChanged(count: Int) {
        val toolbar = mOwner!!.primaryToolbar
        if (toolbar == null) {
            return
        }
        if (count > 0) {
            if (!mShown) {
                show(toolbar)
            }
            toolbar.title = mOwner.getString(R.string.title_transactions_selected, count)
        } else if (mShown) {
            hide(toolbar)
        }
    }

    private fun show(toolbar: Toolbar) {
        mShown = true
        mTitle = toolbar.title
        mNavigationDescription = toolbar.navigationContentDescription
        val menu = toolbar.menu
        for (i in 0 until menu.size()) {
            val item = menu.getItem(i)
            if (item.isVisible) {
                item.setVisible(false)
                mHiddenItems.add(item)
            }
        }
        toolbar.inflateMenu(R.menu.menu_transaction_selection)
        toolbar.setOnMenuItemClickListener(this)
        toolbar.setNavigationIcon(R.drawable.ic_clear_black_24dp)
        toolbar.setNavigationContentDescription(R.string.description_close_selection)
        toolbar.setNavigationOnClickListener { v -> finish() }
        mOwner!!.setSelectionMode(this)
    }

    private fun hide(toolbar: Toolbar) {
        mShown = false
        val menu = toolbar.menu
        menu.removeItem(R.id.action_delete_selected_items)
        menu.removeItem(R.id.action_move_selected_items)
        menu.removeItem(R.id.action_change_category_selected_items)
        menu.removeItem(R.id.action_select_all_items)
        for (item in mHiddenItems) {
            item.setVisible(true)
        }
        mHiddenItems.clear()
        toolbar.setOnMenuItemClickListener(mOwner)
        toolbar.title = mTitle
        toolbar.navigationContentDescription = mNavigationDescription
        // a toolbar has no getter for its navigation listener, so the activity sets it again
        val activity: Activity? = mOwner!!.activity
        if (activity is ToolbarController) {
            activity.setToolbar(toolbar)
        }
        mOwner.setSelectionMode(null)
    }

    fun finish() {
        mAdapter.clearSelection()
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        val itemId = item.itemId
        if (itemId == R.id.action_delete_selected_items) {
            delete(mListFragment.requireActivity(), mAdapter.getSelectedIds(), null)
            return true
        } else if (itemId == R.id.action_move_selected_items) {
            val fragmentManager = mListFragment.childFragmentManager
            val picker = WalletPicker.createPicker(fragmentManager, TAG_WALLET_PICKER, null as Wallet?)
            fragmentManager.executePendingTransactions()
            picker.showSingleWalletPicker()
            return true
        } else if (itemId == R.id.action_change_category_selected_items) {
            val fragmentManager = mListFragment.childFragmentManager
            val picker = CategoryPicker.createPicker(fragmentManager, TAG_CATEGORY_PICKER, null as Category?)
            fragmentManager.executePendingTransactions()
            picker.showPicker()
            return true
        } else if (itemId == R.id.action_select_all_items) {
            mAdapter.selectAll()
            return true
        }
        return false
    }

    fun onWalletPicked(wallet: Wallet?) {
        // a picker hands back its last value again every time it is restored
        if (wallet == null || !removePicker(TAG_WALLET_PICKER)) {
            return
        }
        val ids = mAdapter.getSelectedIds()
        val iso = if (wallet.currency != null) wallet.currency.iso else null
        val context: Context = mListFragment.requireActivity()
        val resources = context.resources
        val resolver = context.applicationContext.contentResolver
        sDeleteExecutor.execute {
            val message = buildMoveMessage(resources, resolver, ids, wallet.getId(), wallet.name, iso)
            sMainHandler.post {
                if (mListFragment.view == null) {
                    return@post
                }
                if (!isSameSelection(mAdapter.getSelectedIds(), ids)) {
                    showSelectionChangedToast()
                    return@post
                }
                showChangeDialog(mListFragment.requireActivity(), ids, message,
                        { SkippedRows(moveTransactions(resolver, ids, wallet.getId(), iso), 0) })
            }
        }
    }

    fun onCategoryPicked(category: Category?) {
        if (category == null || !removePicker(TAG_CATEGORY_PICKER)) {
            return
        }
        val ids = mAdapter.getSelectedIds()
        val context: Context = mListFragment.requireActivity()
        val resources = context.resources
        val resolver = context.applicationContext.contentResolver
        sDeleteExecutor.execute {
            val message = buildCategoryMessage(resources, resolver, ids, category)
            sMainHandler.post {
                if (mListFragment.view == null) {
                    return@post
                }
                if (!isSameSelection(mAdapter.getSelectedIds(), ids)) {
                    showSelectionChangedToast()
                    return@post
                }
                showChangeDialog(mListFragment.requireActivity(), ids, message,
                        { changeCategory(resolver, ids, category) })
            }
        }
    }

    private fun removePicker(tag: String): Boolean {
        if (!mListFragment.isAdded) {
            return false
        }
        val fragmentManager = mListFragment.childFragmentManager
        val picker = fragmentManager.findFragmentByTag(tag)
        if (picker == null) {
            return false
        }
        sMainHandler.post {
            if (!fragmentManager.isDestroyed) {
                fragmentManager.beginTransaction().remove(picker).commitAllowingStateLoss()
            }
        }
        return true
    }

    fun onSaveInstanceState(outState: Bundle) {
        outState.putLongArray(SS_SELECTED_IDS, mAdapter.getSelectedIds())
    }

    fun onRestoreInstanceState(savedInstanceState: Bundle?) {
        val ids = if (savedInstanceState != null) savedInstanceState.getLongArray(SS_SELECTED_IDS) else null
        if (ids != null && ids.size > 0) {
            mAdapter.setSelectedIds(ids)
        }
    }

    open fun delete(id: Long, onNotDeleted: Runnable) {
        delete(mListFragment.requireActivity(), longArrayOf(id), onNotDeleted)
    }

    private fun delete(context: Context, ids: LongArray, onNotDeleted: Runnable?) {
        val resolver = context.applicationContext.contentResolver
        val deletedAt = System.currentTimeMillis()
        finish()
        sDeleteExecutor.execute {
            val deleted = deleteTransactions(resolver, ids, deletedAt)
            sMainHandler.post {
                if (mListFragment.view == null) {
                    return@post
                }
                if (onNotDeleted != null && deleted.mDeleted.isEmpty()) {
                    onNotDeleted.run()
                }
                closePanelShowingAnyOf(ids, deleted.mRefused)
                if (deleted.mRefused.isEmpty()) {
                    if (!deleted.mDeleted.isEmpty()) {
                        showDeletedSnackbar(deleted.mDeleted)
                    }
                } else {
                    ThemedDialog.buildMaterialDialog(mListFragment.requireActivity())
                            .setTitle(R.string.title_error)
                            .setMessage(R.string.message_error_delete_transaction_of_transfer)
                            .setPositiveButton(android.R.string.ok, null)
                            .setOnDismissListener { dialog ->
                                if (mListFragment.view != null && !deleted.mDeleted.isEmpty()) {
                                    showDeletedSnackbar(deleted.mDeleted)
                                }
                            }
                            .show()
                }
            }
        }
    }

    private fun showDeletedSnackbar(deletedIds: List<Long>) {
        val uris: MutableList<Uri> = ArrayList()
        for (id in deletedIds) {
            uris.add(ContentUris.withAppendedId(DataContentProvider.CONTENT_TRANSACTIONS, id))
        }
        val message = mListFragment.resources.getQuantityString(
                R.plurals.snackbar_message_transactions_deleted, uris.size, uris.size)
        DeletedItemSnackbar.show(mListFragment, mOwner!!.primaryPanel, message, uris, sDeleteExecutor)
    }

    private fun showChangeDialog(context: Context, ids: LongArray, message: String, write: Supplier<SkippedRows>) {
        ThemedDialog.buildMaterialDialog(context)
                .setTitle(R.string.title_warning)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok) { dialog, which -> change(ids, write) }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
    }

    private fun change(ids: LongArray, write: Supplier<SkippedRows>) {
        if (!isSameSelection(mAdapter.getSelectedIds(), ids)) {
            showSelectionChangedToast()
            return
        }
        finish()
        sDeleteExecutor.execute {
            val skipped = write.get()
            sMainHandler.post {
                if (mListFragment.view == null) {
                    return@post
                }
                val message = buildSkippedMessage(mListFragment.resources, skipped)
                if (message == null) {
                    return@post
                }
                ThemedDialog.buildMaterialDialog(mListFragment.requireActivity())
                        .setTitle(R.string.title_error)
                        .setMessage(message)
                        .setPositiveButton(android.R.string.ok, null)
                        .show()
            }
        }
    }

    private fun showSelectionChangedToast() {
        Toast.makeText(mListFragment.context, R.string.message_selection_changed_nothing_changed, Toast.LENGTH_SHORT).show()
    }

    private fun closePanelShowingAnyOf(ids: LongArray, refused: Set<Long>) {
        for (fragment in mOwner!!.childFragmentManager.fragments) {
            if (fragment !is TransactionItemFragment) {
                continue
            }
            val panel: SecondaryPanelFragment = fragment
            val shownId = panel.itemId
            for (id in ids) {
                if (id == shownId && !refused.contains(id)) {
                    panel.navigateBackSafely()
                    panel.showItemId(0L)
                }
            }
        }
    }

    /*package-local*/ class DeletedRows {

        /*package-local*/ @JvmField val mDeleted: List<Long>
        /*package-local*/ @JvmField val mRefused: Set<Long>

        /*package-local*/ constructor(deleted: List<Long>, refused: Set<Long>) {
            mDeleted = deleted
            mRefused = refused
        }
    }

    /*package-local*/ class SkippedRows {

        /*package-local*/ @JvmField val mRefused: Int
        /*package-local*/ @JvmField val mSplit: Int

        /*package-local*/ constructor(refused: Int, split: Int) {
            mRefused = refused
            mSplit = split
        }
    }
}
