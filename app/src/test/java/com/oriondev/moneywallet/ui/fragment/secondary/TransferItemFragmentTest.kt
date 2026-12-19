package com.oriondev.moneywallet.ui.fragment.secondary

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.os.Looper
import android.text.TextUtils
import android.view.View
import android.widget.TextView

import androidx.fragment.app.FragmentActivity
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.database.TransferContentValuesBuilder
import com.oriondev.moneywallet.ui.activity.BackupListActivity
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateUtils
import com.oriondev.moneywallet.utils.MoneyFormatter

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.Date

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class TransferItemFragmentTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
    }

    private lateinit var mResolver: ContentResolver

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(context)
        mResolver = context.contentResolver
    }

    @Test
    fun aTransferInOneCurrencyShowsNeitherTheAmountReceivedNorTheRate() {
        val transferId = insertTransfer(insertWallet("Cash", "EUR"), 500L, insertWallet("Bank", "EUR"), 450L)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val view = showTransfer(activity, transferId)
                assertEquals(View.GONE, view.findViewById<View>(R.id.received_text_view).visibility)
                assertEquals(View.GONE, view.findViewById<View>(R.id.exchange_rate_text_view).visibility)
            }
        }
    }

    @Test
    fun aTransferAcrossCurrenciesShowsTheAmountReceivedAndTheRate() {
        val transferId = insertTransfer(insertWallet("Cash", "USD"), 10000L, insertWallet("Bank", "JPY"), 15231L)
        val usd: CurrencyUnit = CurrencyManager.getCurrency("USD")
        val jpy: CurrencyUnit = CurrencyManager.getCurrency("JPY")
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val view = showTransfer(activity, transferId)
                val received = view.findViewById<TextView>(R.id.received_text_view)
                val rate = view.findViewById<TextView>(R.id.exchange_rate_text_view)
                assertEquals(View.VISIBLE, received.visibility)
                assertEquals(MoneyFormatter.getInstance().getNotTintedString(jpy, 15231L,
                        MoneyFormatter.CurrencyMode.ALWAYS_SHOWN), received.text.toString())
                assertEquals(View.VISIBLE, rate.visibility)
                assertEquals("1 " + usd.symbolOrIso + " = 152.31 " + jpy.symbolOrIso, rate.text.toString())
            }
        }
    }

    @Test
    fun aSmallRateKeepsFourSignificantDigits() {
        val transferId = insertTransfer(insertWallet("Cash", "JPY"), 100000L, insertWallet("Bank", "USD"), 65656L)
        val usd: CurrencyUnit = CurrencyManager.getCurrency("USD")
        val jpy: CurrencyUnit = CurrencyManager.getCurrency("JPY")
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val rate = showTransfer(activity, transferId).findViewById<TextView>(R.id.exchange_rate_text_view)
                assertEquals(View.VISIBLE, rate.visibility)
                assertEquals("1 " + jpy.symbolOrIso + " = 0.006566 " + usd.symbolOrIso, rate.text.toString())
            }
        }
    }

    @Test
    fun nothingReceivedHidesTheRate() {
        val transferId = insertTransfer(insertWallet("Cash", "USD"), 10000L, insertWallet("Bank", "JPY"), 0L)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val view = showTransfer(activity, transferId)
                assertEquals(View.VISIBLE, view.findViewById<View>(R.id.received_text_view).visibility)
                assertEquals(View.GONE, view.findViewById<View>(R.id.exchange_rate_text_view).visibility)
            }
        }
    }

    @Test
    fun nothingSentHidesTheRate() {
        val transferId = insertTransfer(insertWallet("Cash", "USD"), 0L, insertWallet("Bank", "JPY"), 15231L)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val view = showTransfer(activity, transferId)
                assertEquals(View.VISIBLE, view.findViewById<View>(R.id.received_text_view).visibility)
                assertEquals(View.GONE, view.findViewById<View>(R.id.exchange_rate_text_view).visibility)
            }
        }
    }

    @Test
    fun aCurrencyTheAppDoesNotKnowShowsAQuestionMarkBeforeTheAmountReceived() {
        val eur: CurrencyUnit? = CurrencyManager.getCurrency("EUR")
        val cash = insertWallet("Cash", "ZZZ")
        val bank = insertWallet("Bank", "EUR")
        val toCash = insertTransfer(bank, 9000L, cash, 10000L)
        val toBank = insertTransfer(cash, 10000L, bank, 9000L)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                var received = showTransfer(activity, toCash).findViewById<TextView>(R.id.received_text_view)
                assertEquals("? 100.00", received.text.toString())
                received = showTransfer(activity, toBank).findViewById(R.id.received_text_view)
                assertEquals(MoneyFormatter.getInstance().getNotTintedString(eur, 9000L,
                        MoneyFormatter.CurrencyMode.ALWAYS_SHOWN), received.text.toString())
                assertFalse(received.text.toString(), received.text.toString().contains("?"))
            }
        }
    }

    @Test
    fun aCurrencyTheAppDoesNotKnowHidesTheRateAndShowsTheAmountReceived() {
        assertNull(CurrencyManager.getCurrency("ZZZ"))
        val cash = insertWallet("Cash", "ZZZ")
        val bank = insertWallet("Bank", "EUR")
        val transferIds = longArrayOf(insertTransfer(cash, 10000L, bank, 9000L), insertTransfer(bank, 9000L, cash, 10000L))
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                for (transferId in transferIds) {
                    val view = showTransfer(activity, transferId)
                    assertEquals(View.VISIBLE, view.findViewById<View>(R.id.received_text_view).visibility)
                    assertEquals(View.GONE, view.findViewById<View>(R.id.exchange_rate_text_view).visibility)
                }
            }
        }
    }

    @Test
    fun twoCurrenciesWithTheSameSymbolShowTheirIsoCodes() {
        val usd: CurrencyUnit = CurrencyManager.getCurrency("USD")
        val cad: CurrencyUnit = CurrencyManager.getCurrency("CAD")
        assertEquals(usd.symbolOrIso, cad.symbolOrIso)
        val transferId = insertTransfer(insertWallet("Cash", "USD"), 10000L, insertWallet("Bank", "CAD"), 13600L)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val view = showTransfer(activity, transferId)
                val received = view.findViewById<TextView>(R.id.received_text_view)
                val rate = view.findViewById<TextView>(R.id.exchange_rate_text_view)
                assertEquals(View.VISIBLE, rate.visibility)
                assertEquals(activity.getString(R.string.hint_exchange_rate_value, "USD", "1.36", "CAD"),
                        rate.text.toString())
                assertEquals(View.VISIBLE, received.visibility)
                assertTrue(received.text.toString(), received.text.toString().contains("CAD"))
                assertFalse(received.text.toString(), received.text.toString().contains("\$"))
            }
        }
    }

    @Test
    fun twoCurrenciesWithTheSameSymbolKeepTheirOwnDecimals() {
        val cny: CurrencyUnit = CurrencyManager.getCurrency("CNY")
        val jpy: CurrencyUnit = CurrencyManager.getCurrency("JPY")
        assertEquals(cny.symbolOrIso, jpy.symbolOrIso)
        assertEquals(2, cny.decimals)
        assertEquals(0, jpy.decimals)
        val transferId = insertTransfer(insertWallet("Cash", "CNY"), 10000L, insertWallet("Bank", "JPY"), 2000L)
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val view = showTransfer(activity, transferId)
                val received = view.findViewById<TextView>(R.id.received_text_view)
                val rate = view.findViewById<TextView>(R.id.exchange_rate_text_view)
                assertEquals(View.VISIBLE, rate.visibility)
                assertEquals(activity.getString(R.string.hint_exchange_rate_value, "CNY", "20.00", "JPY"),
                        rate.text.toString())
                assertEquals(View.VISIBLE, received.visibility)
                assertTrue(received.text.toString(), received.text.toString().contains("JPY"))
                assertFalse(received.text.toString(), received.text.toString().contains(jpy.symbolOrIso!!))
                assertEquals("JPY " + MoneyFormatter.getInstance().getNotTintedString(jpy, 2000L,
                        MoneyFormatter.CurrencyMode.ALWAYS_HIDDEN), received.text.toString())
            }
        }
    }

    private fun showTransfer(activity: FragmentActivity, transferId: Long): View {
        val fragment = TransferItemFragment()
        activity.supportFragmentManager
                .beginTransaction()
                .add(android.R.id.content, fragment)
                .commitNow()
        fragment.showItemId(transferId)
        idleMainLooper()
        val money = fragment.requireView().findViewById<TextView>(R.id.money_text_view)
        var i = 0
        while (i < 200 && TextUtils.isEmpty(money.text)) {
            idleMainLooper()
            try {
                Thread.sleep(25)
            } catch (e: InterruptedException) {
                throw AssertionError(e)
            }
            i++
        }
        assertFalse("the transfer never showed", TextUtils.isEmpty(money.text))
        return fragment.requireView()
    }

    private fun idleMainLooper() {
        shadowOf(Looper.getMainLooper()).idle()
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

    private fun insertTransfer(fromWalletId: Long, fromMoney: Long, toWalletId: Long, toMoney: Long): Long {
        val values = TransferContentValuesBuilder()
                .description("Move")
                .date(DateUtils.getSQLDateTimeString(Date()))
                .fromWalletId(fromWalletId)
                .toWalletId(toWalletId)
                .taxWalletId(fromWalletId)
                .fromMoney(fromMoney)
                .toMoney(toMoney)
                .taxMoney(0L)
                .note("")
                .confirmed(true)
                .countInTotal(true)
                .build()
        return ContentUris.parseId(mResolver.insert(DataContentProvider.CONTENT_TRANSFERS, values)!!)
    }
}
