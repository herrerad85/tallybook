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

package com.oriondev.moneywallet.storage.wrapper;

import com.oriondev.moneywallet.storage.database.Contract;
import com.oriondev.moneywallet.utils.DateUtils;

/**
 * A wallet balance that only counted rows move. A row is counted when it is confirmed, counted
 * in the total and not dated ahead of now.
 */
public class CountedBalance {

    private long mBalance;

    public CountedBalance(long opening) {
        mBalance = opening;
    }

    public static boolean isCounted(int confirmed, int countInTotal, String dateTime, String now) {
        return confirmed == 1 && countInTotal == 1 && !DateUtils.isDatedAhead(dateTime, now);
    }

    public long add(int direction, long money) {
        mBalance += direction == Contract.Direction.INCOME ? money : -money;
        return mBalance;
    }
}
