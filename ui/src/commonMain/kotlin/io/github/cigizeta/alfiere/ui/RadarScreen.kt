package io.github.cigizeta.alfiere.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.cigizeta.alfiere.core.state.EngineState
import io.github.cigizeta.alfiere.core.state.engineStates
import io.github.cigizeta.alfiere.core.store.SourceState

/** One width for every button of the screen, so they form a column. */
private val BUTTON_WIDTH = 210.dp

/**
 * The watched engines in running events, as a state as of the last check: playing (with the
 * opponent, a button opening the game) or off the board (a button opening the event), each
 * opening in the default browser. Past games are not kept: the broadcaster has them.
 */
@Composable
fun RadarScreen(platform: Platform, version: Int, checking: Boolean, onCheck: () -> Unit) {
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
                // One line however many sources: the last check's time, and only the failing
                // sources named (each row's button already names its source).
                val last = sources.maxOfOrNull { it.checkedAt }
                if (last != null) {
                    val failing = sources.filter { it.state != SourceState.OK }
                    Text(
                        "Last checked at ${platform.timestamp(last)}" +
                            if (failing.isEmpty()) "" else "; unreachable: " + failing.joinToString { it.source },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (failing.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                    )
                }
            }
            // On a phone, as wide as its label, so the timestamp beside it keeps one line.
            Button(
                enabled = !checking,
                onClick = onCheck,
                modifier = if (platform.phoneLayout) Modifier.padding(start = 12.dp) else Modifier.width(BUTTON_WIDTH),
            ) { Text(if (checking) "Checking..." else "Check now") }
        }

        // With nothing to list, the message stands alone in the middle of the window.
        val empty = when {
            watched.isEmpty() -> "The watch list is empty: add engines in Settings."
            rows.isEmpty() -> "No watched engine is in a running event."
            else -> null
        }
        if (empty != null) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(empty, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            }
            return@Column
        }

        // On a phone the row buttons share one width, so they form a column: the widest source
        // label among the rows, measured in the current font and font size, plus the button's
        // padding. It follows the user's font scale, which a fixed width could not.
        val measurer = rememberTextMeasurer()
        val labelStyle = MaterialTheme.typography.labelLarge
        val density = LocalDensity.current
        val direction = LocalLayoutDirection.current
        val buttonWidth = remember(rows, labelStyle, density, direction) {
            val widest = rows.maxOf { measurer.measure(it.source, labelStyle, maxLines = 1).size.width }
            val padding = ButtonDefaults.ContentPadding
            with(density) { widest.toDp() } + padding.calculateStartPadding(direction) + padding.calculateEndPadding(direction)
        }

        val list = rememberLazyListState()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = list,
                modifier = Modifier.fillMaxWidth().padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(if (platform.phoneLayout) 20.dp else 8.dp),
            ) {
                items(rows, key = { it.key }) { r ->
                    if (platform.phoneLayout) PhoneEngineItem(r, buttonWidth) { uri.openUri(r.link) } else EngineItem(r) { uri.openUri(r.link) }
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
                PresenceDot(playing)
                Text(r.engine, style = MaterialTheme.typography.titleMedium)
                Text(r.event, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                r.status,
                // Under the engine's name, past the dot.
                modifier = Modifier.padding(start = DOT_SIZE + 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = if (playing) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // A live game gets the louder button; the event page can wait. Neither as loud as "Check now".
        // The label is only the broadcaster (the developer, 2026-11-29): the button's style says
        // whether it opens a game or an event.
        if (playing) {
            FilledTonalButton(onClick = onOpen, modifier = Modifier.width(BUTTON_WIDTH)) { Text(r.source) }
        } else {
            OutlinedButton(onClick = onOpen, modifier = Modifier.width(BUTTON_WIDTH)) { Text(r.source) }
        }
    }
}

/**
 * One row on a phone, too narrow for one line: the engine with its dot, the event and the status
 * stacked tight on the left (all text past the dot), the button at the right, level with the
 * engine's name, so a long name or event that wraps only makes the row taller. The button is not
 * on the status line: its 48 dp height would open a gap above the status.
 */
@Composable
private fun PhoneEngineItem(r: EngineState, buttonWidth: Dp, onOpen: () -> Unit) {
    val playing = r.playing
    val indent = Modifier.padding(start = DOT_SIZE + 8.dp)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PresenceDot(playing)
                Text(r.engine, style = MaterialTheme.typography.titleMedium)
            }
            Text(r.event, indent, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                r.status,
                indent,
                style = MaterialTheme.typography.bodyMedium,
                color = if (playing) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (playing) {
            FilledTonalButton(onClick = onOpen, modifier = Modifier.width(buttonWidth)) { SourceLabel(r.source) }
        } else {
            OutlinedButton(onClick = onOpen, modifier = Modifier.width(buttonWidth)) { SourceLabel(r.source) }
        }
    }
}

/**
 * A source on a button, on one line. Its width is measured to fit, so the "..." is only a guard
 * against a rounding pixel, never the normal case.
 */
@Composable
private fun SourceLabel(source: String) {
    Text(source, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

private val DOT_SIZE = 10.dp

// Material 3 has no green role, so the green is ours, one shade per theme for contrast.
private val GREEN_LIGHT = Color(0xFF16A34A)
private val GREEN_DARK = Color(0xFF4ADE80)

/**
 * Green when the engine is playing, as chat apps show who is online. Off the board the space
 * stays empty, so the engine names stay aligned.
 */
@Composable
private fun PresenceDot(playing: Boolean) {
    val color = when {
        !playing -> Color.Transparent
        isSystemInDarkTheme() -> GREEN_DARK
        else -> GREEN_LIGHT
    }
    Box(Modifier.size(DOT_SIZE).background(color, CircleShape))
}
