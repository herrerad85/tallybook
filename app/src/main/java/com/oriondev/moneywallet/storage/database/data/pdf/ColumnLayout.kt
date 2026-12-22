package com.oriondev.moneywallet.storage.database.data.pdf

import java.text.BreakIterator
import java.util.Locale
import kotlin.math.floor

class ColumnRange(val left: Float, val right: Float)

object ColumnLayout {

    private const val MAX_WORD_SHARES = 2f
    private const val MAX_CROWDED_WORD_SHARES = 1.5f
    private const val HYPHENS = "-\u2010\u2013\u00AD"

    /**
     * A null in [fixedWidths] is a column that shares what the fixed ones leave. Shared columns are
     * equal, except that each gets its [wordWidths] entry when all of those fit. An entry over two
     * equal shares, a long link for example, counts as one equal share. While the entries do not
     * fit, or when three or fewer columns share, that limit is one and a half shares, widest entry
     * first. If they still do not fit, the widest entries are cut to one common width and the
     * others are kept.
     */
    fun widths(availableWidth: Float, fixedWidths: List<Float?>,
               wordWidths: List<Float> = fixedWidths.map { 0f }): List<Float> {
        val widths = fixedWidths.map { it ?: 0f }.toMutableList()
        val shared = fixedWidths.indices.filter { fixedWidths[it] == null }
        var left = (availableWidth - widths.sum()).coerceAtLeast(0f)
        val equalShare = floor(left / shared.size)
        val claims = wordWidths.toMutableList()
        for (column in shared.sortedByDescending { wordWidths[it] }) {
            val crowded = shared.size <= 3 || shared.sumOf { claims[it].toDouble() } > left
            if (claims[column] > equalShare * (if (crowded) MAX_CROWDED_WORD_SHARES else MAX_WORD_SHARES)) {
                claims[column] = equalShare
            }
        }
        val wordsFit = shared.sumOf { claims[it].toDouble() } <= left
        val order = if (wordsFit) shared.sortedByDescending { claims[it] } else shared.sortedBy { claims[it] }
        order.forEachIndexed { position, column ->
            val share = floor(left / (order.size - position))
            widths[column] = if (wordsFit) maxOf(share, claims[column]) else minOf(share, claims[column])
            left -= widths[column]
        }
        return widths
    }

    fun widestWord(text: String, locale: Locale, measure: (Int, Int) -> Float): Float {
        val breaks = BreakIterator.getLineInstance(locale)
        breaks.setText(text)
        var widest = 0f
        var start = breaks.first()
        var end = breaks.next()
        while (end != BreakIterator.DONE) {
            if (end < text.length && text[end - 1] in HYPHENS) {
                end = breaks.next()
                continue
            }
            var wordEnd = end
            while (wordEnd > start && text[wordEnd - 1].isWhitespace()) {
                wordEnd--
            }
            if (wordEnd > start) {
                widest = maxOf(widest, measure(start, wordEnd))
            }
            start = end
            end = breaks.next()
        }
        return widest
    }

    fun ranges(pageWidth: Float, margin: Float, widths: List<Float>, rightToLeft: Boolean): List<ColumnRange> {
        var edge = if (rightToLeft) pageWidth - margin else margin
        return widths.map { width ->
            if (rightToLeft) {
                edge -= width
                ColumnRange(edge, edge + width)
            } else {
                edge += width
                ColumnRange(edge - width, edge)
            }
        }
    }
}
