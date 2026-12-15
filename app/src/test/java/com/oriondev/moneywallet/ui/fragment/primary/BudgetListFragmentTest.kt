package com.oriondev.moneywallet.ui.fragment.primary

import android.content.Context
import android.database.Cursor
import android.os.Looper
import android.view.View
import android.widget.TextView

import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.SplitLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.storage.wrapper.BudgetPeriodCursor
import com.oriondev.moneywallet.ui.activity.BackupListActivity
import com.oriondev.moneywallet.ui.adapter.recycler.BudgetCursorAdapter
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateUtils
import com.oriondev.moneywallet.utils.MoneyFormatter

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.Arrays
import java.util.Calendar
import java.util.LinkedHashMap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class BudgetListFragmentTest {

    companion object {

        private const val CATEGORY_LIMIT = 100000L

        private const val MONTHLY = "FREQ=MONTHLY;BYMONTHDAY=1"

        private const val EXPENSES_BUDGET = 1310L
        private const val OTHER_WALLET = 1311L
        private const val CATEGORY_BUDGET = 1320L
        private const val NOT_STARTED_BUDGET = 1330L
        private const val ONE_OFF_BUDGET = 1340L
        private const val EMPTY_BUDGET = 1350L
        private const val EXPIRED_BUDGET = 1360L
        private const val BAD_RULE_BUDGET = 1370L
        private const val SKIPPING_RULE_BUDGET = 1380L
    }

    private var mTransactionId = 1400L

    private lateinit var mContext: Context
    private var mCurrentWallet: Long = 0
    private var mBudgetSortEndDateEnabled = false
    private var mBudgetPreviousPeriodsEnabled = false

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        SplitLedger.build(mContext)
        SplitLedger.insertCategoryBudget(mContext, 1100, SplitLedger.GROCERIES)
        mCurrentWallet = PreferenceManager.getCurrentWallet()
        mBudgetSortEndDateEnabled = PreferenceManager.isBudgetSortEndDateEnabled()
        mBudgetPreviousPeriodsEnabled = PreferenceManager.isBudgetPreviousPeriodsEnabled()
        PreferenceManager.setCurrentWallet(mContext, PreferenceManager.TOTAL_WALLET_ID)
    }

    @After
    fun tearDown() {
        PreferenceManager.setCurrentWallet(mContext, mCurrentWallet)
        PreferenceManager.setBudgetSortEndDateEnabled(mBudgetSortEndDateEnabled)
        PreferenceManager.setBudgetPreviousPeriodsEnabled(mBudgetPreviousPeriodsEnabled)
    }

    @Test
    fun theCardOfAFollowedBudgetShowsTheSumAsItsLimit() {
        SplitLedger.database(mContext).execSQL("INSERT INTO budgets (budget_id, budget_type, " +
                        "budget_start_date, budget_end_date, budget_money, budget_currency, budget_tag, " +
                        "uuid, last_edit, deleted) VALUES (1101, ?, '2026-01-01', '2026-01-31', 999, 'EUR', ?, " +
                        "'budget-1101', 1, 0)",
                arrayOf<Any>(Contract.BudgetType.EXPENSES.value, Contract.Budget.TAG_FOLLOWS_CATEGORIES))
        for (wallet in longArrayOf(SplitLedger.CASH, SplitLedger.BANK)) {
            SplitLedger.database(mContext).execSQL("INSERT INTO budget_wallets (_budget, _wallet, uuid, " +
                    "last_edit, deleted) VALUES (1101, ?, ?, 1, 0)", arrayOf<Any>(wallet, "bw-1101-" + wallet))
        }
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = BudgetListFragment.newInstance(true)
                activity.supportFragmentManager
                        .beginTransaction()
                        .add(android.R.id.content, fragment)
                        .commitNow()
                val list = (fragment.view as AdvancedRecyclerView).getRecyclerView()!!
                var i = 0
                while (i < 200 && list.adapter!!.itemCount < 2) {
                    idle()
                    i++
                }
                assertEquals(2, list.adapter!!.itemCount)
                val view = fragment.view
                view!!.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY))
                view.layout(0, 0, 1080, 1920)
                var limit: TextView? = null
                for (i in 0 until list.childCount) {
                    val row = list.getChildAt(i)
                    val name = row.findViewById<TextView>(R.id.primary_text_view)
                    if (activity.getString(R.string.hint_expenses) == name.text.toString()) {
                        limit = row.findViewById(R.id.money_text_view)
                    }
                }
                assertNotNull(limit)
                assertEquals(MoneyFormatter.getInstance().getNotTintedString(CurrencyManager.getCurrency("EUR"),
                        CATEGORY_LIMIT), limit!!.text.toString())
            }
        }
    }

    @Test
    fun theRunningTabPutsOverspentExpensesFirstThenEveryBudgetByTheFractionUsed() {
        insertRunningBudgets()
        assertEquals(Arrays.asList(1202L, 1201L, 1203L, 1204L, 1205L, 1206L, 1207L), budgetIds(false, 7))
    }

    @Test
    fun theRunningTabSortedByEndDateKeepsTheEarliestEndDateFirst() {
        PreferenceManager.setBudgetSortEndDateEnabled(true)
        insertRunningBudgets()
        assertEquals(Arrays.asList(1207L, 1201L, 1202L, 1203L, 1206L, 1205L, 1204L), budgetIds(false, 7))
    }

    @Test
    fun anOverspentExpenseCategoryBudgetSortsWithTheOverspentOnes() {
        insertRunningBudgets()
        insertBudget(1208, Contract.BudgetType.CATEGORY, SplitLedger.GROCERIES, "2026-01-01", "2099-07-31",
                100000, 120000)
        assertEquals(Arrays.asList(1202L, 1208L, 1201L, 1203L, 1204L, 1205L, 1206L, 1207L), budgetIds(false, 8))
    }

    @Test
    fun anIncomeCategoryBudgetOverItsLimitSortsWithTheOtherBudgetsByTheFractionUsed() {
        insertRunningBudgets()
        insertBudget(1213, Contract.BudgetType.CATEGORY, SplitLedger.SALARY, "2026-01-01", "2099-07-31",
                100000, 120000)
        assertEquals(Arrays.asList(1202L, 1201L, 1203L, 1213L, 1204L, 1205L, 1206L, 1207L), budgetIds(false, 8))
    }

    @Test
    fun aFollowedBudgetOverTheSumOfItsCategoryBudgetsSortsWithTheOverspentOnes() {
        insertRunningBudgets()
        insertBudget(1217, Contract.BudgetType.CATEGORY, SplitLedger.GROCERIES, "2026-01-01", "2099-07-31",
                50000, 60000)
        SplitLedger.database(mContext).execSQL("INSERT INTO budgets (budget_id, budget_type, " +
                        "budget_start_date, budget_end_date, budget_money, budget_currency, budget_tag, " +
                        "uuid, last_edit, deleted) VALUES (1216, ?, '2026-01-01', '2099-07-31', 100000, 'EUR', ?, " +
                        "'budget-1216', 1, 0)",
                arrayOf<Any>(Contract.BudgetType.EXPENSES.value, Contract.Budget.TAG_FOLLOWS_CATEGORIES))
        SplitLedger.database(mContext).execSQL("INSERT INTO budget_wallets (_budget, _wallet, uuid, " +
                "last_edit, deleted) VALUES (1216, 1217, 'bw-1216-1217', 1, 0)")
        assertEquals(Arrays.asList(1202L, 1216L, 1217L, 1201L, 1203L, 1204L, 1205L, 1206L, 1207L),
                budgetIds(false, 9))
    }

    @Test
    fun aFollowedBudgetStoredWithAZeroLimitSortsByTheFractionOfTheSumOfItsCategoryBudgets() {
        insertRunningBudgets()
        insertBudget(1220, Contract.BudgetType.CATEGORY, SplitLedger.GROCERIES, "2026-01-01", "2099-07-31",
                100000, 60000)
        SplitLedger.database(mContext).execSQL("INSERT INTO budgets (budget_id, budget_type, " +
                        "budget_start_date, budget_end_date, budget_money, budget_currency, budget_tag, " +
                        "uuid, last_edit, deleted) VALUES (1219, ?, '2026-01-01', '2099-07-31', 0, 'EUR', ?, " +
                        "'budget-1219', 1, 0)",
                arrayOf<Any>(Contract.BudgetType.EXPENSES.value, Contract.Budget.TAG_FOLLOWS_CATEGORIES))
        SplitLedger.database(mContext).execSQL("INSERT INTO budget_wallets (_budget, _wallet, uuid, " +
                "last_edit, deleted) VALUES (1219, 1220, 'bw-1219-1220', 1, 0)")
        assertEquals(Arrays.asList(1202L, 1201L, 1203L, 1204L, 1219L, 1220L, 1205L, 1206L, 1207L),
                budgetIds(false, 9))
    }

    @Test
    fun anExpensesBudgetWithAZeroLimitAndSomeExpensesSortsLastWithTheOverspentOnes() {
        insertRunningBudgets()
        insertBudget(1218, Contract.BudgetType.EXPENSES, 0, "2026-01-01", "2099-10-31", 0, 20000)
        assertEquals(Arrays.asList(1202L, 1201L, 1218L, 1203L, 1204L, 1205L, 1206L, 1207L), budgetIds(false, 8))
    }

    @Test
    fun runningBudgetsAtTheSameFractionKeepTheEndDateOrder() {
        insertBudget(1209, Contract.BudgetType.EXPENSES, 0, "2026-01-01", "2099-09-30", 100000, 30000)
        insertBudget(1210, Contract.BudgetType.EXPENSES, 0, "2026-01-01", "2099-08-31", 100000, 30000)
        assertEquals(Arrays.asList(1210L, 1209L), budgetIds(false, 2))
    }

    @Test
    fun runningBudgetsAtTheSameFractionAndEndDateKeepTheIdOrder() {
        insertBudget(1215, Contract.BudgetType.EXPENSES, 0, "2026-01-01", "2099-08-31", 100000, 30000)
        insertBudget(1214, Contract.BudgetType.EXPENSES, 0, "2026-01-01", "2099-08-31", 100000, 30000)
        assertEquals(Arrays.asList(1214L, 1215L), budgetIds(false, 2))
    }

    @Test
    fun runningBudgetsSortedByEndDateAtTheSameEndDateKeepTheIdOrder() {
        insertBudget(1214, Contract.BudgetType.EXPENSES, 0, "2026-01-01", "2099-08-31", 100000, 30000)
        insertBudget(1215, Contract.BudgetType.EXPENSES, 0, "2026-01-01", "2099-08-31", 100000, 90000)
        assertEquals(Arrays.asList(1215L, 1214L), budgetIds(false, 2))
        PreferenceManager.setBudgetSortEndDateEnabled(true)
        assertEquals(Arrays.asList(1214L, 1215L), budgetIds(false, 2))
    }

    @Test
    fun theExpiredTabKeepsTheLatestEndDateFirst() {
        insertRunningBudgets()
        insertBudget(1211, Contract.BudgetType.EXPENSES, 0, "2026-01-01", "2026-02-28", 100000, 150000)
        insertBudget(1212, Contract.BudgetType.EXPENSES, 0, "2026-01-01", "2026-03-31", 100000, 10000)
        assertEquals(Arrays.asList(1212L, 1211L, 1100L), budgetIds(true, 3))
    }

    @Test
    fun theExpiredTabSortedByEndDateKeepsTheLatestEndDateFirst() {
        PreferenceManager.setBudgetSortEndDateEnabled(true)
        insertRunningBudgets()
        insertBudget(1211, Contract.BudgetType.EXPENSES, 0, "2026-01-01", "2026-02-28", 100000, 150000)
        insertBudget(1212, Contract.BudgetType.EXPENSES, 0, "2026-01-01", "2026-03-31", 100000, 10000)
        assertEquals(Arrays.asList(1212L, 1211L, 1100L), budgetIds(true, 3))
    }

    @Test
    fun aRepeatingExpensesBudgetGetsItsThreePreviousPeriodsFromAllItsOwnWallets() {
        insertPeriodBudgets()
        PreferenceManager.setCurrentWallet(mContext, EXPENSES_BUDGET)
        assertEquals(Arrays.asList(month(-3) + "=1100", month(-2) + "=2200", month(-1) + "=3300"),
                periods(false, 1).get(EXPENSES_BUDGET))
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val list = list(activity, false, 1)
                val view = list.parent as View
                view.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY))
                view.layout(0, 0, 1080, 1920)
                val row = list.getChildAt(0)
                assertEquals(View.VISIBLE, row.findViewById<View>(R.id.period_layout).visibility)
                val date = android.text.format.DateUtils.formatDateTime(activity,
                        DateUtils.getDateFromSQLDateString(month(-3)).time,
                        android.text.format.DateUtils.FORMAT_SHOW_DATE or android.text.format.DateUtils.FORMAT_ABBREV_MONTH
                                or android.text.format.DateUtils.FORMAT_NO_YEAR)
                assertEquals(activity.getString(R.string.description_budget_period_spent, date,
                        MoneyFormatter.getInstance().getNotTintedString(CurrencyManager.getCurrency("EUR"), 1100)),
                        row.findViewById<View>(R.id.period_column_layout_1).contentDescription.toString())
            }
        }
    }

    @Test
    fun aRepeatingCategoryBudgetCountsOnlyItsOwnCategories() {
        insertPeriodBudgets()
        assertEquals(Arrays.asList(month(-3) + "=500", month(-2) + "=600", month(-1) + "=700"),
                periods(false, 5).get(CATEGORY_BUDGET))
    }

    @Test
    fun aBudgetThatStartsAfterTodayGetsThePeriodsBeforeTheOneTodayIsIn() {
        insertPeriodBudgets()
        assertEquals(Arrays.asList(month(-3) + "=10", month(-2) + "=20", month(-1) + "=30"),
                periods(false, 5).get(NOT_STARTED_BUDGET))
    }

    @Test
    fun aOneOffBudgetGetsNoPeriods() {
        insertPeriodBudgets()
        val periods = periods(false, 5)
        assertTrue(periods.containsKey(ONE_OFF_BUDGET))
        assertNull(periods.get(ONE_OFF_BUDGET))
    }

    @Test
    fun aRepeatingBudgetWithNothingInItsPreviousPeriodsGetsNoPeriods() {
        insertPeriodBudgets()
        val periods = periods(false, 5)
        assertTrue(periods.containsKey(EMPTY_BUDGET))
        assertNull(periods.get(EMPTY_BUDGET))
    }

    @Test
    fun aRepeatingBudgetWhoseRuleNeverMatchesGetsNoPeriodsAndTheOthersKeepTheirs() {
        insertPeriodBudgets()
        insertPeriodBudget(BAD_RULE_BUDGET, Contract.BudgetType.EXPENSES, 0, month(0), monthEnd(0),
                "FREQ=MONTHLY;BYMONTHDAY=31;BYMONTH=2", month(-6), BAD_RULE_BUDGET)
        for (i in 0..3) {
            insertTransaction(BAD_RULE_BUDGET, SplitLedger.GROCERIES, 500, month(-i))
        }
        val periods = periods(false, 6)
        assertTrue(periods.containsKey(BAD_RULE_BUDGET))
        assertNull(periods.get(BAD_RULE_BUDGET))
        assertEquals(Arrays.asList(month(-3) + "=1100", month(-2) + "=2200", month(-1) + "=3300"),
                periods.get(EXPENSES_BUDGET))
    }

    @Test
    fun aRepeatingBudgetWhoseRuleGivesFewerThanThreePeriodsGetsNoPeriods() {
        insertPeriodBudget(SKIPPING_RULE_BUDGET, Contract.BudgetType.EXPENSES, 0, "2026-08-31", "2099-12-31",
                "FREQ=MONTHLY;BYMONTHDAY=31", "2026-07-31", SKIPPING_RULE_BUDGET)
        insertTransaction(SKIPPING_RULE_BUDGET, SplitLedger.GROCERIES, 500, "2026-06-15")
        insertTransaction(SKIPPING_RULE_BUDGET, SplitLedger.GROCERIES, 500, "2026-08-15")
        val periods = periods(false, 1)
        assertTrue(periods.containsKey(SKIPPING_RULE_BUDGET))
        assertNull(periods.get(SKIPPING_RULE_BUDGET))
    }

    @Test
    fun theExpiredTabGetsNoPeriodsEvenForARepeatingBudget() {
        insertPeriodBudgets()
        val periods = periods(true, 2)
        assertEquals(Arrays.asList(EXPIRED_BUDGET, 1100L), ArrayList(periods.keys))
        assertNull(periods.get(EXPIRED_BUDGET))
        assertNull(periods.get(1100L))
    }

    @Test
    fun theRunningTabWithoutPreviousPeriodsGetsNoPeriods() {
        PreferenceManager.setBudgetPreviousPeriodsEnabled(false)
        insertPeriodBudgets()
        for (budgetPeriods in periods(false, 5).values) {
            assertNull(budgetPeriods)
        }
    }

    @Test
    fun theRunningTabWithoutPreviousPeriodsSortedByEndDateKeepsTheEarliestEndDateFirst() {
        PreferenceManager.setBudgetPreviousPeriodsEnabled(false)
        PreferenceManager.setBudgetSortEndDateEnabled(true)
        insertPeriodBudgets()
        val periods = periods(false, 5)
        assertEquals(Arrays.asList(EXPENSES_BUDGET, CATEGORY_BUDGET, ONE_OFF_BUDGET, EMPTY_BUDGET, NOT_STARTED_BUDGET),
                ArrayList(periods.keys))
        for (budgetPeriods in periods.values) {
            assertNull(budgetPeriods)
        }
    }

    @Test
    fun theIdsTheListPassesCountWhatTheCardCounts() {
        insertPeriodBudgets()
        val checked: MutableList<Long> = ArrayList()
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val cursor = (list(activity, false, 5).adapter as BudgetCursorAdapter).getCursor()
                var i = 0
                while (cursor!!.moveToPosition(i)) {
                    val selectionArgs = arrayOf(
                            cursor.getString(cursor.getColumnIndex(Contract.Budget.TYPE)),
                            cursor.getString(cursor.getColumnIndex(Contract.Budget.CATEGORY_IDS)),
                            cursor.getString(cursor.getColumnIndex(Contract.Budget.WALLET_IDS)),
                            cursor.getString(cursor.getColumnIndex(Contract.Budget.START_DATE)),
                            cursor.getString(cursor.getColumnIndex(Contract.Budget.END_DATE))
                    )
                    activity.contentResolver.query(
                            DataContentProvider.CONTENT_BUDGET_PERIOD_PROGRESS, null, null, selectionArgs, null).use { progress ->
                        assertNotNull(progress)
                        assertTrue(progress!!.moveToFirst())
                        assertEquals(Math.abs(cursor.getLong(cursor.getColumnIndex(Contract.Budget.PROGRESS))),
                                progress.getLong(progress.getColumnIndex(Contract.Budget.PROGRESS)))
                    }
                    checked.add(cursor.getLong(cursor.getColumnIndex(Contract.Budget.ID)))
                    i++
                }
                cursor.moveToPosition(-1)
            }
        }
        assertEquals(5, checked.size)
        assertTrue(checked.containsAll(Arrays.asList(EXPENSES_BUDGET, CATEGORY_BUDGET, NOT_STARTED_BUDGET,
                ONE_OFF_BUDGET, EMPTY_BUDGET)))
    }

    @Test
    fun theRunningTabKeepsItsOrderWhenEveryBudgetRepeats() {
        insertRunningBudgets()
        SplitLedger.database(mContext).execSQL("UPDATE budgets SET budget_rule = ?, budget_rule_start = " +
                "'2026-01-01' WHERE budget_id BETWEEN 1201 AND 1207", arrayOf<Any>(MONTHLY))
        val periods = periods(false, 7)
        assertEquals(Arrays.asList(1202L, 1201L, 1203L, 1204L, 1205L, 1206L, 1207L),
                ArrayList(periods.keys))
        assertEquals(Arrays.asList(1202L, 1201L, 1203L, 1204L, 1205L, 1206L, 1207L), budgetIds(false, 7))
    }

    private fun insertPeriodBudgets() {
        insertPeriodBudget(EXPENSES_BUDGET, Contract.BudgetType.EXPENSES, 0, month(0), monthEnd(0), MONTHLY,
                month(-6), EXPENSES_BUDGET, OTHER_WALLET)
        for (i in 1..3) {
            insertTransaction(EXPENSES_BUDGET, SplitLedger.GROCERIES, (1000 * (4 - i)).toLong(), month(-i))
            insertTransaction(OTHER_WALLET, SplitLedger.GROCERIES, (100 * (4 - i)).toLong(), month(-i))
        }
        insertTransaction(EXPENSES_BUDGET, SplitLedger.GROCERIES, 50, month(0))
        insertPeriodBudget(CATEGORY_BUDGET, Contract.BudgetType.CATEGORY, SplitLedger.GROCERIES, month(0),
                monthEnd(0), MONTHLY, month(-6), CATEGORY_BUDGET)
        for (i in 1..3) {
            insertTransaction(CATEGORY_BUDGET, SplitLedger.GROCERIES, (400 + 100 * (4 - i)).toLong(), month(-i))
            insertTransaction(CATEGORY_BUDGET, SplitLedger.HOUSEHOLD, 7000, month(-i))
        }
        insertTransaction(CATEGORY_BUDGET, SplitLedger.GROCERIES, 60, month(0))
        insertTransaction(CATEGORY_BUDGET, SplitLedger.HOUSEHOLD, 70, month(0))
        insertPeriodBudget(NOT_STARTED_BUDGET, Contract.BudgetType.EXPENSES, 0, month(1), monthEnd(1), MONTHLY,
                month(-6), NOT_STARTED_BUDGET)
        for (i in 0..3) {
            insertTransaction(NOT_STARTED_BUDGET, SplitLedger.GROCERIES, (10 * (4 - i)).toLong(), month(-i))
        }
        insertPeriodBudget(ONE_OFF_BUDGET, Contract.BudgetType.EXPENSES, 0, month(0), monthEnd(0), null, null,
                ONE_OFF_BUDGET)
        for (i in 0..3) {
            insertTransaction(ONE_OFF_BUDGET, SplitLedger.GROCERIES, 500, month(-i))
        }
        insertPeriodBudget(EMPTY_BUDGET, Contract.BudgetType.EXPENSES, 0, month(0), monthEnd(0), MONTHLY,
                month(-6), EMPTY_BUDGET)
        insertTransaction(EMPTY_BUDGET, SplitLedger.GROCERIES, 900, month(0))
        insertTransaction(EMPTY_BUDGET, SplitLedger.GROCERIES, 800, month(-4))
        insertPeriodBudget(EXPIRED_BUDGET, Contract.BudgetType.EXPENSES, 0, month(-2), monthEnd(-2), MONTHLY,
                month(-8), EXPIRED_BUDGET)
        for (i in 3..5) {
            insertTransaction(EXPIRED_BUDGET, SplitLedger.GROCERIES, 600, month(-i))
        }
    }

    private fun insertPeriodBudget(id: Long, type: Contract.BudgetType, category: Long, startDate: String,
                                   endDate: String, rule: String?, ruleStart: String?, vararg wallets: Long) {
        for (wallet in wallets) {
            SplitLedger.database(mContext).execSQL("INSERT INTO wallets (wallet_id, wallet_name, wallet_icon, " +
                            "wallet_currency, wallet_count_in_total, uuid, last_edit, deleted) VALUES (?, ?, ?, " +
                            "'EUR', 1, ?, 1, 0)",
                    arrayOf<Any>(wallet, "Wallet " + wallet, SplitLedger.ICON, "wallet-" + wallet))
        }
        SplitLedger.database(mContext).execSQL("INSERT INTO budgets (budget_id, budget_type, budget_category, " +
                        "budget_start_date, budget_end_date, budget_money, budget_currency, budget_rule, " +
                        "budget_rule_start, uuid, last_edit, deleted) VALUES (?, ?, ?, ?, ?, 2000, 'EUR', ?, ?, ?, 1, 0)",
                arrayOf<Any?>(id, type.value, if (category != 0L) category else null, startDate, endDate, rule,
                        ruleStart, "budget-" + id))
        for (wallet in wallets) {
            SplitLedger.database(mContext).execSQL("INSERT INTO budget_wallets (_budget, _wallet, uuid, " +
                    "last_edit, deleted) VALUES (?, ?, ?, 1, 0)", arrayOf<Any>(id, wallet, "bw-" + id + "-" + wallet))
        }
        if (category != 0L) {
            SplitLedger.database(mContext).execSQL("INSERT INTO budget_categories (_budget, _category, uuid, " +
                            "last_edit, deleted) VALUES (?, ?, ?, 1, 0)",
                    arrayOf<Any>(id, category, "bc-" + id + "-" + category))
        }
    }

    private fun insertTransaction(wallet: Long, category: Long, money: Long, date: String) {
        val id = mTransactionId++
        SplitLedger.database(mContext).execSQL("INSERT INTO transactions (transaction_id, " +
                        "transaction_money, transaction_date, transaction_description, " +
                        "transaction_category, transaction_direction, transaction_type, transaction_wallet, " +
                        "transaction_confirmed, transaction_count_in_total, uuid, last_edit, deleted) VALUES " +
                        "(?, ?, ?, ?, ?, ?, ?, ?, 1, 1, ?, 1, 0)",
                arrayOf<Any>(id, money, date + " 00:00:00", "transaction-" + id, category,
                        Contract.Direction.EXPENSE, Contract.TransactionType.STANDARD, wallet, "transaction-" + id))
    }

    private fun month(offset: Int): String {
        val calendar = Calendar.getInstance()
        DateUtils.setTime(calendar, 0, 0, 0, 0)
        calendar.set(Calendar.DAY_OF_MONTH, 1)
        calendar.add(Calendar.MONTH, offset)
        return DateUtils.getSQLDateString(calendar.time)
    }

    private fun monthEnd(offset: Int): String {
        return DateUtils.getSQLDateString(DateUtils.addDays(DateUtils.getCalendar(
                DateUtils.getDateFromSQLDateString(month(offset + 1))), -1))
    }

    private fun periods(expired: Boolean, count: Int): Map<Long, List<String>?> {
        val periods: MutableMap<Long, List<String>?> = LinkedHashMap()
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val cursor = (list(activity, expired, count).adapter as BudgetCursorAdapter).getCursor()
                assertTrue(expired
                        || (cursor is BudgetPeriodCursor) == PreferenceManager.isBudgetPreviousPeriodsEnabled())
                var i = 0
                while (cursor!!.moveToPosition(i)) {
                    var budgetPeriods: MutableList<String>? = null
                    if (cursor is BudgetPeriodCursor) {
                        val startDates = cursor.periodStartDates
                        val progress = cursor.periodProgress
                        assertEquals(startDates == null, progress == null)
                        if (startDates != null) {
                            budgetPeriods = ArrayList()
                            for (j in 0 until startDates.size) {
                                budgetPeriods.add(DateUtils.getSQLDateString(startDates[j]) + "=" + progress[j])
                            }
                        }
                    }
                    periods.put(cursor.getLong(cursor.getColumnIndex(Contract.Budget.ID)), budgetPeriods)
                    i++
                }
                cursor.moveToPosition(-1)
            }
        }
        assertFalse(periods.isEmpty())
        return periods
    }

    private fun list(activity: BackupListActivity, expired: Boolean, count: Int): RecyclerView {
        val fragment = BudgetListFragment.newInstance(expired)
        activity.supportFragmentManager
                .beginTransaction()
                .add(android.R.id.content, fragment)
                .commitNow()
        val list = (fragment.view as AdvancedRecyclerView).getRecyclerView()!!
        var i = 0
        while (i < 200 && list.adapter!!.itemCount < count) {
            idle()
            i++
        }
        assertEquals(count, list.adapter!!.itemCount)
        return list
    }

    private fun insertRunningBudgets() {
        insertBudget(1201, Contract.BudgetType.EXPENSES, 0, "2026-01-01", "2099-01-31", 100000, 110000)
        insertBudget(1202, Contract.BudgetType.EXPENSES, 0, "2026-01-01", "2099-02-28", 100000, 150000)
        insertBudget(1203, Contract.BudgetType.INCOMES, 0, "2026-01-01", "2099-03-31", 100000, 200000)
        insertBudget(1204, Contract.BudgetType.EXPENSES, 0, "2026-01-01", "2099-06-30", 100000, 70000)
        insertBudget(1205, Contract.BudgetType.EXPENSES, 0, "2026-01-01", "2099-05-31", 100000, 50000)
        insertBudget(1206, Contract.BudgetType.EXPENSES, 0, "2026-01-01", "2099-04-30", 100000, 0)
        insertBudget(1207, Contract.BudgetType.EXPENSES, 0, "2026-01-01", "2098-12-31", 0, 0)
    }

    private fun insertBudget(id: Long, type: Contract.BudgetType, category: Long, startDate: String, endDate: String,
                             limit: Long, progress: Long) {
        SplitLedger.database(mContext).execSQL("INSERT INTO wallets (wallet_id, wallet_name, wallet_icon, " +
                        "wallet_currency, wallet_count_in_total, uuid, last_edit, deleted) VALUES (?, ?, ?, " +
                        "'EUR', 1, ?, 1, 0)",
                arrayOf<Any>(id, "Wallet " + id, SplitLedger.ICON, "wallet-" + id))
        SplitLedger.database(mContext).execSQL("INSERT INTO budgets (budget_id, budget_type, budget_category, " +
                        "budget_start_date, budget_end_date, budget_money, budget_currency, uuid, last_edit, " +
                        "deleted) VALUES (?, ?, ?, ?, ?, ?, 'EUR', ?, 1, 0)",
                arrayOf<Any?>(id, type.value, if (category != 0L) category else null, startDate, endDate, limit,
                        "budget-" + id))
        SplitLedger.database(mContext).execSQL("INSERT INTO budget_wallets (_budget, _wallet, uuid, " +
                "last_edit, deleted) VALUES (?, ?, ?, 1, 0)", arrayOf<Any>(id, id, "bw-" + id + "-" + id))
        if (category != 0L) {
            SplitLedger.database(mContext).execSQL("INSERT INTO budget_categories (_budget, _category, uuid, " +
                            "last_edit, deleted) VALUES (?, ?, ?, 1, 0)",
                    arrayOf<Any>(id, category, "bc-" + id + "-" + category))
        }
        if (progress > 0) {
            var transactionCategory = category
            if (type != Contract.BudgetType.CATEGORY) {
                transactionCategory = if (type == Contract.BudgetType.INCOMES) SplitLedger.SALARY else SplitLedger.GROCERIES
            }
            val incomes: Boolean
            SplitLedger.database(mContext).rawQuery("SELECT category_type FROM categories " +
                    "WHERE category_id = ?", arrayOf(transactionCategory.toString())).use { cursor ->
                assertTrue(cursor.moveToFirst())
                incomes = cursor.getInt(0) == Contract.CategoryType.INCOME.value
            }
            SplitLedger.database(mContext).execSQL("INSERT INTO transactions (transaction_id, " +
                            "transaction_money, transaction_date, transaction_description, " +
                            "transaction_category, transaction_direction, transaction_type, transaction_wallet, " +
                            "transaction_confirmed, transaction_count_in_total, uuid, last_edit, deleted) VALUES " +
                            "(?, ?, ?, ?, ?, ?, ?, ?, 1, 1, ?, 1, 0)",
                    arrayOf<Any>(id, progress, SplitLedger.DATE, "budget-" + id,
                            transactionCategory,
                            if (incomes) Contract.Direction.INCOME else Contract.Direction.EXPENSE,
                            Contract.TransactionType.STANDARD, id, "transaction-" + id))
        }
    }

    private fun budgetIds(expired: Boolean, count: Int): List<Long> {
        val ids: MutableList<Long> = ArrayList()
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = BudgetListFragment.newInstance(expired)
                activity.supportFragmentManager
                        .beginTransaction()
                        .add(android.R.id.content, fragment)
                        .commitNow()
                val list = (fragment.view as AdvancedRecyclerView).getRecyclerView()!!
                var i = 0
                while (i < 200 && list.adapter!!.itemCount < count) {
                    idle()
                    i++
                }
                for (i in 0 until list.adapter!!.itemCount) {
                    ids.add(list.adapter!!.getItemId(i))
                }
            }
        }
        return ids
    }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
        try {
            Thread.sleep(25)
        } catch (e: InterruptedException) {
            throw AssertionError(e)
        }
    }
}
