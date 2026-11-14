package com.neonnoir.Data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.neonnoir.Data.local.dao.HistoryDao
import com.neonnoir.Data.local.dao.WatchlistDao
import com.neonnoir.Data.local.entity.HistoryEntity
import com.neonnoir.Data.local.entity.WatchlistEntity

@Database(
    entities = [WatchlistEntity::class, HistoryEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    // Returns the WatchlistDao for watchlist operations
    abstract fun watchlistDao(): WatchlistDao

    // Returns the HistoryDao for history operations
    abstract fun historyDao(): HistoryDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            // Adds the runtime column to saved films without touching existing rows
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE watchlist ADD COLUMN runtimeMinutes INTEGER")
            }
        }
    }
}