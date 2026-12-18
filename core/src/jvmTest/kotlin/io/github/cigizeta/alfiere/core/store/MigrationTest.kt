package io.github.cigizeta.alfiere.core.store

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlin.test.Test
import kotlin.test.assertEquals

class MigrationTest {
    /** Losing the boards would make every running game new, and notify them all after an update. */
    @Test
    fun version7KeepsTheBoards() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        driver.execute(
            null,
            """CREATE TABLE boards (source TEXT NOT NULL, port INTEGER NOT NULL, white TEXT NOT NULL,
               black TEXT NOT NULL, event TEXT NOT NULL, link TEXT NOT NULL, seen_at INTEGER NOT NULL,
               game TEXT NOT NULL DEFAULT '', plies INTEGER, PRIMARY KEY (source, port))""",
            0,
        )
        driver.execute(
            null,
            "INSERT INTO boards VALUES ('ccrl.live', 16001, 'Alpha', 'Beta', 'Test Cup', 'https://ccrl.live/16001', 5, '16001', 80)",
            0,
        )

        AlfiereDatabase.Schema.migrate(driver, 6, 7)

        assertEquals(
            listOf(BoardRow("ccrl.live", 16001, "Alpha", "Beta", "Test Cup", "https://ccrl.live/16001", 5)),
            Store(driver).boards(),
        )
    }
}
