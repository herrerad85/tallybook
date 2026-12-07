package com.oriondev.moneywallet.service.currencyapi

import android.app.Activity
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.service.AbstractCurrencyRateDownloadIntentService
import com.oriondev.moneywallet.service.openexchangerates.OpenExchangeRatesCurrencyRateDownloadIntentService
import com.oriondev.moneywallet.storage.cache.ExchangeRateCache
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.notification.NotificationContract
import com.oriondev.moneywallet.utils.CurrencyManager

import com.sun.net.httpserver.HttpServer

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper

import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

@RunWith(RobolectricTestRunner::class)
class CurrencyApiCurrencyRateDownloadIntentServiceTest {

    companion object {

        private const val WORKER = "IntentService[CurrencyApiCurrencyRateDownloadIntentService]"
        private const val RATES = "{\"date\":\"2026-12-07\",\"usd\":{\"usd\":1,\"eur\":0.5,\"jpy\":150,\"irr\":42000,\"isk\":140,\"inr\":80,\"btc\":0.00001}}"
        private const val FALLBACK_RATES = "{\"date\":\"2026-12-07\",\"usd\":{\"usd\":1,\"eur\":0.25,\"jpy\":100}}"
    }

    private class Answer(val status: Int, val body: String)

    private lateinit var context: Context
    private lateinit var server: HttpServer
    private lateinit var cache: ExchangeRateCache
    private val answers = ConcurrentHashMap<String, Answer>()
    private var originalUrls: List<String> = emptyList()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(context)
        TestDatabases.useFreshDatabase(context)
        cache = CurrencyManager.getExchangeRateCache()
        forgetStoredRates()
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancelAll()
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            val answer = answers.getValue(exchange.requestURI.path)
            val body = answer.body.toByteArray(StandardCharsets.UTF_8)
            exchange.sendResponseHeaders(answer.status, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        originalUrls = CurrencyApiCurrencyRateDownloadIntentService.urls
        CurrencyApiCurrencyRateDownloadIntentService.urls = listOf(url("/primary"), url("/fallback"))
    }

    @After
    fun tearDown() {
        CurrencyApiCurrencyRateDownloadIntentService.urls = originalUrls
        server.stop(0)
        forgetStoredRates()
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancelAll()
    }

    @Test
    fun theRatesOfKnownCurrenciesAreStoredPerDollarAndUnknownCodesAreNot() {
        answers["/primary"] = Answer(200, RATES)
        val before = System.currentTimeMillis()

        download()

        assertEquals(0.5, cache.getExchangeRate("USD", "EUR").getRate(), 0.0)
        assertEquals(300.0, cache.getExchangeRate("EUR", "JPY").getRate(), 1e-9)
        assertEquals(42000.0, cache.getExchangeRate("USD", "IRR").getRate(), 0.0)
        assertNull(cache.getExchangeRate("USD", "BTC"))
        assertTrue(PreferenceManager.getLastExchangeRateUpdateTimestamp() >= before)
    }

    @Test
    fun codesWithAnIAreStoredUnderATurkishDefaultLocale() {
        answers["/primary"] = Answer(200, RATES)
        val original = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag("tr-TR"))
        try {
            download()
        } finally {
            Locale.setDefault(original)
        }

        assertEquals(42000.0, cache.getExchangeRate("USD", "IRR").getRate(), 0.0)
        assertEquals(140.0, cache.getExchangeRate("USD", "ISK").getRate(), 0.0)
        assertEquals(80.0, cache.getExchangeRate("USD", "INR").getRate(), 0.0)
    }

    @Test
    fun aPrimaryThatAnswersAnErrorStatusFallsBackToTheMirror() {
        answers["/primary"] = Answer(500, "")
        answers["/fallback"] = Answer(200, FALLBACK_RATES)

        download()

        assertEquals(0.25, cache.getExchangeRate("USD", "EUR").getRate(), 0.0)
    }

    @Test
    fun aPrimaryThatIsNotListeningFallsBackToTheMirror() {
        answers["/fallback"] = Answer(200, FALLBACK_RATES)
        CurrencyApiCurrencyRateDownloadIntentService.urls = listOf(closedPortUrl(), url("/fallback"))

        download()

        assertEquals(0.25, cache.getExchangeRate("USD", "EUR").getRate(), 0.0)
    }

    @Test
    fun aPrimaryThatAnswersSomethingOtherThanJsonFallsBackToTheMirror() {
        answers["/primary"] = Answer(200, "<html>not json</html>")
        answers["/fallback"] = Answer(200, FALLBACK_RATES)

        download()

        assertEquals(0.25, cache.getExchangeRate("USD", "EUR").getRate(), 0.0)
    }

    @Test
    fun aPrimaryThatAnswersJsonWithoutDollarRatesFallsBackToTheMirror() {
        answers["/primary"] = Answer(200, "{\"date\":\"2026-12-07\",\"eur\":{\"usd\":2}}")
        answers["/fallback"] = Answer(200, FALLBACK_RATES)

        download()

        assertEquals(0.25, cache.getExchangeRate("USD", "EUR").getRate(), 0.0)
    }

    @Test
    fun whenBothMirrorsFailNothingIsStoredAndAnErrorIsShown() {
        answers["/primary"] = Answer(500, "")
        CurrencyApiCurrencyRateDownloadIntentService.urls = listOf(url("/primary"), closedPortUrl())
        PreferenceManager.setLastExchangeRateUpdateTimestamp(1700000000000L)

        download()

        assertNull(cache.getExchangeRate("USD", "EUR"))
        assertEquals(1700000000000L, PreferenceManager.getLastExchangeRateUpdateTimestamp())
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val error = shadowOf(manager).getNotification(NotificationContract.NOTIFICATION_ID_EXCHANGE_RATE_ERROR)
        assertNotNull("no error notification", error)
        assertEquals("Error: network connection", error.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
    }

    @Test
    fun aRateThatIsNotANumberIsSkippedAndThePrimaryStillStoresTheOthers() {
        answers["/primary"] = Answer(200, "{\"date\":\"2026-12-07\",\"usd\":{\"usd\":1,\"eur\":0.5,\"jpy\":\"abc\",\"irr\":42000}}")
        answers["/fallback"] = Answer(200, FALLBACK_RATES)

        download()

        assertEquals(0.5, cache.getExchangeRate("USD", "EUR").getRate(), 0.0)
        assertEquals(42000.0, cache.getExchangeRate("USD", "IRR").getRate(), 0.0)
        assertNull(cache.getExchangeRate("USD", "JPY"))
    }

    @Test
    fun aRateOfZeroIsSkippedAndThePrimaryStillStoresTheOthers() {
        answers["/primary"] = Answer(200, "{\"date\":\"2026-12-07\",\"usd\":{\"usd\":1,\"eur\":0,\"jpy\":150,\"irr\":42000}}")
        answers["/fallback"] = Answer(200, FALLBACK_RATES)

        download()

        assertEquals(42000.0, cache.getExchangeRate("USD", "IRR").getRate(), 0.0)
        assertEquals(150.0, cache.getExchangeRate("USD", "JPY").getRate(), 0.0)
        assertNull(cache.getExchangeRate("USD", "EUR"))
    }

    @Test
    fun anInfiniteRateIsSkippedAndThePrimaryStillStoresTheOthers() {
        answers["/primary"] = Answer(200, "{\"date\":\"2026-12-07\",\"usd\":{\"usd\":1,\"eur\":0.5,\"jpy\":\"Infinity\",\"irr\":42000}}")
        answers["/fallback"] = Answer(200, FALLBACK_RATES)

        download()

        assertEquals(0.5, cache.getExchangeRate("USD", "EUR").getRate(), 0.0)
        assertEquals(42000.0, cache.getExchangeRate("USD", "IRR").getRate(), 0.0)
        assertNull(cache.getExchangeRate("USD", "JPY"))
    }

    @Test
    fun aSkippedRateKeepsTheRowItHadBefore() {
        cache.setExchangeRate("JPY", 120.0, 1700000000L)
        answers["/primary"] = Answer(200, "{\"date\":\"2026-12-07\",\"usd\":{\"usd\":1,\"eur\":0.5,\"jpy\":\"abc\"}}")
        answers["/fallback"] = Answer(200, FALLBACK_RATES)

        download()

        assertEquals(120.0, cache.getExchangeRate("USD", "JPY").getRate(), 0.0)
        assertEquals(1700000000L, cache.getExchangeRate("USD", "JPY").getTimestamp())
        assertEquals(0.5, cache.getExchangeRate("USD", "EUR").getRate(), 0.0)
    }

    @Test
    fun aNullOrBooleanRateIsSkippedAndThePrimaryStillStoresTheOthers() {
        answers["/primary"] = Answer(200, "{\"date\":\"2026-12-07\",\"usd\":{\"usd\":1,\"eur\":null,\"jpy\":true,\"irr\":42000}}")
        answers["/fallback"] = Answer(200, FALLBACK_RATES)

        download()

        assertEquals(42000.0, cache.getExchangeRate("USD", "IRR").getRate(), 0.0)
        assertNull(cache.getExchangeRate("USD", "EUR"))
        assertNull(cache.getExchangeRate("USD", "JPY"))
    }

    @Test
    fun aPrimaryWithNoDollarRatesAtAllFallsBackToTheMirror() {
        answers["/primary"] = Answer(200, "{\"date\":\"2026-12-07\",\"usd\":{}}")
        answers["/fallback"] = Answer(200, FALLBACK_RATES)

        download()

        assertEquals(0.25, cache.getExchangeRate("USD", "EUR").getRate(), 0.0)
    }

    @Test
    fun aPrimaryWithOnlyCodesTallybookDoesNotKnowFallsBackToTheMirror() {
        answers["/primary"] = Answer(200, "{\"date\":\"2026-12-07\",\"usd\":{\"btc\":0.00001,\"xyz\":3}}")
        answers["/fallback"] = Answer(200, FALLBACK_RATES)

        download()

        assertEquals(0.25, cache.getExchangeRate("USD", "EUR").getRate(), 0.0)
    }

    @Test
    fun whenBothMirrorsAnswerBadRatesNothingIsStoredAndAnInvalidResponseErrorIsShown() {
        cache.setExchangeRate("GBP", 0.8, 1700000000L)
        answers["/primary"] = Answer(200, "{\"date\":\"2026-12-07\",\"usd\":{\"usd\":\"abc\",\"eur\":0,\"jpy\":null}}")
        answers["/fallback"] = Answer(200, "{\"date\":\"2026-12-07\",\"usd\":{\"usd\":0,\"eur\":\"Infinity\",\"jpy\":true}}")
        PreferenceManager.setLastExchangeRateUpdateTimestamp(1700000000000L)

        download()

        assertNull(cache.getExchangeRate("GBP", "USD"))
        assertNull(cache.getExchangeRate("GBP", "EUR"))
        assertNull(cache.getExchangeRate("GBP", "JPY"))
        assertNull(cache.getExchangeRate("GBP", "IRR"))
        assertEquals(1700000000000L, PreferenceManager.getLastExchangeRateUpdateTimestamp())
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val error = shadowOf(manager).getNotification(NotificationContract.NOTIFICATION_ID_EXCHANGE_RATE_ERROR)
        assertNotNull("no error notification", error)
        assertEquals("Error: invalid response", error.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
    }

    @Test
    fun aDollarBasedRowLeftByOpenExchangeRatesPairsWithANewRow() {
        cache.setExchangeRate("GBP", 0.8, 1700000000L)
        answers["/primary"] = Answer(200, RATES)

        download()

        assertEquals(0.625, cache.getExchangeRate("GBP", "EUR").getRate(), 1e-12)
        assertEquals(187.5, cache.getExchangeRate("GBP", "JPY").getRate(), 1e-9)
    }

    @Test
    fun theRatesAreStampedWithTheirDateAtMidnightUtcInSeconds() {
        answers["/primary"] = Answer(200, RATES)

        download()

        assertEquals(1796601600L, cache.getExchangeRate("USD", "EUR").getTimestamp())
    }

    @Test
    fun ratesWithoutAReadableDateAreStampedWithTheCurrentTimeInSeconds() {
        answers["/primary"] = Answer(200, "{\"date\":\"07/12/2026\",\"usd\":{\"usd\":1,\"eur\":0.5}}")
        val before = System.currentTimeMillis() / 1000

        download()

        val after = System.currentTimeMillis() / 1000
        val timestamp = cache.getExchangeRate("USD", "EUR").getTimestamp()
        assertTrue("$timestamp is not between $before and $after", timestamp in before..after)
    }

    @Test
    fun buildIntentNamesTheServiceThatIsStored() {
        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        try {
            PreferenceManager.setCurrentExchangeRateService(PreferenceManager.SERVICE_CURRENCY_API)
            assertEquals(CurrencyApiCurrencyRateDownloadIntentService::class.java.name,
                    AbstractCurrencyRateDownloadIntentService.buildIntent(controller.get()).component!!.className)
            PreferenceManager.setCurrentExchangeRateService(PreferenceManager.SERVICE_OPEN_EXCHANGE_RATE)
            assertEquals(OpenExchangeRatesCurrencyRateDownloadIntentService::class.java.name,
                    AbstractCurrencyRateDownloadIntentService.buildIntent(controller.get()).component!!.className)
        } finally {
            controller.close()
        }
    }

    private fun url(path: String): String = "http://127.0.0.1:" + server.address.port + path

    private fun closedPortUrl(): String {
        val socket = ServerSocket(0, 0, InetAddress.getByName("127.0.0.1"))
        val port = socket.localPort
        socket.close()
        return "http://127.0.0.1:$port/primary"
    }

    private fun download() {
        val intent = Intent(context, CurrencyApiCurrencyRateDownloadIntentService::class.java)
        val controller = Robolectric.buildService(CurrencyApiCurrencyRateDownloadIntentService::class.java, intent).create()
        var worker: Thread? = null
        try {
            controller.startCommand(0, 1)
            val workers = ShadowLooper.getAllLoopers().filter { it.thread.isAlive && it.thread.name == WORKER }
            assertEquals(1, workers.size)
            worker = workers.single().thread
            shadowOf(workers.single()).idle()
            shadowOf(Looper.getMainLooper()).idle()
        } finally {
            controller.destroy()
            worker?.join(5_000)
        }
        assertFalse("the worker outlived its service", worker.isAlive)
    }

    private fun forgetStoredRates() {
        val field = cache.javaClass.getDeclaredField("mCacheMemory")
        field.isAccessible = true
        (field.get(cache) as MutableMap<*, *>).clear()
    }
}
