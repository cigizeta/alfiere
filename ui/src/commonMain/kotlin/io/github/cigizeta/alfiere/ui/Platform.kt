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
     * [at] as a local time for the Radar's source lines, in the system's short format: the time
     * alone for today ("08:05"), else the date too.
     */
    fun timestamp(at: Long): String

    /** Whether [at] is today, local time: the source lines say "at" a time, else "on" a date. */
    fun isToday(at: Long): Boolean

    /** The current time, in epoch milliseconds: whether a source's pause is still on. */
    fun now(): Long

    /** Changes when a background check changed the database while alfiere was open. */
    val refreshes: StateFlow<Int>

    /** Changes when the user arrives from a notification: the Radar tab is shown. */
    val showRadar: StateFlow<Int>

    /**
     * The phone's layout: Radar and Settings in a bottom navigation bar, as phone apps have them,
     * and wider gaps between the Radar rows. Otherwise (Windows) a navigation rail on the left. The rows
     * themselves are the same on both.
     */
    val phoneLayout: Boolean get() = false
}
