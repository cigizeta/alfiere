package io.github.cigizeta.alfiere.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import io.github.cigizeta.alfiere.core.checker.DEFAULT_SOURCES
import io.github.cigizeta.alfiere.core.state.EngineState
import io.github.cigizeta.alfiere.core.state.PlayingGame
import io.github.cigizeta.alfiere.core.state.engineStates
import io.github.cigizeta.alfiere.core.state.playingGames
import io.github.cigizeta.alfiere.core.store.SourceState
import io.github.cigizeta.alfiere.core.store.SourceStatus

/**
 * As of the last check: the games watched engines play (a button opening the game), then the
 * watched engines off the board in running events (a button opening the event), each opening in
 * the default browser. Past games are not kept: the broadcaster has them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadarScreen(platform: Platform, version: Int, checking: Boolean, onCheck: () -> Unit) {
    val store = platform.store
    val uri = LocalUriHandler.current

    val watched = remember(version) { store.watched() }
    val sources = remember(version) { store.sources() }
    val boards = remember(version) { store.boards() }
    // The games watched engines play, as the notification has them, then the engines off the
    // board in their running events, from the state the checker compares between checks.
    val games = remember(version) { playingGames(emptyList(), boards, watched) }
    val offBoard = remember(version) { engineStates(store.allEvents(), boards, watched).filter { !it.playing } }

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
                RadarBody(platform, watched.isEmpty(), games, offBoard) { uri.openUri(it) }
            }
        } else {
            Box(body) { RadarBody(platform, watched.isEmpty(), games, offBoard) { uri.openUri(it) } }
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

/**
 * The games being played, then the engines off the board, each list under its header (the
 * developer, 2026-12-06: a game shown like an engine off the board was hard to spot); or a
 * message standing alone in the middle when there is nothing.
 */
@Composable
private fun RadarBody(
    platform: Platform,
    noWatchList: Boolean,
    games: List<PlayingGame>,
    offBoard: List<EngineState>,
    open: (String) -> Unit,
) {
    val empty = when {
        noWatchList -> "The watch list is empty: add engines in Settings."
        games.isEmpty() && offBoard.isEmpty() -> "No watched engine is in a running event."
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
    val sources = remember(games, offBoard) { (games.map { it.source } + offBoard.map { it.source }).distinct() }
    val buttonWidth = remember(sources, labelStyle, density, direction) {
        val widest = sources.maxOf { measurer.measure(it, labelStyle, maxLines = 1).size.width }
        val padding = ButtonDefaults.ContentPadding
        with(density) { widest.toDp() } + padding.calculateStartPadding(direction) + padding.calculateEndPadding(direction)
    }

    val list = rememberLazyListState()
    // Composable, so outside the list's builder, which is not.
    val rowModifier = Modifier.contentWidth().padding(end = 12.dp)
    Box(Modifier.fillMaxSize()) {
        // The list spans the window, so its scrollbar sits at the edge; only the rows are
        // limited and centred.
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (platform.phoneLayout) 20.dp else 16.dp),
        ) {
            // String keys: Android saves them in a Bundle.
            if (games.isNotEmpty()) {
                item(key = "header:games") { ListHeader("Playing now", rowModifier) }
                items(games, key = { "game:" + (it.key + it.link).joinToString("\u0000") }) { g ->
                    GameItem(g, buttonWidth, rowModifier) { open(g.link) }
                }
            }
            if (offBoard.isNotEmpty()) {
                // Space, not a divider, sets the second list apart: a line would look like the one
                // under the sources' lines (the developer, 2026-12-06).
                val gap = if (games.isNotEmpty()) Modifier.padding(top = 16.dp) else Modifier
                item(key = "header:offBoard") { ListHeader("Off the board", rowModifier.then(gap)) }
                items(offBoard, key = { "engine:" + it.key.toList().joinToString("\u0000") }) { r ->
                    OffBoardItem(r, buttonWidth, rowModifier) { open(r.link) }
                }
            }
        }
        ListScrollbar(list, Modifier.align(Alignment.CenterEnd).fillMaxHeight())
    }
}

/** A list's header, in the primary colour, set apart from the rows by colour more than size. */
@Composable
private fun ListHeader(text: String, modifier: Modifier) {
    Text(
        text,
        modifier,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.primary,
    )
}

// Rows, the same on every platform (the developer, 2026-11-29): text stacked tight on the left,
// the button at the right, level with the first line, so a long name or event that wraps only
// makes the row taller. A live game gets the louder button; the event page can wait; neither is
// as loud as "Check now". The label is only the broadcaster: the button's style says whether it
// opens a game or an event.

/**
 * A game being played: White on the first line, Black on the second (the developer,
 * 2026-12-06), each after its colour's disc; watched engines in the title weight, the opponent
 * in normal weight; the event below.
 */
@Composable
private fun GameItem(g: PlayingGame, buttonWidth: Dp, modifier: Modifier, onOpen: () -> Unit) {
    Row(modifier, verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Player(g.white, g.whiteWatched, white = true)
            Player(g.black, g.blackWatched, white = false)
            Text(
                g.event,
                Modifier.padding(start = DISC_SIZE + 8.dp),
                style = eventStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FilledTonalButton(onClick = onOpen, modifier = Modifier.width(buttonWidth)) { SourceLabel(g.source) }
    }
}

@Composable
private fun Player(name: String, watched: Boolean, white: Boolean) {
    // Top-aligned, the disc level with the first line: centred, a name wrapping on three lines
    // would put it beside the middle one.
    val title = MaterialTheme.typography.titleMedium
    val lineHeight = with(LocalDensity.current) { title.lineHeight.toDp() }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = ((lineHeight - DISC_SIZE) / 2).coerceAtLeast(0.dp))) { ColourDisc(white) }
        Text(name, style = if (watched) title else title.copy(fontWeight = FontWeight.Normal))
    }
}

/** A watched engine off the board in a running event: the engine, the event. */
@Composable
private fun OffBoardItem(r: EngineState, buttonWidth: Dp, modifier: Modifier, onOpen: () -> Unit) {
    Row(modifier, verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(r.engine, style = MaterialTheme.typography.titleMedium)
            Text(r.event, style = eventStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedButton(onClick = onOpen, modifier = Modifier.width(buttonWidth)) { SourceLabel(r.source) }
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

private val DISC_SIZE = 12.dp

/** An event's name, in italic, as a title set apart from the engines' names. */
@Composable
private fun eventStyle(): TextStyle = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic)

/**
 * A player's colour: a white or a black piece, literally, not theme colours (a theme's light
 * colour would turn a "black" disc white in dark mode). Both outlined, so the white one shows on
 * a light background and the black one on a dark one.
 */
@Composable
private fun ColourDisc(white: Boolean) {
    Box(
        Modifier.size(DISC_SIZE)
            .background(if (white) Color.White else Color.Black, CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
    )
}
