package io.github.cigizeta.alfiere.desktop

import io.github.cigizeta.alfiere.desktop.toast.APP_ID
import java.util.concurrent.TimeUnit

/**
 * The background checks: a per-user Task Scheduler task running `alfiere.exe --check` every 15
 * minutes, the same pace as Android's WorkManager minimum,
 * always on. schtasks.exe is started directly, never through a shell, and needs no admin rights
 * for a task of the current user. The task is named after alfiere's reverse-domain identity, so
 * no other program's task can share its name, and the release and the dev build each have their
 * own; it sits at the top level, since schtasks can create a task folder but cannot delete one.
 */
object ScheduledTask {
    private val TASK = APP_ID

    /**
     * Creates the task, or replaces it (`/F`) so it points at [exe] even if the folder moved, and
     * runs at the current interval even if an older alfiere created it hourly.
     */
    fun ensure(exe: String): String? =
        schtasks("/Create", "/F", "/SC", "MINUTE", "/MO", "15", "/TN", TASK, "/TR", "\"$exe\" --check")

    /** Deletes the task; no error if it does not exist. */
    fun delete(): String? =
        if (schtasks("/Query", "/TN", TASK) != null) null else schtasks("/Delete", "/F", "/TN", TASK)

    /** Returns an error message, or null on success. */
    private fun schtasks(vararg args: String): String? =
        try {
            val process = ProcessBuilder(listOf("schtasks.exe") + args).redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().readText()
            when {
                !process.waitFor(30, TimeUnit.SECONDS) -> {
                    process.destroy()
                    "schtasks timed out"
                }
                process.exitValue() != 0 -> "schtasks failed (${process.exitValue()}): ${output.trim()}"
                else -> null
            }
        } catch (e: Exception) {
            e.message ?: "cannot start schtasks.exe"
        }
}
