package com.oriondev.moneywallet.ui.fragment.base

import android.app.Activity
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View

import androidx.annotation.PluralsRes
import androidx.fragment.app.Fragment

import com.google.android.material.snackbar.Snackbar
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DeletedItems
import com.oriondev.moneywallet.storage.database.SQLiteDataException
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog

import java.util.concurrent.Executor

object DeletedItemSnackbar {

    private val mainHandler = Handler(Looper.getMainLooper())

    @JvmStatic
    fun show(host: Fragment, anchor: View, message: CharSequence, itemUris: List<Uri>, executor: Executor) {
        val resolver = host.requireContext().applicationContext.contentResolver
        show(anchor, message) {
            executor.execute {
                val refused = DeletedItems.restore(resolver, itemUris)
                mainHandler.post {
                    if (host.view != null && refused.isNotEmpty()) {
                        showRestoreError(host.requireActivity(), refused)
                    }
                }
            }
        }
    }

    @JvmStatic
    fun show(anchor: View, message: CharSequence, undo: Runnable) {
        var undone = false
        Snackbar.make(anchor, message, Snackbar.LENGTH_LONG)
                .setAction(R.string.action_undo) {
                    if (!undone) {
                        undone = true
                        undo.run()
                    }
                }
                .show()
    }

    fun showRestoreError(activity: Activity, refused: List<SQLiteDataException>) {
        val message = refused.map { messageOf(it) }.distinct().singleOrNull()
                ?: R.plurals.message_error_restore_transactions
        ThemedDialog.buildMaterialDialog(activity)
                .setTitle(R.string.title_error)
                .setMessage(activity.resources.getQuantityString(message, refused.size, refused.size))
                .setPositiveButton(android.R.string.ok, null)
                .show()
    }

    @PluralsRes
    private fun messageOf(e: SQLiteDataException): Int = when (e.errorCode) {
        Contract.ErrorCode.WALLETS_NOT_CONSISTENT -> R.plurals.message_error_restore_transactions_currency
        Contract.ErrorCode.SPLIT_NOT_VALID -> R.plurals.message_error_restore_transactions_category
        else -> R.plurals.message_error_restore_transactions
    }
}
