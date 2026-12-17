package io.github.cigizeta.alfiere.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldLabelPosition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.cigizeta.alfiere.core.matching.key
import io.github.cigizeta.alfiere.core.model.WatchedEngine

/**
 * The watch list: the form to add an entry, then the entries, scrolling with a scrollbar when
 * long. Background checks are always on, nothing to set; no help text (the developer,
 * 2026-11-29).
 */
@Composable
fun SettingsScreen(platform: Platform, onChanged: () -> Unit) {
    val store = platform.store
    var version by remember { mutableIntStateOf(0) }
    val watched = remember(version) { store.watched() }
    var removing by remember { mutableStateOf<WatchedEngine?>(null) }
    fun changed() {
        version++
        onChanged()
    }

    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Watch list", Modifier.contentWidth(), style = MaterialTheme.typography.titleLarge)

        // Add and every Remove share one width, so they form a column: the wider label, measured
        // in the current font and font size, plus a button's padding, as the Radar's buttons are.
        // It follows the user's font scale, which a fixed width could not.
        val measurer = rememberTextMeasurer()
        val labelStyle = MaterialTheme.typography.labelLarge
        val density = LocalDensity.current
        val direction = LocalLayoutDirection.current
        val buttonWidth = remember(labelStyle, density, direction) {
            val widest = listOf("Add", "Remove").maxOf { measurer.measure(it, labelStyle, maxLines = 1).size.width }
            val padding = ButtonDefaults.ContentPadding
            with(density) { widest.toDp() } + padding.calculateStartPadding(direction) + padding.calculateEndPadding(direction)
        }

        // One field and Add, on one line on every platform: an entry matches any engine whose
        // name contains it, so typing the full name is how to narrow it. The same width and end
        // padding as each list row, and one width for Add and every Remove, so the buttons form
        // a column. The newer, state-based text field: only it can keep the label on the border.
        val name = rememberTextFieldState()
        Row(
            Modifier.contentWidth().padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // The label always sits on the border, as when the field has focus: inside the empty
            // field it would wrap on a phone and make the field look broken.
            OutlinedTextField(
                state = name,
                modifier = Modifier.weight(1f),
                label = { Text("Engine name, or part of it") },
                labelPosition = TextFieldLabelPosition.Attached(alwaysMinimize = true),
                lineLimits = TextFieldLineLimits.SingleLine,
            )
            Button(
                modifier = Modifier.width(buttonWidth),
                enabled = name.text.isNotBlank(),
                onClick = {
                    store.watch(WatchedEngine(name.text.toString()))
                    name.clearText()
                    changed()
                },
            ) { Text("Add") }
        }

        val list = rememberLazyListState()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            // The list spans the window, so its scrollbar sits at the edge; only the rows are
            // limited and centred.
            LazyColumn(state = list, modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                items(watched, key = { it.key() }) { entry ->
                    Row(Modifier.contentWidth().padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(entry.name, Modifier.weight(1f))
                        TextButton(onClick = { removing = entry }, Modifier.width(buttonWidth)) { Text("Remove") }
                    }
                }
            }
            ListScrollbar(list, Modifier.align(Alignment.CenterEnd).fillMaxHeight())
        }
    }

    // Removing asks first (the developer, 2026-12-17): one click next to the name loses an entry
    // the user typed by hand. Only the entry as typed, no body text, as Settings has no help text.
    // Cancel, Esc, a click outside or Back all leave the list as it was.
    removing?.let { entry ->
        AlertDialog(
            onDismissRequest = { removing = null },
            // At most three lines: the title does not scroll, so a huge entry could otherwise push
            // the buttons out of the window. The full name stays readable in the list behind.
            title = { Text("Remove ${entry.name}?", maxLines = 3, overflow = TextOverflow.Ellipsis) },
            confirmButton = {
                TextButton(onClick = {
                    store.unwatch(entry)
                    removing = null
                    changed()
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancel") } },
        )
    }
}
