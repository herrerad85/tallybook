package com.oriondev.moneywallet.storage.database

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.util.LruCache

import androidx.appcompat.app.AppCompatActivity
import androidx.loader.content.CursorLoader
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.model.Money
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.storage.wrapper.DebtHeaderCursor
import com.oriondev.moneywallet.ui.fragment.primary.DebtListFragment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.util.ReflectionHelpers

import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class DebtLinkedTransactionTest {

    companion object {

        private const val DELETED_AT = 1765000000000L

        private val OPENED = LocalDate.now().minusDays(30).toString()

        private val TOMORROW = LocalDate.now().plusDays(1).toString() + " 12:00:00"

        private const val BASE_SAVING_SPLIT_QUERY = "SELECT 1 FROM transactions AS t JOIN savings AS o ON " +
                "t.transaction_saving = o.saving_id JOIN wallets AS w ON o.saving_wallet = w.wallet_id WHERE " +
                "t.deleted = 0 AND o.deleted = 0 AND w.deleted = 0 AND t.transaction_category IN (?, ?) AND " +
                "t.transaction_wallet != o.saving_wallet AND (t.transaction_wallet = ? OR o.saving_wallet = ?) LIMIT 1"
    }

    private lateinit var context: Context
    private lateinit var ledger: DeletedLedger
    private var cash = 0L
    private var bank = 0L
    private var travel = 0L
    private var groceries = 0L
    private var salary = 0L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(context)
        TestDatabases.useFreshDatabase(context)
        PreferenceManager.setCurrentWallet(context, PreferenceManager.TOTAL_WALLET_ID)
        ledger = DeletedLedger(context)
        cash = ledger.insertWallet("Cash", "EUR")
        bank = ledger.insertWallet("Bank", "EUR")
        travel = ledger.insertWallet("Travel", "USD")
        groceries = ledger.insertCategory("Groceries", Contract.CategoryType.EXPENSE)
        salary = ledger.insertCategory("Salary", Contract.CategoryType.INCOME)
    }

    @Test
    fun aLinkedExpenseOnADebtPaysItDownBesideAPaymentAndAddsNothing() {
        val debt = insertDebt(Contract.DebtType.DEBT, 100L)
        linked(debt, Contract.Direction.EXPENSE, 30L)
        paid(debt, Contract.DebtType.DEBT, 20L)

        val row = listedRow(Contract.DebtType.DEBT, debt)

        assertEquals(50L, Math.abs(row[Contract.Debt.PROGRESS] as Long))
        assertEquals(0L, row[Contract.Debt.ADDED])
        assertEquals(100L, total(row))
    }

    @Test
    fun aLinkedIncomeOnADebtAddsToItAndLeavesItsProgressAlone() {
        val debt = insertDebt(Contract.DebtType.DEBT, 100L)
        linked(debt, Contract.Direction.EXPENSE, 30L)
        paid(debt, Contract.DebtType.DEBT, 20L)
        linked(debt, Contract.Direction.INCOME, 40L)

        val row = listedRow(Contract.DebtType.DEBT, debt)

        assertEquals(40L, row[Contract.Debt.ADDED])
        assertEquals(140L, total(row))
        assertEquals(50L, Math.abs(row[Contract.Debt.PROGRESS] as Long))
    }

    @Test
    fun onACreditALinkedIncomeIsProgressWithThePaidCreditSignAndALinkedExpenseIsAdded() {
        val paidOnly = insertDebt(Contract.DebtType.CREDIT, 100L)
        paid(paidOnly, Contract.DebtType.CREDIT, 10L)
        val credit = insertDebt(Contract.DebtType.CREDIT, 100L)
        paid(credit, Contract.DebtType.CREDIT, 10L)
        linked(credit, Contract.Direction.INCOME, 25L)
        linked(credit, Contract.Direction.EXPENSE, 60L)

        val paidRow = listedRow(Contract.DebtType.CREDIT, paidOnly)
        val row = listedRow(Contract.DebtType.CREDIT, credit)

        assertEquals(10L, paidRow[Contract.Debt.PROGRESS])
        assertEquals(35L, row[Contract.Debt.PROGRESS])
        assertEquals(60L, row[Contract.Debt.ADDED])
        assertEquals(160L, total(row))
    }

    @Test
    fun linkedRowsThatAreDeletedUnconfirmedOrDatedTomorrowCountInNeitherColumn() {
        val debt = insertDebt(Contract.DebtType.DEBT, 100L)
        linked(debt, Contract.Direction.EXPENSE, 5L)
        ledger.flagTransactionDeleted(linked(debt, Contract.Direction.EXPENSE, 30L), DELETED_AT)
        linked(debt, Contract.Direction.EXPENSE, 30L, confirmed = false)
        linked(debt, Contract.Direction.EXPENSE, 30L, date = TOMORROW)
        ledger.flagTransactionDeleted(linked(debt, Contract.Direction.INCOME, 40L), DELETED_AT)
        linked(debt, Contract.Direction.INCOME, 40L, confirmed = false)
        linked(debt, Contract.Direction.INCOME, 40L, date = TOMORROW)

        val row = listedRow(Contract.DebtType.DEBT, debt)

        assertEquals(-5L, row[Contract.Debt.PROGRESS])
        assertEquals(0L, row[Contract.Debt.ADDED])
        assertEquals(100L, total(row))
    }

    @Test
    fun aDebtWithNoLinkedRowsReadsAddedAsZeroAndEveryOtherColumnAsAtBase() {
        val ann = ledger.insertPerson("Ann")
        val debt = ContentUris.parseId(ledger.resolver.insert(DataContentProvider.CONTENT_DEBTS, ContentValues().apply {
            put(Contract.Debt.TYPE, Contract.DebtType.DEBT.value)
            put(Contract.Debt.ICON, DeletedLedger.ICON)
            put(Contract.Debt.DESCRIPTION, "Car loan")
            put(Contract.Debt.DATE, "2026-01-10")
            put(Contract.Debt.WALLET_ID, cash)
            put(Contract.Debt.NOTE, "Signed")
            put(Contract.Debt.MONEY, 10000L)
            put(Contract.Debt.ARCHIVED, false)
            put(Contract.Debt.PEOPLE_IDS, ledger.ids(listOf(ann)))
            put(Contract.Debt.INSERT_MASTER_TRANSACTION, true)
        })!!)
        ledger.insertTransaction(ledger.transaction(cash, ledger.systemCategory(Contract.CategoryTag.PAID_DEBT), 2000L).apply {
            put(Contract.Transaction.TYPE, Contract.TransactionType.DEBT)
            put(Contract.Transaction.DEBT_ID, debt)
        })
        ledger.insertTransaction(ledger.transaction(cash, ledger.systemCategory(Contract.CategoryTag.DEBT_INTEREST), 500L).apply {
            put(Contract.Transaction.TYPE, Contract.TransactionType.DEBT)
            put(Contract.Transaction.DEBT_ID, debt)
        })

        val row = ledger.view(ContentUris.withAppendedId(DataContentProvider.CONTENT_DEBTS, debt)).single()

        assertEquals(0L, row[Contract.Debt.ADDED])
        val base = mapOf<String, Any?>(
                "debt_archived" to 0L,
                "debt_date" to "2026-01-10",
                "debt_description" to "Car loan",
                "debt_expiration_date" to null,
                "debt_icon" to "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}",
                "debt_id" to 1L,
                "debt_interest" to -500L,
                "debt_money" to 10000L,
                "debt_note" to "Signed",
                "debt_person_ids" to "<1>",
                "debt_place" to null,
                "debt_place_address" to null,
                "debt_place_icon" to null,
                "debt_place_latitude" to null,
                "debt_place_longitude" to null,
                "debt_place_name" to null,
                "debt_place_tag" to null,
                "debt_progress" to -2000L,
                "debt_tag" to null,
                "debt_type" to 0L,
                "debt_wallet" to 1L,
                "debt_wallet_archived" to 0L,
                "debt_wallet_count_in_total" to 1L,
                "debt_wallet_currency" to "EUR",
                "debt_wallet_icon" to "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}",
                "debt_wallet_name" to "Cash",
                "debt_wallet_tag" to null)
        assertEquals(base, row - Contract.Debt.ADDED)
    }

    @Test
    fun aDebtRowOnAUserCategoryCountsInNeitherNewPath() {
        val debt = insertDebt(Contract.DebtType.DEBT, 100L)
        ledger.insertTransaction(ledger.transaction(cash, groceries, 30L).apply {
            put(Contract.Transaction.TYPE, Contract.TransactionType.DEBT)
            put(Contract.Transaction.DEBT_ID, debt)
        })
        ledger.insertTransaction(ledger.transaction(cash, salary, 40L).apply {
            put(Contract.Transaction.DIRECTION, Contract.Direction.INCOME)
            put(Contract.Transaction.TYPE, Contract.TransactionType.DEBT)
            put(Contract.Transaction.DEBT_ID, debt)
        })

        val row = listedRow(Contract.DebtType.DEBT, debt)

        assertEquals(null, row[Contract.Debt.PROGRESS])
        assertEquals(0L, row[Contract.Debt.ADDED])
    }

    @Test
    fun aDebtOpenedAtNothingAndGrownByALinkedIncomeIsNotSettledUntilItIsPaidDown() {
        val debt = insertDebt(Contract.DebtType.DEBT, 0L, master = false)
        linked(debt, Contract.Direction.INCOME, 50L)

        assertEquals(0L, listedRow(Contract.DebtType.DEBT, debt)[DebtHeaderCursor.COLUMN_IS_SETTLED])

        linked(debt, Contract.Direction.EXPENSE, 50L)

        assertEquals(1L, listedRow(Contract.DebtType.DEBT, debt)[DebtHeaderCursor.COLUMN_IS_SETTLED])
    }

    @Test
    fun aDebtPaidInFullIsUnsettledAgainOnceALinkedIncomeAddsToIt() {
        val debt = insertDebt(Contract.DebtType.DEBT, 100L)
        paid(debt, Contract.DebtType.DEBT, 100L)

        assertEquals(1L, listedRow(Contract.DebtType.DEBT, debt)[DebtHeaderCursor.COLUMN_IS_SETTLED])

        linked(debt, Contract.Direction.INCOME, 10L)

        assertEquals(0L, listedRow(Contract.DebtType.DEBT, debt)[DebtHeaderCursor.COLUMN_IS_SETTLED])
    }

    @Test
    fun theHeaderOfTheOpenDebtsSumsWhatIsLeftOnEachIncludingWhatWasAdded() {
        val first = insertDebt(Contract.DebtType.DEBT, 100L)
        paid(first, Contract.DebtType.DEBT, 30L)
        val second = insertDebt(Contract.DebtType.DEBT, 200L)
        linked(second, Contract.Direction.INCOME, 50L)
        linked(second, Contract.Direction.EXPENSE, 20L)

        val header = listed(Contract.DebtType.DEBT).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(DebtHeaderCursor.TYPE_HEADER, cursor.getInt(DebtHeaderCursor.INDEX_ITEM_TYPE))
            assertEquals(DebtHeaderCursor.HEADER_CURRENT, cursor.getInt(DebtHeaderCursor.INDEX_HEADER_TYPE))
            cursor.getString(DebtHeaderCursor.INDEX_HEADER_MONEY)
        }

        assertEquals(Money("EUR", 300L).toString(), header)
    }

    @Test
    fun aLinkedRowInAWalletOfAnotherCurrencyIsRefusedAndInAnotherWalletOfTheSameCurrencyIsAccepted() {
        val debt = insertDebt(Contract.DebtType.DEBT, 100L)
        try {
            linked(debt, Contract.Direction.EXPENSE, 30L, wallet = travel)
            fail("a transaction in dollars was linked to a debt in euros")
        } catch (e: SQLiteDataException) {
            assertEquals(Contract.ErrorCode.WALLETS_NOT_CONSISTENT, e.errorCode)
        }
        assertEquals(0L, ledger.count("transactions", "transaction_wallet = $travel"))

        val accepted = linked(debt, Contract.Direction.EXPENSE, 30L, wallet = bank)

        assertEquals(bank, ledger.rows("transactions", "transaction_id = $accepted").single()["transaction_wallet"])
    }

    @Test
    fun aLinkedRowCannotBeMovedNorRestoredIntoAWalletOfAnotherCurrency() {
        val debt = insertDebt(Contract.DebtType.DEBT, 100L)
        val moved = linked(debt, Contract.Direction.EXPENSE, 30L)
        try {
            ledger.resolver.update(ledger.transactionUri(moved), ContentValues().apply {
                put(Contract.Transaction.WALLET_ID, travel)
            }, null, null)
            fail("a transaction linked to a euro debt was moved to a dollar wallet")
        } catch (e: SQLiteDataException) {
            assertEquals(Contract.ErrorCode.WALLETS_NOT_CONSISTENT, e.errorCode)
        }
        assertEquals(cash, ledger.rows("transactions", "transaction_id = $moved").single()["transaction_wallet"])

        val restored = linked(debt, Contract.Direction.EXPENSE, 30L, wallet = bank)
        val payment = paid(debt, Contract.DebtType.DEBT, 20L, wallet = bank)
        ledger.flagTransactionDeleted(restored, DELETED_AT)
        ledger.flagTransactionDeleted(payment, DELETED_AT)
        assertEquals(1, ledger.resolver.update(ContentUris.withAppendedId(DataContentProvider.CONTENT_WALLETS, bank),
                ContentValues().apply { put(Contract.Wallet.CURRENCY, "USD") }, null, null))
        for (transaction in listOf(payment, restored)) {
            try {
                ledger.restoreTransaction(transaction)
                fail("a row filed against a euro debt was restored into a dollar wallet")
            } catch (e: SQLiteDataException) {
                assertEquals(Contract.ErrorCode.WALLETS_NOT_CONSISTENT, e.errorCode)
            }
            assertEquals(setOf<Any?>(DELETED_AT), ledger.deletedOf(ledger.rows("transactions", "transaction_id = $transaction")))
        }
    }

    @Test
    fun aWalletHoldingALinkedRowOfADebtInAnotherWalletCannotChangeCurrencyAndTheSavingCheckIsUnchanged() {
        val debt = insertDebt(Contract.DebtType.DEBT, 100L)
        linked(debt, Contract.Direction.INCOME, 40L, wallet = bank)
        for (wallet in listOf(bank, cash)) {
            try {
                ledger.resolver.update(ContentUris.withAppendedId(DataContentProvider.CONTENT_WALLETS, wallet),
                        ContentValues().apply { put(Contract.Wallet.CURRENCY, "USD") }, null, null)
                fail("a wallet on one side of a linked transaction and its debt changed currency")
            } catch (e: SQLiteDataException) {
                assertEquals(Contract.ErrorCode.WALLETS_NOT_CONSISTENT, e.errorCode)
            }
            assertEquals("EUR", ledger.rows("wallets", "wallet_id = $wallet").single()["wallet_currency"])
        }

        assertEquals(1, ledger.resolver.update(ContentUris.withAppendedId(DataContentProvider.CONTENT_WALLETS, travel),
                ContentValues().apply { put(Contract.Wallet.CURRENCY, "GBP") }, null, null))

        val database = SQLDatabase.getShared(context).readableDatabase
        val pool: Any = ReflectionHelpers.getField(database, "mConnectionPoolLocked")
        val connection: Any = ReflectionHelpers.getField(pool, "mAvailablePrimaryConnection")
        val cache: LruCache<String, Any> = ReflectionHelpers.getField(connection, "mPreparedStatementCache")
        val savingQueries = cache.snapshot().keys.filter { it.contains(" JOIN savings AS o ") }
        assertEquals(listOf(BASE_SAVING_SPLIT_QUERY), savingQueries)
    }

    @Test
    fun aDebtWithOnlyItsMasterTransactionStillMovesToAWalletOfAnotherCurrencyAsAtBase() {
        val debt = insertDebt(Contract.DebtType.DEBT, 100L)
        val master = ledger.rows("transactions", "transaction_debt = $debt").single()["transaction_id"] as Long
        val dollars = ledger.insertWallet("Dollars", "USD")

        assertEquals(1, ledger.resolver.update(ledger.transactionUri(master), ContentValues().apply {
            put(Contract.Transaction.WALLET_ID, travel)
        }, null, null))
        assertEquals(travel, ledger.rows("debts", "debt_id = $debt").single()["debt_wallet"])

        assertEquals(1, ledger.resolver.update(ContentUris.withAppendedId(DataContentProvider.CONTENT_DEBTS, debt),
                ContentValues().apply { put(Contract.Debt.WALLET_ID, cash) }, null, null))
        assertEquals(cash, ledger.rows("transactions", "transaction_id = $master").single()["transaction_wallet"])

        val foreignMaster = ledger.insertTransaction(ledger.transaction(dollars,
                ledger.systemCategory(Contract.CategoryTag.DEBT), 100L).apply {
            put(Contract.Transaction.DIRECTION, Contract.Direction.INCOME)
            put(Contract.Transaction.TYPE, Contract.TransactionType.DEBT)
            put(Contract.Transaction.DEBT_ID, debt)
        })
        assertTrue(foreignMaster > 0)
    }

    @Test
    fun deletingADebtUnlinksAndKeepsItsLinkedRowsAndDeletesItsOwnRowsAsAtBase() {
        val debt = insertDebt(Contract.DebtType.DEBT, 100L)
        val master = ledger.rows("transactions", "transaction_debt = $debt").single()["transaction_id"] as Long
        val live = linked(debt, Contract.Direction.EXPENSE, 30L)
        val binned = linked(debt, Contract.Direction.INCOME, 40L)
        val payment = paid(debt, Contract.DebtType.DEBT, 20L)
        ledger.flagTransactionDeleted(binned, DELETED_AT)
        ledger.database().execSQL("UPDATE transactions SET last_edit = 1 WHERE transaction_id IN ($live, $binned)")

        assertEquals(1, ledger.resolver.delete(ContentUris.withAppendedId(DataContentProvider.CONTENT_DEBTS, debt), null, null))

        val liveRow = ledger.rows("transactions", "transaction_id = $live").single()
        val binnedRow = ledger.rows("transactions", "transaction_id = $binned").single()
        assertEquals(null, liveRow["transaction_debt"])
        assertEquals(groceries, liveRow["transaction_category"])
        assertEquals(0L, liveRow["deleted"])
        assertNotEquals(1L, liveRow["last_edit"])
        assertEquals(null, binnedRow["transaction_debt"])
        assertEquals(salary, binnedRow["transaction_category"])
        assertEquals(DELETED_AT, binnedRow["deleted"])
        assertNotEquals(1L, binnedRow["last_edit"])
        assertEquals(0L, ledger.count("transactions", "transaction_id IN ($master, $payment)"))
        assertEquals(0L, ledger.count("debts", "debt_id = $debt"))

        assertEquals(1, ledger.restoreTransaction(binned))
        assertEquals(0L, ledger.rows("transactions", "transaction_id = $binned").single()["deleted"])
    }

    @Test
    fun aDebtRenamedFromItsMasterTransactionKeepsItsEmojiIcon() {
        val emoji = "{\"type\":\"color\",\"color\":\"#E91E63\",\"name\":\"\uD83D\uDE97\",\"emoji\":true}"
        val debt = insertDebt(Contract.DebtType.DEBT, 100L, icon = emoji)

        renameFromMasterTransaction(debt, "Car repair")

        val row = ledger.rows("debts", "debt_id = $debt").single()
        assertEquals("Car repair", row["debt_description"])
        assertEquals(emoji, row["debt_icon"])
    }

    @Test
    fun aDebtRenamedFromItsMasterTransactionGetsTheNewLettersOnItsLetterIcon() {
        val letters = "{\"type\":\"color\",\"color\":\"#E91E63\",\"name\":\"L\"}"
        val debt = insertDebt(Contract.DebtType.DEBT, 100L, icon = letters)

        renameFromMasterTransaction(debt, "Car repair")

        val row = ledger.rows("debts", "debt_id = $debt").single()
        assertEquals("Car repair", row["debt_description"])
        assertEquals("{\"type\":\"color\",\"color\":\"#E91E63\",\"name\":\"CR\"}", row["debt_icon"])
    }

    private fun renameFromMasterTransaction(debt: Long, description: String) {
        val master = ledger.rows("transactions", "transaction_debt = $debt").single()["transaction_id"] as Long
        assertEquals(1, ledger.resolver.update(ledger.transactionUri(master), ContentValues().apply {
            put(Contract.Transaction.DESCRIPTION, description)
        }, null, null))
    }

    private fun insertDebt(type: Contract.DebtType, money: Long, master: Boolean = true,
                           icon: String = DeletedLedger.ICON): Long =
            ContentUris.parseId(ledger.resolver.insert(DataContentProvider.CONTENT_DEBTS, ContentValues().apply {
                put(Contract.Debt.TYPE, type.value)
                put(Contract.Debt.ICON, icon)
                put(Contract.Debt.DESCRIPTION, "Loan")
                put(Contract.Debt.DATE, OPENED)
                put(Contract.Debt.WALLET_ID, cash)
                put(Contract.Debt.MONEY, money)
                put(Contract.Debt.ARCHIVED, false)
                put(Contract.Debt.INSERT_MASTER_TRANSACTION, master)
            })!!)

    private fun linked(debt: Long, direction: Int, money: Long, wallet: Long = cash, confirmed: Boolean = true,
                       date: String = DeletedLedger.DATE): Long =
            ledger.insertTransaction(ledger.transaction(wallet,
                    if (direction == Contract.Direction.INCOME) salary else groceries, money).apply {
                put(Contract.Transaction.DIRECTION, direction)
                put(Contract.Transaction.DEBT_ID, debt)
                put(Contract.Transaction.CONFIRMED, confirmed)
                put(Contract.Transaction.DATE, date)
            })

    private fun paid(debt: Long, type: Contract.DebtType, money: Long, wallet: Long = cash): Long =
            ledger.insertTransaction(ledger.transaction(wallet, ledger.systemCategory(
                    if (type == Contract.DebtType.DEBT) Contract.CategoryTag.PAID_DEBT else Contract.CategoryTag.PAID_CREDIT),
                    money).apply {
                put(Contract.Transaction.DIRECTION,
                        if (type == Contract.DebtType.DEBT) Contract.Direction.EXPENSE else Contract.Direction.INCOME)
                put(Contract.Transaction.TYPE, Contract.TransactionType.DEBT)
                put(Contract.Transaction.DEBT_ID, debt)
            })

    private fun total(row: Map<String, Any?>): Long = (row[Contract.Debt.MONEY] as Long) + (row[Contract.Debt.ADDED] as Long)

    private fun listed(type: Contract.DebtType): Cursor {
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        try {
            val fragment = DebtListFragment.newInstance(type)
            controller.get().supportFragmentManager.beginTransaction()
                    .add(android.R.id.content, fragment)
                    .commitNow()
            return (fragment.onCreateLoader(0, null) as CursorLoader).loadInBackground()!!
        } finally {
            controller.pause().stop().destroy()
        }
    }

    private fun listedRow(type: Contract.DebtType, debt: Long): Map<String, Any?> = listed(type).use { cursor ->
        val rows = mutableListOf<Map<String, Any?>>()
        while (cursor.moveToNext()) {
            if (cursor.getInt(DebtHeaderCursor.INDEX_ITEM_TYPE) == DebtHeaderCursor.TYPE_ITEM
                    && cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Debt.ID)) == debt) {
                rows.add(listOf(Contract.Debt.MONEY, Contract.Debt.PROGRESS, Contract.Debt.ADDED,
                        DebtHeaderCursor.COLUMN_IS_SETTLED).associateWith { column ->
                    val index = cursor.getColumnIndexOrThrow(column)
                    if (cursor.isNull(index)) null else cursor.getLong(index)
                })
            }
        }
        rows.single()
    }
}
