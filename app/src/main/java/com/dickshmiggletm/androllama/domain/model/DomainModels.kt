package com.dickshmiggletm.androllama.domain.model

import com.dickshmiggletm.androllama.data.db.entities.ConversationEntity
import com.dickshmiggletm.androllama.data.db.entities.MessageEntity
import com.dickshmiggletm.androllama.data.db.entities.ToolEntity

// ─── Conversation Domain Models ───────────────────────────────────────────────

data class Conversation(
    val id: String,
    val title: String,
    val model: String,
    val createdAt: Long,
    val updatedAt: Long,
    val systemPrompt: String?,
    val isPinned: Boolean,
    val messageCount: Int = 0
)

fun ConversationEntity.toDomain(messageCount: Int = 0) = Conversation(
    id = id, title = title, model = model, createdAt = createdAt,
    updatedAt = updatedAt, systemPrompt = systemPrompt, isPinned = isPinned,
    messageCount = messageCount
)

// ─── Message Domain Models ────────────────────────────────────────────────────

enum class MessageRole { USER, ASSISTANT, SYSTEM, TOOL }

data class Message(
    val id: String,
    val conversationId: String,
    val role: MessageRole,
    val content: String,
    val createdAt: Long,
    val toolCallsJson: String?,
    val toolName: String?,
    val totalDuration: Long?,
    val evalCount: Int?,
    val isError: Boolean,
    val isStreaming: Boolean = false  // in-memory only, for UI
)

fun MessageEntity.toDomain() = Message(
    id = id, conversationId = conversationId,
    role = when (role) {
        "user" -> MessageRole.USER
        "assistant" -> MessageRole.ASSISTANT
        "system" -> MessageRole.SYSTEM
        "tool" -> MessageRole.TOOL
        else -> MessageRole.USER
    },
    content = content, createdAt = createdAt,
    toolCallsJson = toolCallsJson, toolName = toolName,
    totalDuration = totalDuration, evalCount = evalCount, isError = isError
)

// ─── Tool Domain Models ───────────────────────────────────────────────────────

enum class ToolCommandType(val display: String) {
    SHELL("Shell Script"),
    PYTHON("Python"),
    NODE("Node.js"),
    BUILTIN("Built-in")
}

data class Tool(
    val id: String,
    val name: String,
    val description: String,
    val version: String,
    val author: String?,
    val commandType: ToolCommandType,
    val commandContent: String,
    val inputSchemaJson: String,
    val isEnabled: Boolean,
    val isBuiltin: Boolean,
    val createdAt: Long,
    val lastUsed: Long?,
    val useCount: Int,
    val timeoutSeconds: Int,
    val requiresNetwork: Boolean,
    val tags: List<String>,
    val iconName: String?
)

fun ToolEntity.toDomain() = Tool(
    id = id, name = name, description = description, version = version, author = author,
    commandType = when (commandType) {
        "python", "python3" -> ToolCommandType.PYTHON
        "node" -> ToolCommandType.NODE
        "builtin" -> ToolCommandType.BUILTIN
        else -> ToolCommandType.SHELL
    },
    commandContent = commandContent, inputSchemaJson = inputSchemaJson,
    isEnabled = isEnabled, isBuiltin = isBuiltin, createdAt = createdAt,
    lastUsed = lastUsed, useCount = useCount, timeoutSeconds = timeoutSeconds,
    requiresNetwork = requiresNetwork,
    tags = tags.split(",").filter { it.isNotBlank() },
    iconName = iconName
)

// ─── RAG Domain Models ────────────────────────────────────────────────────────

data class RagDocument(
    val id: String,
    val name: String,
    val path: String,
    val mimeType: String,
    val fileSize: Long,
    val chunkCount: Int,
    val embeddingModel: String,
    val createdAt: Long,
    val isIndexed: Boolean,
    val tags: List<String>,
    val collectionName: String
)

// ─── Chat State ───────────────────────────────────────────────────────────────

sealed class ChatEvent {
    data class TokenReceived(val token: String) : ChatEvent()
    data class ToolCallDetected(val toolName: String, val args: Map<String, Any>) : ChatEvent()
    data class ToolResultReady(val toolName: String, val result: String) : ChatEvent()
    data class MessageCompleted(val message: Message) : ChatEvent()
    data class Error(val message: String, val cause: Throwable? = null) : ChatEvent()
    object StreamStarted : ChatEvent()
    object StreamEnded : ChatEvent()
}

// ─── Connection Status ────────────────────────────────────────────────────────

sealed class ConnectionStatus {
    object Connected : ConnectionStatus()
    object Connecting : ConnectionStatus()
    data class Disconnected(val reason: String = "") : ConnectionStatus()
    data class Error(val message: String) : ConnectionStatus()
}
