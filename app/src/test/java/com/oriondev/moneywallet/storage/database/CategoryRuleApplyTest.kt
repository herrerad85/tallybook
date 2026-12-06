package com.oriondev.moneywallet.storage.database

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.preference.PreferenceManager

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CategoryRuleApplyTest {

    companion object {

        private const val DELETED_AT = 1765000000000L

        private const val RECORD_LAST_EDIT = "last_edit"
    }

    private lateinit var context: Context
    private lateinit var ledger: DeletedLedger
    private var changed = 0L
    private var cash = 0L
    private var groceries = 0L
    private var gifts = 0L
    private var coffeeX = 0L
    private var coffY = 0L
    private var bonusZ = 0L
    private var shopW = 0L
    private var ruleA = 0L
    private var ruleB = 0L
    private var ruleC = 0L
    private var ruleD = 0L
    private var coffeeShop = 0L
    private var coffeeUpper = 0L
    private var coffeeBeans = 0L
    private var icedCoffee = 0L
    private var coffret = 0L
    private var bigShop = 0L
    private var alreadyInW = 0L
    private var incomeSide = 0L
    private var liveSplit = 0L
    private var deletedSplitOnly = 0L
    private var deletedRow = 0L
    private var transferRow = 0L
    private var debtRow = 0L
    private var noDescription = 0L
    private var yearBonus = 0L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(context)
        changed = PreferenceManager.getLastTimeDataIsChanged()
        TestDatabases.useFreshDatabase(context)
        ledger = DeletedLedger(context)
        cash = ledger.insertWallet("Cash", "EUR")
        groceries = ledger.insertCategory("Groceries", Contract.CategoryType.EXPENSE)
        gifts = ledger.insertCategory("Gifts", Contract.CategoryType.INCOME)
        coffeeX = ledger.insertCategory("Coffee", Contract.CategoryType.EXPENSE)
        coffY = ledger.insertCategory("Coff", Contract.CategoryType.EXPENSE)
        bonusZ = ledger.insertCategory("Bonus", Contract.CategoryType.INCOME)
        shopW = ledger.insertCategory("Shop", Contract.CategoryType.EXPENSE)
        ruleB = insertRule("coff", coffY, 1)
        ruleA = insertRule("coffee", coffeeX, 0)
        ruleC = insertRule("bonus", bonusZ, 2)
        ruleD = insertRule("shop", shopW, 3)
        coffeeShop = insertTransaction("Coffee shop", groceries)
        coffeeUpper = insertTransaction("COFFEE", groceries)
        coffeeBeans = insertTransaction("Coffee beans", groceries)
        icedCoffee = insertTransaction("iced coffee", groceries)
        coffret = insertTransaction("Coffret", groceries)
        bigShop = insertTransaction("Big Shop", groceries)
        alreadyInW = insertTransaction("Big shop", shopW)
        incomeSide = insertTransaction("Big shop", gifts, Contract.Direction.INCOME)
        liveSplit = insertSplitTransaction("Big shop")
        deletedSplitOnly = insertSplitTransaction("Big shop")
        ledger.database().execSQL("UPDATE transaction_splits SET deleted = 1 WHERE _transaction = ?", arrayOf<Any>(deletedSplitOnly))
        deletedRow = insertTransaction("Big shop", groceries)
        ledger.flagTransactionDeleted(deletedRow, DELETED_AT)
        transferRow = insertTransaction("Big shop", groceries)
        ledger.database().execSQL("UPDATE transactions SET transaction_type = ? WHERE transaction_id = ?",
                arrayOf<Any>(Contract.TransactionType.TRANSFER, transferRow))
        debtRow = insertTransaction("Big shop", groceries)
        ledger.database().execSQL("UPDATE transactions SET transaction_type = ? WHERE transaction_id = ?",
                arrayOf<Any>(Contract.TransactionType.DEBT, debtRow))
        noDescription = insertTransaction(null, groceries)
        yearBonus = insertTransaction("Year bonus", gifts, Contract.Direction.INCOME)
    }

    @After
    fun tearDown() {
        PreferenceManager.setLastTimeDataIsChanged(changed)
    }

    @Test
    fun theCountForARuleNamesOnlyThePlainRowsItWouldRecategorize() {
        assertTrue("the fixture has no live split part", ledger.count("transaction_splits", "_transaction = $liveSplit AND deleted = 0") > 0L)
        assertEquals(0L, ledger.count("transaction_splits", "_transaction = $deletedSplitOnly AND deleted = 0"))
        assertTrue("the fixture has no deleted split part", ledger.count("transaction_splits", "_transaction = $deletedSplitOnly") > 0L)

        assertEquals(2L, database().countCategoryRuleTransactions(ruleD))
        assertEquals(2L, count(ruleD))
        assertEquals(setOf(bigShop, deletedSplitOnly), membersOf(ruleD))
        val excluded = mapOf(
                alreadyInW to "already in the rule's category",
                incomeSide to "on the income side while the rule's category is an expense",
                liveSplit to "has a live split part",
                deletedRow to "is deleted",
                transferRow to "is a transfer",
                debtRow to "is a debt",
                coffeeShop to "is claimed by the higher rule A",
                noDescription to "has no description")
        for ((transaction, why) in excluded) {
            assertFalse("the row that $why was counted", transaction in membersOf(ruleD))
        }
    }

    @Test
    fun aHigherRuleThatMatchesClaimsTheRowEvenWhenItsCategoryIsDeleted() {
        assertEquals(setOf(coffret), membersOf(ruleB))
        assertEquals(1L, count(ruleB))

        ledger.database().execSQL("UPDATE category_rules SET deleted = 1 WHERE rule_id = ?", arrayOf<Any>(ruleA))
        assertEquals(setOf(coffret, coffeeShop, coffeeUpper, coffeeBeans, icedCoffee), membersOf(ruleB))
        assertEquals(5L, count(ruleB))

        ledger.database().execSQL("UPDATE category_rules SET deleted = 0 WHERE rule_id = ?", arrayOf<Any>(ruleA))
        ledger.database().execSQL("UPDATE categories SET deleted = 1 WHERE category_id = ?", arrayOf<Any>(coffeeX))
        assertEquals(coffeeX, match("Coffee shop"))
        assertEquals(setOf(coffret), membersOf(ruleB))
        assertEquals(1L, count(ruleB))
        assertEquals(0L, count(ruleA))
    }

    @Test
    fun aRowIsInTheSetOfARuleExactlyWhenTheLookupAnswersWithThatRuleAndTheRowQualifies() {
        val rules = mapOf(ruleA to coffeeX, ruleB to coffY, ruleC to bonusZ, ruleD to shopW)
        assertEquals("the rules do not have distinct categories", rules.size, rules.values.toSet().size)
        val transactions = ledger.rows("transactions", "1")
        assertEquals(15, transactions.size)
        for ((rule, category) in rules) {
            val members = membersOf(rule)
            for (row in transactions) {
                val id = row["transaction_id"] as Long
                val description = row["transaction_description"] as String?
                val direction = if (category == bonusZ) Contract.Direction.INCOME else Contract.Direction.EXPENSE
                val expected = description != null && match(description) == category &&
                        row["transaction_type"] == Contract.TransactionType.STANDARD.toLong() &&
                        row["deleted"] == 0L &&
                        row["transaction_category"] != category &&
                        row["transaction_direction"] == direction.toLong() &&
                        ledger.count("transaction_splits", "_transaction = $id AND deleted = 0") == 0L
                assertEquals("rule $rule and <$description> ($id)", expected, id in members)
            }
            assertEquals(members.size.toLong(), count(rule))
        }
        assertEquals(setOf(coffeeShop, coffeeUpper, coffeeBeans, icedCoffee), membersOf(ruleA))
        assertEquals(setOf(yearBonus), membersOf(ruleC))
    }

    @Test
    fun applyChangesTheCategoryAndEditTimeOfExactlyTheCountedRowsAndNothingElse() {
        val counted = count(ruleD)
        val before = dump()
        val startedAt = System.currentTimeMillis()

        val record = apply(ruleD)!!

        assertEquals(counted, record.getLong(DataContentProvider.KEY_TRANSACTIONS))
        val now = record.getLong(RECORD_LAST_EDIT)
        assertTrue("the edit time $now is before the apply", now >= startedAt)
        val after = dump()
        val expected = before.mapValues { (table, rows) ->
            if (table == "transactions") {
                rows.map {
                    if (it["transaction_id"] in setOf(bigShop, deletedSplitOnly)) {
                        it + mapOf("transaction_category" to shopW, "last_edit" to now)
                    } else {
                        it
                    }
                }
            } else {
                rows
            }
        }
        assertEquals(expected, after)
        val changedRows = after.getValue("transactions").filter { it["transaction_category"] == shopW && it["last_edit"] == now }
        assertEquals(counted, changedRows.size.toLong())
        assertEquals(before.getValue("transactions").map { it["transaction_id"] to it["transaction_direction"] },
                after.getValue("transactions").map { it["transaction_id"] to it["transaction_direction"] })
    }

    @Test
    fun restorePutsBackOnlyTheRowsNothingEditedSinceTheApply() {
        val before = ledger.rows("transactions", "1")

        val first = apply(ruleA)!!
        assertEquals(4L, first.getLong(DataContentProvider.KEY_TRANSACTIONS))
        assertEquals(4, database().restoreCategoryRule(first))
        assertEquals(before, ledger.rows("transactions", "1"))

        val second = apply(ruleA)!!
        val now = second.getLong(RECORD_LAST_EDIT)
        waitUntilAfter(now)
        assertEquals(1, ledger.resolver.update(ledger.transactionUri(coffeeShop), ContentValues().apply {
            put(Contract.Transaction.CATEGORY_ID, groceries)
        }, null, null))
        ledger.database().execSQL("UPDATE transactions SET last_edit = last_edit + 1 WHERE transaction_id = ?", arrayOf<Any>(coffeeUpper))
        ledger.database().execSQL("UPDATE transactions SET transaction_category = ? WHERE transaction_id = ?",
                arrayOf<Any>(groceries, coffeeBeans))
        val edited = listOf(coffeeShop, coffeeUpper, coffeeBeans).associateWith { ledger.rows("transactions", "transaction_id = $it").single() }
        assertEquals(now, edited.getValue(coffeeBeans)["last_edit"])

        assertEquals(1, database().restoreCategoryRule(second))

        for ((transaction, row) in edited) {
            assertEquals(row, ledger.rows("transactions", "transaction_id = $transaction").single())
        }
        assertEquals(before.single { it["transaction_id"] == icedCoffee }, ledger.rows("transactions", "transaction_id = $icedCoffee").single())
        assertEquals(before.filter { it["transaction_id"] !in edited.keys },
                ledger.rows("transactions", "transaction_id NOT IN (${edited.keys.joinToString()})"))
    }

    @Test
    fun aRuleWithAnEmptySetAppliesNothingAndApplyAndRestoreTellTheTransactionList() {
        val before = dump()
        ledger.database().execSQL("UPDATE category_rules SET deleted = 1 WHERE rule_id = ?", arrayOf<Any>(ruleD))
        val deletedRule = dump()
        assertNull(apply(ruleD))
        assertEquals(deletedRule, dump())
        ledger.database().execSQL("UPDATE category_rules SET deleted = 0 WHERE rule_id = ?", arrayOf<Any>(ruleD))
        assertEquals(before, dump())

        val transfer = ledger.systemCategory("system::transfer")
        val systemRule = insertRule("big shop", transfer, -1)
        val system = dump()
        assertEquals(0L, count(systemRule))
        assertNull(apply(systemRule))
        assertEquals(system, dump())
        ledger.database().execSQL("UPDATE category_rules SET deleted = 1 WHERE rule_id = ?", arrayOf<Any>(systemRule))

        val gone = ledger.insertCategory("Gone", Contract.CategoryType.EXPENSE)
        val goneRule = insertRule("big shop", gone, -2)
        ledger.database().execSQL("UPDATE categories SET deleted = 1 WHERE category_id = ?", arrayOf<Any>(gone))
        val deletedCategory = dump()
        assertEquals(0L, count(goneRule))
        assertNull(apply(goneRule))
        assertEquals(deletedCategory, dump())
        ledger.database().execSQL("UPDATE category_rules SET deleted = 1 WHERE rule_id = ?", arrayOf<Any>(goneRule))

        var record: Bundle? = null
        assertTrue("the apply did not tell the transaction list",
                announcedBy(DataContentProvider.CONTENT_TRANSACTIONS) { record = apply(ruleD) }.isNotEmpty())
        assertNotNull(record)
        var restored: Bundle? = null
        assertTrue("the restore did not tell the transaction list",
                announcedBy(DataContentProvider.CONTENT_TRANSACTIONS) { restored = undo(record!!) }.isNotEmpty())
        assertEquals(true, restored!!.getBoolean(DataContentProvider.KEY_RESTORED))
        assertTrue("an empty apply told the transaction list",
                announcedBy(DataContentProvider.CONTENT_TRANSACTIONS) { assertNull(apply(goneRule)) }.isEmpty())
    }

    @Test
    fun aRecordWithoutItsRowsRestoresNothing() {
        assertEquals(0, database().restoreCategoryRule(Bundle()))
        assertEquals(false, undo(Bundle().apply { putLong(RECORD_LAST_EDIT, 1L) })!!.getBoolean(DataContentProvider.KEY_RESTORED))
    }

    private fun database(): SQLDatabase = SQLDatabase.getShared(context)

    private fun insertRule(pattern: String, category: Long, index: Int): Long =
            ContentUris.parseId(ledger.resolver.insert(DataContentProvider.CONTENT_CATEGORY_RULES, ContentValues().apply {
                put(Contract.CategoryRule.PATTERN, pattern)
                put(Contract.CategoryRule.CATEGORY_ID, category)
                put(Contract.CategoryRule.INDEX, index)
            })!!)

    private fun insertTransaction(description: String?, category: Long, direction: Int = Contract.Direction.EXPENSE): Long =
            ledger.insertTransaction(ledger.transaction(cash, category, 900L).apply {
                put(Contract.Transaction.DESCRIPTION, description)
                put(Contract.Transaction.DIRECTION, direction)
            })

    private fun insertSplitTransaction(description: String): Long =
            ledger.insertTransaction(ledger.transaction(cash, groceries, 1000L).apply {
                put(Contract.Transaction.DESCRIPTION, description)
                put(Contract.Transaction.PEOPLE_IDS, ledger.ids(emptyList()))
                put(Contract.Transaction.ATTACHMENT_IDS, ledger.ids(emptyList()))
                put(Contract.Transaction.SPLIT_PARTS, SplitPartsCodec.encode(listOf(SplitPartsCodec.Part(groceries, 300L, "part 0"))))
            })

    private fun count(rule: Long): Long =
            ledger.resolver.call(DataContentProvider.CONTENT_ALL, DataContentProvider.CALL_COUNT_CATEGORY_RULE, null, Bundle().apply {
                putLong(DataContentProvider.KEY_RULE_ID, rule)
            })!!.getLong(DataContentProvider.KEY_TRANSACTIONS)

    private fun apply(rule: Long): Bundle? =
            ledger.resolver.call(DataContentProvider.CONTENT_ALL, DataContentProvider.CALL_APPLY_CATEGORY_RULE, null, Bundle().apply {
                putLong(DataContentProvider.KEY_RULE_ID, rule)
            })

    private fun undo(record: Bundle): Bundle? =
            ledger.resolver.call(DataContentProvider.CONTENT_ALL, DataContentProvider.CALL_RESTORE_CATEGORY_RULE, null, record)

    private fun membersOf(rule: Long): Set<Long> {
        val uuids = ledger.rows("transactions", "1").associate { it["uuid"] to it["transaction_id"] as Long }
        val db = ledger.database()
        db.beginTransaction()
        try {
            val record = database().applyCategoryRule(rule) ?: return emptySet()
            return record.getParcelableArrayList<ContentValues>("prior_rows")!!.map { uuids.getValue(it.getAsString("uuid")) }.toSet()
        } finally {
            db.endTransaction()
        }
    }

    private fun match(description: String): Long? =
            ledger.resolver.query(DataContentProvider.CONTENT_CATEGORY_RULES.buildUpon().appendPath("match").appendPath(description).build(),
                    arrayOf(Contract.CategoryRule.CATEGORY_ID), null, null, null)!!.use {
                if (it.moveToFirst()) it.getLong(0) else null
            }

    private fun waitUntilAfter(stamp: Long) {
        while (System.currentTimeMillis() <= stamp) {
            Thread.yield()
        }
    }

    private fun dump(): Map<String, List<Map<String, Any?>>> =
            ledger.rows("sqlite_master", "type = 'table'").map { it["name"] as String }.sorted().associateWith { table ->
                ledger.rows(table, "1").sortedBy { (it["uuid"] ?: it.toString()).toString() }
            }

    private fun announcedBy(uri: Uri, action: () -> Unit): List<Uri?> {
        val announced = mutableListOf<Uri?>()
        val observer = object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                announced.add(uri)
            }
        }
        ledger.resolver.registerContentObserver(uri, false, observer)
        try {
            action()
        } finally {
            ledger.resolver.unregisterContentObserver(observer)
        }
        return announced
    }
}
