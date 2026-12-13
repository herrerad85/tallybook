package com.oriondev.moneywallet.storage.database.data.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristic
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.view.View

import androidx.core.graphics.withTranslation

import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.view.theme.Util

import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.ceil

class TransactionPdfWriter(context: Context) {

    private val document = PdfDocument()
    private val locale: Locale = context.resources.configuration.locales[0]
    private val rightToLeft = context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
    private val textDirection = if (rightToLeft) TextDirectionHeuristics.FIRSTSTRONG_RTL else TextDirectionHeuristics.FIRSTSTRONG_LTR
    private val titlePaint = textPaint(TITLE_TEXT_SIZE, Typeface.DEFAULT_BOLD, Color.BLACK)
    private val headerPaint = textPaint(BODY_TEXT_SIZE, Typeface.DEFAULT_BOLD, Color.BLACK)
    private val bodyPaint = textPaint(BODY_TEXT_SIZE, Typeface.DEFAULT, Color.BLACK)
    private val incomePaint = textPaint(BODY_TEXT_SIZE, Typeface.DEFAULT, Util.visibleOr(
            PreferenceManager.getCurrentIncomeColor(), Color.WHITE, PreferenceManager.getDefaultColorIncome()))
    private val expensePaint = textPaint(BODY_TEXT_SIZE, Typeface.DEFAULT, Util.visibleOr(
            PreferenceManager.getCurrentExpenseColor(), Color.WHITE, PreferenceManager.getDefaultColorExpense()))
    private val headerBackgroundPaint = Paint().apply {
        style = Paint.Style.FILL
        color = Color.LTGRAY
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.GRAY
        strokeWidth = BORDER_WIDTH
    }
    private var pageCount = 0

    fun writeTable(title: String, table: TransactionTable) {
        val contentWidth = PAGE_WIDTH - 2 * MARGIN
        val titleLayout = layout(title, titlePaint, contentWidth.toInt(), Layout.Alignment.ALIGN_NORMAL, textDirection)
        val widths = ColumnLayout.widths(contentWidth, table.columns.mapIndexed { index, column ->
            if (column.fitsWidestCell) {
                val widestBody = table.rows.maxOfOrNull { row -> Layout.getDesiredWidth(row[index].text, paintFor(row[index])) } ?: 0f
                ceil(maxOf(widestBody, Layout.getDesiredWidth(column.header, headerPaint))) + 2 * CELL_PADDING
            } else {
                null
            }
        })
        val ranges = ColumnLayout.ranges(PAGE_WIDTH, MARGIN, widths, rightToLeft)
        val headerLayouts = table.columns.mapIndexed { index, column ->
            layout(column.header, headerPaint, textWidth(ranges[index]), Layout.Alignment.ALIGN_NORMAL, textDirection)
        }
        val headerHeight = (headerLayouts.maxOfOrNull { it.height } ?: 0) + 2 * CELL_PADDING
        val rowLineBottoms = table.rows.map { row ->
            cellLayouts(row, ranges).flatMap { cell -> (0 until cell.lineCount).map { cell.getLineBottom(it).toFloat() } }
                    .distinct().sorted()
        }
        val tableTop = MARGIN + titleLayout.height + TITLE_SPACING
        val pages = Pagination.paginate(headerHeight, rowLineBottoms, 2 * CELL_PADDING, PAGE_HEIGHT - MARGIN - tableTop)
        for (parts in pages) {
            val page = startPage()
            drawLayout(page.canvas, titleLayout, MARGIN, MARGIN)
            drawHeader(page.canvas, headerLayouts, ranges, tableTop, headerHeight)
            var top = tableTop + headerHeight
            for (part in parts) {
                top += drawRowPart(page.canvas, cellLayouts(table.rows[part.row], ranges), ranges, part, top)
            }
            document.finishPage(page)
        }
    }

    fun writeAndClose(file: File) {
        try {
            if (pageCount == 0) {
                document.finishPage(startPage())
            }
            FileOutputStream(file).use { document.writeTo(it) }
        } finally {
            document.close()
        }
    }

    private fun startPage(): PdfDocument.Page {
        pageCount++
        return document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH.toInt(), PAGE_HEIGHT.toInt(), pageCount).create())
    }

    private fun cellLayouts(row: List<TableCell>, ranges: List<ColumnRange>): List<StaticLayout> {
        return row.mapIndexed { index, cell ->
            val alignment = if (cell.amountDirection != null) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
            layout(cell.text, paintFor(cell), textWidth(ranges[index]), alignment, textDirection)
        }
    }

    private fun drawHeader(canvas: Canvas, layouts: List<StaticLayout>, ranges: List<ColumnRange>, top: Float, height: Float) {
        layouts.forEachIndexed { index, cell ->
            val range = ranges[index]
            canvas.drawRect(range.left, top, range.right, top + height, headerBackgroundPaint)
            canvas.drawRect(range.left, top, range.right, top + height, borderPaint)
            drawLayout(canvas, cell, range.left + CELL_PADDING, top + CELL_PADDING)
        }
    }

    private fun drawRowPart(canvas: Canvas, layouts: List<StaticLayout>, ranges: List<ColumnRange>, part: RowPart, top: Float): Float {
        val height = part.bottom - part.top + 2 * CELL_PADDING
        layouts.forEachIndexed { index, cell ->
            val range = ranges[index]
            canvas.drawRect(range.left, top, range.right, top + height, borderPaint)
            val lines = (0 until cell.lineCount).filter { cell.getLineTop(it) >= part.top && cell.getLineTop(it) < part.bottom }
            if (lines.size == cell.lineCount) {
                drawLayout(canvas, cell, range.left + CELL_PADDING, top + CELL_PADDING)
            } else {
                for (line in lines) {
                    val direction = if (cell.getParagraphDirection(line) == Layout.DIR_RIGHT_TO_LEFT) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR
                    val lineLayout = layout(cell.text.subSequence(cell.getLineStart(line), cell.getLineVisibleEnd(line)),
                            cell.paint, cell.width, cell.alignment, direction)
                    val baseline = top + CELL_PADDING + cell.getLineBaseline(line) - part.top
                    drawLayout(canvas, lineLayout, range.left + CELL_PADDING, baseline - lineLayout.getLineBaseline(0))
                }
            }
        }
        return height
    }

    private fun paintFor(cell: TableCell): TextPaint {
        return when (cell.amountDirection) {
            AmountDirection.INCOME -> incomePaint
            AmountDirection.EXPENSE -> expensePaint
            null -> bodyPaint
        }
    }

    private fun textWidth(range: ColumnRange): Int {
        return (range.right - range.left - 2 * CELL_PADDING).toInt().coerceAtLeast(1)
    }

    private fun layout(text: CharSequence, paint: TextPaint, width: Int, alignment: Layout.Alignment,
                       direction: TextDirectionHeuristic): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(alignment)
                .setTextDirection(direction)
                .build()
    }

    private fun drawLayout(canvas: Canvas, layout: Layout, left: Float, top: Float) {
        canvas.withTranslation(left, top) {
            layout.draw(this)
        }
    }

    private fun textPaint(size: Float, typeface: Typeface, color: Int): TextPaint {
        return TextPaint(Paint.ANTI_ALIAS_FLAG).also {
            it.textSize = size
            it.typeface = typeface
            it.color = color
            it.textLocale = locale
        }
    }

    companion object {
        private const val PAGE_WIDTH = 595f
        private const val PAGE_HEIGHT = 842f
        private const val MARGIN = 36f
        private const val TITLE_TEXT_SIZE = 16f
        private const val BODY_TEXT_SIZE = 9f
        private const val TITLE_SPACING = 12f
        private const val CELL_PADDING = 4f
        private const val BORDER_WIDTH = 0.5f
    }
}
