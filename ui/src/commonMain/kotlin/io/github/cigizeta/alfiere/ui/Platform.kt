package io.github.cigizeta.alfiere.ui

import io.github.cigizeta.alfiere.core.checker.SourceReport
import io.github.cigizeta.alfiere.core.store.Store
import kotlinx.coroutines.flow.StateFlow

/** What the shared screens need from the app they run in. */
interface Platform {
    val store: Store

    /**
     * Runs one check now (network, database, check log). It shows no notification: alfiere is
     * open, and the Events screen shows what is new.
     */
    suspend fun checkNow(): List<SourceReport>

    /**
     * Changes each time alfiere is opened after the start: the window raised, the app back in the
     * foreground. Each change, and the start, runs a check.
     */
    val opened: StateFlow<Int>

    /**
     * Whether alfiere is on screen: the window not minimized, the app in the foreground. While it
     * is, a check runs every 5 minutes, so the games shown stay fresh.
     */
    val visible: StateFlow<Boolean>

    /** [at] as a local timestamp for the check log, such as "2026-11-23 09:42:07 CET". */
    fun timestamp(at: Long): String

    /** Changes when a background check changed the database while alfiere was open. */
    val refreshes: StateFlow<Int>

    /** Changes when the user arrives from a notification: the Events tab is shown. */
    val showEvents: StateFlow<Int>

    /** Platform help in Settings: a sentence and, optionally, a button that opens a system page. */
    val help: List<HelpItem>
}

class HelpItem(val text: String, val action: String? = null, val run: (() -> Unit)? = null)
