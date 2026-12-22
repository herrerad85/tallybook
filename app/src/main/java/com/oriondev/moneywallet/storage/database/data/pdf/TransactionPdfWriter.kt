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

import androidx.annotation.VisibleForTesting
import androidx.core.graphics.withTranslation

import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.view.theme.Util

import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.ceil

class TransactionPdfWriter(context: Context, landscape: Boolean = false) {

    private val pageWidth = if (landscape) A4_LONG_SIDE else A4_SHORT_SIDE
    private val pageHeight = if (landscape) A4_SHORT_SIDE else A4_LONG_SIDE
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
    private val leftOutPaint = textPaint(BODY_TEXT_SIZE, Typeface.DEFAULT, LEFT_OUT_COLOR)
    private val headerBackgroundPaint = Paint().apply {
        style = Paint.Style.FILL
        color = Color.LTGRAY
    }
    private val incomeBarPaint = barPaint(incomePaint.color)
    private val expenseBarPaint = barPaint(expensePaint.color)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.GRAY
        strokeWidth = BORDER_WIDTH
    }
    private var pageCount = 0

    fun writeReport(report: PdfReport, file: File) {
        val categories = report.categories
        val headerOverCategories = report.summary.isEmpty() && categories != null
        val headerOverFirstSection = report.summary.isEmpty() && categories == null && report.sections.isNotEmpty()
        if (!headerOverFirstSection && !headerOverCategories) {
            writeSummary(report)
        }
        if (categories != null) {
            writeCategories(categories, if (headerOverCategories) report else null)
        }
        report.sections.forEachIndexed { index, section ->
            val reportOnFirstPage = if (headerOverFirstSection && index == 0) report else null
            if (section.emptyMessage != null) {
                writeMessage(section.title, section.emptyMessage, reportOnFirstPage)
            } else {
                writeTable(section.title, section.table, section.counted, reportOnFirstPage)
            }
        }
        writeAndClose(file)
    }

    fun writeTable(title: String, table: TransactionTable, counted: List<Boolean>, reportOnFirstPage: PdfReport? = null) {
        val contentWidth = pageWidth - 2 * MARGIN
        val titleLayout = layout(title, titlePaint, contentWidth.toInt(), Layout.Alignment.ALIGN_NORMAL, textDirection)
        val widths = columnWidths(table, counted)
        val ranges = ColumnLayout.ranges(pageWidth, MARGIN, widths, rightToLeft)
        val headerLayouts = table.columns.mapIndexed { index, column ->
            layout(column.header, headerPaint, textWidth(ranges[index]), Layout.Alignment.ALIGN_NORMAL, textDirection)
        }
        val headerHeight = (headerLayouts.maxOfOrNull { it.height } ?: 0) + 2 * CELL_PADDING
        val rowLineBottoms = table.rows.indices.map { row ->
            cellLayouts(table.rows[row], counted[row], ranges).flatMap { cell -> (0 until cell.lineCount).map { cell.getLineBottom(it).toFloat() } }
                    .distinct().sorted()
        }
        val tableTop = MARGIN + titleLayout.height + TITLE_SPACING
        var firstPage: PdfDocument.Page? = null
        var firstTableTop = tableTop
        if (reportOnFirstPage != null) {
            val page = startPage()
            firstTableTop = drawFirstPageTop(page.canvas, reportOnFirstPage, titleLayout)
            firstPage = page
        }
        val pages = Pagination.paginate(headerHeight, rowLineBottoms, 2 * CELL_PADDING, pageHeight - MARGIN - tableTop,
                pageHeight - MARGIN - firstTableTop)
        for ((index, parts) in pages.withIndex()) {
            val page = if (index == 0 && firstPage != null) firstPage else startPage().also {
                drawLayout(it.canvas, titleLayout, MARGIN, MARGIN)
            }
            val headerTop = if (index == 0) firstTableTop else tableTop
            drawHeader(page.canvas, headerLayouts, ranges, headerTop, headerHeight)
            var top = headerTop + headerHeight
            for (part in parts) {
                top += drawRowPart(page.canvas, cellLayouts(table.rows[part.row], counted[part.row], ranges), ranges, part, top)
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
        return document.startPage(PdfDocument.PageInfo.Builder(pageWidth.toInt(), pageHeight.toInt(), pageCount).create())
    }

    private fun writeSummary(report: PdfReport) {
        val contentWidth = pageWidth - 2 * MARGIN
        val ranges = ColumnLayout.ranges(pageWidth, MARGIN, ColumnLayout.widths(contentWidth, listOf(null, AMOUNT_WIDTH)), rightToLeft)
        val fullWidth = ColumnRange(MARGIN, pageWidth - MARGIN)
        var page = startPage()
        var top = drawReportHeader(page.canvas, report) + TITLE_SPACING
        for (line in report.summary) {
            val amount = line.amount
            val labelRange = if (amount != null) ranges[0] else fullWidth
            val labelLayout = layout(line.text, if (line.heading) headerPaint else bodyPaint, textWidth(labelRange),
                    Layout.Alignment.ALIGN_NORMAL, textDirection)
            val amountLayout = amount?.let {
                layout(it.text, paintFor(it, true), textWidth(ranges[1]), Layout.Alignment.ALIGN_OPPOSITE, textDirection)
            }
            val spacing = if (line.heading) TITLE_SPACING else 0f
            val height = maxOf(labelLayout.height, amountLayout?.height ?: 0) + 2 * CELL_PADDING
            if (top + spacing + height > pageHeight - MARGIN) {
                document.finishPage(page)
                page = startPage()
                top = MARGIN
            } else {
                top += spacing
            }
            drawLayout(page.canvas, labelLayout, labelRange.left + CELL_PADDING, top + CELL_PADDING)
            if (amountLayout != null) {
                drawLayout(page.canvas, amountLayout, ranges[1].left + CELL_PADDING, top + CELL_PADDING)
            }
            top += height
        }
        document.finishPage(page)
    }

    private fun writeCategories(part: CategoryPart, reportOnFirstPage: PdfReport?) {
        val contentWidth = pageWidth - 2 * MARGIN
        val titleLayout = layout(part.title, titlePaint, contentWidth.toInt(), Layout.Alignment.ALIGN_NORMAL, textDirection)
        val ranges = ColumnLayout.ranges(pageWidth, MARGIN,
                ColumnLayout.widths(contentWidth, listOf(null, BAR_WIDTH, SHARE_WIDTH, AMOUNT_WIDTH)), rightToLeft)
        val layouts = part.rows.map { categoryRowLayout(it, ranges) }
        val heights = part.rows.mapIndexed { index, row -> spacingAbove(row) + layouts[index].height }
        val firstPage = startPage()
        var firstRowsTop = if (reportOnFirstPage != null) drawReportHeader(firstPage.canvas, reportOnFirstPage) + TITLE_SPACING else MARGIN
        drawLayout(firstPage.canvas, titleLayout, MARGIN, firstRowsTop)
        firstRowsTop += titleLayout.height + TITLE_SPACING
        val rowsTop = MARGIN + titleLayout.height + TITLE_SPACING
        val keepWithNext = part.rows.mapIndexed { index, row ->
            isHeading(row) || row.kind == CategoryRowKind.PARENT && part.rows.getOrNull(index + 1)?.kind == CategoryRowKind.CHILD
        }
        val pages = Pagination.wholeRows(heights, keepWithNext, pageHeight - MARGIN - rowsTop,
                pageHeight - MARGIN - firstRowsTop)
        for ((index, rows) in pages.withIndex()) {
            val page = if (index == 0) firstPage else startPage().also {
                drawLayout(it.canvas, titleLayout, MARGIN, MARGIN)
            }
            var top = if (index == 0) firstRowsTop else rowsTop
            for (row in rows) {
                top += spacingAbove(part.rows[row])
                drawCategoryRow(page.canvas, part.rows[row], layouts[row], ranges[1], top)
                top += layouts[row].height
            }
            document.finishPage(page)
        }
    }

    private fun categoryRowLayout(row: CategoryRow, ranges: List<ColumnRange>): CategoryRowLayout {
        val fullWidth = ColumnRange(MARGIN, pageWidth - MARGIN)
        val labelRange = when (row.kind) {
            CategoryRowKind.CURRENCY, CategoryRowKind.MESSAGE -> fullWidth
            CategoryRowKind.SECTION -> ColumnRange(minOf(ranges[0].left, ranges[2].left), maxOf(ranges[0].right, ranges[2].right))
            CategoryRowKind.PARENT -> ranges[0]
            CategoryRowKind.CHILD -> if (textDirection.isRtl(row.text, 0, row.text.length)) ColumnRange(ranges[0].left, ranges[0].right - CHILD_INDENT)
                    else ColumnRange(ranges[0].left + CHILD_INDENT, ranges[0].right)
        }
        val label = layout(row.text, if (isHeading(row)) headerPaint else bodyPaint, textWidth(labelRange),
                Layout.Alignment.ALIGN_NORMAL, textDirection)
        val share = row.share?.let {
            PlacedLayout(layout(it, bodyPaint, textWidth(ranges[2]), Layout.Alignment.ALIGN_OPPOSITE, textDirection), ranges[2].left)
        }
        val amount = row.amount?.let {
            PlacedLayout(layout(it.text, paintFor(it, true), textWidth(ranges[3]), Layout.Alignment.ALIGN_OPPOSITE, textDirection),
                    ranges[3].left)
        }
        val values = listOfNotNull(share, amount)
        val height = maxOf(label.height, values.maxOfOrNull { it.layout.height } ?: 0) + 2 * CELL_PADDING
        return CategoryRowLayout(PlacedLayout(label, labelRange.left), values, height)
    }

    private fun drawCategoryRow(canvas: Canvas, row: CategoryRow, layout: CategoryRowLayout, barRange: ColumnRange, top: Float) {
        for (placed in listOf(layout.label) + layout.values) {
            drawLayout(canvas, placed.layout, placed.left + CELL_PADDING, top + CELL_PADDING)
        }
        val amount = row.amount
        if (row.barFraction > 0f && amount != null) {
            val length = row.barFraction * (barRange.right - barRange.left - 2 * CELL_PADDING)
            val left = if (rightToLeft) barRange.right - CELL_PADDING - length else barRange.left + CELL_PADDING
            val barTop = top + CELL_PADDING + (layout.label.layout.getLineBottom(0) - BAR_HEIGHT) / 2
            canvas.drawRect(left, barTop, left + length, barTop + BAR_HEIGHT,
                    if (amount.amountDirection == AmountDirection.INCOME) incomeBarPaint else expenseBarPaint)
        }
    }

    private fun isHeading(row: CategoryRow): Boolean {
        return row.kind == CategoryRowKind.CURRENCY || row.kind == CategoryRowKind.SECTION
    }

    private fun spacingAbove(row: CategoryRow): Float {
        return if (isHeading(row)) TITLE_SPACING else 0f
    }

    private fun drawReportHeader(canvas: Canvas, report: PdfReport): Float {
        val contentWidth = (pageWidth - 2 * MARGIN).toInt()
        val titleLayout = layout(report.title, titlePaint, contentWidth, Layout.Alignment.ALIGN_NORMAL, textDirection)
        drawLayout(canvas, titleLayout, MARGIN, MARGIN)
        var top = MARGIN + titleLayout.height + CELL_PADDING
        for (line in listOf(report.period, report.generated)) {
            val lineLayout = layout(line, bodyPaint, contentWidth, Layout.Alignment.ALIGN_NORMAL, textDirection)
            drawLayout(canvas, lineLayout, MARGIN, top)
            top += lineLayout.height + CELL_PADDING
        }
        return top
    }

    private fun writeMessage(title: String, message: String, reportOnFirstPage: PdfReport?) {
        val contentWidth = (pageWidth - 2 * MARGIN).toInt()
        val titleLayout = layout(title, titlePaint, contentWidth, Layout.Alignment.ALIGN_NORMAL, textDirection)
        val messageLayout = layout(message, bodyPaint, contentWidth, Layout.Alignment.ALIGN_NORMAL, textDirection)
        val page = startPage()
        val messageTop = if (reportOnFirstPage != null) {
            drawFirstPageTop(page.canvas, reportOnFirstPage, titleLayout)
        } else {
            drawLayout(page.canvas, titleLayout, MARGIN, MARGIN)
            MARGIN + titleLayout.height + TITLE_SPACING
        }
        drawLayout(page.canvas, messageLayout, MARGIN, messageTop)
        document.finishPage(page)
    }

    private fun drawFirstPageTop(canvas: Canvas, report: PdfReport, titleLayout: StaticLayout): Float {
        val top = drawReportHeader(canvas, report) + TITLE_SPACING
        if (report.sections.size == 1) {
            return top
        }
        drawLayout(canvas, titleLayout, MARGIN, top)
        return top + titleLayout.height + TITLE_SPACING
    }

    private fun cellLayouts(row: List<TableCell>, counted: Boolean, ranges: List<ColumnRange>): List<StaticLayout> {
        return row.mapIndexed { index, cell ->
            val alignment = if (cell.alignEnd) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
            layout(cell.text, paintFor(cell, counted), textWidth(ranges[index]), alignment, textDirection)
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

    private fun paintFor(cell: TableCell, counted: Boolean): TextPaint {
        if (cell.amountDirection != null && !counted) {
            return leftOutPaint
        }
        return when (cell.amountDirection) {
            AmountDirection.INCOME -> incomePaint
            AmountDirection.EXPENSE -> expensePaint
            null -> bodyPaint
        }
    }

    @VisibleForTesting
    internal fun columnWidths(table: TransactionTable, counted: List<Boolean>): List<Float> {
        return ColumnLayout.widths(pageWidth - 2 * MARGIN, table.columns.mapIndexed { index, column ->
            if (column.fitsWidestCell) {
                val widestBody = table.rows.indices.maxOfOrNull { row ->
                    Layout.getDesiredWidth(table.rows[row][index].text, paintFor(table.rows[row][index], counted[row]))
                } ?: 0f
                ceil(maxOf(widestBody, Layout.getDesiredWidth(column.header, headerPaint))) + 2 * CELL_PADDING
            } else {
                null
            }
        }, table.columns.mapIndexed { index, column ->
            if (column.fitsWidestCell) {
                0f
            } else {
                val widestBody = table.rows.indices.maxOfOrNull { row ->
                    widestWord(table.rows[row][index].text, paintFor(table.rows[row][index], counted[row]))
                } ?: 0f
                ceil(maxOf(widestBody, widestWord(column.header, headerPaint))) + 2 * CELL_PADDING
            }
        })
    }

    private fun widestWord(text: String, paint: TextPaint): Float {
        return ColumnLayout.widestWord(text, locale) { start, end -> Layout.getDesiredWidth(text, start, end, paint) }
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

    private fun barPaint(barColor: Int): Paint {
        return Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = barColor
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
        private const val A4_SHORT_SIDE = 595f
        private const val A4_LONG_SIDE = 842f
        private const val MARGIN = 36f
        private const val TITLE_TEXT_SIZE = 16f
        private const val BODY_TEXT_SIZE = 9f
        private const val TITLE_SPACING = 12f
        private const val CELL_PADDING = 4f
        private const val BORDER_WIDTH = 0.5f
        private const val AMOUNT_WIDTH = 160f
        private const val BAR_WIDTH = 120f
        private const val SHARE_WIDTH = 48f
        private const val BAR_HEIGHT = 7f
        private const val CHILD_INDENT = 16f
        private val LEFT_OUT_COLOR = Color.rgb(0x75, 0x75, 0x75)
    }
}

private class PlacedLayout(val layout: StaticLayout, val left: Float)

private class CategoryRowLayout(val label: PlacedLayout, val values: List<PlacedLayout>, val height: Float)
