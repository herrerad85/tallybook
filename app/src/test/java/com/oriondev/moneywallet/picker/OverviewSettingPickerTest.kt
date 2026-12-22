package com.oriondev.moneywallet.picker

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Parcel
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.model.Group
import com.oriondev.moneywallet.model.OverviewSetting
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.testing.FixedClock
import com.oriondev.moneywallet.testing.JalaliInTehran
import com.oriondev.moneywallet.utils.DateUtils

import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
class OverviewSettingPickerTest {

    companion object {

        private const val TAG = "OverviewSettingPickerTest::Picker"
        private const val PARENT_TAG = "OverviewSettingPickerTest::Parent"
        private const val PREFERENCES_FILE = "preferences"
    }

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun startFromEmptyPreferences() {
        androidx.preference.PreferenceManager.getDefaultSharedPreferences(context).edit().clear().commit()
        preferences().edit().clear().commit()
        PreferenceManager.initialize(context)
    }

    @Test
    fun aFreshOpenWithNothingSavedFollowsTheSettingsGroupingAndShowsNetIncomes() {
        PreferenceManager.setCurrentGroupType(Group.WEEKLY)
        val setting = settingOfAFreshOpen()
        assertEquals(Group.WEEKLY, setting.getGroupType())
        assertEquals(OverviewSetting.Type.CASH_FLOW, setting.getType())
        assertEquals(OverviewSetting.CashFlow.NET_INCOMES, setting.getCashFlow())
        assertEquals(startOfCurrentMonth(), setting.getStartDate())
        assertEquals(endOfCurrentMonth(), setting.getEndDate())
    }

    @Test
    fun aFreshOpenAfterOkComesBackWithTheConfirmedGroupingAndCashFlow() {
        PreferenceManager.setCurrentGroupType(Group.DAILY)
        confirmOnAFreshOpen(OverviewSetting(Date(), Date(), Group.WEEKLY, OverviewSetting.CashFlow.EXPENSES))
        val setting = settingOfAFreshOpen()
        assertEquals(Group.WEEKLY, setting.getGroupType())
        assertEquals(OverviewSetting.Type.CASH_FLOW, setting.getType())
        assertEquals(OverviewSetting.CashFlow.EXPENSES, setting.getCashFlow())
        assertEquals(startOfCurrentMonth(), setting.getStartDate())
        assertEquals(endOfCurrentMonth(), setting.getEndDate())
    }

    @Test
    fun anOverviewOkLeavesTheSettingsGroupingAlone() {
        PreferenceManager.setCurrentGroupType(Group.DAILY)
        confirmOnAFreshOpen(OverviewSetting(Date(), Date(), Group.WEEKLY, OverviewSetting.CashFlow.NET_INCOMES))
        assertEquals(Group.DAILY, PreferenceManager.getCurrentGroupType())
        assertEquals(PreferenceManager.GROUP_TYPE_DAILY, preferences().getInt("group_type", -1))
    }

    @Test
    fun aSettingsGroupingChangedAfterAnOverviewOkDoesNotChangeTheNextFreshOpen() {
        PreferenceManager.setCurrentGroupType(Group.MONTHLY)
        confirmOnAFreshOpen(OverviewSetting(Date(), Date(), Group.YEARLY, OverviewSetting.CashFlow.NET_INCOMES))
        PreferenceManager.setCurrentGroupType(Group.DAILY)
        val setting = settingOfAFreshOpen()
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        assertEquals(Group.YEARLY, setting.getGroupType())
        assertEquals(dayStart(currentYear - 3, Calendar.JANUARY, 1), setting.getStartDate())
        assertEquals(dayEnd(currentYear, Calendar.DECEMBER, 31), setting.getEndDate())
    }

    @Test
    fun anOkInCategoryModeKeepsTheLastCashFlowAndTheNextFreshOpenIsCashFlowAgain() {
        PreferenceManager.setCurrentGroupType(Group.DAILY)
        val controller = openPicker()
        try {
            val picker = pickerOf(controller)
            picker.onOverviewSettingChanged(OverviewSetting(Date(), Date(), Group.MONTHLY, OverviewSetting.CashFlow.EXPENSES))
            picker.onOverviewSettingChanged(OverviewSetting(Date(), Date(), Group.YEARLY, 7L))
        } finally {
            controller.close()
        }
        val setting = settingOfAFreshOpen()
        assertEquals(OverviewSetting.Type.CASH_FLOW, setting.getType())
        assertEquals(OverviewSetting.CashFlow.EXPENSES, setting.getCashFlow())
        assertEquals(Group.YEARLY, setting.getGroupType())
    }

    @Test
    fun aRecreateWithSavedStateKeepsCategoryModeAndTheCustomRange() {
        val first = openPicker()
        val saved = Bundle()
        try {
            pickerOf(first).onOverviewSettingChanged(OverviewSetting(
                    dayStart(2024, Calendar.FEBRUARY, 3), dayStart(2024, Calendar.MARCH, 17), Group.DAILY, 42L))
            first.pause().stop().saveInstanceState(saved)
        } finally {
            first.destroy()
        }
        val second: ActivityController<AppCompatActivity> =
                Robolectric.buildActivity(AppCompatActivity::class.java).setup(parcelled(saved))
        try {
            val setting = requireNotNull(pickerOf(second).getCurrentSettings())
            assertEquals(OverviewSetting.Type.CATEGORY, setting.getType())
            assertEquals(42L, setting.getCategoryId())
            assertEquals(dayStart(2024, Calendar.FEBRUARY, 3), setting.getStartDate())
            assertEquals(dayEnd(2024, Calendar.MARCH, 17), setting.getEndDate())
        } finally {
            second.close()
        }
    }

    @Test
    fun aSavedOverviewGroupingOutsideTheKnownRangeFallsBackToTheSettingsGrouping() {
        PreferenceManager.setCurrentGroupType(Group.WEEKLY)
        preferences().edit().putInt("overview_group_type", 4).commit()
        val setting = settingOfAFreshOpen()
        assertEquals(Group.WEEKLY, setting.getGroupType())
    }

    @Test
    fun aSavedCashFlowNameThatMatchesNoConstantFallsBackToNetIncomes() {
        preferences().edit().putString("overview_cash_flow", "SAVINGS").commit()
        val setting = settingOfAFreshOpen()
        assertEquals(OverviewSetting.CashFlow.NET_INCOMES, setting.getCashFlow())
    }

    @Test
    fun anOpenWithoutOkSavesNothingSoTheNextFreshOpenFollowsALaterSettingsGrouping() {
        PreferenceManager.setCurrentGroupType(Group.MONTHLY)
        settingOfAFreshOpen()
        PreferenceManager.setCurrentGroupType(Group.WEEKLY)
        val setting = settingOfAFreshOpen()
        assertEquals(Group.WEEKLY, setting.getGroupType())
    }

    @Test
    fun anOpenUnderAControllerWithoutOkSavesNothingSoTheNextFreshOpenFollowsALaterSettingsGrouping() {
        PreferenceManager.setCurrentGroupType(Group.MONTHLY)
        val controller = openPickerUnderController()
        try {
            assertEquals(listOf(Group.MONTHLY), parentOf(controller).heard.map { it?.getGroupType() })
        } finally {
            controller.close()
        }
        PreferenceManager.setCurrentGroupType(Group.WEEKLY)
        val setting = settingOfAFreshOpen()
        assertEquals(Group.WEEKLY, setting.getGroupType())
    }

    @Test
    fun aRecreateUnderAControllerWithoutOkSavesNothingSoTheNextFreshOpenFollowsALaterSettingsGrouping() {
        PreferenceManager.setCurrentGroupType(Group.MONTHLY)
        val first = openPickerUnderController()
        val saved = Bundle()
        try {
            first.pause().stop().saveInstanceState(saved)
        } finally {
            first.destroy()
        }
        PreferenceManager.setCurrentGroupType(Group.DAILY)
        val second: ActivityController<AppCompatActivity> =
                Robolectric.buildActivity(AppCompatActivity::class.java).setup(parcelled(saved))
        try {
            assertEquals(listOf(Group.MONTHLY), parentOf(second).heard.map { it?.getGroupType() })
        } finally {
            second.close()
        }
        PreferenceManager.setCurrentGroupType(Group.WEEKLY)
        val setting = settingOfAFreshOpen()
        assertEquals(Group.WEEKLY, setting.getGroupType())
    }

    @Test
    fun aConfirmedDailyGroupingComesBackOnTheNextFreshOpen() {
        PreferenceManager.setCurrentGroupType(Group.MONTHLY)
        confirmOnAFreshOpen(OverviewSetting(Date(), Date(), Group.DAILY, OverviewSetting.CashFlow.NET_INCOMES))
        val setting = settingOfAFreshOpen()
        assertEquals(Group.DAILY, setting.getGroupType())
    }

    @Test
    fun confirmingNetIncomesAfterExpensesComesBackAsNetIncomes() {
        confirmOnAFreshOpen(OverviewSetting(Date(), Date(), Group.WEEKLY, OverviewSetting.CashFlow.EXPENSES))
        confirmOnAFreshOpen(OverviewSetting(Date(), Date(), Group.WEEKLY, OverviewSetting.CashFlow.NET_INCOMES))
        val setting = settingOfAFreshOpen()
        assertEquals(OverviewSetting.CashFlow.NET_INCOMES, setting.getCashFlow())
    }

    @Test
    fun anOkOnTheSettingsGroupingStillKeepsItWhenTheSettingsGroupingChangesLater() {
        PreferenceManager.setCurrentGroupType(Group.MONTHLY)
        confirmOnAFreshOpen(OverviewSetting(Date(), Date(), Group.MONTHLY, OverviewSetting.CashFlow.NET_INCOMES))
        PreferenceManager.setCurrentGroupType(Group.WEEKLY)
        val setting = settingOfAFreshOpen()
        assertEquals(Group.MONTHLY, setting.getGroupType())
    }

    @Test
    fun withJalaliAWeeklyOverviewOpensOnTheCurrentJalaliMonth() = JalaliInTehran.run {
        assertEquals("2026-03-21 00:00:00.000 2026-04-20 23:59:59.999", rangeOfAFreshOpen(Group.WEEKLY, "2026-04-10 15:30:00"))
        PreferenceManager.setCurrentFirstDayOfMonth(15)
        assertEquals("2026-03-06 00:00:00.000 2026-04-03 23:59:59.999", rangeOfAFreshOpen(Group.WEEKLY, "2026-04-03 23:59:59"))
        PreferenceManager.setCurrentFirstDayOfMonth(28)
        assertEquals("2026-03-19 00:00:00.000 2026-04-16 23:59:59.999", rangeOfAFreshOpen(Group.WEEKLY, "2026-04-10 15:30:00"))
    }

    @Test
    fun withJalaliAMonthlyOverviewOpensOnTheCurrentJalaliYear() = JalaliInTehran.run {
        assertEquals("2025-03-21 00:00:00.000 2026-03-20 23:59:59.999", rangeOfAFreshOpen(Group.MONTHLY, "2026-01-10 15:30:00"))
        assertEquals("2026-03-21 00:00:00.000 2027-03-20 23:59:59.999", rangeOfAFreshOpen(Group.MONTHLY, "2026-04-10 15:30:00"))
    }

    @Test
    fun withJalaliAYearlyOverviewOpensOnTheCurrentJalaliYearAndTheThreeBeforeIt() = JalaliInTehran.run {
        assertEquals("2022-03-21 00:00:00.000 2026-03-20 23:59:59.999", rangeOfAFreshOpen(Group.YEARLY, "2026-01-10 15:30:00"))
        assertEquals("2023-03-21 00:00:00.000 2027-03-20 23:59:59.999", rangeOfAFreshOpen(Group.YEARLY, "2026-04-10 15:30:00"))
        assertEquals("2024-03-20 00:00:00.000 2028-03-19 23:59:59.999", rangeOfAFreshOpen(Group.YEARLY, "2027-04-10 15:30:00"))
    }

    @Test
    fun withGregorianTheThreeRangesAreTheGregorianMonthYearAndFourYears() = JalaliInTehran.run {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
        PreferenceManager.setCurrentFirstDayOfMonth(15)
        assertEquals("2026-03-15 00:00:00.000 2026-04-14 23:59:59.999", rangeOfAFreshOpen(Group.WEEKLY, "2026-04-10 15:30:00"))
        assertEquals("2026-01-01 00:00:00.000 2026-12-31 23:59:59.999", rangeOfAFreshOpen(Group.MONTHLY, "2026-04-10 15:30:00"))
        assertEquals("2023-01-01 00:00:00.000 2026-12-31 23:59:59.999", rangeOfAFreshOpen(Group.YEARLY, "2026-04-10 15:30:00"))
    }

    @Test
    fun inNuukAGregorianMonthWhoseLastHourIsSkippedEndsBeforeOneOClockOfTheNextDay() = JalaliInTehran.run {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_GREGORIAN)
        PreferenceManager.setCurrentFirstDayOfMonth(28)
        TimeZone.setDefault(TimeZone.getTimeZone("America/Nuuk"))
        assertEquals("2027-02-28 00:00:00.000 2027-03-28 00:59:59.999", rangeOfAFreshOpen(Group.WEEKLY, "2027-03-10 12:00:00"))
    }

    private fun rangeOfAFreshOpen(groupType: Group, now: String): String {
        PreferenceManager.setCurrentGroupType(groupType)
        val setting = FixedClock.at(DateUtils.getDateFromSQLDateTimeString(now)) { settingOfAFreshOpen() }
        val format = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.ENGLISH)
        return format.format(setting.getStartDate()) + " " + format.format(setting.getEndDate())
    }

    private fun preferences(): SharedPreferences {
        return context.getSharedPreferences(PREFERENCES_FILE, Context.MODE_PRIVATE)
    }

    private fun openPicker(): ActivityController<AppCompatActivity> {
        val controller: ActivityController<AppCompatActivity> =
                Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        val fragmentManager = controller.get().supportFragmentManager
        OverviewSettingPicker.createPicker(fragmentManager, TAG)
        fragmentManager.executePendingTransactions()
        return controller
    }

    private fun openPickerUnderController(): ActivityController<AppCompatActivity> {
        val controller: ActivityController<AppCompatActivity> =
                Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        val parent = ControllerFragment()
        controller.get().supportFragmentManager.beginTransaction().add(parent, PARENT_TAG).commitNow()
        OverviewSettingPicker.createPicker(parent.childFragmentManager, TAG)
        parent.childFragmentManager.executePendingTransactions()
        return controller
    }

    private fun parentOf(controller: ActivityController<AppCompatActivity>): ControllerFragment {
        return controller.get().supportFragmentManager.findFragmentByTag(PARENT_TAG) as ControllerFragment
    }

    private fun pickerOf(controller: ActivityController<AppCompatActivity>): OverviewSettingPicker {
        return controller.get().supportFragmentManager.findFragmentByTag(TAG) as OverviewSettingPicker
    }

    private fun settingOfAFreshOpen(): OverviewSetting {
        val controller = openPicker()
        try {
            return requireNotNull(pickerOf(controller).getCurrentSettings())
        } finally {
            controller.close()
        }
    }

    private fun confirmOnAFreshOpen(setting: OverviewSetting) {
        val controller = openPicker()
        try {
            pickerOf(controller).onOverviewSettingChanged(setting)
        } finally {
            controller.close()
        }
    }

    private fun parcelled(bundle: Bundle): Bundle {
        val parcel = Parcel.obtain()
        try {
            parcel.writeBundle(bundle)
            parcel.setDataPosition(0)
            return requireNotNull(parcel.readBundle(context.classLoader))
        } finally {
            parcel.recycle()
        }
    }

    class ControllerFragment : Fragment(), OverviewSettingPicker.Controller {

        val heard = ArrayList<OverviewSetting?>()

        override fun onOverviewSettingChanged(tag: String?, overviewSetting: OverviewSetting?) {
            heard.add(overviewSetting)
        }
    }

    private fun startOfCurrentMonth(): Date {
        val today = Calendar.getInstance()
        return dayStart(today.get(Calendar.YEAR), today.get(Calendar.MONTH), 1)
    }

    private fun endOfCurrentMonth(): Date {
        val today = Calendar.getInstance()
        return dayEnd(today.get(Calendar.YEAR), today.get(Calendar.MONTH), today.getActualMaximum(Calendar.DAY_OF_MONTH))
    }

    private fun dayStart(year: Int, month: Int, day: Int): Date {
        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(year, month, day, 0, 0, 0)
        return calendar.time
    }

    private fun dayEnd(year: Int, month: Int, day: Int): Date {
        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(year, month, day, 23, 59, 59)
        calendar.set(Calendar.MILLISECOND, 999)
        return calendar.time
    }
}
