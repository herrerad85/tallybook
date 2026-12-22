package com.oriondev.moneywallet.storage.database.data.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

import java.util.Locale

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

    @Test
    fun aSharedColumnGetsItsWidestWordAndTheOthersSplitTheRestEqually() {
        val widths = ColumnLayout.widths(200f, listOf(20f, null, null, null), listOf(0f, 30f, 90f, 10f))

        assertEquals(listOf(20f, 45f, 90f, 45f), widths)
    }

    @Test
    fun widestWordsThatExactlyFitAreAllKept() {
        assertEquals(listOf(30f, 90f, 60f), ColumnLayout.widths(180f, listOf(null, null, null), listOf(30f, 90f, 60f)))
    }

    @Test
    fun whenTheWordsDoNotFitOnlyTheWidestColumnsAreCut() {
        assertEquals(listOf(75f, 30f, 75f), ColumnLayout.widths(180f, listOf(null, null, null), listOf(80f, 30f, 85f)))
    }

    @Test
    fun aWordThatFitsBesideTwoOtherColumnsIsKeptUpToOneAndAHalfEqualShares() {
        val columns = listOf<Float?>(null, null, null)

        assertEquals(listOf(90f, 45f, 45f), ColumnLayout.widths(180f, columns, listOf(90f, 30f, 20f)))
        assertEquals(listOf(60f, 60f, 60f), ColumnLayout.widths(180f, columns, listOf(91f, 30f, 20f)))
    }

    @Test
    fun aLongWordStaysWholeBesideALongerLink() {
        assertEquals(listOf(65f, 140f, 90f, 65f),
                ColumnLayout.widths(360f, listOf(null, null, null, null), listOf(10f, 140f, 500f, 20f)))
    }

    @Test
    fun aWordThatFitsStaysWholeBesideALongLink() {
        assertEquals(listOf(80f, 60f, 40f), ColumnLayout.widths(180f, listOf(null, null, null), listOf(80f, 500f, 10f)))
    }

    @Test
    fun aLongWordStaysWholeBesideTwoLongerLinks() {
        assertEquals(listOf(90f, 90f, 110f, 70f),
                ColumnLayout.widths(360f, listOf(null, null, null, null), listOf(500f, 400f, 110f, 60f)))
    }

    @Test
    fun aLongWordThatExactlyFitsStaysWhole() {
        assertEquals(listOf(160f, 100f, 70f, 30f),
                ColumnLayout.widths(360f, listOf(null, null, null, null), listOf(160f, 100f, 70f, 30f)))
    }

    @Test
    fun aWordThatFitsIsKeptUpToTwoEqualShares() {
        val columns = listOf<Float?>(null, null, null, null)

        assertEquals(listOf(200f, 66f, 67f, 67f), ColumnLayout.widths(400f, columns, listOf(200f, 20f, 20f, 20f)))
        assertEquals(listOf(100f, 100f, 100f, 100f), ColumnLayout.widths(400f, columns, listOf(201f, 20f, 20f, 20f)))
    }

    @Test
    fun whenManyWordsDoNotFitEachIsKeptOnlyUpToOneAndAHalfEqualShares() {
        val columns = List<Float?>(6) { null }

        assertEquals(List(6) { 100f }, ColumnLayout.widths(600f, columns, listOf(215f, 183f, 86f, 210f, 39f, 183f)))
    }

    @Test
    fun aLinkThatFitsBesideOneOtherColumnTakesNoMoreThanAnEqualShare() {
        assertEquals(listOf(100f, 100f), ColumnLayout.widths(200f, listOf(null, null), listOf(170f, 20f)))
    }

    @Test
    fun sharedColumnsAreWholePointsAndUseTheFullWidth() {
        val widths = ColumnLayout.widths(523f, listOf(58f, null, null, null, null, null, null, null))

        assertEquals(523f, widths.sum())
        assertTrue(widths.toString(), widths.drop(1).all { it == 66f || it == 67f })
    }

    @Test
    fun theWidestWordLeavesOutTheSpacesAroundIt() {
        assertEquals(8f, widestWord("a Paycheck  \n in"))
        assertEquals(0f, widestWord(""))
        assertEquals(0f, widestWord("  \n "))
    }

    @Test
    fun aHyphenDoesNotEndAWord() {
        assertEquals(13f, widestWord("a self-employed b"))
        assertEquals(13f, widestWord("self\u2010employed"))
        assertEquals(13f, widestWord("self\u2013employed"))
        assertEquals(13f, widestWord("self\u00ADemployed"))
        assertEquals(5f, widestWord("Rent - food-"))
    }

    @Test
    fun aChineseNoteWithoutSpacesIsNotOneWord() {
        assertTrue(widestWord("本周购物的备注") < 7f)
    }

    private fun widestWord(text: String): Float {
        return ColumnLayout.widestWord(text, Locale.ENGLISH) { start, end -> (end - start).toFloat() }
    }
}
