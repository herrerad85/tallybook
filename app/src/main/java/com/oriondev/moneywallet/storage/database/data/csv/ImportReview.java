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

package com.oriondev.moneywallet.storage.database.data.csv;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;

/**
 * The rows an import is about to add, read by {@link CSVDataImporter#review()} without saving
 * anything. A row's position in {@link #getRows()} is its index, the same index the save skips
 * it by. A file with more data rows than {@link #ROW_LIMIT} keeps none past the limit and says
 * so through {@link #isTooLarge()}.
 */
public class ImportReview {

    public static final int ROW_LIMIT = 10000;

    public static final int TEXT_LIMIT = 200;

    public enum Status {
        NEW,
        ALREADY_SAVED,
        UNREADABLE
    }

    public static class Row {

        public final int index;
        public final Date date;
        public final long money;
        public final String currency;
        public final String description;
        public final String wallet;
        public final String category;
        public final String reason;

        private Status mStatus;

        private Row(int index, Date date, long money, String currency, String description,
                    String wallet, String category, Status status, String reason) {
            this.index = index;
            this.date = date;
            this.money = money;
            this.currency = currency;
            this.description = cut(description);
            this.wallet = cut(wallet);
            this.category = cut(category);
            this.reason = cut(reason);
            mStatus = status;
        }

        public Status getStatus() {
            return mStatus;
        }
    }

    private final List<Row> mRows = new ArrayList<>();

    private boolean mTooLarge;

    public List<Row> getRows() {
        return Collections.unmodifiableList(mRows);
    }

    public boolean isTooLarge() {
        return mTooLarge;
    }

    void addRow(int index, Date date, long money, String currency, String description, String wallet,
                String category) {
        mRows.add(new Row(index, date, money, currency, description, wallet, category, Status.NEW, null));
    }

    void addUnreadable(int index, String reason) {
        mRows.add(new Row(index, null, 0L, null, null, null, null, Status.UNREADABLE, reason));
    }

    void setAlreadySaved(int index) {
        mRows.get(index).mStatus = Status.ALREADY_SAVED;
    }

    void setTooLarge() {
        mTooLarge = true;
    }

    private static String cut(String text) {
        return text != null && text.length() > TEXT_LIMIT ? text.substring(0, TEXT_LIMIT) : text;
    }
}
