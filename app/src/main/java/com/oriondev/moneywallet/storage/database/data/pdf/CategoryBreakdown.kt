package com.oriondev.moneywallet.storage.database.data.pdf

class CategoryLine(val id: Long, val name: String, val money: Long)

class ParentCategory(val id: Long, val name: String, val money: Long, val share: Double, val barFraction: Float,
                     val lines: List<CategoryLine>)

class CategorySection(val incoming: Boolean, val total: Long, val parents: List<ParentCategory>)

class CurrencyCategories(val currency: String, val sections: List<CategorySection>)

object CategoryBreakdown {

    const val MIN_BAR_FRACTION = 0.02f

    private val LARGEST_FIRST = compareByDescending<CategoryLine> { it.money }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            .thenBy { it.id }

    fun build(amounts: List<TransactionAmount>, parentNames: Map<Long, String>): List<CurrencyCategories> {
        return amounts.filter { it.counted && !it.transfer }.groupBy { it.currency }.toSortedMap().map { (currency, rows) ->
            CurrencyCategories(currency, listOf(false, true).mapNotNull { incoming ->
                section(incoming, rows.filter { it.incoming == incoming }, parentNames)
            })
        }
    }

    private fun section(incoming: Boolean, rows: List<TransactionAmount>, parentNames: Map<Long, String>): CategorySection? {
        if (rows.isEmpty()) {
            return null
        }
        val total = rows.sumOf { it.money }
        val groups = rows.groupBy { topLevelId(it, parentNames) }.map { (id, members) ->
            CategoryLine(id, parentNames[id] ?: members.first().categoryName, members.sumOf { it.money }) to members
        }.sortedWith(compareBy(LARGEST_FIRST) { it.first })
        val largest = groups.maxOf { it.first.money }
        return CategorySection(incoming, total, groups.map { (parent, members) ->
            ParentCategory(parent.id, parent.name, parent.money, share(parent.money, total),
                    barFraction(parent.money, largest), lines(parent, members))
        })
    }

    private fun topLevelId(row: TransactionAmount, parentNames: Map<Long, String>): Long {
        val parent = row.parentCategoryId
        return if (parent != null && parentNames.containsKey(parent)) parent else row.categoryId
    }

    private fun lines(parent: CategoryLine, members: List<TransactionAmount>): List<CategoryLine> {
        val (direct, children) = members.partition { it.categoryId == parent.id }
        if (children.isEmpty()) {
            return emptyList()
        }
        val childLines = children.groupBy { it.categoryId }.map { (id, rows) ->
            CategoryLine(id, rows.first().categoryName, rows.sumOf { it.money })
        }.sortedWith(LARGEST_FIRST)
        return if (direct.isEmpty()) childLines else listOf(CategoryLine(parent.id, parent.name, direct.sumOf { it.money })) + childLines
    }

    private fun share(money: Long, total: Long): Double {
        return if (total == 0L) 0.0 else money.toDouble() / total
    }

    private fun barFraction(money: Long, largest: Long): Float {
        if (money <= 0L || largest <= 0L) {
            return 0f
        }
        return maxOf(money.toFloat() / largest, MIN_BAR_FRACTION)
    }
}
