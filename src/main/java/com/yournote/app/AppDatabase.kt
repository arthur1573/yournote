package com.yournote.app

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Note::class, NoteVersion::class, TemplateEntity::class, Feed::class, FeedItem::class],
    version = 21,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun feedDao(): FeedDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        // v8 -> v9: add soft-delete column for the trash feature.
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN deletedAt INTEGER")
            }
        }

        // v9 -> v10: add createdAt/updatedAt columns for sorting by create/modify time.
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN createdAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE notes ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE notes SET createdAt = timestamp, updatedAt = timestamp")
            }
        }

        // v10 -> v11: add pinned (pin to top) and color (per-note color label).
        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN pinned INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE notes ADD COLUMN color INTEGER NOT NULL DEFAULT 0")
            }
        }

        // v11 -> v12: add per-paragraph indentation (render-level, kept out of
        // the content text so auto-wrapping is preserved).
        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN indents TEXT NOT NULL DEFAULT ''")
            }
        }

        // v12 -> v13: add per-note reminder timestamp (null = no reminder).
        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN reminderAt INTEGER")
            }
        }

        // v13 -> v14: version history — automatic snapshots of notes.
        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS note_versions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        noteId INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        content TEXT NOT NULL,
                        indents TEXT NOT NULL DEFAULT '',
                        createdAt INTEGER NOT NULL,
                        FOREIGN KEY(noteId) REFERENCES notes(id) ON DELETE CASCADE
                    )"""
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_note_versions_noteId ON note_versions(noteId)")
            }
        }

        // v14 -> v15: template library — built-in + user templates.
        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS templates (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        content TEXT NOT NULL,
                        isSystem INTEGER NOT NULL,
                        sortOrder INTEGER NOT NULL
                    )"""
                )
            }
        }

        // v15 -> v16: tags become metadata shown under the title. The column is
        // empty for existing notes; noteTags() falls back to parsing the legacy
        // #tag lines until the note is saved again.
        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN tags TEXT NOT NULL DEFAULT ''")
            }
        }

        // v16 -> v17: RSS feed subscriptions.
        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS feeds (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        url TEXT NOT NULL UNIQUE,
                        title TEXT NOT NULL,
                        lastFetched INTEGER NOT NULL DEFAULT 0
                    )"""
                )
            }
        }

        // v17 -> v18: hidden flag — imported chapter notes live in the DB but
        // stay out of the note list, reachable only from the TOC note.
        val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN hidden INTEGER NOT NULL DEFAULT 0")
            }
        }

        // v18 -> v19: per-feed article ledger, so refreshing a feed stops
        // re-importing articles it has already delivered.
        val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS feed_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        feedId INTEGER NOT NULL,
                        itemKey TEXT NOT NULL,
                        noteId INTEGER NOT NULL DEFAULT 0,
                        addedAt INTEGER NOT NULL DEFAULT 0
                    )"""
                )
                db.execSQL(
                    """CREATE UNIQUE INDEX IF NOT EXISTS index_feed_items_feedId_itemKey
                       ON feed_items (feedId, itemKey)"""
                )
            }
        }

        // v19 -> v20: sync conflict flags. The winner keeps conflict=1 with an
        // empty conflictOf; the retained losing version is a local-only copy
        // whose conflictOf points back at the winner's uuid.
        val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN conflict INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE notes ADD COLUMN conflictOf TEXT NOT NULL DEFAULT ''")
            }
        }

        // v20 -> v21: Gmail inbox feed was removed. Drop its preset subscription
        // row and its article ledger; imported message notes are left untouched.
        val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "DELETE FROM feed_items WHERE feedId IN " +
                        "(SELECT id FROM feeds WHERE url = 'gmail://inbox')"
                )
                db.execSQL("DELETE FROM feeds WHERE url = 'gmail://inbox'")
            }
        }

        /** Every registered upgrade step, in order. The schema test walks this
         *  list to catch a missing or mis-numbered migration before release. */
        val MIGRATIONS: List<Migration> = listOf(
            MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12,
            MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16,
            MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20,
            MIGRATION_20_21
        )

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "notes-database"
                )
                .addMigrations(*MIGRATIONS.toTypedArray())
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
