package com.dickshmiggletm.androllama.data.repository

import com.dickshmiggletm.androllama.data.api.ChatMessage
import com.dickshmiggletm.androllama.data.api.ChatRequest
import com.dickshmiggletm.androllama.data.api.ChatResponse
import com.dickshmiggletm.androllama.data.api.ModelOptions
import com.dickshmiggletm.androllama.data.api.OllamaClient
import com.dickshmiggletm.androllama.data.api.OllamaTool
import com.dickshmiggletm.androllama.data.db.dao.ConversationDao
import com.dickshmiggletm.androllama.data.db.entities.ConversationEntity
import com.dickshmiggletm.androllama.data.db.entities.MessageEntity
import com.dickshmiggletm.androllama.data.preferences.AppPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChatRepository @Inject constructor(
    private val ollamaClient: OllamaClient,
    private val conversationDao: ConversationDao,
    private val preferences: AppPreferences
) {

    // ── Streaming Chat ────────────────────────────────────────────────────────

    fun streamChat(
        messages: List<ChatMessage>,
        model: String,
        tools: List<OllamaTool>? = null,
        options: ModelOptions? = null
    ): Flow<ChatResponse> {
        val request = ChatRequest(
            model = model,
            messages = messages,
            stream = true,
            tools = tools,
            options = options,
            keepAlive = "5m"
        )
        return ollamaClient.streamChat(request)
    }

    // ── Conversation CRUD ─────────────────────────────────────────────────────

    fun getAllConversations() = conversationDao.getAllConversations()

    suspend fun getConversation(id: String) = conversationDao.getConversationById(id)

    suspend fun createConversation(
        title: String = "New Chat",
        model: String,
        systemPrompt: String? = null
    ): ConversationEntity {
        val conversation = ConversationEntity(
            id = UUID.randomUUID().toString(),
            title = title,
            model = model,
            systemPrompt = systemPrompt
        )
        conversationDao.insertConversation(conversation)
        return conversation
    }

    suspend fun updateConversationTitle(id: String, title: String) {
        conversationDao.updateConversationTitle(id, title, System.currentTimeMillis())
    }

    suspend fun pinConversation(id: String, pinned: Boolean) {
        conversationDao.pinConversation(id, pinned)
    }

    suspend fun deleteConversation(id: String) {
        conversationDao.deleteConversationById(id)
    }

    suspend fun deleteAllConversations() {
        conversationDao.deleteAllConversations()
    }

    // ── Message CRUD ──────────────────────────────────────────────────────────

    fun getMessages(conversationId: String) =
        conversationDao.getMessagesForConversation(conversationId)

    suspend fun getMessagesOnce(conversationId: String) =
        conversationDao.getMessagesForConversationOnce(conversationId)

    suspend fun addMessage(
        conversationId: String,
        role: String,
        content: String,
        toolCallsJson: String? = null,
        toolName: String? = null,
        totalDuration: Long? = null,
        evalCount: Int? = null,
        isError: Boolean = false
    ): MessageEntity {
        val message = MessageEntity(
            id = UUID.randomUUID().toString(),
            conversationId = conversationId,
            role = role,
            content = content,
            toolCallsJson = toolCallsJson,
            toolName = toolName,
            totalDuration = totalDuration,
            evalCount = evalCount,
            isError = isError
        )
        conversationDao.insertMessage(message)
        // Update conversation timestamp
        conversationDao.getConversationById(conversationId)?.let { conv ->
            conversationDao.updateConversation(conv.copy(updatedAt = System.currentTimeMillis()))
        }
        return message
    }

    suspend fun updateMessage(messageId: String, content: String) {
        conversationDao.updateMessageContent(messageId, content)
    }

    suspend fun deleteMessage(messageId: String) {
        conversationDao.deleteMessage(messageId)
    }

    // ── Model Options from Preferences ────────────────────────────────────────

    suspend fun buildModelOptions(): ModelOptions {
        val prefs = preferences.getAllSettings()
        return ModelOptions(
            temperature = prefs["temperature"] as? Float,
            numCtx = prefs["numCtx"] as? Int,
            numThread = prefs["numThreads"] as? Int
        )
    }

    suspend fun getActiveModel(): String = preferences.activeModelFlow.first()
    suspend fun getSystemPrompt(): String = preferences.systemPromptFlow.first()
}
