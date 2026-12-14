package com.oriondev.moneywallet.storage.database.data.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaginationTest {

    private fun rowsOnEachPage(pages: List<List<RowPart>>): List<List<Int>> {
        return pages.map { page -> page.map { it.row } }
    }

    private fun partsOf(pages: List<List<RowPart>>, row: Int): List<Pair<Float, Float>> {
        return pages.flatten().filter { it.row == row }.map { it.top to it.bottom }
    }

    @Test
    fun theHeaderIsTakenFromTheSpaceOfEveryPage() {
        val rows = List(20) { listOf(10f) }

        val pages = Pagination.paginate(20f, rows, 0f, 100f)

        assertEquals(listOf((0..7).toList(), (8..15).toList(), (16..19).toList()), rowsOnEachPage(pages))
    }

    @Test
    fun thePaddingOfEveryRowIsCounted() {
        val rows = List(3) { listOf(40f) }

        val pages = Pagination.paginate(0f, rows, 10f, 100f)

        assertEquals(listOf(listOf(0, 1), listOf(2)), rowsOnEachPage(pages))
    }

    @Test
    fun aRowThatDoesNotFitInTheSpaceLeftMovesWholeToTheNextPage() {
        val rows = listOf(listOf(20f, 40f, 60f), listOf(25f, 50f))

        val pages = Pagination.paginate(0f, rows, 0f, 100f)

        assertEquals(listOf(listOf(0), listOf(1)), rowsOnEachPage(pages))
        assertEquals(listOf(0f to 50f), partsOf(pages, 1))
    }

    @Test
    fun aRowTallerThanAPageIsSplitAtItsLineBoundaries() {
        val tall = listOf(30f, 60f, 90f, 120f, 150f, 180f, 210f)
        val rows = listOf(listOf(20f), tall, listOf(30f))

        val pages = Pagination.paginate(10f, rows, 0f, 100f)

        assertEquals(listOf(listOf(0), listOf(1), listOf(1), listOf(1, 2)), rowsOnEachPage(pages))
        assertEquals(listOf(0f to 90f, 90f to 180f, 180f to 210f), partsOf(pages, 1))
    }

    @Test
    fun aSingleLineTallerThanAPageStillMovesOn() {
        val rows = listOf(listOf(200f), listOf(10f))

        val pages = Pagination.paginate(10f, rows, 0f, 100f)

        assertEquals(listOf(listOf(0), listOf(1)), rowsOnEachPage(pages))
        assertEquals(listOf(0f to 200f), partsOf(pages, 0))
    }

    @Test
    fun anEmptyTableStillHasOnePage() {
        assertEquals(listOf(emptyList<Int>()), rowsOnEachPage(Pagination.paginate(10f, emptyList(), 0f, 100f)))
    }

    @Test
    fun aShorterFirstPageHoldsFewerRowsAndLaterPagesUseTheFullHeight() {
        val rows = List(20) { listOf(10f) }

        val pages = Pagination.paginate(20f, rows, 0f, 100f, 60f)

        assertEquals(listOf((0..3).toList(), (4..11).toList(), (12..19).toList()), rowsOnEachPage(pages))
    }

    @Test
    fun aRowThatFitsAFullPageButNotTheFirstPageMovesWholeToTheSecondPage() {
        val rows = listOf(listOf(30f, 60f), listOf(10f))

        val pages = Pagination.paginate(10f, rows, 0f, 100f, 50f)

        assertEquals(listOf(emptyList(), listOf(0, 1)), rowsOnEachPage(pages))
        assertEquals(listOf(0f to 60f), partsOf(pages, 0))
    }

    @Test
    fun aRowTallerThanAFullPageStartsSplittingOnTheShorterFirstPage() {
        val rows = listOf(listOf(30f, 60f, 90f, 120f, 150f), listOf(10f))

        val pages = Pagination.paginate(10f, rows, 0f, 100f, 50f)

        assertEquals(listOf(listOf(0), listOf(0), listOf(0, 1)), rowsOnEachPage(pages))
        assertEquals(listOf(0f to 30f, 30f to 120f, 120f to 150f), partsOf(pages, 0))
    }

    @Test
    fun everyRowIsPlacedOnceAndWholeAcrossPageBoundaries() {
        assertEveryRowIsPlacedOnceAndWhole(200f)
    }

    @Test
    fun everyRowIsPlacedOnceAndWholeWhenTheFirstPageIsShorter() {
        assertEveryRowIsPlacedOnceAndWhole(80f)
    }

    private fun assertEveryRowIsPlacedOnceAndWhole(firstPageHeight: Float) {
        val lineHeight = 12f
        val rows = List(300) { index -> List(1 + (index * 7) % 23) { line -> (line + 1) * lineHeight } }
        val headerHeight = 24f
        val padding = 8f
        val pageHeight = 200f

        val pages = Pagination.paginate(headerHeight, rows, padding, pageHeight, firstPageHeight)

        val placed = pages.flatten()
        assertEquals(rows.indices.toList(), placed.map { it.row }.distinct())
        for (row in rows.indices) {
            val parts = placed.filter { it.row == row }
            assertEquals(0f, parts.first().top)
            assertEquals(rows[row].last(), parts.last().bottom)
            for (next in 1 until parts.size) {
                assertEquals(parts[next - 1].bottom, parts[next].top)
                assertTrue(parts[next].top.toString(), rows[row].contains(parts[next].top))
            }
            if (rows[row].last() + padding <= pageHeight - headerHeight) {
                assertEquals(1, parts.size)
            }
        }
        pages.forEachIndexed { index, page ->
            val height = if (index == 0) firstPageHeight else pageHeight
            val used = page.sumOf { (it.bottom - it.top + padding).toDouble() }
            assertTrue(used.toString(), used <= height - headerHeight)
        }
    }

    @Test
    fun aHeadingMovesToTheNextPageWithTheRowAfterIt() {
        val heights = List(11) { 10f }
        val headings = List(11) { it == 9 }

        val pages = Pagination.wholeRows(heights, headings, 100f, 100f)
        val noHeading = Pagination.wholeRows(heights, List(11) { false }, 100f, 100f)

        assertEquals(listOf((0..8).toList(), listOf(9, 10)), pages)
        assertEquals(listOf((0..9).toList(), listOf(10)), noHeading)
    }

    @Test
    fun twoHeadingsInARowStayWithTheFirstRowAfterThem() {
        val pages = Pagination.wholeRows(List(5) { 25f }, listOf(false, false, true, true, false), 100f, 100f)

        assertEquals(listOf(listOf(0, 1), listOf(2, 3, 4)), pages)
    }

    @Test
    fun aWholeRowIsNeverSplitAndTheFirstPageCanHoldLess() {
        assertEquals(listOf(listOf(0), listOf(1)), Pagination.wholeRows(listOf(60f, 60f), listOf(false, false), 100f, 100f))
        assertEquals(listOf(listOf(0), listOf(1, 2)), Pagination.wholeRows(listOf(20f, 20f, 20f), List(3) { false }, 100f, 30f))
        assertEquals(listOf(emptyList(), listOf(0)), Pagination.wholeRows(listOf(50f), listOf(false), 100f, 10f))
    }

    @Test
    fun noRowsStillMakeOnePage() {
        assertEquals(listOf(emptyList<Int>()), Pagination.wholeRows(emptyList(), emptyList(), 100f, 100f))
    }
}
