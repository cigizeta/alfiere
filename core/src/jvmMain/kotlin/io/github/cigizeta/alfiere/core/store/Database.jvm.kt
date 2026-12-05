package io.github.cigizeta.alfiere.core.store

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.io.File
import java.util.Properties

/**
 * The store in [dir]/alfiere.db, created or migrated as needed. The window and the background
 * task open the same file; SQLite serializes their writes, and each check is short.
 */
fun desktopStore(dir: File): Store {
    dir.mkdirs()
    val url = "jdbc:sqlite:" + File(dir, "alfiere.db").absolutePath
    // busy_timeout: wait for the other process's write instead of failing at once.
    val properties = Properties().apply { setProperty("busy_timeout", "10000") }
    return Store(JdbcSqliteDriver(url, properties, AlfiereDatabase.Schema))
}
