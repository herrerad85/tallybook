package com.oriondev.moneywallet.ui.adapter.recycler

import android.app.Activity
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Icon
import com.oriondev.moneywallet.model.IconGroup
import com.oriondev.moneywallet.model.VectorIcon

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController

@RunWith(RobolectricTestRunner::class)
class ScreenReaderLabelTest {

    private lateinit var activity: ActivityController<Activity>
    private lateinit var context: ContextThemeWrapper

    @Before
    fun setUp() {
        activity = Robolectric.buildActivity(Activity::class.java).setup()
        context = ContextThemeWrapper(activity.get(), R.style.MoneyWalletAppTheme)
    }

    @After
    fun tearDown() {
        activity.close()
    }

    @Test
    fun budgetTypeTickImageIsNotReadOnItsOwn() {
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, tickImportance(R.layout.adapter_budget_type_selector_item))
    }

    @Test
    fun dataFormatTickImageIsNotReadOnItsOwn() {
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, tickImportance(R.layout.adapter_data_format_selector_item))
    }

    @Test
    fun eventTickImageIsNotReadOnItsOwn() {
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, tickImportance(R.layout.adapter_event_selector_item))
    }

    @Test
    fun parentCategoryTickImageIsNotReadOnItsOwn() {
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                tickImportance(R.layout.adapter_parent_category_selector_item))
    }

    @Test
    fun personTickImageIsNotReadOnItsOwn() {
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, tickImportance(R.layout.adapter_person_selector_item))
    }

    @Test
    fun placeTickImageIsNotReadOnItsOwn() {
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, tickImportance(R.layout.adapter_place_selector_item))
    }

    @Test
    fun walletTickImageIsNotReadOnItsOwn() {
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, tickImportance(R.layout.adapter_wallet_selector_item))
    }

    @Test
    fun refreshButtonIsLabeledRefreshCurrencyRate() {
        val refreshButton = inflate(R.layout.dialog_currency_exchange_rate).findViewById<View>(R.id.refresh_button)
        assertEquals(context.getString(R.string.menu_refresh_currency_rate), refreshButton.contentDescription?.toString())
    }

    @Test
    fun iconRowIsLabeledWithTheIconName() {
        val icons: MutableList<Icon> = mutableListOf(VectorIcon(JSONObject().put("resource", "ic_icon_dart_board_2")))
        val adapter = IconAdapter(null)
        adapter.setIconGroups(listOf(IconGroup("Sport", icons, listOf("Dartboard"))))
        val holder = adapter.createViewHolder(FrameLayout(context), adapter.getItemViewType(1))
        adapter.bindViewHolder(holder, 1)
        assertEquals("Dartboard", holder.itemView.contentDescription?.toString())
    }

    @Test
    fun reusedIconRowIsLabeledWithTheNewIconName() {
        val icons: MutableList<Icon> = mutableListOf(VectorIcon(JSONObject().put("resource", "ic_icon_dart_board_2")),
                VectorIcon(JSONObject().put("resource", "ic_icon_golf_ball")))
        val adapter = IconAdapter(null)
        adapter.setIconGroups(listOf(IconGroup("Sport", icons, listOf("Dartboard", "Golf"))))
        val holder = adapter.createViewHolder(FrameLayout(context), adapter.getItemViewType(1))
        adapter.bindViewHolder(holder, 1)
        adapter.bindViewHolder(holder, 2)
        assertEquals("Golf", holder.itemView.contentDescription?.toString())
    }

    @Test
    fun filteredIconRowInALaterGroupIsLabeledWithItsOwnName() {
        val sport: MutableList<Icon> = mutableListOf(VectorIcon(JSONObject().put("resource", "ic_icon_dart_board_2")),
                VectorIcon(JSONObject().put("resource", "ic_icon_golf_ball")),
                VectorIcon(JSONObject().put("resource", "ic_icon_basketball")))
        val food: MutableList<Icon> = mutableListOf(VectorIcon(JSONObject().put("resource", "ic_icon_pizza")),
                VectorIcon(JSONObject().put("resource", "ic_icon_hamburger")))
        val adapter = IconAdapter(null)
        adapter.setIconGroups(listOf(IconGroup("Sport", sport, listOf("Dartboard", "Golf", "Basketball")),
                IconGroup("Food", food, listOf("Pizza", "Hamburger"))))
        adapter.setQuery("burger")
        assertEquals(2, adapter.itemCount)
        val holder = adapter.createViewHolder(FrameLayout(context), adapter.getItemViewType(1))
        adapter.bindViewHolder(holder, 1)
        assertEquals("Hamburger", holder.itemView.contentDescription?.toString())
    }

    private fun inflate(layout: Int): View = LayoutInflater.from(context).inflate(layout, null)

    private fun tickImportance(layout: Int): Int =
            inflate(layout).findViewById<View>(R.id.selector_image_view).importantForAccessibility
}
