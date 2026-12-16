package com.oriondev.moneywallet.ui.fragment.multipanel;

import android.content.Context;
import android.os.Looper;
import android.view.Menu;
import android.view.View;
import android.widget.ListAdapter;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.viewpager.widget.ViewPager;

import com.google.android.material.navigation.NavigationView;
import com.google.android.material.tabs.TabLayout;
import com.oriondev.moneywallet.R;
import com.oriondev.moneywallet.storage.database.Contract;
import com.oriondev.moneywallet.storage.database.SplitLedger;
import com.oriondev.moneywallet.storage.database.TestDatabases;
import com.oriondev.moneywallet.storage.preference.PreferenceManager;
import com.oriondev.moneywallet.ui.activity.MainActivity;
import com.oriondev.moneywallet.ui.fragment.primary.BudgetListFragment;
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView;
import com.oriondev.moneywallet.utils.DateUtils;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.shadows.ShadowDialog;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
public class BudgetMultiPanelViewPagerFragmentTest {

    private static final String MONTHLY = "FREQ=MONTHLY;BYMONTHDAY=1";

    private static final long MOST_USED_BUDGET = 1501;
    private static final long FIRST_ENDING_BUDGET = 1502;
    private static final long REPEATING_BUDGET = 1503;

    private long mTransactionId = 1600;

    private Context mContext;
    private long mCurrentWallet;
    private boolean mBudgetSortEndDateEnabled;
    private boolean mBudgetPreviousPeriodsEnabled;

    @Before
    public void setUp() {
        mContext = ApplicationProvider.getApplicationContext();
        TestDatabases.useFreshDatabase(mContext);
        SplitLedger.build(mContext);
        mCurrentWallet = PreferenceManager.getCurrentWallet();
        mBudgetSortEndDateEnabled = PreferenceManager.isBudgetSortEndDateEnabled();
        mBudgetPreviousPeriodsEnabled = PreferenceManager.isBudgetPreviousPeriodsEnabled();
        PreferenceManager.setCurrentWallet(mContext, PreferenceManager.TOTAL_WALLET_ID);
        insertBudget(MOST_USED_BUDGET, "2026-01-01", "2099-02-28", null);
        insertTransaction(MOST_USED_BUDGET, 90000, "2026-01-15");
        insertBudget(FIRST_ENDING_BUDGET, "2026-01-01", "2099-01-31", null);
        insertTransaction(FIRST_ENDING_BUDGET, 10000, "2026-01-15");
        insertBudget(REPEATING_BUDGET, month(0), "2099-12-31", MONTHLY);
        for (int i = 1; i <= 3; i++) {
            insertTransaction(REPEATING_BUDGET, 1000 * i, month(-i));
        }
    }

    @After
    public void tearDown() {
        PreferenceManager.setCurrentWallet(mContext, mCurrentWallet);
        PreferenceManager.setBudgetSortEndDateEnabled(mBudgetSortEndDateEnabled);
        PreferenceManager.setBudgetPreviousPeriodsEnabled(mBudgetPreviousPeriodsEnabled);
    }

    @Test
    public void theRunningTabShowsBothItemsAndTicksTheStoredPreviousPeriods() {
        PreferenceManager.setBudgetPreviousPeriodsEnabled(true);
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                Menu menu = toolbar(openBudgets(activity)).getMenu();
                assertTrue(menu.findItem(R.id.action_sort_items).isVisible());
                assertTrue(menu.findItem(R.id.action_show_previous_periods).isVisible());
                assertTrue(menu.findItem(R.id.action_show_previous_periods).isChecked());
            });
        }
    }

    @Test
    public void theExpiredTabHidesBothItems() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                BudgetMultiPanelViewPagerFragment fragment = openBudgets(activity);
                Menu menu = toolbar(fragment).getMenu();
                selectTab(fragment, 1);
                assertFalse(menu.findItem(R.id.action_sort_items).isVisible());
                assertFalse(menu.findItem(R.id.action_show_previous_periods).isVisible());
                selectTab(fragment, 0);
                assertTrue(menu.findItem(R.id.action_sort_items).isVisible());
                assertTrue(menu.findItem(R.id.action_show_previous_periods).isVisible());
            });
        }
    }

    @Test
    public void theExpiredTabStillHidesBothItemsAfterARecreate() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> selectTab(openBudgets(activity), 1));
            scenario.recreate();
            scenario.onActivity(activity -> {
                activity.getSupportFragmentManager().executePendingTransactions();
                BudgetMultiPanelViewPagerFragment fragment = (BudgetMultiPanelViewPagerFragment)
                        activity.getSupportFragmentManager().findFragmentById(R.id.fragment_container);
                assertEquals(1, ((ViewPager) fragment.requireView().findViewById(R.id.view_pager)).getCurrentItem());
                Menu menu = toolbar(fragment).getMenu();
                assertFalse(menu.findItem(R.id.action_sort_items).isVisible());
                assertFalse(menu.findItem(R.id.action_show_previous_periods).isVisible());
            });
        }
    }

    @Test
    public void tappingShowLastThreePeriodsStoresItAndReloadsTheRunningListWithoutThePeriodRow() {
        PreferenceManager.setBudgetPreviousPeriodsEnabled(true);
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                BudgetMultiPanelViewPagerFragment fragment = openBudgets(activity);
                RecyclerView list = runningList(fragment);
                assertEquals(View.VISIBLE, periodLayout(list, REPEATING_BUDGET).getVisibility());
                Menu menu = toolbar(fragment).getMenu();
                menu.performIdentifierAction(R.id.action_show_previous_periods, 0);
                assertFalse(PreferenceManager.isBudgetPreviousPeriodsEnabled());
                assertFalse(menu.findItem(R.id.action_show_previous_periods).isChecked());
                for (int i = 0; i < 200 && periodLayout(list, REPEATING_BUDGET).getVisibility() == View.VISIBLE; i++) {
                    idle();
                }
                assertEquals(View.GONE, periodLayout(list, REPEATING_BUDGET).getVisibility());
            });
        }
    }

    @Test
    public void pickingEndDateInTheSortDialogStoresItAndReloadsTheRunningListInEndDateOrder() {
        PreferenceManager.setBudgetSortEndDateEnabled(false);
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                BudgetMultiPanelViewPagerFragment fragment = openBudgets(activity);
                RecyclerView list = runningList(fragment);
                assertEquals(Arrays.asList(MOST_USED_BUDGET, FIRST_ENDING_BUDGET, REPEATING_BUDGET), budgetIds(list));
                toolbar(fragment).getMenu().performIdentifierAction(R.id.action_sort_items, 0);
                idle();
                AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
                assertNotNull(dialog);
                assertTrue(dialog.isShowing());
                assertEquals(activity.getString(R.string.dialog_budget_sort_title),
                        ((TextView) dialog.findViewById(androidx.appcompat.R.id.alertTitle)).getText().toString());
                ListAdapter items = dialog.getListView().getAdapter();
                assertEquals(2, items.getCount());
                assertEquals(activity.getString(R.string.budget_sort_most_used), String.valueOf(items.getItem(0)));
                assertEquals(activity.getString(R.string.budget_sort_end_date), String.valueOf(items.getItem(1)));
                assertEquals(0, dialog.getListView().getCheckedItemPosition());
                dialog.getListView().performItemClick(null, 1, 1);
                idle();
                assertFalse(dialog.isShowing());
                assertTrue(PreferenceManager.isBudgetSortEndDateEnabled());
                List<Long> expected = Arrays.asList(FIRST_ENDING_BUDGET, MOST_USED_BUDGET, REPEATING_BUDGET);
                for (int i = 0; i < 200 && !expected.equals(budgetIds(list)); i++) {
                    idle();
                }
                assertEquals(expected, budgetIds(list));
            });
        }
    }

    @Test
    public void showLastThreePeriodsStoredOffIsUntickedAndTappingItStoresItAndShowsThePeriodRow() {
        PreferenceManager.setBudgetPreviousPeriodsEnabled(false);
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                BudgetMultiPanelViewPagerFragment fragment = openBudgets(activity);
                RecyclerView list = runningList(fragment);
                assertEquals(View.GONE, periodLayout(list, REPEATING_BUDGET).getVisibility());
                Menu menu = toolbar(fragment).getMenu();
                assertFalse(menu.findItem(R.id.action_show_previous_periods).isChecked());
                menu.performIdentifierAction(R.id.action_show_previous_periods, 0);
                assertTrue(PreferenceManager.isBudgetPreviousPeriodsEnabled());
                assertTrue(menu.findItem(R.id.action_show_previous_periods).isChecked());
                for (int i = 0; i < 200 && periodLayout(list, REPEATING_BUDGET).getVisibility() != View.VISIBLE; i++) {
                    idle();
                }
                assertEquals(View.VISIBLE, periodLayout(list, REPEATING_BUDGET).getVisibility());
            });
        }
    }

    @Test
    public void theSortDialogPreselectsAStoredEndDateAndPickingMostUsedStoresItAndReloadsInMostUsedOrder() {
        PreferenceManager.setBudgetSortEndDateEnabled(true);
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                BudgetMultiPanelViewPagerFragment fragment = openBudgets(activity);
                RecyclerView list = runningList(fragment);
                assertEquals(Arrays.asList(FIRST_ENDING_BUDGET, MOST_USED_BUDGET, REPEATING_BUDGET), budgetIds(list));
                toolbar(fragment).getMenu().performIdentifierAction(R.id.action_sort_items, 0);
                idle();
                AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
                assertNotNull(dialog);
                assertTrue(dialog.isShowing());
                assertEquals(1, dialog.getListView().getCheckedItemPosition());
                dialog.getListView().performItemClick(null, 0, 0);
                idle();
                assertFalse(dialog.isShowing());
                assertFalse(PreferenceManager.isBudgetSortEndDateEnabled());
                List<Long> expected = Arrays.asList(MOST_USED_BUDGET, FIRST_ENDING_BUDGET, REPEATING_BUDGET);
                for (int i = 0; i < 200 && !expected.equals(budgetIds(list)); i++) {
                    idle();
                }
                assertEquals(expected, budgetIds(list));
            });
        }
    }

    private static BudgetMultiPanelViewPagerFragment openBudgets(MainActivity activity) {
        Menu menu = ((NavigationView) activity.findViewById(R.id.navigation_view)).getMenu();
        for (int i = 0; i < menu.size(); i++) {
            if (activity.getString(R.string.menu_budget).equals(String.valueOf(menu.getItem(i).getTitle()))) {
                activity.onNavigationItemSelected(menu.getItem(i));
            }
        }
        activity.getSupportFragmentManager().executePendingTransactions();
        idle();
        return (BudgetMultiPanelViewPagerFragment) activity.getSupportFragmentManager()
                .findFragmentById(R.id.fragment_container);
    }

    private static Toolbar toolbar(BudgetMultiPanelViewPagerFragment fragment) {
        return fragment.requireView().findViewById(R.id.primary_toolbar);
    }

    private static void selectTab(BudgetMultiPanelViewPagerFragment fragment, int position) {
        ((TabLayout) fragment.requireView().findViewById(R.id.tab_layout)).getTabAt(position).select();
        idle();
    }

    private static RecyclerView runningList(BudgetMultiPanelViewPagerFragment fragment) {
        BudgetListFragment running = (BudgetListFragment) fragment.getChildFragmentManager()
                .findFragmentByTag("android:switcher:" + R.id.view_pager + ":0");
        RecyclerView list = ((AdvancedRecyclerView) running.requireView()).getRecyclerView();
        for (int i = 0; i < 200 && list.getAdapter().getItemCount() < 3; i++) {
            idle();
        }
        assertEquals(3, list.getAdapter().getItemCount());
        return list;
    }

    private static List<Long> budgetIds(RecyclerView list) {
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < list.getAdapter().getItemCount(); i++) {
            ids.add(list.getAdapter().getItemId(i));
        }
        return ids;
    }

    private static View periodLayout(RecyclerView list, long id) {
        View view = (View) list.getParent();
        view.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, 1080, 1920);
        RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(budgetIds(list).indexOf(id));
        assertNotNull(holder);
        return holder.itemView.findViewById(R.id.period_layout);
    }

    private void insertBudget(long id, String startDate, String endDate, String rule) {
        SplitLedger.database(mContext).execSQL("INSERT INTO wallets (wallet_id, wallet_name, wallet_icon, " +
                        "wallet_currency, wallet_count_in_total, uuid, last_edit, deleted) VALUES (?, ?, ?, " +
                        "'EUR', 1, ?, 1, 0)",
                new Object[] {id, "Wallet " + id, SplitLedger.ICON, "wallet-" + id});
        SplitLedger.database(mContext).execSQL("INSERT INTO budgets (budget_id, budget_type, " +
                        "budget_start_date, budget_end_date, budget_money, budget_currency, budget_rule, uuid, " +
                        "last_edit, deleted) VALUES (?, ?, ?, ?, 100000, 'EUR', ?, ?, 1, 0)",
                new Object[] {id, Contract.BudgetType.EXPENSES.getValue(), startDate, endDate, rule, "budget-" + id});
        SplitLedger.database(mContext).execSQL("INSERT INTO budget_wallets (_budget, _wallet, uuid, " +
                "last_edit, deleted) VALUES (?, ?, ?, 1, 0)", new Object[] {id, id, "bw-" + id + "-" + id});
    }

    private void insertTransaction(long wallet, long money, String date) {
        long id = mTransactionId++;
        SplitLedger.database(mContext).execSQL("INSERT INTO transactions (transaction_id, " +
                        "transaction_money, transaction_date, transaction_description, " +
                        "transaction_category, transaction_direction, transaction_type, transaction_wallet, " +
                        "transaction_confirmed, transaction_count_in_total, uuid, last_edit, deleted) VALUES " +
                        "(?, ?, ?, ?, ?, ?, ?, ?, 1, 1, ?, 1, 0)",
                new Object[] {id, money, date + " 00:00:00", "transaction-" + id, SplitLedger.GROCERIES,
                        Contract.Direction.EXPENSE, Contract.TransactionType.STANDARD, wallet, "transaction-" + id});
    }

    private static String month(int offset) {
        Calendar calendar = Calendar.getInstance();
        DateUtils.setTime(calendar, 0, 0, 0, 0);
        calendar.set(Calendar.DAY_OF_MONTH, 1);
        calendar.add(Calendar.MONTH, offset);
        return DateUtils.getSQLDateString(calendar.getTime());
    }

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idle();
        try {
            Thread.sleep(25);
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
    }
}
