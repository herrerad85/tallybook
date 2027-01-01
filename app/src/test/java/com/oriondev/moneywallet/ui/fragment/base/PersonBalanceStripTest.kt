package com.oriondev.moneywallet.ui.fragment.base

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView

import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.loader.app.LoaderManager
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.Contract.DebtType
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.DebtLedger
import com.oriondev.moneywallet.storage.database.DeletedLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.BackupListActivity
import com.oriondev.moneywallet.ui.activity.DebtListActivity
import com.oriondev.moneywallet.ui.activity.TransactionListActivity
import com.oriondev.moneywallet.ui.fragment.base.DeletedItemScreen.idleMainLooper
import com.oriondev.moneywallet.ui.fragment.secondary.PersonItemFragment
import com.oriondev.moneywallet.ui.view.theme.ThemeEngine

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
class PersonBalanceStripTest {

    private lateinit var context: Context
    private lateinit var debts: DebtLedger
    private var cash = 0L
    private var ann = 0L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(context)
        TestDatabases.useFreshDatabase(context)
        PreferenceManager.setCurrentWallet(context, PreferenceManager.TOTAL_WALLET_ID)
        PreferenceManager.setHideAmountsEnabled(false)
        debts = DebtLedger(context)
        cash = debts.ledger.insertWallet("Cash", "EUR")
        ann = debts.ledger.insertPerson("Ann")
    }

    @After
    fun tearDown() {
        PreferenceManager.setHideAmountsEnabled(false)
        PreferenceManager.setShowPlusMinusSymbolEnabled(false)
    }

    @Test
    fun someoneWhoOwesMoreThanYouOweThemShowsTheDifferenceAndBothSides() {
        debts.insertDebt(DebtType.CREDIT, cash, 5000L, listOf(ann))
        debts.insertDebt(DebtType.DEBT, cash, 2000L, listOf(ann))

        assertEquals(listOf("Owes you € 30.00", "To receive: € 50.00 · To pay: € 20.00", "All wallets"), linesOf(ann))
    }

    @Test
    fun someoneYouOnlyOweShowsOneLineWithoutRepeatingIt() {
        debts.insertDebt(DebtType.DEBT, cash, 1500L, listOf(ann))

        assertEquals(listOf("You owe € 15.00", "All wallets"), linesOf(ann))
    }

    @Test
    fun someoneYouAreEvenWithSaysSoAndKeepsBothSides() {
        debts.insertDebt(DebtType.CREDIT, cash, 2000L, listOf(ann))
        debts.insertDebt(DebtType.DEBT, cash, 2000L, listOf(ann))

        assertEquals(listOf("Even", "To receive: € 20.00 · To pay: € 20.00", "All wallets"), linesOf(ann))
    }

    @Test
    fun currenciesThatShareASymbolAreToldApartOnEveryLine() {
        val dollars = debts.ledger.insertWallet("Dollars", "USD")
        val pesos = debts.ledger.insertWallet("Pesos", "MXN")
        debts.insertDebt(DebtType.CREDIT, dollars, 5000L, listOf(ann))
        debts.insertDebt(DebtType.DEBT, dollars, 2000L, listOf(ann))
        debts.insertDebt(DebtType.DEBT, pesos, 1500L, listOf(ann))

        val lines = linesOf(ann)

        assertEquals(setOf("Owes you USD 30.00", "You owe MXN 15.00"), lines[0].split("\n").toSet())
        assertEquals(listOf("To receive: USD 50.00 · To pay: USD 20.00", "All wallets"), lines.drop(1))
    }

    @Test
    fun aCurrencyYouAreEvenInGetsNoLineOfItsOwn() {
        val dollars = debts.ledger.insertWallet("Dollars", "USD")
        debts.insertDebt(DebtType.CREDIT, dollars, 2000L, listOf(ann))
        debts.insertDebt(DebtType.DEBT, dollars, 2000L, listOf(ann))
        debts.insertDebt(DebtType.DEBT, cash, 1500L, listOf(ann))

        assertEquals(listOf("You owe € 15.00", "To receive: $ 20.00 · To pay: $ 20.00", "All wallets"), linesOf(ann))
    }

    @Test
    fun completedAndArchivedDebtsAreLeftOut() {
        val paid = debts.insertDebt(DebtType.DEBT, cash, 4000L, listOf(ann))
        debts.pay(paid, DebtType.DEBT, cash, 4000L)
        debts.insertDebt(DebtType.DEBT, cash, 8000L, listOf(ann), archived = true)

        assertEquals(emptyList<String>(), linesOf(ann))

        debts.insertDebt(DebtType.CREDIT, cash, 1000L, listOf(ann))

        assertEquals(listOf("Owes you € 10.00", "All wallets"), linesOf(ann))
    }

    @Test
    fun aSharedDebtCountsInFullForEachPerson() {
        val bob = debts.ledger.insertPerson("Bob")
        debts.insertDebt(DebtType.CREDIT, cash, 3000L, listOf(ann, bob))

        assertEquals(listOf("Owes you € 30.00", "All wallets"), linesOf(ann))
        assertEquals(listOf("Owes you € 30.00", "All wallets"), linesOf(bob))
    }

    @Test
    fun personOneIsNotGivenTheDebtsOfPersonEleven() {
        val people = (2..11).map { debts.ledger.insertPerson("Person $it") }
        assertEquals(listOf(1L, 11L), listOf(ann, people.last()))
        debts.insertDebt(DebtType.CREDIT, cash, 3000L, listOf(people.last()))

        assertEquals(emptyList<String>(), linesOf(ann))
    }

    @Test
    fun aWalletOutsideTheTotalAndOneThatIsNotSelectedBothCount() {
        val bank = debts.ledger.insertWallet("Bank", "EUR")
        debts.ledger.database().execSQL("UPDATE wallets SET wallet_count_in_total = 0 WHERE wallet_id = $bank")
        debts.insertDebt(DebtType.CREDIT, bank, 3000L, listOf(ann))

        assertEquals(listOf("Owes you € 30.00", "All wallets"), linesOf(ann))

        PreferenceManager.setCurrentWallet(context, cash)

        assertEquals(listOf("Owes you € 30.00", "All wallets"), linesOf(ann))
    }

    @Test
    fun hiddenAmountsStayHiddenOnScreenAndForTalkBack() {
        debts.insertDebt(DebtType.CREDIT, cash, 5000L, listOf(ann))
        debts.insertDebt(DebtType.DEBT, cash, 2000L, listOf(ann))
        PreferenceManager.setHideAmountsEnabled(true)

        openTransactions(ann) { activity ->
            assertEquals(listOf("Owes you € ••••", "To receive: € •••• · To pay: € ••••", "All wallets"), linesIn(activity))
            assertFalse(nodeOf(strip(activity)).contentDescription.any { it.isDigit() })
        }
    }

    @Test
    fun theWordsCarryTheDirectionWhateverThePlusAndMinusSetting() {
        debts.insertDebt(DebtType.DEBT, cash, 1500L, listOf(ann))
        PreferenceManager.setShowPlusMinusSymbolEnabled(true)

        assertEquals(listOf("You owe € 15.00", "All wallets"), linesOf(ann))
    }

    @Test
    fun talkBackReadsTheStripAsOneButtonInTheOrderOnScreenThatOpens() {
        debts.insertDebt(DebtType.CREDIT, cash, 5000L, listOf(ann))
        debts.insertDebt(DebtType.DEBT, cash, 2000L, listOf(ann))

        openTransactions(ann) { activity ->
            val strip = strip(activity)
            val node = nodeOf(strip)
            assertEquals("Owes you € 30.00, To receive: € 50.00, To pay: € 20.00, All wallets", node.contentDescription)
            assertEquals(Button::class.java.name, node.className)
            assertEquals(listOf("Open"), node.actionList.filter { it.id == AccessibilityNodeInfoCompat.ACTION_CLICK }.map { it.label })
            for (view in lineViewsIn(activity) + arrow(activity)) {
                assertFalse(view.isImportantForAccessibility)
            }
        }
    }

    @Test
    fun theStripSaysToPayWhatTheDebtsScreenSays() {
        val debt = debts.insertDebt(DebtType.DEBT, cash, 5000L, listOf(ann))
        debts.pay(debt, DebtType.DEBT, cash, 1250L)
        debts.insertDebt(DebtType.DEBT, cash, 700L, listOf(ann))
        debts.insertDebt(DebtType.CREDIT, cash, 100L, listOf(ann))
        var toPay = ""
        openTransactions(ann) { activity -> toPay = linesIn(activity)[1].substringAfter(" · ") }

        ActivityScenario.launch<DebtListActivity>(Intent(context, DebtListActivity::class.java)
                .putExtra(DebtListActivity.PERSON_ID, ann)).use { scenario ->
            scenario.onActivity { activity ->
                awaitScreen { textsUnder(activity.window.decorView).any { it == "To pay:" } }
                val texts = textsUnder(activity.window.decorView)
                assertEquals(toPay, "To pay: " + texts[texts.indexOf("To pay:") + 1])
            }
        }
    }

    @Test
    fun theStripShowsOverAnEmptyTransactionList() {
        debts.insertDebt(DebtType.CREDIT, cash, 3000L, listOf(ann))

        openTransactions(ann) { activity ->
            awaitScreen { activity.findViewById<View>(R.id.empty_text_view).isShown }
            assertTrue(activity.findViewById<View>(R.id.empty_text_view).isShown)
            assertTrue(strip(activity).isShown)
            assertTrue(strip(activity).height > 0)
            assertTrue(topOf(activity.findViewById(R.id.advanced_recycler_view)) >= topOf(strip(activity)) + strip(activity).height)
        }
    }

    @Test
    fun payingTheLastOpenDebtTakesTheStripAway() {
        val debt = debts.insertDebt(DebtType.DEBT, cash, 3000L, listOf(ann))

        openTransactions(ann) { activity ->
            debts.pay(debt, DebtType.DEBT, cash, 1000L)
            awaitScreen { linesIn(activity).first() == "You owe € 20.00" }
            assertEquals(listOf("You owe € 20.00", "All wallets"), linesIn(activity))

            debts.pay(debt, DebtType.DEBT, cash, 2000L)
            awaitScreen { !strip(activity).isShown }
            assertEquals(emptyList<String>(), linesIn(activity))
        }
    }

    @Test
    fun aTapOpensThePersonOnCreditUnlessYouOweThemInSomeCurrency() {
        debts.insertDebt(DebtType.CREDIT, cash, 3000L, listOf(ann))
        openTransactions(ann) { activity -> assertEquals(ann to DebtType.CREDIT, tapStrip(activity)) }

        val dollars = debts.ledger.insertWallet("Dollars", "USD")
        debts.insertDebt(DebtType.DEBT, dollars, 100L, listOf(ann))
        openTransactions(ann) { activity -> assertEquals(ann to DebtType.DEBT, tapStrip(activity)) }
    }

    @Test
    fun evenOpensOnCredit() {
        debts.insertDebt(DebtType.CREDIT, cash, 3000L, listOf(ann))
        debts.insertDebt(DebtType.DEBT, cash, 3000L, listOf(ann))

        openTransactions(ann) { activity -> assertEquals(ann to DebtType.CREDIT, tapStrip(activity)) }
    }

    @Test
    fun onThePersonPageTheStripFollowsThePersonShown() {
        val bob = debts.ledger.insertPerson("Bob")
        debts.insertDebt(DebtType.CREDIT, cash, 3000L, listOf(ann))
        debts.insertDebt(DebtType.DEBT, cash, 500L, listOf(bob))

        openPersonPage { activity, page ->
            page.showItemId(ann)
            awaitLoaders(page)
            assertEquals(listOf("Owes you € 30.00", "All wallets"), linesIn(activity))

            TestDatabases.hold(context)
            try {
                page.showItemId(bob)
                idleMainLooper()
                assertEquals(View.GONE, strip(activity).visibility)
            } finally {
                TestDatabases.release(context)
            }
            awaitLoaders(page)
            assertEquals(listOf("You owe € 5.00", "All wallets"), linesIn(activity))
            assertEquals(bob to DebtType.DEBT, tapStrip(activity))

            debts.ledger.resolver.delete(ContentUris.withAppendedId(DataContentProvider.CONTENT_PEOPLE, bob), null, null)
            page.showItemId(0L)
            awaitLoaders(page)
            assertEquals(emptyList<String>(), linesIn(activity))
        }
    }

    @Test
    fun onThePersonPageTheStripIsAboveTheNote() {
        debts.ledger.resolver.update(ContentUris.withAppendedId(DataContentProvider.CONTENT_PEOPLE, ann), ContentValues().apply {
            put(Contract.Person.NAME, "Ann")
            put(Contract.Person.ICON, DeletedLedger.ICON)
            put(Contract.Person.NOTE, "Neighbor")
        }, null, null)
        debts.insertDebt(DebtType.CREDIT, cash, 3000L, listOf(ann))

        openPersonPage { activity, page ->
            page.showItemId(ann)
            awaitLoaders(page)
            assertEquals(listOf("Owes you € 30.00", "All wallets", "Neighbor"),
                    textsUnder(activity.findViewById(R.id.secondary_panel_layout)))
        }
    }

    @Test
    fun theOtherFilteredListsKeepTheListDirectlyInThePanel() {
        val debt = debts.insertDebt(DebtType.CREDIT, cash, 3000L, listOf(ann))
        for ((extra, id) in listOf(TransactionListActivity.DEBT_ID to debt, TransactionListActivity.PLACE_ID to 1L,
                TransactionListActivity.EVENT_ID to 1L)) {
            openTransactions(Intent(context, TransactionListActivity::class.java).putExtra(extra, id)) { activity ->
                assertNull(activity.findViewById(R.id.person_balance_layout))
                assertEquals(R.id.primary_panel_body_container_frame_layout,
                        (activity.findViewById<View>(R.id.advanced_recycler_view).parent as View).id)
            }
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-port", fontScale = 2.0f)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun atTheLargestFontTheLinesWrapAndNoneIsCutOff() {
        debts.insertDebt(DebtType.CREDIT, cash, 500000000L, listOf(ann))
        debts.insertDebt(DebtType.DEBT, cash, 2000L, listOf(ann))

        openTransactions(ann) { activity ->
            val strip = strip(activity)
            val lines = lineViewsIn(activity)
            val lineCounts = lines.map { text ->
                assertTrue("\"${text.text}\" is cut", text.layout.height <= text.height - text.paddingTop - text.paddingBottom)
                text.lineCount
            }
            assertTrue("$lineCounts", lineCounts[1] > 1)
            assertTrue((lines.last().parent as View).bottom <= strip.height - strip.paddingBottom)
            assertTrue(lines.last().bottom <= (lines.last().parent as View).height)
            assertArrowIsAtTheEnd(activity)
            assertTrue(activity.findViewById<View>(R.id.advanced_recycler_view).height > 0)
        }
    }

    @Test
    @Config(qualifiers = "w568dp-h320dp-land", fontScale = 2.0f)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun aStripTallerThanThePanelScrollsToItsLastLine() {
        for (currency in listOf("EUR", "USD", "GBP", "JPY")) {
            val wallet = debts.ledger.insertWallet(currency, currency)
            debts.insertDebt(DebtType.CREDIT, wallet, 5000L, listOf(ann))
            debts.insertDebt(DebtType.DEBT, wallet, 2000L, listOf(ann))
        }

        openTransactions(ann) { activity ->
            val strip = strip(activity)
            val window = strip.parent as View
            assertTrue("strip ${strip.height} in ${window.height}", strip.height > window.height)
            assertTrue(window.canScrollVertically(1))
            window.scrollTo(0, strip.height - window.height)
            val visible = Rect()
            val last = lineViewsIn(activity).last()
            assertTrue(last.getLocalVisibleRect(visible))
            assertEquals(last.height, visible.height())
        }
    }

    @Test
    @Config(qualifiers = "ar-ldrtl")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun rightToLeftTheLinesStartFromTheRight() {
        debts.insertDebt(DebtType.DEBT, cash, 1500L, listOf(ann))

        openTransactions(ann) { activity ->
            val net = activity.findViewById<TextView>(R.id.person_balance_net_text_view)
            assertEquals(net.width.toFloat(), net.layout.getLineRight(0), 1f)
            assertArrowIsAtTheEnd(activity)
            assertTrue(arrow(activity).drawable.isAutoMirrored)
        }
    }

    @Test
    fun anArrowAtTheEndOfTheStripShowsThatItOpens() {
        debts.insertDebt(DebtType.DEBT, cash, 1500L, listOf(ann))

        openTransactions(ann) { activity ->
            assertTrue(arrow(activity).isShown)
            assertEquals(R.drawable.ic_chevron_right_black_24dp, shadowOf(arrow(activity).drawable).createdFromResId)
            assertArrowIsAtTheEnd(activity)
        }
    }

    @Test
    @Config(fontScale = 0.8f)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun theStripIsATouchTargetTallEnoughForAFingerAtTheSmallestFont() {
        debts.insertDebt(DebtType.DEBT, cash, 1500L, listOf(ann))

        openTransactions(ann) { activity ->
            assertTrue(strip(activity).height >= 48 * activity.resources.displayMetrics.density)
        }
    }

    @Test
    @Config(qualifiers = "w832dp-h384dp-land")
    fun onAPhoneOnItsSideTheStripStaysClearOfTheNavigationBar() {
        debts.insertDebt(DebtType.DEBT, cash, 1500L, listOf(ann))

        openTransactions(ann) { activity ->
            val strip = strip(activity)
            val padding = strip.paddingRight
            ViewCompat.dispatchApplyWindowInsets(strip, WindowInsetsCompat.Builder()
                    .setInsets(WindowInsetsCompat.Type.systemBars(), Insets.of(0, 0, 90, 0))
                    .build())
            assertEquals(padding + 90, strip.paddingRight)
        }
    }

    @Test
    fun theLinesTakeTheTextColorsOfEachTheme() {
        debts.insertDebt(DebtType.CREDIT, cash, 5000L, listOf(ann))
        debts.insertDebt(DebtType.DEBT, cash, 2000L, listOf(ann))
        val stored = ThemeEngine.getTheme().mode
        try {
            for (mode in ThemeEngine.Mode.values()) {
                ThemeEngine.setMode(mode)
                openTransactions(ann) { activity ->
                    val theme = ThemeEngine.getTheme()
                    assertEquals(listOf(theme.textColorPrimary, theme.textColorSecondary, theme.textColorSecondary),
                            lineViewsIn(activity).map { it.currentTextColor })
                    assertEquals(PorterDuffColorFilter(theme.getBestIconColor(theme.colorWindowForeground), PorterDuff.Mode.SRC_IN),
                            arrow(activity).colorFilter)
                }
            }
        } finally {
            ThemeEngine.setMode(stored)
        }
    }

    private fun linesOf(person: Long): List<String> {
        var lines = emptyList<String>()
        openTransactions(person) { activity -> lines = linesIn(activity) }
        return lines
    }

    private fun openTransactions(person: Long, check: (FragmentActivity) -> Unit) {
        openTransactions(Intent(context, TransactionListActivity::class.java)
                .putExtra(TransactionListActivity.PERSON_ID, person), check)
    }

    private fun openTransactions(intent: Intent, check: (FragmentActivity) -> Unit) {
        ActivityScenario.launch<TransactionListActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                activity.supportFragmentManager.executePendingTransactions()
                awaitLoaders(activity.supportFragmentManager.fragments.single())
                check(activity)
            }
        }
    }

    private fun openPersonPage(check: (FragmentActivity, PersonItemFragment) -> Unit) {
        ActivityScenario.launch(BackupListActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val page = PersonItemFragment()
                activity.supportFragmentManager.beginTransaction()
                        .add(android.R.id.content, page)
                        .commitNow()
                check(activity, page)
            }
        }
    }

    private fun awaitLoaders(fragment: Fragment) {
        awaitScreen { !LoaderManager.getInstance(fragment).hasRunningLoaders() }
        assertFalse("a load is still running", LoaderManager.getInstance(fragment).hasRunningLoaders())
    }

    private fun awaitScreen(reached: () -> Boolean) {
        for (i in 0 until 200) {
            idleMainLooper()
            if (reached()) {
                break
            }
            Thread.sleep(25)
        }
        idleMainLooper()
    }

    private fun strip(activity: FragmentActivity): ViewGroup = activity.findViewById(R.id.person_balance_layout)

    private fun arrow(activity: FragmentActivity): ImageView = activity.findViewById(R.id.person_balance_open_image_view)

    private fun lineViewsIn(activity: FragmentActivity): List<TextView> {
        val lines = activity.findViewById<ViewGroup>(R.id.person_balance_lines_layout)
        return (0 until lines.childCount).map { lines.getChildAt(it) as TextView }
    }

    private fun assertArrowIsAtTheEnd(activity: FragmentActivity) {
        val strip = strip(activity)
        val arrow = arrow(activity)
        val lines = activity.findViewById<View>(R.id.person_balance_lines_layout)
        assertTrue(arrow.width > 0)
        if (strip.layoutDirection == View.LAYOUT_DIRECTION_RTL) {
            assertEquals(strip.paddingLeft, arrow.left)
            assertTrue(lines.left > arrow.right)
        } else {
            assertEquals(strip.width - strip.paddingRight, arrow.right)
            assertTrue(lines.right < arrow.left)
        }
    }

    private fun topOf(view: View): Int = IntArray(2).also { view.getLocationInWindow(it) }[1]

    private fun linesIn(activity: FragmentActivity): List<String> = textsUnder(strip(activity))

    private fun textsUnder(view: View): List<String> = when {
        !view.isShown -> emptyList()
        view is TextView -> listOf(view.text.toString())
        view is ViewGroup -> (0 until view.childCount).flatMap { textsUnder(view.getChildAt(it)) }
        else -> emptyList()
    }

    private fun nodeOf(view: View): AccessibilityNodeInfoCompat {
        val node = AccessibilityNodeInfoCompat.obtain()
        ViewCompat.onInitializeAccessibilityNodeInfo(view, node)
        return node
    }

    private fun tapStrip(activity: FragmentActivity): Pair<Long, DebtType> {
        strip(activity).performClick()
        val intent = shadowOf(activity).nextStartedActivity
        assertEquals(DebtListActivity::class.java.name, intent.component!!.className)
        return intent.getLongExtra(DebtListActivity.PERSON_ID, 0L) to
                intent.getSerializableExtra(DebtListActivity.DEBT_TYPE) as DebtType
    }
}
