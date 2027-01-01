package com.oriondev.moneywallet.ui.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.TextView

import androidx.appcompat.widget.Toolbar
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.viewpager.widget.ViewPager

import com.google.android.material.navigation.NavigationView
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract.DebtType
import com.oriondev.moneywallet.storage.database.DebtLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.adapter.recycler.DebtCursorAdapter
import com.oriondev.moneywallet.ui.fragment.base.DeletedItemScreen.idleMainLooper
import com.oriondev.moneywallet.ui.fragment.multipanel.DebtMultiPanelViewPagerFragment
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class DebtListActivityTest {

    private lateinit var context: Context
    private lateinit var debts: DebtLedger
    private var cash = 0L
    private var bank = 0L
    private var ann = 0L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(context)
        TestDatabases.useFreshDatabase(context)
        PreferenceManager.setCurrentWallet(context, PreferenceManager.TOTAL_WALLET_ID)
        PreferenceManager.setDebtFinishedOnlyEnabled(false)
        debts = DebtLedger(context)
        cash = debts.ledger.insertWallet("Cash", "EUR")
        bank = debts.ledger.insertWallet("Bank", "EUR")
        debts.ledger.database().execSQL("UPDATE wallets SET wallet_count_in_total = 0 WHERE wallet_id = $bank")
        ann = debts.ledger.insertPerson("Ann")
        val others = (2..11).map { debts.ledger.insertPerson("Person $it") }
        debts.insertDebt(DebtType.DEBT, cash, 1000L, listOf(ann), "Ann cash")
        debts.insertDebt(DebtType.DEBT, bank, 2000L, listOf(ann), "Ann bank")
        debts.insertDebt(DebtType.DEBT, cash, 3000L, listOf(ann), "Ann archived", true)
        debts.insertDebt(DebtType.DEBT, cash, 4000L, others, "Others cash")
        debts.insertDebt(DebtType.CREDIT, cash, 5000L, listOf(ann), "Ann lent")
        debts.insertDebt(DebtType.CREDIT, cash, 6000L, others, "Others lent")
    }

    @After
    fun tearDown() {
        PreferenceManager.setDebtFinishedOnlyEnabled(false)
    }

    @Test
    fun thePersonsDebtsFromEveryWalletAreListedWhateverTheWalletAndTheFinishedOnlySetting() {
        val expected = listOf("To pay:", "Ann bank", "Ann cash", "Archived", "Ann archived")
        openPerson(DebtType.DEBT) { activity -> assertEquals(expected, sortedRowsOn(activity, 0, 5)) }

        PreferenceManager.setCurrentWallet(context, cash)
        PreferenceManager.setDebtFinishedOnlyEnabled(true)

        openPerson(DebtType.DEBT) { activity ->
            assertEquals(expected, sortedRowsOn(activity, 0, 5))
            assertEquals(listOf("To receive:", "Ann lent"), rowsOn(activity, 1, 2))
        }
    }

    @Test
    fun anEmptyTabOfAPersonSaysThereIsNoDebtEvenWithFinishedOnlySet() {
        PreferenceManager.setDebtFinishedOnlyEnabled(true)
        val bob = debts.ledger.insertPerson("Bob")

        open(intent(bob, DebtType.DEBT)) { activity ->
            val empty = pageOf(activity, 0).getTextView()!!
            await { empty.visibility == View.VISIBLE }
            assertEquals(View.VISIBLE, empty.visibility)
            assertEquals(context.getString(R.string.message_no_debt_found), empty.text.toString())
        }
    }

    @Test
    fun switchingTheWalletLeavesThePersonsListAndSubtitleAlone() {
        openPerson(DebtType.DEBT) { activity ->
            val rows = sortedRowsOn(activity, 0, 5)
            TestDatabases.hold(context)
            try {
                PreferenceManager.setCurrentWallet(context, cash, "Cash")
                idleMainLooper()
                assertEquals(View.VISIBLE, pageOf(activity, 0).getRecyclerView()!!.visibility)
            } finally {
                TestDatabases.release(context)
            }
            assertEquals(rows, sortedRowsOn(activity, 0, 5))
            assertEquals("All wallets", toolbar(activity).subtitle.toString())
        }
    }

    @Test
    fun theScreenOfAPersonIsTitledWithTheirNameSaysAllWalletsAndHasNoFinishedOnlyItem() {
        PreferenceManager.setCurrentWallet(context, cash)

        openPerson(DebtType.DEBT) { activity ->
            assertEquals("Ann", titleOf(activity))
            assertEquals("All wallets", toolbar(activity).subtitle.toString())
            assertEquals(0, toolbar(activity).menu.size())
        }
    }

    @Test
    fun theScreenOpensOnTheTabAskedFor() {
        openPerson(DebtType.DEBT) { activity -> assertEquals(0, pager(activity).currentItem) }
        openPerson(DebtType.CREDIT) { activity -> assertEquals(1, pager(activity).currentItem) }
    }

    @Test
    fun aRotationKeepsThePersonAndTheTabMovedTo() {
        for ((openedOn, movedTo) in listOf(DebtType.CREDIT to 0, DebtType.DEBT to 1)) {
            ActivityScenario.launch<DebtListActivity>(intent(ann, openedOn)).use { scenario ->
                scenario.onActivity { activity ->
                    idleMainLooper()
                    pager(activity).currentItem = movedTo
                    idleMainLooper()
                }
                scenario.recreate()
                scenario.onActivity { activity ->
                    idleMainLooper()
                    assertEquals(movedTo, pager(activity).currentItem)
                    assertEquals("Ann", titleOf(activity))
                    assertEquals(listOf("To receive:", "Ann lent"), rowsOn(activity, 1, 2))
                }
            }
        }
    }

    @Test
    fun aNewProcessKeepsThePersonAndTheTabMovedTo() {
        val controller = Robolectric.buildActivity(DebtListActivity::class.java, intent(ann, DebtType.DEBT)).setup()
        idleMainLooper()
        pager(controller.get()).currentItem = 1
        idleMainLooper()
        val state = Bundle()
        controller.pause().saveInstanceState(state).stop().destroy()

        val restored = Robolectric.buildActivity(DebtListActivity::class.java, intent(ann, DebtType.DEBT)).setup(state)
        idleMainLooper()
        assertEquals(1, pager(restored.get()).currentItem)
        assertEquals(listOf("To receive:", "Ann lent"), rowsOn(restored.get(), 1, 2))
        assertEquals("Ann", titleOf(restored.get()))
        assertEquals("All wallets", toolbar(restored.get()).subtitle.toString())
        restored.pause().stop().destroy()
    }

    @Test
    fun aTapOnACardOpensTheDebtThereAndNotOnADebtsScreenUnderneath() {
        ActivityScenario.launch(MainActivity::class.java).use { underneath ->
            underneath.onActivity { activity -> openDebts(activity) }
            underneath.moveToState(Lifecycle.State.CREATED)
            openPerson(DebtType.CREDIT) { activity ->
                assertFalse(activity.findViewById<View>(R.id.secondary_panel_frame_layout).isShown)
                rowsOn(activity, 1, 2)
                val list = pageOf(activity, 1).getRecyclerView()!!
                list.findViewHolderForAdapterPosition(1)!!.itemView.performClick()
                idleMainLooper()
                assertTrue(activity.findViewById<View>(R.id.secondary_panel_frame_layout).isShown)
            }
            underneath.onActivity { activity ->
                assertEquals(View.GONE, activity.findViewById<View>(R.id.secondary_panel_frame_layout).visibility)
            }
        }
    }

    @Test
    fun theAddButtonHandsThePersonToTheEditor() {
        openPerson(DebtType.CREDIT) { activity ->
            activity.findViewById<View>(R.id.floating_action_button).performClick()
            val started = shadowOf(activity).nextStartedActivity
            assertEquals(NewEditDebtActivity::class.java.name, started.component!!.className)
            assertEquals(ann, started.getLongExtra(NewEditDebtActivity.PERSON_ID, 0L))
            assertEquals(DebtType.CREDIT, started.getSerializableExtra(NewEditDebtActivity.TYPE))
        }
    }

    @Test
    fun withoutAPersonTheDebtsScreenFollowsTheWalletAndTheFinishedOnlySetting() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                openDebts(activity)
                assertEquals(0, pager(activity).currentItem)
                assertEquals("Debts", toolbar(activity).title.toString())
                assertEquals("Total", toolbar(activity).subtitle.toString())
                assertEquals(listOf("To pay:", "Ann cash", "Others cash", "Archived", "Ann archived"),
                        sortedRowsOn(activity, 0, 5))

                PreferenceManager.setCurrentWallet(context, bank, "Bank")
                assertEquals(listOf("To pay:", "Ann bank"), rowsOn(activity, 0, 2))
                assertEquals("Bank", toolbar(activity).subtitle.toString())

                PreferenceManager.setCurrentWallet(context, cash, "Cash")
                assertEquals(5, rowsOn(activity, 0, 5).size)
                val finishedOnly = toolbar(activity).menu.findItem(R.id.action_show_finished_debts_only)
                assertFalse(finishedOnly.isChecked)
                toolbar(activity).menu.performIdentifierAction(R.id.action_show_finished_debts_only, 0)
                assertTrue(finishedOnly.isChecked)
                assertEquals(listOf("Archived", "Ann archived"), rowsOn(activity, 0, 2))

                activity.findViewById<View>(R.id.floating_action_button).performClick()
                val started = shadowOf(activity).nextStartedActivity
                assertEquals(NewEditDebtActivity::class.java.name, started.component!!.className)
                assertFalse(started.hasExtra(NewEditDebtActivity.PERSON_ID))
            }
        }
    }

    private fun intent(person: Long, type: DebtType): Intent = Intent(context, DebtListActivity::class.java)
            .putExtra(DebtListActivity.PERSON_ID, person)
            .putExtra(DebtListActivity.DEBT_TYPE, type)

    private fun openPerson(type: DebtType, check: (FragmentActivity) -> Unit) = open(intent(ann, type), check)

    private fun open(intent: Intent, check: (FragmentActivity) -> Unit) {
        ActivityScenario.launch<DebtListActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                idleMainLooper()
                check(activity)
            }
        }
    }

    private fun openDebts(activity: MainActivity) {
        val menu = activity.findViewById<NavigationView>(R.id.navigation_view).menu
        for (i in 0 until menu.size()) {
            if (activity.getString(R.string.menu_debt) == menu.getItem(i).title.toString()) {
                activity.onNavigationItemSelected(menu.getItem(i))
            }
        }
        activity.supportFragmentManager.executePendingTransactions()
        idleMainLooper()
        assertTrue(activity.supportFragmentManager.findFragmentById(R.id.fragment_container) is DebtMultiPanelViewPagerFragment)
    }

    private fun toolbar(activity: FragmentActivity): Toolbar = activity.findViewById(R.id.primary_toolbar)

    private fun titleOf(activity: FragmentActivity): String {
        await { toolbar(activity).title.toString() != activity.getString(R.string.menu_debt) }
        return toolbar(activity).title.toString()
    }

    private fun pager(activity: FragmentActivity): ViewPager = activity.findViewById(R.id.view_pager)

    private fun pageOf(activity: FragmentActivity, position: Int): AdvancedRecyclerView =
            activity.supportFragmentManager.fragments.single { it is DebtMultiPanelViewPagerFragment }.childFragmentManager
                    .findFragmentByTag("android:switcher:" + R.id.view_pager + ":" + position)!!.requireView() as AdvancedRecyclerView

    private fun sortedRowsOn(activity: FragmentActivity, position: Int, count: Int): List<String> {
        val rows = rowsOn(activity, position, count)
        return rows.take(1) + rows.subList(1, 3).sorted() + rows.drop(3)
    }

    private fun rowsOn(activity: FragmentActivity, position: Int, count: Int): List<String> {
        val list = pageOf(activity, position).getRecyclerView()!!
        await { list.visibility == View.VISIBLE && list.adapter!!.itemCount == count }
        list.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(6000, View.MeasureSpec.EXACTLY))
        list.layout(0, 0, 1080, 6000)
        return (0 until list.adapter!!.itemCount).map { firstTextIn(list, it) }
    }

    private fun firstTextIn(list: RecyclerView, position: Int): String {
        val holder = list.findViewHolderForAdapterPosition(position)!!
        val id = if (holder is DebtCursorAdapter.HeaderViewHolder) R.id.left_text_view else R.id.primary_text_view
        return holder.itemView.findViewById<TextView>(id).text.toString()
    }

    private fun await(reached: () -> Boolean) {
        for (i in 0 until 200) {
            idleMainLooper()
            if (reached()) {
                break
            }
            Thread.sleep(25)
        }
    }
}
