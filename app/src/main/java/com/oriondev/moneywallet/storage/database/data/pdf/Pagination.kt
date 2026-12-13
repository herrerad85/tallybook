package com.oriondev.moneywallet.storage.database.data.pdf

class RowPart(val row: Int, val top: Float, val bottom: Float)

object Pagination {

    fun paginate(headerHeight: Float, rowLineBottoms: List<List<Float>>, rowPadding: Float,
                 pageHeight: Float): List<List<RowPart>> {
        val capacity = pageHeight - headerHeight
        val pages = ArrayList<List<RowPart>>()
        var page = ArrayList<RowPart>()
        var used = 0f
        rowLineBottoms.forEachIndexed { row, lineBottoms ->
            val height = lineBottoms.lastOrNull() ?: 0f
            if (page.isNotEmpty() && used + height + rowPadding > capacity) {
                pages.add(page)
                page = ArrayList()
                used = 0f
            }
            var top = 0f
            do {
                val space = capacity - used - rowPadding
                val bottom = lineBottoms.lastOrNull { it > top && it - top <= space }
                        ?: lineBottoms.firstOrNull { it > top }
                        ?: height
                page.add(RowPart(row, top, bottom))
                used += bottom - top + rowPadding
                top = bottom
                if (top < height) {
                    pages.add(page)
                    page = ArrayList()
                    used = 0f
                }
            } while (top < height)
        }
        if (page.isNotEmpty() || pages.isEmpty()) {
            pages.add(page)
        }
        return pages
    }
}
