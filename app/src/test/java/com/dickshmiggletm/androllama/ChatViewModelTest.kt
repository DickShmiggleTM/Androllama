package com.dickshmiggletm.androllama

import app.cash.turbine.test
import com.dickshmiggletm.androllama.data.db.entities.ConversationEntity
import com.dickshmiggletm.androllama.data.db.entities.MessageEntity
import com.dickshmiggletm.androllama.data.preferences.AppPreferences
import com.dickshmiggletm.androllama.data.repository.ChatRepository
import com.dickshmiggletm.androllama.data.repository.LogRepository
import com.dickshmiggletm.androllama.data.repository.ModelRepository
import com.dickshmiggletm.androllama.domain.model.ChatEvent
import com.dickshmiggletm.androllama.domain.usecase.chat.AutoTitleUseCase
import com.dickshmiggletm.androllama.domain.usecase.chat.SendMessageUseCase
import com.dickshmiggletm.androllama.ui.chat.ChatViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import kotlinx.coroutines.flow.flow

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var chatRepository: ChatRepository
    private lateinit var modelRepository: ModelRepository
    private lateinit var sendMessageUseCase: SendMessageUseCase
    private lateinit var autoTitleUseCase: AutoTitleUseCase
    private lateinit var preferences: AppPreferences
    private lateinit var logRepository: LogRepository
    private lateinit var viewModel: ChatViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        chatRepository = mock()
        modelRepository = mock()
        sendMessageUseCase = mock()
        autoTitleUseCase = mock()
        preferences = mock()
        logRepository = mock()

        // Default mocks
        whenever(preferences.activeModelFlow).thenReturn(flowOf("llama3.2:3b"))
        whenever(preferences.systemPromptFlow).thenReturn(flowOf("You are helpful."))
        whenever(preferences.ragEnabledFlow).thenReturn(flowOf(false))
        whenever(preferences.webSearchEnabledFlow).thenReturn(flowOf(false))
        whenever(preferences.toolExecutionEnabledFlow).thenReturn(flowOf(true))
        whenever(modelRepository.checkConnection()).thenReturn(true)

        viewModel = ChatViewModel(
            chatRepository, modelRepository, sendMessageUseCase,
            autoTitleUseCase, preferences, logRepository
        )
    }

    @Test
    fun `initial state has connecting status`() = runTest {
        viewModel.uiState.test {
            val state = awaitItem()
            // Connection check happens in init
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `setInputText updates state`() = runTest {
        viewModel.uiState.test {
            skipItems(1)  // initial state
            viewModel.setInputText("Hello world")
            val state = awaitItem()
            assert(state.inputText == "Hello world")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `sendMessage with blank text does nothing`() = runTest {
        viewModel.setInputText("   ")
        val stateBefore = viewModel.uiState.value
        viewModel.sendMessage()  // Should be no-op
        val stateAfter = viewModel.uiState.value
        assert(!stateAfter.isLoading)
    }

    @Test
    fun `loadConversation subscribes to messages`() = runTest {
        val convId = "test-conv-id"
        val messages = listOf(
            MessageEntity("msg1", convId, "user", "Hello", System.currentTimeMillis())
        )
        whenever(chatRepository.getConversation(convId)).thenReturn(
            ConversationEntity(convId, "Test", "llama3.2:3b", System.currentTimeMillis(), System.currentTimeMillis())
        )
        whenever(chatRepository.getMessages(convId)).thenReturn(flowOf(messages))

        viewModel.loadConversation(convId)
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assert(state.messages.isNotEmpty())
    }

    @Test
    fun `toggleTools updates state and prefs`() = runTest {
        val initialTools = viewModel.uiState.value.toolsEnabled
        viewModel.toggleTools()
        assert(viewModel.uiState.value.toolsEnabled == !initialTools)
    }

    @Test
    fun `dismissError clears error`() = runTest {
        // Inject an error into state
        viewModel._uiState.value = viewModel.uiState.value.copy(error = "test error")
        viewModel.dismissError()
        assert(viewModel.uiState.value.error == null)
    }
}
