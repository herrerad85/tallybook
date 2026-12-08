package com.oriondev.moneywallet.ui.activity

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.google.android.material.navigation.NavigationView
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.broadcast.LocalAction
import com.oriondev.moneywallet.model.Money
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.MoneyFormatter

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
class MainCurrencyTotalDrawerTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
        private val TOTAL_ITEM = MainActivity.ID_WALLET_FIRST + PreferenceManager.TOTAL_WALLET_ID.toInt()
    }

    private lateinit var context: Context
    private lateinit var resolver: ContentResolver

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(context)
        resolver = context.contentResolver
        forgetStoredRates()
        PreferenceManager.setMainCurrency(context, null)
        PreferenceManager.setCurrentWallet(context, PreferenceManager.TOTAL_WALLET_ID)
        PreferenceManager.setHiddenDrawerEntries(emptySet())
    }

    @After
    fun tearDown() {
        forgetStoredRates()
    }

    @Test
    fun withNoMainCurrencyTheTotalShowsEachCurrencyAsBefore() {
        insertWallet("Cash", 0, 1000L, "EUR")
        insertWallet("Bank", 1, 500L, "USD")
        onDrawer { activity ->
            val perCurrency = euroTenAndDollarsFive()
            assertEquals(rowText(perCurrency), totalRow(activity))
            assertEquals(headerText(perCurrency), headerMoney(activity))
            assertEquals(View.GONE, missingRateLine(activity).visibility)
        }
    }

    @Test
    fun withDollarsAsMainCurrencyAndBothRatesCachedTheTotalIsOneDollarFigure() {
        insertWallet("Cash", 0, 1000L, "EUR")
        insertWallet("Bank", 1, 500L, "USD")
        cacheEuroAndDollarRates()
        PreferenceManager.setMainCurrency(context, "USD")
        onDrawer { activity ->
            val tenEurosAtTwoPlusFiveDollars = 2000L + 500L
            val converted = Money("USD", tenEurosAtTwoPlusFiveDollars)
            assertEquals(rowText(converted), totalRow(activity))
            assertEquals(headerText(converted), headerMoney(activity))
            assertEquals(View.GONE, missingRateLine(activity).visibility)
        }
    }

    @Test
    fun aYenWalletWithNoYenRateKeepsEachCurrencyAndTheHeaderNamesTheMissingRate() {
        insertWallets(withYen = true)
        cacheEuroAndDollarRates()
        PreferenceManager.setMainCurrency(context, "USD")
        onDrawer { activity ->
            val perCurrency = euroTenAndDollarsFive()
            perCurrency.addMoney("JPY", 1500L)
            assertEquals(headerText(perCurrency), headerMoney(activity))
            assertEquals(View.VISIBLE, missingRateLine(activity).visibility)
            assertEquals("No exchange rate for JPY", missingRateLine(activity).text.toString())
            assertEquals(rowText(perCurrency), totalRow(activity))
        }
    }

    @Test
    fun theMissingRateLineIsHiddenWhileAnotherWalletIsTheCurrentOne() {
        val euros = insertWallets(withYen = true)
        cacheEuroAndDollarRates()
        PreferenceManager.setMainCurrency(context, "USD")
        PreferenceManager.setCurrentWallet(context, euros)
        onDrawer { activity ->
            assertEquals("Cash", headerName(activity))
            assertEquals(View.GONE, missingRateLine(activity).visibility)
        }
    }

    @Test
    fun theConvertedTotalCountsAnArchivedWalletInTheTotalAndLeavesOutOneThatIsNot() {
        insertWallet("Cash", 0, 1000L, "EUR")
        insertWallet("Bank", 1, 500L, "USD")
        insertWallet("Old", 2, 300L, "USD", countInTotal = true, archived = true)
        insertWallet("Aside", 3, 9900L, "EUR", countInTotal = false, archived = false)
        cacheEuroAndDollarRates()
        PreferenceManager.setMainCurrency(context, "USD")
        onDrawer { activity ->
            val twentyPlusFivePlusThreeArchived = 2000L + 500L + 300L
            assertEquals(headerText(Money("USD", twentyPlusFivePlusThreeArchived)), headerMoney(activity))
        }
    }

    @Test
    fun aStoredMainCurrencyTheTableDoesNotKnowLeavesTheTotalAsBefore() {
        insertWallet("Cash", 0, 1000L, "EUR")
        insertWallet("Bank", 1, 500L, "USD")
        cacheEuroAndDollarRates()
        assertNull(CurrencyManager.getCurrency("XYZ"))
        PreferenceManager.setMainCurrency(context, "XYZ")
        onDrawer { activity ->
            val perCurrency = euroTenAndDollarsFive()
            assertEquals(rowText(perCurrency), totalRow(activity))
            assertEquals(headerText(perCurrency), headerMoney(activity))
            assertEquals(View.GONE, missingRateLine(activity).visibility)
        }
    }

    @Test
    fun aRateUpdateThatBringsTheYenRateTurnsTheTotalIntoOneDollarFigure() {
        insertWallets(withYen = true)
        cacheEuroAndDollarRates()
        PreferenceManager.setMainCurrency(context, "USD")
        onDrawer { activity ->
            assertEquals(View.VISIBLE, missingRateLine(activity).visibility)
            CurrencyManager.getExchangeRateCache().setExchangeRate("JPY", 100.0, System.currentTimeMillis())
            LocalBroadcastManager.getInstance(activity).sendBroadcast(Intent(LocalAction.ACTION_EXCHANGE_RATES_UPDATED))
            val twentyPlusFivePlusFifteenFromYen = 2000L + 500L + 1500L
            awaitHeaderMoney(activity, headerText(Money("USD", twentyPlusFivePlusFifteenFromYen)))
            assertEquals(rowText(Money("USD", twentyPlusFivePlusFifteenFromYen)), totalRow(activity))
            assertEquals(View.GONE, missingRateLine(activity).visibility)
        }
    }

    @Test
    fun storingAMainCurrencyTurnsTheOpenDrawerTotalIntoOneFigureWithoutRecreatingTheScreen() {
        insertWallet("Cash", 0, 1000L, "EUR")
        insertWallet("Bank", 1, 500L, "USD")
        cacheEuroAndDollarRates()
        onDrawer { activity ->
            assertEquals(headerText(euroTenAndDollarsFive()), headerMoney(activity))
            PreferenceManager.setMainCurrency(activity, "USD")
            val tenEurosAtTwoPlusFiveDollars = 2000L + 500L
            awaitHeaderMoney(activity, headerText(Money("USD", tenEurosAtTwoPlusFiveDollars)))
            assertEquals(rowText(Money("USD", tenEurosAtTwoPlusFiveDollars)), totalRow(activity))
        }
    }

    @Test
    fun aGroupRowStillShowsEachCurrencyUnderAMainCurrency() {
        insertWallet("Cash", 0, 1000L, "EUR", group = "Pocket")
        insertWallet("Bank", 1, 500L, "USD", group = "Pocket")
        cacheEuroAndDollarRates()
        PreferenceManager.setMainCurrency(context, "USD")
        onDrawer { activity ->
            val tenEurosAtTwoPlusFiveDollars = 2000L + 500L
            assertEquals(rowText(Money("USD", tenEurosAtTwoPlusFiveDollars)), totalRow(activity))
            val subtotal = Money()
            subtotal.addMoney(Money("EUR", 1000L))
            subtotal.addMoney(Money("USD", 500L))
            assertEquals(rowText(subtotal), groupRow(activity, "Pocket"))
        }
    }

    @Test
    fun aYenWalletHoldingNothingWithNoYenRateStillGivesOneDollarFigure() {
        insertWallet("Cash", 0, 1000L, "EUR")
        insertWallet("Bank", 1, 500L, "USD")
        insertWallet("Yen", 2, 0L, "JPY")
        cacheEuroAndDollarRates()
        PreferenceManager.setMainCurrency(context, "USD")
        onDrawer { activity ->
            val tenEurosAtTwoPlusFiveDollars = 2000L + 500L
            val converted = Money("USD", tenEurosAtTwoPlusFiveDollars)
            assertEquals(rowText(converted), totalRow(activity))
            assertEquals(headerText(converted), headerMoney(activity))
            assertEquals(View.GONE, missingRateLine(activity).visibility)
        }
    }

    @Test
    fun aMainCurrencyWithNoCachedRateIsTheOneTheHeaderNames() {
        insertWallets(withYen = false)
        cacheEuroAndDollarRates()
        assertNotNull(CurrencyManager.getCurrency("GBP"))
        PreferenceManager.setMainCurrency(context, "GBP")
        onDrawer { activity ->
            val perCurrency = euroTenAndDollarsFive()
            assertEquals(headerText(perCurrency), headerMoney(activity))
            assertEquals(rowText(perCurrency), totalRow(activity))
            assertEquals(View.VISIBLE, missingRateLine(activity).visibility)
            assertEquals("No exchange rate for GBP", missingRateLine(activity).text.toString())
        }
    }

    @Test
    fun aMainCurrencyCachedAtARateOfZeroIsTheOneTheHeaderNames() {
        insertWallets(withYen = false)
        cacheEuroAndDollarRates()
        CurrencyManager.getExchangeRateCache().setExchangeRate("GBP", 0.0, System.currentTimeMillis())
        PreferenceManager.setMainCurrency(context, "GBP")
        onDrawer { activity ->
            val perCurrency = euroTenAndDollarsFive()
            assertEquals(headerText(perCurrency), headerMoney(activity))
            assertEquals(rowText(perCurrency), totalRow(activity))
            assertEquals(View.VISIBLE, missingRateLine(activity).visibility)
            assertEquals("No exchange rate for GBP", missingRateLine(activity).text.toString())
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun theMissingRateLineSitsUnderTheWalletBlockAndMovesNothingInsideIt() {
        insertWallets(withYen = true)
        cacheEuroAndDollarRates()
        PreferenceManager.setMainCurrency(context, "USD")
        onDrawer { activity ->
            val header = activity.findViewById<ViewGroup>(R.id.navigation_drawer_header)
            val block = header.getChildAt(0)
            val icon = activity.findViewById<View>(R.id.wallet_icon_image_view)
            val name = activity.findViewById<View>(R.id.wallet_name_text_view)
            val line = missingRateLine(activity)
            assertEquals(View.VISIBLE, line.visibility)
            layOut(header)
            assertSame(header, line.parent)
            assertTrue("the line starts at ${line.top}, above the block bottom ${block.bottom}", line.top >= block.bottom)
            val iconShown = offset(header, icon)
            val nameShown = offset(header, name)
            CurrencyManager.getExchangeRateCache().setExchangeRate("JPY", 100.0, System.currentTimeMillis())
            LocalBroadcastManager.getInstance(activity).sendBroadcast(Intent(LocalAction.ACTION_EXCHANGE_RATES_UPDATED))
            for (i in 0 until 200) {
                if (line.visibility == View.GONE) {
                    break
                }
                idle()
            }
            assertEquals(View.GONE, line.visibility)
            layOut(header)
            assertEquals(iconShown, offset(header, icon))
            assertEquals(nameShown, offset(header, name))
            val blockHeight = Math.round(148 * activity.resources.displayMetrics.density)
            assertEquals(blockHeight, block.height)
            assertEquals(blockHeight + header.paddingTop, header.height)
        }
    }

    private fun layOut(header: View) {
        val width = Math.round(320 * header.resources.displayMetrics.density)
        header.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        header.layout(0, 0, header.measuredWidth, header.measuredHeight)
    }

    private fun offset(header: View, view: View): Pair<Int, Int> {
        var left = 0
        var top = 0
        var current = view
        while (current !== header) {
            left += current.left
            top += current.top
            current = current.parent as View
        }
        return Pair(left, top)
    }

    private fun onDrawer(check: (MainActivity) -> Unit) {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                awaitWallets(activity)
                check(activity)
            }
        }
    }

    private fun euroTenAndDollarsFive(): Money {
        val money = Money()
        money.addMoney("EUR", 1000L)
        money.addMoney("USD", 500L)
        return money
    }

    private fun cacheEuroAndDollarRates() {
        CurrencyManager.getExchangeRateCache().setExchangeRate("USD", 1.0, System.currentTimeMillis())
        CurrencyManager.getExchangeRateCache().setExchangeRate("EUR", 0.5, System.currentTimeMillis())
    }

    private fun insertWallets(withYen: Boolean): Long {
        val euros = insertWallet("Cash", 0, 1000L, "EUR")
        insertWallet("Bank", 1, 500L, "USD")
        if (withYen) {
            insertWallet("Yen", 2, 1500L, "JPY")
        }
        return euros
    }

    private fun insertWallet(name: String, index: Int, startMoney: Long, currency: String,
                             countInTotal: Boolean = true, archived: Boolean = false, group: String? = null): Long {
        val values = ContentValues()
        values.put(Contract.Wallet.NAME, name)
        values.put(Contract.Wallet.ICON, ICON)
        values.put(Contract.Wallet.CURRENCY, currency)
        values.put(Contract.Wallet.START_MONEY, startMoney)
        values.put(Contract.Wallet.COUNT_IN_TOTAL, countInTotal)
        values.put(Contract.Wallet.ARCHIVED, archived)
        values.put(Contract.Wallet.INDEX, index)
        values.put(Contract.Wallet.GROUP, group)
        return ContentUris.parseId(resolver.insert(DataContentProvider.CONTENT_WALLETS, values)!!)
    }

    private fun rowText(money: Money): String {
        val formatter = MoneyFormatter.getInstance()
        formatter.setDivider("\n")
        return formatter.getNotTintedString(money)
    }

    private fun headerText(money: Money): String {
        return MoneyFormatter.getInstance().getNotTintedString(money)
    }

    private fun drawer(activity: MainActivity): NavigationView {
        return activity.findViewById(R.id.navigation_view)
    }

    private fun totalRow(activity: MainActivity): String {
        val item = drawer(activity).menu.findItem(TOTAL_ITEM)
        assertNotNull("the drawer has no Total row", item)
        return (item.actionView as TextView).text.toString()
    }

    private fun groupRow(activity: MainActivity, name: String): String {
        val menu = drawer(activity).menu
        for (i in 0 until menu.size()) {
            val item = menu.getItem(i)
            if (item.itemId >= MainActivity.ID_GROUP_FIRST && item.itemId < MainActivity.ID_WALLET_FIRST && name.contentEquals(item.title)) {
                return (item.actionView as TextView).text.toString()
            }
        }
        throw AssertionError("the drawer has no $name group row")
    }

    private fun headerName(activity: MainActivity): String {
        return activity.findViewById<TextView>(R.id.wallet_name_text_view).text.toString()
    }

    private fun headerMoney(activity: MainActivity): String {
        return activity.findViewById<TextView>(R.id.wallet_money_text_view).text.toString()
    }

    private fun missingRateLine(activity: MainActivity): TextView {
        return activity.findViewById(R.id.wallet_missing_rate_text_view)
    }

    private fun awaitWallets(activity: MainActivity) {
        for (i in 0 until 200) {
            if (headerName(activity).isNotEmpty()) {
                break
            }
            idle()
        }
        assertFalse("the wallets never loaded", headerName(activity).isEmpty())
    }

    private fun awaitHeaderMoney(activity: MainActivity, expected: String) {
        for (i in 0 until 200) {
            if (headerMoney(activity) == expected) {
                break
            }
            idle()
        }
        assertEquals(expected, headerMoney(activity))
    }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(25)
    }

    private fun forgetStoredRates() {
        val cache = CurrencyManager.getExchangeRateCache()
        val field = cache.javaClass.getDeclaredField("mCacheMemory")
        field.isAccessible = true
        (field.get(cache) as MutableMap<*, *>).clear()
    }
}
