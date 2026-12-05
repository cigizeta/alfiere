package io.github.cigizeta.alfiere.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

    // Checks run every 15 minutes in the background, or when "Check now" asks; never on opening
    // alfiere nor on a timer while it is on screen (the developer, 2026-12-05): a notification's
    // click follows a check by minutes at most, and the broadcasters get no extra requests. The
    // screens reread the database after each check, the background's included (refreshes).
    // `checking` is reset in a finally: left true, it would leave "Check now" disabled for good.
    suspend fun runCheck() {
        if (checking) return
        checking = true
        try {
            withContext(Dispatchers.Default) { runCatching { platform.checkNow() } }
            local++
        } finally {
            checking = false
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
                // Windows: a navigation rail on the left, icon and label, as desktop apps have
                // them (the developer, 2026-12-05); the same icons as the phone's bottom bar.
                Row(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                    NavigationRail {
                        NavigationRailItem(
                            selected = tab == 0,
                            onClick = { tab = 0 },
                            icon = { Icon(if (tab == 0) AlfiereIcons.RadarFilled else AlfiereIcons.RadarOutlined, contentDescription = null) },
                            label = { Text("Radar") },
                        )
                        NavigationRailItem(
                            selected = tab == 1,
                            onClick = { tab = 1 },
                            icon = { Icon(if (tab == 1) AlfiereIcons.SettingsFilled else AlfiereIcons.SettingsOutlined, contentDescription = null) },
                            label = { Text("Settings") },
                        )
                    }
                    VerticalDivider()
                    Box(Modifier.weight(1f).fillMaxHeight()) { screen() }
                }
            }
        }
    }
}
