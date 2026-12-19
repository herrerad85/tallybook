package com.oriondev.moneywallet.ui.fragment.secondary

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.database.CursorWrapper
import android.net.Uri
import android.os.Looper
import android.view.View
import android.widget.TextView

import androidx.fragment.app.FragmentActivity
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.SplitLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.ui.activity.BackupListActivity
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.MoneyFormatter

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class BudgetItemFragmentTest {

    companion object {

        private const val CATEGORY_LIMIT = 100000L
        private const val PACE = 990L
        private const val COUNTED = "Counts category budgets with the same dates, inside these wallets"
        private const val UNCOVERED = "Not in a category budget"
    }

    private lateinit var mContext: Context
    private lateinit var mTimeZone: TimeZone

    @Before
    fun setUp() {
        mTimeZone = TimeZone.getDefault()
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        SplitLedger.build(mContext)
        SplitLedger.insertCategoryBudget(mContext, 1100, SplitLedger.GROCERIES)
    }

    @After
    fun tearDown() {
        BudgetItemFragment.sToday = null
        TimeZone.setDefault(mTimeZone)
    }

    @Test
    fun tappingTheSumMakesItTheLimit() {
        insertExpensesBudget(1101, 999, null)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val row = showSumRow(activity, 1101)
                assertEquals(View.VISIBLE, row.visibility)
                assertTrue(row.isClickable)
                row.performClick()
            }
        }
        assertEquals(CATEGORY_LIMIT, storedMoneyOf(1101))
    }

    @Test
    fun aFollowedBudgetAndOneAlreadyAtTheSumCannotBeTapped() {
        insertExpensesBudget(1102, 999, Contract.Budget.TAG_FOLLOWS_CATEGORIES)
        insertExpensesBudget(1103, CATEGORY_LIMIT, null)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                for (budget in longArrayOf(1102, 1103)) {
                    val row: View = showSumRow(activity, budget)
                    assertEquals(View.VISIBLE, row.visibility)
                    assertFalse(row.isClickable)
                }
            }
        }
    }

    @Test
    fun aFollowedBudgetShowsTheSumAsItsLimit() {
        insertExpensesBudget(1102, 999, Contract.Budget.TAG_FOLLOWS_CATEGORIES)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val limit = showPanel(activity, 1102).findViewById<TextView>(R.id.money_text_view)
                assertEquals(MoneyFormatter.getInstance().getNotTintedString(CurrencyManager.getCurrency("EUR"),
                        CATEGORY_LIMIT, MoneyFormatter.CurrencyMode.ALWAYS_HIDDEN), limit.text.toString())
            }
        }
        assertEquals(999, storedMoneyOf(1102))
    }

    @Test
    fun spentPerDayDividesWhatWasSpentOverTheDaysSoFarCountingToday() {
        insertPaceWallet()
        insertPaceTransaction(1201, SplitLedger.GROCERIES, Contract.Direction.EXPENSE, 1000)
        insertPaceBudget(1202, Contract.BudgetType.EXPENSES, null)
        insertPaceBudget(1203, Contract.BudgetType.CATEGORY, SplitLedger.GROCERIES)
        pinToday(2026, 1, 7)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                for (budget in longArrayOf(1202, 1203)) {
                    val row = showPanel(activity, budget).findViewById<TextView>(R.id.spent_per_day_text_view)
                    assertEquals(View.VISIBLE, row.visibility)
                    assertEquals(money((1000 / 7).toLong()), row.text.toString())
                }
            }
        }
    }

    @Test
    fun onTheStartDaySpentPerDayIsWhatWasSpentThatDay() {
        insertPaceWallet()
        insertPaceTransaction(1201, SplitLedger.GROCERIES, Contract.Direction.EXPENSE, 1000,
                "2026-01-01 09:00:00")
        insertPaceBudget(1202, Contract.BudgetType.EXPENSES, null)
        pinToday(2026, 1, 1)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val row = showPanel(activity, 1202).findViewById<TextView>(R.id.spent_per_day_text_view)
                assertEquals(View.VISIBLE, row.visibility)
                assertEquals(money(1000), row.text.toString())
            }
        }
    }

    @Test
    fun spentPerDayCountsWholeDaysAcrossAClockChange() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
        insertPaceWallet()
        insertPaceTransaction(1201, SplitLedger.GROCERIES, Contract.Direction.EXPENSE, 1000,
                "2026-03-05 12:00:00")
        insertPaceBudget(1202, Contract.BudgetType.EXPENSES, null, "2026-03-01", "2026-03-31")
        pinToday(2026, 3, 10)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val row = showPanel(activity, 1202).findViewById<TextView>(R.id.spent_per_day_text_view)
                assertEquals(View.VISIBLE, row.visibility)
                assertEquals(money((1000 / 10).toLong()), row.text.toString())
            }
        }
    }

    @Test
    fun aPanelShowingAnIncomeBudgetAfterAnExpenseOneHidesSpentPerDay() {
        insertPaceWallet()
        insertPaceTransaction(1201, SplitLedger.GROCERIES, Contract.Direction.EXPENSE, 1000)
        insertPaceBudget(1202, Contract.BudgetType.EXPENSES, null)
        insertPaceBudget(1203, Contract.BudgetType.INCOMES, null)
        pinToday(2026, 1, 7)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = addPanel(activity)
                var row = load(fragment, 1202).findViewById<View>(R.id.spent_per_day_text_view)
                assertEquals(View.VISIBLE, row.visibility)
                row = load(fragment, 1203).findViewById(R.id.spent_per_day_text_view)
                assertEquals(View.GONE, row.visibility)
            }
        }
    }

    @Test
    fun anExpiredBudgetSpreadsWhatWasSpentOverItsWholePeriod() {
        insertPaceWallet()
        insertPaceTransaction(1201, SplitLedger.GROCERIES, Contract.Direction.EXPENSE, 1000)
        insertPaceBudget(1202, Contract.BudgetType.EXPENSES, null)
        pinToday(2026, 3, 1)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val row = showPanel(activity, 1202).findViewById<TextView>(R.id.spent_per_day_text_view)
                assertEquals(View.VISIBLE, row.visibility)
                assertEquals(money((1000 / 31).toLong()), row.text.toString())
            }
        }
    }

    @Test
    fun spentPerDayIsHiddenBeforeTheBudgetStarts() {
        insertPaceWallet()
        insertPaceBudget(1202, Contract.BudgetType.EXPENSES, null)
        pinToday(2025, 12, 20)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val row = showPanel(activity, 1202).findViewById<View>(R.id.spent_per_day_text_view)
                assertEquals(View.GONE, row.visibility)
            }
        }
    }

    @Test
    fun spentPerDayIsHiddenWhenTheStartIsAfterTheEnd() {
        insertPaceWallet()
        insertPaceBudget(1202, Contract.BudgetType.EXPENSES, null, "2026-02-01", "2026-01-31")
        insertPaceBudget(1203, Contract.BudgetType.EXPENSES, null, "2026-02-02", "2026-01-31")
        pinToday(2026, 3, 1)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                for (budget in longArrayOf(1202, 1203)) {
                    val row = showPanel(activity, budget).findViewById<View>(R.id.spent_per_day_text_view)
                    assertEquals(View.GONE, row.visibility)
                }
            }
        }
    }

    @Test
    fun spentPerDayIsHiddenOnIncomeBudgets() {
        insertPaceWallet()
        insertPaceTransaction(1201, SplitLedger.SALARY, Contract.Direction.INCOME, 1000)
        insertPaceBudget(1202, Contract.BudgetType.INCOMES, null)
        insertPaceBudget(1203, Contract.BudgetType.CATEGORY, SplitLedger.SALARY)
        pinToday(2026, 1, 7)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                for (budget in longArrayOf(1202, 1203)) {
                    val row = showPanel(activity, budget).findViewById<View>(R.id.spent_per_day_text_view)
                    assertEquals(View.GONE, row.visibility)
                }
            }
        }
    }

    @Test
    fun theSumRowListsEachCountedCategoryBudgetByNameAndWhatCounts() {
        insertCategoryBudget(1104, 30000, SplitLedger.PHARMACY)
        insertCategoryBudget(1105, 20000, SplitLedger.FUEL)
        insertCategoryBudget(1109, 70000, SplitLedger.SALARY)
        insertExpensesBudget(1101, 999, null)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val row = showSumRow(activity, 1101)
                awaitText(row, text(money(150000), line("Fuel", 20000), line("Groceries", CATEGORY_LIMIT),
                        line("Pharmacy", 30000), line(UNCOVERED, (41300 - 10600 - 14500 - 2500).toLong()), COUNTED))
                assertEquals(View.VISIBLE, row.visibility)
            }
        }
    }

    @Test
    fun theSumRowHidesForABudgetWithNoCountedCategoryBudget() {
        insertExpensesBudget(1101, 999, null)
        insertExpensesBudget(1106, 999, null, "2026-02-01", "2026-02-28")
        val provider = Robolectric.setupContentProvider(SlowDataContentProvider::class.java,
                DataContentProvider.CONTENT_BUDGETS.authority)
        try {
            ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val fragment = addPanel(activity)
                    val row = load(fragment, 1101).findViewById<TextView>(R.id.category_sum_text_view)
                    awaitText(row, text(money(CATEGORY_LIMIT), line("Groceries", CATEGORY_LIMIT),
                            line(UNCOVERED, (41300 - 10600).toLong()), COUNTED))
                    SlowDataContentProvider.watch(categoryBudgetsUri(1106))
                    load(fragment, 1106)
                    awaitCountDown(SlowDataContentProvider.sRead!!)
                    assertEquals(View.GONE, row.visibility)
                }
            }
        } finally {
            SlowDataContentProvider.reset()
            provider.shutdown()
        }
    }

    @Test
    fun theSumRowIsTheSameWhicheverLoaderFinishesFirst() {
        insertCategoryBudget(1104, 30000, SplitLedger.FUEL)
        insertExpensesBudget(1101, 999, null)
        val full = text(money(130000), line("Fuel", 30000), line("Groceries", CATEGORY_LIMIT),
                line(UNCOVERED, (41300 - 10600 - 14500).toLong()), COUNTED)
        val provider = Robolectric.setupContentProvider(SlowDataContentProvider::class.java,
                DataContentProvider.CONTENT_BUDGETS.authority)
        try {
            ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val fragment = addPanel(activity)
                    SlowDataContentProvider.hold(categoryBudgetsUri(1101))
                    val row = load(fragment, 1101).findViewById<TextView>(R.id.category_sum_text_view)
                    assertEquals(text(money(130000), line(UNCOVERED, (41300 - 10600 - 14500).toLong()), COUNTED),
                            row.text.toString())
                    SlowDataContentProvider.sRelease!!.countDown()
                    awaitText(row, full)
                    SlowDataContentProvider.hold(ContentUris.withAppendedId(DataContentProvider.CONTENT_BUDGETS, 1101))
                    SlowDataContentProvider.watch(categoryBudgetsUri(1101))
                    fragment.showItemId(1101)
                    awaitCountDown(SlowDataContentProvider.sRead!!)
                    SlowDataContentProvider.sRelease!!.countDown()
                    awaitLoaded(fragment)
                    assertEquals(full, row.text.toString())
                    assertEquals(View.VISIBLE, row.visibility)
                }
            }
        } finally {
            SlowDataContentProvider.reset()
            provider.shutdown()
        }
    }

    @Test
    fun theSumRowListsEachCategoryBudgetOnceAfterTheDataChanges() {
        insertCategoryBudget(1104, 30000, SplitLedger.FUEL)
        insertExpensesBudget(1101, 999, null)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val row = showSumRow(activity, 1101)
                awaitText(row, text(money(130000), line("Fuel", 30000), line("Groceries", CATEGORY_LIMIT),
                        line(UNCOVERED, (41300 - 10600 - 14500).toLong()), COUNTED))
                mContext.contentResolver.delete(
                        ContentUris.withAppendedId(DataContentProvider.CONTENT_BUDGETS, 1104), null, null)
                awaitText(row, text(money(CATEGORY_LIMIT), line("Groceries", CATEGORY_LIMIT),
                        line(UNCOVERED, (41300 - 10600).toLong()), COUNTED))
                assertEquals(View.VISIBLE, row.visibility)
            }
        }
    }

    @Test
    fun aPanelShowingASecondBudgetListsOnlyItsOwnCategoryBudgets() {
        insertCategoryBudget(1104, 30000, SplitLedger.FUEL)
        insertCategoryBudget(1108, 40000, SplitLedger.PHARMACY, "2026-02-01", "2026-02-28")
        insertExpensesBudget(1101, 999, null)
        insertExpensesBudget(1106, 999, null, "2026-02-01", "2026-02-28")
        val provider = Robolectric.setupContentProvider(SlowDataContentProvider::class.java,
                DataContentProvider.CONTENT_BUDGETS.authority)
        try {
            ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val fragment = addPanel(activity)
                    val row = load(fragment, 1101).findViewById<TextView>(R.id.category_sum_text_view)
                    awaitText(row, text(money(130000), line("Fuel", 30000), line("Groceries", CATEGORY_LIMIT),
                            line(UNCOVERED, (41300 - 10600 - 14500).toLong()), COUNTED))
                    SlowDataContentProvider.hold(categoryBudgetsUri(1106))
                    load(fragment, 1106)
                    assertEquals(text(money(40000), COUNTED), row.text.toString())
                    SlowDataContentProvider.sRelease!!.countDown()
                    awaitText(row, text(money(40000), line("Pharmacy", 40000), COUNTED))
                }
            }
        } finally {
            SlowDataContentProvider.reset()
            provider.shutdown()
        }
    }

    @Test
    fun tappingTheSumUnderItsListStillMakesTheSumTheLimit() {
        insertCategoryBudget(1104, 30000, SplitLedger.FUEL)
        insertExpensesBudget(1101, 999, null)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val row = showSumRow(activity, 1101)
                awaitText(row, text(money(130000), line("Fuel", 30000), line("Groceries", CATEGORY_LIMIT),
                        line(UNCOVERED, (41300 - 10600 - 14500).toLong()), COUNTED))
                assertTrue(row.isClickable)
                row.performClick()
            }
        }
        assertEquals(130000, storedMoneyOf(1101))
    }

    private fun showSumRow(activity: FragmentActivity, budget: Long): TextView {
        return showPanel(activity, budget).findViewById(R.id.category_sum_text_view)
    }

    private fun showPanel(activity: FragmentActivity, budget: Long): View {
        return load(addPanel(activity), budget)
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
        return awaitLoaded(fragment)
    }

    private fun awaitLoaded(fragment: BudgetItemFragment): View {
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

    private fun awaitCountDown(latch: CountDownLatch) {
        var i = 0
        while (i < 200 && latch.count > 0) {
            idle()
            i++
        }
        assertEquals("the category budgets never loaded", 0, latch.count)
    }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
        try {
            Thread.sleep(25)
        } catch (e: InterruptedException) {
            throw AssertionError(e)
        }
    }

    private fun categoryBudgetsUri(budget: Long): Uri {
        return Uri.withAppendedPath(ContentUris.withAppendedId(DataContentProvider.CONTENT_BUDGETS, budget),
                "category_budgets")
    }

    private fun text(vararg lines: String): String {
        return lines.joinToString("\n")
    }

    private fun line(name: String, money: Long): String {
        return name + ": " + money(money)
    }

    private fun insertCategoryBudget(id: Long, money: Long, category: Long) {
        insertCategoryBudget(id, money, category, "2026-01-01", "2026-01-31")
    }

    private fun insertCategoryBudget(id: Long, money: Long, category: Long, startDate: String, endDate: String) {
        SplitLedger.insertCategoryBudget(mContext, id, category)
        SplitLedger.database(mContext).execSQL("UPDATE budgets SET budget_money = ?, budget_start_date = ?, " +
                "budget_end_date = ? WHERE budget_id = ?", arrayOf<Any?>(money, startDate, endDate, id))
    }

    private fun insertPaceWallet() {
        SplitLedger.database(mContext).execSQL("INSERT INTO wallets (wallet_id, wallet_name, wallet_icon, " +
                        "wallet_currency, wallet_count_in_total, uuid, last_edit, deleted) VALUES (?, 'Pace', ?, " +
                        "'EUR', 1, ?, 1, 0)",
                arrayOf<Any?>(PACE, SplitLedger.ICON, "wallet-" + PACE))
    }

    private fun insertPaceTransaction(id: Long, category: Long, direction: Int, money: Long) {
        insertPaceTransaction(id, category, direction, money, "2026-01-05 12:00:00")
    }

    private fun insertPaceTransaction(id: Long, category: Long, direction: Int, money: Long, date: String) {
        SplitLedger.database(mContext).execSQL("INSERT INTO transactions (transaction_id, transaction_money, " +
                        "transaction_date, transaction_description, transaction_category, " +
                        "transaction_direction, transaction_type, transaction_wallet, " +
                        "transaction_confirmed, transaction_count_in_total, uuid, last_edit, " +
                        "deleted) VALUES (?, ?, ?, 'Pace', ?, ?, ?, ?, 1, 1, ?, 1, 0)",
                arrayOf<Any?>(id, money, date, category, direction, Contract.TransactionType.STANDARD, PACE,
                        "transaction-" + id))
    }

    private fun insertPaceBudget(id: Long, type: Contract.BudgetType, category: Long?) {
        insertPaceBudget(id, type, category, "2026-01-01", "2026-01-31")
    }

    private fun insertPaceBudget(id: Long, type: Contract.BudgetType, category: Long?, startDate: String,
                                 endDate: String) {
        SplitLedger.database(mContext).execSQL("INSERT INTO budgets (budget_id, budget_type, budget_category, " +
                        "budget_start_date, budget_end_date, budget_money, budget_currency, uuid, last_edit, " +
                        "deleted) VALUES (?, ?, ?, ?, ?, 50000, 'EUR', ?, 1, 0)",
                arrayOf<Any?>(id, type.value, category, startDate, endDate, "budget-" + id))
        SplitLedger.database(mContext).execSQL("INSERT INTO budget_wallets (_budget, _wallet, uuid, " +
                "last_edit, deleted) VALUES (?, ?, ?, 1, 0)", arrayOf<Any?>(id, PACE, "bw-" + id + "-" + PACE))
        if (category != null) {
            SplitLedger.database(mContext).execSQL("INSERT INTO budget_categories (_budget, _category, uuid, " +
                    "last_edit, deleted) VALUES (?, ?, ?, 1, 0)", arrayOf<Any?>(id, category, "bc-" + id + "-" + category))
        }
    }

    private fun pinToday(year: Int, month: Int, day: Int) {
        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(year, month - 1, day, 12, 0)
        BudgetItemFragment.sToday = calendar.timeInMillis
    }

    private fun money(money: Long): String {
        val currency: CurrencyUnit? = CurrencyManager.getCurrency("EUR")
        return MoneyFormatter.getInstance().getNotTintedString(currency, money)
    }

    private fun insertExpensesBudget(id: Long, money: Long, tag: String?) {
        insertExpensesBudget(id, money, tag, "2026-01-01", "2026-01-31")
    }

    private fun insertExpensesBudget(id: Long, money: Long, tag: String?, startDate: String, endDate: String) {
        SplitLedger.database(mContext).execSQL("INSERT INTO budgets (budget_id, budget_type, " +
                        "budget_start_date, budget_end_date, budget_money, budget_currency, budget_tag, " +
                        "uuid, last_edit, deleted) VALUES (?, ?, ?, ?, ?, 'EUR', ?, ?, 1, 0)",
                arrayOf<Any?>(id, Contract.BudgetType.EXPENSES.value, startDate, endDate, money, tag, "budget-" + id))
        for (wallet in longArrayOf(SplitLedger.CASH, SplitLedger.BANK)) {
            SplitLedger.database(mContext).execSQL("INSERT INTO budget_wallets (_budget, _wallet, uuid, " +
                    "last_edit, deleted) VALUES (?, ?, ?, 1, 0)", arrayOf<Any?>(id, wallet, "bw-" + id + "-" + wallet))
        }
    }

    private fun storedMoneyOf(budget: Long): Long {
        SplitLedger.database(mContext).rawQuery(
                "SELECT budget_money FROM budgets WHERE budget_id = " + budget, null).use { cursor ->
            assertTrue(cursor.moveToFirst())
            return cursor.getLong(0)
        }
    }

    class SlowDataContentProvider : DataContentProvider() {

        companion object {

            var sHeld: Uri? = null
            var sRelease: CountDownLatch? = null
            var sWatched: Uri? = null
            var sRead: CountDownLatch? = null

            fun hold(uri: Uri) {
                sHeld = uri
                sRelease = CountDownLatch(1)
            }

            fun watch(uri: Uri) {
                sWatched = uri
                sRead = CountDownLatch(1)
            }

            fun reset() {
                sRelease?.countDown()
                sHeld = null
                sRelease = null
                sWatched = null
                sRead = null
            }
        }

        override fun query(uri: Uri, projection: Array<String>?, selection: String?, selectionArgs: Array<String>?, sortOrder: String?): Cursor? {
            val release = if (uri == sHeld) sRelease else null
            if (release != null) {
                try {
                    release.await(5, TimeUnit.SECONDS)
                } catch (e: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
            val cursor = super.query(uri, projection, selection, selectionArgs, sortOrder)
            val read = if (uri == sWatched) sRead else null
            if (cursor != null && read != null) {
                return object : CursorWrapper(cursor) {

                    override fun moveToPosition(position: Int): Boolean {
                        read.countDown()
                        return super.moveToPosition(position)
                    }

                }
            }
            return cursor
        }
    }
}
