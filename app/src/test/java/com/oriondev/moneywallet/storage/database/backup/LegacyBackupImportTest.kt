package com.oriondev.moneywallet.storage.database.backup

import android.content.Context
import android.database.sqlite.SQLiteDatabase

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.DeletedLedger
import com.oriondev.moneywallet.storage.database.SQLDatabaseImporter
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager

import net.lingala.zip4j.core.ZipFile
import net.lingala.zip4j.model.ZipParameters

import org.apache.commons.io.FileUtils
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.io.File
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
class LegacyBackupImportTest {

    companion object {

        private val TABLES = listOf(
                "wallet_table (wallet_id INTEGER, wallet_name TEXT, wallet_icon TEXT, wallet_currency_iso TEXT, " +
                        "wallet_in_total INTEGER, wallet_initial INTEGER, wallet_UUID TEXT, wallet_deleted INTEGER, " +
                        "wallet_last_edit INTEGER)",
                "category_table (category_id INTEGER, category_name TEXT, category_icon TEXT, category_is_in INTEGER, " +
                        "category_is_hidden INTEGER, category_sub_id INTEGER, category_report INTEGER, category_index INTEGER, " +
                        "category_UUID TEXT, category_deleted INTEGER, category_last_edit INTEGER)",
                "event_table (event_id INTEGER, event_name TEXT, event_icon TEXT, event_note TEXT, event_date_from TEXT, " +
                        "event_date_to TEXT, event_UUID TEXT, event_deleted INTEGER, event_last_edit INTEGER)",
                "debt_table (debt_id INTEGER, debt_type INTEGER, debt_description TEXT, debt_date TEXT, " +
                        "debt_expiration_date TEXT, debt_place TEXT, debt_note TEXT, debt_wallet_id INTEGER, " +
                        "debt_import INTEGER, debt_UUID TEXT, debt_deleted INTEGER, debt_last_edit INTEGER)",
                "budget_table (budget_id INTEGER, budget_type INTEGER, budget_category_or_flow INTEGER, budget_wallets TEXT, " +
                        "budget_date_from TEXT, budget_date_to TEXT, budget_max INTEGER, budget_notify INTEGER, " +
                        "budget_notify_percentage INTEGER, budget_UUID TEXT, budget_deleted INTEGER, budget_last_edit INTEGER)",
                "saving_table (saving_id INTEGER, saving_icon TEXT, saving_description TEXT, saving_initial_cash INTEGER, " +
                        "saving_target_cash INTEGER, saving_wallet INTEGER, saving_end_date TEXT, saving_complete INTEGER, " +
                        "saving_UUID TEXT, saving_deleted INTEGER, saving_last_edit INTEGER)",
                "recurring_table (recurring_id INTEGER, recurring_description TEXT, recurring_place TEXT, " +
                        "recurring_latitude REAL, recurring_longitude REAL, recurring_note TEXT, recurring_wallet_id INTEGER, " +
                        "recurring_category INTEGER, recurring_is_in INTEGER, recurring_import INTEGER, " +
                        "recurring_encoded_info TEXT, recurring_UUID TEXT, recurring_deleted INTEGER, " +
                        "recurring_last_edit INTEGER)",
                "transaction_table (transaction_id INTEGER, transaction_description TEXT, transaction_date TEXT, " +
                        "transaction_place TEXT, transaction_latitude REAL, transaction_longitude REAL, transaction_note TEXT, " +
                        "transaction_wallet_id INTEGER, transaction_category INTEGER, transaction_transfer_id TEXT, " +
                        "transaction_is_in INTEGER, transaction_import INTEGER, transaction_recurrent INTEGER, " +
                        "transaction_debt INTEGER, transaction_tax_on INTEGER, transaction_saving INTEGER, " +
                        "transaction_event INTEGER, transaction_UUID TEXT, transaction_deleted INTEGER, " +
                        "transaction_last_edit INTEGER)")

        private const val CASH = "wallet_table VALUES (1, 'Cash', 'icon', 'EUR', 1, 10050, 'cash', 0, 101)"
        private const val BANK = "wallet_table VALUES (2, 'Bank', 'icon', 'EUR', 0, -2500, 'bank', 0, 102)"
        private const val FOOD = "category_table VALUES (10, 'Food', 'icon', 0, 0, 0, 1, 3, 'food', 0, 110)"
        private const val FAIR = "event_table VALUES (28, 'Fair', 'icon', NULL, '2020-01-01', '2020-01-02', 'fair', 0, 128)"
        private const val SHOW = "event_table VALUES (29, 'Show', 'icon', NULL, '2020-02-01', '2020-02-02', 'show', 0, 129)"
        private const val DAILY = "0;1;0;;2;0;2020-01-01;2020-01-01"

        private const val WALLETS = "SELECT wallet_name, wallet_currency, wallet_start_money, wallet_count_in_total, " +
                "wallet_archived, wallet_note, uuid, last_edit, deleted FROM wallets ORDER BY wallet_id"
        private const val CATEGORIES = "SELECT c.category_name, c.category_type, p.uuid, c.category_show_report, c.uuid, " +
                "c.last_edit, c.deleted FROM categories AS c LEFT JOIN categories AS p ON c.category_parent = p.category_id " +
                "WHERE c.category_type != 2 ORDER BY c.uuid"
        private const val EVENTS = "SELECT event_name, event_note, event_start_date, event_end_date, uuid, last_edit, deleted " +
                "FROM events ORDER BY event_id"
        private const val PLACES = "SELECT place_name, place_latitude, place_longitude, deleted FROM places ORDER BY place_name"
        private const val DEBTS = "SELECT debt_type, debt_description, debt_date, debt_expiration_date, w.uuid, debt_note, " +
                "place_name, debt_money, debt_archived, d.uuid, d.last_edit, d.deleted FROM debts AS d " +
                "JOIN wallets AS w ON debt_wallet = wallet_id LEFT JOIN places ON debt_place = place_id ORDER BY debt_id"
        private const val BUDGETS = "SELECT budget_type, c.uuid, budget_start_date, budget_end_date, budget_money, " +
                "budget_currency, b.uuid, b.last_edit, b.deleted FROM budgets AS b " +
                "LEFT JOIN categories AS c ON budget_category = category_id ORDER BY budget_id"
        private const val BUDGET_WALLETS = "SELECT b.uuid, w.uuid FROM budget_wallets JOIN budgets AS b ON _budget = budget_id " +
                "JOIN wallets AS w ON _wallet = wallet_id ORDER BY budget_id, wallet_id"
        private const val BUDGET_CATEGORIES = "SELECT b.uuid, c.uuid FROM budget_categories " +
                "JOIN budgets AS b ON _budget = budget_id JOIN categories AS c ON _category = category_id"
        private const val SAVINGS = "SELECT saving_description, saving_start_money, saving_end_money, w.uuid, saving_end_date, " +
                "saving_complete, s.uuid, s.last_edit, s.deleted FROM savings AS s JOIN wallets AS w ON saving_wallet = wallet_id"
        private const val RECURRENCES = "SELECT recurrent_transaction_money, recurrent_transaction_description, c.uuid, " +
                "recurrent_transaction_direction, w.uuid, place_name, recurrent_transaction_note, " +
                "recurrent_transaction_confirmed, recurrent_transaction_count_in_total, recurrent_transaction_start_date, " +
                "recurrent_transaction_last_occurrence, recurrent_transaction_next_occurrence, recurrent_transaction_rule, " +
                "r.uuid, r.last_edit, r.deleted FROM recurrent_transactions AS r " +
                "JOIN categories AS c ON recurrent_transaction_category = category_id " +
                "JOIN wallets AS w ON recurrent_transaction_wallet = wallet_id " +
                "LEFT JOIN places ON recurrent_transaction_place = place_id ORDER BY recurrent_transaction_id"
        private const val TRANSACTIONS = "SELECT transaction_money, transaction_date, transaction_description, c.uuid, " +
                "transaction_direction, transaction_type, w.uuid, place_name, transaction_note, s.uuid, d.uuid, e.uuid, r.uuid, " +
                "transaction_confirmed, transaction_count_in_total, t.uuid, t.last_edit, t.deleted FROM transactions AS t " +
                "JOIN categories AS c ON transaction_category = category_id JOIN wallets AS w ON transaction_wallet = wallet_id " +
                "LEFT JOIN places ON transaction_place = place_id LEFT JOIN savings AS s ON transaction_saving = saving_id " +
                "LEFT JOIN debts AS d ON transaction_debt = debt_id LEFT JOIN events AS e ON transaction_event = event_id " +
                "LEFT JOIN recurrent_transactions AS r ON transaction_recurrence = recurrent_transaction_id " +
                "ORDER BY transaction_id"
        private const val TRANSFERS = "SELECT transfer_description, transfer_date, f.uuid, t.uuid, x.uuid, transfer_note, " +
                "place_name, e.uuid, transfer_confirmed, transfer_count_in_total, transfers.deleted FROM transfers " +
                "JOIN transactions AS f ON transfer_transaction_from = f.transaction_id " +
                "JOIN transactions AS t ON transfer_transaction_to = t.transaction_id " +
                "LEFT JOIN transactions AS x ON transfer_transaction_tax = x.transaction_id " +
                "LEFT JOIN places ON transfer_place = place_id LEFT JOIN events AS e ON transfer_event = event_id " +
                "ORDER BY f.uuid"
    }

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var ledger: DeletedLedger

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(context)
        TestDatabases.useFreshDatabase(context)
        ledger = DeletedLedger(context)
    }

    @After
    fun tearDown() {
        DataContentProvider.closeStagingDatabase()
    }

    @Test
    fun everyFilledColumnArrives() {
        restore(CASH, BANK, FOOD,
                "category_table VALUES (11, 'Fruit', 'icon', 0, 0, 10, 0, 4, 'fruit', 0, 111)",
                "category_table VALUES (12, 'Salary', 'icon', 1, 0, 0, 1, 5, 'salary', 0, 112)",
                "category_table VALUES (13, 'system_debt', 'icon', 0, 1, -12, 1, 0, 'old debt', 0, 113)",
                "category_table VALUES (14, 'system_saving_in', 'icon', 0, 1, -17, 1, 0, 'old deposit', 0, 114)",
                "category_table VALUES (15, 'Bonus', 'icon', 1, 0, 12, 1, 6, 'bonus', 0, 115)",
                FAIR, SHOW,
                "event_table VALUES (30, 'Trip', 'icon', 'Packing', '2020-03-01', '2020-03-09', 'trip', 0, 130)",
                "debt_table VALUES (40, 0, 'Car', '2020-02-01', '2021-02-01', 'Dealer', 'Monthly', 1, 500000, 'car', 0, 140)",
                "debt_table VALUES (41, 1, 'Lent', '2020-02-02', '2021-02-02', 'Dealer', 'To Bob', 2, 7000, 'lent', 0, 141)",
                "budget_table VALUES (50, 0, 10, ';1;2', '2020-01-01', '2020-01-31', 30000, 1, 80, 'by category', 0, 150)",
                "budget_table VALUES (51, 1, 1, ';1', '2020-02-01', '2020-02-29', 40000, 1, 80, 'inflow', 0, 151)",
                "budget_table VALUES (52, 1, 0, ';2', '2020-03-01', '2020-03-31', 50000, 1, 80, 'outflow', 0, 152)",
                "saving_table VALUES (60, 'icon', 'Bike', 1000, 60000, 1, '2021-06-01', 1, 'bike', 0, 160)",
                "recurring_table VALUES (70, 'Rent', 'Office', 30.25, -97.75, 'Flat', 1, 12, 1, 75000, '$DAILY', 'rent', 0, 170)",
                "transaction_table VALUES (80, 'Apples', '2020-03-10', 'Market', 29.5, -98.5, 'Weekly', 1, 11, NULL, 0, 1234, " +
                        "70, NULL, NULL, NULL, 30, 'apples', 0, 180)",
                "transaction_table VALUES (81, 'Borrowed', '2020-03-11', 'Market', 29.5, -98.5, 'Bank', 2, 13, NULL, 1, 4321, " +
                        "NULL, 40, NULL, NULL, 30, 'borrowed', 0, 181)",
                "transaction_table VALUES (82, 'Put aside', '2020-03-12', 'Market', 29.5, -98.5, 'Jar', 1, 14, NULL, 0, 2500, " +
                        "NULL, NULL, NULL, 60, 30, 'put aside', 0, 182)")

        assertRows(WALLETS,
                listOf("Cash", "EUR", "10050", "1", "0", null, "cash", "101", "0"),
                listOf("Bank", "EUR", "-2500", "0", "0", null, "bank", "102", "0"))
        assertRows(CATEGORIES,
                listOf("Bonus", "0", "salary", "1", "bonus", "115", "0"),
                listOf("Food", "1", null, "1", "food", "110", "0"),
                listOf("Fruit", "1", "food", "0", "fruit", "111", "0"),
                listOf("Salary", "0", null, "1", "salary", "112", "0"))
        assertRows(EVENTS,
                listOf("Fair", null, "2020-01-01", "2020-01-02", "fair", "128", "0"),
                listOf("Show", null, "2020-02-01", "2020-02-02", "show", "129", "0"),
                listOf("Trip", "Packing", "2020-03-01", "2020-03-09", "trip", "130", "0"))
        assertRows(PLACES,
                listOf("Dealer", null, null, "0"),
                listOf("Market", "29.5", "-98.5", "0"),
                listOf("Office", "30.25", "-97.75", "0"))
        assertRows(DEBTS,
                listOf("0", "Car", "2020-02-01", "2021-02-01", "cash", "Monthly", "Dealer", "500000", "0", "car", "140", "0"),
                listOf("1", "Lent", "2020-02-02", "2021-02-02", "bank", "To Bob", "Dealer", "7000", "0", "lent", "141", "0"))
        assertRows(BUDGETS,
                listOf("2", "food", "2020-01-01", "2020-01-31", "30000", "EUR", "by category", "150", "0"),
                listOf("1", null, "2020-02-01", "2020-02-29", "40000", "EUR", "inflow", "151", "0"),
                listOf("0", null, "2020-03-01", "2020-03-31", "50000", "EUR", "outflow", "152", "0"))
        assertRows(BUDGET_WALLETS, listOf("by category", "cash"), listOf("by category", "bank"), listOf("inflow", "cash"),
                listOf("outflow", "bank"))
        assertRows(BUDGET_CATEGORIES, listOf("by category", "food"))
        assertRows(SAVINGS, listOf("Bike", "1000", "60000", "cash", "2021-06-01", "1", "bike", "160", "0"))
        assertRows(RECURRENCES, listOf("75000", "Rent", "salary", "1", "cash", "Office", "Flat", "1", "1", "2020-01-01",
                "2020-03-10", "2020-03-11", "FREQ=DAILY", "rent", "170", "0"))
        assertRows(TRANSACTIONS,
                listOf("1234", "2020-03-10 00:00:00", "Apples", "fruit", "0", "0", "cash", "Market", "Weekly", null, null,
                        "trip", "rent", "1", "1", "apples", "180", "0"),
                listOf("4321", "2020-03-11 00:00:00", "Borrowed", "system-uuid-system::debt", "1", "2", "bank", "Market", "Bank",
                        null, "car", "trip", null, "1", "1", "borrowed", "181", "0"),
                listOf("2500", "2020-03-12 00:00:00", "Put aside", "system-uuid-system::deposit", "0", "3", "cash", "Market",
                        "Jar", "bike", null, "trip", null, "1", "1", "put aside", "182", "0"))
        assertEquals("C", iconText("SELECT wallet_icon FROM wallets WHERE uuid = 'cash'"))
    }

    @Test
    fun aRowWithItsOptionalColumnsEmptyArrives() {
        restore("wallet_table VALUES (1, 'Cash', NULL, 'EUR', NULL, NULL, 'cash', 0, NULL)",
                "category_table VALUES (10, 'Food', NULL, NULL, NULL, NULL, NULL, NULL, 'food', 0, NULL)",
                "event_table VALUES (30, 'Trip', NULL, NULL, '2020-03-01', '2020-03-09', 'trip', 0, NULL)",
                "debt_table VALUES (40, NULL, 'Car', '2020-02-01', NULL, NULL, NULL, 1, NULL, 'car', 0, NULL)",
                "budget_table VALUES (50, 0, 10, ';1', '2020-01-01', '2020-01-31', NULL, NULL, NULL, 'budget', 0, NULL)",
                "saving_table VALUES (60, NULL, NULL, NULL, NULL, 1, NULL, NULL, 'bike', 0, NULL)",
                "recurring_table VALUES (70, NULL, NULL, NULL, NULL, NULL, 1, 10, NULL, NULL, '$DAILY', 'rent', 0, NULL)",
                "transaction_table VALUES (80, NULL, '2020-03-10', NULL, NULL, NULL, NULL, 1, 10, NULL, NULL, NULL, NULL, NULL, " +
                        "NULL, NULL, NULL, 'apples', 0, NULL)")

        assertRows(WALLETS, listOf("Cash", "EUR", "0", "0", "0", null, "cash", "0", "0"))
        assertRows(CATEGORIES, listOf("Food", "1", null, "0", "food", "0", "0"))
        assertRows(EVENTS, listOf("Trip", null, "2020-03-01", "2020-03-09", "trip", "0", "0"))
        assertRows(PLACES)
        assertRows(DEBTS, listOf("0", "Car", "2020-02-01", null, "cash", null, null, "0", "0", "car", "0", "0"))
        assertRows(BUDGETS, listOf("2", "food", "2020-01-01", "2020-01-31", "0", "EUR", "budget", "0", "0"))
        assertRows(SAVINGS, listOf(null, "0", "0", "cash", null, "0", "bike", "0", "0"))
        assertRows(RECURRENCES, listOf("0", null, "food", "0", "cash", null, null, "1", "1", "2020-01-01", "2020-01-01",
                "2020-01-01", "FREQ=DAILY", "rent", "0", "0"))
        assertRows(TRANSACTIONS, listOf("0", "2020-03-10 00:00:00", null, "food", "0", "0", "cash", null, null, null, null, null,
                null, "1", "1", "apples", "0", "0"))
        assertEquals("?", iconText("SELECT saving_icon FROM savings"))
    }

    @Test
    fun theRowsOfADeletedWalletAreLeftOutAndTheRestArrives() {
        restore(CASH, "wallet_table VALUES (9, 'Old', 'icon', 'EUR', 1, 0, 'old', 1, 109)", FOOD,
                *onWallet(9, "old"), *onWallet(1, "live"))

        assertRows("SELECT uuid FROM wallets", listOf("cash"))
        for (table in listOf("debts", "budgets", "savings", "recurrent_transactions", "transactions")) {
            assertRows("SELECT uuid FROM $table", listOf("live $table"))
        }
    }

    @Test
    fun aBudgetOnADeletedAndALiveWalletKeepsTheLiveOne() {
        restore("wallet_table VALUES (9, 'Old', 'icon', 'USD', 1, 0, 'old', 1, 109)", CASH,
                "budget_table VALUES (50, 1, 0, ';9;1', '2020-01-01', '2020-01-31', 30000, 1, 80, 'budget', 0, 150)")

        assertRows(BUDGETS, listOf("0", null, "2020-01-01", "2020-01-31", "30000", "EUR", "budget", "150", "0"))
        assertRows(BUDGET_WALLETS, listOf("budget", "cash"))
    }

    @Test
    fun aLinkToADeletedRowDoesNotStopTheRestore() {
        val backup = legacyBackup(CASH, FOOD,
                "category_table VALUES (14, 'Gone', 'icon', 0, 0, 0, 1, 4, 'gone', 1, 114)",
                "category_table VALUES (15, 'Fruit', 'icon', 0, 0, 14, 1, 5, 'fruit', 0, 115)",
                "event_table VALUES (30, 'Trip', 'icon', NULL, '2020-03-01', '2020-03-09', 'trip', 1, 130)",
                "debt_table VALUES (40, 0, 'Car', '2020-02-01', NULL, NULL, NULL, 1, 500000, 'car', 1, 140)",
                "budget_table VALUES (50, 0, 14, ';1', '2020-01-01', '2020-01-31', 30000, 1, 80, 'no category', 0, 150)",
                "budget_table VALUES (51, 0, 10, NULL, '2020-01-01', '2020-01-31', 30000, 1, 80, 'no wallets', 0, 151)",
                "saving_table VALUES (60, 'icon', 'Bike', 1000, 60000, 1, NULL, 0, 'bike', 1, 160)",
                "recurring_table VALUES (70, 'Rent', NULL, NULL, NULL, NULL, 1, 14, 0, 100, '$DAILY', 'no category', 0, 170)",
                "recurring_table VALUES (71, 'Rent', NULL, NULL, NULL, NULL, 1, 10, 0, 100, '$DAILY', 'rent', 0, 171)",
                "recurring_table VALUES (72, 'Gym', NULL, NULL, NULL, NULL, 1, 10, 0, 100, '$DAILY', 'gym', 1, 172)",
                transaction(80, 14, "NULL", "NULL", "NULL", "no category", 0),
                transaction(81, 10, "NULL", "40", "NULL", "no debt", 0),
                transaction(82, 10, "NULL", "NULL", "60", "no saving", 0),
                transaction(83, 10, "NULL", "NULL", "NULL", "removed", 1),
                transaction(84, 10, "NULL", "NULL", "NULL", "apples", 0),
                transaction(85, 10, "NULL", "NULL", "NULL", "no event", 0, event = "30"),
                transaction(86, 10, "72", "NULL", "NULL", "no repeat", 0))
        for (name in listOf("removed", "apples")) {
            val image = File(folder.root, name)
            FileUtils.writeStringToFile(image, "a photo of $name", StandardCharsets.UTF_8)
            ZipFile(backup).addFile(image, ZipParameters().apply { setRootFolderInZip("images/") })
        }
        val images = File(folder.newFolder(), "attachments")

        importDatabase(backup).importAttachments(images)

        assertRows(CATEGORIES,
                listOf("Food", "1", null, "1", "food", "110", "0"),
                listOf("Fruit", "1", null, "1", "fruit", "115", "0"))
        assertRows(EVENTS)
        assertRows("SELECT uuid FROM debts")
        assertRows("SELECT uuid FROM savings")
        assertRows(BUDGETS, listOf("2", null, "2020-01-01", "2020-01-31", "30000", "EUR", "no category", "150", "0"))
        assertRows(BUDGET_CATEGORIES)
        assertRows("SELECT uuid FROM recurrent_transactions", listOf("rent"))
        assertRows("SELECT uuid, transaction_type, transaction_debt, transaction_saving, transaction_event, " +
                "transaction_recurrence FROM transactions ORDER BY transaction_id",
                listOf("no debt", "0", null, null, null, null),
                listOf("no saving", "0", null, null, null, null),
                listOf("apples", "0", null, null, null, null),
                listOf("no event", "0", null, null, null, null),
                listOf("no repeat", "0", null, null, null, null))
        assertEquals("a photo of apples", FileUtils.readFileToString(images.listFiles()!!.single(), StandardCharsets.UTF_8))
        assertRows("SELECT attachment_size FROM attachments", listOf("17"))
    }

    @Test
    fun aRowWithABlankPlaceArrivesWithoutOne() {
        restore(CASH, FOOD,
                "debt_table VALUES (40, 0, 'Car', '2020-02-01', NULL, '', NULL, 1, 500000, 'car', 0, 140)",
                "recurring_table VALUES (70, 'Rent', '', NULL, NULL, NULL, 1, 10, 0, 100, '$DAILY', 'rent', 0, 170)",
                "transaction_table VALUES (80, 'Apples', '2020-03-10', '', NULL, NULL, NULL, 1, 10, NULL, 0, 100, NULL, NULL, " +
                        "NULL, NULL, NULL, 'apples', 0, 180)")

        assertRows(PLACES)
        assertRows("SELECT uuid, debt_place FROM debts", listOf("car", null))
        assertRows("SELECT uuid, recurrent_transaction_place FROM recurrent_transactions", listOf("rent", null))
        assertRows("SELECT uuid, transaction_place FROM transactions", listOf("apples", null))
    }

    @Test
    fun aTransactionDatedInTheFutureIsLeftOut() {
        restore(CASH, FOOD,
                "recurring_table VALUES (70, 'Rent', NULL, NULL, NULL, NULL, 1, 10, 0, 100, '$DAILY', 'rent', 0, 170)",
                transaction(80, 10, "70", "NULL", "NULL", "later", 0, date = "2999-01-01"),
                transaction(81, 10, "70", "NULL", "NULL", "apples", 0))

        assertRows("SELECT uuid FROM transactions", listOf("apples"))
        assertRows("SELECT recurrent_transaction_last_occurrence, recurrent_transaction_next_occurrence " +
                "FROM recurrent_transactions", listOf("2020-03-10", "2020-03-11"))
    }

    @Test
    fun everySystemCategoryArrivesAsItself() {
        val tags = mapOf(-10 to "transfer", -11 to "transfer_tax", -12 to "debt", -13 to "paid_debt", -14 to "credit",
                -15 to "paid_credit", -16 to "tax", -17 to "deposit", -18 to "withdraw")
        restore(CASH,
                *tags.keys.map { "category_table VALUES (${100 - it}, 'system', 'icon', 0, 1, $it, 1, 0, 'old $it', 0, 1)" }.toTypedArray(),
                *tags.keys.map { transaction(-it, 100 - it, "NULL", "NULL", "NULL", "on $it", 0) }.toTypedArray())

        assertRows("SELECT t.uuid, category_tag FROM transactions AS t JOIN categories ON transaction_category = category_id " +
                "ORDER BY transaction_id", *tags.map { (id, tag) -> listOf("on $id", "system::$tag") }.toTypedArray())
    }

    @Test
    fun aFinishedRepeatHasNoNextDateAndAYearlyOneComesBackAYearLater() {
        restore(CASH, FOOD,
                "recurring_table VALUES (70, 'Trial', NULL, NULL, NULL, NULL, 1, 10, 0, 100, '0;1;0;;0;0;2020-03-06;2020-03-10', " +
                        "'finished', 0, 170)",
                "recurring_table VALUES (71, 'Domain', NULL, NULL, NULL, NULL, 1, 10, 0, 200, '3;1;0;;2;0;2020-03-10;2020-03-10', " +
                        "'yearly', 0, 171)",
                transaction(80, 10, "70", "NULL", "NULL", "last trial", 0),
                transaction(81, 10, "71", "NULL", "NULL", "first domain", 0))

        assertRows(RECURRENCES,
                listOf("100", "Trial", "food", "0", "cash", null, null, "1", "1", "2020-03-06", "2020-03-10", null,
                        "FREQ=DAILY;UNTIL=20200310", "finished", "170", "0"),
                listOf("200", "Domain", "food", "0", "cash", null, null, "1", "1", "2020-03-10", "2020-03-10", "2021-03-10",
                        "FREQ=YEARLY", "yearly", "171", "0"))
    }

    @Test
    fun aWalletWithNoNameIsLeftOutAndTheNextOneArrives() {
        restore("wallet_table VALUES (1, NULL, 'icon', 'EUR', 1, 0, 'nameless', 0, 101)", BANK)

        assertRows("SELECT uuid FROM wallets", listOf("bank"))
    }

    @Test
    fun aTransferArrivesLinkedAndAHalfWithoutTheOtherStillArrives() {
        restore(CASH, BANK,
                "category_table VALUES (20, 'system_transfer', 'icon', 0, 1, -10, 1, 0, 'old transfer', 0, 120)",
                "category_table VALUES (21, 'system_transfer_tax', 'icon', 0, 1, -11, 1, 0, 'old fee', 0, 121)",
                FAIR, SHOW, "event_table VALUES (30, 'Trip', 'icon', NULL, '2020-03-01', '2020-03-09', 'trip', 0, 130)",
                "transaction_table VALUES (80, 'Fee', '2020-03-10', NULL, NULL, NULL, NULL, 1, 21, 'whole', 0, 50, NULL, NULL, " +
                        "NULL, NULL, NULL, 'fee', 0, 180)",
                "transaction_table VALUES (81, 'In', '2020-03-10', NULL, NULL, NULL, NULL, 2, 20, 'whole', 1, 1000, NULL, NULL, " +
                        "NULL, NULL, NULL, 'in', 0, 181)",
                "transaction_table VALUES (82, 'Move', '2020-03-10', 'Market', 29.5, -98.5, 'Savings', 1, 20, 'whole', 0, 1000, " +
                        "NULL, NULL, NULL, NULL, 30, 'out', 0, 182)",
                "transaction_table VALUES (83, 'Half', '2020-03-11', NULL, NULL, NULL, NULL, 1, 20, 'half', 0, 700, NULL, NULL, " +
                        "NULL, NULL, NULL, 'half', 0, 183)",
                "transaction_table VALUES (84, 'Gone', '2020-03-11', NULL, NULL, NULL, NULL, 2, 20, 'half', 1, 700, NULL, NULL, " +
                        "NULL, NULL, NULL, 'gone', 1, 184)",
                "transaction_table VALUES (85, NULL, '2020-03-12', NULL, NULL, NULL, NULL, 1, 20, 'plain', 0, 300, NULL, NULL, " +
                        "NULL, NULL, NULL, 'plain out', 0, 185)",
                "transaction_table VALUES (86, NULL, '2020-03-12', NULL, NULL, NULL, NULL, 2, 20, 'plain', 1, 300, NULL, NULL, " +
                        "NULL, NULL, NULL, 'plain in', 0, 186)")

        assertRows(TRANSFERS,
                listOf("Move", "2020-03-10 00:00:00", "out", "in", "fee", "Savings", "Market", "trip", "1", "1", "0"),
                listOf(null, "2020-03-12 00:00:00", "plain out", "plain in", null, null, null, null, "1", "1", "0"))
        assertRows("SELECT t.uuid, transaction_money, transaction_direction, w.uuid, category_tag FROM transactions AS t " +
                "JOIN wallets AS w ON transaction_wallet = wallet_id " +
                "JOIN categories ON transaction_category = category_id ORDER BY transaction_id",
                listOf("fee", "50", "0", "cash", "system::transfer_tax"),
                listOf("in", "1000", "1", "bank", "system::transfer"),
                listOf("out", "1000", "0", "cash", "system::transfer"),
                listOf("half", "700", "0", "cash", "system::transfer"),
                listOf("plain out", "300", "0", "cash", "system::transfer"),
                listOf("plain in", "300", "1", "bank", "system::transfer"))
    }

    @Test
    fun anAmountIsStoredWithTheDecimalsOfItsCurrency() {
        for ((currency, amount) in listOf("EUR" to "123460", "JPY" to "1235", "KWD" to "1234600")) {
            TestDatabases.useFreshDatabase(context)
            restore("wallet_table VALUES (1, 'Cash', 'icon', '$currency', 1, 123460, 'cash', 0, 101)", FOOD, *onWallet(1, "live"))

            assertRows("SELECT wallet_start_money FROM wallets", listOf(amount))
            assertRows("SELECT debt_money FROM debts", listOf(amount))
            assertRows("SELECT budget_money FROM budgets", listOf(amount))
            assertRows("SELECT saving_start_money, saving_end_money FROM savings", listOf(amount, amount))
            assertRows("SELECT recurrent_transaction_money FROM recurrent_transactions", listOf(amount))
            assertRows("SELECT transaction_money FROM transactions", listOf(amount))
        }
    }

    @Test
    fun anEncryptedBackupOpensAndItsImageArrives() {
        val backup = File(folder.root, "encrypted.mwb")
        javaClass.classLoader!!.getResourceAsStream("legacy_encrypted.mwb")!!.use { FileUtils.copyInputStreamToFile(it, backup) }
        val images = File(folder.newFolder(), "attachments")

        importDatabase(backup).importAttachments(images)

        assertRows("SELECT uuid FROM wallets", listOf("cash"))
        assertRows("SELECT uuid FROM transactions", listOf("apples"))
        val image = images.listFiles()!!.single()
        assertEquals("a photo of the receipt", FileUtils.readFileToString(image, StandardCharsets.UTF_8))
        assertRows("SELECT attachment_file, attachment_name, attachment_type, attachment_size, deleted FROM attachments",
                listOf(image.name, image.name, "image/*", "22", "0"))
    }

    private fun onWallet(wallet: Int, name: String): Array<String> = arrayOf(
            "debt_table VALUES ($wallet, 0, 'Car', '2020-02-01', NULL, NULL, NULL, $wallet, 123460, '$name debts', 0, 1)",
            "budget_table VALUES ($wallet, 0, 10, ';$wallet', '2020-01-01', '2020-01-31', 123460, 0, 0, '$name budgets', 0, 1)",
            "saving_table VALUES ($wallet, NULL, 'Bike', 123460, 123460, $wallet, NULL, 0, '$name savings', 0, 1)",
            "recurring_table VALUES ($wallet, 'Rent', NULL, NULL, NULL, NULL, $wallet, 10, 0, 123460, '$DAILY', " +
                    "'$name recurrent_transactions', 0, 1)",
            "transaction_table VALUES ($wallet, 'Apples', '2020-03-10', NULL, NULL, NULL, NULL, $wallet, 10, NULL, 0, 123460, " +
                    "NULL, NULL, NULL, NULL, NULL, '$name transactions', 0, 1)")

    private fun transaction(id: Int, category: Int, recurrence: String, debt: String, saving: String, name: String,
                            deleted: Int, event: String = "NULL", date: String = "2020-03-10"): String =
            "transaction_table VALUES ($id, 'Apples', '$date', NULL, NULL, NULL, NULL, 1, $category, NULL, 0, 100, " +
                    "$recurrence, $debt, NULL, $saving, $event, '$name', $deleted, 1)"

    private fun restore(vararg rows: String) {
        importDatabase(legacyBackup(*rows))
    }

    private fun legacyBackup(vararg rows: String): File {
        val database = File(folder.newFolder(), "MoneyWallet")
        SQLiteDatabase.openOrCreateDatabase(database, null).use { legacy ->
            TABLES.forEach { legacy.execSQL("CREATE TABLE $it") }
            rows.forEach { legacy.execSQL("INSERT INTO $it") }
        }
        val backup = File(folder.newFolder(), "legacy.mwb")
        val parameters = ZipParameters()
        parameters.setRootFolderInZip("database/")
        ZipFile(backup).addFile(database, parameters)
        return backup
    }

    private fun importDatabase(backup: File): LegacyBackupImporter {
        val importer = LegacyBackupImporter(context, backup)
        importer.importDatabase(folder.newFolder(), context.getDatabasePath(SQLDatabaseImporter.DATABASE_NAME).parentFile!!)
        return importer
    }

    private fun assertRows(query: String, vararg expected: List<String?>) = assertEquals(query, expected.toList(), select(query))

    private fun select(query: String): List<List<String?>> = ledger.database().rawQuery(query, null).use { cursor ->
        generateSequence { if (cursor.moveToNext()) (0 until cursor.columnCount).map { cursor.getString(it) } else null }.toList()
    }

    private fun iconText(query: String): String = JSONObject(select(query).single().single()!!).getString("name")
}
