package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CadenceDao {
    @Query("SELECT * FROM daily_check_ins ORDER BY dateKey DESC")
    fun observeAllCheckIns(): Flow<List<DailyCheckInEntity>>

    @Query("SELECT * FROM daily_check_ins WHERE dateKey = :dateKey LIMIT 1")
    fun observeCheckIn(dateKey: String): Flow<DailyCheckInEntity?>

    @Query("SELECT * FROM daily_check_ins WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getCheckInOnce(dateKey: String): DailyCheckInEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheckIn(entity: DailyCheckInEntity)

    @Query("DELETE FROM daily_check_ins WHERE dateKey = :dateKey")
    suspend fun deleteCheckIn(dateKey: String)

    @Query("SELECT * FROM app_category_rules")
    fun observeAllAppRules(): Flow<List<AppCategoryRuleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppRule(rule: AppCategoryRuleEntity)
}
