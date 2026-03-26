package com.dickshmiggletm.androllama.domain.usecase.chat

import com.dickshmiggletm.androllama.data.api.ChatMessage
import com.dickshmiggletm.androllama.data.api.ChatRequest
import com.dickshmiggletm.androllama.data.api.OllamaClient
import com.dickshmiggletm.androllama.data.repository.ChatRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Generates a short title for a conversation based on the first user message.
 */
class AutoTitleUseCase @Inject constructor(
    private val ollamaClient: OllamaClient,
    private val chatRepository: ChatRepository
) {
    suspend operator fun invoke(
        conversationId: String,
        firstUserMessage: String,
        model: String
    ): String {
        return runCatching {
            val request = ChatRequest(
                model = model,
                messages = listOf(
                    ChatMessage(
                        role = "system",
                        content = "Generate a short, descriptive title (max 6 words) for this conversation based on the user's message. Return only the title, no quotes or punctuation."
                    ),
                    ChatMessage(
                        role = "user",
                        content = firstUserMessage
                    )
                ),
                stream = true
            )

            val titleBuilder = StringBuilder()
            ollamaClient.streamChat(request).collect { response ->
                response.message?.content?.let { titleBuilder.append(it) }
            }
            titleBuilder.toString().trim().take(60)
        }.getOrElse {
            // Fallback: use first few words of user message
            firstUserMessage.take(40).trimEnd()
        }
    }
}
