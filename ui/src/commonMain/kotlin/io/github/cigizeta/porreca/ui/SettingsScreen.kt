package io.github.cigizeta.porreca.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.cigizeta.porreca.core.matching.key
import io.github.cigizeta.porreca.core.model.MatchMode
import io.github.cigizeta.porreca.core.model.WatchedEngine

/** One of the two match modes: a radio button whose label is clickable too. */
@Composable
private fun ModeOption(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, Modifier.padding(end = 8.dp))
    }
}

/**
 * The watch list: the form to add an entry, then the entries, scrolling with a scrollbar when
 * long; platform help (Android) at the bottom. Background checks are always on, nothing to set.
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

        var name by remember { mutableStateOf("") }
        var exact by remember { mutableStateOf(false) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it }, Modifier.weight(1f), label = { Text("Engine") }, singleLine = true)
            ModeOption("contains", selected = !exact) { exact = false }
            ModeOption("exact", selected = exact) { exact = true }
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    store.watch(WatchedEngine(name, if (exact) MatchMode.EXACT else MatchMode.CONTAINS))
                    name = ""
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
                        Text(if (entry.mode == MatchMode.EXACT) "exact" else "contains", style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { store.unwatch(entry); changed() }) { Text("Remove") }
                    }
                }
            }
            ListScrollbar(list, Modifier.align(Alignment.CenterEnd).fillMaxHeight())
        }

        if (platform.help.isNotEmpty()) {
            Text("Help", style = MaterialTheme.typography.titleLarge)
            for (item in platform.help) {
                Text(item.text, style = MaterialTheme.typography.bodyMedium)
                if (item.action != null && item.run != null) {
                    TextButton(onClick = item.run) { Text(item.action) }
                }
            }
        }
    }
}
