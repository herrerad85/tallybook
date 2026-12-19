package com.oriondev.moneywallet.ui.fragment.multipanel

import android.content.Context
import android.os.Looper
import android.view.View
import android.widget.TextView

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.viewpager.widget.ViewPager

import com.google.android.material.navigation.NavigationView
import com.google.android.material.tabs.TabLayout
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.SplitLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.MainActivity
import com.oriondev.moneywallet.ui.fragment.primary.BudgetListFragment
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog

import java.util.Calendar
import java.util.Objects

@RunWith(RobolectricTestRunner::class)
class BudgetMultiPanelViewPagerFragmentTest {

    companion object {
        private const val MONTHLY = "FREQ=MONTHLY;BYMONTHDAY=1"

        private const val MOST_USED_BUDGET = 1501L
        private const val FIRST_ENDING_BUDGET = 1502L
        private const val REPEATING_BUDGET = 1503L
    }

    private var mTransactionId = 1600L

    private lateinit var mContext: Context
    private var mCurrentWallet = 0L
    private var mBudgetSortEndDateEnabled = false
    private var mBudgetPreviousPeriodsEnabled = false

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        SplitLedger.build(mContext)
        mCurrentWallet = PreferenceManager.getCurrentWallet()
        mBudgetSortEndDateEnabled = PreferenceManager.isBudgetSortEndDateEnabled()
        mBudgetPreviousPeriodsEnabled = PreferenceManager.isBudgetPreviousPeriodsEnabled()
        PreferenceManager.setCurrentWallet(mContext, PreferenceManager.TOTAL_WALLET_ID)
        insertBudget(MOST_USED_BUDGET, "2026-01-01", "2099-02-28", null)
        insertTransaction(MOST_USED_BUDGET, 90000, "2026-01-15")
        insertBudget(FIRST_ENDING_BUDGET, "2026-01-01", "2099-01-31", null)
        insertTransaction(FIRST_ENDING_BUDGET, 10000, "2026-01-15")
        insertBudget(REPEATING_BUDGET, month(0), "2099-12-31", MONTHLY)
        for (i in 1..3) {
            insertTransaction(REPEATING_BUDGET, 1000L * i, month(-i))
        }
    }

    @After
    fun tearDown() {
        PreferenceManager.setCurrentWallet(mContext, mCurrentWallet)
        PreferenceManager.setBudgetSortEndDateEnabled(mBudgetSortEndDateEnabled)
        PreferenceManager.setBudgetPreviousPeriodsEnabled(mBudgetPreviousPeriodsEnabled)
    }

    @Test
    fun theRunningTabShowsBothItemsAndTicksTheStoredPreviousPeriods() {
        PreferenceManager.setBudgetPreviousPeriodsEnabled(true)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val menu = toolbar(openBudgets(activity)).menu
                assertTrue(menu.findItem(R.id.action_sort_items).isVisible)
                assertTrue(menu.findItem(R.id.action_show_previous_periods).isVisible)
                assertTrue(menu.findItem(R.id.action_show_previous_periods).isChecked)
            }
        }
    }

    @Test
    fun theExpiredTabHidesBothItems() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = openBudgets(activity)
                val menu = toolbar(fragment).menu
                selectTab(fragment, 1)
                assertFalse(menu.findItem(R.id.action_sort_items).isVisible)
                assertFalse(menu.findItem(R.id.action_show_previous_periods).isVisible)
                selectTab(fragment, 0)
                assertTrue(menu.findItem(R.id.action_sort_items).isVisible)
                assertTrue(menu.findItem(R.id.action_show_previous_periods).isVisible)
            }
        }
    }

    @Test
    fun theExpiredTabStillHidesBothItemsAfterARecreate() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity -> selectTab(openBudgets(activity), 1) }
            scenario.recreate()
            scenario.onActivity { activity ->
                activity.supportFragmentManager.executePendingTransactions()
                val fragment = activity.supportFragmentManager
                        .findFragmentById(R.id.fragment_container) as BudgetMultiPanelViewPagerFragment
                assertEquals(1, fragment.requireView().findViewById<ViewPager>(R.id.view_pager).currentItem)
                val menu = toolbar(fragment).menu
                assertFalse(menu.findItem(R.id.action_sort_items).isVisible)
                assertFalse(menu.findItem(R.id.action_show_previous_periods).isVisible)
            }
        }
    }

    @Test
    fun tappingShowLastThreePeriodsStoresItAndReloadsTheRunningListWithoutThePeriodRow() {
        PreferenceManager.setBudgetPreviousPeriodsEnabled(true)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = openBudgets(activity)
                val list = runningList(fragment)
                assertEquals(View.VISIBLE, periodLayout(list, REPEATING_BUDGET).visibility)
                val menu = toolbar(fragment).menu
                menu.performIdentifierAction(R.id.action_show_previous_periods, 0)
                assertFalse(PreferenceManager.isBudgetPreviousPeriodsEnabled())
                assertFalse(menu.findItem(R.id.action_show_previous_periods).isChecked)
                for (i in 0 until 200) {
                    if (periodLayout(list, REPEATING_BUDGET).visibility != View.VISIBLE) {
                        break
                    }
                    idle()
                }
                assertEquals(View.GONE, periodLayout(list, REPEATING_BUDGET).visibility)
            }
        }
    }

    @Test
    fun pickingEndDateInTheSortDialogStoresItAndReloadsTheRunningListInEndDateOrder() {
        PreferenceManager.setBudgetSortEndDateEnabled(false)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = openBudgets(activity)
                val list = runningList(fragment)
                assertEquals(listOf(MOST_USED_BUDGET, FIRST_ENDING_BUDGET, REPEATING_BUDGET), budgetIds(list))
                toolbar(fragment).menu.performIdentifierAction(R.id.action_sort_items, 0)
                idle()
                val dialog = ShadowDialog.getLatestDialog() as AlertDialog?
                assertNotNull(dialog)
                assertTrue(dialog!!.isShowing)
                assertEquals(activity.getString(R.string.dialog_budget_sort_title),
                        dialog.findViewById<TextView>(androidx.appcompat.R.id.alertTitle)!!.text.toString())
                val items = dialog.listView.adapter
                assertEquals(2, items.count)
                assertEquals(activity.getString(R.string.budget_sort_most_used), Objects.toString(items.getItem(0)))
                assertEquals(activity.getString(R.string.budget_sort_end_date), Objects.toString(items.getItem(1)))
                assertEquals(0, dialog.listView.checkedItemPosition)
                dialog.listView.performItemClick(null, 1, 1)
                idle()
                assertFalse(dialog.isShowing)
                assertTrue(PreferenceManager.isBudgetSortEndDateEnabled())
                val expected: List<Long> = listOf(FIRST_ENDING_BUDGET, MOST_USED_BUDGET, REPEATING_BUDGET)
                for (i in 0 until 200) {
                    if (expected == budgetIds(list)) {
                        break
                    }
                    idle()
                }
                assertEquals(expected, budgetIds(list))
            }
        }
    }

    @Test
    fun showLastThreePeriodsStoredOffIsUntickedAndTappingItStoresItAndShowsThePeriodRow() {
        PreferenceManager.setBudgetPreviousPeriodsEnabled(false)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = openBudgets(activity)
                val list = runningList(fragment)
                assertEquals(View.GONE, periodLayout(list, REPEATING_BUDGET).visibility)
                val menu = toolbar(fragment).menu
                assertFalse(menu.findItem(R.id.action_show_previous_periods).isChecked)
                menu.performIdentifierAction(R.id.action_show_previous_periods, 0)
                assertTrue(PreferenceManager.isBudgetPreviousPeriodsEnabled())
                assertTrue(menu.findItem(R.id.action_show_previous_periods).isChecked)
                for (i in 0 until 200) {
                    if (periodLayout(list, REPEATING_BUDGET).visibility == View.VISIBLE) {
                        break
                    }
                    idle()
                }
                assertEquals(View.VISIBLE, periodLayout(list, REPEATING_BUDGET).visibility)
            }
        }
    }

    @Test
    fun theSortDialogPreselectsAStoredEndDateAndPickingMostUsedStoresItAndReloadsInMostUsedOrder() {
        PreferenceManager.setBudgetSortEndDateEnabled(true)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val fragment = openBudgets(activity)
                val list = runningList(fragment)
                assertEquals(listOf(FIRST_ENDING_BUDGET, MOST_USED_BUDGET, REPEATING_BUDGET), budgetIds(list))
                toolbar(fragment).menu.performIdentifierAction(R.id.action_sort_items, 0)
                idle()
                val dialog = ShadowDialog.getLatestDialog() as AlertDialog?
                assertNotNull(dialog)
                assertTrue(dialog!!.isShowing)
                assertEquals(1, dialog.listView.checkedItemPosition)
                dialog.listView.performItemClick(null, 0, 0)
                idle()
                assertFalse(dialog.isShowing)
                assertFalse(PreferenceManager.isBudgetSortEndDateEnabled())
                val expected: List<Long> = listOf(MOST_USED_BUDGET, FIRST_ENDING_BUDGET, REPEATING_BUDGET)
                for (i in 0 until 200) {
                    if (expected == budgetIds(list)) {
                        break
                    }
                    idle()
                }
                assertEquals(expected, budgetIds(list))
            }
        }
    }

    private fun openBudgets(activity: MainActivity): BudgetMultiPanelViewPagerFragment {
        val menu = activity.findViewById<NavigationView>(R.id.navigation_view).menu
        for (i in 0 until menu.size()) {
            if (activity.getString(R.string.menu_budget) == menu.getItem(i).title.toString()) {
                activity.onNavigationItemSelected(menu.getItem(i))
            }
        }
        activity.supportFragmentManager.executePendingTransactions()
        idle()
        return activity.supportFragmentManager
                .findFragmentById(R.id.fragment_container) as BudgetMultiPanelViewPagerFragment
    }

    private fun toolbar(fragment: BudgetMultiPanelViewPagerFragment): Toolbar {
        return fragment.requireView().findViewById(R.id.primary_toolbar)
    }

    private fun selectTab(fragment: BudgetMultiPanelViewPagerFragment, position: Int) {
        fragment.requireView().findViewById<TabLayout>(R.id.tab_layout).getTabAt(position)!!.select()
        idle()
    }

    private fun runningList(fragment: BudgetMultiPanelViewPagerFragment): RecyclerView {
        val running = fragment.childFragmentManager
                .findFragmentByTag("android:switcher:" + R.id.view_pager + ":0") as BudgetListFragment
        val list = (running.requireView() as AdvancedRecyclerView).getRecyclerView()!!
        for (i in 0 until 200) {
            if (list.adapter!!.itemCount >= 3) {
                break
            }
            idle()
        }
        assertEquals(3, list.adapter!!.itemCount)
        return list
    }

    private fun budgetIds(list: RecyclerView): List<Long> {
        val ids: MutableList<Long> = ArrayList()
        for (i in 0 until list.adapter!!.itemCount) {
            ids.add(list.adapter!!.getItemId(i))
        }
        return ids
    }

    private fun periodLayout(list: RecyclerView, id: Long): View {
        val view = list.parent as View
        view.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, 1080, 1920)
        val holder = list.findViewHolderForAdapterPosition(budgetIds(list).indexOf(id))
        assertNotNull(holder)
        return holder!!.itemView.findViewById(R.id.period_layout)
    }

    private fun insertBudget(id: Long, startDate: String, endDate: String, rule: String?) {
        SplitLedger.database(mContext).execSQL("INSERT INTO wallets (wallet_id, wallet_name, wallet_icon, " +
                        "wallet_currency, wallet_count_in_total, uuid, last_edit, deleted) VALUES (?, ?, ?, " +
                        "'EUR', 1, ?, 1, 0)",
                arrayOf<Any?>(id, "Wallet " + id, SplitLedger.ICON, "wallet-" + id))
        SplitLedger.database(mContext).execSQL("INSERT INTO budgets (budget_id, budget_type, " +
                        "budget_start_date, budget_end_date, budget_money, budget_currency, budget_rule, uuid, " +
                        "last_edit, deleted) VALUES (?, ?, ?, ?, 100000, 'EUR', ?, ?, 1, 0)",
                arrayOf<Any?>(id, Contract.BudgetType.EXPENSES.value, startDate, endDate, rule, "budget-" + id))
        SplitLedger.database(mContext).execSQL("INSERT INTO budget_wallets (_budget, _wallet, uuid, " +
                "last_edit, deleted) VALUES (?, ?, ?, 1, 0)", arrayOf<Any?>(id, id, "bw-" + id + "-" + id))
    }

    private fun insertTransaction(wallet: Long, money: Long, date: String) {
        val id = mTransactionId++
        SplitLedger.database(mContext).execSQL("INSERT INTO transactions (transaction_id, " +
                        "transaction_money, transaction_date, transaction_description, " +
                        "transaction_category, transaction_direction, transaction_type, transaction_wallet, " +
                        "transaction_confirmed, transaction_count_in_total, uuid, last_edit, deleted) VALUES " +
                        "(?, ?, ?, ?, ?, ?, ?, ?, 1, 1, ?, 1, 0)",
                arrayOf<Any?>(id, money, date + " 00:00:00", "transaction-" + id, SplitLedger.GROCERIES,
                        Contract.Direction.EXPENSE, Contract.TransactionType.STANDARD, wallet, "transaction-" + id))
    }

    private fun month(offset: Int): String {
        val calendar = Calendar.getInstance()
        DateUtils.setTime(calendar, 0, 0, 0, 0)
        calendar.set(Calendar.DAY_OF_MONTH, 1)
        calendar.add(Calendar.MONTH, offset)
        return DateUtils.getSQLDateString(calendar.time)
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
