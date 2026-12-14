package com.oriondev.moneywallet.storage.database.data.pdf

import java.io.Serializable

data class PdfReportParts(val summary: Boolean, val categories: Boolean, val transactions: Boolean) : Serializable
