package io.github.cigizeta.alfiere.core.matching

import io.github.cigizeta.alfiere.core.model.WatchedEngine

/**
 * Whether [engine], as a broadcaster wrote it, contains the watched entry. Case and surrounding
 * spaces never matter, since one broadcaster can spell the same engine "Dorky 5.2" on a board and
 * "DORKY 5.2 64-bit" in its standings.
 */
fun WatchedEngine.matches(engine: String): Boolean {
    val wanted = normalize(name)
    return wanted.isNotEmpty() && normalize(engine).contains(wanted)
}

/** The key under which a watched entry is deduplicated. */
fun WatchedEngine.key(): String = normalize(name)

private fun normalize(text: String): String = text.trim().lowercase()
