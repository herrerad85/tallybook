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

package com.oriondev.moneywallet.ui.fragment.multipanel

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView

import androidx.core.content.ContextCompat
import androidx.core.view.AccessibilityDelegateCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.fragment.app.Fragment

import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.SearchFilter
import com.oriondev.moneywallet.ui.activity.SearchActivity
import com.oriondev.moneywallet.ui.view.theme.ITheme
import com.oriondev.moneywallet.ui.view.theme.ThemeEngine
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.IconLoader

/**
 * One type's editor in the search screen's editor panel. Every change applies at once, so the
 * results follow the value while it is adjusted.
 */
abstract class SearchEditorFragment : Fragment() {

    companion object {

        private const val DIMMED_ALPHA = 0.5f

        @JvmStatic
        protected fun focus(editText: EditText?, showKeyboard: Boolean) {
            editText!!.requestFocus()
            if (showKeyboard) {
                editText.post {
                    val manager = ContextCompat.getSystemService(editText.context, InputMethodManager::class.java)
                    if (manager != null) {
                        manager.showSoftInput(editText, 0)
                    }
                }
            }
        }
    }

    /**
     * Read in onCreateView or later, since on a restore this fragment is created before the
     * search screen has read its filter back.
     */
    protected fun getFilter(): SearchFilter? {
        return getSearch().getFilter()
    }

    protected fun onFilterChanged() {
        getSearch().onFilterChanged()
    }

    protected fun close() {
        getSearch().closeEditor()
    }

    /**
     * @return true when {@link #onOpenedFromChip()} raises the keyboard, so the switch to this
     *         editor leaves it up. Asked before this editor is added.
     */
    internal open fun showsKeyboardOnOpen(activity: SearchActivity): Boolean {
        return false
    }

    /**
     * Called after a chip tap opened this editor, never on a restore.
     */
    internal open fun onOpenedFromChip() {
    }

    protected fun bindClear(view: View, unset: Runnable) {
        val clearButton = view.findViewById<Button>(R.id.search_clear_button)
        clearButton.setTextColor(ThemedDialog.getAccentColor())
        clearButton.setOnClickListener { v ->
            unset.run()
            onFilterChanged()
            close()
        }
    }

    protected fun styleChoices(group: ChipGroup?) {
        val theme: ITheme = ThemeEngine.getTheme()
        val accent = ThemedDialog.getAccentColor()
        val idle = theme.getBestHintColor(theme.colorWindowForeground)
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        for (i in 0 until group!!.childCount) {
            val chip = group.getChildAt(i) as Chip
            chip.setChipBackgroundColor(ColorStateList(states, intArrayOf(accent, Color.TRANSPARENT)))
            chip.setChipStrokeColor(ColorStateList(states, intArrayOf(accent, idle)))
            chip.setChipStrokeWidth(resources.displayMetrics.density)
            chip.setTextColor(ColorStateList(states, intArrayOf(theme.getBestTextColor(accent), theme.textColorSecondary)))
            chip.setRippleColor(ColorStateList.valueOf(theme.colorRipple))
        }
    }

    protected fun addCheckRow(list: ViewGroup?, icon: String?, name: String?, count: String?,
                              description: String?, dimmed: Boolean, checked: Boolean,
                              listener: CompoundButton.OnCheckedChangeListener) {
        val row = layoutInflater.inflate(R.layout.layout_search_editor_row, list, false)
        val checkBox = row.findViewById<CheckBox>(R.id.search_row_check_box)
        val iconView = row.findViewById<ImageView>(R.id.search_row_icon_image_view)
        val nameView = row.findViewById<TextView>(R.id.search_row_name_text_view)
        IconLoader.parseAndLoad(icon, iconView)
        nameView.setText(name)
        row.findViewById<TextView>(R.id.search_row_count_text_view).setText(count)
        if (dimmed) {
            iconView.setAlpha(DIMMED_ALPHA)
            nameView.setAlpha(DIMMED_ALPHA)
        }
        checkBox.setChecked(checked)
        checkBox.setOnCheckedChangeListener(listener)
        row.setOnClickListener { v -> checkBox.toggle() }
        row.setContentDescription(description)
        ViewCompat.setAccessibilityDelegate(row, object : AccessibilityDelegateCompat() {

            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfoCompat) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.setClassName(CheckBox::class.java.name)
                info.setCheckable(true)
                info.setChecked(checkBox.isChecked)
            }

        })
        list!!.addView(row)
    }

    private fun getSearch(): SearchMultiPanelFragment {
        return requireParentFragment() as SearchMultiPanelFragment
    }
}
