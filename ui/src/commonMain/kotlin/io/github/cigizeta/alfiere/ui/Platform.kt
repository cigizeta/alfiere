package io.github.cigizeta.alfiere.ui

import io.github.cigizeta.alfiere.core.checker.SourceReport
import io.github.cigizeta.alfiere.core.store.Store
import kotlinx.coroutines.flow.StateFlow

/** What the shared screens need from the app they run in. */
interface Platform {
    val store: Store

    /**
     * Runs one check now (network, database, check log), for "Check now". A new game pops up a
     * notification like a background check's: alfiere works through notifications, open or not.
     */
    suspend fun checkNow(): List<SourceReport>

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
