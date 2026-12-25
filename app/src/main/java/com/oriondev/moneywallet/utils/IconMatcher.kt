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

package com.oriondev.moneywallet.utils

import android.content.Context
import android.util.Log

import com.oriondev.moneywallet.model.Icon

import org.json.JSONException
import org.json.JSONObject

import java.io.IOException

/**
 * Finds the picture to draw for an icon name the app has no picture for, such as one from the
 * paid pack of MoneyWallet.
 */
object IconMatcher {

    private const val TAG = "IconMatcher"
    private const val ICON_PREFIX = "ic_icon_"
    private const val CATALOG = "resources/icons.json"

    internal val HAND_MATCHES: Map<String, String> = mapOf(
            "coin_stack" to "coins",
            "deal" to "handshake",
            "dollar_bill" to "money",
            "dollar_bills" to "money",
            "dollar_bills_coins" to "money",
            "internet_modem" to "router",
            "line_chart_08" to "chart_line_up",
            "school_bus" to "bus",
            "strawberry_cake_1" to "cake",
            "suitcase" to "briefcase",
            "uniform" to "shirt")

    private val sMatches: MutableMap<String, String> = HashMap()
    private var sNames: Set<String>? = null

    /**
     * The resource name to draw: the given one when the app has it, otherwise the closest icon
     * by name, or the given one again when nothing is close.
     */
    @JvmStatic
    fun resolve(context: Context?, resourceName: String?): String? {
        if (resourceName == null) {
            return null
        }
        synchronized(this) {
            return sMatches.getOrPut(resourceName) { match(context, resourceName) }
        }
    }

    private fun match(context: Context?, resourceName: String): String {
        if (Icon.getDrawableId(context, resourceName) > 0) {
            return resourceName
        }
        val closest = findClosest(resourceName.removePrefix(ICON_PREFIX), getNames(context!!)) ?: return resourceName
        Log.w(TAG, "no icon $resourceName, drawing $closest")
        return ICON_PREFIX + closest
    }

    internal fun findClosest(name: String, names: Set<String>): String? {
        val handMatch = HAND_MATCHES[name]
        if (handMatch != null) {
            return handMatch
        }
        val withoutNumbers = name.split("_").filterNot { part -> part.all { it.isDigit() } }.joinToString("_")
        if (names.contains(withoutNumbers)) {
            return withoutNumbers
        }
        return findShortest(name, names, ::normalize) ?: findShortest(name, names, ::normalizeAsOneWord)
    }

    private fun findShortest(name: String, names: Set<String>, normalizer: (String) -> String): String? {
        val key = normalizer(name)
        return names.filter { normalizer(it) == key }.minByOrNull { it.length }
    }

    private fun normalize(name: String): String {
        return name.split("_").joinToString("") { part -> part.filterNot { it.isDigit() }.removeSuffix("s") }
    }

    private fun normalizeAsOneWord(name: String): String {
        return name.filterNot { it.isDigit() || it == '_' }.removeSuffix("s")
    }

    private fun getNames(context: Context): Set<String> {
        return sNames ?: readNames(context).also { sNames = it }
    }

    private fun readNames(context: Context): Set<String> {
        val names: MutableSet<String> = LinkedHashSet()
        try {
            val json = context.assets.open(CATALOG).bufferedReader().use { it.readText() }
            val categories = JSONObject(json).getJSONArray("categories")
            for (i in 0 until categories.length()) {
                val icons = categories.getJSONObject(i).getJSONArray("icons")
                for (j in 0 until icons.length()) {
                    names.add(icons.getJSONObject(j).getString("resource").removePrefix(ICON_PREFIX))
                }
            }
        } catch (e: IOException) {
            Log.e(TAG, "cannot read $CATALOG", e)
        } catch (e: JSONException) {
            Log.e(TAG, "cannot parse $CATALOG", e)
        }
        return names
    }
}
