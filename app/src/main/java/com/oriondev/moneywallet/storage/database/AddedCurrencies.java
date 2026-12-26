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

package com.oriondev.moneywallet.storage.database;

import com.oriondev.moneywallet.storage.database.model.Currency;

import java.util.ArrayList;
import java.util.List;

/*package-local*/ final class AddedCurrencies {

    private static final String[][] ROWS = {
            {"MRU", "Mauritanian Ouguiya (since 2018)", "UM"},
            {"SLE", "Sierra Leonean Leone (since 2022)", "Le"},
            {"SSP", "South Sudanese Pound", "£"},
            {"STN", "São Tomé and Príncipe Dobra (since 2018)", "Db"},
            {"VES", "Venezuelan Bolívar (since 2018)", "Bs"},
            {"XCG", "Caribbean Guilder", "Cg"},
            {"ZWG", "Zimbabwe Gold", "ZiG"}
    };

    private AddedCurrencies() {
    }

    /*package-local*/ static List<Currency> list() {
        List<Currency> currencies = new ArrayList<>();
        for (String[] row : ROWS) {
            Currency currency = new Currency();
            currency.mIso = row[0];
            currency.mName = row[1];
            currency.mSymbol = row[2];
            currency.mDecimals = 2;
            currency.mUUID = "currency_" + currency.mIso;
            currency.mLastEdit = System.currentTimeMillis();
            currencies.add(currency);
        }
        return currencies;
    }
}
