package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        DailyCheckInEntity::class,
        FocusSessionEntity::class,
        AppCategoryRuleEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class CadenceDatabase : RoomDatabase() {
    abstract fun cadenceDao(): CadenceDao

    companion object {
        @Volatile
        private var INSTANCE: CadenceDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `focus_sessions` (
                        `id` TEXT NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `plannedDurationSeconds` INTEGER NOT NULL,
                        `actualFocusedSeconds` INTEGER NOT NULL,
                        `startTimestampMillis` INTEGER NOT NULL,
                        `endTimestampMillis` INTEGER NOT NULL,
                        `taskName` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `source` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_focus_sessions_dateKey` ON `focus_sessions` (`dateKey`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_focus_sessions_startTimestampMillis` ON `focus_sessions` (`startTimestampMillis`)",
                )
                // Preserve historical productive minutes logged in v1 daily_check_ins without fabricating data
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `focus_sessions` (
                        `id`, `dateKey`, `plannedDurationSeconds`, `actualFocusedSeconds`,
                        `startTimestampMillis`, `endTimestampMillis`,
                        `taskName`, `category`, `description`, `status`, `source`
                    )
                    SELECT
                        'legacy_' || `dateKey`,
                        `dateKey`,
                        `productiveMinutes` * 60,
                        `productiveMinutes` * 60,
                        `updatedAtMillis` - (`productiveMinutes` * 60000),
                        `updatedAtMillis`,
                        CASE WHEN LENGTH(TRIM(`focusInputSummary`)) > 0 THEN `focusInputSummary` ELSE 'Prior Focus Session' END,
                        'Deep Work',
                        'Preserved from earlier b² daily check-in record',
                        'COMPLETED',
                        'LEGACY_CHECKIN'
                    FROM `daily_check_ins`
                    WHERE `productiveMinutes` > 0
                    """.trimIndent(),
                )
            }
        }

        fun getInstance(context: Context): CadenceDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CadenceDatabase::class.java,
                    "cadence_local.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
