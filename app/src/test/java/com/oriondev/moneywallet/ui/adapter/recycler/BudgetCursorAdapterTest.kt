package com.oriondev.moneywallet.ui.adapter.recycler

import android.app.Activity
import android.database.MatrixCursor
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Looper
import android.os.SystemClock
import android.text.Layout
import android.util.StateSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.TextView

import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.storage.wrapper.BudgetPeriodCursor
import com.oriondev.moneywallet.ui.activity.BackupListActivity
import com.oriondev.moneywallet.ui.view.MaterialProgressBar
import com.oriondev.moneywallet.ui.view.theme.ITheme
import com.oriondev.moneywallet.ui.view.theme.ThemeEngine
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateUtils
import com.oriondev.moneywallet.utils.MoneyFormatter

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

import java.util.ArrayList
import java.util.Calendar
import java.util.Collections
import java.util.Date
import java.util.TimeZone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BudgetCursorAdapterTest {

    companion object {

        private val BAD_STARTS = arrayOf("", "null")

        private const val AMBER = 0xFFFFA000.toInt()

        private const val YELLOW = 0xFFFFEB3B.toInt()

        private const val INDIGO = 0xFF3F51B5.toInt()

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"

        private val COLUMNS = arrayOf(
                Contract.Budget.ID,
                Contract.Budget.TYPE,
                Contract.Budget.SHOWN_MONEY,
                Contract.Budget.START_DATE,
                Contract.Budget.END_DATE,
                Contract.Budget.CATEGORY_ICON,
                Contract.Budget.CATEGORY_NAME,
                Contract.Budget.CATEGORY_TYPE,
                Contract.Budget.CURRENCY,
                Contract.Budget.PROGRESS
        )

        private val FOLLOWED_COLUMNS = arrayOf(
                Contract.Budget.ID,
                Contract.Budget.TYPE,
                Contract.Budget.SHOWN_MONEY,
                Contract.Budget.START_DATE,
                Contract.Budget.END_DATE,
                Contract.Budget.CATEGORY_ICON,
                Contract.Budget.CATEGORY_NAME,
                Contract.Budget.CATEGORY_TYPE,
                Contract.Budget.CURRENCY,
                Contract.Budget.PROGRESS,
                Contract.Budget.MONEY
        )

        private val PERIOD_COLUMN_IDS = intArrayOf(
                R.id.period_column_layout_1, R.id.period_column_layout_2, R.id.period_column_layout_3
        )

        private val PERIOD_BAR_IDS = intArrayOf(
                R.id.period_bar_view_1, R.id.period_bar_view_2, R.id.period_bar_view_3
        )

        private val PERIOD_DATE_IDS = intArrayOf(
                R.id.period_date_text_view_1, R.id.period_date_text_view_2, R.id.period_date_text_view_3
        )
    }

    private lateinit var mScenario: ActivityScenario<BackupListActivity>
    private lateinit var mActivity: Activity
    private lateinit var mTimeZone: TimeZone

    @Before
    fun setUp() {
        mTimeZone = TimeZone.getDefault()
        mScenario = ActivityScenario.launch(BackupListActivity::class.java)
        mScenario.onActivity { activity -> mActivity = activity }
        pinToday(2019, 11, 12)
    }

    @After
    fun tearDown() {
        BudgetCursorAdapter.sToday = null
        TimeZone.setDefault(mTimeZone)
        mScenario.close()
    }

    @Test
    fun aBudgetExactlyOnTargetHasNothingAvailableAndTheDefaultBar() {
        val row = bindOne(row(Contract.BudgetType.INCOMES, null, 100000, 100000,
                "2019-11-01", "2019-11-30"))
        assertEquals(mActivity.getString(R.string.adapter_available_money), availableHeader(row))
        assertEquals(money(0), availableBody(row))
        assertEquals(defaultBarColor(), barColor(row))
    }

    @Test
    fun anExpensesBudgetOverItsTargetSaysByHowMuchInTheExpenseColor() {
        val row = bindOne(expenses(100000, 100500))
        assertEquals(mActivity.getString(R.string.adapter_over_money), availableHeader(row))
        assertEquals(money(500), availableBody(row))
        assertEquals(expenseColor(), barColor(row))
        assertNotEquals(defaultBarColor(), expenseColor())
    }

    @Test
    fun anExpenseCategoryBudgetOverItsTargetSaysByHowMuch() {
        val row = bindOne(category(Contract.CategoryType.EXPENSE, 100000, -100500))
        assertEquals(mActivity.getString(R.string.adapter_over_money), availableHeader(row))
        assertEquals(money(500), availableBody(row))
        assertEquals(expenseColor(), barColor(row))
    }

    @Test
    fun anIncomesBudgetPastItsTargetReadsAsBefore() {
        val row = bindOne(row(Contract.BudgetType.INCOMES, null, 100000, 100500,
                "2019-11-01", "2019-11-30"))
        assertEquals(mActivity.getString(R.string.adapter_available_money), availableHeader(row))
        assertEquals(money(0), availableBody(row))
        assertEquals(defaultBarColor(), barColor(row))
    }

    @Test
    fun anIncomeCategoryBudgetPastItsTargetReadsAsBefore() {
        val row = bindOne(category(Contract.CategoryType.INCOME, 100000, 100500))
        assertEquals(mActivity.getString(R.string.adapter_available_money), availableHeader(row))
        assertEquals(money(0), availableBody(row))
        assertEquals(defaultBarColor(), barColor(row))
    }

    @Test
    fun aRowBoundOverAndThenUnderGoesBackToAvailableAndTheDefaultBar() {
        val cursor = MatrixCursor(COLUMNS)
        cursor.addRow(expenses(100000, 100500))
        cursor.addRow(expenses(100000, 40000))
        val adapter = adapter(cursor)
        val holder = adapter.onCreateViewHolder(FrameLayout(mActivity), 0)
        adapter.onBindViewHolder(holder, 0)
        val row = measure(holder.itemView)
        assertEquals(mActivity.getString(R.string.adapter_over_money), availableHeader(row))
        assertEquals(expenseColor(), barColor(row))
        adapter.onBindViewHolder(holder, 1)
        measure(row)
        assertEquals(mActivity.getString(R.string.adapter_available_money), availableHeader(row))
        assertEquals(money(60000), availableBody(row))
        assertEquals(defaultBarColor(), barColor(row))
    }

    @Test
    fun anExpensesBudgetAtEightyPercentOfItsLimitDrawsAnAmberBar() {
        val row = bindOne(expenses(100000, 80000))
        assertEquals(mActivity.getString(R.string.adapter_available_money), availableHeader(row))
        assertEquals(money(20000), availableBody(row))
        assertEquals(AMBER, barColor(row))
        assertNotEquals(defaultBarColor(), AMBER)
        assertNotEquals(expenseColor(), AMBER)
    }

    @Test
    fun anExpensesBudgetOneUnitUnderEightyPercentKeepsTheDefaultBar() {
        val row = bindOne(expenses(100000, 79999))
        assertEquals(defaultBarColor(), barColor(row))
    }

    @Test
    fun anExpensesBudgetExactlyOnItsLimitDrawsAnAmberBarWithNothingAvailable() {
        val row = bindOne(expenses(100000, 100000))
        assertEquals(mActivity.getString(R.string.adapter_available_money), availableHeader(row))
        assertEquals(money(0), availableBody(row))
        assertEquals(AMBER, barColor(row))
    }

    @Test
    fun anExpensesBudgetOneUnitOverItsLimitIsOverInTheExpenseColor() {
        val row = bindOne(expenses(100000, 100001))
        assertEquals(mActivity.getString(R.string.adapter_over_money), availableHeader(row))
        assertEquals(money(1), availableBody(row))
        assertEquals(expenseColor(), barColor(row))
    }

    @Test
    fun anExpenseCategoryBudgetAtNinetyPercentDrawsAnAmberBar() {
        val row = bindOne(category(Contract.CategoryType.EXPENSE, 100000, -90000))
        assertEquals(mActivity.getString(R.string.adapter_available_money), availableHeader(row))
        assertEquals(AMBER, barColor(row))
    }

    @Test
    fun anIncomesBudgetAtNinetyPercentKeepsTheDefaultBar() {
        val row = bindOne(row(Contract.BudgetType.INCOMES, null, 100000, 90000,
                "2019-11-01", "2019-11-30"))
        assertEquals(defaultBarColor(), barColor(row))
    }

    @Test
    fun anIncomeCategoryBudgetAtNinetyPercentKeepsTheDefaultBar() {
        val row = bindOne(category(Contract.CategoryType.INCOME, 100000, 90000))
        assertEquals(defaultBarColor(), barColor(row))
    }

    @Test
    fun anExpensesBudgetWithAZeroLimitAndNothingUsedKeepsTheDefaultBar() {
        val row = bindOne(expenses(0, 0))
        assertEquals(mActivity.getString(R.string.adapter_available_money), availableHeader(row))
        assertEquals(defaultBarColor(), reachedBarColor(row))
    }

    @Test
    fun aRowBoundAmberAndThenAtTenPercentGoesBackToTheDefaultBar() {
        val cursor = MatrixCursor(COLUMNS)
        cursor.addRow(expenses(100000, 90000))
        cursor.addRow(expenses(100000, 10000))
        val adapter = adapter(cursor)
        val holder = adapter.onCreateViewHolder(FrameLayout(mActivity), 0)
        adapter.onBindViewHolder(holder, 0)
        val row = measure(holder.itemView)
        assertEquals(AMBER, barColor(row))
        adapter.onBindViewHolder(holder, 1)
        measure(row)
        assertEquals(defaultBarColor(), barColor(row))
    }

    @Test
    fun leftPerDayDividesWhatIsLeftOverTheDaysLeftCountingToday() {
        val row = bindOne(expenses(100000, 40000))
        assertEquals(View.VISIBLE, leftPerDayHeader(row).visibility)
        assertEquals(mActivity.getString(R.string.adapter_left_per_day_money), leftPerDayHeader(row).text.toString())
        assertEquals(View.VISIBLE, leftPerDayBody(row).visibility)
        assertEquals(money((60000 / 19).toLong()), leftPerDayBody(row).text.toString())
    }

    @Test
    fun onTheLastDayEverythingLeftIsForToday() {
        pinToday(2019, 11, 30)
        val row = bindOne(expenses(100000, 40000))
        assertEquals(View.VISIBLE, leftPerDayBody(row).visibility)
        assertEquals(money(60000), leftPerDayBody(row).text.toString())
    }

    @Test
    fun aBudgetThatHasNotStartedDividesOverItsWholePeriod() {
        val row = bindOne(row(Contract.BudgetType.EXPENSES, null, 100000, 39000,
                "2019-12-01", "2019-12-31"))
        assertEquals(View.VISIBLE, leftPerDayBody(row).visibility)
        assertEquals(money((61000 / 31).toLong()), leftPerDayBody(row).text.toString())
    }

    @Test
    fun leftPerDayCountsWholeDaysAcrossAClockChange() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
        pinToday(2026, 3, 1)
        val row = bindOne(row(Contract.BudgetType.EXPENSES, null, 4000, 900,
                "2026-03-01", "2026-03-31"))
        assertEquals(View.VISIBLE, leftPerDayBody(row).visibility)
        assertEquals(money((3100 / 31).toLong()), leftPerDayBody(row).text.toString())
    }

    @Test
    fun leftPerDayIsHiddenOnABudgetOverItsTarget() {
        val row = bindOne(expenses(100000, 100500))
        assertEquals(View.GONE, leftPerDayHeader(row).visibility)
        assertEquals(View.GONE, leftPerDayBody(row).visibility)
    }

    @Test
    fun leftPerDayIsHiddenWhenItWouldReadZero() {
        val cursor = MatrixCursor(COLUMNS)
        cursor.addRow(expenses(100000, 100000))
        cursor.addRow(expenses(100000, 99982))
        val adapter = adapter(cursor)
        for (position in 0 until 2) {
            val holder = adapter.onCreateViewHolder(FrameLayout(mActivity), 0)
            adapter.onBindViewHolder(holder, position)
            assertEquals(View.GONE, leftPerDayHeader(holder.itemView).visibility)
            assertEquals(View.GONE, leftPerDayBody(holder.itemView).visibility)
        }
    }

    @Test
    fun leftPerDayIsHiddenWhenTheStartIsAfterTheEnd() {
        val cursor = MatrixCursor(COLUMNS)
        cursor.addRow(row(Contract.BudgetType.EXPENSES, null, 100000, 40000, "2019-11-21", "2019-11-20"))
        cursor.addRow(row(Contract.BudgetType.EXPENSES, null, 100000, 40000, "2019-11-22", "2019-11-20"))
        val adapter = adapter(cursor)
        for (position in 0 until 2) {
            val holder = adapter.onCreateViewHolder(FrameLayout(mActivity), 0)
            adapter.onBindViewHolder(holder, position)
            assertEquals(View.GONE, leftPerDayHeader(holder.itemView).visibility)
            assertEquals(View.GONE, leftPerDayBody(holder.itemView).visibility)
        }
    }

    @Test
    fun aStartDateThatDoesNotParseShowsTheCardWithoutLeftPerDay() {
        for (start in BAD_STARTS) {
            val row = bindOne(row(Contract.BudgetType.EXPENSES, null, 100000, 40000, start, "2019-11-30"))
            assertCard(row, R.string.adapter_available_money, 60000)
        }
    }

    @Test
    fun aStartDateThatDoesNotParseLeavesOverExpiredAndIncomeCardsAsTheyWere() {
        for (start in BAD_STARTS) {
            assertCard(bindOne(row(Contract.BudgetType.EXPENSES, null, 100000, 100500, start, "2019-11-30")),
                    R.string.adapter_over_money, 500)
            assertCard(bindOne(row(Contract.BudgetType.EXPENSES, null, 100000, 40000, start, "2019-11-11")),
                    R.string.adapter_available_money, 60000)
            assertCard(bindOne(row(Contract.BudgetType.INCOMES, null, 100000, 40000, start, "2019-11-30")),
                    R.string.adapter_available_money, 60000)
            assertCard(bindOne(row(Contract.BudgetType.CATEGORY, Contract.CategoryType.INCOME, 100000, 40000,
                    start, "2019-11-30")), R.string.adapter_available_money, 60000)
        }
    }

    @Test
    fun periodBarsAreScaledToTheBiggestPeriodWithTheLimitLineAtItsShare() {
        val row = bindPeriods(expenses(10000, 0), 5000, 10000, 15000)
        val area = periodAreaHeight(row)
        assertTrue(area > 0)
        assertEquals(View.VISIBLE, row.findViewById<View>(R.id.period_layout).visibility)
        assertEquals(area, periodHeight(row, 2))
        assertEquals(area, 3 * periodHeight(row, 0))
        assertEquals(2 * area, 3 * periodHeight(row, 1))
        for (i in 0 until PERIOD_BAR_IDS.size) {
            assertEquals(area, row.findViewById<View>(PERIOD_BAR_IDS[i]).bottom)
        }
        assertEquals(View.VISIBLE, row.findViewById<View>(R.id.period_limit_view).visibility)
        assertEquals(2 * area, 3 * limitHeight(row))
        assertEquals(ThemeEngine.getTheme().textColorSecondary, color(row.findViewById(R.id.period_limit_view)))
    }

    @Test
    fun anExpensesPeriodOneUnitOverTheLimitIsRedAndOneExactlyOnItKeepsTheBarColor() {
        val row = bindPeriods(expenses(10000, 0), 10001, 10000, 5000)
        assertEquals(expenseColor(), periodColor(row, 0))
        assertEquals(periodBarColor(), periodColor(row, 1))
        assertEquals(periodBarColor(), periodColor(row, 2))
        assertNotEquals(periodBarColor(), expenseColor())
    }

    @Test
    fun anExpenseCategoryPeriodOneUnitOverTheLimitIsRedAndOneExactlyOnItKeepsTheBarColor() {
        val row = bindPeriods(category(Contract.CategoryType.EXPENSE, 10000, 0), 10001, 10000, 5000)
        assertEquals(expenseColor(), periodColor(row, 0))
        assertEquals(periodBarColor(), periodColor(row, 1))
        assertEquals(periodBarColor(), periodColor(row, 2))
        assertNotEquals(periodBarColor(), expenseColor())
    }

    @Test
    fun incomePeriodsOverTheLimitAreNeverRed() {
        val rows = arrayOf(
                row(Contract.BudgetType.INCOMES, null, 10000, 0, "2019-11-01", "2019-11-30"),
                category(Contract.CategoryType.INCOME, 10000, 0)
        )
        for (values in rows) {
            val row = bindPeriods(values, 20000, 10001, 5000)
            assertEquals(View.VISIBLE, row.findViewById<View>(R.id.period_layout).visibility)
            for (i in 0 until PERIOD_BAR_IDS.size) {
                assertEquals(periodBarColor(), periodColor(row, i))
            }
        }
    }

    @Test
    fun aZeroLimitHidesTheLimitLineAndKeepsTheBars() {
        val row = bindPeriods(expenses(0, 0), 100, 200, 300)
        assertEquals(View.VISIBLE, row.findViewById<View>(R.id.period_layout).visibility)
        assertEquals(View.GONE, row.findViewById<View>(R.id.period_limit_view).visibility)
        assertEquals(periodAreaHeight(row), periodHeight(row, 2))
    }

    @Test
    fun aPeriodOfOneUnitIsStillOnePixelTallAndAnEmptyOneIsFlat() {
        val row = bindPeriods(expenses(100000000, 0), 1, 0, 50000000)
        assertEquals(1, periodHeight(row, 0))
        assertEquals(0, periodHeight(row, 1))
        assertEquals(periodAreaHeight(row) / 2, periodHeight(row, 2))
    }

    @Test
    fun eachPeriodReadsAsOneNodeWithItsStartDateAndAmount() {
        val row = bindPeriods(expenses(10000, 0), 5000, 10000, 15000)
        val dates = arrayOf("Aug 14", "Sep 14", "Oct 14")
        val amounts = longArrayOf(5000, 10000, 15000)
        for (i in 0 until PERIOD_COLUMN_IDS.size) {
            val column = row.findViewById<View>(PERIOD_COLUMN_IDS[i])
            val date = row.findViewById<TextView>(PERIOD_DATE_IDS[i])
            assertEquals(dates[i], date.text.toString())
            assertEquals(mActivity.getString(R.string.description_budget_period_spent, dates[i], money(amounts[i])),
                    column.contentDescription.toString())
            assertEquals("Period starting " + dates[i] + ", spent " + money(amounts[i]),
                    column.contentDescription.toString())
            assertTrue(column.isImportantForAccessibility)
            assertTrue(column.isFocusable)
            assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, date.importantForAccessibility)
        }
    }

    @Test
    fun anExpensesPeriodReadsAsSpentWithTheSameTooltip() {
        val rows = arrayOf(
                expenses(10000, 0),
                category(Contract.CategoryType.EXPENSE, 10000, 0)
        )
        for (values in rows) {
            assertPeriodsRead(bindPeriods(values, 5000, 10000, 15000), true)
        }
    }

    @Test
    fun anIncomesPeriodReadsAsEarnedWithTheSameTooltip() {
        val rows = arrayOf(
                row(Contract.BudgetType.INCOMES, null, 10000, 0, "2019-11-01", "2019-11-30"),
                category(Contract.CategoryType.INCOME, 10000, 0)
        )
        for (values in rows) {
            assertPeriodsRead(bindPeriods(values, 5000, 10000, 15000), false)
        }
    }

    @Test
    fun aRecycledRowReadsSpentOrEarnedForTheBudgetItIsBoundTo() {
        val progress = longArrayOf(5000, 10000, 15000)
        val adapter = periodAdapter(COLUMNS, arrayOf(
                expenses(10000, 0),
                row(Contract.BudgetType.INCOMES, null, 10000, 0, "2019-11-01", "2019-11-30"),
                expenses(10000, 0)
        ), arrayOf(progress, progress, progress))
        val holder = adapter.onCreateViewHolder(FrameLayout(mActivity), 0)
        adapter.onBindViewHolder(holder, 0)
        val row = measure(holder.itemView)
        assertPeriodsRead(row, true)
        adapter.onBindViewHolder(holder, 1)
        measure(row)
        assertPeriodsRead(row, false)
        adapter.onBindViewHolder(holder, 2)
        measure(row)
        assertPeriodsRead(row, true)
    }

    @Test
    fun eachPeriodNodeReadsItsDescriptionAndTooltipAndCanBeClicked() {
        val row = bindPeriods(category(Contract.CategoryType.EXPENSE, 10000, 0), 5000, 10000, 15000)
        mActivity.setContentView(row)
        measure(row)
        val dates = arrayOf("Aug 14", "Sep 14", "Oct 14")
        val amounts = longArrayOf(5000, 10000, 15000)
        for (i in 0 until PERIOD_COLUMN_IDS.size) {
            val node: AccessibilityNodeInfo = row.findViewById<View>(PERIOD_COLUMN_IDS[i]).createAccessibilityNodeInfo()
            val description = mActivity.getString(R.string.description_budget_period_spent, dates[i],
                    money(amounts[i]))
            assertEquals(description, node.contentDescription.toString())
            assertEquals(description, node.tooltipText.toString())
            assertTrue(node.isClickable)
        }
    }

    @Test
    fun theLastPeriodsHeaderShowsWithTheBarsAndHidesWithThem() {
        val adapter = periodAdapter(COLUMNS, arrayOf(
                category(Contract.CategoryType.EXPENSE, 10000, 0),
                row(Contract.BudgetType.INCOMES, null, 10000, 0, "2019-11-01", "2019-11-30"),
                expenses(10000, 0)
        ), arrayOf(null, longArrayOf(5000, 10000, 15000), null))
        val holder = adapter.onCreateViewHolder(FrameLayout(mActivity), 0)
        mActivity.setContentView(holder.itemView)
        adapter.onBindViewHolder(holder, 0)
        val row = measure(holder.itemView)
        val header = row.findViewById<TextView>(R.id.period_header_text_view)
        val period = row.findViewById<View>(R.id.period_layout)
        assertEquals(period, header.parent)
        assertEquals(View.GONE, period.visibility)
        assertFalse(header.isShown)
        adapter.onBindViewHolder(holder, 1)
        measure(row)
        assertEquals(mActivity.getString(R.string.adapter_previous_periods), header.text.toString())
        assertEquals("Last 3 periods", header.text.toString())
        assertEquals(View.VISIBLE, header.visibility)
        assertEquals(View.VISIBLE, period.visibility)
        assertTrue(header.isShown)
        adapter.onBindViewHolder(holder, 2)
        measure(row)
        assertEquals(View.GONE, period.visibility)
        assertFalse(header.isShown)
    }

    @Test
    fun aRecycledRowDropsTheRedBarAndThenTheWholeRow() {
        val adapter = periodAdapter(COLUMNS, arrayOf(
                expenses(10000, 0), expenses(10000, 0), expenses(10000, 0)
        ), arrayOf(
                longArrayOf(15000, 5000, 5000), longArrayOf(5000, 6000, 7000), null
        ))
        val holder = adapter.onCreateViewHolder(FrameLayout(mActivity), 0)
        adapter.onBindViewHolder(holder, 0)
        val row = measure(holder.itemView)
        assertEquals(expenseColor(), periodColor(row, 0))
        adapter.onBindViewHolder(holder, 1)
        measure(row)
        assertEquals(View.VISIBLE, row.findViewById<View>(R.id.period_layout).visibility)
        val area = periodAreaHeight(row)
        val amounts = longArrayOf(5000, 6000, 7000)
        for (i in 0 until PERIOD_BAR_IDS.size) {
            assertEquals(periodBarColor(), periodColor(row, i))
            assertEquals((amounts[i] * area / 10000).toInt(), periodHeight(row, i))
        }
        assertEquals(area, limitHeight(row))
        adapter.onBindViewHolder(holder, 2)
        measure(row)
        assertEquals(View.GONE, row.findViewById<View>(R.id.period_layout).visibility)
    }

    @Test
    fun aFollowedBudgetScalesItsPeriodsToTheLimitTheCardShows() {
        val values = arrayOfNulls<Any>(FOLLOWED_COLUMNS.size)
        System.arraycopy(expenses(15000, 0), 0, values, 0, COLUMNS.size)
        values[COLUMNS.size] = 30000L
        val adapter = periodAdapter(FOLLOWED_COLUMNS, arrayOf(values),
                arrayOf(longArrayOf(5000, 10000, 15000)))
        val holder = adapter.onCreateViewHolder(FrameLayout(mActivity), 0)
        adapter.onBindViewHolder(holder, 0)
        val row = measure(holder.itemView)
        val area = periodAreaHeight(row)
        assertEquals(area, periodHeight(row, 2))
        assertEquals(area, 3 * periodHeight(row, 0))
        assertEquals(area, limitHeight(row))
    }

    @Test
    fun aRowBoundWithAZeroLimitAndThenWithALimitShowsTheLimitLineAgainAtItsShare() {
        val adapter = periodAdapter(COLUMNS, arrayOf(
                expenses(0, 0), expenses(10000, 0)
        ), arrayOf(
                longArrayOf(100, 200, 300), longArrayOf(5000, 10000, 15000)
        ))
        val holder = adapter.onCreateViewHolder(FrameLayout(mActivity), 0)
        adapter.onBindViewHolder(holder, 0)
        val row = measure(holder.itemView)
        assertEquals(View.GONE, row.findViewById<View>(R.id.period_limit_view).visibility)
        adapter.onBindViewHolder(holder, 1)
        measure(row)
        assertEquals(View.VISIBLE, row.findViewById<View>(R.id.period_limit_view).visibility)
        assertEquals(2 * periodAreaHeight(row), 3 * limitHeight(row))
    }

    @Test
    fun anAccentTheCardCannotShowGivesEveryPeriodBarTheColorTheMainBarDraws() {
        val followSystem = ThemeEngine.isFollowingSystem()
        val mode = ThemeEngine.getTheme().mode
        val accent = ThemeEngine.getSavedColorAccent()
        try {
            ThemeEngine.setMode(ThemeEngine.Mode.LIGHT)
            ThemeEngine.setColorAccent(YELLOW)
            assertEquals(YELLOW, ThemeEngine.getTheme().colorAccent)
            val row = bindPeriods(expenses(10000, 0), 5000, 6000, 7000)
            val barColor = reachedBarColor(row)
            assertNotEquals(YELLOW, barColor)
            for (i in 0 until PERIOD_BAR_IDS.size) {
                assertEquals(barColor, periodColor(row, i))
            }
        } finally {
            ThemeEngine.setColorAccent(accent)
            if (followSystem) {
                ThemeEngine.setFollowSystem()
            } else {
                ThemeEngine.setMode(mode)
            }
        }
    }

    @Test
    fun aCustomExpenseColorGivesAPeriodOverTheLimitTheColorTheMainBarDrawsOverItsLimit() {
        val followSystem = ThemeEngine.isFollowingSystem()
        val mode = ThemeEngine.getTheme().mode
        val expenseColor = PreferenceManager.getCurrentExpenseColor()
        try {
            ThemeEngine.setMode(ThemeEngine.Mode.LIGHT)
            PreferenceManager.setCurrentExpenseColor(INDIGO)
            assertEquals(INDIGO, ThemeEngine.getTheme().getVisibleColor(INDIGO, PreferenceManager.getDefaultColorExpense()))
            val row = bindPeriods(expenses(10000, 10500), 5000, 15000, 7000)
            val barColor = barColor(row)
            assertEquals(INDIGO, barColor)
            assertEquals(barColor, periodColor(row, 1))
            assertNotEquals(Color.RED, periodColor(row, 1))
            assertEquals(periodBarColor(), periodColor(row, 0))
            assertEquals(periodBarColor(), periodColor(row, 2))
        } finally {
            PreferenceManager.setCurrentExpenseColor(expenseColor)
            if (followSystem) {
                ThemeEngine.setFollowSystem()
            } else {
                ThemeEngine.setMode(mode)
            }
        }
    }

    @Test
    fun anExpenseColorTheCardCannotShowGivesAPeriodOverTheLimitTheRedTheMainBarDrawsOverItsLimit() {
        val followSystem = ThemeEngine.isFollowingSystem()
        val mode = ThemeEngine.getTheme().mode
        val expenseColor = PreferenceManager.getCurrentExpenseColor()
        try {
            ThemeEngine.setMode(ThemeEngine.Mode.LIGHT)
            PreferenceManager.setCurrentExpenseColor(YELLOW)
            assertEquals(PreferenceManager.getDefaultColorExpense(),
                    ThemeEngine.getTheme().getVisibleColor(YELLOW, PreferenceManager.getDefaultColorExpense()))
            val row = bindPeriods(expenses(10000, 10500), 5000, 15000, 7000)
            val barColor = barColor(row)
            assertEquals(Color.RED, barColor)
            assertNotEquals(YELLOW, barColor)
            assertEquals(barColor, periodColor(row, 1))
            assertEquals(periodBarColor(), periodColor(row, 0))
            assertEquals(periodBarColor(), periodColor(row, 2))
        } finally {
            PreferenceManager.setCurrentExpenseColor(expenseColor)
            if (followSystem) {
                ThemeEngine.setFollowSystem()
            } else {
                ThemeEngine.setMode(mode)
            }
        }
    }

    @Test
    fun aLimitFarUnderTheBiggestPeriodPutsTheLimitLineOnTheOnePixelBarOfAPeriodOnTheLimit() {
        val row = bindPeriods(expenses(1, 0), 1, 0, 100000000)
        val period = row.findViewById<View>(R.id.period_layout)
        val bar = row.findViewById<View>(PERIOD_BAR_IDS[0])
        val limit = row.findViewById<View>(R.id.period_limit_view)
        assertEquals(1, bar.height)
        assertEquals(View.VISIBLE, limit.visibility)
        assertEquals(top(bar, period), top(limit, period))
    }

    @Test
    fun theLimitLineRunsUnderExactlyTheThreeColumnsInsideTheMainBar() {
        assertPeriodLimitLaidOut(bindPeriods(expenses(10000, 0), 5000, 10000, 15000))
    }

    @Test
    @Config(qualifiers = "fa-ldrtl-w360dp-xhdpi")
    fun theLimitLineRunsUnderExactlyTheThreeColumnsInsideTheMainBarRightToLeft() {
        val adapter = periodAdapter(COLUMNS, arrayOf(expenses(10000, 0)),
                arrayOf(longArrayOf(5000, 10000, 15000)))
        val holder = adapter.onCreateViewHolder(FrameLayout(mActivity), 0)
        holder.itemView.layoutDirection = mActivity.resources.configuration.layoutDirection
        adapter.onBindViewHolder(holder, 0)
        val row = measure(holder.itemView)
        assertEquals(View.LAYOUT_DIRECTION_RTL, row.layoutDirection)
        assertTrue(left(row.findViewById(PERIOD_COLUMN_IDS[0]), row) > left(row.findViewById(PERIOD_COLUMN_IDS[2]), row))
        assertPeriodLimitLaidOut(row)
    }

    @Test
    @Config(qualifiers = "pt-rBR-w360dp-xhdpi", fontScale = 1.0f)
    fun everyPeriodDateWrapsWholeUnderItsBarInBrazilianPortuguese() {
        assertPeriodDatesLaidOut(bindPeriods(expenses(10000, 0), 5000, 10000, 15000), "\\d{1,2} de .+")
    }

    @Test
    @Config(qualifiers = "en-w360dp-xhdpi", fontScale = 1.3f)
    fun everyPeriodDateWrapsWholeUnderItsBarAtLargeText() {
        val startDates = arrayOf(
                DateUtils.getDateFromSQLDateString("2019-03-14"),
                DateUtils.getDateFromSQLDateString("2019-05-14"),
                DateUtils.getDateFromSQLDateString("2019-11-14")
        )
        assertPeriodDatesLaidOut(bindPeriods(startDates, expenses(10000, 0), 5000, 10000, 15000),
                "[A-Z][a-z]{2} \\d{1,2}")
    }

    @Test
    @Config(qualifiers = "en-w360dp-xhdpi", fontScale = 2.0f)
    fun everyPeriodDateWrapsWholeUnderItsBarAtTheLargestText() {
        assertPeriodDatesLaidOut(bindPeriods(expenses(10000, 0), 5000, 10000, 15000), "[A-Z][a-z]{2} \\d{1,2}")
    }

    @Test
    @Config(qualifiers = "pt-rBR-w360dp-xhdpi", fontScale = 2.0f)
    fun aBrazilianPortugueseDateOnThreeLinesWrapsWholeUnderItsBarAtTheLargestText() {
        val startDates = arrayOf(
                DateUtils.getDateFromSQLDateString("2019-03-14"),
                DateUtils.getDateFromSQLDateString("2019-05-14"),
                DateUtils.getDateFromSQLDateString("2019-11-04")
        )
        val row = bindPeriods(startDates, expenses(10000, 0), 5000, 10000, 15000)
        val date = row.findViewById<TextView>(PERIOD_DATE_IDS[1])
        assertEquals("14 de mai.", date.text.toString())
        assertEquals(3, date.layout.lineCount)
        assertPeriodDatesLaidOut(row, "\\d{1,2} de .+")
    }

    @Test
    @Config(qualifiers = "en-w360dp-xhdpi", fontScale = 2.0f)
    fun everyPeriodDateBreaksOnlyAfterASpaceAtTheLargestText() {
        val startDates = arrayOf(
                DateUtils.getDateFromSQLDateString("2019-05-14"),
                DateUtils.getDateFromSQLDateString("2019-09-04"),
                DateUtils.getDateFromSQLDateString("2019-12-24")
        )
        val row = bindPeriods(startDates, expenses(10000, 0), 5000, 10000, 15000)
        var wrapped = 0
        for (id in PERIOD_DATE_IDS) {
            val date = row.findViewById<TextView>(id)
            val text = date.text.toString()
            val layout: Layout = date.layout
            if (layout.lineCount > 1) {
                wrapped++
            }
            for (line in 0 until layout.lineCount - 1) {
                assertEquals(text, ' ', text[layout.getLineEnd(line) - 1])
            }
        }
        assertTrue(wrapped > 0)
    }

    @Test
    @Config(qualifiers = "zh-rCN-w320dp-xhdpi", fontScale = 2.0f)
    fun chineseGregorianColumnsStayFortyEightDpWideAtTheLargestText() {
        assertGregorianColumnsAndHeader("2026-10-10", "2026-11-10", "2026-12-10")
    }

    @Test
    @Config(qualifiers = "de-w320dp-xhdpi", fontScale = 2.0f)
    fun germanGregorianColumnsStayFortyEightDpWideAtTheLargestText() {
        assertGregorianColumnsAndHeader("2026-08-10", "2026-09-10", "2026-10-10")
    }

    @Test
    @Config(qualifiers = "en-w360dp-xhdpi", fontScale = 1.0f)
    fun everyJalaliMonthNameStaysWholeUnderItsBar() {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_JALALI)
        for (startDates in arrayOf(startDatesOf("2026-04-01", "2026-05-01", "2026-06-01"),
                startDatesOf("2026-07-01", "2026-08-01", "2026-09-01"),
                startDatesOf("2026-10-01", "2026-11-01", "2026-12-01"),
                startDatesOf("2027-01-01", "2027-02-01", "2027-03-01"))) {
            val row = bindPeriods(startDates, expenses(10000, 0), 5000, 10000, 15000)
            measure(row, 688)
            assertPeriodDatesLaidOut(row, "[A-Z][a-z]+ \\d{1,2}")
            for (id in PERIOD_DATE_IDS) {
                val date = row.findViewById<TextView>(id)
                for (line in 0 until date.layout.lineCount - 1) {
                    assertEquals(date.text.toString(), ' ', date.text[date.layout.getLineEnd(line) - 1])
                }
            }
            assertPeriodLimitLaidOut(row)
            assertHeaderLaidOut(row)
        }
    }

    @Test
    @Config(qualifiers = "en-ldrtl-w360dp-xhdpi", fontScale = 1.0f)
    fun theLimitLineRunsUnderWiderColumnsRightToLeft() {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_JALALI)
        val row = bindPeriods(startDatesOf("2026-04-01", "2026-05-01", "2026-06-01"),
                expenses(10000, 0), 5000, 10000, 15000)
        row.layoutDirection = View.LAYOUT_DIRECTION_RTL
        measure(row, 688)
        assertTrue(periodColumnWidths(row).sum() > 288)
        assertTrue(left(row.findViewById(PERIOD_COLUMN_IDS[0]), row) > left(row.findViewById(PERIOD_COLUMN_IDS[2]), row))
        assertPeriodLimitLaidOut(row)
        assertHeaderLaidOut(row)
    }

    @Test
    @Config(qualifiers = "en-w360dp-xhdpi", fontScale = 2.0f)
    fun aColumnIsNeverWiderThanSeventySixDp() {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_JALALI)
        val row = bindPeriods(startDatesOf("2026-04-01", "2026-05-01", "2026-06-01"),
                expenses(10000, 0), 5000, 10000, 15000)
        assertEquals(152, periodColumnWidths(row)[1])
    }

    @Test
    @Config(qualifiers = "de-w411dp-420dpi", fontScale = 1.0f)
    fun theLongestGermanJalaliMonthNameStaysWhole() {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_JALALI)
        val row = bindPeriods(startDatesOf("2026-05-01", "2026-05-02", "2026-05-03"),
                expenses(10000, 0), 5000, 10000, 15000)
        assertPeriodDatesLaidOut(row, "\\d{1,2}\\. Ordibehescht")
        for (id in PERIOD_DATE_IDS) {
            val date = row.findViewById<TextView>(id)
            assertEquals(2, date.layout.lineCount)
            assertEquals(' ', date.text[date.layout.getLineEnd(0) - 1])
        }
    }

    @Test
    @Config(qualifiers = "en-w320dp-xhdpi", fontScale = 1.3f)
    fun aSqueezedHeaderDoesNotStretchTheCard() {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_JALALI)
        val row = bindPeriods(startDatesOf("2026-04-01", "2026-05-01", "2026-06-01"),
                expenses(10000, 0), 5000, 10000, 15000)
        measure(row, 608)
        val header = row.findViewById<TextView>(R.id.period_header_text_view)
        val columns = row.findViewById<View>(R.id.period_columns_layout)
        assertTrue(header.layout.lineCount > 3)
        assertTrue(header.height.toString() + " > " + columns.height, header.height <= columns.height)
        assertEquals(columns.height, row.findViewById<View>(R.id.period_layout).height)
    }

    @Test
    @Config(qualifiers = "en-w360dp-xhdpi", fontScale = 1.0f)
    fun aRecycledRowGoesBackToNarrowColumns() {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_JALALI)
        val cursor = MatrixCursor(COLUMNS)
        cursor.addRow(expenses(10000, 0))
        cursor.addRow(expenses(10000, 0))
        val progress = longArrayOf(5000, 10000, 15000)
        val adapter = BudgetCursorAdapter(null)
        adapter.changeCursor(BudgetPeriodCursor(cursor, arrayOf(
                startDatesOf("2026-05-01", "2026-05-02", "2026-05-03"),
                startDatesOf("2026-10-01", "2026-11-01", "2026-12-01")), arrayOf(progress, progress)))
        val holder = adapter.onCreateViewHolder(FrameLayout(mActivity), 0)
        adapter.onBindViewHolder(holder, 0)
        assertTrue(periodColumnWidths(measure(holder.itemView)).all { it > 96 })
        adapter.onBindViewHolder(holder, 1)
        assertEquals(listOf(96, 96, 96), periodColumnWidths(measure(holder.itemView)))
    }

    @Test
    @Config(qualifiers = "en-w360dp-xhdpi", fontScale = 1.0f)
    fun theLastPeriodsHeaderSitsAfterTheColumnsOnTheDateLine() {
        val row = bindPeriods(expenses(10000, 0), 5000, 10000, 15000)
        val header = row.findViewById<TextView>(R.id.period_header_text_view)
        val column = row.findViewById<View>(PERIOD_COLUMN_IDS[2])
        val date = row.findViewById<View>(PERIOD_DATE_IDS[2])
        assertEquals(1, header.layout.lineCount)
        assertTrue(left(header, row).toString() + " < " + (left(column, row) + column.width),
                left(header, row) >= left(column, row) + column.width)
        assertEquals(top(date, row) + date.height, top(header, row) + header.height)
    }

    @Test
    @Config(qualifiers = "en-w360dp-xhdpi", fontScale = 2.0f)
    fun theLastPeriodsHeaderWrapsBesideTheColumnsAtTheLargestText() {
        val row = bindPeriods(expenses(10000, 0), 5000, 10000, 15000)
        assertHeaderLaidOut(row)
        row.measure(View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        row.layout(0, 0, row.measuredWidth, row.measuredHeight)
        val header = row.findViewById<TextView>(R.id.period_header_text_view)
        assertTrue(header.layout.lineCount > 1)
        assertHeaderLaidOut(row)
        assertPeriodLimitLaidOut(row)
    }

    @Test
    @Config(qualifiers = "fa-ldrtl-w360dp-xhdpi")
    fun theLastPeriodsHeaderSitsLeftOfTheColumnsRightToLeft() {
        val adapter = periodAdapter(COLUMNS, arrayOf(expenses(10000, 0)),
                arrayOf(longArrayOf(5000, 10000, 15000)))
        val holder = adapter.onCreateViewHolder(FrameLayout(mActivity), 0)
        holder.itemView.layoutDirection = mActivity.resources.configuration.layoutDirection
        adapter.onBindViewHolder(holder, 0)
        val row = measure(holder.itemView)
        assertEquals(View.LAYOUT_DIRECTION_RTL, row.layoutDirection)
        val header = row.findViewById<View>(R.id.period_header_text_view)
        for (id in PERIOD_COLUMN_IDS) {
            val column = row.findViewById<View>(id)
            assertTrue((left(header, row) + header.width).toString() + " > " + left(column, row),
                    left(header, row) + header.width <= left(column, row))
        }
        assertHeaderLaidOut(row)
    }

    @Test
    fun aTapOnAPeriodOpensItsBudgetAndALongPressDoesNot() {
        val first = expenses(10000, 0)
        val second = expenses(10000, 0)
        first[0] = 7L
        second[0] = 8L
        val cursor = MatrixCursor(COLUMNS)
        cursor.addRow(first)
        cursor.addRow(second)
        val opened: MutableList<Long> = ArrayList()
        val adapter = BudgetCursorAdapter(object : BudgetCursorAdapter.ActionListener {
            override fun onBudgetClick(id: Long) {
                opened.add(id)
            }
        })
        adapter.changeCursor(BudgetPeriodCursor(cursor, arrayOf(periodStartDates(), periodStartDates()),
                arrayOf(longArrayOf(5000, 10000, 15000), longArrayOf(5000, 10000, 15000))))
        val list = RecyclerView(mActivity)
        list.layoutManager = LinearLayoutManager(mActivity)
        list.adapter = adapter
        mActivity.setContentView(list)
        shadowOf(Looper.getMainLooper()).idle()
        list.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY))
        list.layout(0, 0, 1080, 1920)
        val row = list.findViewHolderForAdapterPosition(1)!!.itemView
        assertEquals(View.VISIBLE, row.findViewById<View>(R.id.period_layout).visibility)
        tap(row, row.findViewById(R.id.primary_text_view))
        assertEquals(Collections.singletonList(8L), opened)
        opened.clear()
        for (id in PERIOD_COLUMN_IDS) {
            val column = row.findViewById<View>(id)
            tap(row, column)
            assertEquals(Collections.singletonList(8L), opened)
            opened.clear()
            assertTrue(column.performLongClick())
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(Collections.emptyList<Long>(), opened)
        }
    }

    @Test
    fun aPressOnAPeriodShowsTheRippleOnItsColumn() {
        val row = bindPeriods(expenses(10000, 0), 5000, 10000, 15000)
        for (id in PERIOD_COLUMN_IDS) {
            val column = row.findViewById<View>(id)
            assertTrue(column.background is RippleDrawable)
            val x = left(column, row) + column.width / 2f
            val y = top(column, row) + column.height / 2f
            val time = SystemClock.uptimeMillis()
            val down = MotionEvent.obtain(time, time, MotionEvent.ACTION_DOWN, x, y, 0)
            val cancel = MotionEvent.obtain(time, time + 50, MotionEvent.ACTION_CANCEL, x, y, 0)
            row.dispatchTouchEvent(down)
            assertTrue(column.isPressed)
            assertFalse(row.isPressed)
            assertTrue(StateSet.stateSetMatches(intArrayOf(android.R.attr.state_pressed),
                    column.background.state))
            row.dispatchTouchEvent(cancel)
            assertFalse(column.isPressed)
            down.recycle()
            cancel.recycle()
        }
    }

    private fun tap(row: View, view: View) {
        val x = left(view, row) + view.width / 2f
        val y = top(view, row) + view.height / 2f
        val time = SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(time, time, MotionEvent.ACTION_DOWN, x, y, 0)
        val up = MotionEvent.obtain(time, time + 50, MotionEvent.ACTION_UP, x, y, 0)
        row.dispatchTouchEvent(down)
        row.dispatchTouchEvent(up)
        down.recycle()
        up.recycle()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun assertPeriodsRead(row: View, expenses: Boolean) {
        val dates = arrayOf("Aug 14", "Sep 14", "Oct 14")
        val amounts = longArrayOf(5000, 10000, 15000)
        for (i in 0 until PERIOD_COLUMN_IDS.size) {
            val column = row.findViewById<View>(PERIOD_COLUMN_IDS[i])
            val description = column.contentDescription.toString()
            if (expenses) {
                assertEquals(mActivity.getString(R.string.description_budget_period_spent, dates[i],
                        money(amounts[i])), description)
                assertEquals("Period starting " + dates[i] + ", spent " + money(amounts[i]), description)
            } else {
                assertEquals(mActivity.getString(R.string.description_budget_period_earned, dates[i],
                        money(amounts[i])), description)
                assertEquals("Period starting " + dates[i] + ", earned " + money(amounts[i]), description)
            }
            assertEquals(description, column.tooltipText.toString())
        }
    }

    private fun assertCard(row: View, header: Int, available: Long) {
        assertEquals(mActivity.getString(header), availableHeader(row))
        assertEquals(money(available), availableBody(row))
        assertEquals(View.GONE, leftPerDayHeader(row).visibility)
        assertEquals(View.GONE, leftPerDayBody(row).visibility)
    }

    @Test
    fun leftPerDayIsHiddenOnAnExpiredBudget() {
        val row = bindOne(row(Contract.BudgetType.EXPENSES, null, 100000, 40000,
                "2019-10-01", "2019-11-11"))
        assertEquals(View.GONE, leftPerDayHeader(row).visibility)
        assertEquals(View.GONE, leftPerDayBody(row).visibility)
    }

    @Test
    fun leftPerDayIsHiddenOnIncomeBudgets() {
        val cursor = MatrixCursor(COLUMNS)
        cursor.addRow(row(Contract.BudgetType.INCOMES, null, 100000, 40000, "2019-11-01", "2019-11-30"))
        cursor.addRow(category(Contract.CategoryType.INCOME, 100000, 40000))
        val adapter = adapter(cursor)
        for (position in 0 until 2) {
            val holder = adapter.onCreateViewHolder(FrameLayout(mActivity), 0)
            adapter.onBindViewHolder(holder, position)
            assertEquals(View.GONE, leftPerDayHeader(holder.itemView).visibility)
            assertEquals(View.GONE, leftPerDayBody(holder.itemView).visibility)
        }
    }

    private fun expenses(target: Long, progress: Long): Array<Any?> {
        return row(Contract.BudgetType.EXPENSES, null, target, progress, "2019-11-01", "2019-11-30")
    }

    private fun category(categoryType: Contract.CategoryType, target: Long, progress: Long): Array<Any?> {
        return row(Contract.BudgetType.CATEGORY, categoryType, target, progress, "2019-11-01", "2019-11-30")
    }

    private fun row(type: Contract.BudgetType, categoryType: Contract.CategoryType?, target: Long,
                    progress: Long, startDate: String, endDate: String): Array<Any?> {
        return arrayOf(
                1L, type.value, target, startDate, endDate, ICON, "Category",
                if (categoryType != null) categoryType.value else null, "EUR", progress
        )
    }

    private fun pinToday(year: Int, month: Int, day: Int) {
        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(year, month - 1, day, 12, 0)
        BudgetCursorAdapter.sToday = calendar.timeInMillis
    }

    private fun adapter(cursor: MatrixCursor): BudgetCursorAdapter {
        val adapter = BudgetCursorAdapter(null)
        adapter.changeCursor(cursor)
        return adapter
    }

    private fun bindOne(values: Array<Any?>): View {
        val cursor = MatrixCursor(COLUMNS)
        cursor.addRow(values)
        val adapter = adapter(cursor)
        val holder = adapter.onCreateViewHolder(FrameLayout(mActivity), 0)
        adapter.onBindViewHolder(holder, 0)
        return measure(holder.itemView)
    }

    private fun periodStartDates(): Array<Date> {
        return arrayOf(
                DateUtils.getDateFromSQLDateString("2019-08-14"),
                DateUtils.getDateFromSQLDateString("2019-09-14"),
                DateUtils.getDateFromSQLDateString("2019-10-14")
        )
    }

    private fun periodAdapter(columns: Array<String>, rows: Array<Array<Any?>>, progress: Array<LongArray?>): BudgetCursorAdapter {
        val cursor = MatrixCursor(columns)
        val startDates = arrayOfNulls<Array<Date>>(rows.size)
        for (i in 0 until rows.size) {
            cursor.addRow(rows[i])
            if (progress[i] != null) {
                startDates[i] = periodStartDates()
            }
        }
        val adapter = BudgetCursorAdapter(null)
        adapter.changeCursor(BudgetPeriodCursor(cursor, startDates, progress))
        return adapter
    }

    private fun bindPeriods(values: Array<Any?>, vararg progress: Long): View {
        val adapter = periodAdapter(COLUMNS, arrayOf(values), arrayOf(progress))
        val holder = adapter.onCreateViewHolder(FrameLayout(mActivity), 0)
        adapter.onBindViewHolder(holder, 0)
        return measure(holder.itemView)
    }

    private fun bindPeriods(startDates: Array<Date>, values: Array<Any?>, vararg progress: Long): View {
        val cursor = MatrixCursor(COLUMNS)
        cursor.addRow(values)
        val adapter = BudgetCursorAdapter(null)
        adapter.changeCursor(BudgetPeriodCursor(cursor, arrayOf(startDates), arrayOf(progress)))
        val holder = adapter.onCreateViewHolder(FrameLayout(mActivity), 0)
        adapter.onBindViewHolder(holder, 0)
        return measure(holder.itemView)
    }

    private fun periodAreaHeight(row: View): Int {
        return (row.findViewById<View>(PERIOD_BAR_IDS[0]).parent as View).height
    }

    private fun periodHeight(row: View, index: Int): Int {
        return row.findViewById<View>(PERIOD_BAR_IDS[index]).height
    }

    private fun periodColor(row: View, index: Int): Int {
        return color(row.findViewById(PERIOD_BAR_IDS[index]))
    }

    private fun limitHeight(row: View): Int {
        return periodAreaHeight(row) - row.findViewById<View>(R.id.period_limit_view).top
    }

    private fun top(view: View, parent: View): Int {
        var top = 0
        var child = view
        while (child !== parent) {
            top += child.top
            child = child.parent as View
        }
        return top
    }

    private fun left(view: View, parent: View): Int {
        var left = 0
        var child = view
        while (child !== parent) {
            left += child.left
            child = child.parent as View
        }
        return left
    }

    private fun assertPeriodDatesLaidOut(row: View, pattern: String) {
        val period = row.findViewById<View>(R.id.period_layout)
        assertEquals(View.VISIBLE, period.visibility)
        for (id in PERIOD_DATE_IDS) {
            val date = row.findViewById<TextView>(id)
            val text = date.text.toString()
            assertTrue(text, text.matches(pattern.toRegex()))
            val layout: Layout = date.layout
            val lines = layout.lineCount
            assertEquals(text, text.length, layout.getLineEnd(lines - 1))
            assertTrue(text, date.height >= date.totalPaddingTop + layout.getLineBottom(lines - 1) +
                    date.totalPaddingBottom)
        }
        val bottom = top(period, row) + period.height
        val section = period.parent as ViewGroup
        val below = arrayOf(
                section.getChildAt(section.indexOfChild(period) + 1),
                row.findViewById<View>(R.id.progress_layout),
                row.findViewById<View>(R.id.date_text_view)
        )
        for (view in below) {
            assertTrue(top(view, row).toString() + " < " + bottom, top(view, row) >= bottom)
        }
    }

    private fun assertPeriodLimitLaidOut(row: View) {
        val limit = row.findViewById<View>(R.id.period_limit_view)
        val bar = row.findViewById<View>(R.id.progress_bar)
        assertEquals(View.VISIBLE, limit.visibility)
        var columnLeft = Int.MAX_VALUE
        var columnRight = Int.MIN_VALUE
        for (id in PERIOD_COLUMN_IDS) {
            val column = row.findViewById<View>(id)
            columnLeft = Math.min(columnLeft, left(column, row))
            columnRight = Math.max(columnRight, left(column, row) + column.width)
        }
        val limitLeft = left(limit, row)
        val limitRight = limitLeft + limit.width
        val barLeft = left(bar, row)
        val barRight = barLeft + bar.width
        assertEquals(columnLeft, limitLeft)
        assertEquals(columnRight, limitRight)
        if (row.layoutDirection == View.LAYOUT_DIRECTION_RTL) {
            assertEquals(barRight, limitRight)
        } else {
            assertEquals(barLeft, limitLeft)
        }
        assertTrue(limitLeft.toString() + " < " + barLeft, limitLeft >= barLeft)
        assertTrue(limitRight.toString() + " > " + barRight, limitRight <= barRight)
    }

    private fun assertHeaderLaidOut(row: View) {
        val header = row.findViewById<TextView>(R.id.period_header_text_view)
        val headerLeft = left(header, row)
        val headerTop = top(header, row)
        val headerRight = headerLeft + header.width
        val headerBottom = headerTop + header.height
        val section = row.findViewById<View>(R.id.period_layout).parent as View
        val sectionLeft = left(section, row)
        val margin = header.resources.getDimensionPixelSize(
                R.dimen.material_component_lists_two_line_primary_text_end_margin)
        if (row.layoutDirection == View.LAYOUT_DIRECTION_RTL) {
            assertEquals(sectionLeft + section.paddingLeft + margin, headerLeft)
        } else {
            assertEquals(sectionLeft + section.width - section.paddingRight - margin, headerRight)
        }
        assertTrue(headerLeft >= 0)
        assertTrue(headerRight.toString() + " > " + row.width, headerRight <= row.width)
        assertTrue(headerBottom.toString() + " > " + row.height, headerBottom <= row.height)
        val text = header.text.toString()
        val layout: Layout = header.layout
        assertEquals(text, text.length, layout.getLineEnd(layout.lineCount - 1))
        assertTrue(header.height >= header.totalPaddingTop + layout.getLineBottom(layout.lineCount - 1) +
                header.totalPaddingBottom)
        for (line in 0 until layout.lineCount - 1) {
            assertEquals(text, ' ', text[layout.getLineEnd(line) - 1])
        }
        for (ids in arrayOf(PERIOD_COLUMN_IDS, PERIOD_BAR_IDS, PERIOD_DATE_IDS)) {
            for (id in ids) {
                val view = row.findViewById<View>(id)
                val left = left(view, row)
                val top = top(view, row)
                val apart = headerRight <= left || headerLeft >= left + view.width ||
                        headerBottom <= top || headerTop >= top + view.height
                assertTrue(view.resources.getResourceEntryName(id), apart)
            }
        }
    }

    private fun color(view: View): Int {
        return (view.background as ColorDrawable).color
    }

    private fun periodBarColor(): Int {
        val theme: ITheme = ThemeEngine.getTheme()
        return theme.getVisibleColor(theme.colorAccent, theme.getBestColor(theme.colorCardBackground))
    }

    private fun assertGregorianColumnsAndHeader(vararg sqlDates: String) {
        val row = bindPeriods(startDatesOf(*sqlDates), expenses(10000, 0), 5000, 10000, 15000)
        measure(row, 608)
        assertEquals(listOf(96, 96, 96), periodColumnWidths(row))
        val header = row.findViewById<TextView>(R.id.period_header_text_view)
        assertTrue(header.layout.lineCount <= 3)
        assertEquals(header.text.length, header.layout.getLineEnd(header.layout.lineCount - 1))
        assertTrue(header.height >= header.totalPaddingTop + header.layout.height + header.totalPaddingBottom)
    }

    private fun startDatesOf(vararg sqlDates: String): Array<Date> {
        return Array(sqlDates.size) { DateUtils.getDateFromSQLDateString(sqlDates[it]) }
    }

    private fun periodColumnWidths(row: View): List<Int> {
        return PERIOD_COLUMN_IDS.map { row.findViewById<View>(it).width }
    }

    private fun measure(row: View, width: Int = 1080): View {
        row.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        row.layout(0, 0, row.measuredWidth, row.measuredHeight)
        return row
    }

    private fun availableHeader(row: View): String {
        return row.findViewById<TextView>(R.id.available_header_text_view).text.toString()
    }

    private fun availableBody(row: View): String {
        return row.findViewById<TextView>(R.id.available_body_text_view).text.toString()
    }

    private fun leftPerDayHeader(row: View): TextView {
        return row.findViewById(R.id.left_per_day_header_text_view)
    }

    private fun leftPerDayBody(row: View): TextView {
        return row.findViewById(R.id.left_per_day_body_text_view)
    }

    private fun money(money: Long): String {
        val currency: CurrencyUnit? = CurrencyManager.getCurrency("EUR")
        return MoneyFormatter.getInstance().getNotTintedString(currency, money)
    }

    private fun expenseColor(): Int {
        return ThemeEngine.getTheme().getVisibleColor(PreferenceManager.getCurrentExpenseColor(),
                PreferenceManager.getDefaultColorExpense())
    }

    private fun defaultBarColor(): Int {
        val row = measure(BudgetCursorAdapter(null).onCreateViewHolder(FrameLayout(mActivity), 0).itemView)
        val bar = row.findViewById<MaterialProgressBar>(R.id.progress_bar)
        bar.setMaxValue(1)
        bar.setProgressValue(1)
        return barColor(row)
    }

    private fun reachedBarColor(row: View): Int {
        val bar = row.findViewById<MaterialProgressBar>(R.id.progress_bar)
        bar.setMaxValue(1)
        bar.setProgressValue(1)
        return barColor(row)
    }

    private fun barColor(row: View): Int {
        val bar = row.findViewById<MaterialProgressBar>(R.id.progress_bar)
        val bitmap = Bitmap.createBitmap(bar.width, bar.height, Bitmap.Config.ARGB_8888)
        bar.draw(Canvas(bitmap))
        return bitmap.getPixel(1, bar.height / 2)
    }
}
