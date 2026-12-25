package com.oriondev.moneywallet.ui.activity;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Looper;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.Toolbar;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;

import com.oriondev.moneywallet.R;
import com.oriondev.moneywallet.model.RecurrenceSetting;
import com.oriondev.moneywallet.picker.MoneyPicker;
import com.oriondev.moneywallet.picker.RecurrencePicker;
import com.oriondev.moneywallet.storage.database.Contract;
import com.oriondev.moneywallet.storage.database.DataContentProvider;
import com.oriondev.moneywallet.storage.database.SplitLedger;
import com.oriondev.moneywallet.storage.database.TestDatabases;
import com.oriondev.moneywallet.testing.JalaliInTehran;
import com.oriondev.moneywallet.utils.DateUtils;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowActivity;
import org.robolectric.shadows.ShadowDialog;

import java.util.Arrays;
import java.util.Date;
import java.util.List;

import kotlin.Unit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

/**
 * Opens the recurrent transaction editor against the real content provider over a fresh database,
 * the same way the transfer editor test does.
 */
@RunWith(RobolectricTestRunner.class)
public class NewEditRecurrentTransactionActivityTest {

    private static final String ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}";

    private static final long DAY = 24L * 60L * 60L * 1000L;

    private static final String MONTHLY_31_JALALI = "RSCALE=PERSIAN;FREQ=MONTHLY;BYMONTHDAY=31;SKIP=BACKWARD;UNTIL=20260420";

    private ContentResolver mResolver;
    private long mWallet;
    private long mCategory;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        TestDatabases.useFreshDatabase(context);
        mResolver = context.getContentResolver();
        mWallet = insertWallet("Cash");
        mCategory = insertCategory("Groceries");
    }

    @Test
    @Config(sdk = 33)
    public void aNewRecurrenceAsksForTheNotificationPermissionOnce() {
        try (ActivityScenario<NewEditRecurrentTransactionActivity> scenario = ActivityScenario.launch(newIntent())) {
            scenario.onActivity(activity -> {
                ShadowActivity.PermissionsRequest request = shadowOf(activity).getLastRequestedPermission();
                assertNotNull(request);
                assertEquals(1, request.requestedPermissions.length);
                assertEquals(Manifest.permission.POST_NOTIFICATIONS, request.requestedPermissions[0]);
            });
        }
    }

    @Test
    @Config(sdk = 33)
    public void anEditedRecurrenceDoesNotAskForTheNotificationPermission() {
        long recurrence = insertRecurrentTransaction();
        try (ActivityScenario<NewEditRecurrentTransactionActivity> scenario = ActivityScenario.launch(editIntent(recurrence))) {
            scenario.onActivity(activity -> assertNull(shadowOf(activity).getLastRequestedPermission()));
        }
    }

    @Test
    @Config(sdk = 33)
    public void aRecreatedNewRecurrenceDoesNotAskAgain() {
        try (ActivityScenario<NewEditRecurrentTransactionActivity> scenario = ActivityScenario.launch(newIntent())) {
            scenario.onActivity(activity -> assertNotNull(shadowOf(activity).getLastRequestedPermission()));
            scenario.recreate();
            scenario.onActivity(activity -> assertNull(shadowOf(activity).getLastRequestedPermission()));
        }
    }

    @Test
    @Config(sdk = 32)
    public void aNewRecurrenceDoesNotAskBeforeAndroid13() {
        try (ActivityScenario<NewEditRecurrentTransactionActivity> scenario = ActivityScenario.launch(newIntent())) {
            scenario.onActivity(activity -> assertNull(shadowOf(activity).getLastRequestedPermission()));
        }
    }

    @Test
    @Config(sdk = 33)
    public void aSecondNewRecurrenceDoesNotAskAgain() {
        try (ActivityScenario<NewEditRecurrentTransactionActivity> scenario = ActivityScenario.launch(newIntent())) {
            scenario.onActivity(activity -> assertNotNull(shadowOf(activity).getLastRequestedPermission()));
        }
        try (ActivityScenario<NewEditRecurrentTransactionActivity> scenario = ActivityScenario.launch(newIntent())) {
            scenario.onActivity(activity -> assertNull(shadowOf(activity).getLastRequestedPermission()));
        }
    }

    private long insertWallet(String name) {
        ContentValues values = new ContentValues();
        values.put(Contract.Wallet.NAME, name);
        values.put(Contract.Wallet.ICON, ICON);
        values.put(Contract.Wallet.CURRENCY, "EUR");
        values.put(Contract.Wallet.START_MONEY, 0L);
        values.put(Contract.Wallet.COUNT_IN_TOTAL, true);
        values.put(Contract.Wallet.ARCHIVED, false);
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_WALLETS, values));
    }

    private long insertCategory(String name) {
        ContentValues values = new ContentValues();
        values.put(Contract.Category.NAME, name);
        values.put(Contract.Category.ICON, ICON);
        values.put(Contract.Category.TYPE, Contract.CategoryType.EXPENSE.getValue());
        values.put(Contract.Category.SHOW_REPORT, true);
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_CATEGORIES, values));
    }

    // the start date is ahead, so the insert writes no occurrence into the transaction table
    private long insertRecurrentTransaction() {
        ContentValues values = new ContentValues();
        values.put(Contract.RecurrentTransaction.MONEY, 1000L);
        values.put(Contract.RecurrentTransaction.DESCRIPTION, "Rent");
        values.put(Contract.RecurrentTransaction.CATEGORY_ID, mCategory);
        values.put(Contract.RecurrentTransaction.DIRECTION, Contract.Direction.EXPENSE);
        values.put(Contract.RecurrentTransaction.WALLET_ID, mWallet);
        values.put(Contract.RecurrentTransaction.CONFIRMED, true);
        values.put(Contract.RecurrentTransaction.COUNT_IN_TOTAL, true);
        values.put(Contract.RecurrentTransaction.START_DATE,
                DateUtils.getSQLDateString(new Date(System.currentTimeMillis() + 30L * DAY)));
        values.put(Contract.RecurrentTransaction.RULE, "FREQ=MONTHLY");
        return ContentUris.parseId(
                mResolver.insert(DataContentProvider.CONTENT_RECURRENT_TRANSACTIONS, values));
    }

    private static Intent newIntent() {
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(),
                NewEditRecurrentTransactionActivity.class);
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM);
        return intent;
    }

    private static Intent editIntent(long recurrenceId) {
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(),
                NewEditRecurrentTransactionActivity.class);
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.EDIT_ITEM);
        intent.putExtra(NewEditItemActivity.ID, recurrenceId);
        return intent;
    }

    @Test
    public void anEditOfTheAmountKeepsAGregorianRepeatWithTheJalaliCalendarChosen() {
        JalaliInTehran.INSTANCE.run(() -> {
            assertAnEditOfTheAmountKeeps("FREQ=MONTHLY;BYMONTHDAY=22;UNTIL=20260422", "2026-02-22", "2026-03-22");
            return Unit.INSTANCE;
        });
    }

    @Test
    public void anEditOfTheAmountKeepsAJalaliRepeatWithTheGregorianCalendarChosen() {
        assertAnEditOfTheAmountKeeps(MONTHLY_31_JALALI, "2026-02-19", "2026-03-20");
    }

    @Test
    public void okInTheRepeatDialogMovesARepeatToTheCalendarChosen() {
        long recurrence = insertStartedRepeat(MONTHLY_31_JALALI, "2026-02-19", "2026-03-20");
        try (ActivityScenario<NewEditRecurrentTransactionActivity> scenario = ActivityScenario.launch(editIntent(recurrence))) {
            scenario.onActivity(activity -> {
                pressInTheRepeatDialog(recurrencePicker(activity), DialogInterface.BUTTON_POSITIVE);
                saveChanges(activity);
            });
        }
        assertEquals(Arrays.asList("1000", "FREQ=MONTHLY;BYMONTHDAY=22;UNTIL=20260420", "2025-09-22", "2026-02-19", null),
                storedRepeat(recurrence));
    }

    @Test
    public void cancelInTheRepeatDialogAfterARotationKeepsTheRepeat() {
        JalaliInTehran.INSTANCE.run(() -> {
            String rule = "FREQ=MONTHLY;BYMONTHDAY=22;UNTIL=20260422";
            long recurrence = insertStartedRepeat(rule, "2026-02-22", "2026-03-22");
            try (ActivityScenario<NewEditRecurrentTransactionActivity> scenario = ActivityScenario.launch(editIntent(recurrence))) {
                scenario.onActivity(activity -> {
                    recurrencePicker(activity).showPicker();
                    shadowOf(Looper.getMainLooper()).idle();
                });
                scenario.recreate();
                shadowOf(Looper.getMainLooper()).idle();
                scenario.onActivity(activity -> {
                    ((AlertDialog) ShadowDialog.getLatestDialog()).getButton(DialogInterface.BUTTON_NEGATIVE).performClick();
                    shadowOf(Looper.getMainLooper()).idle();
                    saveChanges(activity);
                });
            }
            assertEquals(Arrays.asList("1000", rule, "2025-09-22", "2026-02-22", "2026-03-22"), storedRepeat(recurrence));
            return Unit.INSTANCE;
        });
    }

    @Test
    public void aMarkedRuleThatNamesNoDayOpens() {
        long recurrence = insertStartedRepeat(MONTHLY_31_JALALI, "2026-02-19", "2026-03-20");
        SplitLedger.database(ApplicationProvider.getApplicationContext()).execSQL(
                "UPDATE recurrent_transactions SET recurrent_transaction_rule = 'RSCALE=PERSIAN;FREQ=MONTHLY'");
        try (ActivityScenario<NewEditRecurrentTransactionActivity> scenario = ActivityScenario.launch(editIntent(recurrence))) {
            scenario.onActivity(activity -> assertEquals(RecurrenceSetting.TYPE_DAILY,
                    recurrencePicker(activity).getCurrentSettings().getType()));
        }
    }

    private void assertAnEditOfTheAmountKeeps(String rule, String lastOccurrence, String nextOccurrence) {
        long recurrence = insertStartedRepeat(rule, lastOccurrence, nextOccurrence);
        try (ActivityScenario<NewEditRecurrentTransactionActivity> scenario = ActivityScenario.launch(editIntent(recurrence))) {
            scenario.onActivity(activity -> {
                ((MoneyPicker) activity.getSupportFragmentManager()
                        .findFragmentByTag("NewEditRecurrentTransactionActivity::Tag::MoneyPicker")).setMoney(2000L);
                saveChanges(activity);
            });
        }
        assertEquals(Arrays.asList("2000", rule, "2025-09-22", lastOccurrence, nextOccurrence), storedRepeat(recurrence));
    }

    private long insertStartedRepeat(String rule, String lastOccurrence, String nextOccurrence) {
        ContentValues values = new ContentValues();
        values.put(Contract.RecurrentTransaction.MONEY, 1000L);
        values.put(Contract.RecurrentTransaction.DESCRIPTION, "Rent");
        values.put(Contract.RecurrentTransaction.CATEGORY_ID, mCategory);
        values.put(Contract.RecurrentTransaction.DIRECTION, Contract.Direction.EXPENSE);
        values.put(Contract.RecurrentTransaction.WALLET_ID, mWallet);
        values.put(Contract.RecurrentTransaction.CONFIRMED, true);
        values.put(Contract.RecurrentTransaction.COUNT_IN_TOTAL, true);
        values.put(Contract.RecurrentTransaction.START_DATE, "2025-09-22");
        values.put(Contract.RecurrentTransaction.RULE, rule);
        Uri uri = mResolver.insert(DataContentProvider.CONTENT_RECURRENT_TRANSACTIONS, values);
        ContentValues occurrences = new ContentValues();
        occurrences.put(Contract.RecurrentTransaction.LAST_OCCURRENCE, lastOccurrence);
        occurrences.put(Contract.RecurrentTransaction.NEXT_OCCURRENCE, nextOccurrence);
        assertEquals(1, mResolver.update(uri, occurrences, null, null));
        return ContentUris.parseId(uri);
    }

    private List<String> storedRepeat(long recurrence) {
        String[] projection = new String[] {Contract.RecurrentTransaction.MONEY, Contract.RecurrentTransaction.RULE,
                Contract.RecurrentTransaction.START_DATE, Contract.RecurrentTransaction.LAST_OCCURRENCE,
                Contract.RecurrentTransaction.NEXT_OCCURRENCE};
        Uri uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_RECURRENT_TRANSACTIONS, recurrence);
        try (Cursor cursor = mResolver.query(uri, projection, null, null, null)) {
            assertTrue(cursor.moveToFirst());
            return Arrays.asList(cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getString(3), cursor.getString(4));
        }
    }

    private static RecurrencePicker recurrencePicker(NewEditRecurrentTransactionActivity activity) {
        return (RecurrencePicker) activity.getSupportFragmentManager()
                .findFragmentByTag("NewEditRecurrentTransactionActivity::Tag::RecurrencePicker");
    }

    private static void pressInTheRepeatDialog(RecurrencePicker picker, int button) {
        picker.showPicker();
        shadowOf(Looper.getMainLooper()).idle();
        ((AlertDialog) ShadowDialog.getLatestDialog()).getButton(button).performClick();
        shadowOf(Looper.getMainLooper()).idle();
    }

    private static void saveChanges(NewEditRecurrentTransactionActivity activity) {
        Toolbar toolbar = activity.findViewById(R.id.primary_toolbar);
        toolbar.getMenu().performIdentifierAction(R.id.action_save_changes, 0);
        assertTrue(activity.isFinishing());
    }
}
