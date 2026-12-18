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
import io.github.cigizeta.alfiere.core.checker.Delivery
import io.github.cigizeta.alfiere.core.checker.Notifier
import io.github.cigizeta.alfiere.core.state.NOTIFICATION_TITLE
import io.github.cigizeta.alfiere.core.state.PlayingGame
import io.github.cigizeta.alfiere.core.state.notificationCount
import io.github.cigizeta.alfiere.core.state.notificationNames
import io.github.cigizeta.alfiere.core.http.Http
import io.github.cigizeta.alfiere.core.store.desktopStore
import io.github.cigizeta.alfiere.desktop.toast.APP_ID
import io.github.cigizeta.alfiere.desktop.toast.SCHEME
import io.github.cigizeta.alfiere.desktop.toast.registerIdentity
import io.github.cigizeta.alfiere.desktop.toast.registerScheme
import io.github.cigizeta.alfiere.desktop.toast.removeToast
import io.github.cigizeta.alfiere.desktop.toast.showToast
import io.github.cigizeta.alfiere.desktop.toast.toastShowing
import io.github.cigizeta.alfiere.desktop.toast.unregisterAll
import io.github.cigizeta.alfiere.ui.App
import io.github.cigizeta.alfiere.ui.Platform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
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
 * alfiere's one toast: the watched names playing now. A new game pops it up, whether the
 * alfiere window is open or not, since alfiere works through notifications; games ending update
 * it silently in the Notification Center, or remove it when none is left, and a dismissed toast
 * stays dismissed until the next new game. Clicking it opens alfiere's Radar screen through the
 * `alfiere:` scheme, or raises an open window on Radar; under `run`, without an exe, it opens the
 * first game's board instead.
 */
private val toastNotifier = object : Notifier {
    override fun show(games: List<PlayingGame>, delivery: Delivery) {
        // Reading the history can fail; then no silent update rather than one the user dismissed.
        if (delivery == Delivery.UPDATE && !runCatching { toastShowing() }.getOrDefault(false)) return
        val launch = if (exe != null) "$SCHEME:events" else games.first().link
        // The names wrap over the body's four lines at most; the count goes in the footnote,
        // which that limit leaves out, so it shows even when the names are cut.
        showToast(
            NOTIFICATION_TITLE,
            listOf(notificationNames(games)),
            launch,
            popup = delivery == Delivery.POP_UP,
            footnote = notificationCount(games),
        )
    }

    override fun clear() = removeToast()
}

private val logTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z")
private val shortTime = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
private val shortDateTime = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT)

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
        "--sample-toast" -> {
            // For development (`./gradlew :desktopApp:sampleToast`): the toast with sample games,
            // so its layout can be seen without waiting for a real game. Unlike a check's, a
            // failure here is not swallowed: it ends the run with its stack trace.
            registerIdentity(toastIcon())
            // Enough names to wrap, one of them playing twice, so the toast shows the count too.
            fun game(white: String, black: String, source: String, vararg watchedBy: String) =
                PlayingGame(source, "Sample", white, black, true, false, "https://$source", isNew = true, watchedBy = watchedBy.toList())
            toastNotifier.show(
                listOf(
                    game("Sample Engine 1.2.3", "Opponent 4.5", "ccrl.live", "Sample Engine"),
                    game("Opponent 2.0", "Sample Engine 1.2.3", "tcec-chess.com", "Sample Engine"),
                    game("Another Engine 3.1", "Third Engine 7", "myracle.cc", "Another Engine", "Third Engine"),
                    game("Engine With A Long Name 2026", "Opponent 6.7", "ccrl.live", "Engine With A Long Name"),
                    game("Fifth Engine 5", "Opponent 8.0", "ccrl.live", "Fifth Engine"),
                ),
                Delivery.POP_UP,
            )
            return
        }
        "--check" -> {
            // The background task: one check, its toast if any, exit. No window of its own.
            // A failure must not escape: the exe's launcher would show "Failed to launch JVM" to
            // someone who never started alfiere. It goes to check-error.log in the data folder.
            try {
                register()
                val store = desktopStore(dataDir())
                val http = Http(store)
                try {
                    runBlocking { Checker(store, http, toastNotifier, System::currentTimeMillis).check() }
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
    exe?.let { path -> thread(isDaemon = true) { ScheduledTask.ensure(path)?.let(System.err::println) } }

    val store = desktopStore(dataDir())
    val http = Http(store)
    val raises = MutableStateFlow(0)
    val updates = MutableStateFlow(0)
    instance.listen { message ->
        when (message) {
            Instance.RAISE -> raises.update { it + 1 }
            Instance.UPDATE -> updates.update { it + 1 }
        }
    }

    val platform = object : Platform {
        override val store = store
        // "Check now": the user asked, so a new game only updates a toast still showing.
        override suspend fun checkNow() = Checker(store, http, toastNotifier, System::currentTimeMillis).check(manual = true)
        // Short, in the system's own format, as on Android: three source lines would make the
        // full "2026-11-23 09:42:07 CET" heavy. The time alone for today, else the date too.
        override fun timestamp(at: Long): String =
            (if (isToday(at)) shortTime else shortDateTime).format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))
        override fun isToday(at: Long): Boolean =
            Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate() == LocalDate.now()
        override fun now(): Long = System.currentTimeMillis()
        // A raise comes from a toast click or a second start: show Radar, without a check.
        override val showRadar = raises
        override val refreshes = updates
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
