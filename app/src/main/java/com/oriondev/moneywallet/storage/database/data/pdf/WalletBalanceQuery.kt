package com.oriondev.moneywallet.storage.database.data.pdf

import android.content.ContentResolver
import android.content.ContentUris

import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.utils.DateUtils

import java.util.Date

class WalletBalance(val walletName: String, val currency: String, val balance: PeriodBalance)

object WalletBalanceQuery {

    @JvmStatic
    fun read(resolver: ContentResolver, wallets: List<Wallet>, startDate: Date?, endDate: Date): List<WalletBalance> {
        val startDay = startDate?.let { DateUtils.getSQLDateString(it) }
        val endDay = DateUtils.getSQLDateString(endDate)
        return wallets.mapNotNull { read(resolver, it, startDay, endDay) }
    }

    private fun read(resolver: ContentResolver, wallet: Wallet, startDay: String?, endDay: String): WalletBalance? {
        val projection = arrayOf(Contract.Wallet.CURRENCY, Contract.Wallet.START_MONEY)
        val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_WALLETS, wallet.getId())
        val (currency, startMoney) = resolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) to cursor.getLong(1) else null
        } ?: return null
        val daySums = ArrayList<DaySum>()
        resolver.query(DataContentProvider.CONTENT_TRANSACTION_DAY_SUMS, null, null,
                arrayOf(wallet.getId().toString()), null)?.use { cursor ->
            val day = cursor.getColumnIndexOrThrow(Contract.Transaction.DATE)
            val money = cursor.getColumnIndexOrThrow(Contract.Transaction.MONEY)
            while (cursor.moveToNext()) {
                daySums.add(DaySum(cursor.getString(day), cursor.getLong(money)))
            }
        }
        return WalletBalance(wallet.name.orEmpty(), currency, PeriodBalance.of(startMoney, daySums, startDay, endDay))
    }
}
