package com.oriondev.moneywallet.storage.database

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.os.Bundle

import androidx.appcompat.app.AppCompatActivity
import androidx.loader.content.CursorLoader
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.ui.adapter.pager.CategoryViewPagerAdapter
import com.oriondev.moneywallet.ui.fragment.primary.CategoryListFragment

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController

import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class CategoryTransactionCountTest {

    companion object {

        private const val BASE_SUB_QUERY = "SELECT c.category_id AS category_id, c.category_name AS category_name, " +
                "c.category_icon AS category_icon, c.category_type AS category_type, c.category_parent AS category_parent, " +
                "p.category_name AS category_parent_name, p.category_icon AS category_parent_icon, " +
                "p.category_type AS category_parent_type, p.category_show_report AS category_parent_show_report, " +
                "p.category_tag AS category_parent_tag, c.category_tag AS category_tag, " +
                "c.category_show_report AS category_show_report, c.category_index AS category_index, " +
                "IFNULL(p.category_id, c.category_id) AS category_group_id, " +
                "IFNULL(p.category_name, c.category_name) AS category_group_name, " +
                "IFNULL(p.category_index, c.category_index) AS category_group_index " +
                "FROM categories AS c LEFT JOIN categories AS p ON c.category_parent = p.category_id AND p.deleted = 0 " +
                "WHERE c.deleted = 0"
    }

    private lateinit var context: Context
    private lateinit var ledger: DeletedLedger
    private lateinit var controller: ActivityController<AppCompatActivity>
    private val categories = mutableMapOf<String, Long>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        TestDatabases.useFreshDatabase(context)
        ledger = DeletedLedger(context)
        controller = Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        val cash = ledger.insertWallet("Cash", "EUR")
        val hidden = ContentUris.parseId(ledger.resolver.insert(DataContentProvider.CONTENT_WALLETS, ContentValues().apply {
            put(Contract.Wallet.NAME, "Box")
            put(Contract.Wallet.ICON, DeletedLedger.ICON)
            put(Contract.Wallet.CURRENCY, "EUR")
            put(Contract.Wallet.START_MONEY, 0L)
            put(Contract.Wallet.COUNT_IN_TOTAL, false)
            put(Contract.Wallet.ARCHIVED, false)
        })!!)

        val plain = category("Plain")
        ledger.insertTransaction(ledger.transaction(cash, plain, 100L))
        val salary = category("Salary", type = Contract.CategoryType.INCOME)
        ledger.insertTransaction(ledger.transaction(cash, salary, 100L).apply {
            put(Contract.Transaction.DIRECTION, Contract.Direction.INCOME)
        })

        val trip = category("Trip")
        val train = category("Train", trip)
        val hotel = category("Hotel", trip)
        ledger.insertTransaction(split(ledger.transaction(cash, category("Errands"), 1000L), train to 300L, hotel to 300L))

        val toys = category("Toys")
        val books = category("Books")
        val shopping = ledger.insertTransaction(split(ledger.transaction(cash, category("Shop"), 1000L), toys to 300L))
        ledger.database().execSQL("INSERT INTO transaction_splits (_transaction, split_category, split_money, uuid, " +
                "last_edit, deleted) VALUES (?, ?, 200, 'part_deleted', 1, 1)", arrayOf<Any>(shopping, books))

        val fine = ledger.insertTransaction(ledger.transaction(cash, category("Fines"), 100L))
        ledger.flagTransactionDeleted(fine)

        ledger.insertTransaction(ledger.transaction(hidden, category("Hidden"), 100L).apply {
            put(Contract.Transaction.COUNT_IN_TOTAL, false)
        })
        ledger.insertTransaction(ledger.transaction(cash, category("Future"), 100L).apply {
            put(Contract.Transaction.DATE, LocalDate.now().plusYears(1).toString() + " 12:00:00")
        })

        ledger.insertTransaction(split(ledger.transaction(cash, category("Bills"), 500L),
                category("Water") to 200L, category("Power") to 300L))

        val home = category("Home")
        ledger.insertTransaction(ledger.transaction(cash, home, 100L))
        ledger.insertTransaction(ledger.transaction(cash, category("Rent", home), 100L))
        ledger.insertTransaction(ledger.transaction(cash, category("Repairs", home), 100L))

        val car = category("Car")
        ledger.insertTransaction(split(ledger.transaction(cash, car, 1000L), category("Fuel", car) to 300L))
        val pets = category("Pets")
        ledger.insertTransaction(split(ledger.transaction(cash, category("Food", pets), 1000L), category("Vet", pets) to 300L))

        val clothes = category("Clothes")
        ledger.insertTransaction(split(ledger.transaction(cash, clothes, 1000L), clothes to 300L))
        val sport = category("Sport")
        ledger.insertTransaction(split(ledger.transaction(cash, category("Leisure"), 1000L), sport to 300L, sport to 200L))

        category("Unused")
    }

    @After
    fun tearDown() {
        controller.pause().stop().destroy()
    }

    @Test
    fun aCategoryWithOnePlainTransactionReadsOne() {
        val counts = counts()
        assertEquals(1L, counts["Plain"])
        assertEquals(1L, counts["Salary"])
    }

    @Test
    fun twoPartsUnderOneParentCountOnceOnEachChildAndOnceOnTheParent() {
        val counts = counts()
        assertEquals(1L, counts["Train"])
        assertEquals(1L, counts["Hotel"])
        assertEquals(1L, counts["Trip"])
    }

    @Test
    fun aPartFlaggedDeletedIsNotCounted() {
        val counts = counts()
        assertEquals(0L, counts["Books"])
        assertEquals(1L, counts["Toys"])
        assertEquals(1L, counts["Shop"])
    }

    @Test
    fun aDeletedTransactionIsNotCounted() {
        assertEquals(0L, counts()["Fines"])
    }

    @Test
    fun aTransactionOutsideTheTotalAndOneDatedNextYearAreBothCounted() {
        val counts = counts()
        assertEquals(1L, counts["Hidden"])
        assertEquals(1L, counts["Future"])
    }

    @Test
    fun aFullySplitTransactionStillCountsOnItsMainCategory() {
        val counts = counts()
        assertEquals(1L, counts["Bills"])
        assertEquals(1L, counts["Water"])
        assertEquals(1L, counts["Power"])
    }

    @Test
    fun aParentCountsItsOwnTransactionsAndEachOfItsChildren() {
        val counts = counts()
        assertEquals(3L, counts["Home"])
        assertEquals(1L, counts["Rent"])
        assertEquals(1L, counts["Repairs"])
    }

    @Test
    fun aTransactionThatReachesAParentTwiceCountsOnceThere() {
        val counts = counts()
        assertEquals(1L, counts["Car"])
        assertEquals(1L, counts["Fuel"])
        assertEquals(1L, counts["Pets"])
        assertEquals(1L, counts["Food"])
        assertEquals(1L, counts["Vet"])
    }

    @Test
    fun aTransactionThatUsesOneCategoryTwiceCountsOnceThere() {
        val counts = counts()
        assertEquals(1L, counts["Clothes"])
        assertEquals(1L, counts["Sport"])
        assertEquals(1L, counts["Leisure"])
    }

    @Test
    fun anUnusedCategoryReadsZero() {
        assertEquals(0L, counts()["Unused"])
    }

    @Test
    fun everyCategoryWithoutChildrenReadsWhatTheMoveDialogSays() {
        val counts = counts()
        val parents = setOf("Trip", "Home", "Car", "Pets")
        val compared = categories.keys.filter { it !in parents }
        assertEquals(23, compared.size)
        for (name in compared) {
            val uses = ledger.resolver.call(DataContentProvider.CONTENT_ALL, DataContentProvider.CALL_CATEGORY_IN_USE, null,
                    Bundle().apply { putLong(DataContentProvider.KEY_CATEGORY_ID, categories.getValue(name)) })!!
            assertEquals(name, uses.getLong(DataContentProvider.KEY_TRANSACTIONS), counts[name])
        }
    }

    @Test
    fun theSystemTabAsksForNoCountAndGetsNoCountColumn() {
        val adapter = CategoryViewPagerAdapter(controller.get().supportFragmentManager, controller.get(), true, true, null, true)
        val fragment = adapter.getItem(2) as CategoryListFragment
        val loader = attach(fragment)
        assertFalse(loader.projection!!.contains(Contract.Category.TRANSACTION_COUNT))
        loader.loadInBackground()!!.use {
            assertTrue(it.count > 0)
            assertEquals(-1, it.getColumnIndex("category_transaction_count"))
        }
    }

    @Test
    fun theSubQueryIsTheOneGetCategoriesHadWhenNoCountIsAskedFor() {
        val database = SQLDatabase.getShared(context)
        val listProjection = attach(CategoryListFragment.newInstance(Contract.CategoryType.EXPENSE, true)).projection
        val itemProjection = arrayOf(
                Contract.Category.NAME,
                Contract.Category.ICON,
                Contract.Category.PARENT,
                Contract.Category.PARENT_NAME,
                Contract.Category.TYPE,
                Contract.Category.SHOW_REPORT,
                Contract.Category.PARENT_SHOW_REPORT)
        assertEquals(4, listProjection!!.size)
        assertEquals(BASE_SUB_QUERY, database.getCategoriesSubQuery(listProjection))
        assertEquals(BASE_SUB_QUERY, database.getCategoriesSubQuery(arrayOf(Contract.Category.ID)))
        assertEquals(BASE_SUB_QUERY, database.getCategoriesSubQuery(itemProjection))
    }

    private fun category(name: String, parent: Long? = null,
                         type: Contract.CategoryType = Contract.CategoryType.EXPENSE): Long {
        val id = ContentUris.parseId(ledger.resolver.insert(DataContentProvider.CONTENT_CATEGORIES, ContentValues().apply {
            put(Contract.Category.NAME, name)
            put(Contract.Category.ICON, DeletedLedger.ICON)
            put(Contract.Category.TYPE, type.value)
            put(Contract.Category.SHOW_REPORT, true)
            put(Contract.Category.PARENT, parent)
        })!!)
        categories[name] = id
        return id
    }

    private fun split(values: ContentValues, vararg parts: Pair<Long, Long>): ContentValues = values.apply {
        put(Contract.Transaction.SPLIT_PARTS, SplitPartsCodec.encode(parts.mapIndexed { index, part ->
            SplitPartsCodec.Part(part.first, part.second, "part $index")
        }))
    }

    private fun attach(fragment: CategoryListFragment): CursorLoader {
        controller.get().supportFragmentManager.beginTransaction()
                .add(android.R.id.content, fragment)
                .commitNow()
        return fragment.onCreateLoader(0, null) as CursorLoader
    }

    private fun counts(): Map<String, Long> {
        val counts = mutableMapOf<String, Long>()
        for (type in listOf(Contract.CategoryType.INCOME, Contract.CategoryType.EXPENSE)) {
            attach(CategoryListFragment.newInstance(type, true, true)).loadInBackground()!!.use { cursor: Cursor ->
                while (cursor.moveToNext()) {
                    counts[cursor.getString(cursor.getColumnIndexOrThrow(Contract.Category.NAME))] =
                            cursor.getLong(cursor.getColumnIndexOrThrow(Contract.Category.TRANSACTION_COUNT))
                }
            }
        }
        return counts
    }
}
