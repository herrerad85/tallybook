package com.oriondev.moneywallet.model

import android.content.ContentValues
import android.content.Context

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.Contract.CategoryTag
import com.oriondev.moneywallet.storage.database.Contract.DebtType
import com.oriondev.moneywallet.storage.database.DebtLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.time.LocalDate
import java.util.Date

@RunWith(RobolectricTestRunner::class)
class DebtOverpaymentTest {

    companion object {

        private val TOMORROW = LocalDate.now().plusDays(1).toString() + " 12:00:00"
    }

    private lateinit var debts: DebtLedger
    private var cash = 0L
    private var groceries = 0L
    private var salary = 0L

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        PreferenceManager.initialize(context)
        TestDatabases.useFreshDatabase(context)
        debts = DebtLedger(context)
        cash = debts.ledger.insertWallet("Cash", "EUR")
        groceries = debts.ledger.insertCategory("Groceries", Contract.CategoryType.EXPENSE)
        salary = debts.ledger.insertCategory("Salary", Contract.CategoryType.INCOME)
    }

    @Test
    fun aPaymentOverWhatIsLeftLeavesTheDifferenceOnADebtAndOnACredit() {
        for (type in DebtType.values()) {
            val debt = insertDebt(type, 10000L)
            debts.pay(debt, type, cash, 2000L)

            assertEquals(7000L, extraOf(payment(debt, type, 15000L), tagOf(type)))
        }
    }

    @Test
    fun aPaymentOfExactlyWhatIsLeftLeavesNothing() {
        val debt = insertDebt(DebtType.DEBT, 10000L)
        debts.pay(debt, DebtType.DEBT, cash, 2000L)

        assertNull(extraOf(payment(debt, DebtType.DEBT, 8000L)))
    }

    @Test
    fun onADebtAlreadyPaidOffTheWholePaymentIsExtraAndNoMoreThanThat() {
        val debt = insertDebt(DebtType.DEBT, 10000L)
        debts.pay(debt, DebtType.DEBT, cash, 13000L)

        assertEquals(4000L, extraOf(payment(debt, DebtType.DEBT, 4000L)))
    }

    @Test
    fun moneyAddedToACreditRaisesWhatCanBeReceivedBeforeAnythingIsOver() {
        val credit = insertDebt(DebtType.CREDIT, 10000L)
        debts.lendMore(credit, cash, 5000L)

        assertNull(extraOf(payment(credit, DebtType.CREDIT, 15000L), CategoryTag.PAID_CREDIT))
        assertEquals(1000L, extraOf(payment(credit, DebtType.CREDIT, 16000L), CategoryTag.PAID_CREDIT))
    }

    @Test
    fun aDebtForNoMoneyIsNeverOver() {
        val debt = insertDebt(DebtType.DEBT, 0L)

        assertNull(extraOf(payment(debt, DebtType.DEBT, 4000L)))
    }

    @Test
    fun interestIsNeverExtra() {
        val debt = insertDebt(DebtType.DEBT, 10000L)
        debts.pay(debt, DebtType.DEBT, cash, 10000L)
        val credit = insertDebt(DebtType.CREDIT, 10000L)
        debts.pay(credit, DebtType.CREDIT, cash, 10000L)

        assertNull(extraOf(payment(debt, DebtType.DEBT, 500L), CategoryTag.DEBT_INTEREST))
        assertNull(extraOf(payment(credit, DebtType.CREDIT, 500L), CategoryTag.CREDIT_INTEREST))
    }

    @Test
    fun anUnconfirmedPaymentAndOneDatedAheadAreNotExtraAndOneDatedThisSecondIs() {
        val debt = insertDebt(DebtType.DEBT, 10000L)

        assertNull(extraOf(payment(debt, DebtType.DEBT, 15000L).apply {
            put(Contract.Transaction.CONFIRMED, false)
        }))
        assertNull(extraOf(payment(debt, DebtType.DEBT, 15000L).apply {
            put(Contract.Transaction.DATE, TOMORROW)
        }))
        assertEquals(5000L, extraOf(payment(debt, DebtType.DEBT, 15000L).apply {
            put(Contract.Transaction.DATE, DateUtils.getSQLDateTimeString(Date()))
        }))
    }

    @Test
    fun aLinkedTransactionIsExtraInTheDirectionOfTheDebtOnly() {
        val debt = insertDebt(DebtType.DEBT, 10000L)
        debts.pay(debt, DebtType.DEBT, cash, 14000L)

        assertEquals(3000L, extraOf(linked(debt, Contract.Direction.EXPENSE, 3000L), null))
        assertNull(extraOf(linked(debt, Contract.Direction.INCOME, 3000L), null))
    }

    @Test
    fun raisingAStoredPaymentCountsItOnce() {
        for (type in DebtType.values()) {
            val debt = insertDebt(type, 10000L)
            val stored = debts.pay(debt, type, cash, 8000L)

            assertEquals(3000L, extraOf(payment(debt, type, 13000L), tagOf(type), stored))
        }
    }

    @Test
    fun savingAnOldOverpaymentAtTheSameAmountStillLeavesItsExtra() {
        val debt = insertDebt(DebtType.DEBT, 10000L)
        val stored = debts.pay(debt, DebtType.DEBT, cash, 15000L)

        assertEquals(5000L, extraOf(payment(debt, DebtType.DEBT, 15000L), CategoryTag.PAID_DEBT, stored))
    }

    @Test
    fun aStoredRowThatDidNotCountTakesNothingOffWhatWasPaid() {
        val debt = insertDebt(DebtType.DEBT, 10000L)
        val unconfirmed = debts.pay(debt, DebtType.DEBT, cash, 15000L)
        update(unconfirmed, ContentValues().apply { put(Contract.Transaction.CONFIRMED, false) })
        val ahead = debts.pay(debt, DebtType.DEBT, cash, 15000L)
        update(ahead, ContentValues().apply { put(Contract.Transaction.DATE, TOMORROW) })

        for (stored in listOf(unconfirmed, ahead)) {
            assertEquals(5000L, extraOf(payment(debt, DebtType.DEBT, 15000L), CategoryTag.PAID_DEBT, stored))
        }
    }

    @Test
    fun aTransactionMovedHereFromAnotherDebtTakesNothingOffWhatWasPaidHere() {
        val other = insertDebt(DebtType.DEBT, 50000L)
        val stored = debts.ledger.insertTransaction(linked(other, Contract.Direction.EXPENSE, 15000L))
        val debt = insertDebt(DebtType.DEBT, 10000L)

        assertEquals(5000L, extraOf(linked(debt, Contract.Direction.EXPENSE, 15000L), null, stored))
    }

    @Test
    fun aStoredRowThatAddedToTheDebtNoLongerAddsOnceItBecomesAPayment() {
        val debt = insertDebt(DebtType.DEBT, 10000L)
        val stored = debts.ledger.insertTransaction(linked(debt, Contract.Direction.INCOME, 6000L))

        assertEquals(3000L, extraOf(linked(debt, Contract.Direction.EXPENSE, 13000L), null, stored))
    }

    @Test
    fun aStoredPaymentIsReadWithItsExtraAndAGoneOrNormalOneIsNot() {
        val debt = insertDebt(DebtType.DEBT, 10000L)
        val normal = debts.pay(debt, DebtType.DEBT, cash, 4000L)
        assertNull(DebtOverpayment.read(debts.ledger.resolver, normal))

        val over = debts.pay(debt, DebtType.DEBT, cash, 11000L)
        val overpayment = DebtOverpayment.read(debts.ledger.resolver, over)!!
        assertEquals(5000L, overpayment.extra)
        assertEquals(DebtType.CREDIT, overpayment.type)

        debts.ledger.flagTransactionDeleted(over)
        assertNull(DebtOverpayment.read(debts.ledger.resolver, over))
    }

    private fun insertDebt(type: DebtType, money: Long): Long = debts.insertDebt(type, cash, money, emptyList())

    private fun tagOf(type: DebtType): String = if (type == DebtType.DEBT) CategoryTag.PAID_DEBT else CategoryTag.PAID_CREDIT

    private fun payment(debt: Long, type: DebtType, money: Long): ContentValues =
            debts.ledger.transaction(cash, debts.ledger.systemCategory(tagOf(type)), money).apply {
                put(Contract.Transaction.DIRECTION, type.value)
                put(Contract.Transaction.TYPE, Contract.TransactionType.DEBT)
                put(Contract.Transaction.DEBT_ID, debt)
            }

    private fun linked(debt: Long, direction: Int, money: Long): ContentValues =
            debts.ledger.transaction(cash, if (direction == Contract.Direction.EXPENSE) groceries else salary, money).apply {
                put(Contract.Transaction.DIRECTION, direction)
                put(Contract.Transaction.DEBT_ID, debt)
            }

    private fun update(transaction: Long, values: ContentValues) {
        assertEquals(1, debts.ledger.resolver.update(debts.ledger.transactionUri(transaction), values, null, null))
    }

    private fun extraOf(values: ContentValues, categoryTag: String? = CategoryTag.PAID_DEBT, stored: Long? = null): Long? =
            DebtOverpayment.readExtra(debts.ledger.resolver, values, categoryTag, stored)
}
