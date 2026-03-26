package com.dickshmiggletm.androllama.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.dickshmiggletm.androllama.data.db.entities.ToolEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ToolDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTool(tool: ToolEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTools(tools: List<ToolEntity>)

    @Update
    suspend fun updateTool(tool: ToolEntity)

    @Delete
    suspend fun deleteTool(tool: ToolEntity)

    @Query("SELECT * FROM tools ORDER BY use_count DESC, name ASC")
    fun getAllTools(): Flow<List<ToolEntity>>

    @Query("SELECT * FROM tools WHERE is_enabled = 1 ORDER BY use_count DESC, name ASC")
    fun getEnabledTools(): Flow<List<ToolEntity>>

    @Query("SELECT * FROM tools WHERE id = :id")
    suspend fun getToolById(id: String): ToolEntity?

    @Query("SELECT * FROM tools WHERE name = :name LIMIT 1")
    suspend fun getToolByName(name: String): ToolEntity?

    @Query("UPDATE tools SET is_enabled = :enabled WHERE id = :id")
    suspend fun setToolEnabled(id: String, enabled: Boolean)

    @Query("UPDATE tools SET use_count = use_count + 1, last_used = :timestamp WHERE id = :id")
    suspend fun recordToolUse(id: String, timestamp: Long = System.currentTimeMillis())

    @Query("SELECT * FROM tools WHERE tags LIKE '%' || :tag || '%'")
    fun getToolsByTag(tag: String): Flow<List<ToolEntity>>

    @Query("DELETE FROM tools WHERE id = :id")
    suspend fun deleteToolById(id: String)
}
