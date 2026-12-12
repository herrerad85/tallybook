package com.oriondev.moneywallet.storage.database.data.csv

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri

import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider

import org.apache.commons.io.FileUtils
import org.junit.Assert.fail

import java.io.File
import java.nio.charset.StandardCharsets

class ImportReviewFixture(private val context: Context) {

    companion object {

        const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"

        const val HEADER = "wallet,currency,category,datetime,money,description\n"

        const val MAPPED_HEADER = "Date,Description,Amount\n"
    }

    fun write(contents: String): File {
        val file = File(context.cacheDir, "review.csv")
        FileUtils.writeStringToFile(file, contents, StandardCharsets.UTF_8)
        return file
    }

    fun wallet(name: String, currency: String): Long = insert(DataContentProvider.CONTENT_WALLETS, ContentValues().apply {
        put(Contract.Wallet.NAME, name)
        put(Contract.Wallet.ICON, ICON)
        put(Contract.Wallet.CURRENCY, currency)
        put(Contract.Wallet.START_MONEY, 0L)
        put(Contract.Wallet.COUNT_IN_TOTAL, true)
        put(Contract.Wallet.ARCHIVED, false)
    })

    fun category(name: String): Long = insert(DataContentProvider.CONTENT_CATEGORIES, ContentValues().apply {
        put(Contract.Category.NAME, name)
        put(Contract.Category.ICON, ICON)
        put(Contract.Category.TYPE, Contract.CategoryType.EXPENSE.value)
        put(Contract.Category.SHOW_REPORT, true)
    })

    fun expense(wallet: Long, date: String, money: Long, description: String,
                splitParts: String? = null): Long = insert(DataContentProvider.CONTENT_TRANSACTIONS, ContentValues().apply {
        put(Contract.Transaction.MONEY, money)
        put(Contract.Transaction.DATE, date)
        put(Contract.Transaction.DESCRIPTION, description)
        put(Contract.Transaction.CATEGORY_ID, category("Held"))
        put(Contract.Transaction.DIRECTION, Contract.Direction.EXPENSE)
        put(Contract.Transaction.TYPE, Contract.TransactionType.STANDARD)
        put(Contract.Transaction.WALLET_ID, wallet)
        put(Contract.Transaction.CONFIRMED, true)
        put(Contract.Transaction.COUNT_IN_TOTAL, true)
        if (splitParts != null) {
            put(Contract.Transaction.SPLIT_PARTS, splitParts)
        }
    })

    fun count(uri: Uri): Int = context.contentResolver.query(uri, null, null, null, null)!!.use { it.count }

    fun saved(): List<String> = context.contentResolver.query(DataContentProvider.CONTENT_TRANSACTIONS,
            arrayOf(Contract.Transaction.DESCRIPTION, Contract.Transaction.MONEY), null, null,
            Contract.Transaction.DATE + " ASC")!!.use { cursor ->
        generateSequence { if (cursor.moveToNext()) cursor.getString(0) + " " + cursor.getLong(1) else null }.toList()
    }

    fun mapping(walletId: Long): CsvImportMapping = CsvImportMapping().apply {
        separator = ','
        date = 0
        description = 1
        amount = 2
        datePattern = "MM/dd/yyyy"
        this.walletId = walletId
    }

    fun review(file: File, mapping: CsvImportMapping? = null): ImportReview {
        val importer = CSVDataImporter(context, file, mapping)
        try {
            return importer.review()
        } finally {
            importer.close()
        }
    }

    fun import(file: File, mapping: CsvImportMapping? = null, skippedRows: IntArray? = null): Int {
        val importer = CSVDataImporter(context, file, mapping, skippedRows)
        try {
            importer.importData()
            return importer.alreadySavedRows
        } finally {
            importer.close()
        }
    }

    fun refusal(file: File, mapping: CsvImportMapping? = null, skippedRows: IntArray? = null): String? {
        try {
            import(file, mapping, skippedRows)
        } catch (expected: Exception) {
            return expected.message
        }
        fail("the import has to be refused")
        return null
    }

    private fun insert(uri: Uri, values: ContentValues): Long = ContentUris.parseId(context.contentResolver.insert(uri, values)!!)
}
