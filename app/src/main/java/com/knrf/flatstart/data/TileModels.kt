package com.knrf.flatstart.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Tile size in "small cell" units. A medium tile is a 2x2 block; a wide tile is two blocks. */
@Serializable
enum class TileSize(val w: Int, val h: Int) {
    SMALL(1, 1), MEDIUM(2, 2), WIDE(4, 2);
}

@Serializable
sealed interface TileKind {
    /** [key] = AppInfo.key ("pkg/.Activity#userSerial"). */
    @Serializable @SerialName("app")
    data class App(val key: String) : TileKind

    @Serializable @SerialName("clock")
    data object Clock : TileKind

    @Serializable @SerialName("calendar")
    data object Calendar : TileKind

    @Serializable @SerialName("photos")
    data object Photos : TileKind
}

@Serializable
data class TileSpec(val id: String, val kind: TileKind, val size: TileSize)

/** Which sizes each tile kind can cycle through (WP order: medium -> small -> wide). */
fun TileKind.allowedSizes(): List<TileSize> = when (this) {
    is TileKind.App -> listOf(TileSize.MEDIUM, TileSize.SMALL, TileSize.WIDE)
    TileKind.Clock -> listOf(TileSize.MEDIUM, TileSize.WIDE)
    TileKind.Calendar -> listOf(TileSize.MEDIUM, TileSize.SMALL, TileSize.WIDE)
    TileKind.Photos -> listOf(TileSize.MEDIUM, TileSize.SMALL, TileSize.WIDE)
}

fun TileSpec.nextSize(): TileSize {
    val sizes = kind.allowedSizes()
    val i = sizes.indexOf(size)
    return sizes[(i + 1) % sizes.size]
}

object TileJson {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    fun encode(tiles: List<TileSpec>): String = json.encodeToString(tiles)
    fun decode(s: String): List<TileSpec>? = runCatching { json.decodeFromString<List<TileSpec>>(s) }.getOrNull()
}
