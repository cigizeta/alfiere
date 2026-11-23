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
import io.github.cigizeta.porreca.core.state.EngineState
import io.github.cigizeta.porreca.core.state.engineStates
import io.github.cigizeta.porreca.core.store.SourceState

/** One width for every button of the screen, so they form a column. */
private val BUTTON_WIDTH = 180.dp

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
    // The same state the checker compares between checks.
    val rows = remember(version) { engineStates(store.allEvents(), boards, watched) }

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
                items(rows, key = { it.key }) { r ->
                    EngineItem(r) { uri.openUri(r.link) }
                }
            }
            ListScrollbar(list, Modifier.align(Alignment.CenterEnd).fillMaxHeight())
        }
    }
}

@Composable
private fun EngineItem(r: EngineState, onOpen: () -> Unit) {
    val playing = r.playing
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
                r.status,
                style = MaterialTheme.typography.bodyMedium,
                color = if (playing) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedButton(onClick = onOpen, modifier = Modifier.width(BUTTON_WIDTH)) { Text(if (playing) "Watch on ${r.source}" else "Open on ${r.source}") }
    }
}
