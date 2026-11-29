package io.github.cigizeta.alfiere.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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

/**
 * The widest the screens' content gets, centred: in a wide window the row buttons stay near
 * their text, and the empty space becomes margins. Each screen applies it to its header and to
 * each list row, never to the list itself, so the scrollbar stays at the window's edge. A phone
 * is narrower, so it changes nothing there. In sp, not dp, so it grows with the user's font
 * scale (600 dp at the normal size, 780 dp at 130%) and always holds about the same text.
 */
private val CONTENT_WIDTH = 600.sp

/** At most [CONTENT_WIDTH] wide, filling the width below it; centred by the parent's alignment. */
@Composable
internal fun Modifier.contentWidth(): Modifier =
    widthIn(max = with(LocalDensity.current) { CONTENT_WIDTH.toDp() }).fillMaxWidth()

/** The whole app, shared by Windows and Android: Radar and Settings. */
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

    // Coming from a notification shows the Radar screen, where the changes are.
    val showRadar by platform.showRadar.collectAsState()
    LaunchedEffect(showRadar) { if (showRadar > 0) tab = 0 }

    // The checks are automatic; the screens just reread the database after each.
    var lastCheck by remember { mutableStateOf<TimeMark?>(null) }
    // A check can be cancelled midway (alfiere hidden during the 5-minute loop's check), so
    // `checking` is reset in a finally: left true, it would block every later check and leave
    // "Check now" disabled for good.
    suspend fun runCheck() {
        if (checking) return
        checking = true
        try {
            withContext(Dispatchers.Default) { runCatching { platform.checkNow() } }
            lastCheck = TimeSource.Monotonic.markNow()
            local++
        } finally {
            checking = false
        }
    }

    // Opening alfiere runs a check: at start (the effect's first run) and at each reopening,
    // but not again within a minute, to stay polite to the servers. "Check now" always checks.
    // The check runs in the screen's scope, not the effect's: a reopening restarts the effect,
    // and on Android one comes right after the start, when the notification permission prompt
    // closes; it must not cancel the start's check, which is nearly done.
    val opened by platform.opened.collectAsState()
    LaunchedEffect(opened) {
        val last = lastCheck
        if (last == null || last.elapsedNow() >= 1.minutes) scope.launch { runCheck() }
    }
    // While alfiere is on screen, a check every 5 minutes; hidden, only the 15-minute
    // background checks run. One /broadcasts request is about 3 KB.
    val visible by platform.visible.collectAsState()
    LaunchedEffect(visible) {
        while (visible) {
            delay(5.minutes)
            runCheck()
        }
    }

    MaterialTheme(colorScheme = colors) {
        Surface(modifier = Modifier.fillMaxSize()) {
            val screen: @Composable () -> Unit = {
                when (tab) {
                    0 -> RadarScreen(platform, version, checking) { scope.launch { runCheck() } }
                    else -> SettingsScreen(platform) { local++ }
                }
            }
            // Android 15 and later draw every app edge to edge, under the status and navigation
            // bars, where taps go to the system: the content keeps clear of them. On Windows the
            // insets are zero.
            if (platform.phoneLayout) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // The bar keeps clear of the navigation bar itself, its background running
                    // underneath it, so the screen above pads only the top and the sides.
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
                    ) { screen() }
                    NavigationBar {
                        NavigationBarItem(
                            selected = tab == 0,
                            onClick = { tab = 0 },
                            icon = { Icon(if (tab == 0) AlfiereIcons.RadarFilled else AlfiereIcons.RadarOutlined, contentDescription = null) },
                            label = { Text("Radar") },
                        )
                        NavigationBarItem(
                            selected = tab == 1,
                            onClick = { tab = 1 },
                            icon = { Icon(if (tab == 1) AlfiereIcons.SettingsFilled else AlfiereIcons.SettingsOutlined, contentDescription = null) },
                            label = { Text("Settings") },
                        )
                    }
                }
            } else {
                Column(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
                    PrimaryTabRow(selectedTabIndex = tab) {
                        Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Radar") })
                        Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Settings") })
                    }
                    screen()
                }
            }
        }
    }
}
