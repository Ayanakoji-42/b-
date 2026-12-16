package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CadenceDao {
    @Query("SELECT * FROM daily_check_ins ORDER BY dateKey DESC")
    fun observeAllCheckIns(): Flow<List<DailyCheckInEntity>>

    @Query("SELECT * FROM daily_check_ins WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getCheckInOnce(dateKey: String): DailyCheckInEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheckIn(entity: DailyCheckInEntity)

    @Query("SELECT * FROM focus_sessions ORDER BY startTimestampMillis DESC")
    fun observeAllFocusSessions(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions ORDER BY startTimestampMillis DESC")
    suspend fun getAllFocusSessionsOnce(): List<FocusSessionEntity>

    @Query("SELECT * FROM focus_sessions WHERE id = :id LIMIT 1")
    suspend fun getFocusSessionById(id: String): FocusSessionEntity?

    @Query("SELECT * FROM focus_sessions WHERE dateKey = :dateKey ORDER BY startTimestampMillis DESC")
    suspend fun getSessionsForDateOnce(dateKey: String): List<FocusSessionEntity>

    @Query("SELECT COALESCE(SUM(actualFocusedSeconds), 0) FROM focus_sessions WHERE dateKey = :dateKey")
    suspend fun getFocusedSecondsForDateOnce(dateKey: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFocusSessionIgnore(session: FocusSessionEntity): Long

    @Transaction
    suspend fun recordFocusSessionAndSyncDailySummary(session: FocusSessionEntity): Boolean {
        val insertedRowId = insertFocusSessionIgnore(session)
        if (insertedRowId == -1L) {
            return false
        }
        val totalSeconds = getFocusedSecondsForDateOnce(session.dateKey)
        val totalMinutes = (totalSeconds / 60).coerceIn(0, 1440)
        val existing = getCheckInOnce(session.dateKey)
        val summaryTitle = session.taskName.ifBlank {
            existing?.focusInputSummary?.takeIf { it.isNotBlank() } ?: session.category.ifBlank { "Focus Session" }
        }
        upsertCheckIn(
            DailyCheckInEntity(
                dateKey = session.dateKey,
                productiveMinutes = totalMinutes,
                focusInputSummary = summaryTitle,
                energyTag = existing?.energyTag ?: "Focused",
                updatedAtMillis = System.currentTimeMillis(),
            ),
        )
        return true
    }

    @Query("SELECT * FROM app_category_rules")
    fun observeAllAppRules(): Flow<List<AppCategoryRuleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppRule(rule: AppCategoryRuleEntity)
}
