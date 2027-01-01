package com.oriondev.moneywallet.model

import android.content.Context

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.storage.database.Contract.DebtType
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.database.DebtLedger
import com.oriondev.moneywallet.storage.database.TestDatabases
import com.oriondev.moneywallet.storage.preference.PreferenceManager

import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PersonBalanceTest {

    private lateinit var debts: DebtLedger
    private var cash = 0L
    private var travel = 0L
    private var ann = 0L

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        PreferenceManager.initialize(context)
        TestDatabases.useFreshDatabase(context)
        debts = DebtLedger(context)
        cash = debts.ledger.insertWallet("Cash", "EUR")
        travel = debts.ledger.insertWallet("Travel", "USD")
        ann = debts.ledger.insertPerson("Ann")
    }

    @Test
    fun whatIsLeftOnACreditIsReceivedAndWhatIsLeftOnADebtIsPaid() {
        val credit = debts.insertDebt(DebtType.CREDIT, cash, 7000L, listOf(ann))
        debts.pay(credit, DebtType.CREDIT, cash, 3000L)
        debts.lendMore(credit, cash, 1000L)
        val debt = debts.insertDebt(DebtType.DEBT, cash, 2500L, listOf(ann))
        debts.pay(debt, DebtType.DEBT, cash, 500L)

        val balance = readBalance()

        assertEquals(mapOf("EUR" to 5000L), balance.toReceive.currencyMoneys)
        assertEquals(mapOf("EUR" to 2000L), balance.toPay.currencyMoneys)
        assertEquals(mapOf("EUR" to 3000L), balance.net.currencyMoneys)
    }

    @Test
    fun anOverpaidDebtCountsAsZeroAndTakesNothingOffTheOthers() {
        val overpaid = debts.insertDebt(DebtType.DEBT, cash, 1000L, listOf(ann))
        debts.pay(overpaid, DebtType.DEBT, cash, 4000L)
        debts.insertDebt(DebtType.DEBT, cash, 1500L, listOf(ann))

        assertEquals(mapOf("EUR" to -1500L), readBalance().net.currencyMoneys)
    }

    @Test
    fun aDebtForNoMoneyLeavesNoCurrencyBehind() {
        debts.insertDebt(DebtType.DEBT, cash, 0L, listOf(ann))
        debts.insertDebt(DebtType.CREDIT, travel, 900L, listOf(ann))

        assertEquals(mapOf("USD" to 900L), readBalance().net.currencyMoneys)
    }

    @Test
    fun eachCurrencyIsNettedOnItsOwn() {
        debts.insertDebt(DebtType.CREDIT, cash, 3000L, listOf(ann))
        debts.insertDebt(DebtType.DEBT, travel, 1500L, listOf(ann))

        assertEquals(mapOf("EUR" to 3000L, "USD" to -1500L), readBalance().net.currencyMoneys)
    }

    private fun readBalance(): PersonBalance =
            debts.ledger.resolver.query(DataContentProvider.CONTENT_DEBTS, null, null, null, null)!!.use { PersonBalance(it) }
}
