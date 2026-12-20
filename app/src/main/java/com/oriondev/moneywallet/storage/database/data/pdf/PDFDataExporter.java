package com.oriondev.moneywallet.storage.database.data.pdf;

import android.content.Context;
import android.database.Cursor;

import com.oriondev.moneywallet.R;
import com.oriondev.moneywallet.model.Wallet;
import com.oriondev.moneywallet.storage.database.data.AbstractDataExporter;
import com.oriondev.moneywallet.storage.database.data.Constants;
import com.oriondev.moneywallet.utils.DateUtils;
import com.oriondev.moneywallet.utils.MoneyFormatter;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * Created by andrea on 22/12/18.
 */
public class PDFDataExporter extends AbstractDataExporter {

    private static final String PEOPLE_SEPARATOR = ", ";

    private final File mOutputFile;
    private final MoneyFormatter mMoneyFormatter;
    private final Date mStartDate;
    private final Date mEndDate;
    private final PdfReportParts mParts;
    private final boolean mLandscape;
    private final List<WalletSection> mSections = new ArrayList<>();
    private final List<Wallet> mWallets = new ArrayList<>();

    public PDFDataExporter(Context context, File folder, Date startDate, Date endDate, PdfReportParts parts, boolean landscape) throws IOException {
        super(context, folder);
        mOutputFile = new File(folder, getDefaultFileName(".pdf"));
        mMoneyFormatter = MoneyFormatter.getInstance();
        mMoneyFormatter.setHideAmountsEnabled(false);
        mStartDate = startDate;
        mEndDate = endDate;
        mParts = parts;
        mLandscape = landscape;
    }

    @Override
    public boolean isMultiWalletSupported() {
        return true;
    }

    @Override
    public String[] getColumns(boolean uniqueWallet, String[] optionalColumns) {
        List<String> contractColumns = new ArrayList<>();
        contractColumns.add(Constants.COLUMN_DATETIME);
        contractColumns.add(Constants.COLUMN_CATEGORY);
        contractColumns.add(Constants.COLUMN_MONEY);
        if (uniqueWallet) {
            contractColumns.add(Constants.COLUMN_WALLET);
        }
        contractColumns.add(Constants.COLUMN_DESCRIPTION);
        appendOptionalColumns(contractColumns, optionalColumns);
        return contractColumns.toArray(new String[contractColumns.size()]);
    }

    @Override
    public void exportData(Cursor cursor, String[] columns, Wallet... wallets) throws IOException {
        mSections.add(new WalletSection(getTitle(wallets), readTable(cursor, columns),
                TransactionAmount.readAll(cursor, DateUtils.getSQLDateTimeString(new Date()))));
        if (wallets != null) {
            Collections.addAll(mWallets, wallets);
        }
    }

    TransactionTable readTable(Cursor cursor, String[] columns) {
        return TransactionTable.read(cursor, columns,
                (row, column) -> getColumnValue(row, column, mMoneyFormatter, PEOPLE_SEPARATOR),
                this::getColumnHeader);
    }

    PdfReport planReport() {
        List<WalletBalance> balances = WalletBalanceQuery.read(getContext().getContentResolver(), mWallets, mStartDate, mEndDate);
        Map<Long, String> parentNames = mParts.getCategories()
                ? TopCategoryNameQuery.read(getContext().getContentResolver()) : Collections.<Long, String>emptyMap();
        return new ReportPlanner(getContext(), mMoneyFormatter).plan(mParts, getTitle(mWallets.toArray(new Wallet[0])),
                mStartDate, mEndDate, new Date(), mSections, balances, parentNames);
    }

    private String getTitle(Wallet... wallets) {
        StringBuilder titleBuilder = new StringBuilder();
        if (wallets != null && wallets.length > 0) {
            for (Wallet wallet : wallets) {
                if (titleBuilder.length() != 0) {
                    titleBuilder.append(", ");
                }
                titleBuilder.append(wallet.getName());
            }
        } else {
            titleBuilder.append(getContext().getString(R.string.hint_unknown));
        }
        return titleBuilder.toString();
    }

    @Override
    public void close() throws IOException {
        new TransactionPdfWriter(getContext(), mLandscape).writeReport(planReport(), mOutputFile);
    }

    @Override
    public File getOutputFile() {
        return mOutputFile;
    }

    @Override
    public String getResultType() {
        return "application/pdf";
    }
}
