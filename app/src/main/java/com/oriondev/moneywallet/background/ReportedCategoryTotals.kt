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

package com.oriondev.moneywallet.background

import android.annotation.SuppressLint
import android.content.Context
import android.database.Cursor

import com.oriondev.moneywallet.model.Category
import com.oriondev.moneywallet.model.CategoryMoney
import com.oriondev.moneywallet.model.Money
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.utils.DateUtils
import com.oriondev.moneywallet.utils.IconLoader

import java.util.Collections
import java.util.Comparator
import java.util.Date

/**
 * The money of one direction in a date range, as the period detail tabs report it: the current
 * wallet or every wallet counted in the total, confirmed, counted, kept in the reports, not dated
 * after now and not a transfer. Each top level category carries its total and, when money was
 * filed on its children, those children led by the money filed on the category itself. A
 * currency is never converted into another. Reads the database, so never on the main thread.
 */
object ReportedCategoryTotals {

    @SuppressLint("UseSparseArrays")
    fun read(context: Context, startDate: Date?, endDate: Date?, incomes: Boolean): MutableList<CategoryMoney> {
        val categoryMoneyMap: MutableMap<Long, CategoryMoney> = HashMap()
        val childMoneyMap: MutableMap<Long, MutableMap<Long, CategoryMoney>> = HashMap()
        val directMoneyMap: MutableMap<Long, Money> = HashMap()
        val categoryCache = loadCategoryCache(context)
        val childCategoryCache = loadChildCategoryCache(context)
        val uri = DataContentProvider.CONTENT_CATEGORY_LINES
        val projection = arrayOf(
                Contract.Transaction.CATEGORY_ID,
                Contract.Transaction.CATEGORY_PARENT_ID,
                Contract.Transaction.MONEY,
                Contract.Transaction.WALLET_CURRENCY
        )
        var selection: String
        val selectionArgs: Array<String?>?
        val currentWallet = PreferenceManager.getCurrentWallet()
        if (currentWallet == PreferenceManager.TOTAL_WALLET_ID) {
            selection = Contract.Transaction.WALLET_COUNT_IN_TOTAL + " = 1"
            selectionArgs = null
        } else {
            selection = Contract.Transaction.WALLET_ID + " = ?"
            selectionArgs = arrayOf(currentWallet.toString())
        }
        selection += " AND " + Contract.Transaction.CONFIRMED + " = '1' AND " + Contract.Transaction.COUNT_IN_TOTAL + " = '1'"
        selection += " AND " + Contract.Transaction.REPORT_FILTER
        selection += " AND DATETIME(" + Contract.Transaction.DATE + ") <= DATETIME('now', 'localtime')"
        selection += " AND " + Contract.Transaction.DIRECTION + " = " + (if (incomes) Contract.Direction.INCOME else Contract.Direction.EXPENSE)
        selection += " AND " + Contract.Transaction.NOT_TRANSFER
        if (startDate != null) {
            selection += " AND DATETIME(" + Contract.Transaction.DATE + ") >= DATETIME('" + DateUtils.getSQLDateTimeString(startDate) + "')"
        }
        if (endDate != null) {
            selection += " AND DATETIME(" + Contract.Transaction.DATE + ") <= DATETIME('" + DateUtils.getSQLDateTimeString(endDate) + "')"
        }
        val sortOrder = Contract.Transaction.CATEGORY_ID
        val cursor: Cursor? = context.contentResolver.query(uri, projection, selection, selectionArgs, sortOrder)
        if (cursor != null) {
            if (cursor.moveToFirst()) {
                do {
                    val ownId = cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Transaction.CATEGORY_ID))
                    val categoryId: Long
                    val childId: Long
                    if (cursor.isNull(cursor.getColumnIndexOrThrow(Contract.Transaction.CATEGORY_PARENT_ID))) {
                        categoryId = ownId
                        childId = 0L
                    } else {
                        categoryId = cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Transaction.CATEGORY_PARENT_ID))
                        childId = ownId
                    }
                    val money = cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Transaction.MONEY))
                    val iso = cursor.getString(cursor.getColumnIndexOrThrow(Contract.Transaction.WALLET_CURRENCY))
                    if (categoryCache.containsKey(categoryId)) {
                        val child = if (childId != 0L) childCategoryCache.get(childId) else null
                        if (child != null) {
                            addChildMoney(childMoneyMap, categoryId, childId, child, iso, money)
                        } else {
                            addDirectMoney(directMoneyMap, categoryId, iso, money)
                        }
                    }
                    if (categoryMoneyMap.containsKey(categoryId)) {
                        val categoryMoney = categoryMoneyMap.get(categoryId)
                        categoryMoney!!.getMoney().addMoney(iso, money)
                    } else {
                        val category = categoryCache.get(categoryId)
                        if (category != null) {
                            val categoryMoney = CategoryMoney(
                                    categoryId,
                                    category.name,
                                    category.icon,
                                    Money(iso, money)
                            )
                            categoryMoneyMap.put(categoryId, categoryMoney)
                        }
                    }
                } while (cursor.moveToNext())
            }
            cursor.close()
        }
        val categoryMoneyList: MutableList<CategoryMoney> = ArrayList()
        for (categoryMoney in categoryMoneyMap.values) {
            attachChildren(categoryMoney, childMoneyMap.get(categoryMoney.getId()),
                    directMoneyMap.get(categoryMoney.getId()))
            categoryMoneyList.add(categoryMoney)
        }
        return categoryMoneyList
    }

    private fun addChildMoney(childMoneyMap: MutableMap<Long, MutableMap<Long, CategoryMoney>>,
                              parentId: Long, childId: Long, child: Category, iso: String?, money: Long) {
        var children = childMoneyMap.get(parentId)
        if (children == null) {
            children = HashMap()
            childMoneyMap.put(parentId, children)
        }
        val childMoney = children.get(childId)
        if (childMoney != null) {
            childMoney.getMoney().addMoney(iso, money)
        } else {
            children.put(childId, CategoryMoney(childId, child.name, child.icon,
                    Money(iso, money)))
        }
    }

    private fun addDirectMoney(directMoneyMap: MutableMap<Long, Money>, categoryId: Long, iso: String?, money: Long) {
        val direct = directMoneyMap.get(categoryId)
        if (direct == null) {
            directMoneyMap.put(categoryId, Money(iso, money))
        } else {
            direct.addMoney(iso, money)
        }
    }

    private fun attachChildren(parent: CategoryMoney, children: MutableMap<Long, CategoryMoney>?, direct: Money?) {
        if (children == null) {
            return
        }
        if (direct != null) {
            parent.addChild(CategoryMoney(parent.getId(), parent.getName(), parent.getIcon(), direct))
        }
        val sorted: MutableList<CategoryMoney> = ArrayList(children.values)
        Collections.sort(sorted, object : Comparator<CategoryMoney> {

            override fun compare(left: CategoryMoney, right: CategoryMoney): Int {
                return String.CASE_INSENSITIVE_ORDER.compare(left.getName()!!, right.getName()!!)
            }

        })
        for (child in sorted) {
            parent.addChild(child)
        }
    }

    private fun loadChildCategoryCache(context: Context): MutableMap<Long, Category> {
        return loadCategories(context, Contract.Category.PARENT + " IS NOT NULL")
    }

    @SuppressLint("UseSparseArrays")
    private fun loadCategoryCache(context: Context): MutableMap<Long, Category> {
        return loadCategories(context, Contract.Category.PARENT + " IS NULL")
    }

    @SuppressLint("UseSparseArrays")
    private fun loadCategories(context: Context, selection: String): MutableMap<Long, Category> {
        val cache: MutableMap<Long, Category> = HashMap()
        val uri = DataContentProvider.CONTENT_CATEGORIES
        val projection = arrayOf(
                Contract.Category.ID,
                Contract.Category.NAME,
                Contract.Category.ICON,
                Contract.Category.TYPE
        )
        val cursor: Cursor? = context.contentResolver.query(uri, projection, selection, null, null)
        if (cursor != null) {
            if (cursor.moveToFirst()) {
                do {
                    val categoryId = cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Category.ID))
                    val category = Category(categoryId,
                            cursor.getString(cursor.getColumnIndexOrThrow(Contract.Category.NAME)),
                            IconLoader.parse(cursor.getString(cursor.getColumnIndexOrThrow(Contract.Category.ICON))),
                            Contract.CategoryType.fromValue(cursor.getInt(cursor.getColumnIndexOrThrow(Contract.Category.TYPE)))
                    )
                    cache.put(categoryId, category)
                } while (cursor.moveToNext())
            }
            cursor.close()
        }
        return cache
    }
}
