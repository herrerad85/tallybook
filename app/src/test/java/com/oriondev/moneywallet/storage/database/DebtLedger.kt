package com.oriondev.moneywallet.storage.database

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context

import java.time.LocalDate

class DebtLedger(context: Context) {

    val ledger = DeletedLedger(context)

    fun insertDebt(type: Contract.DebtType, wallet: Long, money: Long, people: List<Long>, description: String = "Loan",
                   archived: Boolean = false): Long {
        return ContentUris.parseId(ledger.resolver.insert(DataContentProvider.CONTENT_DEBTS, ContentValues().apply {
            put(Contract.Debt.TYPE, type.value)
            put(Contract.Debt.ICON, DeletedLedger.ICON)
            put(Contract.Debt.DESCRIPTION, description)
            put(Contract.Debt.DATE, LocalDate.now().minusDays(2).toString())
            put(Contract.Debt.WALLET_ID, wallet)
            put(Contract.Debt.MONEY, money)
            put(Contract.Debt.ARCHIVED, archived)
            put(Contract.Debt.PEOPLE_IDS, ledger.ids(people))
            put(Contract.Debt.INSERT_MASTER_TRANSACTION, false)
        })!!)
    }

    fun pay(debt: Long, type: Contract.DebtType, wallet: Long, money: Long): Long {
        val isDebt = type == Contract.DebtType.DEBT
        val category = if (isDebt) Contract.CategoryTag.PAID_DEBT else Contract.CategoryTag.PAID_CREDIT
        return ledger.insertTransaction(ledger.transaction(wallet, ledger.systemCategory(category), money).apply {
            put(Contract.Transaction.DIRECTION, if (isDebt) Contract.Direction.EXPENSE else Contract.Direction.INCOME)
            put(Contract.Transaction.TYPE, Contract.TransactionType.DEBT)
            put(Contract.Transaction.DEBT_ID, debt)
        })
    }

    fun lendMore(credit: Long, wallet: Long, money: Long): Long {
        val category = ledger.insertCategory("Lent", Contract.CategoryType.EXPENSE)
        return ledger.insertTransaction(ledger.transaction(wallet, category, money).apply {
            put(Contract.Transaction.DEBT_ID, credit)
        })
    }
}
