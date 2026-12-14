package com.oriondev.moneywallet.storage.database.data.pdf

import android.content.Context

import androidx.annotation.StringRes

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateFormatter
import com.oriondev.moneywallet.utils.MoneyFormatter

import java.util.Date

class ReportPlanner(private val context: Context, private val formatter: MoneyFormatter) {

    fun plan(parts: PdfReportParts, title: String, startDate: Date?, endDate: Date, today: Date,
             sections: List<WalletSection>, balances: List<WalletBalance>): PdfReport {
        val amounts = sections.flatMap { it.amounts }
        val showLegend = parts.transactions && amounts.any { !it.counted }
        return PdfReport(title, period(startDate, endDate),
                context.getString(R.string.hint_export_generated_on, DateFormatter.getFormattedDate(today)),
                if (parts.summary) summaryLines(ReportTotals.sum(amounts), balances, showLegend) else emptyList(),
                if (parts.transactions) sections.map { reportSection(it, parts.summary) } else emptyList())
    }

    private fun period(startDate: Date?, endDate: Date): String {
        val end = DateFormatter.getFormattedDate(endDate)
        return if (startDate != null) {
            context.getString(R.string.hint_export_period_range, DateFormatter.getFormattedDate(startDate), end)
        } else {
            context.getString(R.string.hint_export_period_up_to, end)
        }
    }

    private fun summaryLines(totals: List<CurrencyTotals>, balances: List<WalletBalance>, showLegend: Boolean): List<SummaryLine> {
        val lines = ArrayList<SummaryLine>()
        if (totals.isEmpty()) {
            lines.add(SummaryLine(context.getString(R.string.message_no_transaction_found), null, false))
        }
        for (currencyTotals in totals) {
            val currency = currencyTotals.currency
            if (totals.size > 1) {
                lines.add(SummaryLine(currency, null, true))
            }
            lines.add(amountLine(R.string.hint_incomes, currency, currencyTotals.incomes, AmountDirection.INCOME))
            lines.add(amountLine(R.string.hint_expenses, currency, currencyTotals.expenses, AmountDirection.EXPENSE))
            lines.add(amountLine(R.string.hint_transfers, currency, currencyTotals.transfers, null))
            val net = currencyTotals.netIncomes
            lines.add(amountLine(R.string.hint_net_incomes, currency, net, when {
                net > 0 -> AmountDirection.INCOME
                net < 0 -> AmountDirection.EXPENSE
                else -> null
            }))
        }
        for (walletBalance in balances) {
            lines.add(SummaryLine(walletBalance.walletName, null, true))
            lines.add(amountLine(R.string.hint_export_balance_start, walletBalance.currency, walletBalance.balance.atStart, null))
            lines.add(amountLine(R.string.hint_export_balance_end, walletBalance.currency, walletBalance.balance.atEnd, null))
        }
        if (showLegend) {
            lines.add(SummaryLine(context.getString(R.string.hint_export_gray_amounts), null, false))
        }
        return lines
    }

    private fun amountLine(@StringRes label: Int, currency: String, money: Long, direction: AmountDirection?): SummaryLine {
        val text = formatter.getNotTintedString(CurrencyManager.getCurrency(currency), money)
        return SummaryLine(context.getString(label), TableCell(text, direction), false)
    }

    private fun reportSection(section: WalletSection, summaryShown: Boolean): ReportSection {
        val emptyMessage = if (section.table.rows.isEmpty()) context.getString(R.string.message_no_transaction_found) else null
        return ReportSection(section.title, section.table, section.amounts.map { it.counted || !summaryShown }, emptyMessage)
    }
}
