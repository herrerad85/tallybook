package com.oriondev.moneywallet.ui.adapter.recycler

import android.app.Activity
import android.database.MatrixCursor
import android.os.Looper
import android.view.ContextThemeWrapper
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo

import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.Category
import com.oriondev.moneywallet.model.DataFormat
import com.oriondev.moneywallet.model.Event
import com.oriondev.moneywallet.model.Person
import com.oriondev.moneywallet.model.Place
import com.oriondev.moneywallet.model.Wallet
import com.oriondev.moneywallet.storage.database.Contract

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowAccessibilityManager

@RunWith(RobolectricTestRunner::class)
class SelectorRowCheckedTest {

    companion object {

        private val FIRST_ROW_TICKED = listOf(Triple(true, true, true), Triple(true, false, true),
                Triple(true, false, true))

        private val SECOND_ROW_TICKED = listOf(Triple(true, false, true), Triple(true, true, true),
                Triple(true, false, true))

        private fun cursor(columns: Array<String>, row: (Long) -> Array<Any?>): MatrixCursor =
                MatrixCursor(columns).apply {
                    for (id in 1L..3L) {
                        addRow(row(id))
                    }
                }

        private fun idle() {
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    private lateinit var activity: ActivityController<Activity>
    private lateinit var accessibility: ShadowAccessibilityManager
    private lateinit var recyclerView: RecyclerView

    @Before
    fun setUp() {
        activity = Robolectric.buildActivity(Activity::class.java).setup()
        val context = ContextThemeWrapper(activity.get(), R.style.MoneyWalletAppTheme)
        accessibility = shadowOf(context.getSystemService(AccessibilityManager::class.java))
        accessibility.setEnabled(true)
        recyclerView = RecyclerView(context)
        recyclerView.layoutManager = LinearLayoutManager(context)
    }

    @After
    fun tearDown() {
        activity.close()
    }

    @Test
    fun budgetTypeRowReadsCheckedWhenTickedAndNotCheckedWhenUnticked() {
        attach(BudgetTypeSelectorAdapter(object : BudgetTypeSelectorAdapter.Controller {

            override fun onBudgetTypeSelected(budgetType: Contract.BudgetType) {
            }

            override fun isBudgetTypeSelected(budgetType: Contract.BudgetType): Boolean =
                    budgetType == Contract.BudgetType.EXPENSES
        }))
        assertEquals(SECOND_ROW_TICKED, checkedStates())
    }

    @Test
    fun dataFormatRowReadsCheckedWhenTickedAndNotCheckedWhenUnticked() {
        val dataFormats = arrayOf(DataFormat.CSV, DataFormat.XLS, DataFormat.PDF)
        attach(DataFormatSelectorAdapter(dataFormats, object : DataFormatSelectorAdapter.Controller {

            override fun onDataFormatSelected(dataFormat: DataFormat) {
            }

            override fun isDataFormatSelected(dataFormat: DataFormat): Boolean = dataFormat == DataFormat.XLS
        }))
        assertEquals(SECOND_ROW_TICKED, checkedStates())
    }

    @Test
    fun eventRowReadsCheckedWhenTickedAndNotCheckedWhenUnticked() {
        val adapter = EventSelectorCursorAdapter(object : EventSelectorCursorAdapter.Controller {

            override fun onEventClick(event: Event) {
            }

            override fun isEventSelected(id: Long): Boolean = id == 2L
        })
        adapter.changeCursor(cursor(arrayOf(Contract.Event.ID, Contract.Event.ICON, Contract.Event.NAME,
                Contract.Event.START_DATE, Contract.Event.END_DATE)) {
            arrayOf(it, null, "Event $it", "2026-01-01", "2026-12-31")
        })
        attach(adapter)
        assertEquals(SECOND_ROW_TICKED, checkedStates())
    }

    @Test
    fun parentCategoryRowReadsCheckedWhenTickedAndNotCheckedWhenUnticked() {
        attach(parentCategoryAdapter(setOf(2L)))
        assertEquals(SECOND_ROW_TICKED, checkedStates())
    }

    @Test
    fun parentCategoryRowReadsCheckedOnTheNewRowWhenTheTickMoves() {
        val selected = mutableSetOf(2L)
        val adapter = parentCategoryAdapter(selected)
        attach(adapter)
        selected.clear()
        selected.add(1L)
        adapter.notifyDataSetChanged()
        idle()
        assertEquals(FIRST_ROW_TICKED, checkedStates())
    }

    @Test
    fun personRowReadsCheckedWhenTickedAndNotCheckedWhenUnticked() {
        attach(peopleAdapter())
        assertEquals(SECOND_ROW_TICKED, checkedStates())
    }

    @Test
    fun personRowBoundWithAccessibilityOffReadsCheckedOnceAccessibilityIsOn() {
        accessibility.setEnabled(false)
        val adapter = peopleAdapter()
        attach(adapter)
        accessibility.setEnabled(true)
        adapter.notifyDataSetChanged()
        idle()
        assertEquals(SECOND_ROW_TICKED, checkedStates())
    }

    @Test
    fun placeRowReadsCheckedWhenTickedAndNotCheckedWhenUnticked() {
        val adapter = PlaceSelectorCursorAdapter(object : PlaceSelectorCursorAdapter.Controller {

            override fun onPlaceSelected(place: Place) {
            }

            override fun isPlaceSelected(id: Long): Boolean = id == 2L
        })
        adapter.changeCursor(cursor(arrayOf(Contract.Place.ID, Contract.Place.NAME, Contract.Place.ICON,
                Contract.Place.ADDRESS, Contract.Place.LATITUDE, Contract.Place.LONGITUDE)) {
            arrayOf(it, "Place $it", null, null, null, null)
        })
        attach(adapter)
        assertEquals(SECOND_ROW_TICKED, checkedStates())
    }

    @Test
    fun walletRowReadsCheckedWhenTickedAndNotCheckedWhenUnticked() {
        attach(walletAdapter(setOf(2L)))
        assertEquals(SECOND_ROW_TICKED, checkedStates())
    }

    @Test
    fun walletRowReadsCheckedOnTheNewRowWhenTheTickMoves() {
        val selected = mutableSetOf(2L)
        val adapter = walletAdapter(selected)
        attach(adapter)
        selected.clear()
        selected.add(1L)
        adapter.notifyDataSetChanged()
        idle()
        assertEquals(FIRST_ROW_TICKED, checkedStates())
    }

    private fun parentCategoryAdapter(selected: Set<Long>): ParentCategorySelectorCursorAdapter {
        val adapter = ParentCategorySelectorCursorAdapter(object : ParentCategorySelectorCursorAdapter.Controller {

            override fun onCategorySelected(category: Category) {
            }

            override fun isCategorySelected(id: Long): Boolean = id in selected
        })
        adapter.changeCursor(cursor(arrayOf(Contract.Category.ID, Contract.Category.NAME, Contract.Category.ICON,
                Contract.Category.TYPE)) {
            arrayOf(it, "Category $it", null, Contract.CategoryType.EXPENSE.value)
        })
        return adapter
    }

    private fun peopleAdapter(): PeopleSelectorCursorAdapter {
        val adapter = PeopleSelectorCursorAdapter(object : PeopleSelectorCursorAdapter.Controller {

            override fun onPersonSelected(person: Person) {
            }

            override fun isPersonSelected(id: Long): Boolean = id == 2L
        })
        adapter.changeCursor(cursor(arrayOf(Contract.Person.ID, Contract.Person.NAME, Contract.Person.ICON)) {
            arrayOf(it, "Person $it", null)
        })
        return adapter
    }

    private fun walletAdapter(selected: Set<Long>): WalletSelectorCursorAdapter {
        val adapter = WalletSelectorCursorAdapter(object : WalletSelectorCursorAdapter.Controller {

            override fun onWalletClick(wallet: Wallet) {
            }

            override fun isWalletSelected(id: Long): Boolean = id in selected
        })
        adapter.changeCursor(cursor(arrayOf(Contract.Wallet.ID, Contract.Wallet.NAME, Contract.Wallet.ICON,
                Contract.Wallet.CURRENCY, Contract.Wallet.START_MONEY, Contract.Wallet.TOTAL_MONEY)) {
            arrayOf(it, "Wallet $it", null, "EUR", 0L, 0L)
        })
        return adapter
    }

    private fun attach(adapter: RecyclerView.Adapter<*>) {
        recyclerView.adapter = adapter
        activity.get().setContentView(recyclerView)
        idle()
    }

    private fun checkedStates(): List<Triple<Boolean, Boolean, Boolean>> =
            (0 until recyclerView.adapter!!.itemCount).map {
                val info = recyclerView.layoutManager!!.findViewByPosition(it)!!.createAccessibilityNodeInfo()
                Triple(info.isCheckable, info.isChecked,
                        info.actionList.contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK))
            }
}
