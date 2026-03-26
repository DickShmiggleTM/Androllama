package com.dickshmiggletm.androllama.data.repository

import com.dickshmiggletm.androllama.data.db.dao.ToolDao
import com.dickshmiggletm.androllama.data.db.entities.ToolEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ToolRepository @Inject constructor(
    private val toolDao: ToolDao
) {
    fun getAllTools(): Flow<List<ToolEntity>> = toolDao.getAllTools()

    fun getEnabledTools(): Flow<List<ToolEntity>> = toolDao.getEnabledTools()

    suspend fun getToolById(id: String): ToolEntity? = toolDao.getToolById(id)

    suspend fun getToolByName(name: String): ToolEntity? = toolDao.getToolByName(name)

    suspend fun createTool(
        name: String,
        description: String,
        commandType: String,
        commandContent: String,
        inputSchemaJson: String,
        outputSchemaJson: String? = null,
        tags: String = "",
        timeoutSeconds: Int = 30,
        requiresNetwork: Boolean = false,
        author: String? = null,
        iconName: String? = null
    ): ToolEntity {
        val tool = ToolEntity(
            id = UUID.randomUUID().toString(),
            name = name,
            description = description,
            commandType = commandType,
            commandContent = commandContent,
            inputSchemaJson = inputSchemaJson,
            outputSchemaJson = outputSchemaJson,
            tags = tags,
            timeoutSeconds = timeoutSeconds,
            requiresNetwork = requiresNetwork,
            author = author,
            iconName = iconName
        )
        toolDao.insertTool(tool)
        return tool
    }

    suspend fun updateTool(tool: ToolEntity) = toolDao.updateTool(tool)

    suspend fun deleteTool(id: String) = toolDao.deleteToolById(id)

    suspend fun setToolEnabled(id: String, enabled: Boolean) =
        toolDao.setToolEnabled(id, enabled)

    suspend fun recordToolUse(id: String) =
        toolDao.recordToolUse(id)

    suspend fun seedBuiltinTools(tools: List<ToolEntity>) {
        toolDao.insertTools(tools)
    }
}
