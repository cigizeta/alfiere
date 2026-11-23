package io.github.cigizeta.porreca.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import io.github.cigizeta.porreca.core.matching.matches
import io.github.cigizeta.porreca.core.model.WatchedEngine
import io.github.cigizeta.porreca.core.store.BoardRow
import io.github.cigizeta.porreca.core.store.EventRow
import io.github.cigizeta.porreca.core.store.SourceState

/**
 * One watched engine in one running event, as of the last check: [opponents] is empty when it is
 * off the board. [link] is its game's board when playing, else the event's.
 */
private data class EngineRow(
    val source: String,
    val event: String,
    val engine: String,
    val opponents: List<String>,
    val link: String,
)

/** One width for every button of the screen, so they form a column. */
private val BUTTON_WIDTH = 180.dp

/** One name per engine: board and standings differ in case and in a trailing " 64-bit". */
private fun sameEngine(name: String): String = name.trim().lowercase().removeSuffix(" 64-bit").trimEnd()

/** The rows: one per (running event, watched engine), playing ones first. */
private fun engineRows(events: List<EventRow>, boards: List<BoardRow>, watched: List<WatchedEngine>): List<EngineRow> =
    events.filter { !it.finished }.flatMap { e ->
        val eventBoards = boards.filter { it.source == e.source && it.event == e.name }
        val onBoards = boards.filter { it.source == e.source }.flatMap { listOf(it.white, it.black) }.toSet()
        // An engine's name as the event writes it. Boards carry the name the engine reports in its
        // game headers ("Coda 0.9.5"); standings carry CCRL's own ("CODA 0.9.5 64-BIT"), the
        // precise one. So a spelling found in the event but on no board, a standings name, wins.
        fun canonical(name: String): String {
            val spellings = e.engines.filter { sameEngine(it) == sameEngine(name) }
            return spellings.filter { it !in onBoards }.maxByOrNull { it.length } ?: name
        }
        e.engines
            .filter { name -> watched.any { it.matches(name) } }
            .groupBy(::sameEngine)
            .map { (key, spellings) ->
                val games = eventBoards.filter { sameEngine(it.white) == key || sameEngine(it.black) == key }
                val name = canonical(spellings.first())
                if (games.isEmpty()) {
                    EngineRow(e.source, e.name, name, emptyList(), e.link)
                } else {
                    val opponents = games.map { canonical(if (sameEngine(it.white) == key) it.black else it.white) }
                    EngineRow(e.source, e.name, name, opponents, games.first().link)
                }
            }
    }.sortedWith(compareBy({ it.opponents.isEmpty() }, { it.event }, { it.engine }))

/**
 * The watched engines in running events, as a state as of the last check: playing (with the
 * opponent, a button opening the game) or off the board (a button opening the event), each
 * opening in the default browser. Past games are not kept: the broadcaster has them.
 */
@Composable
fun EventsScreen(platform: Platform, version: Int, checking: Boolean, onCheck: () -> Unit) {
    val store = platform.store
    val uri = LocalUriHandler.current

    val watched = remember(version) { store.watched() }
    val sources = remember(version) { store.sources() }
    val boards = remember(version) { store.boards() }
    val rows = remember(version) { engineRows(store.allEvents(), boards, watched) }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // The same end padding as the list (room for its scrollbar), so every button lines up.
        Row(Modifier.padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                when {
                    watched.isEmpty() -> Text("The watch list is empty: add engines in Settings.", style = MaterialTheme.typography.titleMedium)
                    rows.isEmpty() -> Text("No watched engine is in a running event.", style = MaterialTheme.typography.titleMedium)
                }
                for (s in sources) {
                    val asOf = boards.filter { it.source == s.source }.maxOfOrNull { it.seenAt }
                    Text(
                        when {
                            s.state == SourceState.OK -> "${s.source} as of ${platform.timestamp(s.checkedAt)}"
                            asOf != null -> "${s.source} unreachable at ${platform.timestamp(s.checkedAt)}; shown as of ${platform.timestamp(asOf)}"
                            else -> "${s.source} unreachable at ${platform.timestamp(s.checkedAt)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (s.state == SourceState.OK) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                    )
                }
            }
            Button(enabled = !checking, onClick = onCheck, modifier = Modifier.width(BUTTON_WIDTH)) { Text(if (checking) "Checking..." else "Check now") }
        }

        val list = rememberLazyListState()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(state = list, modifier = Modifier.fillMaxWidth().padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(rows, key = { "${it.source}\n${it.event}\n${sameEngine(it.engine)}" }) { r ->
                    EngineItem(r) { uri.openUri(r.link) }
                }
            }
            ListScrollbar(list, Modifier.align(Alignment.CenterEnd).fillMaxHeight())
        }
    }
}

@Composable
private fun EngineItem(r: EngineRow, onOpen: () -> Unit) {
    val playing = r.opponents.isNotEmpty()
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(r.engine, style = MaterialTheme.typography.titleMedium)
                Text(r.event, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                if (playing) r.opponents.joinToString(", ") { "vs $it" } else "off the board",
                style = MaterialTheme.typography.bodyMedium,
                color = if (playing) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedButton(onClick = onOpen, modifier = Modifier.width(BUTTON_WIDTH)) { Text(if (playing) "Watch on ${r.source}" else "Open on ${r.source}") }
    }
}
