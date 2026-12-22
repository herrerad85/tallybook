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

package com.oriondev.moneywallet.background

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri

import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.model.Money
import com.oriondev.moneywallet.model.PeriodDetailFlowData
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.ui.view.chart.PieData
import com.oriondev.moneywallet.ui.view.chart.PieSlice
import com.oriondev.moneywallet.utils.CurrencyManager

import java.util.Date

/**
 * Created by andrea on 13/08/18.
 */
class PeriodDetailFlowLoader : AbstractGenericLoader<PeriodDetailFlowData> {


    private val mStartDate: Date?
    private val mEndDate: Date?
    private val mIncomes: Boolean

    constructor(context: Context, startDate: Date?, endDate: Date?, incomes: Boolean) : super(context) {
        mStartDate = startDate
        mEndDate = endDate
        mIncomes = incomes
    }

    override fun getObservedUri(): Uri? {
        return DataContentProvider.CONTENT_ALL
    }

    @SuppressLint("UseSparseArrays")
    override fun loadInBackground(): PeriodDetailFlowData? {
        val totalMoney = Money()
        val pieDataSets: MutableMap<CurrencyUnit?, PieData> = HashMap()
        val categoryMoneyList = ReportedCategoryTotals.read(context, mStartDate, mEndDate, mIncomes)
        for (categoryMoney in categoryMoneyList) {
            val money = categoryMoney.getMoney()
            totalMoney.addMoney(money)
            for (entry in money.currencyMoneys.entries) {
                val currency = CurrencyManager.getCurrency(entry.key)
                if (pieDataSets.containsKey(currency)) {
                    val pieData = pieDataSets.get(currency)
                    pieData!!.add(PieSlice(categoryMoney.getName(), entry.value, categoryMoney.getIcon()!!.getDrawable(context)))
                } else {
                    val pieData = PieData()
                    pieData.add(PieSlice(categoryMoney.getName(), entry.value, categoryMoney.getIcon()!!.getDrawable(context)))
                    pieDataSets.put(currency, pieData)
                }
            }
        }
        val pieDataList: MutableList<PieData> = ArrayList()
        for (entry in pieDataSets.entries) {
            pieDataList.add(entry.value)
        }
        return PeriodDetailFlowData(totalMoney, pieDataList, categoryMoneyList)
    }
}
