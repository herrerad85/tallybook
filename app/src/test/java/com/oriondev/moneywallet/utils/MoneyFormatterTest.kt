package com.oriondev.moneywallet.utils

import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.widget.TextView

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.model.Money
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.view.theme.ThemeEngine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MoneyFormatterTest {

    companion object {

        private const val DIVIDER = " · "
    }

    private fun money(vararg amounts: Pair<String, Long>): Money {
        val money = Money()
        for ((currency, amount) in amounts) {
            money.addMoney(currency, amount)
        }
        return money
    }

    private fun parts(text: String, divider: String): Set<String> {
        return text.split(divider).toSet()
    }

    @Test
    fun currenciesWithDistinctSymbolsAreJoinedByAMiddleDotAndKeepTheirSymbols() {
        val text = MoneyFormatter.getInstance().getNotTintedString(money("EUR" to 1050L, "USD" to 2000L))
        assertEquals(setOf("€ 10.50", "$ 20.00"), parts(text, DIVIDER))
        assertFalse(text.contains(" - "))
    }

    @Test
    fun currenciesSharingASymbolPrintTheirIsoCodeInsteadOfTheSymbol() {
        val text = MoneyFormatter.getInstance().getNotTintedString(money("USD" to 2000L, "MXN" to 3000L))
        assertEquals(setOf("USD 20.00", "MXN 30.00"), parts(text, DIVIDER))
        assertFalse(text.contains("$"))
    }

    @Test
    fun onlyTheCurrenciesSharingASymbolPrintTheirIsoCodeAmongThree() {
        val text = MoneyFormatter.getInstance().getNotTintedString(money("EUR" to 1050L, "USD" to 2000L, "MXN" to 3000L))
        assertEquals(setOf("€ 10.50", "USD 20.00", "MXN 30.00"), parts(text, DIVIDER))
    }

    @Test
    fun aSingleCurrencyAmountKeepsItsSymbol() {
        val formatter = MoneyFormatter.getInstance()
        assertEquals("$ 16,431.69", formatter.getNotTintedString(Money("USD", 1643169L)))
        assertEquals("$ 16,431.69", formatter.getTintedString(Money("USD", 1643169L)).toString())
    }

    @Test
    fun theTintedStringOfAnAmountReadsTheSameAsTheNotTintedOne() {
        val formatter = MoneyFormatter.getInstance()
        val distinct = formatter.getTintedString(money("EUR" to 1050L, "USD" to 2000L)).toString()
        val shared = formatter.getTintedString(money("USD" to 2000L, "MXN" to 3000L)).toString()
        assertEquals(setOf("€ 10.50", "$ 20.00"), parts(distinct, DIVIDER))
        assertEquals(setOf("USD 20.00", "MXN 30.00"), parts(shared, DIVIDER))
    }

    @Test
    fun aDividerSetOnTheFormatterGoesBetweenTheCurrencies() {
        val formatter = MoneyFormatter.getInstance()
        formatter.setDivider("\n")
        val amount = money("EUR" to 1050L, "USD" to 2000L, "MXN" to 3000L)
        val expected = setOf("€ 10.50", "USD 20.00", "MXN 30.00")
        assertEquals(expected, parts(formatter.getNotTintedString(amount), "\n"))
        assertEquals(expected, parts(formatter.getTintedString(amount).toString(), "\n"))
    }

    @Test
    fun aSingleCurrencyWithoutASymbolPrintsItsIsoCode() {
        val formatter = MoneyFormatter.getInstance()
        val notTinted = formatter.getNotTintedString(Money("XAF", 1000L))
        val tinted = formatter.getTintedString(Money("XAF", 1000L)).toString()
        assertEquals("XAF 1,000", notTinted)
        assertEquals("XAF 1,000", tinted)
        assertFalse(notTinted.contains("null"))
        assertFalse(tinted.contains("null"))
    }

    @Test
    fun aCurrencyWithoutASymbolNextToOneWithASymbolPrintsItsIsoCode() {
        val text = MoneyFormatter.getInstance().getNotTintedString(money("XAF" to 1000L, "USD" to 2000L))
        assertEquals(setOf("XAF 1,000", "$ 20.00"), parts(text, DIVIDER))
        assertFalse(text.contains("null"))
    }

    @Test
    fun twoCurrenciesWithoutASymbolEachPrintTheirIsoCode() {
        val text = MoneyFormatter.getInstance().getNotTintedString(money("XAF" to 1000L, "XOF" to 2500L))
        assertEquals(setOf("XAF 1,000", "XOF 2,500"), parts(text, DIVIDER))
        assertFalse(text.contains("null"))
    }

    @Test
    fun theNeutralAmountIsSignedByDirectionAndInThePrimaryTextColor() {
        val textView = TextView(ApplicationProvider.getApplicationContext())
        val euro = CurrencyManager.getCurrency("EUR")
        val formatter = MoneyFormatter.getInstance()
        formatter.setCurrencyEnabled(false)
        formatter.setShowSymbolEnabled(true)
        formatter.applyNeutral(textView, euro, 5000L, MoneyFormatter.TintMode.EXPENSE)
        assertEquals("-50.00", textView.text.toString())
        val spans = (textView.text as Spanned).getSpans(0, textView.text.length, ForegroundColorSpan::class.java)
        assertEquals(listOf(ThemeEngine.getTheme().textColorPrimary), spans.map { it.foregroundColor })
        formatter.applyNeutral(textView, euro, 5000L, MoneyFormatter.TintMode.INCOME)
        assertEquals("+50.00", textView.text.toString())
        formatter.setShowSymbolEnabled(false)
        formatter.applyNeutral(textView, euro, 5000L, MoneyFormatter.TintMode.EXPENSE)
        assertEquals("50.00", textView.text.toString())
        formatter.applyNeutral(textView, euro, 5000L, MoneyFormatter.TintMode.INCOME)
        assertEquals("50.00", textView.text.toString())
    }

    @Test
    fun aHiddenNegativeAmountKeepsItsCurrencyAndItsMinusSign() {
        PreferenceManager.setHideAmountsEnabled(true)
        val text = MoneyFormatter.getInstance().getNotTintedString(CurrencyManager.getCurrency("EUR"), -1250L)
        assertEquals("€ -••••", text)
    }

    @Test
    fun aHiddenPositiveAmountKeepsThePlusSign() {
        PreferenceManager.setHideAmountsEnabled(true)
        val formatter = MoneyFormatter.getInstance()
        formatter.setCurrencyEnabled(false)
        formatter.setShowSymbolEnabled(true)
        assertEquals("+••••", formatter.getNotTintedString(CurrencyManager.getCurrency("EUR"), 300L))
    }

    @Test
    fun aHiddenZeroShowsOnlyTheDots() {
        PreferenceManager.setHideAmountsEnabled(true)
        val formatter = MoneyFormatter.getInstance()
        formatter.setCurrencyEnabled(false)
        assertEquals("••••", formatter.getNotTintedString(CurrencyManager.getCurrency("EUR"), 0L))
    }

    @Test
    fun eachCurrencyOfAHiddenAmountIsHiddenAndTheDividerStays() {
        PreferenceManager.setHideAmountsEnabled(true)
        val text = MoneyFormatter.getInstance().getNotTintedString(money("EUR" to 1050L, "USD" to -2000L))
        assertEquals(setOf("€ ••••", "$ -••••"), parts(text, DIVIDER))
    }

    @Test
    fun aHiddenAmountKeepsTheExpenseColorWhenNegativeAndTheIncomeColorWhenPositive() {
        PreferenceManager.setHideAmountsEnabled(true)
        val euro = CurrencyManager.getCurrency("EUR")
        val formatter = MoneyFormatter.getInstance()
        val expense = formatter.getTintedString(euro, -1250L)
        val income = formatter.getTintedString(euro, 1250L)
        assertEquals("€ ••••", expense.toString())
        assertEquals("€ ••••", income.toString())
        val expenseColor = ThemeEngine.getTheme().getVisibleColor(PreferenceManager.getCurrentExpenseColor(),
                PreferenceManager.getDefaultColorExpense())
        val incomeColor = ThemeEngine.getTheme().getVisibleColor(PreferenceManager.getCurrentIncomeColor(),
                PreferenceManager.getDefaultColorIncome())
        assertEquals(listOf(expenseColor), expense.getSpans(0, expense.length, ForegroundColorSpan::class.java).map { it.foregroundColor })
        assertEquals(listOf(incomeColor), income.getSpans(0, income.length, ForegroundColorSpan::class.java).map { it.foregroundColor })
    }

    @Test
    fun aFormatterToldToShowAmountsWritesTheDigitsWhileTheyAreHidden() {
        PreferenceManager.setHideAmountsEnabled(true)
        val formatter = MoneyFormatter.getInstance()
        formatter.setHideAmountsEnabled(false)
        assertEquals("€ -12.50", formatter.getNotTintedString(CurrencyManager.getCurrency("EUR"), -1250L))
    }

    @Test
    fun amountsAreShownInDigitsUntilTheyAreHidden() {
        assertFalse(PreferenceManager.isHideAmountsEnabled())
        val formatter = MoneyFormatter.getInstance()
        assertEquals("€ -12.50", formatter.getNotTintedString(CurrencyManager.getCurrency("EUR"), -1250L))
        assertEquals("€ 12.50", formatter.getTintedString(CurrencyManager.getCurrency("EUR"), -1250L).toString())
    }
}
