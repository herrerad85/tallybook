package com.oriondev.moneywallet.storage.database.data.pdf

import android.content.Context
import android.graphics.Typeface
import android.text.Layout
import android.text.TextPaint

import androidx.test.core.app.ApplicationProvider

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

import kotlin.math.ceil

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TransactionPdfWriterWidthTest {

    private val everyHeader = listOf("Date", "Category", "Money", "Wallet", "Description", "Event", "People", "Place",
            "Note", "Balance")

    private fun widths(landscape: Boolean, headers: List<String>, vararg rows: List<String>): List<Float> {
        val columns = headers.map { TableColumn(it, it == "Date" || it == "Money" || it == "Balance") }
        val table = TransactionTable(columns, rows.map { row -> row.map { TableCell(it, null) } })
        return TransactionPdfWriter(ApplicationProvider.getApplicationContext<Context>(), landscape)
                .columnWidths(table, rows.map { true })
    }

    private fun wordWidth(word: String, bold: Boolean): Float {
        val paint = TextPaint()
        paint.textSize = 9f
        paint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        return ceil(Layout.getDesiredWidth(word, paint)) + 8f
    }

    @Test
    fun everyWordFitsItsColumnInPortraitWithEveryOptionalColumnOn() {
        val row = listOf("12/12/2026", "Self-employed", "€ -12.50", "Checking", "Paycheck", "", "", "", "", "€ 1,000.00")
        val widths = widths(false, everyHeader, row)

        assertTrue(widths.toString(), widths[1] >= wordWidth("Self-employed", false))
        assertTrue(widths.toString(), widths[3] >= wordWidth("Checking", false))
        assertTrue(widths.toString(), widths[4] >= wordWidth("Description", true))
        assertEquals(523f, widths.sum())
    }

    @Test
    fun aLongCategoryStaysWholeInLandscapeWithAndWithoutALinkInANote() {
        val category = "Berufsunf\u00E4higkeitsversicherung"
        val link = "https://shop.example.com/order?utm_source=newsletter&utm_medium=email&utm_campaign=december_sale"

        for (note in listOf("", link)) {
            val row = listOf("12/12/2026", category, "\u20AC -12.50", "Checking", "Paycheck", "", "", "", note, "\u20AC 1,000.00")
            val widths = widths(true, everyHeader, row)

            assertTrue(widths.toString(), widths[1] >= wordWidth(category, false))
            assertTrue(widths.toString(), widths[4] >= wordWidth("Description", true))
        }
    }

    @Test
    fun aLongLinkInOneNoteTakesNoMoreThanAnEqualShare() {
        val headers = listOf("Date", "Category", "Money", "Wallet", "Description", "Note")
        val first = listOf("12/12/2026", "Kfz-Versicherung", "€ -12.50", "Checking", "Kfz-Haftpflichtversicherung", "")
        val second = listOf("12/12/2026", "Shopping", "€ -12.50", "Checking", "Socks")
        val link = "https://shop.example.com/order?utm_source=newsletter&utm_medium=email&utm_campaign=december_sale" +
                "&order_id=998877665544&customer=1234567890&token=ab12cd34ef56"

        for (landscape in listOf(true, false)) {
            val widths = widths(landscape, headers, first, second + link)

            assertTrue(widths.toString(), widths[1] >= wordWidth("Kfz-Versicherung", false))
            assertTrue(widths.toString(), widths[3] >= wordWidth("Checking", false))
            assertTrue(widths.toString(), widths[4] >= wordWidth("Kfz-Haftpflichtversicherung", false))
            assertTrue(widths.toString(), widths[5] <= (widths[1] + widths[3] + widths[4] + widths[5]) / 4 + 1)
        }
    }

    @Test
    fun aLinkThatFitsDoesNotSqueezeTheColumnsOfAChineseReport() {
        val headers = listOf("Date", "分类", "Money", "钱包", "描述", "笔记")
        val link = "https://shop.example.com/order?utm_source=newsletter&utm_medium=email&utm_campaign=december_sale" +
                "&order_id=998877665544&customer=1234567890"
        val row = listOf("2026/12/12", "食品杂货", "¥ -12.50", "工商银行储蓄卡", "周末和家人一起去超市买菜和水果", link)
        val widths = widths(true, headers, row)

        for (column in listOf(1, 3, 4)) {
            assertTrue(widths.toString(), widths[column] >= widths[5] - 1)
        }
    }
}
