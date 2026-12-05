package io.github.cigizeta.alfiere.desktop

import io.github.cigizeta.alfiere.core.Alfiere

/**
 * Which alfiere this is: the installed release or a development build, set by the build through
 * `-Dalfiere.channel=dev`. Each has its own identity (AppUserModelID, URL scheme, Task Scheduler
 * task), so both can be installed at once without repointing each other's task and links, and
 * its own name, so their toasts and windows tell them apart. No property means release, the safe
 * default for anything shipped.
 */
object Channel {
    /** The release's reverse-domain identity, also the name of its data folder. */
    const val RELEASE_ID = "io.github.cigizeta.alfiere"

    val dev: Boolean = System.getProperty("alfiere.channel") == "dev"

    /** The reverse-domain identity of this channel. */
    val id: String = if (dev) "$RELEASE_ID.dev" else RELEASE_ID

    /** The name people read: the toast header, the window title. */
    val name: String = if (dev) "${Alfiere.NAME} (dev)" else Alfiere.NAME
}
