package com.dickshmiggletm.androllama.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dickshmiggletm.androllama.data.db.entities.ConversationEntity
import com.dickshmiggletm.androllama.data.db.entities.MessageEntity
import com.dickshmiggletm.androllama.data.preferences.AppPreferences
import com.dickshmiggletm.androllama.data.repository.ChatRepository
import com.dickshmiggletm.androllama.data.repository.LogRepository
import com.dickshmiggletm.androllama.data.repository.ModelRepository
import com.dickshmiggletm.androllama.domain.model.ChatEvent
import com.dickshmiggletm.androllama.domain.model.ConnectionStatus
import com.dickshmiggletm.androllama.domain.model.Message
import com.dickshmiggletm.androllama.domain.model.MessageRole
import com.dickshmiggletm.androllama.domain.model.toDomain
import com.dickshmiggletm.androllama.domain.usecase.chat.AutoTitleUseCase
import com.dickshmiggletm.androllama.domain.usecase.chat.SendMessageUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class ChatUiState(
    val conversation: ConversationEntity? = null,
    val messages: List<Message> = emptyList(),
    val inputText: String = "",
    val isLoading: Boolean = false,
    val streamingMessageId: String? = null,
    val streamingContent: String = "",
    val error: String? = null,
    val connectionStatus: ConnectionStatus = ConnectionStatus.Connecting,
    val availableModels: List<String> = emptyList(),
    val activeModel: String = "",
    val toolsEnabled: Boolean = true,
    val ragEnabled: Boolean = false,
    val webSearchEnabled: Boolean = false,
    val activeToolCalls: List<String> = emptyList(),
    val showModelPicker: Boolean = false,
    val showSystemPromptEditor: Boolean = false,
    val systemPrompt: String = ""
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val chatRepository: ChatRepository,
    private val modelRepository: ModelRepository,
    private val sendMessageUseCase: SendMessageUseCase,
    private val autoTitleUseCase: AutoTitleUseCase,
    private val preferences: AppPreferences,
    private val logRepository: LogRepository
) : ViewModel() {

    @Suppress("PropertyName")
    val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var streamingJob: Job? = null
    private var currentConversationId: String? = null
    private var messageCount = 0

    init {
        checkConnection()
        loadSettings()
    }

    private fun loadSettings() {
        viewModelScope.launch {
            val model = preferences.activeModelFlow.first()
            val systemPrompt = preferences.systemPromptFlow.first()
            val ragEnabled = preferences.ragEnabledFlow.first()
            val webSearchEnabled = preferences.webSearchEnabledFlow.first()
            val toolsEnabled = preferences.toolExecutionEnabledFlow.first()

            _uiState.update {
                it.copy(
                    activeModel = model,
                    systemPrompt = systemPrompt,
                    ragEnabled = ragEnabled,
                    webSearchEnabled = webSearchEnabled,
                    toolsEnabled = toolsEnabled
                )
            }
        }
    }

    fun loadConversation(conversationId: String) {
        currentConversationId = conversationId
        viewModelScope.launch {
            val conversation = chatRepository.getConversation(conversationId)
            _uiState.update { it.copy(conversation = conversation) }

            chatRepository.getMessages(conversationId).collect { entities ->
                val messages = entities.map { it.toDomain() }
                messageCount = messages.size
                _uiState.update { state ->
                    state.copy(messages = messages)
                }
            }
        }
    }

    fun setInputText(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun sendMessage() {
        val state = _uiState.value
        val text = state.inputText.trim()
        if (text.isBlank() || state.isLoading) return

        val conversationId = currentConversationId ?: return
        val model = state.activeModel.ifBlank {
            _uiState.update { it.copy(error = "No model selected. Please select a model in Models tab.") }
            return
        }

        _uiState.update { it.copy(inputText = "", isLoading = true, error = null) }

        viewModelScope.launch {
            // Persist user message
            chatRepository.addMessage(conversationId, "user", text)

            // Create streaming placeholder
            val streamId = UUID.randomUUID().toString()
            _uiState.update { it.copy(streamingMessageId = streamId, streamingContent = "") }

            streamingJob = launch {
                var fullContent = StringBuilder()

                sendMessageUseCase(
                    conversationId = conversationId,
                    userMessage = text,
                    model = model,
                    systemPrompt = state.systemPrompt,
                    toolsEnabled = state.toolsEnabled,
                    ragEnabled = state.ragEnabled,
                    webSearchEnabled = state.webSearchEnabled,
                    options = chatRepository.buildModelOptions()
                ).collect { event ->
                    when (event) {
                        is ChatEvent.TokenReceived -> {
                            fullContent.append(event.token)
                            _uiState.update { it.copy(streamingContent = fullContent.toString()) }
                        }
                        is ChatEvent.ToolCallDetected -> {
                            _uiState.update { s ->
                                s.copy(activeToolCalls = s.activeToolCalls + event.toolName)
                            }
                            logRepository.i("Chat", "Tool call detected: ${event.toolName}")
                        }
                        is ChatEvent.ToolResultReady -> {
                            _uiState.update { s ->
                                s.copy(activeToolCalls = s.activeToolCalls - event.toolName)
                            }
                            // Persist tool result message
                            chatRepository.addMessage(
                                conversationId, "tool", event.result, toolName = event.toolName
                            )
                        }
                        is ChatEvent.MessageCompleted -> {
                            // Persist final assistant message
                            chatRepository.addMessage(
                                conversationId, "assistant", event.message.content
                            )
                            messageCount++

                            // Auto-title after first exchange
                            if (messageCount == 2) {
                                val title = autoTitleUseCase(conversationId, text, model)
                                chatRepository.updateConversationTitle(conversationId, title)
                            }
                        }
                        is ChatEvent.Error -> {
                            _uiState.update { it.copy(error = event.message) }
                            logRepository.e("Chat", "Stream error: ${event.message}", event.cause)
                        }
                        ChatEvent.StreamStarted -> {}
                        ChatEvent.StreamEnded -> {}
                    }
                }

                _uiState.update { it.copy(
                    isLoading = false,
                    streamingMessageId = null,
                    streamingContent = "",
                    activeToolCalls = emptyList()
                )}
            }
        }
    }

    fun stopStreaming() {
        streamingJob?.cancel()
        _uiState.update { it.copy(
            isLoading = false,
            streamingMessageId = null,
            activeToolCalls = emptyList()
        )}
    }

    fun retryLastMessage() {
        val messages = _uiState.value.messages
        val lastUserMsg = messages.lastOrNull { it.role == MessageRole.USER }
        if (lastUserMsg != null) {
            viewModelScope.launch {
                // Remove last assistant message if any
                val lastAssistant = messages.lastOrNull { it.role == MessageRole.ASSISTANT }
                lastAssistant?.let { chatRepository.deleteMessage(it.id) }
                // Re-send
                _uiState.update { it.copy(inputText = lastUserMsg.content) }
                sendMessage()
            }
        }
    }

    fun deleteMessage(messageId: String) {
        viewModelScope.launch { chatRepository.deleteMessage(messageId) }
    }

    fun setModel(model: String) {
        viewModelScope.launch {
            preferences.setActiveModel(model)
            _uiState.update { it.copy(activeModel = model, showModelPicker = false) }
            chatRepository.getConversation(currentConversationId ?: return@launch)?.let { conv ->
                chatRepository.updateConversationTitle(conv.id, conv.title)  // trigger update
            }
        }
    }

    fun toggleModelPicker() {
        _uiState.update { it.copy(showModelPicker = !it.showModelPicker) }
        if (!_uiState.value.showModelPicker) return
        viewModelScope.launch {
            modelRepository.listModels().onSuccess { models ->
                _uiState.update { it.copy(availableModels = models.map { m -> m.name }) }
            }
        }
    }

    fun setSystemPrompt(prompt: String) {
        viewModelScope.launch {
            preferences.setSystemPrompt(prompt)
            _uiState.update { it.copy(systemPrompt = prompt, showSystemPromptEditor = false) }
        }
    }

    fun toggleTools() {
        _uiState.update { it.copy(toolsEnabled = !it.toolsEnabled) }
        viewModelScope.launch { preferences.setToolExecutionEnabled(_uiState.value.toolsEnabled) }
    }

    fun toggleRag() {
        _uiState.update { it.copy(ragEnabled = !it.ragEnabled) }
        viewModelScope.launch { preferences.setRagEnabled(_uiState.value.ragEnabled) }
    }

    fun toggleWebSearch() {
        _uiState.update { it.copy(webSearchEnabled = !it.webSearchEnabled) }
        viewModelScope.launch { preferences.setWebSearchEnabled(_uiState.value.webSearchEnabled) }
    }

    fun dismissError() = _uiState.update { it.copy(error = null) }

    private fun checkConnection() {
        viewModelScope.launch {
            _uiState.update { it.copy(connectionStatus = ConnectionStatus.Connecting) }
            val connected = modelRepository.checkConnection()
            _uiState.update {
                it.copy(
                    connectionStatus = if (connected) ConnectionStatus.Connected
                    else ConnectionStatus.Disconnected("Cannot reach Ollama. Is Termux running?")
                )
            }
        }
    }

    fun refreshConnection() = checkConnection()
}
