package com.oriondev.moneywallet.storage.database;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.test.core.app.ApplicationProvider;

import com.oriondev.moneywallet.storage.database.backup.DefaultBackupExporter;
import com.oriondev.moneywallet.storage.database.backup.DefaultBackupImporter;
import com.oriondev.moneywallet.storage.preference.PreferenceManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.io.File;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
public class AddedCurrenciesRestoreTest {

    private static final String ADDED = "('MRU', 'SLE', 'SSP', 'STN', 'VES', 'XCG', 'ZWG')";

    private Context mContext;

    @Before
    public void setUp() {
        mContext = ApplicationProvider.getApplicationContext();
        PreferenceManager.initialize(mContext);
        TestDatabases.useFreshDatabase(mContext);
    }

    @After
    public void tearDown() {
        DataContentProvider.closeStagingDatabase();
    }

    @Test
    public void aBackupWithoutTheAddedCurrenciesRestoresWithThem() throws Exception {
        db().execSQL("DELETE FROM currencies WHERE currency_iso IN " + ADDED);
        assertEquals(157L, count("1"));

        exportAndRestore();

        assertEquals(164L, count("deleted = 0"));
        assertEquals(7L, count("currency_iso IN " + ADDED + " AND currency_decimals = 2 " +
                "AND deleted = 0 AND uuid = 'currency_' || currency_iso"));
    }

    @Test
    public void aCurrencyMadeByHandComesBackAsItWas() throws Exception {
        db().execSQL("DELETE FROM currencies WHERE currency_iso IN " + ADDED);
        db().execSQL("INSERT INTO currencies (currency_iso, currency_name, currency_symbol, " +
                "currency_decimals, currency_favourite, uuid, last_edit, deleted) " +
                "VALUES ('VES', 'Mine', 'B', 0, 1, 'currency_VES', 5, 0)");

        exportAndRestore();

        assertEquals(164L, count("1"));
        assertEquals(1L, count("currency_iso = 'VES' AND currency_name = 'Mine' " +
                "AND currency_symbol = 'B' AND currency_decimals = 0 AND currency_favourite = 1"));
    }

    @Test
    public void aBackupWithNoCurrencyIsLeftEmptyForTheDefaultSet() throws Exception {
        db().execSQL("DELETE FROM currencies");

        exportAndRestore();

        assertEquals(0L, count("1"));
    }

    private void exportAndRestore() throws Exception {
        File folder = new File(mContext.getCacheDir(), "added-currencies");
        assertTrue(folder.mkdirs() || folder.isDirectory());
        File backup = new File(mContext.getCacheDir(), "added-currencies.mwbx");
        new DefaultBackupExporter(mContext.getContentResolver(), backup, null).exportDatabase(folder);
        db().execSQL("DELETE FROM currencies");
        new DefaultBackupImporter(mContext, backup, null).importDatabase(folder);
    }

    private SQLiteDatabase db() {
        return SQLDatabase.getShared(mContext).getWritableDatabase();
    }

    private long count(String selection) {
        Cursor cursor = db().rawQuery("SELECT COUNT(*) FROM currencies WHERE " + selection, null);
        try {
            assertTrue(cursor.moveToFirst());
            return cursor.getLong(0);
        } finally {
            cursor.close();
        }
    }
}
