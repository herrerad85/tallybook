package com.oriondev.moneywallet.ui.activity

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.database.Cursor
import android.os.Bundle
import android.os.Looper
import android.os.Parcel
import android.view.View
import android.widget.TextView

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.RecurrenceSetting
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.picker.CurrencyConverterPicker
import com.oriondev.moneywallet.picker.MoneyPicker
import com.oriondev.moneywallet.picker.RecurrencePicker
import com.oriondev.moneywallet.picker.WalletPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.SplitLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.testing.JalaliInTehran
import com.oriondev.moneywallet.ui.view.text.MaterialEditText
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.MoneyFormatter
import com.oriondev.moneywallet.utils.IconLoader
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowDialog
import org.robolectric.annotation.Config

import java.util.Date
import java.util.Locale

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf

/**
 * Opens the recurrent transfer editor on a stored recurrence, against the real content provider
 * over a fresh database. Wallet A is EUR with two decimals and wallet B is JPY with none, so 10000
 * (100.00 EUR) against 15000 yen is a rate of 150.
 */
@RunWith(RobolectricTestRunner::class)
class NewEditRecurrentTransferActivityTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"

        private const val DAY = 24L * 60L * 60L * 1000L

        private const val MONTHLY_31_JALALI = "RSCALE=PERSIAN;FREQ=MONTHLY;BYMONTHDAY=31;SKIP=BACKWARD;UNTIL=20260420"
    }

    private lateinit var mContext: Context
    private lateinit var mResolver: ContentResolver
    private var mWalletA = 0L
    private var mWalletB = 0L

    @Before
    fun setUp() {
        mContext = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(mContext)
        mResolver = mContext.contentResolver
        mWalletA = insertWallet("Cash", "EUR")
        mWalletB = insertWallet("Tokyo", "JPY")
    }

    @Test
    fun anEditedCrossScaleRecurrenceShowsTheRateLineWithAnAsciiArrow() {
        val recurrence = insertRecurrentTransfer(10000L, 15000L, mWalletA, mWalletB)
        ActivityScenario.launch<NewEditRecurrentTransferActivity>(editIntent(recurrence)).use { scenario ->
            scenario.onActivity { activity ->
                val rate = activity.findViewById<TextView>(R.id.exchange_rate_text_view)
                assertEquals(View.VISIBLE, rate.visibility)
                assertEquals(euroToYenRateLine(150.0), rate.text.toString())
                val yen = CurrencyManager.getCurrency("JPY")
                val converted = activity.findViewById<TextView>(R.id.secondary_money_text_view)
                assertEquals(yen.symbol + " " + MoneyFormatter.getInstance().getNotTintedString(yen,
                        15000L, MoneyFormatter.CurrencyMode.ALWAYS_HIDDEN), converted.text.toString())
            }
        }
    }

    @Test
    fun aRateLineFromACurrencyWithoutASymbolStartsWithItsIsoCode() {
        val francs = insertWallet("Douala", "XAF")
        val dollars = insertWallet("Dollars", "USD")
        val recurrence = insertRecurrentTransfer(1000L, 60000L, francs, dollars)
        ActivityScenario.launch<NewEditRecurrentTransferActivity>(editIntent(recurrence)).use { scenario ->
            scenario.onActivity { activity ->
                val rate = activity.findViewById<TextView>(R.id.exchange_rate_text_view)
                assertEquals(View.VISIBLE, rate.visibility)
                assertTrue(rate.text.toString().startsWith("XAF -> "))
                assertFalse(rate.text.toString().contains("null"))
            }
        }
    }

    @Test
    fun aRateLineToACurrencyWithoutASymbolNamesItByItsIsoCode() {
        val dollars = insertWallet("Dollars", "USD")
        val francs = insertWallet("Douala", "XAF")
        val recurrence = insertRecurrentTransfer(1000L, 6000L, dollars, francs)
        ActivityScenario.launch<NewEditRecurrentTransferActivity>(editIntent(recurrence)).use { scenario ->
            scenario.onActivity { activity ->
                val rate = activity.findViewById<TextView>(R.id.exchange_rate_text_view)
                assertEquals(View.VISIBLE, rate.visibility)
                assertTrue(rate.text.toString().startsWith("$ -> XAF: "))
                assertFalse(rate.text.toString().contains("null"))
            }
        }
    }

    @Test
    fun twoCurrenciesWithTheSameSymbolShowTheirIsoCodes() {
        assertEquals(CurrencyManager.getCurrency("USD").symbolOrIso,
                CurrencyManager.getCurrency("CAD").symbolOrIso)
        val dollars = insertWallet("Dollars", "USD")
        val loonies = insertWallet("Loonies", "CAD")
        val recurrence = insertRecurrentTransfer(10000L, 13600L, dollars, loonies)
        ActivityScenario.launch<NewEditRecurrentTransferActivity>(editIntent(recurrence)).use { scenario ->
            scenario.onActivity { activity ->
                val rate = activity.findViewById<TextView>(R.id.exchange_rate_text_view)
                val converted = activity.findViewById<TextView>(R.id.secondary_money_text_view)
                assertEquals(View.VISIBLE, rate.visibility)
                assertEquals(String.format(Locale.getDefault(), "%s -> %s: %.2f", "USD", "CAD", 1.36),
                        rate.text.toString())
                assertEquals(View.VISIBLE, converted.visibility)
                assertTrue(converted.text.toString(), converted.text.toString().startsWith("CAD "))
                assertFalse(converted.text.toString(), converted.text.toString().contains("$"))
            }
        }
    }

    @Test
    fun twoCurrenciesWithTheSameSymbolKeepTheirOwnDecimals() {
        val yen = CurrencyManager.getCurrency("JPY")
        assertEquals(CurrencyManager.getCurrency("CNY").symbolOrIso, yen.symbolOrIso)
        val yuan = insertWallet("Yuan", "CNY")
        val tokyo = insertWallet("Tokyo", "JPY")
        val recurrence = insertRecurrentTransfer(10000L, 2000L, yuan, tokyo)
        ActivityScenario.launch<NewEditRecurrentTransferActivity>(editIntent(recurrence)).use { scenario ->
            scenario.onActivity { activity ->
                val rate = activity.findViewById<TextView>(R.id.exchange_rate_text_view)
                val converted = activity.findViewById<TextView>(R.id.secondary_money_text_view)
                assertEquals(String.format(Locale.getDefault(), "%s -> %s: %.2f", "CNY", "JPY", 20.0),
                        rate.text.toString())
                assertEquals("JPY " + MoneyFormatter.getInstance().getNotTintedString(yen, 2000L,
                        MoneyFormatter.CurrencyMode.ALWAYS_HIDDEN), converted.text.toString())
            }
        }
    }

    @Test
    @Config(sdk = [33])
    fun aNewRecurrenceAsksForTheNotificationPermissionOnce() {
        ActivityScenario.launch<NewEditRecurrentTransferActivity>(newIntent()).use { scenario ->
            scenario.onActivity { activity ->
                val request = shadowOf(activity).lastRequestedPermission
                assertNotNull(request)
                assertEquals(1, request.requestedPermissions.size)
                assertEquals(Manifest.permission.POST_NOTIFICATIONS, request.requestedPermissions[0])
            }
        }
    }

    @Test
    @Config(sdk = [33])
    fun anEditedRecurrenceDoesNotAskForTheNotificationPermission() {
        val recurrence = insertRecurrentTransfer(10000L, 15000L, mWalletA, mWalletB)
        ActivityScenario.launch<NewEditRecurrentTransferActivity>(editIntent(recurrence)).use { scenario ->
            scenario.onActivity { activity -> assertNull(shadowOf(activity).lastRequestedPermission) }
        }
    }

    @Test
    @Config(sdk = [33])
    fun aRecreatedNewRecurrenceDoesNotAskAgain() {
        ActivityScenario.launch<NewEditRecurrentTransferActivity>(newIntent()).use { scenario ->
            scenario.onActivity { activity -> assertNotNull(shadowOf(activity).lastRequestedPermission) }
            scenario.recreate()
            scenario.onActivity { activity -> assertNull(shadowOf(activity).lastRequestedPermission) }
        }
    }

    @Test
    @Config(sdk = [32])
    fun aNewRecurrenceDoesNotAskBeforeAndroid13() {
        ActivityScenario.launch<NewEditRecurrentTransferActivity>(newIntent()).use { scenario ->
            scenario.onActivity { activity -> assertNull(shadowOf(activity).lastRequestedPermission) }
        }
    }

    @Test
    @Config(sdk = [33])
    fun aSecondNewRecurrenceDoesNotAskAgain() {
        ActivityScenario.launch<NewEditRecurrentTransferActivity>(newIntent()).use { scenario ->
            scenario.onActivity { activity -> assertNotNull(shadowOf(activity).lastRequestedPermission) }
        }
        ActivityScenario.launch<NewEditRecurrentTransferActivity>(newIntent()).use { scenario ->
            scenario.onActivity { activity -> assertNull(shadowOf(activity).lastRequestedPermission) }
        }
    }

    @Test
    fun aNewRecurrenceOnTheTotalWalletOpensOnAWalletNamedInLowercaseBeforeTheCapitalizedOnes() {
        insertWallet("Zed", "EUR")
        val apple = insertWallet("apple", "EUR")
        PreferenceManager.setCurrentWallet(mContext, PreferenceManager.TOTAL_WALLET_ID)
        ActivityScenario.launch<NewEditRecurrentTransferActivity>(newIntent()).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(apple, walletFromPicker(activity).getCurrentWallet()!!.getId())
            }
        }
    }

    @Test
    fun aCrossCurrencyRecurrenceWithNoStoredRateIsRefusedWithADialog() {
        PreferenceManager.setCurrentWallet(mContext, mWalletA)
        assertNull(CurrencyManager.getExchangeRate(CurrencyManager.getCurrency("EUR"),
                CurrencyManager.getCurrency("JPY")))
        val before = countRecurrences()
        ActivityScenario.launch<NewEditRecurrentTransferActivity>(newIntent()).use { scenario ->
            scenario.onActivity { activity ->
                walletToPicker(activity).onWalletSelected(Wallet(mWalletB, "Tokyo",
                        IconLoader.parse(ICON), CurrencyManager.getCurrency("JPY"), 0L, 0L))
                moneyPicker(activity).setMoney(10000L)
                save(activity)
                assertFalse(activity.isFinishing)
                val dialog = ShadowDialog.getLatestDialog() as AlertDialog?
                assertNotNull(dialog)
                val message = dialog!!.findViewById<TextView>(android.R.id.message)
                assertEquals(activity.getString(R.string.error_input_missing_exchange_rate),
                        message!!.text.toString())
            }
        }
        assertEquals(before, countRecurrences())
    }

    @Test
    fun switchingTheSourceToTheDestinationCurrencyWithNoStoredRateSavesTheSameAmount() {
        PreferenceManager.setCurrentWallet(mContext, mWalletA)
        val yen = CurrencyManager.getCurrency("JPY")
        assertNull(CurrencyManager.getExchangeRate(CurrencyManager.getCurrency("EUR"), yen))
        val osaka = insertWallet("Osaka", "JPY")
        val before = countRecurrences()
        ActivityScenario.launch<NewEditRecurrentTransferActivity>(newIntent()).use { scenario ->
            scenario.onActivity { activity ->
                walletToPicker(activity).onWalletSelected(Wallet(mWalletB, "Tokyo",
                        IconLoader.parse(ICON), yen, 0L, 0L))
                walletFromPicker(activity).onWalletSelected(Wallet(osaka, "Osaka",
                        IconLoader.parse(ICON), yen, 0L, 0L))
                moneyPicker(activity).setMoney(10000L)
                save(activity)
                assertNull(ShadowDialog.getLatestDialog())
                assertTrue(activity.isFinishing)
            }
        }
        assertEquals(before + 1, countRecurrences())
        val row = newestRecurrence()
        assertEquals(osaka, row.getLong(row.getColumnIndex(Contract.RecurrentTransfer.WALLET_FROM_ID)))
        assertEquals(mWalletB, row.getLong(row.getColumnIndex(Contract.RecurrentTransfer.WALLET_TO_ID)))
        assertEquals(10000L, row.getLong(row.getColumnIndex(Contract.RecurrentTransfer.MONEY_FROM)))
        assertEquals(10000L, row.getLong(row.getColumnIndex(Contract.RecurrentTransfer.MONEY_TO)))
        row.close()
    }

    @Test
    fun aRecurrenceWithNoSourceWalletShowsNoExchangeRateDialog() {
        archiveWallet(mWalletA)
        archiveWallet(mWalletB)
        val before = countRecurrences()
        ActivityScenario.launch<NewEditRecurrentTransferActivity>(newIntent()).use { scenario ->
            scenario.onActivity { activity ->
                assertFalse(walletFromPicker(activity).isSelected())
                walletToPicker(activity).onWalletSelected(Wallet(mWalletB, "Tokyo",
                        IconLoader.parse(ICON), CurrencyManager.getCurrency("JPY"), 0L, 0L))
                moneyPicker(activity).setMoney(10000L)
                save(activity)
                assertFalse(activity.isFinishing)
                assertNull(ShadowDialog.getLatestDialog())
                assertFalse(field(activity, R.id.wallet_from_edit_text).validate())
            }
        }
        assertEquals(before, countRecurrences())
    }

    @Test
    fun aRecurrenceWithNoDestinationWalletShowsNoExchangeRateDialog() {
        PreferenceManager.setCurrentWallet(mContext, mWalletA)
        val before = countRecurrences()
        ActivityScenario.launch<NewEditRecurrentTransferActivity>(newIntent()).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(mWalletA, walletFromPicker(activity).getCurrentWallet()!!.getId())
                assertFalse(walletToPicker(activity).isSelected())
                moneyPicker(activity).setMoney(10000L)
                save(activity)
                assertFalse(activity.isFinishing)
                assertNull(ShadowDialog.getLatestDialog())
                assertFalse(field(activity, R.id.wallet_to_edit_text).validate())
            }
        }
        assertEquals(before, countRecurrences())
    }

    @Test
    fun aCrossCurrencyRecurrenceWithARateSetInTheDialogIsSaved() {
        PreferenceManager.setCurrentWallet(mContext, mWalletA)
        val before = countRecurrences()
        ActivityScenario.launch<NewEditRecurrentTransferActivity>(newIntent()).use { scenario ->
            scenario.onActivity { activity ->
                walletToPicker(activity).onWalletSelected(Wallet(mWalletB, "Tokyo",
                        IconLoader.parse(ICON), CurrencyManager.getCurrency("JPY"), 0L, 0L))
                converterPicker(activity).onExchangeRateChanged(0.5)
                moneyPicker(activity).setMoney(10000L)
                save(activity)
                assertNull(ShadowDialog.getLatestDialog())
                assertTrue(activity.isFinishing)
            }
        }
        assertEquals(before + 1, countRecurrences())
        val row = newestRecurrence()
        assertEquals(mWalletA, row.getLong(row.getColumnIndex(Contract.RecurrentTransfer.WALLET_FROM_ID)))
        assertEquals(mWalletB, row.getLong(row.getColumnIndex(Contract.RecurrentTransfer.WALLET_TO_ID)))
        assertEquals(10000L, row.getLong(row.getColumnIndex(Contract.RecurrentTransfer.MONEY_FROM)))
        assertEquals((10000L / 100L) / 2L, row.getLong(row.getColumnIndex(Contract.RecurrentTransfer.MONEY_TO)))
        row.close()
    }

    @Test
    fun switchingTheSourceToTheDestinationCurrencyDropsATypedRate() {
        PreferenceManager.setCurrentWallet(mContext, mWalletA)
        val yen = CurrencyManager.getCurrency("JPY")
        val osaka = insertWallet("Osaka", "JPY")
        val before = countRecurrences()
        ActivityScenario.launch<NewEditRecurrentTransferActivity>(newIntent()).use { scenario ->
            scenario.onActivity { activity ->
                walletToPicker(activity).onWalletSelected(Wallet(mWalletB, "Tokyo",
                        IconLoader.parse(ICON), yen, 0L, 0L))
                converterPicker(activity).onExchangeRateChanged(0.5)
                walletFromPicker(activity).onWalletSelected(Wallet(osaka, "Osaka",
                        IconLoader.parse(ICON), yen, 0L, 0L))
                moneyPicker(activity).setMoney(10000L)
                save(activity)
                assertNull(ShadowDialog.getLatestDialog())
                assertTrue(activity.isFinishing)
            }
        }
        assertEquals(before + 1, countRecurrences())
        val row = newestRecurrence()
        assertEquals(osaka, row.getLong(row.getColumnIndex(Contract.RecurrentTransfer.WALLET_FROM_ID)))
        assertEquals(10000L, row.getLong(row.getColumnIndex(Contract.RecurrentTransfer.MONEY_FROM)))
        assertEquals(10000L, row.getLong(row.getColumnIndex(Contract.RecurrentTransfer.MONEY_TO)))
        row.close()
    }

    @Test
    fun aProcessDeathOnAnEditedRecurrenceKeepsARateThatNoStoredRateMatches() {
        PreferenceManager.setCurrentWallet(mContext, mWalletA)
        assertNull(CurrencyManager.getExchangeRate(CurrencyManager.getCurrency("USD"),
                CurrencyManager.getCurrency("JPY")))
        val dollars = insertWallet("Dollars", "USD")
        val recurrence = insertRecurrentTransfer(10000L, 5000L, dollars, mWalletB)
        val before = countRecurrences()
        val intent = editIntent(recurrence)
        val opened = Robolectric.buildActivity(NewEditRecurrentTransferActivity::class.java, intent).setup()
        afterProcessDeath(opened, intent).use { restored ->
            val activity = restored.get()
            save(activity)
            assertNull(ShadowDialog.getLatestDialog())
            assertTrue(activity.isFinishing)
        }
        assertEquals(before, countRecurrences())
        val row = newestRecurrence()
        assertEquals(dollars, row.getLong(row.getColumnIndex(Contract.RecurrentTransfer.WALLET_FROM_ID)))
        assertEquals(10000L, row.getLong(row.getColumnIndex(Contract.RecurrentTransfer.MONEY_FROM)))
        assertEquals(5000L, row.getLong(row.getColumnIndex(Contract.RecurrentTransfer.MONEY_TO)))
        row.close()
    }

    private fun insertWallet(name: String, currency: String): Long {
        val values = ContentValues()
        values.put(Contract.Wallet.NAME, name)
        values.put(Contract.Wallet.ICON, ICON)
        values.put(Contract.Wallet.CURRENCY, currency)
        values.put(Contract.Wallet.START_MONEY, 0L)
        values.put(Contract.Wallet.COUNT_IN_TOTAL, true)
        values.put(Contract.Wallet.ARCHIVED, false)
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_WALLETS, values)!!)
    }

    // the start date is ahead, so the insert writes no occurrence into the transfer table
    private fun insertRecurrentTransfer(moneyFrom: Long, moneyTo: Long, from: Long, to: Long): Long {
        val values = ContentValues()
        values.put(Contract.RecurrentTransfer.DESCRIPTION, "Rent share")
        values.put(Contract.RecurrentTransfer.WALLET_FROM_ID, from)
        values.put(Contract.RecurrentTransfer.WALLET_TO_ID, to)
        values.put(Contract.RecurrentTransfer.MONEY_FROM, moneyFrom)
        values.put(Contract.RecurrentTransfer.MONEY_TO, moneyTo)
        values.put(Contract.RecurrentTransfer.MONEY_TAX, 0L)
        values.put(Contract.RecurrentTransfer.NOTE, "Recurrence note")
        values.put(Contract.RecurrentTransfer.CONFIRMED, true)
        values.put(Contract.RecurrentTransfer.COUNT_IN_TOTAL, true)
        values.put(Contract.RecurrentTransfer.START_DATE,
                DateUtils.getSQLDateString(Date(System.currentTimeMillis() + 30L * DAY)))
        values.put(Contract.RecurrentTransfer.RULE, "FREQ=MONTHLY")
        return ContentUris.parseId(
                mResolver.insert(DataContentProvider.CONTENT_RECURRENT_TRANSFERS, values)!!)
    }

    private fun archiveWallet(walletId: Long) {
        val values = ContentValues()
        values.put(Contract.Wallet.ARCHIVED, true)
        mResolver.update(ContentUris.withAppendedId(DataContentProvider.CONTENT_WALLETS, walletId),
                values, null, null)
    }

    private fun newIntent(): Intent {
        val intent = Intent(ApplicationProvider.getApplicationContext(),
                NewEditRecurrentTransferActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)
        return intent
    }

    private fun editIntent(recurrenceId: Long): Intent {
        val intent = Intent(ApplicationProvider.getApplicationContext(),
                NewEditRecurrentTransferActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.EDIT_ITEM)
        intent.putExtra(NewEditItemActivity.ID, recurrenceId)
        return intent
    }

    private fun euroToYenRateLine(rate: Double): String {
        return String.format(Locale.getDefault(), "%s -> %s: %.2f",
                CurrencyManager.getCurrency("EUR").symbol,
                CurrencyManager.getCurrency("JPY").symbol, rate)
    }

    private fun moneyPicker(activity: NewEditRecurrentTransferActivity): MoneyPicker {
        return activity.supportFragmentManager
                .findFragmentByTag("NewEditRecurrentTransferActivity::Tag::MoneyPicker") as MoneyPicker
    }

    private fun walletToPicker(activity: NewEditRecurrentTransferActivity): WalletPicker {
        return activity.supportFragmentManager
                .findFragmentByTag("NewEditRecurrentTransferActivity::Tag::WalletToPicker") as WalletPicker
    }

    private fun walletFromPicker(activity: NewEditRecurrentTransferActivity): WalletPicker {
        return activity.supportFragmentManager
                .findFragmentByTag("NewEditRecurrentTransferActivity::Tag::WalletFromPicker") as WalletPicker
    }

    private fun converterPicker(activity: NewEditRecurrentTransferActivity): CurrencyConverterPicker {
        return activity.supportFragmentManager
                .findFragmentByTag("NewEditRecurrentTransferActivity::Tag::ConverterPicker") as CurrencyConverterPicker
    }

    private fun field(activity: NewEditRecurrentTransferActivity, viewId: Int): MaterialEditText {
        return activity.findViewById(viewId)
    }

    private fun save(activity: NewEditRecurrentTransferActivity) {
        val toolbar = activity.findViewById<Toolbar>(R.id.primary_toolbar)
        toolbar.menu.performIdentifierAction(R.id.action_save_changes, 0)
    }

    private fun countRecurrences(): Int {
        val cursor = mResolver.query(DataContentProvider.CONTENT_RECURRENT_TRANSFERS,
                arrayOf(Contract.RecurrentTransfer.ID), null, null, null)
        val count = cursor!!.count
        cursor.close()
        return count
    }

    private fun newestRecurrence(): Cursor {
        val cursor = mResolver.query(DataContentProvider.CONTENT_RECURRENT_TRANSFERS,
                arrayOf(Contract.RecurrentTransfer.WALLET_FROM_ID, Contract.RecurrentTransfer.WALLET_TO_ID,
                        Contract.RecurrentTransfer.MONEY_FROM, Contract.RecurrentTransfer.MONEY_TO),
                null, null, Contract.RecurrentTransfer.ID + " DESC")
        assertTrue(cursor!!.moveToFirst())
        return cursor
    }

    private fun afterProcessDeath(
            controller: ActivityController<NewEditRecurrentTransferActivity>, intent: Intent): ActivityController<NewEditRecurrentTransferActivity> {
        val state = Bundle()
        controller.pause().saveInstanceState(state).stop().destroy()
        return Robolectric.buildActivity(NewEditRecurrentTransferActivity::class.java, intent).setup(throughAParcel(state))
    }

    private fun throughAParcel(state: Bundle): Bundle {
        val parcel = Parcel.obtain()
        try {
            state.writeToParcel(parcel, 0)
            parcel.setDataPosition(0)
            val copy = Bundle.CREATOR.createFromParcel(parcel)
            copy.classLoader = NewEditRecurrentTransferActivityTest::class.java.classLoader
            return copy
        } finally {
            parcel.recycle()
        }
    }

    @Test
    fun anEditOfTheAmountKeepsAGregorianRepeatWithTheJalaliCalendarChosen() {
        JalaliInTehran.run {
            assertAnEditOfTheAmountKeeps("FREQ=MONTHLY;BYMONTHDAY=22;UNTIL=20260422", "2026-02-22", "2026-03-22")
        }
    }

    @Test
    fun anEditOfTheAmountKeepsAJalaliRepeatWithTheGregorianCalendarChosen() {
        assertAnEditOfTheAmountKeeps(MONTHLY_31_JALALI, "2026-02-19", "2026-03-20")
    }

    @Test
    fun okInTheRepeatDialogMovesARepeatToTheCalendarChosen() {
        val recurrence = insertStartedRepeat(MONTHLY_31_JALALI, "2026-02-19", "2026-03-20")
        ActivityScenario.launch<NewEditRecurrentTransferActivity>(editIntent(recurrence)).use { scenario ->
            scenario.onActivity { activity ->
                pressInTheRepeatDialog(recurrencePicker(activity), DialogInterface.BUTTON_POSITIVE)
                saveChanges(activity)
            }
        }
        assertEquals(listOf("1000", "FREQ=MONTHLY;BYMONTHDAY=22;UNTIL=20260420", "2025-09-22", "2026-02-19", null),
                storedRepeat(recurrence))
    }

    @Test
    fun cancelInTheRepeatDialogAfterARotationKeepsTheRepeat() {
        JalaliInTehran.run {
            val rule = "FREQ=MONTHLY;BYMONTHDAY=22;UNTIL=20260422"
            val recurrence = insertStartedRepeat(rule, "2026-02-22", "2026-03-22")
            ActivityScenario.launch<NewEditRecurrentTransferActivity>(editIntent(recurrence)).use { scenario ->
                scenario.onActivity { activity ->
                    recurrencePicker(activity).showPicker()
                    shadowOf(Looper.getMainLooper()).idle()
                }
                scenario.recreate()
                shadowOf(Looper.getMainLooper()).idle()
                scenario.onActivity { activity ->
                    (ShadowDialog.getLatestDialog() as AlertDialog).getButton(DialogInterface.BUTTON_NEGATIVE).performClick()
                    shadowOf(Looper.getMainLooper()).idle()
                    saveChanges(activity)
                }
            }
            assertEquals(listOf("1000", rule, "2025-09-22", "2026-02-22", "2026-03-22"), storedRepeat(recurrence))
        }
    }

    @Test
    fun aMarkedRuleThatNamesNoDayOpens() {
        val recurrence = insertStartedRepeat(MONTHLY_31_JALALI, "2026-02-19", "2026-03-20")
        SplitLedger.database(ApplicationProvider.getApplicationContext()).execSQL(
                "UPDATE recurrent_transfers SET recurrent_transfer_rule = 'RSCALE=PERSIAN;FREQ=MONTHLY'")
        ActivityScenario.launch<NewEditRecurrentTransferActivity>(editIntent(recurrence)).use { scenario ->
            scenario.onActivity { activity -> assertEquals(RecurrenceSetting.TYPE_DAILY,
                    recurrencePicker(activity).getCurrentSettings()!!.getType()) }
        }
    }

    private fun assertAnEditOfTheAmountKeeps(rule: String, lastOccurrence: String, nextOccurrence: String) {
        val recurrence = insertStartedRepeat(rule, lastOccurrence, nextOccurrence)
        ActivityScenario.launch<NewEditRecurrentTransferActivity>(editIntent(recurrence)).use { scenario ->
            scenario.onActivity { activity ->
                moneyPicker(activity).setMoney(2000L)
                saveChanges(activity)
            }
        }
        assertEquals(listOf("2000", rule, "2025-09-22", lastOccurrence, nextOccurrence), storedRepeat(recurrence))
    }

    private fun insertStartedRepeat(rule: String, lastOccurrence: String, nextOccurrence: String): Long {
        val values = ContentValues()
        values.put(Contract.RecurrentTransfer.DESCRIPTION, "Rent share")
        values.put(Contract.RecurrentTransfer.WALLET_FROM_ID, mWalletA)
        values.put(Contract.RecurrentTransfer.WALLET_TO_ID, insertWallet("Bank", "EUR"))
        values.put(Contract.RecurrentTransfer.MONEY_FROM, 1000L)
        values.put(Contract.RecurrentTransfer.MONEY_TO, 1000L)
        values.put(Contract.RecurrentTransfer.MONEY_TAX, 0L)
        values.put(Contract.RecurrentTransfer.CONFIRMED, true)
        values.put(Contract.RecurrentTransfer.COUNT_IN_TOTAL, true)
        values.put(Contract.RecurrentTransfer.START_DATE, "2025-09-22")
        values.put(Contract.RecurrentTransfer.RULE, rule)
        val uri = mResolver.insert(DataContentProvider.CONTENT_RECURRENT_TRANSFERS, values)
        val occurrences = ContentValues()
        occurrences.put(Contract.RecurrentTransfer.LAST_OCCURRENCE, lastOccurrence)
        occurrences.put(Contract.RecurrentTransfer.NEXT_OCCURRENCE, nextOccurrence)
        assertEquals(1, mResolver.update(uri!!, occurrences, null, null))
        return ContentUris.parseId(uri)
    }

    private fun storedRepeat(recurrence: Long): List<String?> {
        val projection = arrayOf(Contract.RecurrentTransfer.MONEY_FROM, Contract.RecurrentTransfer.RULE,
                Contract.RecurrentTransfer.START_DATE, Contract.RecurrentTransfer.LAST_OCCURRENCE,
                Contract.RecurrentTransfer.NEXT_OCCURRENCE)
        val uri = ContentUris.withAppendedId(DataContentProvider.CONTENT_RECURRENT_TRANSFERS, recurrence)
        mResolver.query(uri, projection, null, null, null)!!.use { cursor ->
            assertTrue(cursor.moveToFirst())
            return listOf(cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getString(3), cursor.getString(4))
        }
    }

    private fun recurrencePicker(activity: NewEditRecurrentTransferActivity): RecurrencePicker {
        return activity.supportFragmentManager
                .findFragmentByTag("NewEditRecurrentTransferActivity::Tag::RecurrencePicker") as RecurrencePicker
    }

    private fun pressInTheRepeatDialog(picker: RecurrencePicker, button: Int) {
        picker.showPicker()
        shadowOf(Looper.getMainLooper()).idle()
        (ShadowDialog.getLatestDialog() as AlertDialog).getButton(button).performClick()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun saveChanges(activity: NewEditRecurrentTransferActivity) {
        val toolbar = activity.findViewById<Toolbar>(R.id.primary_toolbar)
        toolbar.menu.performIdentifierAction(R.id.action_save_changes, 0)
        assertTrue(activity.isFinishing)
    }
}
