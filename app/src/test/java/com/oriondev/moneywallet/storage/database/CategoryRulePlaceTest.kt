package com.oriondev.moneywallet.storage.database

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.preference.PreferenceManager

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class CategoryRulePlaceTest {

    private lateinit var ledger: DeletedLedger
    private var changed = 0L
    private var groceries = 0L
    private var household = 0L
    private var home = 0L
    private var coffeeShop = 0L

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(context)
        changed = PreferenceManager.getLastTimeDataIsChanged()
        TestDatabases.useFreshDatabase(context)
        ledger = DeletedLedger(context)
        groceries = ledger.insertCategory("Groceries", Contract.CategoryType.EXPENSE)
        household = ledger.insertCategory("Household", Contract.CategoryType.EXPENSE)
        home = ledger.insertCategory("Home", Contract.CategoryType.EXPENSE)
        coffeeShop = ledger.insertCategory("Coffee shop", Contract.CategoryType.EXPENSE)
    }

    @After
    fun tearDown() {
        PreferenceManager.setLastTimeDataIsChanged(changed)
    }

    @Test
    fun aRuleNoOtherMatchesGoesOnePastTheHighestIndexWithAUuidAndAnEditTime() {
        insertRule("rent", household, 0)
        insertRule("fuel", groceries, 5)
        insertRule("old", groceries, 9, deleted = 1)
        val before = ledger.rows("category_rules", "1")
        val startedAt = System.currentTimeMillis()

        val announced = announcedBy { place("coffee", coffeeShop) }

        val placed = ledger.rows("category_rules", "rule_pattern = 'coffee'").single()
        assertEquals(coffeeShop, placed["rule_category"])
        assertEquals(10L, placed["rule_index"])
        assertEquals(ledger.rows("category_rules", "1").maxOf { it["rule_index"] as Long }, placed["rule_index"])
        assertNotNull(placed["uuid"])
        assertTrue("no edit time", placed["last_edit"] as Long >= startedAt)
        assertEquals(0L, placed["deleted"])
        assertEquals(before, ledger.rows("category_rules", "rule_pattern != 'coffee'"))
        assertTrue("the rule list was not told", announced.isNotEmpty())
    }

    @Test
    fun aNewRuleLandsJustBeforeTheOlderRuleTheTickedTextMatchedAndWinsForLongerText() {
        insertRule("rent", household, 0)
        insertRule("coffee", groceries, 1)
        insertRule("tea", groceries, 2)

        place("coffee beans", coffeeShop)

        assertEquals(listOf("rent", "coffee beans", "coffee", "tea"), livePatterns())
        assertEquals(listOf(0L, 1L, 2L, 3L), ledger.rows("category_rules", "1")
                .sortedBy { it["rule_index"] as Long }.map { it["rule_index"] })
        assertEquals(coffeeShop, match("Fresh coffee beans, decaf"))
        assertEquals(groceries, match("coffee"))
    }

    @Test
    fun theSamePatternInOtherCaseTakesTheCategoryAndMovesAboveTheWinnerWithoutASecondRow() {
        insertRule("rent", household, 0)
        insertRule("coff", home, 1)
        insertRule("tea", groceries, 2)
        val coffee = insertRule("Coffee", groceries, 3)
        val count = ledger.count("category_rules", "1")

        place("COFFEE", coffeeShop)

        assertEquals(count, ledger.count("category_rules", "1"))
        val row = ledger.rows("category_rules", "rule_id = $coffee").single()
        assertEquals("Coffee", row["rule_pattern"])
        assertEquals(coffeeShop, row["rule_category"])
        assertEquals(listOf("rent", "Coffee", "coff", "tea"), livePatterns())
        assertEquals(coffeeShop, match("coffee"))
    }

    @Test
    fun theSamePatternIsFoundByTheFoldingOfSqlLowerAndNotByJavaInTheUsersLocale() {
        val locale = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag("tr"))
        try {
            val pizza = insertRule("pizza", groceries, 0)

            place("PIZZA", coffeeShop)

            assertEquals(1L, ledger.count("category_rules", "1"))
            assertEquals(coffeeShop, ledger.rows("category_rules", "rule_id = $pizza").single()["rule_category"])
        } finally {
            Locale.setDefault(locale)
        }
    }

    @Test
    fun aPatternOutsideAsciiIsTheSamePatternExactlyWhenTheMatchFoldsIt() {
        insertRule("café", groceries, 0)
        val folded = match("CAFÉ") == groceries

        place("CAFÉ", coffeeShop)

        assertEquals(if (folded) 1L else 2L, ledger.count("category_rules", "1"))
        assertEquals(coffeeShop, match("CAFÉ"))
    }

    @Test
    fun aMovedRuleLandsJustBeforeTheWinnerAndNotAheadOfAnEarlierRuleSharingItsIndex() {
        val coffee = insertRule("Coffee", groceries, 9)
        insertRule("rent", household, 3)
        insertRule("coff", home, 3)

        place("COFFEE", coffeeShop)

        assertEquals(coffeeShop, ledger.rows("category_rules", "rule_id = $coffee").single()["rule_category"])
        assertEquals(listOf("rent", "Coffee", "coff"), livePatterns())
        assertEquals(coffeeShop, match("coffee"))
    }

    @Test
    fun rulesThatAlreadyGiveTheCategoryForTheTickedTextWriteNothing() {
        insertRule("rent", household, 4)
        insertRule("coffee", coffeeShop, 4)
        insertRule("tea", groceries, 0)
        insertRule("old", groceries, 2, deleted = 1)
        val before = ledger.rows("category_rules", "1")

        val announced = announcedBy {
            place("coffee beans", coffeeShop)
            place("COFFEE", coffeeShop)
        }

        assertEquals(before, ledger.rows("category_rules", "1"))
        assertEquals(emptyList<Uri?>(), announced)
    }

    @Test
    fun rulesAMoveShiftedKeepTheMoveStampAndAnUndoPutsThemBack() {
        insertRule("coffee", groceries, 0)
        val rent = insertRule("rent", household, 1)
        val water = insertRule("water", household, 2)
        val record = move(household, home)!!
        val stamp = stampOf(rent)
        assertEquals(stamp, stampOf(water))
        waitUntilAfter(stamp)

        place("coffee beans", home)

        assertEquals(listOf("coffee beans", "coffee", "rent", "water"), livePatterns())
        assertEquals(2L, ledger.rows("category_rules", "rule_id = $rent").single()["rule_index"])
        assertEquals(3L, ledger.rows("category_rules", "rule_id = $water").single()["rule_index"])
        assertEquals(stamp, stampOf(rent))
        assertEquals(stamp, stampOf(water))

        assertEquals(true, undo(record)?.getBoolean(DataContentProvider.KEY_RESTORED))

        assertEquals(household, ledger.rows("category_rules", "rule_id = $rent").single()["rule_category"])
        assertEquals(household, ledger.rows("category_rules", "rule_id = $water").single()["rule_category"])
        assertEquals(home, ledger.rows("category_rules", "rule_pattern = 'coffee beans'").single()["rule_category"])
    }

    @Test
    fun aMovedRulePlacedOnItsOwnPatternWhileAnotherWinsStaysOnTheTargetAfterAnUndo() {
        insertRule("coff", groceries, 0)
        val coffee = insertRule("coffee", household, 1)
        val record = move(household, home)!!
        waitUntilAfter(stampOf(coffee))

        place("coffee", home)

        assertEquals(listOf("coffee", "coff"), livePatterns())
        assertEquals(true, undo(record)?.getBoolean(DataContentProvider.KEY_RESTORED))
        assertEquals(home, ledger.rows("category_rules", "rule_id = $coffee").single()["rule_category"])
        assertEquals(home, match("coffee"))
    }

    @Test
    fun aCallWithoutExtrasWritesNothing() {
        insertRule("coffee", groceries, 0)
        val before = ledger.rows("category_rules", "1")

        assertNull(ledger.resolver.call(DataContentProvider.CONTENT_ALL, DataContentProvider.CALL_PLACE_CATEGORY_RULE, null, null))

        assertEquals(before, ledger.rows("category_rules", "1"))
    }

    private fun place(pattern: String, category: Long) {
        ledger.resolver.call(DataContentProvider.CONTENT_ALL, DataContentProvider.CALL_PLACE_CATEGORY_RULE, null, Bundle().apply {
            putString(DataContentProvider.KEY_PATTERN, pattern)
            putLong(DataContentProvider.KEY_CATEGORY_ID, category)
        })
    }

    private fun move(category: Long, target: Long): Bundle? =
            ledger.resolver.call(DataContentProvider.CONTENT_ALL, DataContentProvider.CALL_MOVE_CATEGORY, null, Bundle().apply {
                putLong(DataContentProvider.KEY_CATEGORY_ID, category)
                putLong(DataContentProvider.KEY_TARGET_ID, target)
            })

    private fun undo(record: Bundle): Bundle? =
            ledger.resolver.call(DataContentProvider.CONTENT_ALL, DataContentProvider.CALL_RESTORE_CATEGORY, null, record)

    private fun insertRule(pattern: String, category: Long, index: Int, deleted: Int = 0): Long {
        ledger.database().execSQL("INSERT INTO category_rules (rule_pattern, rule_category, rule_index, uuid, last_edit, " +
                "deleted) VALUES (?, ?, ?, ?, 1, ?)", arrayOf<Any>(pattern, category, index, "rule_" + pattern + "_" + index, deleted))
        return ledger.rows("category_rules", "uuid = 'rule_" + pattern + "_" + index + "'").single()["rule_id"] as Long
    }

    private fun livePatterns(): List<Any?> =
            ledger.database().rawQuery("SELECT rule_pattern FROM category_rules WHERE deleted = 0 ORDER BY rule_index, rule_id", null).use {
                val patterns = mutableListOf<Any?>()
                while (it.moveToNext()) {
                    patterns.add(it.getString(0))
                }
                patterns
            }

    private fun match(description: String): Long? =
            ledger.resolver.query(DataContentProvider.CONTENT_CATEGORY_RULES.buildUpon().appendPath("match").appendPath(description).build(),
                    arrayOf(Contract.CategoryRule.CATEGORY_ID), null, null, null)!!.use {
                if (it.moveToFirst()) it.getLong(0) else null
            }

    private fun stampOf(rule: Long): Long = ledger.rows("category_rules", "rule_id = $rule").single()["last_edit"] as Long

    private fun waitUntilAfter(stamp: Long) {
        while (System.currentTimeMillis() <= stamp) {
            Thread.yield()
        }
    }

    private fun announcedBy(action: () -> Unit): List<Uri?> {
        val announced = mutableListOf<Uri?>()
        val observer = object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                announced.add(uri)
            }
        }
        ledger.resolver.registerContentObserver(DataContentProvider.CONTENT_CATEGORY_RULES, true, observer)
        try {
            action()
        } finally {
            ledger.resolver.unregisterContentObserver(observer)
        }
        return announced
    }
}
