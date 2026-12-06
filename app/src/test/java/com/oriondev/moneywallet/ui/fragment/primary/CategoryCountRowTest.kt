package com.oriondev.moneywallet.ui.fragment.primary

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.MatrixCursor
import android.os.Looper
import android.util.DisplayMetrics
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView

import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.FragmentManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.viewpager.widget.ViewPager

import com.google.android.material.navigation.NavigationView
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.CategoryPickerActivity
import com.oriondev.moneywallet.ui.activity.MainActivity
import com.oriondev.moneywallet.ui.adapter.pager.CategoryViewPagerAdapter
import com.oriondev.moneywallet.ui.adapter.recycler.CategoryCursorAdapter
import com.oriondev.moneywallet.ui.fragment.multipanel.CategoryMultiPanelViewPagerFragment
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

import java.util.Collections

@RunWith(RobolectricTestRunner::class)
class CategoryCountRowTest {

    companion object {

        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
        private const val ARG_SHOW_COUNTS = "CategoryListFragment::Arguments::ShowCounts"
    }

    private lateinit var context: Context
    private var currentWallet = 0L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(context)
        currentWallet = PreferenceManager.getCurrentWallet()
        PreferenceManager.setHiddenDrawerEntries(Collections.emptySet<String>())
        PreferenceManager.setCollapsedCategories(Collections.emptySet<String>())
        val resolver = context.contentResolver
        val cash = ContentUris.parseId(resolver.insert(DataContentProvider.CONTENT_WALLETS, ContentValues().apply {
            put(Contract.Wallet.NAME, "Cash")
            put(Contract.Wallet.ICON, ICON)
            put(Contract.Wallet.CURRENCY, "EUR")
            put(Contract.Wallet.START_MONEY, 0L)
            put(Contract.Wallet.COUNT_IN_TOTAL, true)
            put(Contract.Wallet.ARCHIVED, false)
        })!!)
        PreferenceManager.setCurrentWallet(context, cash)
        val home = insertCategory("Home", null, Contract.CategoryType.EXPENSE)
        for (category in listOf(home, insertCategory("Rent", home, Contract.CategoryType.EXPENSE),
                insertCategory("Repairs", home, Contract.CategoryType.EXPENSE),
                insertCategory("Bread", null, Contract.CategoryType.EXPENSE))) {
            insertTransaction(cash, category)
        }
        insertCategory("Gifts", null, Contract.CategoryType.EXPENSE)
        insertCategory("Salary", null, Contract.CategoryType.INCOME)
    }

    @After
    fun tearDown() {
        PreferenceManager.setCurrentWallet(context, currentWallet)
    }

    @Test
    fun theExpenseTabOfTheCategoriesScreenSaysHowManyTransactionsUseEachCategory() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val rows = rowsOf(activity, page(openCategories(activity).childFragmentManager, 1))
                assertEquals(rows.toString(), "0 transactions", rows["Gifts"])
                assertEquals("1 transaction", rows["Bread"])
                assertEquals("3 transactions", rows["Home"])
                assertEquals("1 transaction", rows["Rent"])
            }
        }
    }

    @Test
    fun theCountsAreStillShownAfterTheScreenIsRecreated() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity -> openCategories(activity) }
            scenario.recreate()
            scenario.onActivity { activity ->
                activity.supportFragmentManager.executePendingTransactions()
                val screen = activity.supportFragmentManager.findFragmentById(R.id.fragment_container)
                        as CategoryMultiPanelViewPagerFragment
                val rows = rowsOf(activity, page(screen.childFragmentManager, 1))
                assertEquals(rows.toString(), "0 transactions", rows["Gifts"])
                assertEquals("1 transaction", rows["Bread"])
                assertEquals("3 transactions", rows["Home"])
            }
        }
    }

    @Test
    fun thePickerShowsNoCountOnAnyRow() {
        val intent = Intent(context, CategoryPickerActivity::class.java)
                .putExtra(CategoryPickerActivity.SHOW_SUB_CATEGORIES, true)
                .putExtra(CategoryPickerActivity.SHOW_SYSTEM_CATEGORIES, false)
        ActivityScenario.launch<CategoryPickerActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                for (position in 0..1) {
                    val rows = rowsOf(activity, page(activity.supportFragmentManager, position))
                    assertFalse(rows.isEmpty())
                    for ((name, count) in rows) {
                        assertEquals(name, null, count)
                    }
                }
            }
        }
    }

    @Test
    fun onlyTheIncomeAndExpensePagesOfTheCategoriesScreenAskForCounts() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val pager = openCategories(activity).requireView().findViewById<ViewPager>(R.id.view_pager)
                assertEquals(listOf(true, true, false), showCounts(pager.adapter as CategoryViewPagerAdapter))
            }
        }
        val intent = Intent(context, CategoryPickerActivity::class.java)
                .putExtra(CategoryPickerActivity.SHOW_SUB_CATEGORIES, true)
                .putExtra(CategoryPickerActivity.SHOW_SYSTEM_CATEGORIES, true)
        ActivityScenario.launch<CategoryPickerActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                val pager = activity.findViewById<ViewPager>(R.id.view_pager)
                assertEquals(listOf(false, false, false), showCounts(pager.adapter as CategoryViewPagerAdapter))
            }
        }
    }

    @Test
    fun theNameAndTheCountStartAtTheStartOfTheReadingDirection() {
        val parent = parent()
        for (layout in listOf(R.layout.adapter_category_item, R.layout.adapter_sub_category_item)) {
            val row = LayoutInflater.from(parent.context).inflate(layout, parent, false)
            measure(row)
            assertEquals(View.TEXT_ALIGNMENT_VIEW_START, row.findViewById<View>(R.id.name_text_view).textAlignment)
            assertEquals(View.TEXT_ALIGNMENT_VIEW_START, row.findViewById<View>(R.id.count_text_view).textAlignment)
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w360dp-xhdpi")
    fun aRowWithoutACountIsOneLineHighWithTheNameCentered() {
        val cursor = MatrixCursor(arrayOf(Contract.Category.ID, Contract.Category.ICON, Contract.Category.NAME,
                Contract.Category.PARENT))
        cursor.addRow(arrayOf<Any?>(1L, ICON, "Groceries", null))
        cursor.addRow(arrayOf<Any?>(2L, ICON, "Snacks", 1L))
        for (row in rows(cursor)) {
            val name = row.findViewById<View>(R.id.name_text_view)
            val offCenter = (name.top + name.bottom) / 2f - row.measuredHeight / 2f
            assertTrue("the name is " + offCenter + "px off the row's center", Math.abs(offCenter) <= 1f)
            val oneLine = row.resources.getDimensionPixelSize(R.dimen.material_component_lists_one_line_with_avatar_height)
            assertEquals(oneLine, row.measuredHeight)
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w360dp-xhdpi", fontScale = 2.0f)
    fun aRowWithACountAtTheLargestFontGrowsAndKeepsItsMarginsAndTreeLine() {
        val cursor = MatrixCursor(arrayOf(Contract.Category.ID, Contract.Category.ICON, Contract.Category.NAME,
                Contract.Category.PARENT, Contract.Category.TRANSACTION_COUNT))
        cursor.addRow(arrayOf<Any?>(1L, ICON, "Groceries", null, 3))
        cursor.addRow(arrayOf<Any?>(2L, ICON, "Snacks", 1L, 1))
        val rows = rows(cursor)
        for (row in rows) {
            val oneLine = row.resources.getDimensionPixelSize(R.dimen.material_component_lists_one_line_with_avatar_height)
            assertTrue("the row is " + row.measuredHeight + "px, not taller than one line, so this cannot see the defect",
                    row.measuredHeight > oneLine)
            val count = row.findViewById<View>(R.id.count_text_view)
            assertEquals(View.VISIBLE, count.visibility)
            val margin = 8 * row.resources.displayMetrics.density
            val below = row.measuredHeight - count.bottom - margin
            assertTrue("the row ends " + below + "px off 8dp below the count", Math.abs(below) <= 1f)
        }
        val indicator = rows[1].findViewById<View>(R.id.category_child_indicator)
        assertEquals(rows[1].measuredHeight, indicator.height)
    }

    private fun insertCategory(name: String, parent: Long?, type: Contract.CategoryType): Long =
            ContentUris.parseId(context.contentResolver.insert(DataContentProvider.CONTENT_CATEGORIES, ContentValues().apply {
                put(Contract.Category.NAME, name)
                put(Contract.Category.ICON, ICON)
                put(Contract.Category.TYPE, type.value)
                put(Contract.Category.SHOW_REPORT, true)
                put(Contract.Category.PARENT, parent)
            })!!)

    private fun insertTransaction(wallet: Long, category: Long) {
        context.contentResolver.insert(DataContentProvider.CONTENT_TRANSACTIONS, ContentValues().apply {
            put(Contract.Transaction.MONEY, 100L)
            put(Contract.Transaction.DATE, "2026-01-15 12:00:00")
            put(Contract.Transaction.DESCRIPTION, "Receipt")
            put(Contract.Transaction.CATEGORY_ID, category)
            put(Contract.Transaction.DIRECTION, Contract.Direction.EXPENSE)
            put(Contract.Transaction.TYPE, Contract.TransactionType.STANDARD)
            put(Contract.Transaction.WALLET_ID, wallet)
            put(Contract.Transaction.CONFIRMED, true)
            put(Contract.Transaction.COUNT_IN_TOTAL, true)
        })
    }

    private fun openCategories(activity: MainActivity): CategoryMultiPanelViewPagerFragment {
        val menu = activity.findViewById<NavigationView>(R.id.navigation_view).menu
        for (i in 0 until menu.size()) {
            val item: MenuItem = menu.getItem(i)
            if (activity.getString(R.string.menu_category) == item.title.toString()) {
                activity.onNavigationItemSelected(item)
            }
        }
        activity.supportFragmentManager.executePendingTransactions()
        idle()
        return activity.supportFragmentManager.findFragmentById(R.id.fragment_container) as CategoryMultiPanelViewPagerFragment
    }

    private fun page(fragmentManager: FragmentManager, position: Int): CategoryListFragment =
            fragmentManager.findFragmentByTag("android:switcher:" + R.id.view_pager + ":" + position) as CategoryListFragment

    private fun rowsOf(activity: AppCompatActivity, page: CategoryListFragment): Map<String, String?> {
        val list = (page.requireView() as AdvancedRecyclerView).getRecyclerView()!!
        for (i in 0 until 200) {
            if (list.adapter != null && list.adapter!!.itemCount > 0) {
                break
            }
            idle()
        }
        idle()
        val decor = activity.window.decorView
        val metrics: DisplayMetrics = decor.resources.displayMetrics
        decor.measure(View.MeasureSpec.makeMeasureSpec(metrics.widthPixels, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(metrics.heightPixels, View.MeasureSpec.EXACTLY))
        decor.layout(0, 0, decor.measuredWidth, decor.measuredHeight)
        val rows = mutableMapOf<String, String?>()
        for (i in 0 until list.childCount) {
            val row = list.getChildAt(i)
            val count = row.findViewById<TextView>(R.id.count_text_view)
            rows[row.findViewById<TextView>(R.id.name_text_view).text.toString()] =
                    if (count.visibility == View.VISIBLE) count.text.toString() else null
        }
        return rows
    }

    private fun showCounts(adapter: CategoryViewPagerAdapter): List<Boolean> =
            (0 until adapter.count).map { adapter.getItem(it).requireArguments().getBoolean(ARG_SHOW_COUNTS) }

    private fun parent(): FrameLayout =
            FrameLayout(ContextThemeWrapper(ApplicationProvider.getApplicationContext(), R.style.MoneyWalletAppTheme))

    private fun rows(cursor: MatrixCursor): List<View> {
        val adapter = CategoryCursorAdapter(null)
        adapter.swapCursor(cursor)
        val parent = parent()
        return (0 until adapter.itemCount).map { position ->
            val holder = adapter.createViewHolder(parent, adapter.getItemViewType(position))
            adapter.onBindViewHolder(holder, position)
            measure(holder.itemView)
        }
    }

    private fun measure(row: View): View {
        row.measure(View.MeasureSpec.makeMeasureSpec(row.resources.displayMetrics.widthPixels, View.MeasureSpec.EXACTLY),
                RecyclerView.LayoutManager.getChildMeasureSpec(0, View.MeasureSpec.UNSPECIFIED, 0,
                        row.layoutParams.height, true))
        row.layout(0, 0, row.measuredWidth, row.measuredHeight)
        return row
    }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(25)
    }
}
