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

package com.oriondev.moneywallet.ui.fragment.multipanel

import android.annotation.SuppressLint
import android.app.Activity
import android.content.res.ColorStateList
import android.database.Cursor
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.TextUtils
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.InputMethodManager
import android.widget.HorizontalScrollView
import android.widget.TextView

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.os.BundleCompat
import androidx.core.view.OneShotPreDrawListener
import androidx.core.widget.TextViewCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.loader.app.LoaderManager
import androidx.loader.content.Loader
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.background.SearchCategoryLoader
import com.oriondev.moneywallet.background.SearchCursorLoader
import com.oriondev.moneywallet.background.SearchRailLoader
import com.oriondev.moneywallet.model.Category
import com.oriondev.moneywallet.model.Icon
import com.oriondev.moneywallet.model.Money
import com.oriondev.moneywallet.model.SearchFilter
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.picker.CategoryPicker
import com.oriondev.moneywallet.picker.WalletPicker
import com.oriondev.moneywallet.ui.activity.SearchActivity
import com.oriondev.moneywallet.ui.adapter.recycler.AbstractCursorAdapter
import com.oriondev.moneywallet.ui.adapter.recycler.TransactionCursorAdapter
import com.oriondev.moneywallet.ui.fragment.base.MultiPanelCursorListItemFragment
import com.oriondev.moneywallet.ui.fragment.base.SecondaryPanelFragment
import com.oriondev.moneywallet.ui.fragment.base.TransactionSelectionMode
import com.oriondev.moneywallet.ui.fragment.base.TransactionSwipeCallback
import com.oriondev.moneywallet.ui.fragment.secondary.TransactionItemFragment
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView
import com.oriondev.moneywallet.ui.view.theme.ITheme
import com.oriondev.moneywallet.ui.view.theme.ThemeEngine
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.IconLoader
import com.oriondev.moneywallet.utils.MoneyFormatter
import com.oriondev.moneywallet.utils.SystemBars

import java.math.BigDecimal
import java.text.NumberFormat
import java.util.ArrayList
import java.util.Arrays
import java.util.Date

/**
 * The search screen. A result opens in the same transaction panel the transaction list and the
 * calendar open, so a result can be duplicated and deleted and not only edited.
 */
class SearchMultiPanelFragment : MultiPanelCursorListItemFragment(), TransactionCursorAdapter.ActionListener, WalletPicker.SingleWalletController, CategoryPicker.Controller {

    companion object {

        private const val SS_FILTER = "SearchMultiPanelFragment::SavedState::Filter"

        private const val SECONDARY_PANEL_TAG = "SearchMultiPanelFragment::Tag::SecondaryPanel"

        private const val SUMMARY_SEPARATOR = "  \u00B7  "

        private const val CHIP_ICON_SIZE_DP = 18f

        // in the order of SearchFilter.Sort
        private val SORT_NAMES = intArrayOf(R.string.search_sort_newest,
                R.string.search_sort_oldest, R.string.search_sort_category,
                R.string.search_sort_largest, R.string.search_sort_smallest)

        // 24 and 60001 are taken by the list and the current wallet
        private const val RAIL_LOADER_ID = 60002

        /**
         * Brings the chip into view on the scroll view's next layout with a width. A posted scroll
         * would move nothing while a result keeps the rail in a hidden panel, never laid out.
         */
        private fun showChipOnNextLayout(scrollView: HorizontalScrollView?, chip: Chip?) {
            scrollView!!.addOnLayoutChangeListener(object : View.OnLayoutChangeListener {

                override fun onLayoutChange(view: View?, left: Int, top: Int, right: Int, bottom: Int, oldLeft: Int, oldTop: Int, oldRight: Int, oldBottom: Int) {
                    if (right - left <= 0) {
                        return
                    }
                    view!!.removeOnLayoutChangeListener(this)
                    val bounds = Rect(chip!!.left, chip.top, chip.right, chip.bottom)
                    scrollView.requestChildRectangleOnScreen(chip.parent as View, bounds, true)
                }

            })
        }

        private fun formatAmount(amount: BigDecimal?): String {
            val format = NumberFormat.getNumberInstance()
            format.setMaximumFractionDigits(Math.max(0, amount!!.scale()))
            return format.format(amount)
        }

        /**
         * The names of the ids in list order, or the type's title until the names load.
         */
        private fun joinNames(fragment: Fragment, names: Map<Long, String?>?, ids: Set<Long>, @StringRes title: Int): String {
            val picked: MutableList<String?> = ArrayList()
            if (names != null) {
                for (entry in names.entries) {
                    if (ids.contains(entry.key)) {
                        picked.add(entry.value)
                    }
                }
            }
            return if (picked.isEmpty()) fragment.getString(title) else TextUtils.join(", ", picked)
        }

        private fun contains(view: View?, rawX: Float, rawY: Float): Boolean {
            val location = IntArray(2)
            view!!.getLocationOnScreen(location)
            return rawX >= location[0] && rawX < location[0] + view.width
                    && rawY >= location[1] && rawY < location[1] + view.height
        }
    }

    /**
     * A chip on the rail after the All and Any toggle, which opens its type's editor.
     */
    private abstract class Slot(@StringRes title: Int, @DrawableRes icon: Int, editor: Class<out SearchEditorFragment>) {

        @StringRes val mTitle: Int = title
        @DrawableRes val mIcon: Int = icon
        val mEditor: Class<out SearchEditorFragment> = editor
        var mChip: Chip? = null

        /**
         * @return the chip text when the type is set, or null when it is not.
         */
        abstract fun getValue(fragment: Fragment, filter: SearchFilter?): CharSequence?

        /**
         * @return the icon of the set value, or null for the type's own symbol.
         */
        open fun getValueIcon(fragment: Fragment, filter: SearchFilter?): Drawable? {
            return null
        }

        open fun isRuledOut(result: SearchRailLoader.Result): Boolean {
            return false
        }
    }

    private val mSlots: List<Slot> = Arrays.asList<Slot>(
            object : Slot(R.string.search_type_category, R.drawable.ic_table_large_24dp, CategorySearchEditorFragment::class.java) {

                override fun getValue(fragment: Fragment, filter: SearchFilter?): CharSequence? {
                    if (filter!!.getCategoryIds().isEmpty()) {
                        return null
                    }
                    val names: MutableList<String?> = ArrayList()
                    for (category in getTickedCategories(filter.getCategoryIds())) {
                        names.add(category.getName())
                    }
                    return if (names.isEmpty()) fragment.getString(R.string.search_type_category) else TextUtils.join(", ", names)
                }

                override fun getValueIcon(fragment: Fragment, filter: SearchFilter?): Drawable? {
                    val ticked: List<SearchCategoryLoader.Entry> = getTickedCategories(filter!!.getCategoryIds())
                    val icon: Icon? = if (ticked.isEmpty()) null else IconLoader.parse(ticked[0].getIcon())
                    return if (icon != null) icon.getDrawable(fragment.requireContext()) else null
                }

            },
            object : Slot(R.string.search_type_text, R.drawable.ic_search_black_24dp, TextSearchEditorFragment::class.java) {

                override fun getValue(fragment: Fragment, filter: SearchFilter?): CharSequence? {
                    val text = filter!!.getText()
                    return if (text != null) fragment.getString(R.string.search_value_text, text) else null
                }

            },
            object : Slot(R.string.search_type_people, R.drawable.ic_people_black_24dp, PeopleSearchEditorFragment::class.java) {

                override fun getValue(fragment: Fragment, filter: SearchFilter?): CharSequence? {
                    val ids: Set<Long> = filter!!.getPeopleIds()
                    return if (ids.isEmpty()) null else joinNames(fragment, if (mRailResult != null) mRailResult!!.getPeople() else null, ids, R.string.search_type_people)
                }

                override fun isRuledOut(result: SearchRailLoader.Result): Boolean {
                    return !result.hasPersonLinks()
                }

            },
            object : Slot(R.string.search_type_status, R.drawable.ic_check_black_24dp, StatusSearchEditorFragment::class.java) {

                override fun getValue(fragment: Fragment, filter: SearchFilter?): CharSequence? {
                    val status = filter!!.getStatus()
                    if (status == null) {
                        return null
                    }
                    return fragment.getString(if (status === SearchFilter.Status.UNCONFIRMED)
                        R.string.search_value_unconfirmed else R.string.search_value_confirmed)
                }

                override fun isRuledOut(result: SearchRailLoader.Result): Boolean {
                    return !result.hasUnconfirmed()
                }

            },
            object : Slot(R.string.search_type_wallet, R.drawable.ic_cash_multiple_24dp, WalletSearchEditorFragment::class.java) {

                override fun getValue(fragment: Fragment, filter: SearchFilter?): CharSequence? {
                    val ids: Set<Long> = filter!!.getWalletIds()
                    if (ids.isEmpty()) {
                        return if (filter.isTransfersOnly()) fragment.getString(R.string.search_value_transfers) else null
                    }
                    val names = joinNames(fragment, if (mRailResult != null) mRailResult!!.getWallets() else null, ids, R.string.search_type_wallet)
                    return if (filter.isTransfersOnly()) fragment.getString(R.string.search_value_wallet_transfers, names) else names
                }

                override fun isRuledOut(result: SearchRailLoader.Result): Boolean {
                    return !result.hasWalletChoice()
                }

            },
            object : Slot(R.string.search_type_amount, R.drawable.ic_coin_24dp, AmountSearchEditorFragment::class.java) {

                override fun getValue(fragment: Fragment, filter: SearchFilter?): CharSequence? {
                    if (!filter!!.isAmountSet()) {
                        return null
                    }
                    val amount = filter.getAmount()
                    val value: String
                    when (filter.getAmountOp()!!) {
                        SearchFilter.AmountOp.EXACTLY -> {
                            value = fragment.getString(R.string.search_value_amount_exactly, formatAmount(amount))
                        }
                        SearchFilter.AmountOp.AT_LEAST -> {
                            value = fragment.getString(R.string.search_value_amount_at_least, formatAmount(amount))
                        }
                        SearchFilter.AmountOp.AT_MOST -> {
                            value = fragment.getString(R.string.search_value_amount_at_most, formatAmount(amount))
                        }
                        else -> {
                            val to = filter.getAmountTo()
                            value = fragment.getString(R.string.search_value_amount_between,
                                    formatAmount(amount!!.min(to)), formatAmount(amount.max(to)))
                        }
                    }
                    if (filter.getAmountSide() === SearchFilter.AmountSide.OUT) {
                        return fragment.getString(R.string.search_value_amount_out, value)
                    }
                    if (filter.getAmountSide() === SearchFilter.AmountSide.IN) {
                        return fragment.getString(R.string.search_value_amount_in, value)
                    }
                    return value
                }

            },
            object : Slot(R.string.search_type_date, R.drawable.ic_date_range_black_24dp, DateSearchEditorFragment::class.java) {

                override fun getValue(fragment: Fragment, filter: SearchFilter?): CharSequence? {
                    return DateSearchEditorFragment.getValue(fragment.requireContext(), filter!!.getDateFrom(), filter.getDateTo())
                }

            }
    )

    private val mRailCallbacks: LoaderManager.LoaderCallbacks<SearchRailLoader.Result> = object : LoaderManager.LoaderCallbacks<SearchRailLoader.Result> {

        override fun onCreateLoader(id: Int, args: Bundle?): Loader<SearchRailLoader.Result> {
            return SearchRailLoader(requireContext())
        }

        override fun onLoadFinished(loader: Loader<SearchRailLoader.Result>, result: SearchRailLoader.Result?) {
            mRailResult = result
            bindRail()
            // with an editor open the rule waits for the close, so no chip goes away under a
            // finger, and no finger can be on a rail not laid out yet
            if (getEditor() == null || !mRail!!.isLaidOut) {
                applyRailVisibility()
            }
            // names landing after the layout change the width of the chips ahead of the open one
            if (!mRailDelivered) {
                mRailDelivered = true
                if (mRail!!.isLaidOut) {
                    showOpenChip()
                }
            }
        }

        override fun onLoaderReset(loader: Loader<SearchRailLoader.Result>) {
        }

    }

    private var mFilter: SearchFilter? = null

    /**
     * What the database holds for the rail, or null until its first load lands.
     */
    private var mRailResult: SearchRailLoader.Result? = null

    /**
     * Whether the rail's load has landed since this view was built.
     */
    private var mRailDelivered: Boolean = false

    private var mRailScrollView: HorizontalScrollView? = null
    private var mRail: ChipGroup? = null
    private var mMatchChip: Chip? = null
    private var mSummaryTextView: TextView? = null
    private var mSortTextView: TextView? = null
    private var mResultsView: AdvancedRecyclerView? = null
    private var mRecyclerView: RecyclerView? = null
    private var mEditorPanel: View? = null
    private var mSelectionMode: TransactionSelectionMode? = null

    /**
     * What the primary panel's descendant focusability was before a result blocked it, or null
     * while it is not blocked.
     */
    private var mSavedFocusability: Int? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val filter: SearchFilter? = if (savedInstanceState != null) BundleCompat.getParcelable(savedInstanceState, SS_FILTER, SearchFilter::class.java) else null
        mFilter = if (filter != null) filter else SearchFilter()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreatePrimaryPanel(inflater: LayoutInflater, primaryPanel: ViewGroup, savedInstanceState: Bundle?) {
        inflater.inflate(R.layout.layout_search_primary_panel, primaryPanel, true)
        val sides = resources.getBoolean(R.bool.panel_fills_window)
        mRailScrollView = primaryPanel.findViewById<HorizontalScrollView>(R.id.search_rail_scroll_view)
        mRailScrollView!!.setSaveEnabled(false)
        mRail = primaryPanel.findViewById<ChipGroup>(R.id.search_rail_chip_group)
        SystemBars.pad(mRail, false, sides, false)
        SystemBars.pad(primaryPanel.findViewById<View>(R.id.search_strip), false, sides, false)
        mSummaryTextView = primaryPanel.findViewById<TextView>(R.id.search_summary_text_view)
        mSortTextView = primaryPanel.findViewById<TextView>(R.id.search_sort_text_view)
        styleSortLabel()
        bindSort()
        mSortTextView!!.setOnClickListener { v -> showSorts() }
        val body = primaryPanel.findViewById<ViewGroup>(R.id.search_body_frame_layout)
        super.onCreatePrimaryPanel(inflater, body, savedInstanceState)
        mEditorPanel = inflater.inflate(R.layout.layout_search_editor_panel, body, false)
        body.addView(mEditorPanel)
        SystemBars.pad(mEditorPanel, false, sides, true)
        // a touch no child takes would otherwise reach the list row under the panel
        mEditorPanel!!.setOnTouchListener { v, event -> true }
        mRailDelivered = false
        buildRail()
        LoaderManager.getInstance(this).initLoader(RAIL_LOADER_ID, null, mRailCallbacks)
    }

    private fun buildRail() {
        mMatchChip = addChip()
        styleChip(mMatchChip!!, false)
        mMatchChip!!.setOnClickListener { v ->
            val all = mFilter!!.getMatch() === SearchFilter.Match.ALL
            mFilter!!.setMatch(if (all) SearchFilter.Match.ANY else SearchFilter.Match.ALL)
            onFilterChanged()
        }
        for (slot in mSlots) {
            slot.mChip = addChip()
            slot.mChip!!.setOnClickListener { v -> onSlotClick(slot) }
        }
        mRail!!.setOnClickListener { v -> closeEditor(true) }
        mRail!!.setFocusable(false)
        bindRail()
        reorderRail()
    }

    private fun addChip(): Chip {
        val chip = Chip(ContextThemeWrapper(mRail!!.context, R.style.ThemeOverlay_SearchRailChip))
        chip.setChipIconSize(CHIP_ICON_SIZE_DP * resources.displayMetrics.density)
        mRail!!.addView(chip)
        return chip
    }

    private fun bindRail() {
        val any = mFilter!!.getMatch() === SearchFilter.Match.ANY
        mMatchChip!!.setText(if (any) R.string.search_match_any else R.string.search_match_all)
        mMatchChip!!.setContentDescription(getString(if (any) R.string.search_match_any_description else R.string.search_match_all_description))
        for (slot in mSlots) {
            val value = slot.getValue(this, mFilter)
            val title = getString(slot.mTitle)
            slot.mChip!!.setText(if (value != null) value else title)
            slot.mChip!!.setContentDescription(if (value != null) title + ", " + value else null)
            styleChip(slot.mChip!!, value != null)
            val icon = slot.getValueIcon(this, mFilter)
            if (icon != null) {
                slot.mChip!!.setChipIcon(icon)
                // keeps the category's own colors
                slot.mChip!!.setChipIconTint(null)
            } else {
                slot.mChip!!.setChipIconResource(slot.mIcon)
            }
        }
    }

    private fun styleChip(chip: Chip, set: Boolean) {
        val theme: ITheme = ThemeEngine.getTheme()
        val foreground: Int
        if (set) {
            val accent = theme.colorAccent
            foreground = theme.getBestTextColor(accent)
            chip.setChipBackgroundColor(ColorStateList.valueOf(accent))
            chip.setChipStrokeWidth(0f)
        } else {
            foreground = theme.textColorSecondary
            chip.setChipBackgroundColor(ColorStateList.valueOf(Color.TRANSPARENT))
            chip.setChipStrokeColor(ColorStateList.valueOf(theme.getBestHintColor(theme.colorWindowForeground)))
            chip.setChipStrokeWidth(resources.displayMetrics.density)
        }
        chip.setTextColor(foreground)
        chip.setChipIconTint(ColorStateList.valueOf(foreground))
        chip.setRippleColor(ColorStateList.valueOf(theme.colorRipple))
    }

    /**
     * The arrow and the ripple take the theme engine's colors, as the text does.
     */
    private fun styleSortLabel() {
        val theme: ITheme = ThemeEngine.getTheme()
        TextViewCompat.setCompoundDrawableTintList(mSortTextView!!, ColorStateList.valueOf(theme.textColorSecondary))
        mSortTextView!!.setBackground(RippleDrawable(ColorStateList.valueOf(theme.colorRipple), null, ColorDrawable(Color.WHITE)))
    }

    private fun bindSort() {
        val name = getString(SORT_NAMES[mFilter!!.getSort()!!.ordinal])
        mSortTextView!!.setText(name)
        mSortTextView!!.setContentDescription(getString(R.string.search_sort_description, name))
    }

    private fun showSorts() {
        val names = arrayOfNulls<String>(SORT_NAMES.size)
        for (i in 0 until names.size) {
            names[i] = getString(SORT_NAMES[i])
        }
        ThemedDialog.buildMaterialDialog(requireContext())
                .setSingleChoiceItems(names, mFilter!!.getSort()!!.ordinal) { dialog, which ->
                    dialog.dismiss()
                    mFilter!!.setSort(SearchFilter.Sort.values()[which])
                    bindSort()
                    mRecyclerView!!.scrollToPosition(0)
                    restartLoader()
                }
                .show()
    }

    private fun onSlotClick(slot: Slot) {
        val editor = getEditor()
        if (editor != null && editor.javaClass === slot.mEditor) {
            closeEditor(true)
        } else {
            openEditor(slot)
        }
    }

    private fun openEditor(slot: Slot) {
        val fragmentManager: FragmentManager = childFragmentManager
        val editor = fragmentManager.fragmentFactory
                .instantiate(requireContext().classLoader, slot.mEditor.name) as SearchEditorFragment
        if (!editor.showsKeyboardOnOpen(requireActivity() as SearchActivity)) {
            hideKeyboard()
        }
        fragmentManager.beginTransaction().replace(R.id.search_editor_container, editor).commitNow()
        applyEditorState()
        // a chip hidden under a finger still gets its click on the lift
        slot.mChip!!.setVisibility(View.VISIBLE)
        // a tapped chip part off the edge comes into view, as a focused one already does
        showChipOnNextLayout(mRailScrollView, slot.mChip)
        mRailScrollView!!.requestLayout()
        editor.onOpenedFromChip()
    }

    fun closeEditor() {
        closeEditor(false)
    }

    /**
     * @param fromRail true for a tap on a chip or on the rail, which leaves the chips where they
     *                 are, so none moves out from under the finger.
     */
    private fun closeEditor(fromRail: Boolean) {
        val editor = getEditor()
        if (editor == null) {
            return
        }
        hideKeyboard()
        childFragmentManager.beginTransaction().remove(editor).commitNow()
        applyEditorState()
        if (!fromRail) {
            applyRailVisibility()
            if (reorderRail()) {
                scrollRailToStart()
            }
        }
    }

    /**
     * Every type shows until the rail's load lands. After that a type is hidden when the database
     * rules it out, unless it is set or its editor is open.
     */
    private fun applyRailVisibility() {
        if (mRailResult == null) {
            return
        }
        val editor = getEditor()
        for (slot in mSlots) {
            val hidden = slot.isRuledOut(mRailResult!!) && slot.getValue(this, mFilter) == null
                    && (editor == null || editor.javaClass !== slot.mEditor)
            slot.mChip!!.setVisibility(if (hidden) View.GONE else View.VISIBLE)
        }
    }

    /**
     * Moves the set chips, in type order, right after the All and Any toggle, each by a remove and
     * an add, which cancels a touch resting on it. Returns true when a chip moved.
     */
    private fun reorderRail(): Boolean {
        val order: MutableList<Chip?> = ArrayList()
        for (slot in mSlots) {
            if (slot.getValue(this, mFilter) != null) {
                order.add(slot.mChip)
            }
        }
        for (slot in mSlots) {
            if (slot.getValue(this, mFilter) == null) {
                order.add(slot.mChip)
            }
        }
        var moved = false
        for (i in 0 until order.size) {
            val chip = order[i]
            if (mRail!!.getChildAt(i + 1) === chip) {
                continue
            }
            val focused = chip!!.isFocused
            val accessibilityFocused = chip.createAccessibilityNodeInfo().isAccessibilityFocused
            mRail!!.removeView(chip)
            mRail!!.addView(chip, i + 1)
            // the remove cleared both
            if (focused) {
                chip.requestFocus()
            }
            if (accessibilityFocused) {
                chip.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
            }
            moved = true
        }
        return moved
    }

    /**
     * After the next layout, and over a fling still running. Under a right to left layout the start
     * is the right edge, which the scroll clamps the rail's width to.
     */
    private fun scrollRailToStart() {
        val scrollView: HorizontalScrollView? = mRailScrollView
        val rail: View? = mRail
        OneShotPreDrawListener.add(scrollView!!) { scrollView.smoothScrollTo(
                if (scrollView.layoutDirection == View.LAYOUT_DIRECTION_RTL) rail!!.width else 0, 0) }
    }

    /**
     * The ticked categories in the editor's order, a parent ticked with every child standing in
     * for them all. Empty until the names load.
     */
    private fun getTickedCategories(ids: Set<Long>): List<SearchCategoryLoader.Entry> {
        val ticked: MutableList<SearchCategoryLoader.Entry> = ArrayList()
        if (mRailResult == null) {
            return ticked
        }
        for (parent in mRailResult!!.getCategories()) {
            if (ids.containsAll(parent.getIds())) {
                ticked.add(parent)
                continue
            }
            if (ids.contains(parent.getId())) {
                ticked.add(parent)
            }
            for (child in parent.getChildren()) {
                if (ids.contains(child.getId())) {
                    ticked.add(child)
                }
            }
        }
        return ticked
    }

    private fun getEditor(): SearchEditorFragment? {
        return childFragmentManager.findFragmentById(R.id.search_editor_container) as SearchEditorFragment?
    }

    /**
     * An editor left in a hidden panel, by a rotation or by TalkBack opening a result, does not
     * count as open until the panel shows again.
     */
    fun isEditorShown(): Boolean {
        return getEditor() != null && mEditorPanel != null && mEditorPanel!!.isShown
    }

    /**
     * @return true when the point, in screen coordinates, falls on the editor panel or the rail.
     */
    fun isOnEditorOrRail(rawX: Float, rawY: Float): Boolean {
        return contains(mEditorPanel, rawX, rawY) || contains(mRailScrollView, rawX, rawY)
    }

    private fun applyEditorState() {
        val open = getEditor() != null
        mEditorPanel!!.setVisibility(if (open) View.VISIBLE else View.GONE)
        mRail!!.setClickable(open)
        mRail!!.setContentDescription(if (open) getString(R.string.search_close_editor) else null)
        // a tap on a result row only closes an open editor, so the rows take no keyboard focus either
        mResultsView!!.setDescendantFocusability(if (open) ViewGroup.FOCUS_BLOCK_DESCENDANTS else ViewGroup.FOCUS_BEFORE_DESCENDANTS)
    }

    private fun hideKeyboard() {
        val activity: Activity = requireActivity()
        val manager = ContextCompat.getSystemService(activity, InputMethodManager::class.java)
        if (manager != null) {
            manager.hideSoftInputFromWindow(activity.window.decorView.windowToken, 0)
        }
    }

    /*package-local*/ internal fun getFilter(): SearchFilter? {
        return mFilter
    }

    /*package-local*/ internal fun getRailResult(): SearchRailLoader.Result? {
        return mRailResult
    }

    /*package-local*/ internal fun onFilterChanged() {
        bindRail()
        restartLoader()
    }

    override fun onPrepareRecyclerView(recyclerView: AdvancedRecyclerView?) {
        recyclerView!!.setLayoutManager(LinearLayoutManager(activity))
        recyclerView.setEmptyText(R.string.message_no_transaction_found)
        mResultsView = recyclerView
        mRecyclerView = recyclerView.getRecyclerView()
    }

    override fun onCreateAdapter(): AbstractCursorAdapter<*> {
        val adapter = TransactionCursorAdapter(this)
        mSelectionMode = TransactionSelectionMode(this, this, adapter)
        TransactionSwipeCallback.attach(mRecyclerView!!, adapter, mSelectionMode!!)
        return adapter
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        mSelectionMode!!.onRestoreInstanceState(savedInstanceState)
        // after the rail's click listener, which makes it clickable again
        applyEditorState()
        showOpenChip()
    }

    /**
     * Brings the open editor's chip, if any, into view.
     */
    private fun showOpenChip() {
        val editor = getEditor()
        if (editor != null) {
            for (slot in mSlots) {
                if (slot.mEditor === editor.javaClass) {
                    showChipOnNextLayout(mRailScrollView, slot.mChip)
                }
            }
        }
    }

    override fun navigateBack(): Boolean {
        if (isEditorShown()) {
            closeEditor()
            return true
        }
        return super.navigateBack()
    }

    /**
     * Below the wide layout a result hides the primary panel, where a field could still take the
     * focus a rotation restores, and the typing after it.
     */
    public override fun showSecondaryPanel() {
        if (!isExtendedLayout()) {
            hideKeyboard()
            val primaryPanel: ViewGroup = primaryPanel
            if (primaryPanel.descendantFocusability != ViewGroup.FOCUS_BLOCK_DESCENDANTS) {
                mSavedFocusability = primaryPanel.descendantFocusability
                primaryPanel.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS)
            }
        }
        super.showSecondaryPanel()
    }

    public override fun hideSecondaryPanel() {
        super.hideSecondaryPanel()
        if (mSavedFocusability != null) {
            primaryPanel.setDescendantFocusability(mSavedFocusability!!)
            mSavedFocusability = null
        }
    }

    override fun onCreateSecondaryPanel(): SecondaryPanelFragment {
        return TransactionItemFragment()
    }

    override fun getSecondaryFragmentTag(): String {
        return SECONDARY_PANEL_TAG
    }

    override fun getTitleRes(): Int {
        return R.string.title_activity_search_transaction
    }

    override fun isFloatingActionButtonEnabled(): Boolean {
        return false
    }

    override fun onCreateLoader(id: Int, args: Bundle?): Loader<Cursor> {
        return SearchCursorLoader(requireActivity(), mFilter!!)
    }

    override fun onLoadFinished(loader: Loader<Cursor>, cursor: Cursor?) {
        super.onLoadFinished(loader, cursor)
        bindSummary(if (cursor is SearchCursorLoader.Summary) cursor else null)
    }

    private fun bindSummary(summary: SearchCursorLoader.Summary?) {
        if (summary == null) {
            mSummaryTextView!!.setText(null)
            return
        }
        val count = summary.getMatchCount()
        val text = SpannableStringBuilder(resources.getQuantityString(R.plurals.search_result_count, count, count))
        val formatter = MoneyFormatter.getInstance()
        val out: Long? = summary.getOut()
        if (out != null) {
            text.append(SUMMARY_SEPARATOR).append(formatter.getTintedString(Money(summary.getCurrency(), out), MoneyFormatter.TintMode.EXPENSE))
        }
        val `in`: Long? = summary.getIn()
        if (`in` != null) {
            text.append(SUMMARY_SEPARATOR).append(formatter.getTintedString(Money(summary.getCurrency(), `in`), MoneyFormatter.TintMode.INCOME))
        }
        mSummaryTextView!!.setText(text)
    }

    override fun onHeaderClick(startDate: Date, endDate: Date) {
        // this method will never be called by the adapter!
    }

    override fun onTransactionClick(id: Long) {
        showItemId(id)
        showSecondaryPanel()
    }

    override fun onSelectionChanged(count: Int) {
        mSelectionMode!!.onSelectionChanged(count)
    }

    override fun onWalletChanged(tag: String?, wallet: Wallet?) {
        mSelectionMode!!.onWalletPicked(wallet)
    }

    override fun onCategoryChanged(tag: String?, category: Category?) {
        mSelectionMode!!.onCategoryPicked(category)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putParcelable(SS_FILTER, mFilter)
        if (mSelectionMode != null) {
            mSelectionMode!!.onSaveInstanceState(outState)
        }
    }
}
