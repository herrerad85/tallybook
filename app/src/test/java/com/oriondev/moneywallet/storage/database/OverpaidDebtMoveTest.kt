package com.oriondev.moneywallet.storage.database

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteException

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.database.Contract.CategoryTag
import com.oriondev.moneywallet.storage.database.Contract.DebtType
import com.oriondev.moneywallet.storage.preference.PreferenceManager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class OverpaidDebtMoveTest {

    companion object {

        private val YESTERDAY = LocalDate.now().minusDays(1).toString()
    }

    private lateinit var debts: DebtLedger
    private lateinit var ledger: DeletedLedger
    private var cash = 0L
    private var event = 0L
    private var ann = 0L
    private var bob = 0L

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        PreferenceManager.initialize(context)
        TestDatabases.useFreshDatabase(context)
        debts = DebtLedger(context)
        ledger = debts.ledger
        cash = ledger.insertWallet("Cash", "EUR")
        event = ledger.insertEvent("Trip")
        ann = ledger.insertPerson("Ann")
        bob = ledger.insertPerson("Bob")
    }

    @Test
    fun theExtraLeavesThePaymentForARowOfTheNewCreditAndNoTotalMoves() {
        val debt = debts.insertDebt(DebtType.DEBT, cash, 10000L, listOf(ann))
        val payment = debts.pay(debt, DebtType.DEBT, cash, 15000L)
        update(payment, ContentValues().apply { put(Contract.Transaction.EVENT_ID, event) })
        val balance = balance()
        val eventSum = eventSum()

        val credit = open(DebtType.CREDIT, payment, 5000L)

        val reduced = row(payment)
        assertEquals(10000L, reduced["transaction_money"])
        assertEquals(debt, reduced["transaction_debt"])
        assertEquals(ledger.systemCategory(CategoryTag.PAID_DEBT), reduced["transaction_category"])
        val moved = rowOf(credit)
        assertEquals(5000L, moved["transaction_money"])
        assertEquals(ledger.systemCategory(CategoryTag.CREDIT), moved["transaction_category"])
        assertEquals(Contract.Direction.EXPENSE.toLong(), moved["transaction_direction"])
        assertEquals(Contract.TransactionType.DEBT.toLong(), moved["transaction_type"])
        assertEquals("$YESTERDAY 12:00:00", moved["transaction_date"])
        assertEquals("Moved", moved["transaction_description"])
        assertEquals(cash, moved["transaction_wallet"])
        assertEquals(setOf(bob), peopleOf(moved))
        assertEquals(-15000L, balance)
        assertEquals(balance, balance())
        assertEquals("EUR -15000", eventSum)
        assertEquals(eventSum, eventSum())
        assertEquals(-10000L, debtValue(debt, Contract.Debt.PROGRESS))
        assertNull(debtValue(credit, Contract.Debt.PROGRESS))
    }

    @Test
    fun anAmountBelowTheExtraLeavesTheRestOnThePayment() {
        val payment = debts.pay(insertDebt(DebtType.DEBT), DebtType.DEBT, cash, 15000L)

        val credit = open(DebtType.CREDIT, payment, 3000L)

        assertEquals(12000L, row(payment)["transaction_money"])
        assertEquals(3000L, rowOf(credit)["transaction_money"])
        assertEquals(-15000L, balance())
    }

    @Test
    fun tooMuchReceivedOnACreditBecomesIncomeOfTheNewDebt() {
        val payment = debts.pay(insertDebt(DebtType.CREDIT), DebtType.CREDIT, cash, 15000L)

        val debt = open(DebtType.DEBT, payment, 5000L)

        assertEquals(10000L, row(payment)["transaction_money"])
        val moved = rowOf(debt)
        assertEquals(5000L, moved["transaction_money"])
        assertEquals(ledger.systemCategory(CategoryTag.DEBT), moved["transaction_category"])
        assertEquals(Contract.Direction.INCOME.toLong(), moved["transaction_direction"])
        assertEquals(15000L, balance())
    }

    @Test
    fun aPaymentThatIsAllExtraBecomesTheCreditsOwnRowAndKeepsItsEventAttachmentAndFlag() {
        val debt = insertDebt(DebtType.DEBT)
        debts.pay(debt, DebtType.DEBT, cash, 10000L)
        val payment = debts.pay(debt, DebtType.DEBT, cash, 4000L)
        val receipt = ledger.insertAttachment("receipt")
        update(payment, ContentValues().apply {
            put(Contract.Transaction.EVENT_ID, event)
            put(Contract.Transaction.COUNT_IN_TOTAL, false)
            put(Contract.Transaction.ATTACHMENT_IDS, ledger.ids(listOf(receipt)))
        })
        val eventSum = eventSum()

        val credit = open(DebtType.CREDIT, payment, 4000L)

        assertEquals(2L, ledger.count("transactions", "1 = 1"))
        val converted = rowOf(credit)
        assertEquals(payment, converted["transaction_id"])
        assertEquals(4000L, converted["transaction_money"])
        assertEquals(ledger.systemCategory(CategoryTag.CREDIT), converted["transaction_category"])
        assertEquals("$YESTERDAY 12:00:00", converted["transaction_date"])
        assertEquals("Moved", converted["transaction_description"])
        assertEquals(setOf(bob), peopleOf(converted))
        assertEquals(event, converted["transaction_event"])
        assertEquals(0L, converted["transaction_count_in_total"])
        assertEquals(receipt, ledger.rows("transaction_attachment", "_transaction = $payment").single()["_attachment"])
        assertEquals(eventSum, eventSum())
        assertEquals(-10000L, balance())
        assertEquals(-10000L, debtValue(debt, Contract.Debt.PROGRESS))
    }

    @Test
    fun aLinkedTransactionThatIsAllExtraStopsBeingAPlainOne() {
        val debt = insertDebt(DebtType.DEBT)
        debts.pay(debt, DebtType.DEBT, cash, 10000L)
        val groceries = ledger.insertCategory("Groceries", Contract.CategoryType.EXPENSE)
        val linked = ledger.insertTransaction(ledger.transaction(cash, groceries, 4000L).apply {
            put(Contract.Transaction.DEBT_ID, debt)
        })

        val credit = open(DebtType.CREDIT, linked, 4000L)

        val converted = rowOf(credit)
        assertEquals(linked, converted["transaction_id"])
        assertEquals(Contract.TransactionType.DEBT.toLong(), converted["transaction_type"])
        assertEquals(ledger.systemCategory(CategoryTag.CREDIT), converted["transaction_category"])
        assertEquals(0L, debtValue(credit, Contract.Debt.ADDED))
    }

    @Test
    fun moneyLeftOutOfTheTotalStaysOutOfIt() {
        val payment = debts.pay(insertDebt(DebtType.DEBT), DebtType.DEBT, cash, 15000L)
        update(payment, ContentValues().apply { put(Contract.Transaction.COUNT_IN_TOTAL, false) })

        val credit = open(DebtType.CREDIT, payment, 5000L)

        assertEquals(0L, rowOf(credit)["transaction_count_in_total"])
        assertEquals(0L, balance())
    }

    @Test
    fun aPaymentThatIsGoneOrTooSmallOpensNothing() {
        val debt = insertDebt(DebtType.DEBT)
        val small = debts.pay(debt, DebtType.DEBT, cash, 4000L)
        val gone = debts.pay(debt, DebtType.DEBT, cash, 15000L)
        ledger.flagTransactionDeleted(gone)
        val transactions = ledger.rows("transactions", "1 = 1")
        val people = ledger.rows("debt_people", "1 = 1")

        for (payment in listOf(small, gone)) {
            assertThrows(SQLiteException::class.java) { open(DebtType.CREDIT, payment, 5000L) }
        }

        assertEquals(debt, ledger.rows("debts", "1 = 1").single()["debt_id"])
        assertEquals(transactions, ledger.rows("transactions", "1 = 1"))
        assertEquals(people, ledger.rows("debt_people", "1 = 1"))
    }

    @Test
    fun theRowOfTheNewCreditFollowsItsEditsAndIsDeletedWithIt() {
        val debt = insertDebt(DebtType.DEBT)
        val split = open(DebtType.CREDIT, debts.pay(debt, DebtType.DEBT, cash, 15000L), 5000L)
        val whole = open(DebtType.CREDIT, debts.pay(debt, DebtType.DEBT, cash, 4000L), 4000L)

        for (credit in listOf(split, whole)) {
            val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_DEBTS, credit)
            assertEquals(1, ledger.resolver.update(uri, ContentValues().apply {
                put(Contract.Debt.MONEY, 7000L)
                put(Contract.Debt.DESCRIPTION, "Renamed")
            }, null, null))
            val followed = rowOf(credit)
            assertEquals(7000L, followed["transaction_money"])
            assertEquals("Renamed", followed["transaction_description"])

            assertEquals(1, ledger.resolver.delete(uri, null, null))
            assertEquals(0L, ledger.count("transactions", "transaction_id = ${followed["transaction_id"]}"))
        }
        assertEquals(-10000L, balance())
    }

    private fun insertDebt(type: DebtType): Long = debts.insertDebt(type, cash, 10000L, emptyList())

    private fun open(type: DebtType, payment: Long, money: Long): Long =
            ContentUris.parseId(ledger.resolver.insert(DataContentProvider.CONTENT_DEBTS, ContentValues().apply {
                put(Contract.Debt.TYPE, type.value)
                put(Contract.Debt.ICON, DeletedLedger.ICON)
                put(Contract.Debt.DESCRIPTION, "Moved")
                put(Contract.Debt.DATE, YESTERDAY)
                put(Contract.Debt.WALLET_ID, cash)
                put(Contract.Debt.MONEY, money)
                put(Contract.Debt.ARCHIVED, false)
                put(Contract.Debt.PEOPLE_IDS, ledger.ids(listOf(bob)))
                put(Contract.Debt.INSERT_MASTER_TRANSACTION, false)
                put(Contract.Debt.OVERPAID_TRANSACTION_ID, payment)
            })!!)

    private fun update(transaction: Long, values: ContentValues) {
        assertEquals(1, ledger.resolver.update(ledger.transactionUri(transaction), values, null, null))
    }

    private fun row(transaction: Long): Map<String, Any?> = ledger.rows("transactions", "transaction_id = $transaction").single()

    private fun rowOf(debt: Long): Map<String, Any?> = ledger.rows("transactions", "transaction_debt = $debt").single()

    private fun peopleOf(row: Map<String, Any?>): Set<Any?> =
            ledger.rows("transaction_people", "_transaction = ${row["transaction_id"]}").map { it["_person"] }.toSet()

    private fun balance(): Any? =
            ledger.view(ContentUris.withAppendedId(DataContentProvider.CONTENT_WALLETS, cash)).single()[Contract.Wallet.TOTAL_MONEY] ?: 0L

    private fun eventSum(): Any? =
            ledger.view(ContentUris.withAppendedId(DataContentProvider.CONTENT_EVENTS, event)).single()[Contract.Event.PROGRESS]

    private fun debtValue(debt: Long, column: String): Any? =
            ledger.view(ContentUris.withAppendedId(DataContentProvider.CONTENT_DEBTS, debt)).single()[column]
}
