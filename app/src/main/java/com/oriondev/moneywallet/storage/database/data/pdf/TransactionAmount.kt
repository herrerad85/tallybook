package com.oriondev.moneywallet.storage.database.data.pdf

import android.database.Cursor

import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.utils.DateUtils

class TransactionAmount(val currency: String, val money: Long, val incoming: Boolean, val transfer: Boolean,
                        val counted: Boolean, val categoryId: Long, val parentCategoryId: Long?, val categoryName: String) {

    companion object {

        @JvmStatic
        fun readAll(cursor: Cursor, now: String): List<TransactionAmount> {
            val amounts = ArrayList<TransactionAmount>(cursor.count)
            for (position in 0 until cursor.count) {
                cursor.moveToPosition(position)
                val parentCategory = column(cursor, Contract.Transaction.CATEGORY_PARENT_ID)
                amounts.add(TransactionAmount(
                        cursor.getString(column(cursor, Contract.Transaction.WALLET_CURRENCY)),
                        cursor.getLong(column(cursor, Contract.Transaction.MONEY)),
                        cursor.getInt(column(cursor, Contract.Transaction.DIRECTION)) == Contract.Direction.INCOME,
                        Contract.CategoryTag.TRANSFER == cursor.getString(column(cursor, Contract.Transaction.CATEGORY_TAG)),
                        isCounted(cursor, now),
                        cursor.getLong(column(cursor, Contract.Transaction.CATEGORY_ID)),
                        if (cursor.isNull(parentCategory)) null else cursor.getLong(parentCategory),
                        cursor.getString(column(cursor, Contract.Transaction.CATEGORY_NAME)).orEmpty()))
            }
            return amounts
        }

        private fun isCounted(cursor: Cursor, now: String): Boolean {
            val parentShowReport = column(cursor, Contract.Transaction.CATEGORY_PARENT_SHOW_REPORT)
            return cursor.getInt(column(cursor, Contract.Transaction.CONFIRMED)) == 1
                    && cursor.getInt(column(cursor, Contract.Transaction.COUNT_IN_TOTAL)) == 1
                    && cursor.getInt(column(cursor, Contract.Transaction.CATEGORY_SHOW_REPORT)) == 1
                    && (cursor.isNull(parentShowReport) || cursor.getInt(parentShowReport) == 1)
                    && !DateUtils.isDatedAhead(cursor.getString(column(cursor, Contract.Transaction.DATE)), now)
        }

        private fun column(cursor: Cursor, name: String): Int {
            return cursor.getColumnIndexOrThrow(name)
        }
    }
}
