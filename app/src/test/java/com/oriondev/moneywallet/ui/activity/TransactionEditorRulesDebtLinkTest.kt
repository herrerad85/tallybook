package com.oriondev.moneywallet.ui.activity

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionEditorRulesDebtLinkTest {

    private fun rules(type: Int = TransactionEditorRules.TYPE_STANDARD, debtId: Long? = null,
                      savingId: Long? = null, recurrent: Boolean = false,
                      heldToDebtCurrency: Boolean = false): TransactionEditorRules =
            TransactionEditorRules().apply {
                this.type = type
                this.debtId = debtId
                this.savingId = savingId
                setRecurrent(recurrent)
                this.isHeldToDebtCurrency = heldToDebtCurrency
            }

    @Test
    fun aPlainTransactionOffersTheDebtFieldWhenADebtCanBeLinked() {
        assertTrue(rules().offersDebtLink(false, true))
    }

    @Test
    fun aPlainTransactionHidesTheDebtFieldWhenNoDebtCanBeLinked() {
        assertFalse(rules().offersDebtLink(false, false))
    }

    @Test
    fun aPlainTransactionAlreadyLinkedOffersTheDebtFieldEvenWithNoOtherDebt() {
        assertTrue(rules(debtId = 7L).offersDebtLink(false, false))
    }

    @Test
    fun aTransactionSplitIntoPartsHidesTheDebtField() {
        assertFalse(rules().offersDebtLink(true, true))
        assertFalse(rules(debtId = 7L).offersDebtLink(true, true))
    }

    @Test
    fun aRowARecurrenceWroteHidesTheDebtField() {
        assertFalse(rules(recurrent = true).offersDebtLink(false, true))
    }

    @Test
    fun aSavingRowHidesTheDebtField() {
        assertFalse(rules(savingId = 3L).offersDebtLink(false, true))
        assertFalse(rules(type = TransactionEditorRules.TYPE_SAVING, savingId = 3L).offersDebtLink(false, true))
    }

    @Test
    fun aDebtRowHidesTheDebtField() {
        assertFalse(rules(type = TransactionEditorRules.TYPE_DEBT, debtId = 7L).offersDebtLink(false, true))
    }

    @Test
    fun aTransferLegHidesTheDebtField() {
        assertFalse(rules(type = TransactionEditorRules.TYPE_TRANSFER).offersDebtLink(false, true))
    }

    @Test
    fun aModelHidesTheDebtField() {
        assertFalse(rules(type = TransactionEditorRules.TYPE_MODEL).offersDebtLink(false, true))
    }

    @Test
    fun aPlainTransactionLinkedToADebtIsLimitedToTheDebtsCurrency() {
        assertTrue(rules(debtId = 7L).limitsWalletsToDebtCurrency())
    }

    @Test
    fun aPlainTransactionWithNoDebtIsNotLimited() {
        assertFalse(rules().limitsWalletsToDebtCurrency())
    }

    @Test
    fun aDebtPaymentIsStillLimitedAndADebtsMasterTransactionStillIsNot() {
        assertTrue(rules(type = TransactionEditorRules.TYPE_DEBT, debtId = 7L, heldToDebtCurrency = true)
                .limitsWalletsToDebtCurrency())
        assertFalse(rules(type = TransactionEditorRules.TYPE_DEBT, debtId = 7L, heldToDebtCurrency = false)
                .limitsWalletsToDebtCurrency())
    }

    @Test
    fun aSavingRowWithADebtIdIsNotLimited() {
        assertFalse(rules(type = TransactionEditorRules.TYPE_SAVING, debtId = 7L, savingId = 3L)
                .limitsWalletsToDebtCurrency())
    }
}
