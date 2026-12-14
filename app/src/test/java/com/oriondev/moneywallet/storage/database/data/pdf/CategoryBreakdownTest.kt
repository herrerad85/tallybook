package com.oriondev.moneywallet.storage.database.data.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryBreakdownTest {

    private fun row(category: Long, name: String, money: Long, parent: Long? = null, incoming: Boolean = false,
                    currency: String = "EUR", counted: Boolean = true, transfer: Boolean = false): TransactionAmount {
        return TransactionAmount(currency, money, incoming, transfer, counted, category, parent, name)
    }

    private fun expenses(amounts: List<TransactionAmount>, names: Map<Long, String>): CategorySection {
        return CategoryBreakdown.build(amounts, names).single().sections.single { !it.incoming }
    }

    private fun lines(parent: ParentCategory): List<Triple<Long, String, Long>> {
        return parent.lines.map { Triple(it.id, it.name, it.money) }
    }

    @Test
    fun parentsAndChildrenGoLargestFirstAndTheDirectMoneyLeadsItsParent() {
        val names = mapOf(1L to "Home", 2L to "Travel", 3L to "Food")
        val section = expenses(listOf(row(1L, "Home", 100L), row(11L, "Rent", 1500L, 1L), row(12L, "Power", 900L, 1L),
                row(21L, "Train", 300L, 2L), row(3L, "Food", 2000L), row(12L, "Power", 50L, 1L)), names)

        assertEquals(listOf(1L, 3L, 2L), section.parents.map { it.id })
        assertEquals(listOf("Home", "Food", "Travel"), section.parents.map { it.name })
        assertEquals(listOf(2550L, 2000L, 300L), section.parents.map { it.money })
        assertEquals(listOf(Triple(1L, "Home", 100L), Triple(11L, "Rent", 1500L), Triple(12L, "Power", 950L)),
                lines(section.parents[0]))
        assertEquals(listOf(Triple(21L, "Train", 300L)), lines(section.parents[2]))
        assertTrue(section.parents[1].lines.isEmpty())
        assertEquals(4850L, section.total)
    }

    @Test
    fun equalAmountsAreOrderedByNameIgnoringCaseThenById() {
        val names = mapOf(5L to "beta", 7L to "Alpha", 6L to "alpha", 8L to "Gamma")
        val section = expenses(listOf(row(5L, "beta", 100L), row(7L, "Alpha", 100L), row(6L, "alpha", 100L),
                row(81L, "delta", 40L, 8L), row(83L, "Charlie", 40L, 8L), row(82L, "charlie", 40L, 8L)), names)

        assertEquals(listOf(8L, 6L, 7L, 5L), section.parents.map { it.id })
        assertEquals(listOf(82L, 83L, 81L), section.parents[0].lines.map { it.id })
    }

    @Test
    fun aRowWhoseParentIsNotATopCategoryCountsAsItsOwnTopCategory() {
        val names = mapOf(1L to "Home")
        val section = expenses(listOf(row(31L, "Lost child", 400L, 99L), row(11L, "Rent", 100L, 1L)), names)

        assertEquals(listOf(31L, 1L), section.parents.map { it.id })
        assertEquals(listOf("Lost child", "Home"), section.parents.map { it.name })
        assertTrue(section.parents[0].lines.isEmpty())
        assertEquals(500L, section.total)
    }

    @Test
    fun theShareIsTheAmountOverItsOwnSectionAndTheLargestParentFillsTheBar() {
        val names = mapOf(1L to "Pay", 2L to "Gift", 3L to "Interest", 4L to "Rent")
        val currency = CategoryBreakdown.build(listOf(row(1L, "Pay", 600L, incoming = true), row(2L, "Gift", 300L, incoming = true),
                row(3L, "Interest", 100L, incoming = true), row(4L, "Rent", 1000L)), names).single()
        val incomes = currency.sections.single { it.incoming }

        assertEquals(listOf(0.6, 0.3, 0.1), incomes.parents.map { it.share })
        assertEquals(1f, incomes.parents[0].barFraction, 0f)
        assertEquals(0.5f, incomes.parents[1].barFraction, 0.0001f)
        assertEquals(1f / 6f, incomes.parents[2].barFraction, 0.0001f)
        assertEquals(listOf(1.0), currency.sections.single { !it.incoming }.parents.map { it.share })
    }

    @Test
    fun aTinyAmountStillGetsAVisibleBar() {
        val names = mapOf(1L to "Large", 2L to "Tiny")
        val section = expenses(listOf(row(1L, "Large", 1000000000L), row(2L, "Tiny", 1L)), names)

        assertEquals(1f, section.parents[0].barFraction, 0f)
        assertTrue(section.parents[1].barFraction > 0f)
        assertTrue(section.parents[1].barFraction >= CategoryBreakdown.MIN_BAR_FRACTION)
    }

    @Test
    fun transfersAndRowsLeftOutOfTheTotalsAreInNoSectionAndTheTotalsMatch() {
        val names = mapOf(1L to "Food", 2L to "Transfer", 3L to "Fee", 4L to "Pay")
        val amounts = listOf(row(1L, "Food", 300L), row(1L, "Food", 700L, counted = false),
                row(2L, "Transfer", 5000L, transfer = true), row(2L, "Transfer", 5000L, incoming = true, transfer = true),
                row(3L, "Fee", 20L), row(4L, "Pay", 900L, incoming = true), row(4L, "Pay", 80L, incoming = true, counted = false))

        val breakdown = CategoryBreakdown.build(amounts, names).single()
        val totals = ReportTotals.sum(amounts).single()

        val expenses = breakdown.sections.single { !it.incoming }
        val incomes = breakdown.sections.single { it.incoming }
        assertEquals(totals.expenses, expenses.total)
        assertEquals(totals.incomes, incomes.total)
        assertEquals(listOf(1L to 300L, 3L to 20L), expenses.parents.map { it.id to it.money })
        assertEquals(listOf(4L to 900L), incomes.parents.map { it.id to it.money })
    }

    @Test
    fun currenciesAreSortedByCodeAndADirectionWithoutRowsHasNoSection() {
        val names = mapOf(1L to "Food", 4L to "Pay")
        val breakdown = CategoryBreakdown.build(listOf(row(4L, "Pay", 900L, incoming = true, currency = "JPY"),
                row(1L, "Food", 300L), row(4L, "Pay", 50L, incoming = true)), names)

        assertEquals(listOf("EUR", "JPY"), breakdown.map { it.currency })
        assertEquals(listOf(false, true), breakdown[0].sections.map { it.incoming })
        assertEquals(listOf(true), breakdown[1].sections.map { it.incoming })
    }
}
