package com.livescope.app.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object LiveScopeDatabaseMigrations {
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE screen_recordings ADD COLUMN telegramChatId TEXT")
        }
    }

    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS cached_live_status (" +
                    "username TEXT PRIMARY KEY NOT NULL, " +
                    "displayName TEXT, " +
                    "profileImage TEXT, " +
                    "isLive INTEGER NOT NULL, " +
                    "title TEXT, " +
                    "viewerCount INTEGER, " +
                    "category TEXT, " +
                    "startedAtEpochMs INTEGER, " +
                    "sourceUrl TEXT, " +
                    "source TEXT, " +
                    "sourceDisclosure TEXT, " +
                    "lastCheckedAtEpochMs INTEGER NOT NULL" +
                    ")"
            )
        }
    }
}
