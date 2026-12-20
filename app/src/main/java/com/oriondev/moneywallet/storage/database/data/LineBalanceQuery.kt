package com.oriondev.moneywallet.storage.database.data

import android.content.ContentResolver
import androidx.collection.LongSparseArray

import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.data.pdf.WalletBalanceQuery
import com.oriondev.moneywallet.storage.wrapper.CountedBalance
import com.oriondev.moneywallet.utils.DateUtils

import java.util.Date

object LineBalanceQuery {

    /**
     * The balance of its own wallet after every counted line in the range, keyed by line id.
     * Each wallet opens on its balance before the start day, and walks its lines oldest first
     * in the order the file lists them backwards, every line of the range included.
     */
    @JvmStatic
    fun read(contentResolver: ContentResolver, rangeSelection: String, rangeArguments: List<String>,
             wallets: Array<Wallet?>?, startDate: Date?, fixedEndDate: Date): LongSparseArray<Long> {
        val selection = StringBuilder(rangeSelection)
        val arguments = ArrayList(rangeArguments)
        if (wallets != null) {
            selection.append(" AND " + Contract.Transaction.WALLET_ID + " IN (" + wallets.joinToString { "?" } + ")")
            for (wallet in wallets) {
                arguments.add(wallet!!.getId().toString())
            }
        }
        val sortOrder = Contract.Transaction.DATE + " ASC, " + Contract.Transaction.ID + " ASC, " +
                Contract.Transaction.LINE_ID + " ASC"
        val now = DateUtils.getSQLDateTimeString(Date())
        val running = HashMap<Long, CountedBalance>()
        val balances = LongSparseArray<Long>()
        contentResolver.query(DataContentProvider.CONTENT_CATEGORY_LINES, null, selection.toString(),
                arguments.toTypedArray(), sortOrder)?.use { cursor ->
            val indexDate = cursor.getColumnIndexOrThrow(Contract.Transaction.DATE)
            val indexConfirmed = cursor.getColumnIndexOrThrow(Contract.Transaction.CONFIRMED)
            val indexCountInTotal = cursor.getColumnIndexOrThrow(Contract.Transaction.COUNT_IN_TOTAL)
            val indexWallet = cursor.getColumnIndexOrThrow(Contract.Transaction.WALLET_ID)
            val indexDirection = cursor.getColumnIndexOrThrow(Contract.Transaction.DIRECTION)
            val indexMoney = cursor.getColumnIndexOrThrow(Contract.Transaction.MONEY)
            val indexLine = cursor.getColumnIndexOrThrow(Contract.Transaction.LINE_ID)
            while (cursor.moveToNext()) {
                if (!CountedBalance.isCounted(cursor.getInt(indexConfirmed), cursor.getInt(indexCountInTotal),
                                cursor.getString(indexDate), now)) {
                    continue
                }
                val walletId = cursor.getLong(indexWallet)
                val balance = running[walletId] ?: CountedBalance(WalletBalanceQuery.read(contentResolver,
                        listOf(Wallet(walletId, null, null, null, 0L, 0L)), startDate, fixedEndDate)
                        .firstOrNull()?.balance?.atStart ?: continue).also { running[walletId] = it }
                balances.put(cursor.getLong(indexLine), balance.add(cursor.getInt(indexDirection), cursor.getLong(indexMoney)))
            }
        }
        return balances
    }
}
