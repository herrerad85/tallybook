package com.oriondev.moneywallet.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MainCurrencyTotalTest {

    companion object {

        private val DECIMALS = mapOf("USD" to 2, "EUR" to 2, "GBP" to 2, "JPY" to 0, "BHD" to 3)
    }

    @Test
    fun aTotalHeldOnlyInTheMainCurrencyIsTakenAsItIsWithoutAskingForARate() {
        var lookups = 0
        val result = MainCurrencyTotal.of(Money("USD", 1000L), "USD", { _, _ -> lookups++; 2.0 }, { true }, { DECIMALS.getValue(it!!) })

        assertEquals(1000L, figure(result))
        assertEquals(0, lookups)
    }

    @Test
    fun tenEurosAtOnePointOneAndFiveDollarsMakeSixteenDollars() {
        val total = Money("EUR", 1000L)
        total.addMoney("USD", 500L)
        val elevenDollarsPlusFive = 1100L + 500L

        assertEquals(elevenDollarsPlusFive, figure(convert(total, "USD", mapOf("EUR" to 1.1))))
    }

    @Test
    fun fifteenHundredYenAtZeroPointZeroZeroSixSevenMakeTenDollarsFive() {
        val total = Money("JPY", 1500L)
        val fifteenHundredTimesRateIsTenPointZeroFive = 1005L

        assertEquals(fifteenHundredTimesRateIsTenPointZeroFive, figure(convert(total, "USD", mapOf("JPY" to 0.0067))))
    }

    @Test
    fun onePointTwoThreeFourDinarsAtTwoPointSixFiveTruncateFromThreePointTwoSevenZeroOneToThreePointTwoSeven() {
        val total = Money("BHD", 1234L)
        val threePointTwoSevenZeroOneTruncated = 327L

        assertEquals(threePointTwoSevenZeroOneTruncated, figure(convert(total, "USD", mapOf("BHD" to 2.65))))
    }

    @Test
    fun tenDollarsAtOneHundredFiftyPointFiveMakeFifteenHundredFiveYen() {
        val total = Money("USD", 1000L)
        val tenTimesOneHundredFiftyPointFive = 1505L

        assertEquals(tenTimesOneHundredFiftyPointFive, figure(convert(total, "JPY", mapOf("USD" to 150.5))))
    }

    @Test
    fun eachCurrencyIsTruncatedBeforeTheSumSoTwoCentsAtOnePointFiveMakeTwoCentsNotThree() {
        val total = Money("EUR", 1L)
        total.addMoney("GBP", 1L)
        val onePointFiveCentsTruncatedToOne = 1L
        val oneEuroCentPlusOnePenny = onePointFiveCentsTruncatedToOne + onePointFiveCentsTruncatedToOne

        assertEquals(oneEuroCentPlusOnePenny, figure(convert(total, "USD", mapOf("EUR" to 1.5, "GBP" to 1.5))))
    }

    @Test
    fun minusTenEurosAtOnePointOneAndTwentyDollarsMakeNineDollars() {
        val total = Money("EUR", -1000L)
        total.addMoney("USD", 2000L)
        val minusElevenPlusTwenty = -1100L + 2000L

        assertEquals(minusElevenPlusTwenty, figure(convert(total, "USD", mapOf("EUR" to 1.1))))
    }

    @Test
    fun minusOneEuroCentAtOnePointFiveTruncatesTowardZeroToMinusOneCentNotMinusTwo() {
        val total = Money("EUR", -1L)
        val minusOnePointFiveCentsTowardZero = -1L

        assertEquals(minusOnePointFiveCentsTowardZero, figure(convert(total, "USD", mapOf("EUR" to 1.5))))
    }

    @Test
    fun aCurrencyWithNoRateIsNamedAndThereIsNoFigure() {
        val total = Money("EUR", 1000L)
        total.addMoney("USD", 500L)

        assertEquals(listOf("EUR"), missing(convert(total, "USD", emptyMap())))
    }

    @Test
    fun aRateOfZeroCountsAsMissing() {
        assertEquals(listOf("EUR"), missing(convert(Money("EUR", 1000L), "USD", mapOf("EUR" to 0.0))))
    }

    @Test
    fun aRateThatIsNotANumberCountsAsMissing() {
        assertEquals(listOf("EUR"), missing(convert(Money("EUR", 1000L), "USD", mapOf("EUR" to Double.NaN))))
    }

    @Test
    fun anInfiniteRateCountsAsMissing() {
        assertEquals(listOf("EUR"), missing(convert(Money("EUR", 1000L), "USD", mapOf("EUR" to Double.POSITIVE_INFINITY))))
    }

    @Test
    fun aNegativeRateCountsAsMissing() {
        assertEquals(listOf("EUR"), missing(convert(Money("EUR", 1000L), "USD", mapOf("EUR" to -1.1))))
    }

    @Test
    fun twoMissingCurrenciesAreListedSortedByIsoCodeWhateverOrderTheTotalHoldsThem() {
        val total = Money("JPY", 1500L)
        total.addMoney("EUR", 1000L)
        total.addMoney("USD", 500L)
        assertEquals(listOf("JPY", "EUR", "USD"), total.currencies.toList())

        assertEquals(listOf("EUR", "JPY"), missing(convert(total, "USD", emptyMap())))
    }

    @Test
    fun aMainCurrencyNoWalletHoldsStillGetsAFigure() {
        val total = Money("EUR", 1000L)
        total.addMoney("USD", 500L)
        val eightPoundsSixtyPlusFourPounds = 860L + 400L

        assertEquals(eightPoundsSixtyPlusFourPounds, figure(convert(total, "GBP", mapOf("EUR" to 0.86, "USD" to 0.8))))
    }

    @Test
    fun aCurrencyHoldingZeroIsSkippedWithoutAskingForItsRate() {
        val total = Money("USD", 500L)
        total.addMoney("JPY", 0L)
        val asked = ArrayList<String?>()
        val result = MainCurrencyTotal.of(total, "USD", { from, _ -> asked.add(from); null }, { it == "USD" }, { DECIMALS.getValue(it!!) })

        assertEquals(500L, figure(result))
        assertEquals(emptyList<String?>(), asked)
    }

    @Test
    fun zeroEurosAtARateOfZeroStillGiveAFigure() {
        val total = Money("USD", 500L)
        total.addMoney("EUR", 0L)

        assertEquals(500L, figure(convert(total, "USD", mapOf("EUR" to 0.0))))
    }

    @Test
    fun whenOnlyTheMainCurrencyHasNoRateTheMainCurrencyAloneIsNamed() {
        val total = Money("EUR", 1000L)
        total.addMoney("USD", 500L)
        val result = MainCurrencyTotal.of(total, "GBP", { _, _ -> null }, { it == "EUR" || it == "USD" }, { DECIMALS.getValue(it!!) })

        assertEquals(listOf("GBP"), missing(result))
    }

    @Test
    fun whenTheMainCurrencyAndOneOtherHaveNoRateBothAreNamedAndTheOneWithARateIsNot() {
        val total = Money("EUR", 1000L)
        total.addMoney("JPY", 1500L)
        val result = MainCurrencyTotal.of(total, "GBP", { _, _ -> null }, { it == "EUR" }, { DECIMALS.getValue(it!!) })

        assertEquals(listOf("GBP", "JPY"), missing(result))
    }

    @Test
    fun whenBothCurrenciesHaveARateButThePairIsNotUsableTheSourceIsNamed() {
        val result = MainCurrencyTotal.of(Money("EUR", 1000L), "USD", { _, _ -> Double.POSITIVE_INFINITY }, { true }, { DECIMALS.getValue(it!!) })

        assertEquals(listOf("EUR"), missing(result))
    }

    @Test
    fun aMainCurrencyWithNoRateStillGivesAFigureWhenNothingElseHoldsMoney() {
        val total = Money("GBP", 700L)
        total.addMoney("EUR", 0L)
        var lookups = 0
        var rateChecks = 0
        val result = MainCurrencyTotal.of(total, "GBP", { _, _ -> lookups++; null }, { rateChecks++; false }, { DECIMALS.getValue(it!!) })

        assertEquals(700L, figure(result))
        assertEquals(0, lookups)
        assertEquals(0, rateChecks)
    }

    @Test
    fun aTotalWhosePairsAreAllUsableNeverAsksWhetherACurrencyHasARate() {
        val asked = ArrayList<String?>()
        val result = MainCurrencyTotal.of(Money("EUR", 1000L), "USD", { _, _ -> 1.1 }, { asked.add(it); true }, { DECIMALS.getValue(it!!) })

        assertEquals(1100L, figure(result))
        assertEquals(emptyList<String?>(), asked)
    }

    private fun convert(total: Money, main: String, ratesToMain: Map<String, Double>): MainCurrencyTotal {
        return MainCurrencyTotal.of(total, main, { from, to ->
            assertEquals(main, to)
            ratesToMain[from]
        }, { it == main || ratesToMain[it]?.let { rate -> rate.isFinite() && rate > 0 } == true }, { DECIMALS.getValue(it!!) })
    }

    private fun figure(result: MainCurrencyTotal): Long {
        assertTrue("no figure but $result", result is MainCurrencyTotal.Converted)
        return (result as MainCurrencyTotal.Converted).minorUnits
    }

    private fun missing(result: MainCurrencyTotal): List<String?> {
        assertTrue("a figure where a rate is missing", result is MainCurrencyTotal.MissingRates)
        return (result as MainCurrencyTotal.MissingRates).currencies
    }
}
