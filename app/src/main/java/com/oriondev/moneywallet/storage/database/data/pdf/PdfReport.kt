package com.oriondev.moneywallet.storage.database.data.pdf

class WalletSection(val title: String, val table: TransactionTable, val amounts: List<TransactionAmount>)

class SummaryLine(val text: String, val amount: TableCell?, val heading: Boolean)

enum class CategoryRowKind {
    CURRENCY,
    SECTION,
    PARENT,
    CHILD,
    MESSAGE
}

class CategoryRow(val kind: CategoryRowKind, val text: String, val amount: TableCell?, val share: String?, val barFraction: Float)

class CategoryPart(val title: String, val rows: List<CategoryRow>)

class ReportSection(val title: String, val table: TransactionTable, val counted: List<Boolean>, val emptyMessage: String?)

class PdfReport(val title: String, val period: String, val generated: String, val summary: List<SummaryLine>,
                val categories: CategoryPart?, val sections: List<ReportSection>)
