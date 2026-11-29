package io.github.cigizeta.alfiere.desktop

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.Image
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.cigizeta.alfiere.core.checker.Checker
import io.github.cigizeta.alfiere.core.checker.Notifier
import io.github.cigizeta.alfiere.core.state.notificationText
import io.github.cigizeta.alfiere.core.http.Http
import io.github.cigizeta.alfiere.core.store.desktopStore
import io.github.cigizeta.alfiere.desktop.toast.APP_ID
import io.github.cigizeta.alfiere.desktop.toast.SCHEME
import io.github.cigizeta.alfiere.desktop.toast.registerIdentity
import io.github.cigizeta.alfiere.desktop.toast.registerScheme
import io.github.cigizeta.alfiere.desktop.toast.showToast
import io.github.cigizeta.alfiere.desktop.toast.unregisterAll
import io.github.cigizeta.alfiere.ui.App
import io.github.cigizeta.alfiere.ui.HelpItem
import io.github.cigizeta.alfiere.ui.Platform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.concurrent.thread

/**
 * Where the database lives: the repository's data/ in development builds (set by the build), else
 * %LOCALAPPDATA%\io.github.cigizeta.alfiere. AppData folders are first come, first served, so the
 * release folder carries alfiere's reverse-domain identity, not a name another app could pick.
 * APP_ID is the channel's, so a dev build started without the property still keeps its data
 * apart from the release's.
 */
private fun dataDir(): File =
    System.getProperty("alfiere.dataDir")?.let(::File)
        ?: File(System.getenv("LOCALAPPDATA") ?: System.getProperty("user.home"), APP_ID)

/**
 * The packaged alfiere.exe, set by its jpackage launcher; null under `./gradlew :desktopApp:run`,
 * which has no exe for the background task or the `alfiere:` scheme to point at.
 */
private val exe: String? = System.getProperty("jpackage.app-path")?.takeIf { File(it).isFile }

/**
 * A background check's state changes as one toast, unless the alfiere window is open: then they
 * only show up there. Clicking the toast opens alfiere's Radar screen through the `alfiere:`
 * scheme; under `run`, without an exe, it opens the first change's board instead.
 */
private val backgroundNotifier = Notifier { changes ->
    if (Instance.send(dataDir(), Instance.UPDATE)) return@Notifier
    val (title, lines) = notificationText(changes)
    showToast(title, lines, if (exe != null) "$SCHEME:events" else changes.first().link)
}

/** The window's own checks: no toast, the Radar screen shows what is new. */
private val silentNotifier = Notifier { }

private val logTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z")

private fun localTimestamp(at: Long): String = logTime.format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))


fun main(args: Array<String>) {
    when (args.firstOrNull()) {
        "--uninstall" -> {
            // Run by the MSI when alfiere is removed (not during an upgrade), before its files
            // go: the task and the registry entries alfiere wrote itself. The data folder stays.
            ScheduledTask.delete()?.let(System.err::println)
            runCatching { unregisterAll() }.onFailure { System.err.println(it.message) }
            return
        }
        "--check" -> {
            // The background task: one check, one toast for its new alerts, exit. No window.
            // A failure must not escape: the exe's launcher would show "Failed to launch JVM" to
            // someone who never started alfiere. It goes to check-error.log in the data folder.
            try {
                register()
                val store = desktopStore(dataDir())
                val http = Http(store)
                try {
                    runBlocking { Checker(store, http, backgroundNotifier, System::currentTimeMillis).check() }
                } finally {
                    http.close()
                }
                // An open window rereads the database: the new log line, any new events.
                Instance.send(dataDir(), Instance.UPDATE)
            } catch (e: Throwable) {
                runCatching {
                    dataDir().mkdirs()
                    File(dataDir(), "check-error.log")
                        .appendText("${localTimestamp(System.currentTimeMillis())}\n${e.stackTraceToString()}\n")
                }
            }
            return
        }
    }
    // Anything else, including the `alfiere:events` a toast click passes, opens the window.
    val instance = Instance.acquire(dataDir()) ?: return
    register()
    exe?.let { path -> thread(isDaemon = true) { ScheduledTask.ensure(path) } }

    val store = desktopStore(dataDir())
    val http = Http(store)
    val raises = MutableStateFlow(0)
    val updates = MutableStateFlow(0)
    // The window is not minimized: the 5-minute checks run.
    val shown = MutableStateFlow(true)
    instance.listen { message ->
        when (message) {
            Instance.RAISE -> raises.update { it + 1 }
            Instance.UPDATE -> updates.update { it + 1 }
        }
    }

    val platform = object : Platform {
        override val store = store
        override suspend fun checkNow() = Checker(store, http, silentNotifier, System::currentTimeMillis).check()
        override fun timestamp(at: Long) = localTimestamp(at)
        // A raise comes from a toast click or a second start: check and show Radar.
        override val opened = raises
        override val showRadar = raises
        override val refreshes = updates
        override val visible = shown
        override val help = emptyList<HelpItem>()
    }
    application {
        val state = rememberWindowState()
        val dark = isSystemInDarkTheme()
        val icon = remember(dark) { windowIcon(dark) }
        Window(
            icon = icon,
            onCloseRequest = {
                http.close()
                instance.close()
                exitApplication()
            },
            state = state,
            title = Channel.name,
        ) {
            // Another alfiere (a toast click, or a second start) asked this one to show itself.
            val raised by raises.collectAsState()
            LaunchedEffect(raised) {
                if (raised > 0) {
                    state.isMinimized = false
                    window.toFront()
                    window.requestFocus()
                }
            }
            LaunchedEffect(state.isMinimized) { shown.value = !state.isMinimized }
            App(platform)
        }
    }
}

/**
 * The toast header and icon and, for the packaged exe, the link scheme. Cheap and harmless to
 * repeat; doing it at every start repairs a removed key and follows a moved folder.
 */
private fun register() {
    runCatching { registerIdentity(toastIcon()) }
    exe?.let { path -> runCatching { registerScheme(path) } }
}

/** The build's alfiere.ico among the app's resources, which `run` and the packaged app both have. */
private fun toastIcon(): String? =
    System.getProperty("compose.application.resources.dir")
        ?.let { File(it, "alfiere.ico") }
        ?.takeIf { it.isFile }
        ?.absolutePath

/** The window's icon, rendered from the logo at build time; light or dark like the system. */
private fun windowIcon(dark: Boolean): Painter? =
    Thread.currentThread().contextClassLoader
        .getResourceAsStream(if (dark) "icon-dark.png" else "icon-light.png")
        ?.use { BitmapPainter(Image.makeFromEncoded(it.readBytes()).toComposeImageBitmap()) }
