package com.yournote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Structural check over the registered [AppDatabase.MIGRATIONS] chain: every
 * upgrade step is present, numbered consecutively, and the chain reaches the
 * current database version. A missing or mis-numbered migration would otherwise
 * fall through to a destructive fallback on a real device, so this catches the
 * regression at build time.
 *
 * Room's [androidx.room.migration.Migration] exposes `startVersion`/`endVersion`
 * as plain public properties, so this runs on the JUnit runner without an
 * emulator. A real SQLite schema replay still needs `room-testing` + exported
 * schemas; that is a separate instrumentation-level check.
 */
class AppDatabaseMigrationTest {

    @Test
    fun `migration chain is consecutive from 8 to 20`() {
        val migrations = AppDatabase.MIGRATIONS
        assertTrue("at least one migration is registered", migrations.isNotEmpty())

        // First step upgrades from the earliest version the chain covers.
        assertEquals(8, migrations.first().startVersion)

        for (i in migrations.indices) {
            val m = migrations[i]
            assertTrue("step ${m.startVersion} must upgrade forward", m.endVersion > m.startVersion)
            if (i > 0) {
                assertEquals(
                    "migration ${migrations[i - 1].endVersion} must feed migration ${m.startVersion}",
                    migrations[i - 1].endVersion,
                    m.startVersion
                )
            }
        }

        // Keep this in sync with @Database(version = ...) in AppDatabase.kt.
        assertEquals(20, migrations.last().endVersion)
    }

    @Test
    fun `no two migrations share the same start version`() {
        val starts = AppDatabase.MIGRATIONS.map { it.startVersion }
        assertEquals(starts.size, starts.toSet().size)
    }
}
