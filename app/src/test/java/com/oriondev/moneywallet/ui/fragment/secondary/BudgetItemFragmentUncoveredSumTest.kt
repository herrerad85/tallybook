package com.oriondev.moneywallet.ui.fragment.secondary

import android.content.Context
import android.os.Looper
import android.view.View
import android.widget.TextView

import androidx.fragment.app.FragmentActivity
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.SplitLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.ui.activity.BackupListActivity
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.MoneyFormatter

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import org.junit.Assert.assertEquals
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class BudgetItemFragmentUncoveredSumTest {

    companion object {

        private const val CATEGORY_LIMIT = 100000L
        private const val COUNTED = "Counts category budgets with the same dates, inside these wallets"
        private const val UNCOVERED = "Not in a category budget"
    }

    private lateinit var mContext: Context

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        SplitLedger.build(mContext)
        SplitLedger.insertCategoryBudget(mContext, 1100, SplitLedger.GROCERIES)
    }

    @Test
    fun theSumRowShowsWhatNoCategoryBudgetCoversBeforeWhatCounts() {
        insertCategoryBudget(1104, 30000, SplitLedger.FUEL, "2026-01-01", "2026-01-31")
        insertExpensesBudget(1101, "2026-01-01", "2026-01-31")
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val row = showSumRow(activity, 1101)
                awaitText(row, text(money(130000), line("Fuel", 30000), line("Groceries", CATEGORY_LIMIT),
                        line(UNCOVERED, (41300 - 10600 - 14500).toLong()), COUNTED))
                assertEquals(View.VISIBLE, row.visibility)
            }
        }
    }

    @Test
    fun theSumRowLeavesTheLineOutWhenEveryLineIsCovered() {
        insertCategoryBudget(1108, 40000, SplitLedger.GROCERIES, "2026-02-01", "2026-02-28")
        insertExpensesBudget(1106, "2026-02-01", "2026-02-28")
        insertTransaction(1301, SplitLedger.GROCERIES, 700, "2026-02-10 12:00:00")
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val row = showSumRow(activity, 1106)
                awaitText(row, text(money(40000), line("Groceries", 40000), COUNTED))
                assertEquals(View.VISIBLE, row.visibility)
            }
        }
    }

    @Test
    fun theSumRowStaysHiddenForABudgetWithNoCountedCategoryBudget() {
        insertExpensesBudget(1101, "2026-01-01", "2026-01-31")
        insertExpensesBudget(1107, "2026-03-01", "2026-03-31")
        insertTransaction(1302, SplitLedger.FUEL, 500, "2026-03-10 12:00:00")
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = addPanel(activity)
                val row = load(fragment, 1101).findViewById<TextView>(R.id.category_sum_text_view)
                awaitText(row, text(money(CATEGORY_LIMIT), line("Groceries", CATEGORY_LIMIT),
                        line(UNCOVERED, (41300 - 10600).toLong()), COUNTED))
                load(fragment, 1107)
                assertEquals(View.GONE, row.visibility)
            }
        }
    }

    @Test
    fun aPanelShowingAnotherBudgetShowsOnlyWhatThatOneLeavesUncovered() {
        insertCategoryBudget(1108, 40000, SplitLedger.GROCERIES, "2026-02-01", "2026-02-28")
        insertCategoryBudget(1109, 20000, SplitLedger.PHARMACY, "2026-03-01", "2026-03-31")
        insertExpensesBudget(1101, "2026-01-01", "2026-01-31")
        insertExpensesBudget(1106, "2026-02-01", "2026-02-28")
        insertExpensesBudget(1107, "2026-03-01", "2026-03-31")
        insertTransaction(1301, SplitLedger.GROCERIES, 700, "2026-02-10 12:00:00")
        insertTransaction(1302, SplitLedger.FUEL, 500, "2026-03-10 12:00:00")
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = addPanel(activity)
                val row = load(fragment, 1101).findViewById<TextView>(R.id.category_sum_text_view)
                awaitText(row, text(money(CATEGORY_LIMIT), line("Groceries", CATEGORY_LIMIT),
                        line(UNCOVERED, (41300 - 10600).toLong()), COUNTED))
                load(fragment, 1106)
                awaitText(row, text(money(40000), line("Groceries", 40000), COUNTED))
                load(fragment, 1107)
                awaitText(row, text(money(20000), line("Pharmacy", 20000), line(UNCOVERED, 500), COUNTED))
            }
        }
    }

    private fun showSumRow(activity: FragmentActivity, budget: Long): TextView {
        return load(addPanel(activity), budget).findViewById(R.id.category_sum_text_view)
    }

    private fun addPanel(activity: FragmentActivity): BudgetItemFragment {
        val fragment = BudgetItemFragment()
        activity.supportFragmentManager
                .beginTransaction()
                .add(android.R.id.content, fragment)
                .commitNow()
        return fragment
    }

    private fun load(fragment: BudgetItemFragment, budget: Long): View {
        fragment.showItemId(budget)
        val wheel = fragment.view!!.findViewById<View>(R.id.secondary_panel_progress_wheel)
        var i = 0
        while (i < 200 && wheel.visibility != View.GONE) {
            idle()
            i++
        }
        assertEquals("the budget never loaded", View.GONE, wheel.visibility)
        return fragment.view!!
    }

    private fun awaitText(view: TextView, text: String) {
        var i = 0
        while (i < 200 && text != view.text.toString()) {
            idle()
            i++
        }
        assertEquals(text, view.text.toString())
    }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
        try {
            Thread.sleep(25)
        } catch (e: InterruptedException) {
            throw AssertionError(e)
        }
    }

    private fun text(vararg lines: String): String {
        return lines.joinToString("\n")
    }

    private fun line(name: String, money: Long): String {
        return name + ": " + money(money)
    }

    private fun money(money: Long): String {
        val currency: CurrencyUnit? = CurrencyManager.getCurrency("EUR")
        return MoneyFormatter.getInstance().getNotTintedString(currency, money)
    }

    private fun insertCategoryBudget(id: Long, money: Long, category: Long, startDate: String, endDate: String) {
        SplitLedger.insertCategoryBudget(mContext, id, category)
        SplitLedger.database(mContext).execSQL("UPDATE budgets SET budget_money = ?, budget_start_date = ?, " +
                "budget_end_date = ? WHERE budget_id = ?", arrayOf<Any?>(money, startDate, endDate, id))
    }

    private fun insertTransaction(id: Long, category: Long, money: Long, date: String) {
        SplitLedger.database(mContext).execSQL("INSERT INTO transactions (transaction_id, transaction_money, " +
                        "transaction_date, transaction_description, transaction_category, " +
                        "transaction_direction, transaction_type, transaction_wallet, " +
                        "transaction_confirmed, transaction_count_in_total, uuid, last_edit, " +
                        "deleted) VALUES (?, ?, ?, 'Spent', ?, ?, ?, ?, 1, 1, ?, 1, 0)",
                arrayOf<Any?>(id, money, date, category, Contract.Direction.EXPENSE, Contract.TransactionType.STANDARD,
                        SplitLedger.CASH, "transaction-" + id))
    }

    private fun insertExpensesBudget(id: Long, startDate: String, endDate: String) {
        SplitLedger.database(mContext).execSQL("INSERT INTO budgets (budget_id, budget_type, " +
                        "budget_start_date, budget_end_date, budget_money, budget_currency, " +
                        "uuid, last_edit, deleted) VALUES (?, ?, ?, ?, 999, 'EUR', ?, 1, 0)",
                arrayOf<Any?>(id, Contract.BudgetType.EXPENSES.value, startDate, endDate, "budget-" + id))
        for (wallet in longArrayOf(SplitLedger.CASH, SplitLedger.BANK)) {
            SplitLedger.database(mContext).execSQL("INSERT INTO budget_wallets (_budget, _wallet, uuid, " +
                    "last_edit, deleted) VALUES (?, ?, ?, 1, 0)", arrayOf<Any?>(id, wallet, "bw-" + id + "-" + wallet))
        }
    }
}
