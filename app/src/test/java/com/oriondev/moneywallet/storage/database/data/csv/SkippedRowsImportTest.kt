package com.oriondev.moneywallet.storage.database.data.csv

import android.content.Context

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.database.data.csv.ImportReview.Status
import com.oriondev.moneywallet.storage.database.data.csv.ImportReviewFixture.Companion.HEADER
import com.oriondev.moneywallet.storage.database.data.csv.ImportReviewFixture.Companion.MAPPED_HEADER
import com.oriondev.moneywallet.storage.preference.PreferenceManager

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SkippedRowsImportTest {

    private lateinit var context: Context
    private lateinit var fixture: ImportReviewFixture

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(context)
        TestDatabases.useFreshDatabase(context)
        fixture = ImportReviewFixture(context)
    }

    @Test
    fun aSkippedNativeRowIsNotSavedAndTheRowsAroundItAre() {
        val file = fixture.write(HEADER +
                "Cash,EUR,Food,2026-01-02 10:00:00,-5.00,Shop\n" +
                "Cash,EUR,Food,2026-01-03 10:00:00,-6.00,Bakery\n" +
                "Cash,EUR,Food,2026-01-04 10:00:00,-7.00,Deli\n")

        val alreadySaved = fixture.import(file, skippedRows = intArrayOf(1))

        assertEquals(0, alreadySaved)
        assertEquals(listOf("Shop 500", "Deli 700"), fixture.saved())
    }

    @Test
    fun aSkippedRowThatCannotBeReadNoLongerRefusesTheImportButAnyOtherSkipStillDoes() {
        val file = fixture.write(HEADER +
                "Cash,EUR,Food,2026-01-02 10:00:00,-5.00,Shop\n" +
                "Cash,EUR,Food,2026-02-30,-6.00,Bakery\n" +
                "Cash,EUR,Food,2026-01-04 10:00:00,-7.00,Deli\n")
        val refusalOfLineThree = "Line 3: the datetime \"2026-02-30\" is not a real date as yyyy-MM-dd HH:mm:ss or yyyy-MM-dd"

        assertEquals(refusalOfLineThree, fixture.refusal(file))
        assertEquals(refusalOfLineThree, fixture.refusal(file, skippedRows = intArrayOf(0)))
        assertEquals(0, fixture.count(DataContentProvider.CONTENT_TRANSACTIONS))

        fixture.import(file, skippedRows = intArrayOf(1))

        assertEquals(listOf("Shop 500", "Deli 700"), fixture.saved())
    }

    @Test
    fun aSkippedMappedRowIsNotSaved() {
        val card = fixture.wallet("Card", "USD")
        val file = fixture.write(MAPPED_HEADER +
                "01/02/2026,Shop,-5.00\n" +
                "01/03/2026,Cafe,-3.00\n" +
                "01/04/2026,Pay,20.00\n")

        fixture.import(file, fixture.mapping(card), intArrayOf(0))

        assertEquals(listOf("Cafe 300", "Pay 2000"), fixture.saved())
    }

    @Test
    fun theReviewsSkipLeavesBothCopiesOfAHeldRowToTheSaveWhichSavesOneAndSkipsOne() {
        val checking = fixture.wallet("Checking", "EUR")
        fixture.expense(checking, "2026-01-02 10:00:00", 500L, "Shop")
        val file = fixture.write(HEADER +
                "Checking,EUR,Food,2026-01-02 10:00:00,-5.00,Shop\n" +
                "Checking,EUR,Food,2026-01-02 10:00:00,-5.00,Shop\n" +
                "Checking,EUR,Food,2026-01-03 10:00:00,-3.00,Cafe\n")
        val review = fixture.review(file)
        assertEquals(listOf(Status.ALREADY_SAVED, Status.NEW, Status.NEW), review.rows.map { it.status })
        val unreadableAndUnticked = review.rows.filter { it.status == Status.UNREADABLE }.map { it.index }.toIntArray()
        assertArrayEquals(intArrayOf(), unreadableAndUnticked)

        val oneCopySkippedAsHeld = fixture.import(file, skippedRows = unreadableAndUnticked)

        assertEquals(1, oneCopySkippedAsHeld)
        val heldShopPlusOneSavedShopPlusCafe = listOf("Shop 500", "Shop 500", "Cafe 300")
        assertEquals(heldShopPlusOneSavedShopPlusCafe, fixture.saved())
    }

    @Test
    fun skippingTheRowAfterAQuotedLineBreakSkipsThatRowAndNotTheOneAfterTheLineBreak() {
        val file = fixture.write(HEADER +
                "Cash,EUR,Food,2026-01-02 10:00:00,-5.00,\"two\nlines\"\n" +
                "Cash,EUR,Food,2026-01-03 10:00:00,-6.00,Bakery\n" +
                "Cash,EUR,Food,2026-01-04 10:00:00,-7.00,Deli\n")

        fixture.import(file, skippedRows = intArrayOf(2))

        assertEquals(listOf("two\nlines 500", "Bakery 600"), fixture.saved())
    }

    @Test
    fun skippingAMappedRowWhoseQuoteNeverClosesSavesTheRowsBeforeIt() {
        val card = fixture.wallet("Card", "USD")
        val file = fixture.write(MAPPED_HEADER +
                "01/02/2026,Coffee,-3.50\n" +
                "01/03/2026,Bread,-2.00\n" +
                "01/04/2026,Tablet 11\" case,-20.00\n")
        val lastIndexOfThreeRows = 2

        fixture.import(file, fixture.mapping(card), intArrayOf(lastIndexOfThreeRows))

        assertEquals(listOf("Coffee 350", "Bread 200"), fixture.saved())
    }

    @Test
    fun anUnreadableRowAndTwoUntickedRowsAreAllSkippedAndOnlyTheRowsBetweenThemAreSaved() {
        val file = fixture.write(HEADER +
                "Cash,EUR,Food,2026-01-02 10:00:00,-1.00,Zero\n" +
                "Cash,EUR,Food,2026-01-03 10:00:00,-2.00,One\n" +
                "Cash,EUR,Food,2026-02-30,-3.00,Two\n" +
                "Cash,EUR,Food,2026-01-05 10:00:00,-4.00,Three\n" +
                "Cash,EUR,Food,2026-01-06 10:00:00,-5.00,Four\n")
        val review = fixture.review(file)
        assertEquals(listOf(Status.NEW, Status.NEW, Status.UNREADABLE, Status.NEW, Status.NEW), review.rows.map { it.status })
        val untickedOneAndFour = setOf(1, 4)
        val unreadableAndUnticked = review.rows.filter {
            it.status == Status.UNREADABLE || (it.status == Status.NEW && it.index in untickedOneAndFour)
        }.map { it.index }.toIntArray()
        assertArrayEquals(intArrayOf(1, 2, 4), unreadableAndUnticked)

        fixture.import(file, skippedRows = unreadableAndUnticked)

        assertEquals(listOf("Zero 100", "Three 400"), fixture.saved())
    }

    @Test
    fun skippingTheFirstAndLastOfFourMappedRowsSavesTheTwoInBetween() {
        val card = fixture.wallet("Card", "USD")
        val file = fixture.write(MAPPED_HEADER +
                "01/02/2026,Zero,-1.00\n" +
                "01/03/2026,One,-2.00\n" +
                "01/04/2026,Two,-3.00\n" +
                "01/05/2026,Three,-4.00\n")

        fixture.import(file, fixture.mapping(card), intArrayOf(0, 3))

        assertEquals(listOf("One 200", "Two 300"), fixture.saved())
    }
}
