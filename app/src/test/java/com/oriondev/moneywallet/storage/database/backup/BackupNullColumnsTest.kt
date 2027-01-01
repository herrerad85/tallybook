package com.oriondev.moneywallet.storage.database.backup

import android.content.ContentValues
import android.content.Context

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.DeletedLedger
import com.oriondev.moneywallet.storage.database.SQLDatabaseImporter
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager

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
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
class BackupNullColumnsTest {

    companion object {

        private const val BARE = 902L
        private const val FEE = 903L
        private const val FILLED = 904L
        private const val WALLET = 910L
        private const val CATEGORY = 920L
        private const val EVENT = 930L
        private const val PLACE = 940L
        private const val DEBT = 950L
        private const val SAVING = 960L
        private const val RECURRENCE = 970L
        private const val TRANSACTION = 980L

        private val EXTRA_ROWS = mapOf("events" to 1, "places" to 2, "debts" to 3, "savings" to 4, "recurrent_transactions" to 5,
                "transactions" to 7)

        private const val DELETED_AT = 1700000000000L

        private val FILLED_ROWS = mapOf(
                "currencies" to mapOf("currency_iso" to "AAA", "currency_name" to "Filled", "currency_symbol" to "A$",
                        "currency_decimals" to 3, "currency_favourite" to 1, "uuid" to "currency_AAA", "last_edit" to 101,
                        "deleted" to 0),
                "wallets" to mapOf("wallet_id" to WALLET, "wallet_name" to "Cash", "wallet_icon" to "wallet icon",
                        "wallet_currency" to "AAA", "wallet_note" to "wallet note", "wallet_start_money" to 102,
                        "wallet_count_in_total" to 0, "wallet_archived" to 1, "wallet_tag" to "wallet tag", "wallet_index" to 3,
                        "wallet_group" to "wallet group", "uuid" to "wallet filled", "last_edit" to 103, "deleted" to 0),
                "categories" to mapOf("category_id" to CATEGORY, "category_name" to "Fruit", "category_icon" to "category icon",
                        "category_type" to 1, "category_parent" to BARE, "category_tag" to "category tag",
                        "category_show_report" to 0, "category_index" to 4, "uuid" to "category filled", "last_edit" to 104,
                        "deleted" to 0),
                "events" to mapOf("event_id" to EVENT, "event_name" to "Trip", "event_icon" to "event icon",
                        "event_note" to "event note", "event_start_date" to "2020-01-01", "event_end_date" to "2020-01-02",
                        "event_tag" to "event tag", "uuid" to "event filled", "last_edit" to 105, "deleted" to 0),
                "places" to mapOf("place_id" to PLACE, "place_name" to "Market", "place_icon" to "place icon",
                        "place_address" to "place address", "place_latitude" to 29.5, "place_longitude" to -98.25,
                        "place_tag" to "place tag", "uuid" to "place filled", "last_edit" to 106, "deleted" to 0),
                "people" to mapOf("person_id" to FILLED, "person_name" to "Ann", "person_icon" to "person icon",
                        "person_note" to "person note", "person_tag" to "person tag", "uuid" to "person filled",
                        "last_edit" to 107, "deleted" to 0),
                "event_people" to mapOf("_event" to EVENT, "_person" to BARE, "uuid" to "event person filled",
                        "last_edit" to 108, "deleted" to 0),
                "debts" to mapOf("debt_id" to DEBT, "debt_type" to 1, "debt_icon" to "debt icon",
                        "debt_description" to "debt description", "debt_date" to "2020-02-01",
                        "debt_expiration_date" to "2020-02-02", "debt_wallet" to WALLET, "debt_note" to "debt note",
                        "debt_place" to PLACE, "debt_money" to 109, "debt_archived" to 1, "debt_tag" to "debt tag",
                        "uuid" to "debt filled", "last_edit" to 110, "deleted" to 0),
                "debt_people" to mapOf("_debt" to DEBT, "_person" to BARE, "uuid" to "debt person filled", "last_edit" to 111,
                        "deleted" to 0),
                "budgets" to mapOf("budget_id" to FILLED, "budget_type" to 2, "budget_category" to CATEGORY,
                        "budget_start_date" to "2020-03-01", "budget_end_date" to "2020-03-02", "budget_money" to 112,
                        "budget_currency" to "AAA", "budget_rule" to "FREQ=MONTHLY", "budget_rule_start" to "2020-03-03",
                        "budget_tag" to "budget tag", "uuid" to "budget filled", "last_edit" to 113, "deleted" to 0),
                "budget_wallets" to mapOf("_budget" to FILLED, "_wallet" to BARE, "uuid" to "budget wallet filled",
                        "last_edit" to 114, "deleted" to 0),
                "budget_categories" to mapOf("_budget" to FILLED, "_category" to BARE, "uuid" to "budget category filled",
                        "last_edit" to 115, "deleted" to 0),
                "category_rules" to mapOf("rule_id" to FILLED, "rule_pattern" to "rule pattern", "rule_category" to CATEGORY,
                        "rule_index" to 5, "uuid" to "rule filled", "last_edit" to 116, "deleted" to 0),
                "savings" to mapOf("saving_id" to SAVING, "saving_description" to "saving description",
                        "saving_icon" to "saving icon", "saving_start_money" to 117, "saving_end_money" to 118,
                        "saving_wallet" to WALLET, "saving_end_date" to "2020-04-01", "saving_complete" to 1,
                        "saving_note" to "saving note", "saving_tag" to "saving tag", "uuid" to "saving filled",
                        "last_edit" to 119, "deleted" to 0),
                "recurrent_transactions" to mapOf("recurrent_transaction_id" to RECURRENCE, "recurrent_transaction_money" to 120,
                        "recurrent_transaction_description" to "recurrence description",
                        "recurrent_transaction_category" to CATEGORY, "recurrent_transaction_direction" to 1,
                        "recurrent_transaction_wallet" to WALLET, "recurrent_transaction_place" to PLACE,
                        "recurrent_transaction_note" to "recurrence note", "recurrent_transaction_event" to EVENT,
                        "recurrent_transaction_confirmed" to 0, "recurrent_transaction_count_in_total" to 1,
                        "recurrent_transaction_start_date" to "2020-05-01",
                        "recurrent_transaction_last_occurrence" to "2020-05-02",
                        "recurrent_transaction_next_occurrence" to "2020-05-03", "recurrent_transaction_rule" to "FREQ=DAILY",
                        "recurrent_transaction_tag" to "recurrence tag", "uuid" to "recurrent transaction filled",
                        "last_edit" to 121, "deleted" to 0),
                "recurrent_transfers" to mapOf("recurrent_transfer_id" to FILLED,
                        "recurrent_transfer_description" to "transfer recurrence", "recurrent_transfer_from_wallet" to WALLET,
                        "recurrent_transfer_to_wallet" to BARE, "recurrent_transfer_from_money" to 122,
                        "recurrent_transfer_to_money" to 123, "recurrent_transfer_tax_money" to 124,
                        "recurrent_transfer_note" to "transfer recurrence note", "recurrent_transfer_event" to EVENT,
                        "recurrent_transfer_place" to PLACE, "recurrent_transfer_confirmed" to 0,
                        "recurrent_transfer_count_in_total" to 1, "recurrent_transfer_start_date" to "2020-06-01",
                        "recurrent_transfer_last_occurrence" to "2020-06-02",
                        "recurrent_transfer_next_occurrence" to "2020-06-03", "recurrent_transfer_rule" to "FREQ=WEEKLY",
                        "recurrent_transfer_tag" to "transfer recurrence tag", "uuid" to "recurrent transfer filled",
                        "last_edit" to 125, "deleted" to 0),
                "transactions" to mapOf("transaction_id" to TRANSACTION, "transaction_money" to 126,
                        "transaction_date" to "2020-07-01 01:02:03", "transaction_description" to "transaction description",
                        "transaction_category" to CATEGORY, "transaction_direction" to 1, "transaction_type" to 3,
                        "transaction_wallet" to WALLET, "transaction_place" to PLACE, "transaction_note" to "transaction note",
                        "transaction_saving" to SAVING, "transaction_debt" to DEBT, "transaction_event" to EVENT,
                        "transaction_recurrence" to RECURRENCE, "transaction_confirmed" to 0, "transaction_count_in_total" to 1,
                        "transaction_tag" to "transaction tag", "uuid" to "transaction filled", "last_edit" to 127,
                        "deleted" to DELETED_AT),
                "transaction_splits" to mapOf("split_id" to FILLED, "_transaction" to TRANSACTION, "split_category" to CATEGORY,
                        "split_money" to 128, "split_note" to "split note", "uuid" to "split filled", "last_edit" to 129,
                        "deleted" to DELETED_AT + 1),
                "transaction_people" to mapOf("_transaction" to TRANSACTION, "_person" to BARE,
                        "uuid" to "transaction person filled", "last_edit" to 130, "deleted" to DELETED_AT + 2),
                "transaction_models" to mapOf("model_id" to FILLED, "model_transaction_money" to 131,
                        "model_transaction_description" to "model description", "model_transaction_category" to CATEGORY,
                        "model_transaction_direction" to 1, "model_transaction_wallet" to WALLET,
                        "model_transaction_place" to PLACE, "model_transaction_note" to "model note",
                        "model_transaction_event" to EVENT, "model_transaction_confirmed" to 0,
                        "model_transaction_count_in_total" to 1, "model_transaction_tag" to "model tag",
                        "uuid" to "transaction model filled", "last_edit" to 132, "deleted" to 0),
                "transfers" to mapOf("transfer_id" to FILLED, "transfer_description" to "transfer description",
                        "transfer_date" to "2020-08-01 04:05:06", "transfer_transaction_from" to TRANSACTION,
                        "transfer_transaction_to" to BARE, "transfer_transaction_tax" to FEE, "transfer_note" to "transfer note",
                        "transfer_place" to PLACE, "transfer_event" to EVENT, "transaction_recurrence" to FILLED,
                        "transfer_confirmed" to 0, "transfer_count_in_total" to 1, "transfer_tag" to "transfer tag",
                        "uuid" to "transfer filled", "last_edit" to 133, "deleted" to DELETED_AT + 3),
                "transfer_people" to mapOf("_transfer" to FILLED, "_person" to BARE, "uuid" to "transfer person filled",
                        "last_edit" to 134, "deleted" to DELETED_AT + 4),
                "transfer_models" to mapOf("model_id" to FILLED, "model_transfer_description" to "transfer model description",
                        "model_transfer_from_wallet" to WALLET, "model_transfer_to_wallet" to BARE,
                        "model_transfer_from_money" to 135, "model_transfer_to_money" to 136, "model_transfer_tax_money" to 137,
                        "model_transfer_note" to "transfer model note", "model_transfer_event" to EVENT,
                        "model_transfer_place" to PLACE, "model_transfer_confirmed" to 0,
                        "model_transfer_count_in_total" to 1, "model_transfer_tag" to "transfer model tag",
                        "uuid" to "transfer model filled", "last_edit" to 138, "deleted" to 0),
                "attachments" to mapOf("attachment_id" to FILLED, "attachment_file" to "file", "attachment_name" to "name.pdf",
                        "attachment_type" to "application/pdf", "attachment_size" to 139, "attachment_tag" to "attachment tag",
                        "uuid" to "attachment filled", "last_edit" to 140, "deleted" to DELETED_AT + 5),
                "transaction_attachment" to mapOf("_transaction" to TRANSACTION, "_attachment" to BARE,
                        "uuid" to "transaction attachment filled", "last_edit" to 141, "deleted" to DELETED_AT + 6),
                "transfer_attachment" to mapOf("_transfer" to FILLED, "_attachment" to BARE,
                        "uuid" to "transfer attachment filled", "last_edit" to 142, "deleted" to DELETED_AT + 7))

        private val BARE_ROWS = mapOf(
                "currencies" to mapOf("currency_iso" to "BBB", "currency_name" to "Bare", "currency_decimals" to 0,
                        "uuid" to "currency_BBB", "last_edit" to 1),
                "wallets" to mapOf("wallet_id" to BARE, "wallet_name" to "Bank", "wallet_currency" to "BBB",
                        "uuid" to "wallet bare", "last_edit" to 1),
                "categories" to mapOf("category_id" to BARE, "category_name" to "Food", "category_icon" to "icon",
                        "category_type" to 0, "uuid" to "category bare", "last_edit" to 1),
                "events" to mapOf("event_id" to BARE, "event_name" to "Party", "event_icon" to "icon",
                        "event_start_date" to "2021-01-01", "event_end_date" to "2021-01-02", "uuid" to "event bare",
                        "last_edit" to 1),
                "places" to mapOf("place_id" to BARE, "place_name" to "Office", "place_icon" to "icon", "uuid" to "place bare",
                        "last_edit" to 1),
                "people" to mapOf("person_id" to BARE, "person_name" to "Bob", "person_icon" to "icon", "uuid" to "person bare",
                        "last_edit" to 1),
                "debts" to mapOf("debt_id" to BARE, "debt_type" to 0, "debt_icon" to "icon", "debt_description" to "Loan",
                        "debt_date" to "2021-02-01", "debt_wallet" to BARE, "debt_money" to 1, "uuid" to "debt bare",
                        "last_edit" to 1),
                "budgets" to mapOf("budget_id" to BARE, "budget_type" to 0, "budget_start_date" to "2021-03-01",
                        "budget_end_date" to "2021-03-02", "budget_money" to 1, "budget_currency" to "BBB",
                        "uuid" to "budget bare", "last_edit" to 1),
                "savings" to mapOf("saving_id" to BARE, "saving_icon" to "icon", "saving_start_money" to 1,
                        "saving_end_money" to 2, "saving_wallet" to BARE, "uuid" to "saving bare", "last_edit" to 1),
                "recurrent_transactions" to mapOf("recurrent_transaction_id" to BARE, "recurrent_transaction_money" to 1,
                        "recurrent_transaction_category" to BARE, "recurrent_transaction_direction" to 0,
                        "recurrent_transaction_wallet" to BARE, "recurrent_transaction_start_date" to "2021-05-01",
                        "recurrent_transaction_last_occurrence" to "2021-05-02", "recurrent_transaction_rule" to "FREQ=DAILY",
                        "recurrent_transaction_count_in_total" to 0, "uuid" to "recurrent transaction bare", "last_edit" to 1),
                "recurrent_transfers" to mapOf("recurrent_transfer_id" to BARE, "recurrent_transfer_from_wallet" to BARE,
                        "recurrent_transfer_to_wallet" to WALLET, "recurrent_transfer_from_money" to 1,
                        "recurrent_transfer_to_money" to 2, "recurrent_transfer_start_date" to "2021-06-01",
                        "recurrent_transfer_last_occurrence" to "2021-06-02", "recurrent_transfer_rule" to "FREQ=DAILY",
                        "recurrent_transfer_count_in_total" to 0, "uuid" to "recurrent transfer bare", "last_edit" to 1),
                "transactions" to mapOf("transaction_id" to BARE, "transaction_money" to 1,
                        "transaction_date" to "2021-07-01 00:00:00", "transaction_category" to BARE,
                        "transaction_direction" to 0, "transaction_type" to 0, "transaction_wallet" to BARE,
                        "transaction_count_in_total" to 0, "uuid" to "transaction bare", "last_edit" to 1),
                "transaction_splits" to mapOf("split_id" to BARE, "_transaction" to BARE, "split_category" to BARE,
                        "split_money" to 1, "uuid" to "split bare", "last_edit" to 1),
                "transaction_models" to mapOf("model_id" to BARE, "model_transaction_money" to 1,
                        "model_transaction_category" to BARE, "model_transaction_direction" to 0,
                        "model_transaction_wallet" to BARE, "model_transaction_count_in_total" to 0,
                        "uuid" to "transaction model bare", "last_edit" to 1),
                "transfers" to mapOf("transfer_id" to BARE, "transfer_date" to "2021-08-01 00:00:00",
                        "transfer_transaction_from" to BARE, "transfer_transaction_to" to TRANSACTION,
                        "transfer_count_in_total" to 0, "uuid" to "transfer bare", "last_edit" to 1),
                "transfer_models" to mapOf("model_id" to BARE, "model_transfer_from_wallet" to BARE,
                        "model_transfer_to_wallet" to WALLET, "model_transfer_from_money" to 1, "model_transfer_to_money" to 2,
                        "model_transfer_count_in_total" to 0, "uuid" to "transfer model bare", "last_edit" to 1),
                "attachments" to mapOf("attachment_id" to BARE, "attachment_file" to "bare", "attachment_name" to "bare.pdf",
                        "attachment_size" to 1, "uuid" to "attachment bare", "last_edit" to 1))

        private val FEE_ROW = BARE_ROWS.getValue("transactions") + mapOf("transaction_id" to FEE, "uuid" to "transaction fee")

        private val FEE_COLUMNS = listOf("recurrent_transfer_tax_money", "model_transfer_tax_money")

        private val KEYS = mapOf(
                "currencies" to "iso name symbol decimals favourite last_edit deleted",
                "wallets" to "id name icon currency start_money count_in_total archived note index tag group last_edit deleted",
                "categories" to "id name icon type parent show_report index tag last_edit deleted",
                "events" to "id name icon note start_date end_date tag last_edit deleted",
                "places" to "id name icon address latitude longitude tag last_edit deleted",
                "people" to "id name icon note tag last_edit deleted",
                "event_people" to "id event person last_edit deleted",
                "debts" to "id type icon description date expiration_date wallet note place money archived tag last_edit deleted",
                "debt_people" to "id debt person last_edit deleted",
                "budgets" to "id type category start_date end_date money currency rule rule_start tag last_edit deleted",
                "budget_wallets" to "id budget wallet last_edit deleted",
                "budget_categories" to "id budget category last_edit deleted",
                "category_rules" to "id pattern category index last_edit deleted",
                "savings" to "id description icon start_money end_money wallet end_date complete note tag last_edit deleted",
                "recurrent_transactions" to "id money description category direction wallet place note event confirmed " +
                        "count_in_total start_date last_occurrence next_occurrence rule tag last_edit deleted",
                "recurrent_transfers" to "id description from_wallet to_wallet from_money to_money tax_money note event place " +
                        "confirmed count_in_total start_date last_occurrence next_occurrence rule tag last_edit deleted",
                "transactions" to "id money date description category direction type wallet place note saving debt event " +
                        "recurrence confirmed count_in_total tag last_edit deleted deleted_at",
                "transaction_splits" to "id transaction category money note last_edit deleted deleted_at",
                "transaction_people" to "id transaction person last_edit deleted deleted_at",
                "transaction_models" to "id money description category direction wallet place note event confirmed " +
                        "count_in_total tag last_edit deleted",
                "transfers" to "id description date from to tax note place event recurrence confirmed count_in_total tag " +
                        "last_edit deleted deleted_at",
                "transfer_people" to "id transfer person last_edit deleted deleted_at",
                "transfer_models" to "id description from_wallet to_wallet from_money to_money tax_money note event place " +
                        "confirmed count_in_total tag last_edit deleted",
                "attachments" to "id file name type size tag last_edit deleted deleted_at",
                "transaction_attachment" to "id transaction attachment last_edit deleted deleted_at",
                "transfer_attachment" to "id transfer attachment last_edit deleted deleted_at")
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
        for (table in FILLED_ROWS.keys) {
            BARE_ROWS[table]?.let { row ->
                insert(table, row)
                for (extra in 1..(EXTRA_ROWS[table] ?: 0)) {
                    insert(table, row + mapOf(idColumn(table)!! to extra, "uuid" to "$table extra $extra"))
                }
            }
            if (table == "transactions") {
                insert(table, FEE_ROW)
            }
            insert(table, FILLED_ROWS.getValue(table))
        }
    }

    @After
    fun tearDown() {
        DataContentProvider.closeStagingDatabase()
    }

    @Test
    fun aRowWithEveryColumnFilledComesBackTheSame() {
        assertEquals(tables(), FILLED_ROWS.keys.toSet())
        for ((table, row) in FILLED_ROWS) {
            assertEquals(table, columns(table).map { it["name"] }.toSet(), row.keys)
        }
        assertEveryLinkHasItsOwnId()
        val before = FILLED_ROWS.mapValues { (table, row) -> linkedRow(table, row) }
        for ((table, row) in before) {
            assertEquals(table, emptySet<String>(), row.filterValues { it == null }.keys)
        }

        restore(exportBackup())

        assertEveryLinkHasItsOwnId()
        for ((table, row) in before) {
            assertEquals(table, row, linkedRow(table, FILLED_ROWS.getValue(table)))
        }
    }

    @Test
    fun aRowWithEveryOptionalColumnEmptyComesBackEmpty() {
        val optional = tables().associateWith { optionalColumns(it) }.filterValues { it.isNotEmpty() }
        assertEquals(optional.keys, BARE_ROWS.keys)
        val before = BARE_ROWS.mapValues { (table, row) -> linkedRow(table, row) }
        for ((table, row) in before) {
            assertEquals(table, optional[table], row.filterValues { it == null }.keys)
        }

        restore(exportBackup())

        for ((table, row) in before) {
            val expected = row.mapValues { (column, value) -> if (column in FEE_COLUMNS) 0L else value }
            assertEquals(table, expected, linkedRow(table, BARE_ROWS.getValue(table)))
        }
    }

    @Test
    fun aCategoryOlderThanItsParentKeepsIt() {
        val child = BARE_ROWS.getValue("categories") +
                mapOf("category_id" to BARE - 1, "category_parent" to BARE, "uuid" to "older child")
        insert("categories", child)

        restore(exportBackup())

        assertEquals("category bare", linkedRow("categories", child)["category_parent"])
    }

    @Test
    fun aBlankNoteComesBackBlank() {
        val blank = BARE_ROWS.getValue("transactions") +
                mapOf("transaction_id" to BARE - 1, "transaction_note" to "", "uuid" to "blank note")
        insert("transactions", blank)

        restore(exportBackup())

        assertEquals("", linkedRow("transactions", blank)["transaction_note"])
    }

    @Test
    fun theNamesInTheFileAreTheOnesInTheBackupsPeopleHave() {
        val database = JSONObject(ZipFile(exportBackup()).use { zip ->
            zip.getInputStream(zip.getEntry("databases/database.json")).use { String(it.readBytes(), StandardCharsets.UTF_8) }
        })

        assertEquals(listOf("header") + KEYS.keys, database.keys().asSequence().toList())
        assertEquals(listOf("version_code"), database.getJSONObject("header").keys().asSequence().toList())
        for ((array, keys) in KEYS) {
            val objects = database.getJSONArray(array)
            val id = if (array == "currencies") "iso" to "AAA" else "id" to FILLED_ROWS.getValue(array)["uuid"]
            val filled = (0 until objects.length()).map { objects.getJSONObject(it) }.single { it.opt(id.first) == id.second }
            assertEquals(array, keys.split(" ").toSet(), filled.keys().asSequence().toSet())
        }
    }

    @Test
    fun aVersionTwoBackupKeepsTheCategoryOfItsBudget() {
        val rows = mapOf(
                "currencies" to """{"iso":"EUR","name":"Euro","symbol":"E","decimals":2}""",
                "wallets" to """{"id":"cash","name":"Cash","currency":"EUR"}""",
                "categories" to """{"id":"food","name":"Food","icon":"icon","type":1}""",
                "budgets" to """{"id":"by category","type":2,"category":"food","start_date":"2020-01-01",""" +
                        """"end_date":"2020-01-31","money":100,"currency":"EUR"},""" +
                        """{"id":"outflow","type":0,"start_date":"2020-02-01","end_date":"2020-02-29","money":200,""" +
                        """"currency":"EUR"}""",
                "budget_wallets" to """{"id":"first","budget":"by category","wallet":"cash"},""" +
                        """{"id":"second","budget":"outflow","wallet":"cash"}""")
        val arrays = KEYS.keys - setOf("budget_categories", "category_rules", "transaction_splits")
        val json = arrays.joinToString(",", "{\"header\":{\"version_code\":2},", "}") { "\"$it\":[${rows[it] ?: ""}]" }
        val backup = File(folder.root, "version2.mwbx")
        ZipOutputStream(backup.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("databases/database.json"))
            zip.write(json.toByteArray(StandardCharsets.UTF_8))
        }

        restore(backup)

        assertEquals(listOf("by category" to "food", "outflow" to null), ledger.rows("budgets", "1").map { row ->
            row["uuid"] to row["budget_category"]?.let { uuidOf("categories", it) }
        })
        assertEquals(listOf("by category" to "food"), ledger.rows("budget_categories", "1").map {
            uuidOf("budgets", it["_budget"]!!) to uuidOf("categories", it["_category"]!!)
        })
        assertEquals(listOf("by category" to "cash", "outflow" to "cash"), ledger.rows("budget_wallets", "1").map {
            uuidOf("budgets", it["_budget"]!!) to uuidOf("wallets", it["_wallet"]!!)
        })
    }

    private fun insert(table: String, row: Map<String, Any?>) {
        val values = ContentValues()
        for ((column, value) in row) {
            when (value) {
                is String -> values.put(column, value)
                is Double -> values.put(column, value)
                is Number -> values.put(column, value.toLong())
            }
        }
        ledger.database().insertOrThrow(table, null, values)
    }

    private fun tables(): Set<String> = ledger.rows("sqlite_master", "type = 'table'").map { it["name"] as String }
            .filter { it != "android_metadata" && it != "sqlite_sequence" }.toSet()

    private fun columns(table: String): List<Map<String, Any?>> = ledger.rows("pragma_table_info('$table')", "1")

    private fun optionalColumns(table: String): Set<String> = columns(table).filter { it["notnull"] == 0L && it["pk"] == 0L }
            .map { it["name"] as String }.toSet()

    private fun links(table: String): Map<String, String> = ledger.rows("pragma_foreign_key_list('$table')", "1")
            .associate { it["from"] as String to it["table"] as String }

    private fun idColumn(table: String): String? = columns(table).filter { it["pk"] != 0L && it["type"] == "INTEGER" }
            .map { it["name"] as String }.singleOrNull()

    private fun linkedRow(table: String, row: Map<String, Any?>): Map<String, Any?> {
        val links = links(table)
        return ledger.rows(table, "uuid = '${row["uuid"]}'").single().minus(listOfNotNull(idColumn(table)))
                .mapValues { (column, value) -> if (column in links && value != null) uuidOf(links.getValue(column), value) else value }
    }

    private fun assertEveryLinkHasItsOwnId() {
        for ((table, row) in FILLED_ROWS) {
            val stored = ledger.rows(table, "uuid = '${row["uuid"]}'").single()
            val ids = links(table).keys.associateWith { stored[it] }
            assertEquals("$table $ids", ids.size, ids.values.toSet().size)
        }
    }

    private fun uuidOf(table: String, id: Any): Any? = ledger.rows(table, "${idColumn(table)} = $id").single()["uuid"]

    private fun exportBackup(): File {
        val backup = File(folder.root, "columns.mwbx")
        DefaultBackupExporter(context.contentResolver, backup, null).exportDatabase(folder.newFolder())
        return backup
    }

    private fun restore(backup: File) {
        DefaultBackupImporter(context, backup, null).importDatabase(folder.newFolder(),
                context.getDatabasePath(SQLDatabaseImporter.DATABASE_NAME).parentFile!!)
        assertEquals(0L, ledger.count("wallets", "wallet_id IN ($WALLET, $BARE)"))
    }
}
