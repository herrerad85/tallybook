package com.oriondev.moneywallet.storage.database.data.pdf

import android.content.Context

import androidx.annotation.StringRes

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateFormatter
import com.oriondev.moneywallet.utils.MoneyFormatter

import java.text.NumberFormat
import java.util.Date

class ReportPlanner(private val context: Context, private val formatter: MoneyFormatter) {

    fun plan(parts: PdfReportParts, title: String, startDate: Date?, endDate: Date, today: Date,
             sections: List<WalletSection>, balances: List<WalletBalance>, parentNames: Map<Long, String>): PdfReport {
        val amounts = sections.flatMap { it.amounts }
        val isInPrintedTotal: (TransactionAmount) -> Boolean = when {
            parts.summary -> { amount -> amount.counted }
            parts.categories -> { amount -> amount.counted && !amount.transfer }
            else -> { _ -> true }
        }
        val showLegend = parts.transactions && amounts.any { !isInPrintedTotal(it) }
        return PdfReport(title, period(startDate, endDate),
                context.getString(R.string.hint_export_generated_on, DateFormatter.getFormattedDate(today)),
                if (parts.summary) summaryLines(ReportTotals.sum(amounts), balances, showLegend) else emptyList(),
                if (parts.categories) categoryPart(CategoryBreakdown.build(amounts, parentNames), showLegend && !parts.summary) else null,
                if (parts.transactions) sections.map { reportSection(it, isInPrintedTotal) } else emptyList())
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
        return SummaryLine(context.getString(label), amountCell(currency, money, direction), false)
    }

    private fun amountCell(currency: String, money: Long, direction: AmountDirection?): TableCell {
        return TableCell(formatter.getNotTintedString(CurrencyManager.getCurrency(currency), money), direction)
    }

    private fun categoryPart(currencies: List<CurrencyCategories>, showLegend: Boolean): CategoryPart {
        val rows = ArrayList<CategoryRow>()
        if (showLegend) {
            rows.add(CategoryRow(CategoryRowKind.MESSAGE, context.getString(R.string.hint_export_categories_gray_amounts), null, null, 0f))
        }
        if (currencies.isEmpty()) {
            rows.add(CategoryRow(CategoryRowKind.MESSAGE, context.getString(R.string.message_no_transaction_found), null, null, 0f))
        }
        val percent = NumberFormat.getPercentInstance(context.resources.configuration.locales[0])
        for (currencyCategories in currencies) {
            val currency = currencyCategories.currency
            if (currencies.size > 1) {
                rows.add(CategoryRow(CategoryRowKind.CURRENCY, currency, null, null, 0f))
            }
            for (section in currencyCategories.sections) {
                val direction = if (section.incoming) AmountDirection.INCOME else AmountDirection.EXPENSE
                val label = if (section.incoming) R.string.hint_incomes else R.string.hint_expenses
                rows.add(CategoryRow(CategoryRowKind.SECTION, context.getString(label),
                        amountCell(currency, section.total, direction), null, 0f))
                for (parent in section.parents) {
                    rows.add(CategoryRow(CategoryRowKind.PARENT, parent.name, amountCell(currency, parent.money, direction),
                            percent.format(parent.share), parent.barFraction))
                    for (line in parent.lines) {
                        rows.add(CategoryRow(CategoryRowKind.CHILD, line.name, amountCell(currency, line.money, direction), null, 0f))
                    }
                }
            }
        }
        return CategoryPart(context.getString(R.string.hint_export_categories), rows)
    }

    private fun reportSection(section: WalletSection, isInPrintedTotal: (TransactionAmount) -> Boolean): ReportSection {
        val emptyMessage = if (section.table.rows.isEmpty()) context.getString(R.string.message_no_transaction_found) else null
        return ReportSection(section.title, section.table, section.amounts.map(isInPrintedTotal), emptyMessage)
    }
}
