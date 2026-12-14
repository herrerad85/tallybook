package com.oriondev.moneywallet.storage.database.data.pdf

class DaySum(val day: String, val money: Long)

class PeriodBalance(val atStart: Long, val atEnd: Long) {

    companion object {

        fun of(startMoney: Long, daySums: List<DaySum>, startDay: String?, endDay: String): PeriodBalance {
            val beforeStart = if (startDay == null) 0L else daySums.filter { it.day < startDay }.sumOf { it.money }
            val upToEnd = daySums.filter { it.day <= endDay }.sumOf { it.money }
            return PeriodBalance(startMoney + beforeStart, startMoney + upToEnd)
        }
    }
}
