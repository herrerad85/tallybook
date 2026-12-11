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

package com.oriondev.moneywallet.ui.adapter.pager

import androidx.viewpager.widget.PagerAdapter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup

import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.charts.RadarChart
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.formatter.ValueFormatter
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.OverviewData
import com.oriondev.moneywallet.storage.preference.PreferenceManager

import java.util.Locale

/**
 * Created by andrea on 17/08/18.
 */
class OverviewChartViewPagerAdapter : PagerAdapter() {

    companion object {

        private const val CHART_COUNT = 4

        private const val POSITION_BAR_CHART = 0
        private const val POSITION_LINE_CHART = 1
        private const val POSITION_RADAR_CHART = 2
        private const val POSITION_BALANCE_CHART = 3

        private val PERIOD_NUMBER_FORMATTER: ValueFormatter = object : ValueFormatter() {

            override fun getFormattedValue(value: Float): String {
                return String.format(Locale.getDefault(), "%d", value.toInt() + 1)
            }

        }
    }

    private var mOverviewData: OverviewData? = null

    override fun instantiateItem(container: ViewGroup, position: Int): Any {
        val inflater = LayoutInflater.from(container.context)
        var view: View? = null
        val overviewData = mOverviewData
        when (position) {
            POSITION_BAR_CHART -> {
                view = inflater.inflate(R.layout.adapter_bar_chart_item, container, false)
                val barChart = view.findViewById<BarChart>(R.id.bar_chart_view)
                barChart.description.isEnabled = false
                barChart.setDrawBarShadow(false)
                barChart.setDrawGridBackground(false)
                barChart.setDrawMarkers(true)
                if (overviewData != null) {
                    val barData = overviewData.getBarData()
                    barChart.legend.isWordWrapEnabled = true
                    barChart.data = barData
                    if (barData != null) {
                        val defaultFormatter = barChart.defaultValueFormatter
                        for (dataSet in barData.dataSets) {
                            dataSet.valueFormatter = object : ValueFormatter() {

                                override fun getFormattedValue(value: Float): String {
                                    return defaultFormatter.getFormattedValue(value)
                                }

                                override fun getBarStackedLabel(value: Float, stackedEntry: BarEntry): String {
                                    val label = defaultFormatter.getBarStackedLabel(value, stackedEntry)
                                    if (label == defaultFormatter.getFormattedValue(0f)
                                            || label == defaultFormatter.getFormattedValue(-0f)) {
                                        return ""
                                    }
                                    return label
                                }

                            }
                        }
                        barData.isHighlightEnabled = false
                        val xAxis = barChart.xAxis
                        xAxis.granularity = 1f
                        if (barData.dataSetCount > 1) {
                            xAxis.setCenterAxisLabels(true)
                            xAxis.axisMinimum = 0f
                            xAxis.axisMaximum = overviewData.getPeriodCount().toFloat()
                        } else {
                            xAxis.axisMinimum = -0.5f
                            xAxis.axisMaximum = overviewData.getPeriodCount() - 0.5f
                        }
                        xAxis.valueFormatter = PERIOD_NUMBER_FORMATTER
                        val leftAxis = barChart.axisLeft
                        leftAxis.spaceTop = 35f
                        barChart.axisRight.isEnabled = false
                        barData.setValueTextColor(xAxis.textColor)
                        if (PreferenceManager.isHideAmountsEnabled()) {
                            leftAxis.setDrawLabels(false)
                            barData.setDrawValues(false)
                        }
                    }
                }
            }
            POSITION_LINE_CHART, POSITION_BALANCE_CHART -> {
                view = inflater.inflate(R.layout.adapter_line_chart_item, container, false)
                val lineChart = view.findViewById<LineChart>(R.id.line_chart_view)
                lineChart.description.isEnabled = false

                if (overviewData != null) {
                    val lineData = if (position == POSITION_LINE_CHART) overviewData.getLineData() else overviewData.getBalanceData()
                    lineChart.data = lineData
                    if (lineData != null) {
                        lineData.isHighlightEnabled = false
                        val xAxis = lineChart.xAxis
                        xAxis.granularity = 1f
                        xAxis.axisMinimum = -0.5f
                        xAxis.axisMaximum = overviewData.getPeriodCount() - 0.5f
                        xAxis.valueFormatter = PERIOD_NUMBER_FORMATTER
                        val leftAxis = lineChart.axisLeft
                        leftAxis.spaceTop = 35f
                        lineChart.axisRight.isEnabled = false
                        lineData.setValueTextColor(xAxis.textColor)
                        if (PreferenceManager.isHideAmountsEnabled()) {
                            leftAxis.setDrawLabels(false)
                            lineData.setDrawValues(false)
                        }
                    }
                }
            }
            POSITION_RADAR_CHART -> {
                view = inflater.inflate(R.layout.adapter_radar_chart_item, container, false)
                val radarChart = view.findViewById<RadarChart>(R.id.radar_chart_view)
                radarChart.description.isEnabled = false
                radarChart.isRotationEnabled = false
                if (overviewData != null) {
                    val radarData = overviewData.getRadarData()
                    radarChart.data = radarData
                    if (radarData != null) {
                        val xAxis = radarChart.xAxis
                        xAxis.valueFormatter = PERIOD_NUMBER_FORMATTER
                        radarData.setValueTextColor(xAxis.textColor)
                        if (PreferenceManager.isHideAmountsEnabled()) {
                            radarChart.yAxis.setDrawLabels(false)
                            radarData.setDrawValues(false)
                        }
                    }
                }
            }
        }
        if (view == null) {
            throw IllegalStateException("OverviewChartViewPagerAdapter has not correctly initialized the view at position: " + position)
        }
        container.addView(view)
        return view
    }

    override fun destroyItem(container: ViewGroup, position: Int, `object`: Any) {
        container.removeView(`object` as View)
    }

    override fun getCount(): Int {
        return CHART_COUNT
    }

    override fun isViewFromObject(view: View, `object`: Any): Boolean {
        return view === `object`
    }

    override fun getItemPosition(`object`: Any): Int {
        return POSITION_NONE
    }

    fun setData(data: OverviewData?) {
        mOverviewData = data
        notifyDataSetChanged()
    }
}
