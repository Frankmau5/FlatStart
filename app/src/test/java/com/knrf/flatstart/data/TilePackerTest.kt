package com.knrf.flatstart.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TilePackerTest {
    private var n = 0
    private fun t(size: TileSize) = TileSpec("t${n++}", TileKind.Clock, size)
    private fun Packing.pos() = tiles.map { it.col to it.row }

    @Test fun empty() {
        val p = TilePacker.pack(emptyList(), 8)
        assertEquals(0, p.rows)
        assertEquals(emptyList<PlacedTile>(), p.tiles)
    }

    @Test fun mediumsFlowLeftToRight() {
        val p = TilePacker.pack(List(5) { t(TileSize.MEDIUM) }, 8)
        assertEquals(listOf(0 to 0, 2 to 0, 4 to 0, 6 to 0, 0 to 2), p.pos())
        assertEquals(4, p.rows)
    }

    @Test fun smallsShareA2x2Block() {
        val p = TilePacker.pack(List(5) { t(TileSize.SMALL) }, 8)
        assertEquals(listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1, 2 to 0), p.pos())
    }

    @Test fun mediumBreaksSmallGroup() {
        val p = TilePacker.pack(listOf(t(TileSize.SMALL), t(TileSize.MEDIUM), t(TileSize.SMALL)), 8)
        assertEquals(listOf(0 to 0, 2 to 0, 4 to 0), p.pos())
    }

    @Test fun wideWrapsAndLaterTileFillsHole() {
        val specs = listOf(t(TileSize.MEDIUM), t(TileSize.MEDIUM), t(TileSize.MEDIUM), t(TileSize.WIDE), t(TileSize.MEDIUM))
        val p = TilePacker.pack(specs, 8)
        // wide does not fit in the last block of row 0, goes to row 2; the next medium fills the hole.
        assertEquals(listOf(0 to 0, 2 to 0, 4 to 0, 0 to 2, 6 to 0), p.pos())
        assertEquals(4, p.rows)
    }

    @Test fun twelveColumns() {
        val p = TilePacker.pack(List(4) { t(TileSize.WIDE) }, 12)
        // 12 cells = 6 medium = 3 wide tiles per row
        assertEquals(listOf(0 to 0, 4 to 0, 8 to 0, 0 to 2), p.pos())
    }

    @Test fun tileAtFindsCoveringTile() {
        val specs = listOf(t(TileSize.WIDE), t(TileSize.SMALL))
        val p = TilePacker.pack(specs, 8)
        assertEquals(specs[0].id, p.tileAt(3, 1)?.spec?.id)
        assertEquals(specs[1].id, p.tileAt(4, 0)?.spec?.id)
        assertNull(p.tileAt(5, 0))
    }

    @Test fun resizeCycle() {
        val app = TileSpec("a", TileKind.App("x"), TileSize.MEDIUM)
        assertEquals(TileSize.SMALL, app.nextSize())
        assertEquals(TileSize.WIDE, app.copy(size = TileSize.SMALL).nextSize())
        assertEquals(TileSize.MEDIUM, app.copy(size = TileSize.WIDE).nextSize())
        assertEquals(TileSize.WIDE, TileSpec("c", TileKind.Clock, TileSize.MEDIUM).nextSize())
    }

    @Test fun jsonRoundTrip() {
        val tiles = listOf(
            TileSpec("1", TileKind.App("com.a/.Main#0"), TileSize.WIDE),
            TileSpec("2", TileKind.Clock, TileSize.MEDIUM),
            TileSpec("3", TileKind.Calendar, TileSize.SMALL),
            TileSpec("4", TileKind.Photos, TileSize.WIDE),
        )
        assertEquals(tiles, TileJson.decode(TileJson.encode(tiles)))
        assertNull(TileJson.decode("not json"))
    }
}
