package com.oriondev.moneywallet.ui.fragment.multipanel;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;

import androidx.fragment.app.Fragment;
import androidx.loader.app.LoaderManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;

import com.oriondev.moneywallet.R;
import com.oriondev.moneywallet.storage.database.Contract;
import com.oriondev.moneywallet.storage.database.DataContentProvider;
import com.oriondev.moneywallet.storage.database.TestDatabases;
import com.oriondev.moneywallet.storage.preference.PreferenceManager;
import com.oriondev.moneywallet.storage.wrapper.TransactionHeaderCursor;
import com.oriondev.moneywallet.ui.activity.CalendarActivity;
import com.oriondev.moneywallet.ui.activity.NewEditTransactionActivity;
import com.oriondev.moneywallet.ui.adapter.recycler.TransactionCursorAdapter;
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView;
import com.oriondev.moneywallet.ui.view.calendar.TimelineView;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.Calendar;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
public class CalendarScreenTest {

    private static final String ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}";

    private static final String DAY = "0:2019-03-15 00:00:00";

    @After
    public void clearTheStoredPeriods() {
        PreferenceManager.setCollapsedPeriods(Collections.<String>emptySet());
    }

    @Test
    public void aDayWithTransactionsShowsItsHeaderFirstThenItsTransactions() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext());
        insertIncomeAndExpense();
        try (ActivityScenario<CalendarActivity> scenario = ActivityScenario.launch(CalendarActivity.class)) {
            scenario.onActivity(activity -> {
                showTheDay(activity);
                TransactionCursorAdapter adapter = adapter(activity);
                assertEquals(3, adapter.getItemCount());
                assertEquals(TransactionHeaderCursor.TYPE_HEADER, adapter.getItemViewType(0));
                assertEquals(TransactionHeaderCursor.TYPE_ITEM, adapter.getItemViewType(1));
                assertEquals(TransactionHeaderCursor.TYPE_ITEM, adapter.getItemViewType(2));
                View header = row(activity, 0);
                assertEquals("March 15, 2019", text(header, R.id.left_text_view));
                assertEquals("€ 30.00", text(header, R.id.right_text_view));
                assertEquals("€ 50.00", text(header, R.id.income_text_view));
                assertEquals("€ 20.00", text(header, R.id.expense_text_view));
                Cursor cursor = adapter.getCursor();
                cursor.moveToPosition(0);
                assertEquals("2019-03-15 00:00:00", cursor.getString(
                        cursor.getColumnIndex(TransactionHeaderCursor.COLUMN_HEADER_START_DATE)));
                assertEquals("2019-03-15 23:59:59", cursor.getString(
                        cursor.getColumnIndex(TransactionHeaderCursor.COLUMN_HEADER_END_DATE)));
            });
        }
    }

    @Test
    public void aDayFoldedOnTheMainListStillShowsItsTransactions() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext());
        insertIncomeAndExpense();
        PreferenceManager.setCollapsedPeriods(Collections.singleton(DAY));
        try (ActivityScenario<CalendarActivity> scenario = ActivityScenario.launch(CalendarActivity.class)) {
            scenario.onActivity(activity -> {
                showTheDay(activity);
                TransactionCursorAdapter adapter = adapter(activity);
                assertEquals(3, adapter.getItemCount());
                assertEquals(TransactionHeaderCursor.TYPE_ITEM, adapter.getItemViewType(1));
                assertEquals(TransactionHeaderCursor.TYPE_ITEM, adapter.getItemViewType(2));
                assertEquals(View.GONE, row(activity, 0).findViewById(R.id.period_toggle_image_view).getVisibility());
            });
        }
    }

    @Test
    public void aDayWithNoTransactionsShowsTheEmptyText() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext());
        insertIncomeAndExpense();
        try (ActivityScenario<CalendarActivity> scenario = ActivityScenario.launch(CalendarActivity.class)) {
            scenario.onActivity(activity -> {
                awaitTheList(activity);
                AdvancedRecyclerView list = activity.findViewById(R.id.advanced_recycler_view);
                assertEquals(0, adapter(activity).getItemCount());
                assertEquals(View.GONE, list.getRecyclerView().getVisibility());
                assertEquals(View.VISIBLE, list.getTextView().getVisibility());
                assertEquals("No transaction found", list.getTextView().getText().toString());
            });
        }
    }

    private static CalendarMultiPanelFragment calendar(CalendarActivity activity) {
        for (Fragment fragment : activity.getSupportFragmentManager().getFragments()) {
            if (fragment instanceof CalendarMultiPanelFragment) {
                return (CalendarMultiPanelFragment) fragment;
            }
        }
        throw new AssertionError("no calendar fragment");
    }

    private static TransactionCursorAdapter adapter(CalendarActivity activity) {
        AdvancedRecyclerView list = activity.findViewById(R.id.advanced_recycler_view);
        return (TransactionCursorAdapter) list.getRecyclerView().getAdapter();
    }

    private static void showTheDay(CalendarActivity activity) {
        ((TimelineView) activity.findViewById(R.id.timeline_view)).setSelectedDate(2019, Calendar.MARCH, 15);
        awaitTheList(activity);
    }

    private static void awaitTheList(CalendarActivity activity) {
        LoaderManager loaders = LoaderManager.getInstance(calendar(activity));
        for (int i = 0; i < 200 && loaders.hasRunningLoaders(); i++) {
            shadowOf(Looper.getMainLooper()).idle();
            try {
                Thread.sleep(25);
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
        }
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse("a load is still running", loaders.hasRunningLoaders());
    }

    private static View row(CalendarActivity activity, int position) {
        RecyclerView recyclerView = ((AdvancedRecyclerView) activity.findViewById(R.id.advanced_recycler_view)).getRecyclerView();
        recyclerView.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        recyclerView.layout(0, 0, 1080, 1920);
        RecyclerView.ViewHolder holder = recyclerView.findViewHolderForAdapterPosition(position);
        assertNotNull("nothing was laid out at position " + position, holder);
        return holder.itemView;
    }

    private static String text(View row, int id) {
        return ((TextView) row.findViewById(id)).getText().toString();
    }

    private static void insertIncomeAndExpense() {
        Context context = ApplicationProvider.getApplicationContext();
        ContentResolver resolver = context.getContentResolver();
        ContentValues wallet = new ContentValues();
        wallet.put(Contract.Wallet.NAME, "Euro");
        wallet.put(Contract.Wallet.ICON, ICON);
        wallet.put(Contract.Wallet.CURRENCY, "EUR");
        wallet.put(Contract.Wallet.START_MONEY, 0L);
        wallet.put(Contract.Wallet.COUNT_IN_TOTAL, true);
        wallet.put(Contract.Wallet.ARCHIVED, false);
        long walletId = ContentUris.parseId(resolver.insert(DataContentProvider.CONTENT_WALLETS, wallet));
        PreferenceManager.setCurrentWallet(context, PreferenceManager.TOTAL_WALLET_ID);
        insertTransaction(resolver, walletId, Contract.CategoryType.INCOME, Contract.Direction.INCOME, 5000L, "2019-03-15 12:00:00");
        insertTransaction(resolver, walletId, Contract.CategoryType.EXPENSE, Contract.Direction.EXPENSE, 2000L, "2019-03-15 09:00:00");
    }

    private static void insertTransaction(ContentResolver resolver, long walletId, Contract.CategoryType type, int direction, long money, String date) {
        ContentValues category = new ContentValues();
        category.put(Contract.Category.NAME, "Misc");
        category.put(Contract.Category.ICON, ICON);
        category.put(Contract.Category.TYPE, type.getValue());
        category.put(Contract.Category.SHOW_REPORT, true);
        long categoryId = ContentUris.parseId(resolver.insert(DataContentProvider.CONTENT_CATEGORIES, category));
        ContentValues values = new ContentValues();
        values.put(Contract.Transaction.MONEY, money);
        values.put(Contract.Transaction.DATE, date);
        values.put(Contract.Transaction.DESCRIPTION, "Description");
        values.put(Contract.Transaction.CATEGORY_ID, categoryId);
        values.put(Contract.Transaction.DIRECTION, direction);
        values.put(Contract.Transaction.TYPE, NewEditTransactionActivity.TYPE_STANDARD);
        values.put(Contract.Transaction.WALLET_ID, walletId);
        values.put(Contract.Transaction.CONFIRMED, true);
        values.put(Contract.Transaction.COUNT_IN_TOTAL, true);
        resolver.insert(DataContentProvider.CONTENT_TRANSACTIONS, values);
    }
}
