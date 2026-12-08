/*
 * Copyright (c) 2026.
 *
 * This file is part of MoneyWallet.
 *
 * MoneyWallet is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * MoneyWallet is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with MoneyWallet.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.oriondev.moneywallet.model

sealed class MainCurrencyTotal {

    class Converted(val minorUnits: Long) : MainCurrencyTotal()

    class MissingRates(val currencies: List<String?>) : MainCurrencyTotal()

    companion object {

        /**
         * Express the total in the main currency. A currency equal to the main one is taken as
         * it is; every other subtotal is converted on its own with [MoneyScale.convert], which
         * truncates it, and the results are added.
         *
         * A currency whose amount is zero adds nothing, so no rate is asked for it and it is
         * never reported as missing.
         *
         * A rate that is null, not finite or not greater than zero is not usable. When any
         * currency of the total has no usable rate there is no figure, never a partial sum: the
         * result lists, sorted by iso code, the main currency once if [hasRate] is false for it,
         * and each currency with no usable rate for which [hasRate] is false or is true for the
         * main currency, so it is never empty. [hasRate] is asked only about a currency with no
         * usable rate and about the main currency, and only when such a currency exists.
         */
        @JvmStatic
        fun of(total: Money, mainCurrency: String, rateOf: (String?, String) -> Double?, hasRate: (String?) -> Boolean, decimalsOf: (String?) -> Int): MainCurrencyTotal {
            var minorUnits = 0L
            val missing = ArrayList<String?>()
            for ((currency, amount) in total.currencyMoneys) {
                if (currency == mainCurrency) {
                    minorUnits += amount
                    continue
                }
                if (amount == 0L) {
                    continue
                }
                val rate = rateOf(currency, mainCurrency)
                if (rate == null || !rate.isFinite() || rate <= 0) {
                    val mainHasRate = hasRate(mainCurrency)
                    if (!mainHasRate && mainCurrency !in missing) {
                        missing.add(mainCurrency)
                    }
                    if (!hasRate(currency) || mainHasRate) {
                        missing.add(currency)
                    }
                    continue
                }
                minorUnits += MoneyScale.convert(amount, decimalsOf(currency), decimalsOf(mainCurrency), rate)
            }
            if (missing.isNotEmpty()) {
                return MissingRates(missing.sortedWith(nullsFirst(naturalOrder())))
            }
            return Converted(minorUnits)
        }
    }
}
