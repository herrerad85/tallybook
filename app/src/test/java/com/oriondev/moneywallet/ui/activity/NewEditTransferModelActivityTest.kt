package com.oriondev.moneywallet.ui.activity

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.os.Bundle
import android.os.Parcel
import android.view.View
import android.widget.TextView

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.picker.CurrencyConverterPicker
import com.oriondev.moneywallet.picker.MoneyPicker
import com.oriondev.moneywallet.picker.WalletPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.view.text.MaterialEditText
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.MoneyFormatter
import com.oriondev.moneywallet.utils.IconLoader

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowDialog

import java.util.Locale

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

/**
 * Opens the transfer model editor on a stored model, against the real content provider over a
 * fresh database. Wallet A is EUR with two decimals and wallet B is JPY with none, so 10000
 * (100.00 EUR) against 15000 yen is a rate of 150.
 */
@RunWith(RobolectricTestRunner::class)
class NewEditTransferModelActivityTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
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
    fun anEditedCrossScaleModelShowsTheRateLineWithAnAsciiArrow() {
        val model = insertModel(10000L, 15000L, mWalletA, mWalletB)
        ActivityScenario.launch<NewEditTransferModelActivity>(editIntent(model)).use { scenario ->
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
        val model = insertModel(1000L, 60000L, francs, dollars)
        ActivityScenario.launch<NewEditTransferModelActivity>(editIntent(model)).use { scenario ->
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
        val model = insertModel(1000L, 6000L, dollars, francs)
        ActivityScenario.launch<NewEditTransferModelActivity>(editIntent(model)).use { scenario ->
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
        val model = insertModel(10000L, 13600L, dollars, loonies)
        ActivityScenario.launch<NewEditTransferModelActivity>(editIntent(model)).use { scenario ->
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
        val model = insertModel(10000L, 2000L, yuan, tokyo)
        ActivityScenario.launch<NewEditTransferModelActivity>(editIntent(model)).use { scenario ->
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
    fun aCrossCurrencyModelWithNoStoredRateIsRefusedWithADialog() {
        PreferenceManager.setCurrentWallet(mContext, mWalletA)
        assertNull(CurrencyManager.getExchangeRate(CurrencyManager.getCurrency("EUR"),
                CurrencyManager.getCurrency("JPY")))
        val before = countModels()
        ActivityScenario.launch<NewEditTransferModelActivity>(newIntent()).use { scenario ->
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
        assertEquals(before, countModels())
    }

    @Test
    fun switchingTheSourceToTheDestinationCurrencyWithNoStoredRateSavesTheSameAmount() {
        PreferenceManager.setCurrentWallet(mContext, mWalletA)
        val yen = CurrencyManager.getCurrency("JPY")
        assertNull(CurrencyManager.getExchangeRate(CurrencyManager.getCurrency("EUR"), yen))
        val osaka = insertWallet("Osaka", "JPY")
        val before = countModels()
        ActivityScenario.launch<NewEditTransferModelActivity>(newIntent()).use { scenario ->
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
        assertEquals(before + 1, countModels())
        val row = newestModel()
        assertEquals(osaka, row.getLong(row.getColumnIndex(Contract.TransferModel.WALLET_FROM_ID)))
        assertEquals(mWalletB, row.getLong(row.getColumnIndex(Contract.TransferModel.WALLET_TO_ID)))
        assertEquals(10000L, row.getLong(row.getColumnIndex(Contract.TransferModel.MONEY_FROM)))
        assertEquals(10000L, row.getLong(row.getColumnIndex(Contract.TransferModel.MONEY_TO)))
        row.close()
    }

    @Test
    fun aModelWithNoSourceWalletShowsNoExchangeRateDialog() {
        archiveWallet(mWalletA)
        archiveWallet(mWalletB)
        val before = countModels()
        ActivityScenario.launch<NewEditTransferModelActivity>(newIntent()).use { scenario ->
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
        assertEquals(before, countModels())
    }

    @Test
    fun aNewModelOnTheTotalWalletOpensOnAWalletNamedInLowercaseBeforeTheCapitalizedOnes() {
        insertWallet("Zed", "EUR")
        val apple = insertWallet("apple", "EUR")
        PreferenceManager.setCurrentWallet(mContext, PreferenceManager.TOTAL_WALLET_ID)
        ActivityScenario.launch<NewEditTransferModelActivity>(newIntent()).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(apple, walletFromPicker(activity).getCurrentWallet()!!.getId())
            }
        }
    }

    @Test
    fun aModelWithNoDestinationWalletShowsNoExchangeRateDialog() {
        PreferenceManager.setCurrentWallet(mContext, mWalletA)
        val before = countModels()
        ActivityScenario.launch<NewEditTransferModelActivity>(newIntent()).use { scenario ->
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
        assertEquals(before, countModels())
    }

    @Test
    fun aCrossCurrencyModelWithARateSetInTheDialogIsSaved() {
        PreferenceManager.setCurrentWallet(mContext, mWalletA)
        val before = countModels()
        ActivityScenario.launch<NewEditTransferModelActivity>(newIntent()).use { scenario ->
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
        assertEquals(before + 1, countModels())
        val row = newestModel()
        assertEquals(mWalletA, row.getLong(row.getColumnIndex(Contract.TransferModel.WALLET_FROM_ID)))
        assertEquals(mWalletB, row.getLong(row.getColumnIndex(Contract.TransferModel.WALLET_TO_ID)))
        assertEquals(10000L, row.getLong(row.getColumnIndex(Contract.TransferModel.MONEY_FROM)))
        assertEquals((10000L / 100L) / 2L, row.getLong(row.getColumnIndex(Contract.TransferModel.MONEY_TO)))
        row.close()
    }

    @Test
    fun switchingTheSourceToTheDestinationCurrencyDropsATypedRate() {
        PreferenceManager.setCurrentWallet(mContext, mWalletA)
        val yen = CurrencyManager.getCurrency("JPY")
        val osaka = insertWallet("Osaka", "JPY")
        val before = countModels()
        ActivityScenario.launch<NewEditTransferModelActivity>(newIntent()).use { scenario ->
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
        assertEquals(before + 1, countModels())
        val row = newestModel()
        assertEquals(osaka, row.getLong(row.getColumnIndex(Contract.TransferModel.WALLET_FROM_ID)))
        assertEquals(10000L, row.getLong(row.getColumnIndex(Contract.TransferModel.MONEY_FROM)))
        assertEquals(10000L, row.getLong(row.getColumnIndex(Contract.TransferModel.MONEY_TO)))
        row.close()
    }

    @Test
    fun aProcessDeathOnAnEditedModelKeepsARateThatNoStoredRateMatches() {
        PreferenceManager.setCurrentWallet(mContext, mWalletA)
        assertNull(CurrencyManager.getExchangeRate(CurrencyManager.getCurrency("USD"),
                CurrencyManager.getCurrency("JPY")))
        val dollars = insertWallet("Dollars", "USD")
        val model = insertModel(10000L, 5000L, dollars, mWalletB)
        val before = countModels()
        val intent = editIntent(model)
        val opened = Robolectric.buildActivity(NewEditTransferModelActivity::class.java, intent).setup()
        afterProcessDeath(opened, intent).use { restored ->
            val activity = restored.get()
            save(activity)
            assertNull(ShadowDialog.getLatestDialog())
            assertTrue(activity.isFinishing)
        }
        assertEquals(before, countModels())
        val row = newestModel()
        assertEquals(dollars, row.getLong(row.getColumnIndex(Contract.TransferModel.WALLET_FROM_ID)))
        assertEquals(10000L, row.getLong(row.getColumnIndex(Contract.TransferModel.MONEY_FROM)))
        assertEquals(5000L, row.getLong(row.getColumnIndex(Contract.TransferModel.MONEY_TO)))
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

    private fun insertModel(moneyFrom: Long, moneyTo: Long, from: Long, to: Long): Long {
        val values = ContentValues()
        values.put(Contract.TransferModel.DESCRIPTION, "Rent share")
        values.put(Contract.TransferModel.WALLET_FROM_ID, from)
        values.put(Contract.TransferModel.WALLET_TO_ID, to)
        values.put(Contract.TransferModel.MONEY_FROM, moneyFrom)
        values.put(Contract.TransferModel.MONEY_TO, moneyTo)
        values.put(Contract.TransferModel.MONEY_TAX, 0L)
        values.put(Contract.TransferModel.NOTE, "Template note")
        values.put(Contract.TransferModel.CONFIRMED, true)
        values.put(Contract.TransferModel.COUNT_IN_TOTAL, true)
        return ContentUris.parseId(
                mResolver.insert(DataContentProvider.CONTENT_TRANSFER_MODELS, values)!!)
    }

    private fun archiveWallet(walletId: Long) {
        val values = ContentValues()
        values.put(Contract.Wallet.ARCHIVED, true)
        mResolver.update(ContentUris.withAppendedId(DataContentProvider.CONTENT_WALLETS, walletId),
                values, null, null)
    }

    private fun newIntent(): Intent {
        val intent = Intent(ApplicationProvider.getApplicationContext(),
                NewEditTransferModelActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM)
        return intent
    }

    private fun editIntent(modelId: Long): Intent {
        val intent = Intent(ApplicationProvider.getApplicationContext(),
                NewEditTransferModelActivity::class.java)
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.EDIT_ITEM)
        intent.putExtra(NewEditItemActivity.ID, modelId)
        return intent
    }

    private fun euroToYenRateLine(rate: Double): String {
        return String.format(Locale.getDefault(), "%s -> %s: %.2f",
                CurrencyManager.getCurrency("EUR").symbol,
                CurrencyManager.getCurrency("JPY").symbol, rate)
    }

    private fun moneyPicker(activity: NewEditTransferModelActivity): MoneyPicker {
        return activity.supportFragmentManager
                .findFragmentByTag("NewEditTransferModelActivity::Tag::MoneyPicker") as MoneyPicker
    }

    private fun walletToPicker(activity: NewEditTransferModelActivity): WalletPicker {
        return activity.supportFragmentManager
                .findFragmentByTag("NewEditTransferModelActivity::Tag::WalletToPicker") as WalletPicker
    }

    private fun walletFromPicker(activity: NewEditTransferModelActivity): WalletPicker {
        return activity.supportFragmentManager
                .findFragmentByTag("NewEditTransferModelActivity::Tag::WalletFromPicker") as WalletPicker
    }

    private fun converterPicker(activity: NewEditTransferModelActivity): CurrencyConverterPicker {
        return activity.supportFragmentManager
                .findFragmentByTag("NewEditTransferModelActivity::Tag::ConverterPicker") as CurrencyConverterPicker
    }

    private fun field(activity: NewEditTransferModelActivity, viewId: Int): MaterialEditText {
        return activity.findViewById(viewId)
    }

    private fun save(activity: NewEditTransferModelActivity) {
        val toolbar = activity.findViewById<Toolbar>(R.id.primary_toolbar)
        toolbar.menu.performIdentifierAction(R.id.action_save_changes, 0)
    }

    private fun countModels(): Int {
        val cursor = mResolver.query(DataContentProvider.CONTENT_TRANSFER_MODELS,
                arrayOf(Contract.TransferModel.ID), null, null, null)
        val count = cursor!!.count
        cursor.close()
        return count
    }

    private fun newestModel(): Cursor {
        val cursor = mResolver.query(DataContentProvider.CONTENT_TRANSFER_MODELS,
                arrayOf(Contract.TransferModel.WALLET_FROM_ID, Contract.TransferModel.WALLET_TO_ID,
                        Contract.TransferModel.MONEY_FROM, Contract.TransferModel.MONEY_TO),
                null, null, Contract.TransferModel.ID + " DESC")
        assertTrue(cursor!!.moveToFirst())
        return cursor
    }

    private fun afterProcessDeath(
            controller: ActivityController<NewEditTransferModelActivity>, intent: Intent): ActivityController<NewEditTransferModelActivity> {
        val state = Bundle()
        controller.pause().saveInstanceState(state).stop().destroy()
        return Robolectric.buildActivity(NewEditTransferModelActivity::class.java, intent).setup(throughAParcel(state))
    }

    private fun throughAParcel(state: Bundle): Bundle {
        val parcel = Parcel.obtain()
        try {
            state.writeToParcel(parcel, 0)
            parcel.setDataPosition(0)
            val copy = Bundle.CREATOR.createFromParcel(parcel)
            copy.classLoader = NewEditTransferModelActivityTest::class.java.classLoader
            return copy
        } finally {
            parcel.recycle()
        }
    }
}
