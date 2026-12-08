package com.fullscreenreminders.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class ReminderDatabaseHelper(context: Context) : SQLiteOpenHelper(
    context,
    DB_NAME,
    null,
    DB_VERSION,
) {
    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS reminders (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                notes TEXT NOT NULL DEFAULT '',
                due_at_epoch_ms INTEGER NOT NULL,
                snoozed_until_epoch_ms INTEGER,
                timezone TEXT NOT NULL,
                recurrence_json TEXT NOT NULL,
                urgency TEXT NOT NULL,
                strict_dismiss_json TEXT NOT NULL,
                snooze_presets_json TEXT NOT NULL,
                sound_uri TEXT,
                source_json TEXT NOT NULL,
                source_key TEXT,
                status TEXT NOT NULL,
                enabled INTEGER NOT NULL DEFAULT 1,
                created_at_epoch_ms INTEGER NOT NULL,
                updated_at_epoch_ms INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS idx_reminders_source_key ON reminders(source_key) WHERE source_key IS NOT NULL",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_reminders_due ON reminders(due_at_epoch_ms)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS ics_feeds (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                url TEXT NOT NULL UNIQUE,
                default_urgency TEXT NOT NULL,
                default_strict_dismiss_json TEXT NOT NULL,
                lead_minutes INTEGER NOT NULL DEFAULT 5,
                enabled INTEGER NOT NULL DEFAULT 1,
                last_synced_epoch_ms INTEGER
            )
            """.trimIndent(),
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS device_calendars (
                calendar_id TEXT PRIMARY KEY,
                display_name TEXT NOT NULL,
                account_name TEXT NOT NULL DEFAULT '',
                enabled INTEGER NOT NULL DEFAULT 0,
                default_urgency TEXT NOT NULL,
                default_strict_dismiss_json TEXT NOT NULL,
                lead_minutes INTEGER NOT NULL DEFAULT 5
            )
            """.trimIndent(),
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Initial version 1
    }

    companion object {
        private const val DB_NAME = "fullscreen_reminders.db"
        private const val DB_VERSION = 1
    }
}
