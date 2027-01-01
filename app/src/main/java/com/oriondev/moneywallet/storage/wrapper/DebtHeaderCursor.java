/*
 * Copyright (c) 2018.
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

import android.database.Cursor;

import com.oriondev.moneywallet.model.Money;
import com.oriondev.moneywallet.storage.database.Contract;

/**
 * Created by andrea on 05/03/18.
 */

public class DebtHeaderCursor extends AbstractHeaderCursor<DebtHeaderCursor.Header> {

    public static final String COLUMN_ITEM_TYPE = "item_type";
    public static final String COLUMN_HEADER_TYPE = "header_type";
    public static final String COLUMN_HEADER_MONEY = "header_money";

    public static final int INDEX_ITEM_TYPE = 0;
    public static final int INDEX_HEADER_TYPE = 1;
    public static final int INDEX_HEADER_MONEY = 2;

    public final static int TYPE_HEADER = 0;
    public final static int TYPE_ITEM = 1;

    public static final int HEADER_CURRENT = 0;
    public static final int HEADER_PAID_OFF = 1;
    public static final int HEADER_ARCHIVED = 2;

    /**
     * The group a debt is listed under: {@link #HEADER_CURRENT}, {@link #HEADER_PAID_OFF} or
     * {@link #HEADER_ARCHIVED}. An archived debt is in the last one however much of it is paid, and
     * a debt for no money is never paid off. The query behind this cursor has to select it as
     * {@link #COLUMN_GROUP} and sort by it, ascending.
     */
    public static final String SQL_GROUP = "(CASE WHEN " + Contract.Debt.ARCHIVED + " = 1"
            + " THEN " + HEADER_ARCHIVED
            + " WHEN (" + Contract.Debt.MONEY + " + " + Contract.Debt.ADDED + " <> 0 AND "
            + "ABS(COALESCE(" + Contract.Debt.PROGRESS + ", 0)) >= ABS(" + Contract.Debt.MONEY + " + "
            + Contract.Debt.ADDED + "))"
            + " THEN " + HEADER_PAID_OFF + " ELSE " + HEADER_CURRENT + " END)";

    public static final String COLUMN_GROUP = "debt_group";

    private final int mIndexDebtType;
    private final Contract.DebtType mDebtType;

    public DebtHeaderCursor(Cursor cursor, Contract.DebtType debtType) {
        super(cursor);
        generateHeaders(cursor);
        mIndexDebtType = getHeaderColumnNames().length + cursor.getColumnIndex(Contract.Debt.TYPE);
        mDebtType = debtType;
    }

    @Override
    protected void generateHeaders(Cursor cursor) {
        int indexDebtCurrency = cursor.getColumnIndex(Contract.Debt.WALLET_CURRENCY);
        int indexDebtMoney = cursor.getColumnIndex(Contract.Debt.MONEY);
        int indexDebtProgress = cursor.getColumnIndex(Contract.Debt.PROGRESS);
        int indexDebtAdded = cursor.getColumnIndex(Contract.Debt.ADDED);
        int indexGroup = cursor.getColumnIndex(COLUMN_GROUP);
        if (cursor.moveToFirst()) {
            Header header = null;
            do {
                int group = cursor.getInt(indexGroup);
                if (header != null && group < header.mType) {
                    throw new IllegalStateException("SQL query has failed to sort the items.");
                }
                if (header == null || group > header.mType) {
                    header = new Header(group);
                    addHeader(header);
                }
                addItem(cursor.getPosition());
                // if current header than sum the remaining money
                if (group == HEADER_CURRENT) {
                    String currency = cursor.getString(indexDebtCurrency);
                    long money = cursor.getLong(indexDebtMoney);
                    long added = indexDebtAdded >= 0 ? cursor.getLong(indexDebtAdded) : 0L;
                    long progress = cursor.getLong(indexDebtProgress);
                    header.addMoney(currency, getMoneyLeft(money, added, progress));
                }
            } while (cursor.moveToNext());
        }
    }

    public static long getMoneyLeft(long money, long added, long progress) {
        // clamped, not merely expected to be positive: a debt saved for no money is
        // treated as unsettled and can still have payments against it, and paying more
        // than is owed must not subtract from what is owed on everything else
        return Math.max(0, Math.abs(money + added) - Math.abs(progress));
    }

    @Override
    protected String[] getHeaderColumnNames() {
        return new String[] {
                COLUMN_ITEM_TYPE,
                COLUMN_HEADER_TYPE,
                COLUMN_HEADER_MONEY
        };
    }

    @Override
    protected String getHeaderString(int index) {
        if (isHeader()) {
            switch (index) {
                case INDEX_HEADER_MONEY:
                    Header header = getHeader();
                    return header.mMoney.toString();
            }
        }
        return null;
    }

    @Override
    protected short getHeaderShort(int index) {
        return 0;
    }

    @Override
    public int getInt(int index) {
        if (index == mIndexDebtType) {
            return mDebtType.getValue();
        }
        return super.getInt(index);
    }

    @Override
    protected int getHeaderInt(int index) {
        switch (index) {
            case INDEX_ITEM_TYPE:
                return isHeader() ? TYPE_HEADER : TYPE_ITEM;
            case INDEX_HEADER_TYPE:
                return getHeader().mType;
        }
        return 0;
    }

    @Override
    protected long getHeaderLong(int index) {
        return 0;
    }

    @Override
    protected float getHeaderFloat(int index) {
        return 0;
    }

    @Override
    protected double getHeaderDouble(int index) {
        return 0;
    }

    @Override
    protected boolean isHeaderNull(int index) {
        return false;
    }

    /*package-local*/ class Header {

        private final int mType;
        private final Money mMoney;

        private Header(int type) {
            mType = type;
            mMoney = new Money();
        }

        private void addMoney(String currency, long money) {
            mMoney.addMoney(currency, money);
        }
    }
}