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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import io.github.cigizeta.alfiere.core.checker.DEFAULT_SOURCES
import io.github.cigizeta.alfiere.core.state.EngineState
import io.github.cigizeta.alfiere.core.state.engineStates
import io.github.cigizeta.alfiere.core.store.SourceState
import io.github.cigizeta.alfiere.core.store.SourceStatus

/**
 * The watched engines in running events, as a state as of the last check: playing (with the
 * opponent, a button opening the game) or off the board (a button opening the event), each
 * opening in the default browser. Past games are not kept: the broadcaster has them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadarScreen(platform: Platform, version: Int, checking: Boolean, onCheck: () -> Unit) {
    val store = platform.store
    val uri = LocalUriHandler.current

    val watched = remember(version) { store.watched() }
    val sources = remember(version) { store.sources() }
    val boards = remember(version) { store.boards() }
    // The same state the checker compares between checks.
    val rows = remember(version) { engineStates(store.allEvents(), boards, watched) }

    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The same width and end padding as each row (room for the scrollbar when narrow), so
        // "Check now" and the row buttons share one right edge. On a phone the line holds the
        // timestamp alone.
        Row(Modifier.contentWidth().padding(end = 12.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                // One line per source, always, in the order they are checked: a problem shows by
                // its wording and colour, never by a different layout (the developer, 2026-12-05).
                val now = platform.now()
                for (source in DEFAULT_SOURCES) {
                    val (line, failing) = sourceLine(platform, source.id, sources.find { it.source == source.id }, now)
                    Text(
                        line,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (failing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            // Windows only: a phone pulls the list down instead (the developer, 2026-12-05). As
            // wide as its label; its right edge lines up with the row buttons below.
            if (!platform.phoneLayout) {
                Button(
                    enabled = !checking,
                    onClick = onCheck,
                    modifier = Modifier.padding(start = 12.dp),
                ) { Text(if (checking) "Checking..." else "Check now") }
            }
        }

        // The sources' status above, the engines below (the developer, 2026-12-05): a divider as
        // wide as the list's area, so it also marks where the list scrolls.
        HorizontalDivider()

        val body = Modifier.weight(1f).fillMaxWidth()
        if (platform.phoneLayout) {
            // Android's own gesture for a check: pull the list down. It needs something that
            // scrolls, so the empty message is a one-item list too.
            PullToRefreshBox(isRefreshing = checking, onRefresh = onCheck, modifier = body) {
                RadarBody(platform, watched.isEmpty(), rows) { uri.openUri(it) }
            }
        } else {
            Box(body) { RadarBody(platform, watched.isEmpty(), rows) { uri.openUri(it) } }
        }
    }
}

/**
 * A source's status line, and whether it reports a failure (shown in the error colour). A pause
 * is not one: the broadcaster asked for it.
 */
private fun sourceLine(platform: Platform, id: String, status: SourceStatus?, now: Long): Pair<String, Boolean> {
    fun at(time: Long) = (if (platform.isToday(time)) "at " else "on ") + platform.timestamp(time)
    val paused = status?.pausedUntil?.takeIf { it > now }
    return when {
        status == null -> "$id not checked yet" to false
        paused != null -> "$id paused until ${platform.timestamp(paused)}" to false
        status.state == SourceState.OK -> "$id checked ${at(status.checkedAt)}" to false
        status.state == SourceState.UNAVAILABLE -> "$id unreachable ${at(status.checkedAt)}" to true
        else -> "$id format changed ${at(status.checkedAt)}" to true
    }
}

/** The rows, or a message standing alone in the middle when there are none. */
@Composable
private fun RadarBody(platform: Platform, noWatchList: Boolean, rows: List<EngineState>, open: (String) -> Unit) {
    val empty = when {
        noWatchList -> "The watch list is empty: add engines in Settings."
        rows.isEmpty() -> "No watched engine is in a running event."
        else -> null
    }
    if (empty != null) {
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                    Text(empty, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                }
            }
        }
        return
    }

    // The row buttons share one width, so they form a column: the widest source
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
    Box(Modifier.fillMaxSize()) {
        // The list spans the window, so its scrollbar sits at the edge; only the rows are
        // limited and centred.
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (platform.phoneLayout) 20.dp else 16.dp),
        ) {
            items(rows, key = { it.key }) { r ->
                EngineItem(r, buttonWidth, Modifier.contentWidth().padding(end = 12.dp)) { open(r.link) }
            }
        }
        ListScrollbar(list, Modifier.align(Alignment.CenterEnd).fillMaxHeight())
    }
}

/**
 * One row, the same on every platform (the developer, 2026-11-29): the engine with its dot, the
 * event and the status each on its own line, stacked tight on the left (all text past the dot);
 * the button at the right, level with the engine's name, so a long name or event that wraps only
 * makes the row taller. The button is not on the status line: its 48 dp height would open a gap
 * above the status. A live game gets the louder button; the event page can wait; neither is as
 * loud as "Check now". The label is only the broadcaster: the button's style says whether it
 * opens a game or an event.
 */
@Composable
private fun EngineItem(r: EngineState, buttonWidth: Dp, modifier: Modifier, onOpen: () -> Unit) {
    val playing = r.playing
    val indent = Modifier.padding(start = DOT_SIZE + 8.dp)
    Row(modifier, verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
