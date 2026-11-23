package io.github.cigizeta.alfiere.core.model

/** How a watched name is compared with the names a broadcaster shows. */
enum class MatchMode { CONTAINS, EXACT }

/** One entry of the user's watch list. */
data class WatchedEngine(val name: String, val mode: MatchMode = MatchMode.CONTAINS)

/**
 * The identity of an alert: at most one per (source, event, watched entry), ever. The watched
 * entry, not the broadcaster's spelling, is the key, so "Fattorini 1.2" on a board and
 * "FATTORINI 1.2 64-BIT" in the standings of the same event alert once.
 */
data class AlertKey(val source: String, val event: String, val watched: String)

/** A notification to show: [engine] is the name as the broadcaster wrote it. */
data class Alert(val key: AlertKey, val engine: String, val link: String)
