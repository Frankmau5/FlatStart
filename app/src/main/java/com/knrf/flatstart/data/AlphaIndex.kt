package com.knrf.flatstart.data

import java.text.Collator
import java.text.Normalizer
import java.util.Locale

/** Windows Phone app-list grouping: "#", a..z, and a globe for everything else. */
object AlphaIndex {
    const val HASH = "#"
    const val GLOBE = "\uD83C\uDF10" // 🌐
    val ALL: List<String> = listOf(HASH) + ('a'..'z').map { it.toString() } + GLOBE

    private val marks = Regex("\\p{Mn}+")

    fun fold(s: String): String =
        marks.replace(Normalizer.normalize(s, Normalizer.Form.NFD), "").lowercase(Locale.ROOT)

    fun bucket(label: String): String {
        val first = label.trim().firstOrNull() ?: return HASH
        val c = fold(first.toString()).firstOrNull() ?: return HASH
        return when {
            c in 'a'..'z' -> c.toString()
            c.isLetter() -> GLOBE
            else -> HASH
        }
    }

    data class Section<T>(val letter: String, val items: List<T>)

    fun <T> group(items: List<T>, label: (T) -> String): List<Section<T>> {
        val collator = Collator.getInstance(Locale.getDefault()).apply { strength = Collator.PRIMARY }
        val sorted = items.sortedWith { a, b -> collator.compare(label(a), label(b)) }
        val byBucket = sorted.groupBy { bucket(label(it)) }
        return ALL.mapNotNull { l -> byBucket[l]?.let { Section(l, it) } }
    }

    /** Matches substrings ("map" -> "Google Maps") and word initials ("gm" -> "Google Maps"). */
    fun matches(label: String, query: String): Boolean {
        val q = fold(query.trim())
        if (q.isEmpty()) return true
        val l = fold(label)
        if (l.contains(q)) return true
        val initials = l.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }.joinToString("") { it.take(1) }
        return initials.startsWith(q)
    }
}
