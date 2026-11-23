package io.github.cigizeta.alfiere.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** The whole app, shared by Windows and Android: Events and Settings. */
@Composable
fun App(platform: Platform) {
    val colors = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    // Bumped whenever the database may have changed, so the screens reread it.
    var local by remember { mutableIntStateOf(0) }
    val external by platform.refreshes.collectAsState()
    // Both only grow, so their sum changes whenever either does.
    val version = local + external
    var checking by remember { mutableStateOf(false) }

    // Coming from a notification shows the Events screen, where the new events are.
    val showEvents by platform.showEvents.collectAsState()
    LaunchedEffect(showEvents) { if (showEvents > 0) tab = 0 }

    // The checks are automatic; the screens just reread the database after each.
    var lastCheck by remember { mutableStateOf<TimeMark?>(null) }
    suspend fun runCheck() {
        if (checking) return
        checking = true
        withContext(Dispatchers.Default) { runCatching { platform.checkNow() } }
        lastCheck = TimeSource.Monotonic.markNow()
        checking = false
        local++
    }

    // Opening alfiere runs a check: at start (the effect's first run) and at each reopening,
    // but not again within a minute, to stay polite to the servers. "Check now" always checks.
    val opened by platform.opened.collectAsState()
    LaunchedEffect(opened) {
        val last = lastCheck
        if (last == null || last.elapsedNow() >= 1.minutes) runCheck()
    }
    // While alfiere is on screen, a check every 5 minutes; hidden, only the hourly background
    // checks run. One /broadcasts request is about 3 KB.
    val visible by platform.visible.collectAsState()
    LaunchedEffect(visible) {
        while (visible) {
            delay(5.minutes)
            runCheck()
        }
    }

    MaterialTheme(colorScheme = colors) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column {
                PrimaryTabRow(selectedTabIndex = tab) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Events") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Settings") })
                }
                when (tab) {
                    0 -> EventsScreen(platform, version, checking) { scope.launch { runCheck() } }
                    else -> SettingsScreen(platform) { local++ }
                }
            }
        }
    }
}
