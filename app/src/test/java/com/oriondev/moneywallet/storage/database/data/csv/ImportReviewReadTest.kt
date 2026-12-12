package com.oriondev.moneywallet.storage.database.data.csv

import android.content.ContentUris
import android.content.Context

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.SplitPartsCodec
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.database.data.csv.ImportReview.Status
import com.oriondev.moneywallet.storage.database.data.csv.ImportReviewFixture.Companion.HEADER
import com.oriondev.moneywallet.storage.database.data.csv.ImportReviewFixture.Companion.MAPPED_HEADER
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ImportReviewReadTest {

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
    fun threeGoodRowsForAWalletThatDoesNotExistAreListedAsWrittenAndNothingIsSaved() {
        val walletsBefore = fixture.count(DataContentProvider.CONTENT_WALLETS)
        val transactionsBefore = fixture.count(DataContentProvider.CONTENT_TRANSACTIONS)
        val file = fixture.write(HEADER +
                "Travel,EUR,Food,2026-03-01 09:00:00,-12.50,Lunch\n" +
                "Travel,EUR,Salary,2026-03-02 10:00:00,1500.00,Pay\n" +
                "Travel,USD,Taxi,2026-03-03,-7.25,Cab\n")

        val rows = fixture.review(file).rows

        assertEquals(listOf(0, 1, 2), rows.map { it.index })
        assertEquals(listOf(Status.NEW, Status.NEW, Status.NEW), rows.map { it.status })
        assertEquals(listOf("2026-03-01 09:00:00", "2026-03-02 10:00:00", "2026-03-03 00:00:00"),
                rows.map { DateUtils.getSQLDateTimeString(it.date) })
        assertEquals(listOf(-1250L, 150000L, -725L), rows.map { it.money })
        assertEquals(listOf("EUR", "EUR", "USD"), rows.map { it.currency })
        assertEquals(listOf("Lunch", "Pay", "Cab"), rows.map { it.description })
        assertEquals(listOf("Travel", "Travel", "Travel"), rows.map { it.wallet })
        assertEquals(listOf("Food", "Salary", "Taxi"), rows.map { it.category })
        assertEquals(walletsBefore, fixture.count(DataContentProvider.CONTENT_WALLETS))
        assertEquals(transactionsBefore, fixture.count(DataContentProvider.CONTENT_TRANSACTIONS))
    }

    @Test
    fun aRowWithADateThatIsNotRealIsListedWithTheRefusalTheImportGivesForIt() {
        val file = fixture.write(HEADER +
                "Cash,EUR,Food,2026-01-02 10:00:00,-5.00,Shop\n" +
                "Cash,EUR,Food,2026-02-30,-6.00,Bakery\n" +
                "Cash,EUR,Food,2026-01-04 10:00:00,-7.00,Deli\n")
        val refusalOfLineThree = "Line 3: the datetime \"2026-02-30\" is not a real date as yyyy-MM-dd HH:mm:ss or yyyy-MM-dd"

        val rows = fixture.review(file).rows

        assertEquals(listOf(Status.NEW, Status.UNREADABLE, Status.NEW), rows.map { it.status })
        assertEquals(refusalOfLineThree, rows[1].reason)
        assertEquals(fixture.refusal(file), rows[1].reason)
    }

    @Test
    fun ofTwoCopiesOfARowTheWalletHoldsOnceOnlyTheFirstIsAlreadySaved() {
        val checking = fixture.wallet("Checking", "EUR")
        fixture.expense(checking, "2026-01-02 10:00:00", 500L, "Shop")
        val file = fixture.write(HEADER +
                "Checking,EUR,Food,2026-01-02 10:00:00,-5.00,Shop\n" +
                "Checking,EUR,Food,2026-01-02 10:00:00,-5.00,Shop\n" +
                "Checking,EUR,Food,2026-01-03 10:00:00,-3.00,Cafe\n")

        val rows = fixture.review(file).rows

        assertEquals(listOf(Status.ALREADY_SAVED, Status.NEW, Status.NEW), rows.map { it.status })
    }

    @Test
    fun aMappedRowThePickedWalletHoldsIsAlreadySavedAndEveryAmountIsInThatWalletsCurrency() {
        val card = fixture.wallet("Card", "USD")
        fixture.expense(card, "2026-01-03 00:00:00", 300L, "Cafe")
        val file = fixture.write(MAPPED_HEADER +
                "01/02/2026,Shop,-5.00\n" +
                "01/03/2026,Cafe,-3.00\n" +
                "01/04/2026,Pay,20.00\n")

        val rows = fixture.review(file, fixture.mapping(card)).rows

        assertEquals(listOf(Status.NEW, Status.ALREADY_SAVED, Status.NEW), rows.map { it.status })
        assertEquals(listOf("USD", "USD", "USD"), rows.map { it.currency })
        assertEquals(listOf(-500L, -300L, 2000L), rows.map { it.money })
    }

    @Test
    fun aMappedFileWhosePickedWalletWasDeletedFailsAsAWhole() {
        val card = fixture.wallet("Card", "USD")
        val mapping = fixture.mapping(card)
        assertEquals(1, context.contentResolver.delete(
                ContentUris.withAppendedId(DataContentProvider.CONTENT_WALLETS, card), null, null))
        val file = fixture.write(MAPPED_HEADER + "01/02/2026,Shop,-5.00\n")
        try {
            fixture.review(file, mapping)
            fail("the review has to fail")
        } catch (expected: RuntimeException) {
            assertEquals("the wallet picked for this import no longer exists", expected.message)
        }
    }

    @Test
    fun aMappedQuoteThatNeverClosesOnTheLastRowIsThatRowsReasonAndTheRowsBeforeItAreNew() {
        val card = fixture.wallet("Card", "USD")
        val file = fixture.write(MAPPED_HEADER +
                "01/02/2026,Coffee,-3.50\n" +
                "01/03/2026,Bread,-2.00\n" +
                "01/04/2026,Tablet 11\" case,-20.00\n")

        val rows = fixture.review(file, fixture.mapping(card)).rows

        assertEquals(listOf(0, 1, 2), rows.map { it.index })
        assertEquals(listOf(Status.NEW, Status.NEW, Status.UNREADABLE), rows.map { it.status })
        assertEquals("Line 4: a quote in this row is not closed on the same line, and every row has to fit on one line",
                rows[2].reason)
    }

    @Test
    fun aNativeRowWhoseQuotesHoldALineBreakIsOneIndexAndTheNextRowHasTheNextIndex() {
        val file = fixture.write(HEADER +
                "Cash,EUR,Food,2026-01-02 10:00:00,-5.00,\"two\nlines\"\n" +
                "Cash,EUR,Food,2026-01-03 10:00:00,-6.00,Bakery\n" +
                "Cash,EUR,Food,2026-01-04 10:00:00,-7.00,Deli\n")

        val rows = fixture.review(file).rows

        assertEquals(listOf(0, 1, 2), rows.map { it.index })
        assertEquals(listOf("two\nlines", "Bakery", "Deli"), rows.map { it.description })
    }

    @Test
    fun exactlyTenThousandMappedRowsAreAllReadAndOneMoreIsTooLargeToReview() {
        val card = fixture.wallet("Card", "USD")
        val tenThousandRows = 10_000
        val atTheLimit = fixture.review(fixture.write(mappedRows(tenThousandRows)), fixture.mapping(card))
        assertFalse(atTheLimit.isTooLarge)
        assertEquals(tenThousandRows, atTheLimit.rows.size)

        val tenThousandAndOneRows = 10_001
        val pastTheLimit = fixture.review(fixture.write(mappedRows(tenThousandAndOneRows)), fixture.mapping(card))
        assertTrue(pastTheLimit.isTooLarge)
        assertTrue(pastTheLimit.rows.size <= tenThousandRows)
    }

    @Test
    fun aNativeRowWithTheWrongNumberOfCellsIsListedWithTheReadersRefusalAndReadingGoesOn() {
        val file = fixture.write("wallet,currency,category,datetime,money\n" +
                "Cash,EUR,Food,2026-01-01,1\n" +
                "Cash,EUR,Food\n" +
                "Cash,EUR,Food,2026-01-02,2\n")
        val refusalOfRecordThree = "Error on record number 3: The number of data elements is not the same as " +
                "the number of header elements. Expected 5, found 3."

        val rows = fixture.review(file).rows

        assertEquals(listOf(Status.NEW, Status.UNREADABLE, Status.NEW), rows.map { it.status })
        assertEquals(refusalOfRecordThree, rows[1].reason)
        assertEquals(fixture.refusal(file), rows[1].reason)
    }

    @Test
    fun theLinesOfASplitTransactionTheWalletHoldsAreAlreadySavedBecauseEveryRowIsCountedFirst() {
        val checking = fixture.wallet("Checking", "EUR")
        val fuel = fixture.category("Fuel")
        fixture.expense(checking, "2026-01-02 10:00:00", 1000L, "Shop",
                SplitPartsCodec.encode(listOf(SplitPartsCodec.Part(fuel, 300L, null))))
        val file = fixture.write(HEADER +
                "Checking,EUR,Held,2026-01-02 10:00:00,-7.00,Shop\n" +
                "Checking,EUR,Fuel,2026-01-02 10:00:00,-3.00,Shop\n")

        val rows = fixture.review(file).rows

        assertEquals(listOf(Status.ALREADY_SAVED, Status.ALREADY_SAVED), rows.map { it.status })
        val bothLinesSkippedByTheSave = 2
        assertEquals(bothLinesSkippedByTheSave, fixture.import(file))
    }

    @Test
    fun aDescriptionLongerThanTwoHundredCharactersIsKeptToTheFirstTwoHundred() {
        val twoHundred = "a".repeat(200)
        val file = fixture.write(HEADER + "Cash,EUR,Food,2026-01-02 10:00:00,-5.00,${twoHundred}bcd\n")

        assertEquals(twoHundred, fixture.review(file).rows[0].description)
    }

    private fun mappedRows(rows: Int): String {
        val builder = StringBuilder(MAPPED_HEADER)
        for (row in 0 until rows) {
            builder.append("01/02/2026,Row ").append(row).append(",-1.00\n")
        }
        return builder.toString()
    }
}
