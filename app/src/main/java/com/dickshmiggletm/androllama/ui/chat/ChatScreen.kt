package com.dickshmiggletm.androllama.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dickshmiggletm.androllama.domain.model.ConnectionStatus
import com.dickshmiggletm.androllama.domain.model.Message
import com.dickshmiggletm.androllama.domain.model.MessageRole
import com.dickshmiggletm.androllama.ui.components.MarkdownText
import com.dickshmiggletm.androllama.ui.theme.OllamaGreen
import com.dickshmiggletm.androllama.ui.theme.TerminalGreen
import kotlinx.coroutines.launch

@Composable
fun ChatScreen(
    conversationId: String,
    onBack: () -> Unit,
    viewModel: ChatViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(conversationId) {
        viewModel.loadConversation(conversationId)
    }

    // Auto-scroll to bottom when new message arrives
    LaunchedEffect(state.messages.size, state.streamingContent) {
        if (state.messages.isNotEmpty() || state.streamingContent.isNotEmpty()) {
            coroutineScope.launch {
                listState.animateScrollToItem(
                    if (state.streamingMessageId != null) state.messages.size
                    else maxOf(0, state.messages.size - 1)
                )
            }
        }
    }

    Scaffold(
        topBar = {
            ChatTopBar(
                title = state.conversation?.title ?: "Chat",
                model = state.activeModel,
                connectionStatus = state.connectionStatus,
                toolsEnabled = state.toolsEnabled,
                ragEnabled = state.ragEnabled,
                webSearchEnabled = state.webSearchEnabled,
                onBack = onBack,
                onModelClick = viewModel::toggleModelPicker,
                onToggleTools = viewModel::toggleTools,
                onToggleRag = viewModel::toggleRag,
                onToggleWebSearch = viewModel::toggleWebSearch,
                onSystemPrompt = {}
            )
        },
        bottomBar = {
            ChatInputBar(
                text = state.inputText,
                isLoading = state.isLoading,
                onTextChange = viewModel::setInputText,
                onSend = viewModel::sendMessage,
                onStop = viewModel::stopStreaming
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {

            // Messages
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Connection warning
                if (state.connectionStatus is ConnectionStatus.Disconnected) {
                    item {
                        ConnectionBanner(
                            message = (state.connectionStatus as ConnectionStatus.Disconnected).reason,
                            onRetry = viewModel::refreshConnection
                        )
                    }
                }

                items(state.messages, key = { it.id }) { message ->
                    MessageBubble(
                        message = message,
                        onCopy = {},
                        onDelete = { viewModel.deleteMessage(message.id) },
                        onRetry = if (message.role == MessageRole.ASSISTANT) viewModel::retryLastMessage else null
                    )
                }

                // Active tool calls indicator
                if (state.activeToolCalls.isNotEmpty()) {
                    item {
                        ToolCallsIndicator(toolNames = state.activeToolCalls)
                    }
                }

                // Streaming message
                if (state.streamingMessageId != null) {
                    item(key = "streaming") {
                        StreamingMessageBubble(content = state.streamingContent)
                    }
                }
            }

            // Error snackbar
            state.error?.let { error ->
                Snackbar(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(8.dp),
                    action = {
                        TextButton(onClick = viewModel::dismissError) { Text("Dismiss") }
                    }
                ) { Text(error) }
            }
        }
    }

    // Model picker dialog
    if (state.showModelPicker) {
        ModelPickerDialog(
            models = state.availableModels,
            currentModel = state.activeModel,
            onSelect = viewModel::setModel,
            onDismiss = viewModel::toggleModelPicker
        )
    }
}

// ─── Top Bar ──────────────────────────────────────────────────────────────────

@Composable
private fun ChatTopBar(
    title: String,
    model: String,
    connectionStatus: ConnectionStatus,
    toolsEnabled: Boolean,
    ragEnabled: Boolean,
    webSearchEnabled: Boolean,
    onBack: () -> Unit,
    onModelClick: () -> Unit,
    onToggleTools: () -> Unit,
    onToggleRag: () -> Unit,
    onToggleWebSearch: () -> Unit,
    onSystemPrompt: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    TopAppBar(
        title = {
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ConnectionDot(connectionStatus)
                    Text(
                        model.ifBlank { "No model" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back") }
        },
        actions = {
            // Model selector
            IconButton(onClick = onModelClick) {
                Icon(Icons.Filled.Memory, "Select model")
            }
            // Overflow menu
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Filled.MoreVert, "More options")
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(if (toolsEnabled) "Disable Tools" else "Enable Tools") },
                        leadingIcon = { Icon(Icons.Filled.Extension, null) },
                        onClick = { onToggleTools(); showMenu = false }
                    )
                    DropdownMenuItem(
                        text = { Text(if (ragEnabled) "Disable RAG" else "Enable RAG") },
                        leadingIcon = { Icon(Icons.Filled.Search, null) },
                        onClick = { onToggleRag(); showMenu = false }
                    )
                    DropdownMenuItem(
                        text = { Text(if (webSearchEnabled) "Disable Web Search" else "Enable Web Search") },
                        leadingIcon = { Icon(Icons.Filled.Language, null) },
                        onClick = { onToggleWebSearch(); showMenu = false }
                    )
                    DropdownMenuItem(
                        text = { Text("System Prompt") },
                        leadingIcon = { Icon(Icons.Filled.Edit, null) },
                        onClick = {
                        viewModel._uiState.value = viewModel._uiState.value.copy(showSystemPromptEditor = true)
                        showMenu = false
                    }
                    )
                }
            }
        }
    )
}

@Composable
private fun ConnectionDot(status: ConnectionStatus) {
    val color = when (status) {
        ConnectionStatus.Connected -> OllamaGreen
        ConnectionStatus.Connecting -> MaterialTheme.colorScheme.tertiary
        is ConnectionStatus.Disconnected -> MaterialTheme.colorScheme.error
        is ConnectionStatus.Error -> MaterialTheme.colorScheme.error
    }
    Box(
        modifier = Modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(color)
    )
}

// ─── Message Bubbles ──────────────────────────────────────────────────────────

@Composable
fun MessageBubble(
    message: Message,
    onCopy: (String) -> Unit,
    onDelete: () -> Unit,
    onRetry: (() -> Unit)?
) {
    val clipboard = LocalClipboardManager.current
    var showMenu by remember { mutableStateOf(false) }

    val isUser = message.role == MessageRole.USER
    val isTool = message.role == MessageRole.TOOL
    val isError = message.isError

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        if (isTool) {
            ToolResultCard(message = message, onDelete = onDelete)
            return@Row
        }

        Column(
            modifier = Modifier.widthIn(max = 320.dp),
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
        ) {
            Box {
                Card(
                    modifier = Modifier.clickable(onClick = { showMenu = true }),
                    shape = RoundedCornerShape(
                        topStart = if (isUser) 16.dp else 4.dp,
                        topEnd = if (isUser) 4.dp else 16.dp,
                        bottomStart = 16.dp,
                        bottomEnd = 16.dp
                    ),
                    colors = CardDefaults.cardColors(
                        containerColor = when {
                            isError -> MaterialTheme.colorScheme.errorContainer
                            isUser -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                    )
                ) {
                    SelectionContainer {
                        MarkdownText(
                            text = message.content,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("Copy") },
                        leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                        onClick = {
                            clipboard.setText(AnnotatedString(message.content))
                            showMenu = false
                        }
                    )
                    if (onRetry != null) {
                        DropdownMenuItem(
                            text = { Text("Retry") },
                            leadingIcon = { Icon(Icons.Filled.Refresh, null) },
                            onClick = { onRetry(); showMenu = false }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { onDelete(); showMenu = false }
                    )
                }
            }

            // Token stats (optional)
            if (message.evalCount != null && message.totalDuration != null) {
                val tokensPerSec = message.evalCount * 1_000_000_000.0 / message.totalDuration
                Text(
                    "%.1f t/s · %d tokens".format(tokensPerSec, message.evalCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun ToolResultCard(message: Message, onDelete: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = androidx.compose.foundation.BorderStroke(
            1.dp, MaterialTheme.colorScheme.outline
        )
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Terminal,
                    "Tool result",
                    tint = TerminalGreen,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    "Tool: ${message.toolName ?: "result"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TerminalGreen
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                message.content,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StreamingMessageBubble(content: String) {
    val infiniteTransition = rememberInfiniteTransition(label = "cursor")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 1f, targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
        label = "cursor_alpha"
    )

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Card(
            modifier = Modifier.widthIn(max = 320.dp),
            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                if (content.isNotEmpty()) {
                    SelectionContainer {
                        MarkdownText(text = content)
                    }
                } else {
                    ThinkingDots()
                }
                Text(
                    "▋",
                    modifier = Modifier.alpha(alpha),
                    color = OllamaGreen,
                    fontSize = 14.sp
                )
            }
        }
    }
}

@Composable
private fun ThinkingDots() {
    val infiniteTransition = rememberInfiniteTransition(label = "dots")
    val dotPhase by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Restart),
        label = "dot_phase"
    )
    val dotsStr = ".".repeat((dotPhase.toInt() % 3) + 1).padEnd(3)
    Text("Thinking$dotsStr", color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ToolCallsIndicator(toolNames: List<String>) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Text(
                "Running: ${toolNames.joinToString(", ")}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
private fun ConnectionBanner(message: String, onRetry: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.WifiOff, null, tint = MaterialTheme.colorScheme.onErrorContainer)
            Spacer(Modifier.width(8.dp))
            Text(
                message.ifBlank { "Ollama is not reachable" },
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            TextButton(onClick = onRetry) { Text("Retry") }
        }
    }
}

// ─── Input Bar ────────────────────────────────────────────────────────────────

@Composable
fun ChatInputBar(
    text: String,
    isLoading: Boolean,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit
) {
    Surface(
        shadowElevation = 8.dp,
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Message") },
                shape = RoundedCornerShape(24.dp),
                minLines = 1,
                maxLines = 6,
                enabled = !isLoading
            )

            FilledIconButton(
                onClick = if (isLoading) onStop else onSend,
                modifier = Modifier.size(48.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (isLoading) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary
                )
            ) {
                if (isLoading) {
                    Icon(Icons.Filled.Stop, "Stop")
                } else {
                    Icon(Icons.Filled.Send, "Send")
                }
            }
        }
    }
}

// ─── Model Picker Dialog ──────────────────────────────────────────────────────

@Composable
fun ModelPickerDialog(
    models: List<String>,
    currentModel: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Model") },
        text = {
            LazyColumn {
                if (models.isEmpty()) {
                    item {
                        Text(
                            "No models installed. Pull a model in the Models tab.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(models) { model ->
                        ListItem(
                            headlineContent = { Text(model) },
                            trailingContent = {
                                if (model == currentModel) {
                                    Icon(Icons.Filled.Check, "Selected", tint = OllamaGreen)
                                }
                            },
                            modifier = Modifier.clickable { onSelect(model) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
