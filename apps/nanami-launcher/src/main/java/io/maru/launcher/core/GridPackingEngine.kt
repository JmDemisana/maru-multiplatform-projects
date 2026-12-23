package io.maru.launcher.core

/**
 * 2D masonry packing engine for the 6-subcolumn Windows 10 Fluent Start grid.
 * Matches Square Home's top-to-bottom column-affinity packing so imported backups
 * land in the exact visual coordinates users expect, and supports clean collision-free
 * resizing and adding of new tiles.
 */
object GridPackingEngine {

    data class RawTilePlacement(
        val order: Int,
        val preferredCol: Int,
        val colSpan: Int,
        val rowSpan: Int
    )

    fun packTiles(
        placements: List<Pair<LauncherTile, RawTilePlacement>>,
        gridColumns: Int = 6
    ): List<LauncherTile> {
        val sorted = placements.sortedBy { it.second.order }
        val occupied = mutableSetOf<Pair<Int, Int>>()
        val result = mutableListOf<LauncherTile>()

        for ((tile, raw) in sorted) {
            val w = raw.colSpan.coerceIn(1, gridColumns)
            val h = raw.rowSpan.coerceAtLeast(1)
            val targetCol = raw.preferredCol.coerceIn(0, gridColumns - w)

            var placedRow = 0
            while (!canPlace(occupied, targetCol, placedRow, w, h, gridColumns)) {
                placedRow++
            }
            markOccupied(occupied, targetCol, placedRow, w, h)
            result.add(
                tile.copy(
                    col = targetCol,
                    row = placedRow,
                    colSpan = w,
                    rowSpan = h
                )
            )
        }
        return result
    }

    fun findNextFreeSlot(
        existing: List<LauncherTile>,
        colSpan: Int = 2,
        rowSpan: Int = 2,
        gridColumns: Int = 6
    ): Pair<Int, Int> {
        val occupied = buildOccupancy(existing)
        val w = colSpan.coerceIn(1, gridColumns)
        val h = rowSpan.coerceAtLeast(1)
        var row = 0
        while (row < 500) {
            for (col in 0..(gridColumns - w)) {
                if (canPlace(occupied, col, row, w, h, gridColumns)) {
                    return col to row
                }
            }
            row++
        }
        return 0 to (existing.maxOfOrNull { it.row + it.rowSpan } ?: 0)
    }

    fun repackAfterResize(
        tiles: List<LauncherTile>,
        resizedTileId: String,
        newColSpan: Int,
        newRowSpan: Int,
        gridColumns: Int = 6
    ): List<LauncherTile> {
        val ordered = tiles
            .sortedWith(compareBy<LauncherTile> { it.row }.thenBy { it.col })
            .mapIndexed { idx, tile ->
                if (tile.id == resizedTileId) {
                    val w = newColSpan.coerceIn(1, gridColumns)
                    val h = newRowSpan.coerceAtLeast(1)
                    val adjustedCol = tile.col.coerceIn(0, gridColumns - w)
                    tile to RawTilePlacement(idx, adjustedCol, w, h)
                } else {
                    tile to RawTilePlacement(idx, tile.col, tile.colSpan, tile.rowSpan)
                }
            }
        return packTiles(ordered, gridColumns)
    }

    fun totalRows(tiles: List<LauncherTile>): Int =
        tiles.maxOfOrNull { it.row + it.rowSpan } ?: 0

    private fun buildOccupancy(tiles: List<LauncherTile>): MutableSet<Pair<Int, Int>> {
        val set = mutableSetOf<Pair<Int, Int>>()
        for (t in tiles) {
            markOccupied(set, t.col, t.row, t.colSpan, t.rowSpan)
        }
        return set
    }

    private fun canPlace(
        occupied: Set<Pair<Int, Int>>,
        col: Int,
        row: Int,
        colSpan: Int,
        rowSpan: Int,
        gridColumns: Int
    ): Boolean {
        if (col < 0 || col + colSpan > gridColumns) return false
        for (r in row until row + rowSpan) {
            for (c in col until col + colSpan) {
                if ((c to r) in occupied) return false
            }
        }
        return true
    }

    private fun markOccupied(
        occupied: MutableSet<Pair<Int, Int>>,
        col: Int,
        row: Int,
        colSpan: Int,
        rowSpan: Int
    ) {
        for (r in row until row + rowSpan) {
            for (c in col until col + colSpan) {
                occupied.add(c to r)
            }
        }
    }
}
