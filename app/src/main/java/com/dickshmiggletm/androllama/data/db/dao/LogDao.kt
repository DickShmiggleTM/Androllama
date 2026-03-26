package com.dickshmiggletm.androllama.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.dickshmiggletm.androllama.data.db.entities.AppLogEntity
import com.dickshmiggletm.androllama.data.db.entities.WebSearchCacheEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LogDao {

    @Insert
    suspend fun insertLog(log: AppLogEntity)

    @Query("SELECT * FROM app_logs ORDER BY created_at DESC LIMIT :limit")
    fun getRecentLogs(limit: Int = 500): Flow<List<AppLogEntity>>

    @Query("SELECT * FROM app_logs WHERE level = :level ORDER BY created_at DESC LIMIT :limit")
    fun getLogsByLevel(level: String, limit: Int = 200): Flow<List<AppLogEntity>>

    @Query("DELETE FROM app_logs WHERE created_at < :before")
    suspend fun pruneOldLogs(before: Long)

    @Query("DELETE FROM app_logs")
    suspend fun clearAllLogs()

    @Query("SELECT COUNT(*) FROM app_logs WHERE level = 'ERROR' AND created_at > :since")
    suspend fun getErrorCountSince(since: Long): Int
}

@Dao
interface WebSearchCacheDao {

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun insertCache(entry: WebSearchCacheEntity)

    @Query("SELECT * FROM web_search_cache WHERE query = :query AND expires_at > :now")
    suspend fun getCachedResult(query: String, now: Long = System.currentTimeMillis()): WebSearchCacheEntity?

    @Query("DELETE FROM web_search_cache WHERE expires_at < :now")
    suspend fun pruneExpired(now: Long = System.currentTimeMillis())
}
