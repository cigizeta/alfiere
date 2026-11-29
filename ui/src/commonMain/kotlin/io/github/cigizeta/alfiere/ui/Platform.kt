package io.github.cigizeta.alfiere.ui

import io.github.cigizeta.alfiere.core.checker.SourceReport
import io.github.cigizeta.alfiere.core.store.Store
import kotlinx.coroutines.flow.StateFlow

/** What the shared screens need from the app they run in. */
interface Platform {
    val store: Store

    /**
     * Runs one check now (network, database, check log). Its changes pop up a notification like a
     * background check's: alfiere works through notifications, open or not.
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

    /**
     * [at] as a local timestamp for the Radar screen's "Last checked at", such as
     * "2026-11-23 09:42:07 CET" on Windows or "08:05" for today on a phone.
     */
    fun timestamp(at: Long): String

    /** Changes when a background check changed the database while alfiere was open. */
    val refreshes: StateFlow<Int>

    /** Changes when the user arrives from a notification: the Radar tab is shown. */
    val showRadar: StateFlow<Int>

    /**
     * The phone's layout: Radar and Settings in a bottom navigation bar, as phone apps have them,
     * and wider gaps between the Radar rows. Otherwise (Windows) tabs at the top. The rows
     * themselves are the same on both.
     */
    val phoneLayout: Boolean get() = false
}
