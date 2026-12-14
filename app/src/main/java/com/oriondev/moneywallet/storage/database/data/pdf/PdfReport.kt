package com.oriondev.moneywallet.storage.database.data.pdf

class WalletSection(val title: String, val table: TransactionTable, val amounts: List<TransactionAmount>)

class SummaryLine(val text: String, val amount: TableCell?, val heading: Boolean)

class ReportSection(val title: String, val table: TransactionTable, val counted: List<Boolean>, val emptyMessage: String?)

class PdfReport(val title: String, val period: String, val generated: String, val summary: List<SummaryLine>,
                val sections: List<ReportSection>)
