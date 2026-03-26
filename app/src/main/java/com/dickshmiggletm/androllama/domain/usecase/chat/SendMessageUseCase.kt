package com.dickshmiggletm.androllama.domain.usecase.chat

import com.dickshmiggletm.androllama.data.api.ChatMessage
import com.dickshmiggletm.androllama.data.api.ModelOptions
import com.dickshmiggletm.androllama.data.repository.ChatRepository
import com.dickshmiggletm.androllama.data.repository.LogRepository
import com.dickshmiggletm.androllama.data.repository.RagRepository
import com.dickshmiggletm.androllama.data.repository.ToolExecutionEngine
import com.dickshmiggletm.androllama.data.repository.ToolRepository
import com.dickshmiggletm.androllama.data.repository.WebSearchRepository
import com.dickshmiggletm.androllama.domain.model.ChatEvent
import com.dickshmiggletm.androllama.domain.model.Message
import com.dickshmiggletm.androllama.domain.model.MessageRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID
import javax.inject.Inject

class SendMessageUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
    private val toolExecutionEngine: ToolExecutionEngine,
    private val ragRepository: RagRepository,
    private val webSearchRepository: WebSearchRepository,
    private val logRepository: LogRepository,
    private val preferences: com.dickshmiggletm.androllama.data.preferences.AppPreferences,
    private val json: Json
) {
    companion object {
        private const val TAG = "SendMessageUseCase"
        private const val MAX_TOOL_ITERATIONS = 5
    }

    operator fun invoke(
        conversationId: String,
        userMessage: String,
        model: String,
        systemPrompt: String,
        toolsEnabled: Boolean,
        ragEnabled: Boolean,
        webSearchEnabled: Boolean,
        options: ModelOptions? = null
    ): Flow<ChatEvent> = flow {

        emit(ChatEvent.StreamStarted)
        logRepository.i(TAG, "Starting chat for conversation: $conversationId")

        // 1. Retrieve conversation history
        val history = chatRepository.getMessagesOnce(conversationId)

        // 2. Build context from RAG if enabled
        var contextualSystem = systemPrompt
        if (ragEnabled) {
            val ragResults = ragRepository.search(userMessage, topK = preferences.ragTopKFlow.first())
            if (ragResults.isNotEmpty()) {
                val ragContext = ragResults.joinToString("\n\n---\n\n") { it.chunk.content }
                contextualSystem += "\n\n## Relevant Context\n$ragContext"
                logRepository.i(TAG, "Injected ${ragResults.size} RAG chunks into context")
            }
        }

        // 3. Build message list
        val messages = mutableListOf<ChatMessage>()
        if (contextualSystem.isNotBlank()) {
            messages.add(ChatMessage(role = "system", content = contextualSystem))
        }

        // Add history
        history.forEach { msg ->
            messages.add(ChatMessage(role = msg.role, content = msg.content))
        }

        // Add current user message
        messages.add(ChatMessage(role = "user", content = userMessage))

        // 4. Get tools if enabled
        val ollamaTools = if (toolsEnabled) {
            toolExecutionEngine.getOllamaTools()
        } else null

        // Also add web_search tool if web search is enabled
        val effectiveTools = buildEffectiveTools(ollamaTools, webSearchEnabled)

        // 5. Agentic loop — run until done or max iterations
        var iteration = 0
        var currentMessages = messages.toMutableList()
        var finalAssistantContent = StringBuilder()

        while (iteration < MAX_TOOL_ITERATIONS) {
            iteration++
            var accumulatedContent = StringBuilder()
            var toolCallsDetected = mutableListOf<Pair<String, Map<String, Any>>>()
            var isToolCall = false

            // Stream response
            chatRepository.streamChat(currentMessages, model, effectiveTools, options).collect { response ->
                response.message?.content?.let { token ->
                    if (token.isNotEmpty()) {
                        accumulatedContent.append(token)
                        emit(ChatEvent.TokenReceived(token))
                    }
                }

                response.message?.toolCalls?.let { toolCalls ->
                    if (toolCalls.isNotEmpty()) {
                        isToolCall = true
                        toolCalls.forEach { toolCall ->
                            toolCallsDetected.add(
                                toolCall.function.name to toolCall.function.arguments
                            )
                            emit(ChatEvent.ToolCallDetected(toolCall.function.name, toolCall.function.arguments))
                        }
                    }
                }
            }

            if (!isToolCall || toolCallsDetected.isEmpty()) {
                // Regular response — we're done
                finalAssistantContent = accumulatedContent
                break
            }

            // Add assistant message with tool calls
            currentMessages.add(ChatMessage(
                role = "assistant",
                content = accumulatedContent.toString()
            ))

            // Execute each tool call and collect results
            for ((toolName, toolArgs) in toolCallsDetected) {
                var toolResult = ""

                // Special handling for web_search
                if (toolName == "web_search" && webSearchEnabled) {
                    val query = toolArgs["query"]?.toString() ?: ""
                    val results = webSearchRepository.search(query)
                    toolResult = results.joinToString("\n\n") {
                        "**${it.title}**\n${it.snippet}\n${it.url}"
                    }
                    emit(ChatEvent.ToolResultReady(toolName, toolResult))
                } else {
                    // Execute via tool engine
                    toolExecutionEngine.executeTool(toolName, toolArgs).collect { progress ->
                        when (progress.status) {
                            com.dickshmiggletm.androllama.data.repository.ToolExecutionProgress.Status.COMPLETED -> {
                                toolResult = progress.message
                                emit(ChatEvent.ToolResultReady(toolName, toolResult))
                            }
                            com.dickshmiggletm.androllama.data.repository.ToolExecutionProgress.Status.FAILED -> {
                                toolResult = "Error: ${progress.message}"
                                emit(ChatEvent.ToolResultReady(toolName, toolResult))
                            }
                            else -> {} // progress updates
                        }
                    }
                }

                currentMessages.add(ChatMessage(
                    role = "tool",
                    content = toolResult
                ))
            }
        }

        emit(ChatEvent.StreamEnded)

        // Build final message for persistence
        val finalMessage = Message(
            id = UUID.randomUUID().toString(),
            conversationId = conversationId,
            role = MessageRole.ASSISTANT,
            content = finalAssistantContent.toString(),
            createdAt = System.currentTimeMillis(),
            toolCallsJson = null,
            toolName = null,
            totalDuration = null,
            evalCount = null,
            isError = false
        )
        emit(ChatEvent.MessageCompleted(finalMessage))
    }

    private fun buildEffectiveTools(
        toolList: List<com.dickshmiggletm.androllama.data.api.OllamaTool>?,
        webSearchEnabled: Boolean
    ): List<com.dickshmiggletm.androllama.data.api.OllamaTool>? {
        val effective = (toolList ?: emptyList()).toMutableList()
        if (webSearchEnabled) {
            effective.add(
                com.dickshmiggletm.androllama.data.api.OllamaTool(
                    function = com.dickshmiggletm.androllama.data.api.OllamaToolFunction(
                        name = "web_search",
                        description = "Search the web for current information on any topic",
                        parameters = com.dickshmiggletm.androllama.data.api.ToolParameters(
                            properties = mapOf(
                                "query" to com.dickshmiggletm.androllama.data.api.ToolProperty(
                                    type = "string",
                                    description = "The search query"
                                )
                            ),
                            required = listOf("query")
                        )
                    )
                )
            )
        }
        return effective.ifEmpty { null }
    }
}
