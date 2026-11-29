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
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldLabelPosition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.cigizeta.alfiere.core.matching.key
import io.github.cigizeta.alfiere.core.model.WatchedEngine

/** Add and Remove share it, so they line up; wide enough for "Remove" with Material's padding. */
private val LIST_BUTTON_WIDTH = 104.dp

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
    fun changed() {
        version++
        onChanged()
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Watch list", style = MaterialTheme.typography.titleLarge)

        // One field and Add, on one line on every platform: an entry matches any engine whose
        // name contains it, so typing the full name is how to narrow it.
        // The same end padding as the list (room for its scrollbar), and one width for Add and
        // every Remove, so the buttons form a column.
        // The newer, state-based text field: only it can keep the label on the border.
        val name = rememberTextFieldState()
        Row(
            Modifier.padding(end = 12.dp),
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
                modifier = Modifier.width(LIST_BUTTON_WIDTH),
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
            LazyColumn(state = list, modifier = Modifier.fillMaxWidth().padding(end = 12.dp)) {
                items(watched, key = { it.key() }) { entry ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(entry.name, Modifier.weight(1f))
                        TextButton(onClick = { store.unwatch(entry); changed() }, Modifier.width(LIST_BUTTON_WIDTH)) { Text("Remove") }
                    }
                }
            }
            ListScrollbar(list, Modifier.align(Alignment.CenterEnd).fillMaxHeight())
        }
    }
}
