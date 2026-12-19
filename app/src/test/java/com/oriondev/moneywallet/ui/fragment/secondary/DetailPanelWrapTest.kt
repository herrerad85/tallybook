package com.oriondev.moneywallet.ui.fragment.secondary

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Looper
import android.view.View
import android.widget.TextView

import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.ui.activity.BackupListActivity
import com.oriondev.moneywallet.ui.fragment.base.SecondaryPanelFragment

import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

import java.util.function.Consumer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w320dp-420dpi")
class DetailPanelWrapTest {

    companion object {

        private const val TWO_LINE_NOTE = "First line of the note\nSecond line of the note"
        private const val LONG_NAME = "A name long enough that it cannot fit on one line of the panel"
        private const val ICON = "{\"type\":\"color\",\"color\":\"#000000\",\"name\":\"T\"}"
    }

    @Before
    fun setUp() {
        TestDatabases.useFreshDatabase(ApplicationProvider.getApplicationContext())
    }

    @Test
    fun thePersonDetailsShowBothLinesOfTheNote() {
        val values = ContentValues()
        values.put(Contract.Person.NAME, "Ann")
        values.put(Contract.Person.ICON, ICON)
        values.put(Contract.Person.NOTE, TWO_LINE_NOTE)
        val person = insert(DataContentProvider.CONTENT_PEOPLE, values)
        showPanel(PersonItemFragment(), person) { panel ->
                assertWholeTextShown(panel.findViewById(R.id.note_text_view), TWO_LINE_NOTE, 2) }
    }

    @Test
    fun theWalletDetailsShowBothLinesOfTheNoteAndTheWholeGroup() {
        val wallet = insertWallet("EUR")
        showPanel(WalletItemFragment(), wallet) { panel ->
            assertWholeTextShown(panel.findViewById(R.id.note_text_view), TWO_LINE_NOTE, 2)
            assertWholeTextShown(panel.findViewById(R.id.group_text_view), LONG_NAME, 2)
        }
    }

    @Test
    @Config(fontScale = 2.0f)
    fun theWalletDetailsShowTheWholeCurrencyNameAtTheLargestFont() {
        val wallet = insertWallet("ANG")
        showPanel(WalletItemFragment(), wallet) { panel ->
                assertWholeTextShown(panel.findViewById(R.id.currency_text_view),
                        "Netherlands Antillian Guilder", 1) }
    }

    @Test
    fun theCategoryDetailsShowTheWholeParentName() {
        val parent = category(LONG_NAME)
        val parentId = insert(DataContentProvider.CONTENT_CATEGORIES, parent)
        val child = category("Child")
        child.put(Contract.Category.PARENT, parentId)
        val childId = insert(DataContentProvider.CONTENT_CATEGORIES, child)
        showPanel(CategoryItemFragment(), childId) { panel ->
                assertWholeTextShown(panel.findViewById(R.id.parent_category_text_view), LONG_NAME, 2) }
    }

    private fun insertWallet(currency: String): Long {
        val values = ContentValues()
        values.put(Contract.Wallet.NAME, "Cash")
        values.put(Contract.Wallet.ICON, ICON)
        values.put(Contract.Wallet.CURRENCY, currency)
        values.put(Contract.Wallet.START_MONEY, 0L)
        values.put(Contract.Wallet.COUNT_IN_TOTAL, true)
        values.put(Contract.Wallet.ARCHIVED, false)
        values.put(Contract.Wallet.GROUP, LONG_NAME)
        values.put(Contract.Wallet.NOTE, TWO_LINE_NOTE)
        return insert(DataContentProvider.CONTENT_WALLETS, values)
    }

    private fun category(name: String): ContentValues {
        val values = ContentValues()
        values.put(Contract.Category.NAME, name)
        values.put(Contract.Category.ICON, ICON)
        values.put(Contract.Category.TYPE, Contract.CategoryType.EXPENSE.value)
        values.put(Contract.Category.SHOW_REPORT, true)
        return values
    }

    private fun insert(uri: Uri, values: ContentValues): Long {
        val context: Context = ApplicationProvider.getApplicationContext()
        return ContentUris.parseId(context.contentResolver.insert(uri, values)!!)
    }

    private fun showPanel(fragment: SecondaryPanelFragment, id: Long, check: Consumer<View>) {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.supportFragmentManager
                        .beginTransaction()
                        .add(android.R.id.content, fragment)
                        .commitNow()
                fragment.showItemId(id)
                val wheel = fragment.requireView().findViewById<View>(R.id.secondary_panel_progress_wheel)
                var i = 0
                while (i < 200 && wheel.visibility != View.GONE) {
                    shadowOf(Looper.getMainLooper()).idle()
                    try {
                        Thread.sleep(25)
                    } catch (e: InterruptedException) {
                        throw AssertionError(e)
                    }
                    i++
                }
                assertEquals("the item never loaded", View.GONE, wheel.visibility)
                shadowOf(Looper.getMainLooper()).idle()
                check.accept(fragment.requireView())
            }
        }
    }

    private fun assertWholeTextShown(field: TextView, expected: String, minLines: Int) {
        assertEquals(expected, field.text.toString())
        assertEquals(View.VISIBLE, field.visibility)
        val layout = field.layout!!
        assertTrue("\"" + field.text + "\" is laid out on " + layout.lineCount +
                        " line(s), so it was squeezed onto one line and cut",
                layout.lineCount >= minLines)
        val room = field.width - field.compoundPaddingLeft -
                field.compoundPaddingRight
        for (line in 0 until layout.lineCount) {
            assertTrue("\"" + field.text + "\" line " + line + " is " +
                            layout.getLineMax(line) + "px in a field with " + room +
                            "px of room, so the rest of it is cut off",
                    layout.getLineMax(line) <= room)
            assertEquals("\"" + field.text + "\" line " + line + " ends in an ellipsis",
                    0, layout.getEllipsisCount(line))
        }
        val height = field.height - field.paddingTop - field.paddingBottom
        assertTrue("\"" + field.text + "\" needs " + layout.height + "px and " +
                        "the field has " + height + "px, so the last line is cut off",
                layout.height <= height)
    }
}
