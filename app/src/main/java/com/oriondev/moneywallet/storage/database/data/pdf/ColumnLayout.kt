package com.oriondev.moneywallet.storage.database.data.pdf

class ColumnRange(val left: Float, val right: Float)

object ColumnLayout {

    fun widths(availableWidth: Float, fixedWidths: List<Float?>): List<Float> {
        val sharedCount = fixedWidths.count { it == null }
        val sharedWidth = if (sharedCount == 0) 0f
                else ((availableWidth - fixedWidths.sumOf { (it ?: 0f).toDouble() }.toFloat()) / sharedCount).coerceAtLeast(0f)
        return fixedWidths.map { it ?: sharedWidth }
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
