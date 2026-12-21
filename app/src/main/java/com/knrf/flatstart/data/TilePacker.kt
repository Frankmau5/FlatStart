package com.knrf.flatstart.data

data class PlacedTile(val spec: TileSpec, val col: Int, val row: Int)

data class Packing(val tiles: List<PlacedTile>, val rows: Int) {
    /** Tile covering the given small cell, if any. */
    fun tileAt(col: Int, row: Int): PlacedTile? = tiles.firstOrNull {
        col >= it.col && col < it.col + it.spec.size.w && row >= it.row && row < it.row + it.spec.size.h
    }
}

/**
 * Windows Phone style tile packing.
 *
 * The grid is made of 2x2 "blocks". Medium tiles take one block, wide tiles two blocks side by
 * side, and consecutive small tiles share a block (filling TL, TR, BL, BR). Blocks are placed
 * first-fit, scanning top-to-bottom and left-to-right, so later tiles fill earlier holes,
 * just like the WP Start screen.
 *
 * @param columns width of the grid in small cells (8 = 4 medium tiles, 12 = 6 medium tiles).
 */
object TilePacker {
    fun pack(specs: List<TileSpec>, columns: Int): Packing {
        require(columns >= 4 && columns % 2 == 0) { "columns must be even and >= 4" }
        val blockCols = columns / 2
        val grid = ArrayList<BooleanArray>()

        fun isFree(bc: Int, br: Int, bw: Int): Boolean {
            for (x in bc until bc + bw) {
                if (x >= blockCols) return false
                if (br < grid.size && grid[br][x]) return false
            }
            return true
        }

        fun occupy(bc: Int, br: Int, bw: Int) {
            while (grid.size <= br) grid.add(BooleanArray(blockCols))
            for (x in bc until bc + bw) grid[br][x] = true
        }

        fun findSlot(bw: Int): Pair<Int, Int> {
            var br = 0
            while (true) {
                for (bc in 0..blockCols - bw) if (isFree(bc, br, bw)) return bc to br
                br++
            }
        }

        val out = ArrayList<PlacedTile>(specs.size)
        var smallBlock: Pair<Int, Int>? = null
        var smallFill = 0

        for (spec in specs) {
            when (spec.size) {
                TileSize.SMALL -> {
                    if (smallBlock == null || smallFill == 4) {
                        smallBlock = findSlot(1).also { occupy(it.first, it.second, 1) }
                        smallFill = 0
                    }
                    val (bc, br) = smallBlock
                    out += PlacedTile(spec, bc * 2 + smallFill % 2, br * 2 + smallFill / 2)
                    smallFill++
                }
                TileSize.MEDIUM, TileSize.WIDE -> {
                    smallBlock = null
                    val bw = spec.size.w / 2
                    val (bc, br) = findSlot(bw)
                    occupy(bc, br, bw)
                    out += PlacedTile(spec, bc * 2, br * 2)
                }
            }
        }
        return Packing(out, grid.size * 2)
    }
}
