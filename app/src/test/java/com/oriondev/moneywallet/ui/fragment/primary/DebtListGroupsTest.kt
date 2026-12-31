package com.oriondev.moneywallet.ui.fragment.primary

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView

import androidx.loader.content.CursorLoader
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.DeletedLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.storage.wrapper.DebtHeaderCursor
import com.oriondev.moneywallet.ui.activity.BackupListActivity
import com.oriondev.moneywallet.ui.adapter.recycler.DebtCursorAdapter
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.MoneyFormatter

import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class DebtListGroupsTest {

    private lateinit var ledger: DeletedLedger
    private var cash = 0L

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        PreferenceManager.initialize(context)
        TestDatabases.useFreshDatabase(context)
        PreferenceManager.setCurrentWallet(context, PreferenceManager.TOTAL_WALLET_ID)
        PreferenceManager.setDebtFinishedOnlyEnabled(false)
        ledger = DeletedLedger(context)
        cash = ledger.insertWallet("Cash", "EUR")
    }

    @Test
    fun theDebtTabListsOpenThenCompletedThenArchivedWhateverTheirDates() {
        insertOneOfEach(Contract.DebtType.DEBT)

        assertEquals(listOf("To pay: ${euros(7000L)}", "Part paid", "No money", "Completed", "Paid",
                "Archived", "Archived unpaid", "Archived paid", "Archived no money"),
                lines(Contract.DebtType.DEBT))
    }

    @Test
    fun theCreditTabListsOpenThenCompletedThenArchivedWhateverTheirDates() {
        insertOneOfEach(Contract.DebtType.CREDIT)

        assertEquals(listOf("To receive: ${euros(7000L)}", "Part paid", "No money", "Completed", "Paid",
                "Archived", "Archived unpaid", "Archived paid", "Archived no money"),
                lines(Contract.DebtType.CREDIT))
    }

    @Test
    fun showFinishedOnlyHidesTheOpenGroupAndKeepsTheOtherTwoApart() {
        for (type in Contract.DebtType.values()) {
            insertOneOfEach(type)
        }
        PreferenceManager.setDebtFinishedOnlyEnabled(true)

        for (type in Contract.DebtType.values()) {
            assertEquals(listOf("Completed", "Paid", "Archived", "Archived unpaid", "Archived paid",
                    "Archived no money"), lines(type))
        }
    }

    @Test
    fun anOpenDebtIsFollowedByTheArchivedHeadingWhenNoneIsPaidOff() {
        insert(Contract.DebtType.DEBT, "Open", 1000L, 0L, false, 9)
        insert(Contract.DebtType.DEBT, "Put away", 2000L, 0L, true, 1)

        assertEquals(listOf("To pay: ${euros(1000L)}", "Open", "Archived", "Put away"),
                lines(Contract.DebtType.DEBT))
    }

    @Test
    fun aListOfOneGroupHasOnlyThatHeading() {
        insert(Contract.DebtType.DEBT, "Put away", 2000L, 0L, true, 1)
        insert(Contract.DebtType.CREDIT, "Paid back", 2000L, 2000L, false, 1)

        assertEquals(listOf("Archived", "Put away"), lines(Contract.DebtType.DEBT))
        assertEquals(listOf("Completed", "Paid back"), lines(Contract.DebtType.CREDIT))
    }

    private fun insertOneOfEach(type: Contract.DebtType) {
        insert(type, "Part paid", 10000L, 3000L, false, 9)
        insert(type, "No money", 0L, 0L, false, 10)
        insert(type, "Paid", 5000L, 5000L, false, 5)
        insert(type, "Archived unpaid", 4000L, 0L, true, 1)
        insert(type, "Archived paid", 4000L, 4000L, true, 2)
        insert(type, "Archived no money", 0L, 0L, true, 3)
    }

    private fun insert(type: Contract.DebtType, description: String, money: Long, paid: Long, archived: Boolean,
                       daysAgo: Long) {
        val debt = ContentUris.parseId(ledger.resolver.insert(DataContentProvider.CONTENT_DEBTS, ContentValues().apply {
            put(Contract.Debt.TYPE, type.value)
            put(Contract.Debt.ICON, DeletedLedger.ICON)
            put(Contract.Debt.DESCRIPTION, description)
            put(Contract.Debt.DATE, LocalDate.now().minusDays(daysAgo).toString())
            put(Contract.Debt.WALLET_ID, cash)
            put(Contract.Debt.MONEY, money)
            put(Contract.Debt.ARCHIVED, archived)
            put(Contract.Debt.INSERT_MASTER_TRANSACTION, false)
        })!!)
        if (paid > 0L) {
            val isDebt = type == Contract.DebtType.DEBT
            val category = if (isDebt) Contract.CategoryTag.PAID_DEBT else Contract.CategoryTag.PAID_CREDIT
            ledger.insertTransaction(ledger.transaction(cash, ledger.systemCategory(category), paid).apply {
                put(Contract.Transaction.DIRECTION, if (isDebt) Contract.Direction.EXPENSE else Contract.Direction.INCOME)
                put(Contract.Transaction.TYPE, Contract.TransactionType.DEBT)
                put(Contract.Transaction.DEBT_ID, debt)
            })
        }
    }

    private fun lines(type: Contract.DebtType): List<String> {
        val lines = mutableListOf<String>()
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = DebtListFragment.newInstance(type)
                activity.supportFragmentManager.beginTransaction()
                        .add(android.R.id.content, fragment)
                        .commitNow()
                val adapter = DebtCursorAdapter(fragment)
                adapter.changeCursor((fragment.onCreateLoader(0, null) as CursorLoader).loadInBackground())
                for (position in 0 until adapter.itemCount) {
                    val viewType = adapter.getItemViewType(position)
                    val holder = adapter.onCreateViewHolder(FrameLayout(activity), viewType)
                    adapter.onBindViewHolder(holder, position)
                    lines.add(if (viewType == DebtHeaderCursor.TYPE_HEADER) {
                        "${text(holder.itemView, R.id.left_text_view)} ${text(holder.itemView, R.id.right_text_view)}".trim()
                    } else {
                        text(holder.itemView, R.id.primary_text_view)
                    })
                }
                adapter.changeCursor(null)
            }
        }
        return lines
    }

    private fun text(row: View, id: Int): String = row.findViewById<TextView>(id).text.toString()

    private fun euros(money: Long): String =
            MoneyFormatter.getInstance().getNotTintedString(CurrencyManager.getCurrency("EUR"), money)
}
