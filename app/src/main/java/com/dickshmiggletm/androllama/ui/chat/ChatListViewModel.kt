package com.dickshmiggletm.androllama.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dickshmiggletm.androllama.data.db.entities.ConversationEntity
import com.dickshmiggletm.androllama.data.preferences.AppPreferences
import com.dickshmiggletm.androllama.data.repository.ChatRepository
import com.dickshmiggletm.androllama.data.repository.ModelRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ChatListUiState(
    val conversations: List<ConversationEntity> = emptyList(),
    val isLoading: Boolean = false,
    val activeModel: String = "",
    val searchQuery: String = "",
    val showDeleteDialog: String? = null   // conversationId
)

@HiltViewModel
class ChatListViewModel @Inject constructor(
    private val chatRepository: ChatRepository,
    private val modelRepository: ModelRepository,
    private val preferences: AppPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatListUiState())
    val uiState: StateFlow<ChatListUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            preferences.activeModelFlow.collect { model ->
                _uiState.update { it.copy(activeModel = model) }
            }
        }
        viewModelScope.launch {
            chatRepository.getAllConversations().collect { conversations ->
                _uiState.update { it.copy(conversations = conversations) }
            }
        }
    }

    fun createNewConversation(onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val model = preferences.activeModelFlow.first()
            if (model.isBlank()) {
                // No model set — still create conversation
            }
            val conversation = chatRepository.createConversation(
                title = "New Chat",
                model = model.ifBlank { "" }
            )
            onCreated(conversation.id)
        }
    }

    fun deleteConversation(id: String) {
        viewModelScope.launch {
            chatRepository.deleteConversation(id)
            _uiState.update { it.copy(showDeleteDialog = null) }
        }
    }

    fun pinConversation(id: String, pinned: Boolean) {
        viewModelScope.launch { chatRepository.pinConversation(id, pinned) }
    }

    fun setSearchQuery(query: String) = _uiState.update { it.copy(searchQuery = query) }

    fun confirmDelete(id: String) = _uiState.update { it.copy(showDeleteDialog = id) }
    fun dismissDelete() = _uiState.update { it.copy(showDeleteDialog = null) }

    fun filteredConversations(): List<ConversationEntity> {
        val query = _uiState.value.searchQuery
        return if (query.isBlank()) _uiState.value.conversations
        else _uiState.value.conversations.filter {
            it.title.contains(query, ignoreCase = true) || it.model.contains(query, ignoreCase = true)
        }
    }
}
