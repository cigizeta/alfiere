package io.github.cigizeta.alfiere.core.model

/**
 * One entry of the user's watch list, matched as a substring of the names a broadcaster shows
 * (the developer, 2026-11-29: an exact mode could only miss events, as when a new version
 * appears, and typing the full name already narrows a substring).
 */
data class WatchedEngine(val name: String)

/**
 * The identity of an alert: at most one per (source, event, watched entry), ever. The watched
 * entry, not the broadcaster's spelling, is the key, so "Fattorini 1.2" on a board and
 * "FATTORINI 1.2 64-BIT" in the standings of the same event alert once.
 */
data class AlertKey(val source: String, val event: String, val watched: String)

/** A notification to show: [engine] is the name as the broadcaster wrote it. */
data class Alert(val key: AlertKey, val engine: String, val link: String)
