package com.oriondev.moneywallet.storage.database.data.pdf

class CurrencyTotals(val currency: String, val incomes: Long, val expenses: Long, val transfers: Long) {

    val netIncomes: Long
        get() = incomes - expenses + transfers
}

object ReportTotals {

    fun sum(amounts: List<TransactionAmount>): List<CurrencyTotals> {
        return amounts.groupBy { it.currency }.toSortedMap().map { (currency, rows) ->
            val counted = rows.filter { it.counted }
            CurrencyTotals(currency,
                    counted.filter { !it.transfer && it.incoming }.sumOf { it.money },
                    counted.filter { !it.transfer && !it.incoming }.sumOf { it.money },
                    counted.filter { it.transfer }.sumOf { if (it.incoming) it.money else -it.money })
        }
    }
}
