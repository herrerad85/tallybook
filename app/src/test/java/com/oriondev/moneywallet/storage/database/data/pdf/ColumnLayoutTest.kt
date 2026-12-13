package com.oriondev.moneywallet.storage.database.data.pdf

import org.junit.Assert.assertEquals
import org.junit.Test

class ColumnLayoutTest {

    private fun edges(ranges: List<ColumnRange>): List<Pair<Float, Float>> {
        return ranges.map { it.left to it.right }
    }

    @Test
    fun columnsRunFromTheLeftMarginWhenTheLayoutIsLeftToRight() {
        val ranges = ColumnLayout.ranges(200f, 10f, listOf(30f, 50f, 100f), false)

        assertEquals(listOf(10f to 40f, 40f to 90f, 90f to 190f), edges(ranges))
    }

    @Test
    fun columnsRunFromTheRightMarginWhenTheLayoutIsRightToLeft() {
        val ranges = ColumnLayout.ranges(200f, 10f, listOf(30f, 50f, 100f), true)

        assertEquals(listOf(160f to 190f, 110f to 160f, 10f to 110f), edges(ranges))
    }

    @Test
    fun columnsWithoutAFixedWidthShareWhatIsLeftEqually() {
        val widths = ColumnLayout.widths(180f, listOf(30f, null, 50f, null))

        assertEquals(listOf(30f, 50f, 50f, 50f), widths)
    }

    @Test
    fun fixedWidthsAreKeptWhenNoColumnShares() {
        assertEquals(listOf(30f, 50f), ColumnLayout.widths(180f, listOf(30f, 50f)))
    }

    @Test
    fun sharedColumnsGetNoWidthWhenTheFixedColumnsUseItAll() {
        assertEquals(listOf(120f, 0f, 90f), ColumnLayout.widths(180f, listOf(120f, null, 90f)))
    }
}
