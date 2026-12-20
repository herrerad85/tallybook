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

package com.oriondev.moneywallet.ui.adapter.recycler

import android.database.Cursor
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import androidx.constraintlayout.helper.widget.Flow
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.graphics.ColorUtils
import androidx.core.text.BidiFormatter
import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.RecyclerView
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Money
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.storage.wrapper.AbstractHeaderCursor
import com.oriondev.moneywallet.storage.wrapper.CurrencyHeaderCursor
import com.oriondev.moneywallet.storage.wrapper.TransactionHeaderCursor
import com.oriondev.moneywallet.ui.view.theme.ThemeEngine
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateFormatter
import com.oriondev.moneywallet.utils.DateUtils
import com.oriondev.moneywallet.utils.IconLoader
import com.oriondev.moneywallet.utils.MoneyFormatter

import java.util.ArrayList
import java.util.Date
import java.util.HashSet

/**
 * Created by andrea on 03/03/18.
 */
class TransactionCursorAdapter : AbstractCursorAdapter<RecyclerView.ViewHolder> {

    companion object {

        // after the two values the cursors carry in their item type column
        private const val TYPE_CURRENCY_HEADER = 2

        private const val HEADER_ALPHA_LIGHT = 0x29
        private const val HEADER_ALPHA_DARK = 0x1F

        /**
         * The key a period is stored under: the grouping it was drawn with, then the date it starts
         * on. The grouping is part of it because a day and the month it opens start on the same date,
         * and folding one must not fold the other when the user changes the grouping and comes back.
         */
        private fun periodKey(groupType: Int, startDate: String?): String {
            return groupType.toString() + ":" + startDate
        }

        private fun headerColor(): Int {
            when (ThemeEngine.getTheme().mode) {
                ThemeEngine.Mode.DARK,
                ThemeEngine.Mode.DEEP_DARK ->
                    return ColorUtils.setAlphaComponent(Color.WHITE, HEADER_ALPHA_DARK)
                else ->
                    return ColorUtils.setAlphaComponent(ThemeEngine.getTheme().colorPrimary, HEADER_ALPHA_LIGHT)
            }
        }

        /**
         * The lines a figure takes, one for each currency it holds.
         */
        @JvmStatic
        internal fun lines(money: Money): Int {
            return Math.max(1, money.numberOfCurrencies)
        }

        /**
         * Whether this figure came to nothing. A period with no rows of this kind holds no currency
         * at all, and one whose rows cancelled holds a currency at zero, which on the Total wallet
         * is what a transfer between two counted wallets in the same currency does.
         */
        @JvmStatic
        internal fun isZero(money: Money): Boolean {
            for (amount in money.currencyMoneys.values) {
                if (amount != 0L) {
                    return false
                }
            }
            return true
        }

        /**
         * The figure itself, or a zero in the currencies the difference was counted in when the
         * figure holds none of its own. An amount with no currency in it renders as the placeholder
         * for a value nobody knows, and a stretch that only spent has a known zero income.
         *
         * The zero is put here and not into the running totals because a figure that has rows of
         * its own must not gain a currency it has none in, which is what putting it in the totals
         * did. A figure with no rows at all still takes every currency the header counted, so on a
         * header counting two it reads as two zeros and is cut off the way any long figure is.
         */
        @JvmStatic
        internal fun orZero(money: Money, counted: Money): Money {
            if (money.numberOfCurrencies > 0) {
                return money
            }
            val zero = Money()
            for (currency in counted.currencies) {
                zero.addMoney(currency, 0)
            }
            return zero
        }
    }

    private val mActionListener: ActionListener?
    private val mHeaderOpensReport: Boolean
    private val mHeaderFolds: Boolean

    private var mIndexType = 0
    private var mIndexHeaderStartDate = 0
    private var mIndexHeaderEndDate = 0
    private var mIndexHeaderMoney = 0
    private var mIndexHeaderIncome = 0
    private var mIndexHeaderExpense = 0
    private var mIndexHeaderTransfer = 0
    private var mIndexHeaderGroupType = 0
    private var mIndexHeaderCurrency = 0
    private var mIndexCategoryName = 0
    private var mIndexCategoryIcon = 0
    private var mIndexTransactionId = 0
    private var mIndexTransactionType = 0
    private var mIndexTransactionDirection = 0
    private var mIndexTransactionDescription = 0
    private var mIndexTransactionDate = 0
    private var mIndexTransactionMoney = 0
    private var mIndexCurrency = 0
    private var mIndexSplitCategories = 0
    private var mIndexTransferWalletName = 0
    private var mIndexTransferDirection = 0
    private var mIndexConfirmed = 0
    private var mIndexItemBalance = 0

    private var mMoneyFormatter: MoneyFormatter

    /**
     * Cursor row of each row on screen, in order. Hiding a period's transactions leaves their
     * cursor rows out of this list, so every position this adapter is asked about is read
     * through it.
     */
    private val mVisibleRows: MutableList<Int> = ArrayList()

    /**
     * Keys of the periods whose transactions are hidden, as of the last rebuild. Read from the
     * preference every time instead of kept, because the two lists that fold periods with this
     * adapter, the transactions list and a filtered transactions list, share one stored set and
     * are alive at once, since the filtered list opens over the main one. An adapter that
     * trusted its own copy would write the others' hiding away.
     */
    private val mCollapsedPeriods: MutableSet<String> = HashSet()

    private val mSelectedIds: MutableSet<Long> = HashSet()

    constructor(actionListener: ActionListener?) : this(actionListener, false)

    constructor(actionListener: ActionListener?, headerOpensReport: Boolean) : this(actionListener, headerOpensReport, true)

    /**
     * Three of the four screens using this adapter answer a header click with an empty method, so
     * the report icon and the click both wait to be asked for. A screen that shows the icon has to
     * open something from onHeaderClick, and one that does not must not show it.
     */
    constructor(actionListener: ActionListener?, headerOpensReport: Boolean, headerFolds: Boolean) : super(null, Contract.Transaction.ID) {
        mActionListener = actionListener
        mHeaderOpensReport = headerOpensReport
        mHeaderFolds = headerFolds
        mMoneyFormatter = MoneyFormatter.getInstance()
        // the header figures are the only ones here that can hold more than one currency
        mMoneyFormatter.setDivider("\n")
    }

    override fun onLoadColumnIndices(cursor: Cursor) {
        mIndexType = cursor.getColumnIndex(TransactionHeaderCursor.COLUMN_ITEM_TYPE)
        mIndexHeaderStartDate = cursor.getColumnIndex(TransactionHeaderCursor.COLUMN_HEADER_START_DATE)
        mIndexHeaderEndDate = cursor.getColumnIndex(TransactionHeaderCursor.COLUMN_HEADER_END_DATE)
        mIndexHeaderMoney = cursor.getColumnIndex(TransactionHeaderCursor.COLUMN_HEADER_MONEY)
        mIndexHeaderIncome = cursor.getColumnIndex(TransactionHeaderCursor.COLUMN_HEADER_INCOME)
        mIndexHeaderExpense = cursor.getColumnIndex(TransactionHeaderCursor.COLUMN_HEADER_EXPENSE)
        mIndexHeaderTransfer = cursor.getColumnIndex(TransactionHeaderCursor.COLUMN_HEADER_TRANSFER)
        mIndexHeaderGroupType = cursor.getColumnIndex(TransactionHeaderCursor.COLUMN_HEADER_GROUP_TYPE)
        mIndexHeaderCurrency = cursor.getColumnIndex(CurrencyHeaderCursor.COLUMN_HEADER_CURRENCY)
        mIndexCategoryName = cursor.getColumnIndex(Contract.Transaction.CATEGORY_NAME)
        mIndexCategoryIcon = cursor.getColumnIndex(Contract.Transaction.CATEGORY_ICON)
        mIndexTransactionId = cursor.getColumnIndex(Contract.Transaction.ID)
        mIndexTransactionType = cursor.getColumnIndex(Contract.Transaction.TYPE)
        mIndexTransactionDirection = cursor.getColumnIndex(Contract.Transaction.DIRECTION)
        mIndexTransactionDescription = cursor.getColumnIndex(Contract.Transaction.DESCRIPTION)
        mIndexTransactionDate = cursor.getColumnIndex(Contract.Transaction.DATE)
        mIndexTransactionMoney = cursor.getColumnIndex(Contract.Transaction.MONEY)
        mIndexCurrency = cursor.getColumnIndex(Contract.Transaction.WALLET_CURRENCY)
        mIndexSplitCategories = cursor.getColumnIndex(Contract.Transaction.SPLIT_CATEGORIES)
        mIndexTransferWalletName = cursor.getColumnIndex(Contract.Transaction.TRANSFER_WALLET_NAME)
        mIndexTransferDirection = cursor.getColumnIndex(Contract.Transaction.TRANSFER_DIRECTION)
        mIndexConfirmed = cursor.getColumnIndex(Contract.Transaction.CONFIRMED)
        mIndexItemBalance = cursor.getColumnIndex(TransactionHeaderCursor.COLUMN_ITEM_BALANCE)
        // The superclass calls this from two places: when it takes a new cursor, after that
        // cursor is in place and before it tells the list anything changed, and from its own
        // constructor. The constructor call cannot land here, because this adapter is always
        // built with no cursor and the fields the walk below needs do not exist until super
        // returns.
        rebuildVisibleRows()
        dropSelectedIdsNotOnScreen()
    }

    // ponytail: pages every row on screen on the main thread, but only while something is selected
    private fun dropSelectedIdsNotOnScreen() {
        // no data yet means a restored selection still waits for its first load
        if (mSelectedIds.isEmpty() || !isDataValid()) {
            return
        }
        val onScreen: MutableSet<Long> = HashSet()
        for (position in 0 until itemCount) {
            val cursorPosition = cursorPosition(position)
            if (!isItemAt(cursorPosition)) {
                continue
            }
            val cursor = getSafeCursor(cursorPosition)
            if (cursor != null) {
                onScreen.add(cursor.getLong(mIndexTransactionId))
            }
        }
        if (mSelectedIds.retainAll(onScreen) && mActionListener != null) {
            mActionListener.onSelectionChanged(mSelectedIds.size)
        }
    }

    private fun isItemAt(cursorPosition: Int): Boolean {
        return mIndexType == -1 || !(getCursor() as AbstractHeaderCursor<*>).isHeaderAt(cursorPosition)
    }

    private fun isSelectable(cursor: Cursor): Boolean {
        // a transfer leg is refused by the database, so it is refused here before it can be picked
        return cursor.getInt(mIndexTransactionType) != Contract.TransactionType.TRANSFER
    }

    fun isSwipeable(position: Int): Boolean {
        val cursorPosition = cursorPosition(position)
        if (!isDataValid() || !mSelectedIds.isEmpty() || !isItemAt(cursorPosition)) {
            return false
        }
        val cursor = getSafeCursor(cursorPosition)
        return cursor != null && isSelectable(cursor)
    }

    fun getSelectedIds(): LongArray {
        val ids = LongArray(mSelectedIds.size)
        var index = 0
        for (id in mSelectedIds) {
            ids[index++] = id
        }
        return ids
    }

    fun setSelectedIds(ids: LongArray) {
        mSelectedIds.clear()
        for (id in ids) {
            mSelectedIds.add(id)
        }
        if (getCursor() != null) {
            dropSelectedIdsNotOnScreen()
        }
        notifySelectionChanged()
    }

    fun clearSelection() {
        if (!mSelectedIds.isEmpty()) {
            mSelectedIds.clear()
            notifySelectionChanged()
        }
    }

    fun selectAll() {
        for (position in 0 until itemCount) {
            val cursorPosition = cursorPosition(position)
            if (!isItemAt(cursorPosition)) {
                continue
            }
            val cursor = getSafeCursor(cursorPosition)
            if (cursor != null && isSelectable(cursor)) {
                mSelectedIds.add(cursor.getLong(mIndexTransactionId))
            }
        }
        notifySelectionChanged()
    }

    private fun notifySelectionChanged() {
        notifyDataSetChanged()
        if (mActionListener != null) {
            mActionListener.onSelectionChanged(mSelectedIds.size)
        }
    }

    private fun rebuildVisibleRows() {
        mVisibleRows.clear()
        mCollapsedPeriods.clear()
        mCollapsedPeriods.addAll(PreferenceManager.getCollapsedPeriods())
        val cursor = getCursor()
        if (cursor == null) {
            return
        }
        if (mIndexType == -1) {
            return
        }
        // Moving the wrapper to an item row moves the SQLite cursor under it, so asking every row
        // what it is paged the whole result set on the main thread on every load. The header rows
        // are the only ones this walk reads, and the wrapper names them without being moved.
        val headerCursor = cursor as AbstractHeaderCursor<*>
        var headerIsCollapsed = false
        for (position in 0 until cursor.count) {
            if (headerCursor.isHeaderAt(position)) {
                // a currency header has no period, so it never folds
                if (mHeaderFolds && mIndexHeaderCurrency == -1) {
                    cursor.moveToPosition(position)
                    headerIsCollapsed = mCollapsedPeriods.contains(periodKey(
                            cursor.getInt(mIndexHeaderGroupType),
                            cursor.getString(mIndexHeaderStartDate)))
                }
                mVisibleRows.add(position)
            } else if (!headerIsCollapsed) {
                mVisibleRows.add(position)
            }
        }
    }

    /**
     * Draws the rows again against what is stored now. The list this adapter is in is not the
     * only one reading that store, so a list coming back to the front has to ask again instead
     * of drawing what it last built. A set that has not changed is left alone, because the main
     * list calls this every time it resumes, and rebuilding walks the whole cursor and rebinds
     * every row on the main thread. Without that, every return from a transaction, the report or
     * the settings paid for a fold nobody had made.
     */
    fun reloadCollapsedPeriods() {
        if (PreferenceManager.getCollapsedPeriods() == mCollapsedPeriods) {
            return
        }
        rebuildVisibleRows()
        dropSelectedIdsNotOnScreen()
        notifyDataSetChanged()
    }

    internal fun togglePeriod(key: String) {
        // Read, change, write, so that the other list this adapter shares the stored set with
        // keeps its own hiding.
        val stored = PreferenceManager.getCollapsedPeriods()
        if (!stored.remove(key)) {
            stored.add(key)
        }
        PreferenceManager.setCollapsedPeriods(stored)
        rebuildVisibleRows()
        dropSelectedIdsNotOnScreen()
        notifyDataSetChanged()
    }

    /**
     * The cursor row an on screen position stands for, or -1 when there is none. Everything that
     * takes an on screen position goes through this, and so does every read of the cursor from a
     * click.
     */
    private fun cursorPosition(position: Int): Int {
        if (mIndexType == -1) {
            // The search results, unless an amount sort mixes currencies, hand this adapter a plain
            // cursor with no header rows, so nothing folds and positions map straight through. The
            // search rebuilds its cursor per keystroke, so a boxed copy of every row there would be
            // paid per character.
            return position
        }
        return if (position >= 0 && position < mVisibleRows.size) mVisibleRows[position] else -1
    }

    override fun getItemCount(): Int {
        // Guarded, because a cursor swapped away for null leaves the rows built for it behind,
        // since the superclass only walks a cursor it actually has.
        if (!isDataValid()) {
            return 0
        }
        return if (mIndexType == -1) getCursor()!!.count else mVisibleRows.size
    }

    override fun getItemId(position: Int): Long {
        return super.getItemId(cursorPosition(position))
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        super.onBindViewHolder(holder, cursorPosition(position))
    }

    override fun onBindViewHolder(viewHolder: RecyclerView.ViewHolder, cursor: Cursor) {
        if (viewHolder is HeaderViewHolder) {
            onBindHeaderViewHolder(viewHolder, cursor)
        } else if (viewHolder is CurrencyHeaderViewHolder) {
            onBindCurrencyHeaderViewHolder(viewHolder, cursor)
        } else if (viewHolder is TransactionViewHolder) {
            onBindItemViewHolder(viewHolder, cursor)
        }
    }

    private fun onBindItemViewHolder(holder: TransactionViewHolder, cursor: Cursor) {
        val icon = IconLoader.parse(cursor.getString(mIndexCategoryIcon))
        IconLoader.loadInto(icon, holder.mAvatarImageView)
        val transferWalletName = if (mIndexTransferWalletName != -1) cursor.getString(mIndexTransferWalletName) else null
        if (transferWalletName != null) {
            holder.mPrimaryTextView.text = holder.itemView.resources.getString(
                    if (cursor.getInt(mIndexTransferDirection) == Contract.Direction.EXPENSE)
                            R.string.adapter_transfer_to_wallet else R.string.adapter_transfer_from_wallet,
                    BidiFormatter.getInstance().unicodeWrap(transferWalletName))
        } else {
            holder.mPrimaryTextView.text = cursor.getString(mIndexCategoryName)
        }
        holder.mSecondaryTextView.text = cursor.getString(mIndexTransactionDescription)
        val splitCategories = if (mIndexSplitCategories != -1) cursor.getInt(mIndexSplitCategories) else 0
        if (splitCategories > 0) {
            holder.mSplitImageView.visibility = View.VISIBLE
            holder.mSplitImageView.contentDescription = holder.itemView.resources.getQuantityString(
                    R.plurals.description_split_categories, splitCategories, splitCategories)
        } else {
            holder.mSplitImageView.visibility = View.GONE
            holder.mSplitImageView.contentDescription = null
        }
        if (mIndexConfirmed != -1 && cursor.getInt(mIndexConfirmed) == 0) {
            holder.mUnconfirmedImageView.visibility = View.VISIBLE
            holder.mUnconfirmedImageView.contentDescription =
                    holder.itemView.resources.getString(R.string.search_value_unconfirmed)
        } else {
            holder.mUnconfirmedImageView.visibility = View.GONE
            holder.mUnconfirmedImageView.contentDescription = null
        }
        if (DateUtils.isDatedAhead(cursor.getString(mIndexTransactionDate), DateUtils.getSQLDateTimeString(Date()))) {
            holder.mFutureImageView.visibility = View.VISIBLE
            holder.mFutureImageView.contentDescription =
                    holder.itemView.resources.getString(R.string.description_dated_ahead)
        } else {
            holder.mFutureImageView.visibility = View.GONE
            holder.mFutureImageView.contentDescription = null
        }
        val currency = CurrencyManager.getCurrency(cursor.getString(mIndexCurrency))
        val money = cursor.getLong(mIndexTransactionMoney)
        if (transferWalletName != null) {
            mMoneyFormatter.applyNeutral(holder.mMoneyTextView, currency, money,
                    if (cursor.getInt(mIndexTransactionDirection) == Contract.Direction.INCOME)
                            MoneyFormatter.TintMode.INCOME else MoneyFormatter.TintMode.EXPENSE)
        } else if (cursor.getInt(mIndexTransactionDirection) == Contract.Direction.INCOME) {
            mMoneyFormatter.applyTintedIncome(holder.mMoneyTextView, currency, money)
        } else {
            mMoneyFormatter.applyTintedExpense(holder.mMoneyTextView, currency, money)
        }
        if (mIndexItemBalance != -1 && !cursor.isNull(mIndexItemBalance)) {
            mMoneyFormatter.applyNotTinted(holder.mBalanceTextView, currency, cursor.getLong(mIndexItemBalance))
            holder.mBalanceTextView.contentDescription = holder.itemView.resources.getString(
                    R.string.description_balance, holder.mBalanceTextView.text)
            holder.mBalanceTextView.visibility = View.VISIBLE
        } else {
            holder.mBalanceTextView.visibility = View.GONE
            holder.mBalanceTextView.contentDescription = null
        }
        val date = DateUtils.getDateFromSQLDateTimeString(cursor.getString(mIndexTransactionDate))
        DateFormatter.applyDate(holder.mDateTextView, date)
        holder.itemView.isActivated = mSelectedIds.contains(cursor.getLong(mIndexTransactionId))
    }

    /**
     * The currency's name and code, or the code alone when this installation does not know it.
     */
    private fun onBindCurrencyHeaderViewHolder(holder: CurrencyHeaderViewHolder, cursor: Cursor) {
        val iso = cursor.getString(mIndexHeaderCurrency)
        val currency = CurrencyManager.getCurrency(iso)
        holder.mTextView.text = if (currency != null)
                holder.itemView.context.getString(R.string.search_currency_header, currency.name, iso)
                else iso
    }

    private fun onBindHeaderViewHolder(holder: HeaderViewHolder, cursor: Cursor) {
        val start = DateUtils.getDateFromSQLDateTimeString(cursor.getString(mIndexHeaderStartDate))
        val end = DateUtils.getDateFromSQLDateTimeString(cursor.getString(mIndexHeaderEndDate))
        DateFormatter.applyDateRange(holder.mLeftTextView, start, end)
        val money = Money.parse(cursor.getString(mIndexHeaderMoney))
        // untinted, because with the plus and minus setting off, which is the default, this
        // class shows a sign on an amount it does not color and leaves the sign off one it
        // does. A tinted difference printed 45.00 for a stretch that spent 45 and earned
        // nothing, and left the color to say which way it went, on a line whose other two
        // figures are colored whatever they hold
        mMoneyFormatter.applyNotTinted(holder.mRightTextView, money)
        val income = orZero(Money.parse(cursor.getString(mIndexHeaderIncome)), money)
        val expense = orZero(Money.parse(cursor.getString(mIndexHeaderExpense)), money)
        // the plain buffer, since with a SPANNABLE one the text is laid out past maxLines and
        // the view cuts it off with no ellipsis, whole currencies included
        holder.mIncomeTextView.text = mMoneyFormatter.getTintedString(income,
                MoneyFormatter.TintMode.INCOME)
        holder.mExpenseTextView.text = mMoneyFormatter.getTintedString(expense,
                MoneyFormatter.TintMode.EXPENSE)
        val transfer = Money.parse(cursor.getString(mIndexHeaderTransfer))
        // A period that moved nothing between wallets says nothing, so the two views go with
        // each other. Untinted for the same reason the total above it is: a tinted amount
        // drops its sign with the plus and minus setting off, which is the default, and the
        // word Transfers does not say which way the money went, so an outgoing transfer would
        // read exactly like an incoming one with only the color to tell them apart. The two
        // figures beside it are tinted because their own labels carry the direction.
        if (isZero(transfer)) {
            holder.mTransferLayout.visibility = View.GONE
        } else {
            holder.mTransferLayout.visibility = View.VISIBLE
            mMoneyFormatter.applyNotTinted(holder.mTransferTextView, transfer)
        }
        // A figure holding several currencies prints one per line, and then every box takes a
        // line of its own and the fold arrow stays level with the date instead of centering in a
        // row several lines tall. A row where every figure holds one currency is left as it was.
        holder.mRightTextView.maxLines = lines(money)
        holder.mIncomeTextView.maxLines = lines(income)
        holder.mExpenseTextView.maxLines = lines(expense)
        holder.mTransferTextView.maxLines = lines(transfer)
        val stacked = lines(money) > 1 || lines(income) > 1 || lines(expense) > 1
                || (!isZero(transfer) && lines(transfer) > 1)
        // -1 is the Flow's own default, no limit
        holder.mSummaryFlow.setMaxElementsWrap(if (stacked) 1 else -1)
        val toggle =
                holder.mPeriodToggle.layoutParams as ConstraintLayout.LayoutParams
        toggle.bottomToBottom = if (stacked) ConstraintLayout.LayoutParams.UNSET
                else ConstraintLayout.LayoutParams.PARENT_ID
        holder.mPeriodToggle.layoutParams = toggle
        bindPeriodToggle(holder, cursor)
    }

    private fun bindPeriodToggle(holder: HeaderViewHolder, cursor: Cursor) {
        val collapsed = mCollapsedPeriods.contains(periodKey(
                cursor.getInt(mIndexHeaderGroupType), cursor.getString(mIndexHeaderStartDate)))
        holder.mPeriodToggle.rotation = if (collapsed) 0f else 180f
        // Named, because a screen reader reaches the arrow on its own and every one of them
        // would otherwise read the same words. The date range is the one the row just drew.
        holder.mPeriodToggle.contentDescription = holder.itemView.context.getString(
                if (collapsed) R.string.description_show_period_transactions
                        else R.string.description_hide_period_transactions,
                holder.mLeftTextView.text)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        if (viewType == TransactionHeaderCursor.TYPE_HEADER) {
            val itemView = inflater.inflate(R.layout.adapter_transaction_header_item, parent, false)
            return HeaderViewHolder(itemView)
        } else if (viewType == TransactionHeaderCursor.TYPE_ITEM) {
            val itemView = inflater.inflate(R.layout.adapter_transaction_item, parent, false)
            return TransactionViewHolder(itemView)
        } else if (viewType == TYPE_CURRENCY_HEADER) {
            val itemView = inflater.inflate(R.layout.adapter_currency_header_item, parent, false)
            return CurrencyHeaderViewHolder(itemView)
        } else {
            throw IllegalArgumentException("Invalid view type: " + viewType)
        }
    }

    override fun getItemViewType(position: Int): Int {
        if (mIndexType != -1) {
            val type = getSafeCursor(cursorPosition(position))!!.getInt(mIndexType)
            return if (type == TransactionHeaderCursor.TYPE_HEADER && mIndexHeaderCurrency != -1) TYPE_CURRENCY_HEADER else type
        } else {
            return TransactionHeaderCursor.TYPE_ITEM
        }
    }

    inner class HeaderViewHolder internal constructor(itemView: View) : RecyclerView.ViewHolder(itemView), View.OnClickListener {

        internal val mLeftTextView: TextView = itemView.findViewById(R.id.left_text_view)
        internal val mRightTextView: TextView = itemView.findViewById(R.id.right_text_view)
        internal val mIncomeTextView: TextView = itemView.findViewById(R.id.income_text_view)
        internal val mExpenseTextView: TextView = itemView.findViewById(R.id.expense_text_view)
        internal val mTransferLayout: View = itemView.findViewById(R.id.transfer_summary_layout)
        internal val mTransferTextView: TextView = itemView.findViewById(R.id.transfer_text_view)
        internal val mSummaryFlow: Flow = itemView.findViewById(R.id.summary_flow)
        internal val mPeriodToggle: ImageView = itemView.findViewById(R.id.period_toggle_image_view)

        init {
            // Its own listener, because a tap on the row still means what it always did: open
            // the report of this period, or nothing at all.
            mPeriodToggle.setOnClickListener(object : View.OnClickListener {

                override fun onClick(view: View) {
                    val cursor = getSafeCursor(cursorPosition(adapterPosition))
                    if (cursor != null) {
                        togglePeriod(periodKey(cursor.getInt(mIndexHeaderGroupType),
                                cursor.getString(mIndexHeaderStartDate)))
                    }
                }

            })
            itemView.findViewById<View>(R.id.report_image_view)
                    .visibility = if (mHeaderOpensReport) View.VISIBLE else View.GONE
            mPeriodToggle.visibility = if (mHeaderFolds) View.VISIBLE else View.GONE
            val background = ColorDrawable(headerColor())
            if (mHeaderOpensReport) {
                val ripple = itemView.background
                itemView.background = null
                itemView.background = LayerDrawable(arrayOf<Drawable?>(background, ripple))
                itemView.setOnClickListener(this)
            } else {
                // no destination, so the row keeps its ripple to itself
                itemView.background = background
            }
        }

        override fun onClick(v: View) {
            if (mActionListener != null) {
                val cursor = getSafeCursor(cursorPosition(adapterPosition))
                if (cursor != null) {
                    val start = DateUtils.getDateFromSQLDateTimeString(cursor.getString(mIndexHeaderStartDate))
                    val end = DateUtils.getDateFromSQLDateTimeString(cursor.getString(mIndexHeaderEndDate))
                    mActionListener.onHeaderClick(start, end)
                }
            }
        }
    }

    class CurrencyHeaderViewHolder internal constructor(itemView: View) : RecyclerView.ViewHolder(itemView) {

        internal val mTextView: TextView = itemView as TextView

        init {
            ViewCompat.setAccessibilityHeading(itemView, true)
        }
    }

    inner class TransactionViewHolder internal constructor(itemView: View) : RecyclerView.ViewHolder(itemView), View.OnClickListener, View.OnLongClickListener {

        internal val mAvatarImageView: ImageView = itemView.findViewById(R.id.avatar_image_view)
        internal val mPrimaryTextView: TextView = itemView.findViewById(R.id.primary_text_view)
        internal val mSplitImageView: ImageView = itemView.findViewById(R.id.split_image_view)
        internal val mUnconfirmedImageView: ImageView = itemView.findViewById(R.id.unconfirmed_image_view)
        internal val mFutureImageView: ImageView = itemView.findViewById(R.id.future_image_view)
        internal val mMoneyTextView: TextView = itemView.findViewById(R.id.money_text_view)
        internal val mSecondaryTextView: TextView = itemView.findViewById(R.id.secondary_text_view)
        internal val mBalanceTextView: TextView = itemView.findViewById(R.id.balance_text_view)
        internal val mDateTextView: TextView = itemView.findViewById(R.id.date_text_view)

        init {
            val selected = StateListDrawable()
            selected.addState(intArrayOf(android.R.attr.state_activated),
                    ColorDrawable(ThemeEngine.getTheme().colorRipple))
            val ripple = itemView.background
            itemView.background = null
            itemView.background = LayerDrawable(arrayOf<Drawable?>(selected, ripple))
            itemView.setOnClickListener(this)
            itemView.setOnLongClickListener(this)
        }

        override fun onClick(v: View) {
            if (mActionListener != null) {
                val cursor = getSafeCursor(cursorPosition(adapterPosition))
                if (cursor == null) {
                    return
                }
                if (mSelectedIds.isEmpty()) {
                    mActionListener.onTransactionClick(cursor.getLong(mIndexTransactionId))
                } else if (isSelectable(cursor)) {
                    val id = cursor.getLong(mIndexTransactionId)
                    if (!mSelectedIds.remove(id)) {
                        mSelectedIds.add(id)
                    }
                    notifySelectionChanged()
                }
            }
        }

        override fun onLongClick(v: View): Boolean {
            val cursor = getSafeCursor(cursorPosition(adapterPosition))
            if (cursor == null || !isSelectable(cursor)) {
                return false
            }
            if (mSelectedIds.add(cursor.getLong(mIndexTransactionId))) {
                notifySelectionChanged()
            }
            return true
        }
    }

    interface ActionListener {

        fun onHeaderClick(startDate: Date, endDate: Date)

        fun onTransactionClick(id: Long)

        fun onSelectionChanged(count: Int)
    }
}
