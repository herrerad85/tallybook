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

import androidx.recyclerview.widget.RecyclerView
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.CategoryMoney
import com.oriondev.moneywallet.model.PeriodDetailFlowData
import com.oriondev.moneywallet.ui.view.CategoryChildIndicator
import com.oriondev.moneywallet.utils.IconLoader
import com.oriondev.moneywallet.utils.MoneyFormatter

import java.util.ArrayList
import java.util.HashSet

/**
 * Created by andrea on 13/08/18.
 */
class PeriodDetailFlowAdapter : RecyclerView.Adapter<PeriodDetailFlowAdapter.ViewHolder> {

    companion object {

        private const val INDEX_PARENT = -1

        private const val VIEW_TYPE_PARENT = 0
        private const val VIEW_TYPE_CHILD = 1
    }

    private val mController: Controller?
    private val mIncomes: Boolean
    private val mMoneyFormatter: MoneyFormatter

    private val mItems: MutableList<ItemWrapper> = ArrayList()
    private val mExpandedCategories: MutableSet<Long> = HashSet()

    private var mData: PeriodDetailFlowData? = null

    constructor(controller: Controller?, incomes: Boolean) {
        mController = controller
        mIncomes = incomes
        mMoneyFormatter = MoneyFormatter.getInstance()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        if (viewType == VIEW_TYPE_PARENT) {
            return ViewHolder(inflater.inflate(R.layout.adapter_category_money_item, parent, false))
        }
        return ViewHolder(inflater.inflate(R.layout.adapter_sub_category_money_item, parent, false))
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val category = getCategoryAt(position)
        IconLoader.loadInto(category.getIcon(), holder.mIconImageView)
        holder.mNameTextView.text = category.getName()
        if (mIncomes) {
            mMoneyFormatter.applyTintedIncome(holder.mMoneyTextView, category.getMoney())
        } else {
            mMoneyFormatter.applyTintedExpense(holder.mMoneyTextView, category.getMoney())
        }
        if (holder.itemViewType == VIEW_TYPE_CHILD) {
            holder.mChildIndicator!!.setLast(isLastChild(position))
        } else {
            bindChildrenToggle(holder, category)
        }
    }

    private fun bindChildrenToggle(holder: ViewHolder, category: CategoryMoney) {
        val hasChildren = !category.getChildren().isEmpty()
        // Invisible and not gone, so every amount keeps the same right edge. A child's amount is
        // read against the parent total above it, so the two have to line up.
        holder.mChildrenToggle!!.visibility = if (hasChildren) View.VISIBLE else View.INVISIBLE
        if (hasChildren) {
            val expanded = mExpandedCategories.contains(category.getId())
            holder.mChildrenToggle.rotation = if (expanded) 180f else 0f
            // Named, because a screen reader reaches the arrow on its own and every one of them
            // would otherwise read the same words.
            holder.mChildrenToggle.contentDescription = holder.itemView.context.getString(
                    if (expanded) R.string.description_hide_subcategories
                            else R.string.description_show_subcategories, category.getName())
        }
    }

    /** The last child under its category, which tells the indicator to stop its line half way. */
    private fun isLastChild(position: Int): Boolean {
        val item = mItems[position]
        val parent = mData!!.getCategory(item.mParentIndex)
        return item.mChildIndex == parent.getChildren().size - 1
    }

    override fun getItemCount(): Int {
        return mItems.size
    }

    override fun getItemViewType(position: Int): Int {
        return if (mItems[position].mChildIndex == INDEX_PARENT) VIEW_TYPE_PARENT else VIEW_TYPE_CHILD
    }

    /**
     * Expansion is deliberately kept. The loader redelivers its cached result whenever this screen
     * starts again, so clearing here collapsed the list on the way back from a category.
     */
    fun setData(data: PeriodDetailFlowData?) {
        mData = data
        rebuildItems()
    }

    /** Categories start collapsed, so opening a period shows the list of totals it always did. */
    private fun rebuildItems() {
        mItems.clear()
        if (mData != null) {
            for (i in 0 until mData!!.getCategoryCount()) {
                val category = mData!!.getCategory(i)
                mItems.add(ItemWrapper(i, INDEX_PARENT))
                if (mExpandedCategories.contains(category.getId())) {
                    for (j in 0 until category.getChildren().size) {
                        mItems.add(ItemWrapper(i, j))
                    }
                }
            }
        }
        notifyDataSetChanged()
    }

    fun getExpandedCategories(): LongArray {
        val expanded = LongArray(mExpandedCategories.size)
        var index = 0
        for (categoryId in mExpandedCategories) {
            expanded[index++] = categoryId
        }
        return expanded
    }

    fun setExpandedCategories(expanded: LongArray?) {
        mExpandedCategories.clear()
        for (categoryId in expanded!!) {
            mExpandedCategories.add(categoryId)
        }
        rebuildItems()
    }

    private fun toggleChildren(categoryId: Long) {
        if (!mExpandedCategories.remove(categoryId)) {
            mExpandedCategories.add(categoryId)
        }
        rebuildItems()
    }

    private fun getCategoryAt(position: Int): CategoryMoney {
        val item = mItems[position]
        val parent = mData!!.getCategory(item.mParentIndex)
        return if (item.mChildIndex == INDEX_PARENT) parent else parent.getChildren()[item.mChildIndex]
    }

    private class ItemWrapper {

        internal val mParentIndex: Int
        internal val mChildIndex: Int

        internal constructor(parentIndex: Int, childIndex: Int) {
            mParentIndex = parentIndex
            mChildIndex = childIndex
        }
    }

    /*package-local*/ inner class ViewHolder /*package-local*/ internal constructor(itemView: View) : RecyclerView.ViewHolder(itemView), View.OnClickListener {

        internal val mChildIndicator: CategoryChildIndicator? = itemView.findViewById(R.id.category_child_indicator)
        internal val mIconImageView: ImageView = itemView.findViewById(R.id.icon_image_view)
        internal val mChildrenToggle: ImageView? = itemView.findViewById(R.id.children_toggle_image_view)
        internal val mNameTextView: TextView = itemView.findViewById(R.id.name_text_view)
        internal val mMoneyTextView: TextView = itemView.findViewById(R.id.money_text_view)

        init {
            itemView.setOnClickListener(this)
            if (mChildrenToggle != null) {
                // Its own listener, because the row already has a click of its own.
                mChildrenToggle.setOnClickListener(object : View.OnClickListener {

                    override fun onClick(view: View) {
                        val position = adapterPosition
                        if (position != RecyclerView.NO_POSITION) {
                            toggleChildren(getCategoryAt(position).getId())
                        }
                    }

                })
            }
        }

        override fun onClick(v: View) {
            if (mController != null) {
                val position = adapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    mController.onCategoryClick(getCategoryAt(position).getId())
                }
            }
        }
    }

    interface Controller {

        fun onCategoryClick(id: Long)
    }
}
