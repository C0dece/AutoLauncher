package com.autolauncher.core.util

import com.autolauncher.core.model.WidgetPlacement

/**
 * Чистая математика сетки виджетов: проверка границ, коллизий и поиск свободного слота.
 */
object GridLayoutMath {

    fun isInsideGrid(col: Int, row: Int, colSpan: Int, rowSpan: Int, cols: Int, rows: Int): Boolean =
        colSpan >= 1 &&
            rowSpan >= 1 &&
            col >= 0 &&
            row >= 0 &&
            col + colSpan <= cols &&
            row + rowSpan <= rows

    fun overlaps(
        aCol: Int,
        aRow: Int,
        aColSpan: Int,
        aRowSpan: Int,
        bCol: Int,
        bRow: Int,
        bColSpan: Int,
        bRowSpan: Int,
    ): Boolean =
        aCol < bCol + bColSpan &&
            aCol + aColSpan > bCol &&
            aRow < bRow + bRowSpan &&
            aRow + aRowSpan > bRow

    fun hasCollision(
        placements: List<WidgetPlacement>,
        page: Int,
        col: Int,
        row: Int,
        colSpan: Int,
        rowSpan: Int,
        excludeId: String? = null,
    ): Boolean = placements.any { w ->
        w.page == page &&
            w.id != excludeId &&
            overlaps(col, row, colSpan, rowSpan, w.col, w.row, w.colSpan, w.rowSpan)
    }

    fun canPlace(
        placements: List<WidgetPlacement>,
        page: Int,
        col: Int,
        row: Int,
        colSpan: Int,
        rowSpan: Int,
        cols: Int,
        rows: Int,
        excludeId: String? = null,
    ): Boolean =
        isInsideGrid(col, row, colSpan, rowSpan, cols, rows) &&
            !hasCollision(placements, page, col, row, colSpan, rowSpan, excludeId)

    /**
     * Ищет первое свободное место заданного размера начиная с `preferredPage`.
     */
    fun findFreeSpot(
        placements: List<WidgetPlacement>,
        preferredPage: Int,
        cols: Int,
        rows: Int,
        colSpan: Int,
        rowSpan: Int,
    ): Triple<Int, Int, Int> {
        val safeW = colSpan.coerceIn(1, cols)
        val safeH = rowSpan.coerceIn(1, rows)
        val startPage = preferredPage.coerceAtLeast(0)
        for (p in startPage..(startPage + 3)) {
            for (r in 0..(rows - safeH)) {
                for (c in 0..(cols - safeW)) {
                    if (canPlace(placements, p, c, r, safeW, safeH, cols, rows)) {
                        return Triple(p, c, r)
                    }
                }
            }
        }
        val nextPage = ((placements.maxOfOrNull { it.page } ?: 0) + 1).coerceAtLeast(startPage + 1)
        return Triple(nextPage, 0, 0)
    }
}
