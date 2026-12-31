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

package com.oriondev.moneywallet.ui.fragment.secondary

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.DialogInterface
import android.content.Intent
import android.database.Cursor
import android.os.Bundle
import android.provider.Settings
import androidx.fragment.app.FragmentManager
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreferenceCompat
import androidx.recyclerview.widget.RecyclerView
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup

import com.google.android.material.color.DynamicColors
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Group
import com.oriondev.moneywallet.picker.ColorPicker
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.ItemIconListActivity
import com.oriondev.moneywallet.ui.activity.MainActivity
import com.oriondev.moneywallet.utils.SystemBars
import com.oriondev.moneywallet.ui.fragment.dialog.CustomDigitSetupDialog
import com.oriondev.moneywallet.ui.preference.ColorPreference
import com.oriondev.moneywallet.ui.preference.ThemedListPreference
import com.oriondev.moneywallet.ui.view.theme.ITheme
import com.oriondev.moneywallet.ui.view.theme.ThemeEngine
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.CalendarNames
import com.oriondev.moneywallet.utils.DateFormatter

import java.text.DateFormatSymbols
import java.util.ArrayList
import java.util.Arrays
import java.util.Calendar
import java.util.HashSet
import java.util.Locale

/**
 * Created by andrea on 07/03/18.
 */
class UserInterfaceSettingFragment : PreferenceFragmentCompat(), ColorPicker.Controller {

    companion object {

        private const val TAG_COLOR_INCOME = "UserInterfaceSettingFragment::Tag::ColorIncome"
        private const val TAG_COLOR_EXPENSE = "UserInterfaceSettingFragment::Tag::ColorExpense"
        private const val TAG_COLOR_PRIMARY = "UserInterfaceSettingFragment::Tag::ColorPrimary"
        private const val TAG_COLOR_ACCENT = "UserInterfaceSettingFragment::Tag::ColorAccent"
        private const val TAG_CUSTOM_DIGIT = "UserInterfaceSettingFragment::Tag::CustomDigit::DialogFragment"

        private const val THEME_TYPE_LIGHT = "light"
        private const val THEME_TYPE_DARK = "dark"
        private const val THEME_TYPE_DEEP_DARK = "deep_dark"
        private const val THEME_TYPE_SYSTEM = "system"
    }

    private var mColorIncomePreference: ColorPreference? = null
    private var mColorExpensePreference: ColorPreference? = null
    private var mCustomDigitsSetupPreference: Preference? = null
    private var mCalendarPreference: ThemedListPreference? = null
    private var mDateFormatPreference: ThemedListPreference? = null
    private var mTimeFormatPreference: Preference? = null
    private var mFirstDayWeekPreference: ThemedListPreference? = null
    private var mFirstDayMonthPreference: ThemedListPreference? = null
    private var mGroupTypePreference: ThemedListPreference? = null
    private var mBalanceAfterTransactionPreference: SwitchPreferenceCompat? = null
    private var mDrawerEntriesPreference: Preference? = null
    private var mDefaultWalletPreference: Preference? = null
    private var mAutoOpenCalculatorPreference: SwitchPreferenceCompat? = null
    private var mDotMatrixIconsPreference: SwitchPreferenceCompat? = null
    private var mItemIconsPreference: Preference? = null
    private var mSystemColorsPreference: SwitchPreferenceCompat? = null
    private var mColorPrimaryPreference: ColorPreference? = null
    private var mColorAccentPreference: ColorPreference? = null
    private var mThemeTypePreference: ThemedListPreference? = null

    private var mColorIncomePicker: ColorPicker? = null
    private var mColorExpensePicker: ColorPicker? = null
    private var mColorPrimaryPicker: ColorPicker? = null
    private var mColorAccentPicker: ColorPicker? = null

    private var mCustomDigitSetupDialog: CustomDigitSetupDialog? = null

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        addPreferencesFromResource(R.xml.settings_user_interface)
        mColorIncomePreference = findPreference<ColorPreference>("income_color")
        mColorExpensePreference = findPreference<ColorPreference>("expense_color")
        mCustomDigitsSetupPreference = findPreference<Preference>("custom_digits")
        mCalendarPreference = findPreference<ThemedListPreference>("calendar")
        mDateFormatPreference = findPreference<ThemedListPreference>("date_format")
        mTimeFormatPreference = findPreference<Preference>("time_format")
        mFirstDayWeekPreference = findPreference<ThemedListPreference>("first_day_week")
        mFirstDayMonthPreference = findPreference<ThemedListPreference>("first_day_month")
        mGroupTypePreference = findPreference<ThemedListPreference>("group_type")
        mBalanceAfterTransactionPreference = findPreference<SwitchPreferenceCompat>("balance_after_transaction")
        mDrawerEntriesPreference = findPreference<Preference>("drawer_entries")
        mDefaultWalletPreference = findPreference<Preference>("default_wallet")
        mAutoOpenCalculatorPreference = findPreference<SwitchPreferenceCompat>("auto_open_calculator")
        mDotMatrixIconsPreference = findPreference<SwitchPreferenceCompat>("dot_matrix_icons")
        mItemIconsPreference = findPreference<Preference>("item_icons")
        mSystemColorsPreference = findPreference<SwitchPreferenceCompat>("system_colors")
        mColorPrimaryPreference = findPreference<ColorPreference>("theme_color_primary")
        mColorAccentPreference = findPreference<ColorPreference>("theme_color_accent")
        mThemeTypePreference = findPreference<ThemedListPreference>("theme_type")
        onCreateFragments(childFragmentManager)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // setup appearance preference logic
        mColorIncomePreference!!.setOnPreferenceClickListener(object : Preference.OnPreferenceClickListener {

            override fun onPreferenceClick(preference: Preference): Boolean {
                mColorIncomePicker!!.showPicker()
                return false
            }

        })
        mColorExpensePreference!!.setOnPreferenceClickListener(object : Preference.OnPreferenceClickListener {

            override fun onPreferenceClick(preference: Preference): Boolean {
                mColorExpensePicker!!.showPicker()
                return false
            }

        })
        val calendars = arrayOf(PreferenceManager.CALENDAR_GREGORIAN, PreferenceManager.CALENDAR_JALALI)
        mCalendarPreference!!.setEntries(calendars.map { CalendarNames.getName(it) }.toTypedArray())
        mCalendarPreference!!.setEntryValues(calendars.map { it.toString() }.toTypedArray())
        // setup date format preference: we use a dynamic version that render the current
        // datetime of the device using all the available datetime patterns to help the
        // user to decide which is better for him
        setupDateFormatEntries()
        mDateFormatPreference!!.setEntryValues(arrayOf(
                PreferenceManager.DATE_FORMAT_TYPE_0.toString(),
                PreferenceManager.DATE_FORMAT_TYPE_1.toString(),
                PreferenceManager.DATE_FORMAT_TYPE_2.toString(),
                PreferenceManager.DATE_FORMAT_TYPE_3.toString(),
                PreferenceManager.DATE_FORMAT_TYPE_4.toString(),
                PreferenceManager.DATE_FORMAT_TYPE_5.toString(),
                PreferenceManager.DATE_FORMAT_TYPE_6.toString(),
                PreferenceManager.DATE_FORMAT_TYPE_7.toString(),
                PreferenceManager.DATE_FORMAT_TYPE_8.toString()
        ))
        // setup the first day of week preference: we use the DateFormatSymbols class to obtain
        // the strings of the weekday names already localized with the current locale
        mFirstDayWeekPreference!!.setEntries(Arrays.copyOfRange(DateFormatSymbols().weekdays, 1, 8))
        mFirstDayWeekPreference!!.setEntryValues(arrayOf(
                Calendar.SUNDAY.toString(),
                Calendar.MONDAY.toString(),
                Calendar.TUESDAY.toString(),
                Calendar.WEDNESDAY.toString(),
                Calendar.THURSDAY.toString(),
                Calendar.FRIDAY.toString(),
                Calendar.SATURDAY.toString()
        ))
        // setup the first day of month preference: we set as upper bound the 28 day
        // the entries are what the user reads, the values are parsed back with Integer.parseInt
        val dayLabels = arrayOfNulls<String>(28)
        val daysInMonth = arrayOfNulls<String>(28)
        for (i in 0 until daysInMonth.size) {
            dayLabels[i] = String.format(Locale.getDefault(), "%d", i + 1)
            daysInMonth[i] = (i + 1).toString()
        }
        mFirstDayMonthPreference!!.setEntries(dayLabels as Array<String>)
        mFirstDayMonthPreference!!.setEntryValues(daysInMonth as Array<String>)
        // setup the group type preference
        mGroupTypePreference!!.setEntries(R.array.group_types)
        mGroupTypePreference!!.setEntryValues(arrayOf(
                PreferenceManager.GROUP_TYPE_DAILY.toString(),
                PreferenceManager.GROUP_TYPE_WEEKLY.toString(),
                PreferenceManager.GROUP_TYPE_MONTHLY.toString(),
                PreferenceManager.GROUP_TYPE_YEARLY.toString()
        ))
        // setup theme preference logic
        mColorPrimaryPreference!!.setOnPreferenceClickListener(object : Preference.OnPreferenceClickListener {

            override fun onPreferenceClick(preference: Preference): Boolean {
                mColorPrimaryPicker!!.showPicker()
                return false
            }

        })
        mColorAccentPreference!!.setOnPreferenceClickListener(object : Preference.OnPreferenceClickListener {

            override fun onPreferenceClick(preference: Preference): Boolean {
                mColorAccentPicker!!.showPicker()
                return false
            }

        })
        mThemeTypePreference!!.setEntries(R.array.theme_types)
        mThemeTypePreference!!.setEntryValues(arrayOf(THEME_TYPE_LIGHT, THEME_TYPE_DARK, THEME_TYPE_DEEP_DARK, THEME_TYPE_SYSTEM))
        // setup current values
        setupCurrentCalendar()
        setupCurrentDateFormat()
        setupCurrentTimeFormat()
        setupCurrentFirstDayOfWeek()
        setupCurrentFirstDayOfMonth()
        setupCurrentGroupType()
        setupCurrentThemeType()
        mBalanceAfterTransactionPreference!!.setChecked(PreferenceManager.isBalanceAfterTransactionEnabled())
        mAutoOpenCalculatorPreference!!.setChecked(PreferenceManager.isAutoOpenCalculatorEnabled())
        mDotMatrixIconsPreference!!.setChecked(PreferenceManager.isDotMatrixIconsEnabled())
        mSystemColorsPreference!!.setVisible(DynamicColors.isDynamicColorAvailable())
        mSystemColorsPreference!!.setChecked(ThemeEngine.isSystemColorsEnabled())
        setupThemeColorsVisible()
        // attach listeners to each preference to get notified when a value changes
        mCustomDigitsSetupPreference!!.setOnPreferenceClickListener(object : Preference.OnPreferenceClickListener {

            override fun onPreferenceClick(preference: Preference): Boolean {
                mCustomDigitSetupDialog!!.show(childFragmentManager, TAG_CUSTOM_DIGIT)
                return false
            }

        })
        mCalendarPreference!!.setOnPreferenceChangeListener(object : Preference.OnPreferenceChangeListener {

            override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
                PreferenceManager.setCurrentCalendar(Integer.parseInt(newValue as String?))
                setupCurrentCalendar()
                setupCurrentDateFormat()
                setupDateFormatEntries()
                return false
            }

        })
        mDateFormatPreference!!.setOnPreferenceChangeListener(object : Preference.OnPreferenceChangeListener {

            override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
                val index = Integer.parseInt(newValue as String?)
                PreferenceManager.setCurrentDateFormatIndex(index)
                setupCurrentDateFormat()
                return false
            }

        })
        mTimeFormatPreference!!.setOnPreferenceClickListener(object : Preference.OnPreferenceClickListener {

            override fun onPreferenceClick(preference: Preference): Boolean {
                try {
                    startActivity(Intent(Settings.ACTION_DATE_SETTINGS))
                } catch (e: ActivityNotFoundException) {
                    val activity: Activity? = activity
                    if (activity != null) {
                        ThemedDialog.buildMaterialDialog(activity)
                                .setTitle(R.string.title_error)
                                .setMessage(R.string.message_error_activity_not_found)
                                .setPositiveButton(android.R.string.ok, null)
                                .show()
                    }
                }
                return false
            }

        })
        mFirstDayWeekPreference!!.setOnPreferenceChangeListener(object : Preference.OnPreferenceChangeListener {

            override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
                val day = Integer.parseInt(newValue as String?)
                PreferenceManager.setCurrentFirstDayOfWeek(day)
                setupCurrentFirstDayOfWeek()
                return false
            }

        })
        mFirstDayMonthPreference!!.setOnPreferenceChangeListener(object : Preference.OnPreferenceChangeListener {

            override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
                val day = Integer.parseInt(newValue as String?)
                PreferenceManager.setCurrentFirstDayOfMonth(day)
                setupCurrentFirstDayOfMonth()
                return false
            }

        })
        mGroupTypePreference!!.setOnPreferenceChangeListener(object : Preference.OnPreferenceChangeListener {

            override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
                val groupType = Integer.parseInt(newValue as String?)
                PreferenceManager.setCurrentGroupType(Group.fromType(groupType))
                setupCurrentGroupType()
                return false
            }

        })
        mBalanceAfterTransactionPreference!!.setOnPreferenceChangeListener(object : Preference.OnPreferenceChangeListener {

            override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
                PreferenceManager.setBalanceAfterTransactionEnabled(newValue as Boolean)
                return true
            }

        })
        mDrawerEntriesPreference!!.setOnPreferenceClickListener(object : Preference.OnPreferenceClickListener {

            override fun onPreferenceClick(preference: Preference): Boolean {
                showDrawerEntriesDialog()
                return false
            }

        })
        setupCurrentDefaultWallet()
        mDefaultWalletPreference!!.setOnPreferenceClickListener(object : Preference.OnPreferenceClickListener {

            override fun onPreferenceClick(preference: Preference): Boolean {
                showDefaultWalletDialog()
                return false
            }

        })
        mAutoOpenCalculatorPreference!!.setOnPreferenceChangeListener(object : Preference.OnPreferenceChangeListener {

            override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
                PreferenceManager.setAutoOpenCalculatorEnabled(newValue as Boolean)
                return true
            }

        })
        mDotMatrixIconsPreference!!.setOnPreferenceChangeListener(object : Preference.OnPreferenceChangeListener {

            override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
                PreferenceManager.setDotMatrixIconsEnabled(newValue as Boolean)
                // Every list builds its icons again when its section is opened, but the drawer
                // around this screen keeps the wallet icons it already has. Recreating the
                // activity rebuilds it the way a rotation does and comes back to this screen.
                requireActivity().recreate()
                return true
            }

        })
        mItemIconsPreference!!.setOnPreferenceClickListener(object : Preference.OnPreferenceClickListener {

            override fun onPreferenceClick(preference: Preference): Boolean {
                startActivity(Intent(activity, ItemIconListActivity::class.java))
                return false
            }

        })
        mSystemColorsPreference!!.setOnPreferenceChangeListener(object : Preference.OnPreferenceChangeListener {

            override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
                ThemeEngine.setUseSystemColors(newValue as Boolean)
                setupThemeColorsVisible()
                return true
            }

        })
        mThemeTypePreference!!.setOnPreferenceChangeListener(object : Preference.OnPreferenceChangeListener {

            override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
                System.out.println("[THEME] onPreferenceChange: " + newValue)
                when (newValue as String) {
                    THEME_TYPE_LIGHT ->
                        ThemeEngine.setMode(ThemeEngine.Mode.LIGHT)
                    THEME_TYPE_DARK ->
                        ThemeEngine.setMode(ThemeEngine.Mode.DARK)
                    THEME_TYPE_DEEP_DARK ->
                        ThemeEngine.setMode(ThemeEngine.Mode.DEEP_DARK)
                    THEME_TYPE_SYSTEM ->
                        ThemeEngine.setFollowSystem()
                }
                setupCurrentThemeType()
                return false
            }

        })
    }

    override fun onCreateRecyclerView(inflater: LayoutInflater, parent: ViewGroup, savedInstanceState: Bundle?): RecyclerView {
        val recyclerView = super.onCreateRecyclerView(inflater, parent, savedInstanceState)
        recyclerView.setPadding(0, 0, 0, 0)
        // After the reset above, not before it, or the navigation bar clearance is the
        // padding that gets zeroed.
        SystemBars.pad(recyclerView,
                false, resources.getBoolean(R.bool.secondary_panel_fills_window), true)
        return recyclerView
    }

    /**
     * A checked entry is one the drawer shows. The drawer is only built when the activity is
     * created, so a change recreates it the way the dot matrix setting does.
     */
    private fun showDrawerEntriesDialog() {
        val hidden = PreferenceManager.getHiddenDrawerEntries()
        val ids = MainActivity.HIDEABLE_ENTRY_IDS
        val items = arrayOfNulls<String>(ids.size)
        val shown = BooleanArray(ids.size)
        for (i in 0 until ids.size) {
            items[i] = getString(MainActivity.HIDEABLE_ENTRY_NAMES[i])
            shown[i] = !hidden.contains(ids[i].toString())
        }
        ThemedDialog.buildMaterialDialog(requireActivity())
                .setTitle(R.string.setting_title_ui_drawer_entries)
                .setMultiChoiceItems(items, shown, object : DialogInterface.OnMultiChoiceClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int, isChecked: Boolean) {
                        shown[which] = isChecked
                    }

                })
                .setPositiveButton(android.R.string.ok, object : DialogInterface.OnClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int) {
                        val nextHidden: MutableSet<String> = HashSet()
                        for (i in 0 until ids.size) {
                            if (!shown[i]) {
                                nextHidden.add(ids[i].toString())
                            }
                        }
                        if (nextHidden != hidden) {
                            PreferenceManager.setHiddenDrawerEntries(nextHidden)
                            requireActivity().recreate()
                        }
                    }

                })
                .setNegativeButton(android.R.string.cancel, null)
                .show()
    }

    /**
     * Lists "Current wallet" and every non archived wallet by sort index. The first entry stores
     * NO_DEFAULT_WALLET so a new item follows whatever wallet is being viewed; each other entry
     * stores its wallet id.
     */
    private fun showDefaultWalletDialog() {
        val names: MutableList<String> = ArrayList()
        val ids: MutableList<Long> = ArrayList()
        names.add(getString(R.string.setting_default_wallet_current))
        ids.add(PreferenceManager.NO_DEFAULT_WALLET)
        val cursor: Cursor? = requireActivity().contentResolver.query(
                DataContentProvider.CONTENT_WALLETS,
                arrayOf(Contract.Wallet.ID, Contract.Wallet.NAME),
                Contract.Wallet.ARCHIVED + " = 0", null,
                Contract.Wallet.INDEX + " ASC, " + Contract.Wallet.NAME + " COLLATE LOCALIZED ASC")
        if (cursor != null) {
            try {
                while (cursor.moveToNext()) {
                    ids.add(cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Wallet.ID)))
                    names.add(cursor.getString(cursor.getColumnIndexOrThrow(Contract.Wallet.NAME)))
                }
            } finally {
                cursor.close()
            }
        }
        val stored = PreferenceManager.getDefaultWallet()
        var checked = ids.indexOf(stored)
        if (checked < 0) {
            val label = getWalletLabel(stored)
            if (label != null) {
                ids.add(stored)
                names.add(label)
                checked = ids.size - 1
            } else {
                checked = 0
            }
        }
        val selected = intArrayOf(checked)
        ThemedDialog.buildMaterialDialog(requireActivity())
                .setTitle(R.string.setting_title_ui_default_wallet)
                .setSingleChoiceItems(names.toTypedArray(), checked, object : DialogInterface.OnClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int) {
                        selected[0] = which
                    }

                })
                .setPositiveButton(android.R.string.ok, object : DialogInterface.OnClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int) {
                        PreferenceManager.setDefaultWallet(ids[selected[0]])
                        setupCurrentDefaultWallet()
                    }

                })
                .setNegativeButton(android.R.string.cancel, null)
                .show()
    }

    private fun setupCurrentDefaultWallet() {
        val stored = PreferenceManager.getDefaultWallet()
        var summary: String? = null
        if (stored != PreferenceManager.NO_DEFAULT_WALLET) {
            summary = getWalletLabel(stored)
        }
        if (summary == null) {
            summary = getString(R.string.setting_default_wallet_current)
        }
        mDefaultWalletPreference!!.setSummary(summary)
    }

    /**
     * The wallet's name, marked when it is archived, or null when the id names no wallet or a
     * deleted one.
     */
    private fun getWalletLabel(walletId: Long): String? {
        var label: String? = null
        val cursor: Cursor? = requireActivity().contentResolver.query(
                DataContentProvider.CONTENT_WALLETS,
                arrayOf(Contract.Wallet.NAME, Contract.Wallet.ARCHIVED),
                Contract.Wallet.ID + " = ?",
                arrayOf(walletId.toString()), null)
        if (cursor != null) {
            try {
                if (cursor.moveToFirst()) {
                    label = cursor.getString(cursor.getColumnIndexOrThrow(Contract.Wallet.NAME))
                    val archived = cursor.getColumnIndexOrThrow(Contract.Wallet.ARCHIVED)
                    if (cursor.getInt(archived) != 0) {
                        label = getString(R.string.setting_default_wallet_archived, label)
                    }
                }
            } finally {
                cursor.close()
            }
        }
        return label
    }

    private fun setupCurrentCalendar() {
        val calendar = PreferenceManager.getCurrentCalendar()
        mCalendarPreference!!.setValue(calendar.toString())
        mCalendarPreference!!.setSummary(CalendarNames.getName(calendar))
    }

    private fun setupCurrentDateFormat() {
        val index = PreferenceManager.getCurrentDateFormatIndex()
        val summary = DateFormatter.getFormattedDateTime(Calendar.getInstance().time, index)
        mDateFormatPreference!!.setValue(index.toString())
        mDateFormatPreference!!.setSummary(summary)
    }

    override fun onResume() {
        super.onResume()
        // the 12 or 24 hour choice lives in the system settings, which the Time format row links
        // to, so everything that renders a time can be stale on the way back: the two summaries
        // and the nine dated examples inside the date format dialog
        setupCurrentTimeFormat()
        setupCurrentDateFormat()
        setupDateFormatEntries()
    }

    private fun setupDateFormatEntries() {
        val now = Calendar.getInstance().time
        mDateFormatPreference!!.setEntries(arrayOf(
                DateFormatter.getFormattedDateTime(now, PreferenceManager.DATE_FORMAT_TYPE_0),
                DateFormatter.getFormattedDateTime(now, PreferenceManager.DATE_FORMAT_TYPE_1),
                DateFormatter.getFormattedDateTime(now, PreferenceManager.DATE_FORMAT_TYPE_2),
                DateFormatter.getFormattedDateTime(now, PreferenceManager.DATE_FORMAT_TYPE_3),
                DateFormatter.getFormattedDateTime(now, PreferenceManager.DATE_FORMAT_TYPE_4),
                DateFormatter.getFormattedDateTime(now, PreferenceManager.DATE_FORMAT_TYPE_5),
                DateFormatter.getFormattedDateTime(now, PreferenceManager.DATE_FORMAT_TYPE_6),
                DateFormatter.getFormattedDateTime(now, PreferenceManager.DATE_FORMAT_TYPE_7),
                DateFormatter.getFormattedDateTime(now, PreferenceManager.DATE_FORMAT_TYPE_8)
        ))
    }

    private fun setupCurrentTimeFormat() {
        val example = DateFormatter.getFormattedTime(Calendar.getInstance().time)
        mTimeFormatPreference!!.setSummary(getString(R.string.setting_summary_ui_time_format, example))
    }

    private fun setupCurrentFirstDayOfWeek() {
        val index = PreferenceManager.getFirstDayOfWeek()
        val weekdays = DateFormatSymbols().weekdays
        mFirstDayWeekPreference!!.setValue(index.toString())
        mFirstDayWeekPreference!!.setSummary(weekdays[index])
    }

    private fun setupCurrentFirstDayOfMonth() {
        val index = PreferenceManager.getFirstDayOfMonth()
        mFirstDayMonthPreference!!.setValue(index.toString())
        mFirstDayMonthPreference!!.setSummary(String.format(Locale.getDefault(), "%d", index))
    }

    private fun setupCurrentGroupType() {
        val groupType = PreferenceManager.getCurrentGroupType()
        mGroupTypePreference!!.setValue(groupType.getType().toString())
        when (groupType) {
            Group.DAILY ->
                mGroupTypePreference!!.setSummary(R.string.setting_item_ui_group_type_daily)
            Group.WEEKLY ->
                mGroupTypePreference!!.setSummary(R.string.setting_item_ui_group_type_weekly)
            Group.MONTHLY ->
                mGroupTypePreference!!.setSummary(R.string.setting_item_ui_group_type_monthly)
            Group.YEARLY ->
                mGroupTypePreference!!.setSummary(R.string.setting_item_ui_group_type_yearly)
        }
    }

    private fun setupCurrentThemeType() {
        if (ThemeEngine.isFollowingSystem()) {
            mThemeTypePreference!!.setValue(THEME_TYPE_SYSTEM)
            mThemeTypePreference!!.setSummary(R.string.setting_item_ui_theme_type_system)
            return
        }
        val theme: ITheme = ThemeEngine.getTheme()
        when (theme.mode) {
            ThemeEngine.Mode.LIGHT -> {
                mThemeTypePreference!!.setValue(THEME_TYPE_LIGHT)
                mThemeTypePreference!!.setSummary(R.string.setting_item_ui_theme_type_light)
            }
            ThemeEngine.Mode.DARK -> {
                mThemeTypePreference!!.setValue(THEME_TYPE_DARK)
                mThemeTypePreference!!.setSummary(R.string.setting_item_ui_theme_type_dark)
            }
            ThemeEngine.Mode.DEEP_DARK -> {
                mThemeTypePreference!!.setValue(THEME_TYPE_DEEP_DARK)
                mThemeTypePreference!!.setSummary(R.string.setting_item_ui_theme_type_deep_dark)
            }
        }
    }

    private fun setupThemeColorsVisible() {
        val visible = !DynamicColors.isDynamicColorAvailable() || !ThemeEngine.isSystemColorsEnabled()
        mColorPrimaryPreference!!.setVisible(visible)
        mColorAccentPreference!!.setVisible(visible)
    }

    /**
     * The two theme pickers start from the saved colors, never from the theme. While the system
     * colors are in use the theme answers with the wallpaper colors, and a picker keeps its color
     * across a recreate, so it would still show and offer them once the switch is turned off.
     */
    private fun onCreateFragments(fragmentManager: FragmentManager) {
        mColorIncomePicker = ColorPicker.createPicker(fragmentManager, TAG_COLOR_INCOME, PreferenceManager.getCurrentIncomeColor(), false, this)
        mColorExpensePicker = ColorPicker.createPicker(fragmentManager, TAG_COLOR_EXPENSE, PreferenceManager.getCurrentExpenseColor(), false, this)
        mColorPrimaryPicker = ColorPicker.createPicker(fragmentManager, TAG_COLOR_PRIMARY, ThemeEngine.getSavedColorPrimary(), false, this)
        mColorAccentPicker = ColorPicker.createPicker(fragmentManager, TAG_COLOR_ACCENT, ThemeEngine.getSavedColorAccent(), true, this)
        mCustomDigitSetupDialog = fragmentManager.findFragmentByTag(TAG_CUSTOM_DIGIT) as CustomDigitSetupDialog?
        if (mCustomDigitSetupDialog == null) {
            mCustomDigitSetupDialog = CustomDigitSetupDialog.newInstance()
        }
    }

    override fun onColorChanged(tag: String?, color: Int, autoFired: Boolean) {
        when (tag!!) {
            TAG_COLOR_INCOME -> {
                mColorIncomePreference!!.setColor(color)
                if (!autoFired) {
                    PreferenceManager.setCurrentIncomeColor(color)
                }
            }
            TAG_COLOR_EXPENSE -> {
                mColorExpensePreference!!.setColor(color)
                if (!autoFired) {
                    PreferenceManager.setCurrentExpenseColor(color)
                }
            }
            TAG_COLOR_PRIMARY -> {
                mColorPrimaryPreference!!.setColor(color)
                if (!autoFired) {
                    ThemeEngine.setColorPrimary(color)
                }
            }
            TAG_COLOR_ACCENT -> {
                mColorAccentPreference!!.setColor(color)
                if (!autoFired) {
                    ThemeEngine.setColorAccent(color)
                }
            }
        }
    }

    override fun onColorPreview(tag: String?, color: Int): Boolean {
        when (tag!!) {
            TAG_COLOR_PRIMARY ->
                return ThemeEngine.previewColorPrimary(color)
            TAG_COLOR_ACCENT ->
                return ThemeEngine.previewColorAccent(color)
            else ->
                return false
        }
    }

    override fun onColorPreviewEnded() {
        ThemeEngine.clearPreview()
    }
}
