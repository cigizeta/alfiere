package io.github.cigizeta.alfiere.core.sources.ccrllive

import io.github.cigizeta.alfiere.core.sources.FormatException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// The JSON of node-tlcv (the server behind ccrl.live), reduced to the fields the radar reads.
// Every other field (clocks, FEN, score, ...) is ignored, so additions to the feed break nothing.

/**
 * One live board of `GET /broadcasts`. [site] is the event's name. [moveCount] counts the game's
 * plies; it has no game number, so a drop is how the next game with the same players shows.
 */
@Serializable
data class Board(
    val port: Int,
    val white: String,
    val black: String,
    val site: String,
    val moveCount: Int? = null,
)

/** `GET /broadcasts/{port}/results`. */
@Serializable
private data class Results(val standings: List<Standing>)

@Serializable
private data class Standing(val name: String)

private val json = Json { ignoreUnknownKeys = true }

fun parseBroadcasts(text: String): List<Board> =
    decode("/broadcasts") { json.decodeFromString<List<Board>>(text) }

/** Engine names in the standings. */
fun parseResults(text: String): List<String> =
    decode("/results") { json.decodeFromString<Results>(text) }.standings.map { it.name }

// SerializationException, for a missing field or a wrong type, is an IllegalArgumentException.
private inline fun <T> decode(what: String, block: () -> T): T =
    try {
        block()
    } catch (e: IllegalArgumentException) {
        throw FormatException("$what: ${e.message}", e)
    }
