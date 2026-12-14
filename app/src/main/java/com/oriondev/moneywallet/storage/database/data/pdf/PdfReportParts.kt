package com.oriondev.moneywallet.storage.database.data.pdf

enum class PdfReportParts(val summary: Boolean, val transactions: Boolean) {
    SUMMARY(true, false),
    TRANSACTIONS(false, true),
    SUMMARY_AND_TRANSACTIONS(true, true)
}
