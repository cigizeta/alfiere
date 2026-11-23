package io.github.cigizeta.porreca.core.matching

import io.github.cigizeta.porreca.core.model.MatchMode
import io.github.cigizeta.porreca.core.model.WatchedEngine

/**
 * Whether [engine], as a broadcaster wrote it, is the watched entry. Case and surrounding spaces
 * never matter, since one broadcaster can spell the same engine "Dorky 5.2" on a board and
 * "DORKY 5.2" in its standings. Exact mode also ignores a trailing " 64-bit", which CCRL appends
 * in standings.
 */
fun WatchedEngine.matches(engine: String): Boolean {
    val wanted = normalize(name)
    if (wanted.isEmpty()) return false
    val actual = normalize(engine)
    return when (mode) {
        MatchMode.CONTAINS -> actual.contains(wanted)
        MatchMode.EXACT -> stripBits(actual) == stripBits(wanted)
    }
}

/** The key under which a watched entry is deduplicated. */
fun WatchedEngine.key(): String = normalize(name)

private fun normalize(text: String): String = text.trim().lowercase()

private fun stripBits(text: String): String = text.removeSuffix(" 64-bit").trimEnd()
