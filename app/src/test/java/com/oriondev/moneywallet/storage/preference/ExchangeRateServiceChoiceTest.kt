package com.oriondev.moneywallet.storage.preference

import android.content.Context
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.utils.CurrencyManager

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ExchangeRateServiceChoiceTest {

    companion object {

        private const val FILE_NAME = "preferences"
        private const val KEY = "0123456789abcdef"
    }

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(context)
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun tearDown() {
        forgetStoredRates()
    }

    @Test
    fun aFreshInstallGetsTheCurrencyApi() {
        PreferenceManager.chooseExchangeRateServiceOnce()

        assertEquals(PreferenceManager.SERVICE_CURRENCY_API, PreferenceManager.getCurrentExchangeRateService())
    }

    @Test
    fun aUserOnOpenExchangeRatesWithAKeyStaysThereAndKeepsTheKey() {
        PreferenceManager.setCurrentExchangeRateService(PreferenceManager.SERVICE_OPEN_EXCHANGE_RATE)
        PreferenceManager.setServiceApiKey(PreferenceManager.SERVICE_OPEN_EXCHANGE_RATE, KEY)

        PreferenceManager.chooseExchangeRateServiceOnce()

        assertEquals(PreferenceManager.SERVICE_OPEN_EXCHANGE_RATE, PreferenceManager.getCurrentExchangeRateService())
        assertEquals(KEY, PreferenceManager.getServiceApiKey(PreferenceManager.SERVICE_OPEN_EXCHANGE_RATE))
    }

    @Test
    fun aUserOnOpenExchangeRatesWithoutAKeyMovesToTheCurrencyApi() {
        PreferenceManager.setCurrentExchangeRateService(PreferenceManager.SERVICE_OPEN_EXCHANGE_RATE)

        PreferenceManager.chooseExchangeRateServiceOnce()

        assertEquals(PreferenceManager.SERVICE_CURRENCY_API, PreferenceManager.getCurrentExchangeRateService())
    }

    @Test
    fun aUserWhoTypedAKeyWithoutEverPickingAServiceStaysOnOpenExchangeRates() {
        PreferenceManager.setServiceApiKey(PreferenceManager.SERVICE_OPEN_EXCHANGE_RATE, KEY)

        PreferenceManager.chooseExchangeRateServiceOnce()

        assertEquals(PreferenceManager.SERVICE_OPEN_EXCHANGE_RATE, PreferenceManager.getCurrentExchangeRateService())
    }

    @Test
    fun anEmptyKeyCountsAsNoKey() {
        PreferenceManager.setCurrentExchangeRateService(PreferenceManager.SERVICE_OPEN_EXCHANGE_RATE)
        PreferenceManager.setServiceApiKey(PreferenceManager.SERVICE_OPEN_EXCHANGE_RATE, "")

        PreferenceManager.chooseExchangeRateServiceOnce()

        assertEquals(PreferenceManager.SERVICE_CURRENCY_API, PreferenceManager.getCurrentExchangeRateService())
    }

    @Test
    fun theChoiceRunsOnceSoALaterPickIsNeverOverwritten() {
        PreferenceManager.setCurrentExchangeRateService(PreferenceManager.SERVICE_OPEN_EXCHANGE_RATE)
        PreferenceManager.chooseExchangeRateServiceOnce()
        assertEquals(PreferenceManager.SERVICE_CURRENCY_API, PreferenceManager.getCurrentExchangeRateService())

        PreferenceManager.setCurrentExchangeRateService(PreferenceManager.SERVICE_OPEN_EXCHANGE_RATE)
        PreferenceManager.chooseExchangeRateServiceOnce()

        assertEquals(PreferenceManager.SERVICE_OPEN_EXCHANGE_RATE, PreferenceManager.getCurrentExchangeRateService())
    }

    @Test
    fun theChoiceLeavesTheLastUpdateTheKeyAndTheCachedRatesAlone() {
        PreferenceManager.setLastExchangeRateUpdateTimestamp(1700000000000L)
        PreferenceManager.setServiceApiKey(PreferenceManager.SERVICE_OPEN_EXCHANGE_RATE, KEY)
        CurrencyManager.getExchangeRateCache().setExchangeRate("USD", 1.0, 1700000000L)
        CurrencyManager.getExchangeRateCache().setExchangeRate("EUR", 0.5, 1700000000L)

        PreferenceManager.chooseExchangeRateServiceOnce()

        assertEquals(1700000000000L, PreferenceManager.getLastExchangeRateUpdateTimestamp())
        assertEquals(KEY, PreferenceManager.getServiceApiKey(PreferenceManager.SERVICE_OPEN_EXCHANGE_RATE))
        val rate = CurrencyManager.getExchangeRateCache().getExchangeRate("EUR", "USD")
        assertEquals(2.0, rate.getRate(), 0.0)
        assertEquals(1700000000L, rate.getTimestamp())
    }

    @Test
    fun withNothingStoredTheServiceIsTheCurrencyApi() {
        assertEquals(PreferenceManager.SERVICE_CURRENCY_API, PreferenceManager.getCurrentExchangeRateService())
    }

    private fun forgetStoredRates() {
        val cache = CurrencyManager.getExchangeRateCache()
        val field = cache.javaClass.getDeclaredField("mCacheMemory")
        field.isAccessible = true
        (field.get(cache) as MutableMap<*, *>).clear()
    }
}
