package com.oriondev.moneywallet.storage.database.data.pdf

import android.database.Cursor

import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.data.Constants
import com.oriondev.moneywallet.utils.DateFormatter
import com.oriondev.moneywallet.utils.DateUtils

enum class AmountDirection {
    INCOME,
    EXPENSE
}

class TableColumn(val header: String, val fitsWidestCell: Boolean)

class TableCell(val text: String, val amountDirection: AmountDirection?, val alignEnd: Boolean = amountDirection != null)

class TransactionTable(val columns: List<TableColumn>, val rows: List<List<TableCell>>) {

    companion object {

        @JvmStatic
        fun read(cursor: Cursor, columns: Array<String>, cellText: (Cursor, String) -> String?,
                 columnHeader: (String) -> String?): TransactionTable {
            val tableColumns = columns.map { column ->
                TableColumn(columnHeader(column).orEmpty(),
                        column == Constants.COLUMN_DATETIME || column == Constants.COLUMN_MONEY || column == Constants.COLUMN_BALANCE)
            }
            val rows = ArrayList<List<TableCell>>(cursor.count)
            for (position in 0 until cursor.count) {
                cursor.moveToPosition(position)
                rows.add(columns.map { column ->
                    val text = cellText(cursor, column).orEmpty()
                    when (column) {
                        Constants.COLUMN_DATETIME -> TableCell(try {
                            DateFormatter.getFormattedDate(DateUtils.getDateFromSQLDateTimeString(text))
                        } catch (e: RuntimeException) {
                            text
                        }, null)
                        Constants.COLUMN_MONEY -> {
                            val direction = cursor.getInt(cursor.getColumnIndexOrThrow(Contract.Transaction.DIRECTION))
                            TableCell(text, if (direction == Contract.Direction.INCOME) AmountDirection.INCOME else AmountDirection.EXPENSE)
                        }
                        Constants.COLUMN_BALANCE -> TableCell(text, null, true)
                        else -> TableCell(text, null)
                    }
                })
            }
            return TransactionTable(tableColumns, rows)
        }
    }
}
