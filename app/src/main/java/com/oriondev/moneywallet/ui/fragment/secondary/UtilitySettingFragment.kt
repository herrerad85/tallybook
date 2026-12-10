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

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.PersistableBundle
import android.text.format.DateUtils
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.biometric.BiometricManager
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreferenceCompat
import androidx.recyclerview.widget.RecyclerView
import android.text.InputType
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.broadcast.AddTransactionReceiver
import com.oriondev.moneywallet.broadcast.LocalAction
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.model.LockMode
import com.oriondev.moneywallet.service.AbstractCurrencyRateDownloadIntentService
import com.oriondev.moneywallet.service.ExchangeRateUpdateJobService
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.utils.SystemBars
import com.oriondev.moneywallet.ui.activity.CategoryRuleListActivity
import com.oriondev.moneywallet.ui.activity.CurrencyListActivity
import com.oriondev.moneywallet.ui.activity.LockActivity
import com.oriondev.moneywallet.ui.preference.ThemedInputPreference
import com.oriondev.moneywallet.ui.preference.ThemedListPreference
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.DateFormatter
import com.oriondev.moneywallet.utils.Urls
import com.oriondev.moneywallet.utils.Utils
import com.oriondev.moneywallet.view.MapViewWrapper

import java.text.Collator
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.ArrayList
import java.util.Comparator
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Created by andrea on 07/03/18.
 */
class UtilitySettingFragment : PreferenceFragmentCompat() {

    companion object {

        private const val REQUEST_CODE_LOCK_ACTIVITY = 8239

        private const val HOURS_IN_DAY = 24

        /**
         * Formatted in UTC deliberately. These are hours of a day rather than moments in time, and
         * putting an hour into a local calendar means asking for a wall time that does not exist on the
         * morning the clocks go forward. Which hour depends on the zone: where the shift is at 02:00,
         * that hour vanishes from the list and 03:00 appears twice, once a year.
         */
        private fun hourOfDayFormat(): DateFormat {
            val format = SimpleDateFormat(DateFormatter.getTimePattern(), Locale.getDefault())
            format.setTimeZone(TimeZone.getTimeZone("UTC"))
            return format
        }

        private fun formatHourOfDay(format: DateFormat, hour: Int): String {
            return format.format(Date(hour * DateUtils.HOUR_IN_MILLIS))
        }

        private fun copyAutomationCode(context: Context) {
            val clip = ClipData.newPlainText(context.getString(R.string.title_automation_code),
                    PreferenceManager.getAutomationCode())
            val extras = PersistableBundle()
            extras.putBoolean("android.content.extra.IS_SENSITIVE", true)
            clip.description.setExtras(extras)
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager?
            clipboard!!.setPrimaryClip(clip)
        }
    }

    /**
     * A fragment has to register before it is created, so this cannot move to the point of use.
     */
    private val mNotificationPermissionLauncher: ActivityResultLauncher<String> =
            registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                // nothing to do either way. the reminder is scheduled on a denial too, its
                // alarm just fires into nothing, and the ask is already recorded as spent.
            }

    private var mDailyReminderPreference: ThemedListPreference? = null
    private var mSecurityModeListPreference: ThemedListPreference? = null
    private var mSecurityModeChangeKeyPreference: Preference? = null
    private var mExchangeRateServiceListPreference: ThemedListPreference? = null
    private var mExchangeRateCustomApiKey: ThemedInputPreference? = null
    private var mMapTileServerPreference: ThemedInputPreference? = null
    private var mExchangeRateUpdatePreference: Preference? = null
    private var mExchangeRateDailyUpdatePreference: SwitchPreferenceCompat? = null
    private var mMainCurrencyPreference: ThemedListPreference? = null
    private var mCurrencyManagementPreference: Preference? = null
    private var mCategoryRulesPreference: Preference? = null
    private var mAutomationSavePreference: SwitchPreferenceCompat? = null
    private var mAutomationCodePreference: Preference? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val activity: Activity? = activity
        if (activity != null) {
            val broadcastManager = LocalBroadcastManager.getInstance(activity)
            broadcastManager.registerReceiver(mLocalBroadcastReceiver, IntentFilter(LocalAction.ACTION_EXCHANGE_RATES_UPDATED))
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        val activity: Activity? = activity
        if (activity != null) {
            val broadcastManager = LocalBroadcastManager.getInstance(activity)
            broadcastManager.unregisterReceiver(mLocalBroadcastReceiver)
        }
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        addPreferencesFromResource(R.xml.settings_utility)
        mDailyReminderPreference = findPreference<ThemedListPreference>("daily_reminder")
        mSecurityModeListPreference = findPreference<ThemedListPreference>("security_mode")
        mSecurityModeChangeKeyPreference = findPreference<Preference>("security_change_key")
        mExchangeRateServiceListPreference = findPreference<ThemedListPreference>("exchange_rate_source")
        mExchangeRateCustomApiKey = findPreference<ThemedInputPreference>("exchange_rate_api_key")
        mExchangeRateUpdatePreference = findPreference<Preference>("exchange_rate_update")
        mExchangeRateDailyUpdatePreference = findPreference<SwitchPreferenceCompat>("exchange_rate_daily_update")
        mMainCurrencyPreference = findPreference<ThemedListPreference>("main_currency")
        mCurrencyManagementPreference = findPreference<Preference>("currency_management")
        mCategoryRulesPreference = findPreference<Preference>("category_rules")
        mAutomationSavePreference = findPreference<SwitchPreferenceCompat>("automation_save")
        mAutomationCodePreference = findPreference<Preference>("automation_code")
        mMapTileServerPreference = findPreference<ThemedInputPreference>("map_tile_server")
        if (!MapViewWrapper.supportsCustomTileServer()) {
            val mapCategory = findPreference<PreferenceCategory>("map_category")
            if (mapCategory != null) {
                preferenceScreen.removePreference(mapCategory)
            }
            mMapTileServerPreference = null
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // setup preference logic
        // must precede setupCurrentDailyReminder below: setting the value looks it up in the
        // entry values, and onResume is too late because it runs after this
        setupDailyReminderEntries()
        if (isFingerprintAuthSupported(activity)) {
            mSecurityModeListPreference!!.setEntries(arrayOf(
                    getString(R.string.setting_item_security_none),
                    getString(R.string.setting_item_security_pin),
                    getString(R.string.setting_item_security_sequence),
                    getString(R.string.setting_item_security_fingerprint)
            ))
            mSecurityModeListPreference!!.setEntryValues(arrayOf(
                    PreferenceManager.LOCK_MODE_NONE.toString(),
                    PreferenceManager.LOCK_MODE_PIN.toString(),
                    PreferenceManager.LOCK_MODE_SEQUENCE.toString(),
                    PreferenceManager.LOCK_MODE_FINGERPRINT.toString()
            ))
        } else {
            mSecurityModeListPreference!!.setEntries(arrayOf(
                    getString(R.string.setting_item_security_none),
                    getString(R.string.setting_item_security_pin),
                    getString(R.string.setting_item_security_sequence)
            ))
            mSecurityModeListPreference!!.setEntryValues(arrayOf(
                    PreferenceManager.LOCK_MODE_NONE.toString(),
                    PreferenceManager.LOCK_MODE_PIN.toString(),
                    PreferenceManager.LOCK_MODE_SEQUENCE.toString()
            ))
        }
        mExchangeRateServiceListPreference!!.setEntries(arrayOf(
                getString(R.string.setting_item_utility_exchange_rates_service_currency_api),
                getString(R.string.setting_item_utility_exchange_rates_service_oer)
        ))
        mExchangeRateServiceListPreference!!.setEntryValues(arrayOf(
                PreferenceManager.SERVICE_CURRENCY_API.toString(),
                PreferenceManager.SERVICE_OPEN_EXCHANGE_RATE.toString()
        ))
        setupMainCurrencyEntries()
        // setup current (or default) values
        setupCurrentDailyReminder()
        setupCurrentLockMode()
        setupCurrentMapTileServer()
        setupCurrentExchangeRateService()
        setupCurrentExchangeRateCustomApiKey()
        setupCurrentExchangeRateUpdate()
        setupCurrentExchangeRateDailyUpdate()
        setupCurrentMainCurrency()
        setupCurrentAutomationSave()
        // attach a listener to get notified when values changes
        mDailyReminderPreference!!.setOnPreferenceChangeListener(object : Preference.OnPreferenceChangeListener {

            override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
                val hour = Integer.parseInt(newValue as String?)
                PreferenceManager.setCurrentDailyReminder(activity, hour)
                setupCurrentDailyReminder()
                if (hour != PreferenceManager.DAILY_REMINDER_DISABLED) {
                    requestNotificationPermission()
                }
                return false
            }

        })
        mSecurityModeListPreference!!.setOnPreferenceChangeListener(object : Preference.OnPreferenceChangeListener {

            override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
                val oldValue = (preference as ThemedListPreference).getValue()
                val value = newValue as String?
                if (TextUtils.equals(oldValue, value)) {
                    // the value is not changed
                    return false
                }
                var intent: Intent? = null
                val integerValue = Integer.parseInt(value)
                when (integerValue) {
                    PreferenceManager.LOCK_MODE_NONE ->
                        intent = LockActivity.disableLock(activity)
                    PreferenceManager.LOCK_MODE_PIN, PreferenceManager.LOCK_MODE_SEQUENCE, PreferenceManager.LOCK_MODE_FINGERPRINT ->
                        if (Integer.parseInt(oldValue) == PreferenceManager.LOCK_MODE_NONE) {
                            intent = LockActivity.enableLock(activity, LockMode.get(integerValue))
                        } else {
                            intent = LockActivity.changeMode(activity, LockMode.get(integerValue))
                        }
                }
                if (intent != null) {
                    startActivityForResult(intent, REQUEST_CODE_LOCK_ACTIVITY)
                }
                return false
            }

        })
        mSecurityModeChangeKeyPreference!!.setOnPreferenceClickListener(object : Preference.OnPreferenceClickListener {

            override fun onPreferenceClick(preference: Preference): Boolean {
                startActivity(LockActivity.changeKey(activity))
                return false
            }

        })
        mExchangeRateServiceListPreference!!.setOnPreferenceChangeListener(object : Preference.OnPreferenceChangeListener {

            override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
                val index = Integer.parseInt(newValue as String?)
                PreferenceManager.setCurrentExchangeRateService(index)
                setupCurrentExchangeRateService()
                setupCurrentExchangeRateCustomApiKey()
                return false
            }

        })
        mExchangeRateCustomApiKey!!.setInput(R.string.setting_item_utility_exchange_rates_custom_api_key_hint, true, InputType.TYPE_CLASS_TEXT)
        mExchangeRateCustomApiKey!!.setOnPreferenceChangeListener(object : Preference.OnPreferenceChangeListener {

            override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
                val service = PreferenceManager.getCurrentExchangeRateService()
                PreferenceManager.setServiceApiKey(service, newValue as String?)
                setupCurrentExchangeRateCustomApiKey()
                return false
            }

        })
        if (mMapTileServerPreference != null) {
            mMapTileServerPreference!!.setInput(R.string.setting_hint_map_tile_server, true, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
            mMapTileServerPreference!!.setOnPreferenceChangeListener(object : Preference.OnPreferenceChangeListener {

                override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
                    val url: String? = if (newValue != null) (newValue as String).trim { it <= ' ' } else null
                    if (!TextUtils.isEmpty(url) && !Urls.isUsableTileAddress(url)) {
                        // rejected here because at map load a bad address is simply ignored, so
                        // the map quietly keeps using the default and the setting looks applied
                        mMapTileServerPreference!!.setSummary(R.string.setting_summary_map_tile_server_invalid)
                        // the widget keeps whatever was typed, and that value is both the
                        // dialog's prefill and how it decides something changed. Put the stored one
                        // back, or retyping the same bad address is silently a no op
                        mMapTileServerPreference!!.setCurrentValue(PreferenceManager.getMapTileServer())
                        return false
                    }
                    PreferenceManager.setMapTileServer(url)
                    setupCurrentMapTileServer()
                    return false
                }

            })
            setupCurrentMapTileServer()
        }
        mExchangeRateUpdatePreference!!.setOnPreferenceClickListener(object : Preference.OnPreferenceClickListener {

            override fun onPreferenceClick(preference: Preference): Boolean {
                startExchangeRateUpdate()
                return false
            }

        })
        mExchangeRateDailyUpdatePreference!!.setOnPreferenceChangeListener(object : Preference.OnPreferenceChangeListener {

            override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
                PreferenceManager.setExchangeRateDailyUpdateEnabled(newValue as Boolean)
                ExchangeRateUpdateJobService.scheduleExchangeRateUpdateTask(preference.context)
                setupCurrentExchangeRateDailyUpdate()
                return false
            }

        })
        mMainCurrencyPreference!!.setOnPreferenceChangeListener(object : Preference.OnPreferenceChangeListener {

            override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
                val iso: String? = if (TextUtils.isEmpty(newValue as String?)) null else newValue as String?
                PreferenceManager.setMainCurrency(preference.context, iso)
                setupCurrentMainCurrency()
                if (iso != null) {
                    startExchangeRateUpdate()
                }
                return false
            }

        })
        mCurrencyManagementPreference!!.setOnPreferenceClickListener(object : Preference.OnPreferenceClickListener {

            override fun onPreferenceClick(preference: Preference): Boolean {
                val activity: Activity? = activity
                if (activity != null) {
                    val intent = Intent(activity, CurrencyListActivity::class.java)
                    intent.putExtra(CurrencyListActivity.ACTIVITY_MODE, CurrencyListActivity.CURRENCY_MANAGER)
                    startActivity(intent)
                }
                return false
            }

        })
        mCategoryRulesPreference!!.setOnPreferenceClickListener(object : Preference.OnPreferenceClickListener {

            override fun onPreferenceClick(preference: Preference): Boolean {
                val activity: Activity? = activity
                if (activity != null) {
                    startActivity(Intent(activity, CategoryRuleListActivity::class.java))
                }
                return false
            }

        })
        mAutomationSavePreference!!.setOnPreferenceChangeListener(object : Preference.OnPreferenceChangeListener {

            override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
                if (newValue as Boolean) {
                    PreferenceManager.setAutomationCode(AddTransactionReceiver.newCode())
                    PreferenceManager.setAutomationSaveEnabled(true)
                    showAutomationCode()
                } else {
                    PreferenceManager.setAutomationSaveEnabled(false)
                    PreferenceManager.setAutomationCode(null)
                }
                setupCurrentAutomationSave()
                return false
            }

        })
        mAutomationCodePreference!!.setOnPreferenceClickListener(object : Preference.OnPreferenceClickListener {

            override fun onPreferenceClick(preference: Preference): Boolean {
                showAutomationCode()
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

    private fun isFingerprintAuthSupported(context: Context?): Boolean {
        // Hardware present and usable, or present but not yet enrolled (the lock screen then
        // guides the user to set up a fingerprint). Mirrors the old isHardwareDetected() semantics.
        val status = BiometricManager.from(context as Context).canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_STRONG)
        return status == BiometricManager.BIOMETRIC_SUCCESS
                || status == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED
    }

    override fun onResume() {
        super.onResume()
        // the 12 or 24 hour choice lives in the system settings and changing it is not a
        // configuration change, so nothing recreates this screen on the way back
        setupDailyReminderEntries()
        setupCurrentDailyReminder()
        // this row renders a time too, from the same place, so leaving it out would have the two
        // rows on one screen disagreeing about the format
        setupCurrentExchangeRateUpdate()
        setupMainCurrencyEntries()
        setupCurrentMainCurrency()
    }

    /**
     * The hours were written out as fixed 24 hour strings, which read wrong on a device set to 12
     * hour and in Persian, which does not use Latin digits. The pattern comes from DateFormatter so
     * this row follows the same decision as every other time in the app rather than deriving it
     * again from the platform.
     */
    private fun setupDailyReminderEntries() {
        val entries = arrayOfNulls<String>(HOURS_IN_DAY + 1)
        val values = arrayOfNulls<String>(HOURS_IN_DAY + 1)
        entries[0] = getString(R.string.setting_item_daily_reminder_none)
        values[0] = PreferenceManager.DAILY_REMINDER_DISABLED.toString()
        val format = hourOfDayFormat()
        for (hour in 0 until HOURS_IN_DAY) {
            entries[hour + 1] = formatHourOfDay(format, hour)
            values[hour + 1] = hour.toString()
        }
        mDailyReminderPreference!!.setEntries(entries as Array<String>)
        mDailyReminderPreference!!.setEntryValues(values as Array<String>)
    }

    private fun requestNotificationPermission() {
        val activity: Activity? = activity
        if (activity != null && Utils.shouldAskNotificationPermission(activity)) {
            PreferenceManager.setAskedNotificationPermission()
            mNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun setupCurrentDailyReminder() {
        val hour = PreferenceManager.getCurrentDailyReminder()
        mDailyReminderPreference!!.setValue(hour.toString())
        if (hour == PreferenceManager.DAILY_REMINDER_DISABLED) {
            mDailyReminderPreference!!.setSummary(R.string.setting_item_daily_reminder_none)
        } else {
            val summary = getString(R.string.setting_summary_daily_reminder, formatHourOfDay(hourOfDayFormat(), hour))
            mDailyReminderPreference!!.setSummary(summary)
        }
    }

    private fun setupCurrentLockMode() {
        val lockMode = PreferenceManager.getCurrentLockMode()
        mSecurityModeListPreference!!.setValue(lockMode.getValueAsString())
        when (lockMode) {
            LockMode.NONE -> {
                mSecurityModeListPreference!!.setSummary(R.string.setting_item_security_none)
                mSecurityModeChangeKeyPreference!!.setVisible(false)
            }
            LockMode.PIN -> {
                mSecurityModeListPreference!!.setSummary(R.string.setting_item_security_pin)
                mSecurityModeChangeKeyPreference!!.setTitle(R.string.setting_title_security_change_pin)
                mSecurityModeChangeKeyPreference!!.setVisible(true)
            }
            LockMode.SEQUENCE -> {
                mSecurityModeListPreference!!.setSummary(R.string.setting_item_security_sequence)
                mSecurityModeChangeKeyPreference!!.setTitle(R.string.setting_title_security_change_sequence)
                mSecurityModeChangeKeyPreference!!.setVisible(true)
            }
            LockMode.FINGERPRINT -> {
                mSecurityModeListPreference!!.setSummary(R.string.setting_item_security_fingerprint)
                mSecurityModeChangeKeyPreference!!.setVisible(false)
            }
        }
    }

    private fun setupCurrentExchangeRateService() {
        val index = PreferenceManager.getCurrentExchangeRateService()
        mExchangeRateServiceListPreference!!.setValue(index.toString())
        when (index) {
            PreferenceManager.SERVICE_OPEN_EXCHANGE_RATE -> {
                mExchangeRateServiceListPreference!!.setSummary(R.string.setting_item_utility_exchange_rates_service_oer)
                mExchangeRateCustomApiKey!!.setContent(R.string.setting_item_utility_exchange_rates_service_oer_custom_api_key_message)
            }
            PreferenceManager.SERVICE_CURRENCY_API ->
                mExchangeRateServiceListPreference!!.setSummary(R.string.setting_item_utility_exchange_rates_service_currency_api)
        }
        if (index != PreferenceManager.SERVICE_OPEN_EXCHANGE_RATE || PreferenceManager.hasCurrentExchangeRateServiceDefaultApiKey()) {
            mExchangeRateCustomApiKey!!.setVisible(false)
        } else {
            mExchangeRateCustomApiKey!!.setVisible(true)
        }
    }

    private fun setupCurrentMapTileServer() {
        if (mMapTileServerPreference == null) {
            return
        }
        val url: String? = PreferenceManager.getMapTileServer()
        if (TextUtils.isEmpty(url)) {
            mMapTileServerPreference!!.setSummary(R.string.setting_summary_map_tile_server_default)
        } else {
            mMapTileServerPreference!!.setSummary(getString(R.string.setting_summary_map_tile_server, url))
        }
        // without this the dialog opens empty even when a server is configured, so an existing
        // address has to be retyped rather than corrected, and pressing ok on the untouched field
        // clears it
        mMapTileServerPreference!!.setCurrentValue(url)
    }

    private fun setupCurrentExchangeRateCustomApiKey() {
        if (!PreferenceManager.hasCurrentExchangeRateServiceDefaultApiKey()) {
            val apiKey: String? = PreferenceManager.getCurrentExchangeRateServiceCustomApiKey()
            if (!TextUtils.isEmpty(apiKey)) {
                mExchangeRateCustomApiKey!!.setSummary(getString(R.string.setting_summary_exchange_rate_api_key, apiKey))
                mExchangeRateCustomApiKey!!.setCurrentValue(apiKey)
            } else {
                mExchangeRateCustomApiKey!!.setSummary(R.string.setting_summary_exchange_rate_api_key_missing)
                mExchangeRateCustomApiKey!!.setCurrentValue(null)
            }
        } else {
            mExchangeRateCustomApiKey!!.setSummary(null)
            mExchangeRateCustomApiKey!!.setCurrentValue(null)
        }
    }

    private fun setupCurrentExchangeRateUpdate() {
        val timestamp = PreferenceManager.getLastExchangeRateUpdateTimestamp()
        if (timestamp == 0L) {
            mExchangeRateUpdatePreference!!.setSummary(R.string.setting_summary_exchange_rate_never_updated)
            return
        }
        val summary = DateFormatter.getDateFromToday(Date(timestamp))
        val fullSummary = getString(R.string.setting_summary_exchange_rate_update, summary)
        mExchangeRateUpdatePreference!!.setSummary(fullSummary)
    }

    private fun setupCurrentExchangeRateDailyUpdate() {
        mExchangeRateDailyUpdatePreference!!.setChecked(PreferenceManager.isExchangeRateDailyUpdateEnabled())
    }

    private fun setupMainCurrencyEntries() {
        val currencies: MutableList<CurrencyUnit> = ArrayList()
        for (currency in CurrencyManager.getCurrencies()) {
            if (currency.iso != null) {
                currencies.add(currency)
            }
        }
        val collator = Collator.getInstance(Locale.getDefault())
        (currencies as java.util.List<CurrencyUnit>).sort(Comparator.comparing(CurrencyUnit::name, collator).thenComparing(CurrencyUnit::iso as (CurrencyUnit) -> String))
        val entries = arrayOfNulls<String>(currencies.size + 1)
        val values = arrayOfNulls<String>(currencies.size + 1)
        entries[0] = getString(R.string.setting_item_main_currency_none)
        values[0] = ""
        for (i in 0 until currencies.size) {
            entries[i + 1] = currencies[i].name
            values[i + 1] = currencies[i].iso
        }
        mMainCurrencyPreference!!.setEntries(entries as Array<String>)
        mMainCurrencyPreference!!.setEntryValues(values as Array<String>)
    }

    private fun setupCurrentMainCurrency() {
        val iso: String? = PreferenceManager.getMainCurrency()
        val currency: CurrencyUnit? = CurrencyManager.getCurrency(iso)
        if (iso != null && currency == null) {
            PreferenceManager.setMainCurrency(activity, null)
        }
        if (currency != null) {
            mMainCurrencyPreference!!.setValue(currency.iso)
            mMainCurrencyPreference!!.setSummary(currency.name)
        } else {
            mMainCurrencyPreference!!.setValue("")
            mMainCurrencyPreference!!.setSummary(R.string.setting_item_main_currency_none)
        }
    }

    private fun startExchangeRateUpdate() {
        val activity: Activity? = activity
        if (activity != null) {
            val intent = AbstractCurrencyRateDownloadIntentService.buildIntent(activity)
            activity.startService(intent)
        }
    }

    private fun setupCurrentAutomationSave() {
        val enabled = PreferenceManager.isAutomationSaveEnabled()
        mAutomationSavePreference!!.setChecked(enabled)
        mAutomationCodePreference!!.setEnabled(enabled)
    }

    private fun showAutomationCode() {
        val activity: Activity? = activity
        if (activity == null) {
            return
        }
        val dialog = ThemedDialog.buildMaterialDialog(activity)
                .setTitle(R.string.title_automation_code)
                .setMessage(getString(R.string.message_automation_code, PreferenceManager.getAutomationCode()))
                .setPositiveButton(R.string.action_copy) { d, which -> copyAutomationCode(activity) }
                .setNeutralButton(R.string.action_new_code, null)
                .show()
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener { v ->
            PreferenceManager.setAutomationCode(AddTransactionReceiver.newCode())
            dialog.setMessage(getString(R.string.message_automation_code, PreferenceManager.getAutomationCode()))
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == REQUEST_CODE_LOCK_ACTIVITY) {
            setupCurrentLockMode()
        } else {
            super.onActivityResult(requestCode, resultCode, data)
        }
    }

    private var mLocalBroadcastReceiver: BroadcastReceiver = object : BroadcastReceiver() {

        override fun onReceive(context: Context, intent: Intent?) {
            if (LocalAction.ACTION_EXCHANGE_RATES_UPDATED == intent!!.action) {
                setupCurrentExchangeRateUpdate()
            }
        }

    }
}
