package com.dickshmiggletm.androllama.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.dickshmiggletm.androllama.BuildConfig
import com.dickshmiggletm.androllama.data.preferences.AppPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val ollamaUrl: String = "http://localhost:11434",
    val activeModel: String = "",
    val embeddingModel: String = "nomic-embed-text",
    val systemPrompt: String = "",
    val temperature: Float = 0.7f,
    val numCtx: Int = 4096,
    val numThreads: Int = 4,
    val webSearchEnabled: Boolean = false,
    val webSearchEngine: String = "duckduckgo",
    val braveApiKey: String = "",
    val ragEnabled: Boolean = false,
    val ragTopK: Int = 3,
    val toolsEnabled: Boolean = true,
    val streamingEnabled: Boolean = true,
    val sendOnEnter: Boolean = true,
    val showTokenStats: Boolean = false,
    val themeMode: String = "system",
    val isSaved: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferences: AppPreferences
) : ViewModel() {

    val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                preferences.ollamaBaseUrlFlow,
                preferences.activeModelFlow,
                preferences.systemPromptFlow,
                preferences.temperatureFlow
            ) { url, model, prompt, temp ->
                SettingsUiState(
                    ollamaUrl = url,
                    activeModel = model,
                    systemPrompt = prompt,
                    temperature = temp
                )
            }.collect { partial ->
                _uiState.update { current ->
                    current.copy(
                        ollamaUrl = partial.ollamaUrl,
                        activeModel = partial.activeModel,
                        systemPrompt = partial.systemPrompt,
                        temperature = partial.temperature
                    )
                }
            }
        }
        // Load remaining prefs
        viewModelScope.launch {
            val all = preferences.getAllSettings()
            _uiState.update { s ->
                s.copy(
                    webSearchEnabled = all["webSearchEnabled"] as? Boolean ?: false,
                    ragEnabled = all["ragEnabled"] as? Boolean ?: false,
                    toolsEnabled = all["toolExecutionEnabled"] as? Boolean ?: true,
                    streamingEnabled = all["streamingEnabled"] as? Boolean ?: true,
                    numCtx = all["numCtx"] as? Int ?: 4096,
                    numThreads = all["numThreads"] as? Int ?: 4
                )
            }
        }
    }

    fun updateUrl(url: String) = _uiState.update { it.copy(ollamaUrl = url) }
    fun updateSystemPrompt(p: String) = _uiState.update { it.copy(systemPrompt = p) }
    fun updateTemperature(t: Float) = _uiState.update { it.copy(temperature = t) }
    fun updateNumCtx(n: Int) = _uiState.update { it.copy(numCtx = n) }
    fun updateNumThreads(n: Int) = _uiState.update { it.copy(numThreads = n) }
    fun updateEmbeddingModel(m: String) = _uiState.update { it.copy(embeddingModel = m) }
    fun updateBraveKey(k: String) = _uiState.update { it.copy(braveApiKey = k) }
    fun updateWebEngine(e: String) = _uiState.update { it.copy(webSearchEngine = e) }

    fun toggleWebSearch(v: Boolean) {
        _uiState.update { it.copy(webSearchEnabled = v) }
        viewModelScope.launch { preferences.setWebSearchEnabled(v) }
    }

    fun toggleRag(v: Boolean) {
        _uiState.update { it.copy(ragEnabled = v) }
        viewModelScope.launch { preferences.setRagEnabled(v) }
    }

    fun toggleTools(v: Boolean) {
        _uiState.update { it.copy(toolsEnabled = v) }
        viewModelScope.launch { preferences.setToolExecutionEnabled(v) }
    }

    fun toggleStreaming(v: Boolean) {
        _uiState.update { it.copy(streamingEnabled = v) }
        viewModelScope.launch { preferences.setStreamingEnabled(v) }
    }

    fun toggleSendOnEnter(v: Boolean) {
        _uiState.update { it.copy(sendOnEnter = v) }
        viewModelScope.launch { preferences.setSendOnEnter(v) }
    }

    fun toggleTokenStats(v: Boolean) {
        _uiState.update { it.copy(showTokenStats = v) }
        viewModelScope.launch { preferences.setShowTokenStats(v) }
    }

    fun saveAll() {
        viewModelScope.launch {
            val s = _uiState.value
            preferences.setOllamaBaseUrl(s.ollamaUrl.trimEnd('/'))
            preferences.setSystemPrompt(s.systemPrompt)
            preferences.setTemperature(s.temperature)
            preferences.setNumCtx(s.numCtx)
            preferences.setNumThreads(s.numThreads)
            preferences.setActiveEmbeddingModel(s.embeddingModel)
            preferences.setWebSearchEngine(s.webSearchEngine)
            if (s.braveApiKey.isNotBlank()) preferences.setBraveApiKey(s.braveApiKey)
            preferences.setRagTopK(s.ragTopK)
            _uiState.update { it.copy(isSaved = true) }
        }
    }
}

@Composable
fun SettingsScreen(
    onNavigateToLogs: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.isSaved) {
        if (state.isSaved) kotlinx.coroutines.delay(2000)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                actions = {
                    TextButton(onClick = viewModel::saveAll) {
                        Text("Save")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {

            // ── Connection ─────────────────────────────────────────────────
            SettingsSectionHeader("Connection")
            SettingsTextField(
                label = "Ollama URL",
                value = state.ollamaUrl,
                onValueChange = viewModel::updateUrl,
                icon = Icons.Filled.Link,
                hint = "Default: http://localhost:11434"
            )

            // ── Model ──────────────────────────────────────────────────────
            SettingsSectionHeader("Model")
            SettingsTextField(
                label = "Embedding Model",
                value = state.embeddingModel,
                onValueChange = viewModel::updateEmbeddingModel,
                icon = Icons.Filled.Memory,
                hint = "e.g. nomic-embed-text"
            )

            // ── Inference Options ──────────────────────────────────────────
            SettingsSectionHeader("Inference")
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text("Temperature: ${"%.2f".format(state.temperature)}", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = state.temperature,
                    onValueChange = viewModel::updateTemperature,
                    valueRange = 0f..2f,
                    steps = 39
                )
                Spacer(Modifier.height(4.dp))
                Text("Context Length (num_ctx): ${state.numCtx}", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = state.numCtx.toFloat(),
                    onValueChange = { viewModel.updateNumCtx(it.toInt()) },
                    valueRange = 512f..32768f,
                    steps = 63
                )
                Spacer(Modifier.height(4.dp))
                Text("CPU Threads: ${state.numThreads}", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = state.numThreads.toFloat(),
                    onValueChange = { viewModel.updateNumThreads(it.toInt()) },
                    valueRange = 1f..16f,
                    steps = 15
                )
            }

            // ── System Prompt ──────────────────────────────────────────────
            SettingsSectionHeader("Default System Prompt")
            OutlinedTextField(
                value = state.systemPrompt,
                onValueChange = viewModel::updateSystemPrompt,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .heightIn(min = 80.dp),
                placeholder = { Text("You are a helpful AI assistant.") },
                maxLines = 8
            )

            // ── Features ──────────────────────────────────────────────────
            SettingsSectionHeader("Features")
            SettingsSwitch("Tools Enabled", state.toolsEnabled, viewModel::toggleTools,
                "Allow LLM to use defined tools", Icons.Filled.Extension)
            SettingsSwitch("RAG Enabled", state.ragEnabled, viewModel::toggleRag,
                "Inject relevant document context into chats", Icons.Filled.Search)
            SettingsSwitch("Streaming", state.streamingEnabled, viewModel::toggleStreaming,
                "Stream tokens in real-time", Icons.Filled.Stream)
            SettingsSwitch("Send on Enter", state.sendOnEnter, viewModel::toggleSendOnEnter,
                "Send message when Enter is pressed", Icons.Filled.KeyboardReturn)
            SettingsSwitch("Show Token Stats", state.showTokenStats, viewModel::toggleTokenStats,
                "Show tokens/s and count below responses", Icons.Filled.Analytics)

            // ── Web Search ─────────────────────────────────────────────────
            SettingsSectionHeader("Web Search")
            SettingsSwitch("Web Search Enabled", state.webSearchEnabled, viewModel::toggleWebSearch,
                "Allow LLM to search the web for current info", Icons.Filled.Language)

            if (state.webSearchEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Engine:", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(80.dp))
                    listOf("duckduckgo", "brave").forEach { engine ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = state.webSearchEngine == engine,
                                onClick = { viewModel.updateWebEngine(engine) }
                            )
                            Text(engine.replaceFirstChar { it.uppercase() })
                            Spacer(Modifier.width(8.dp))
                        }
                    }
                }
                if (state.webSearchEngine == "brave") {
                    SettingsTextField(
                        label = "Brave API Key",
                        value = state.braveApiKey,
                        onValueChange = viewModel::updateBraveKey,
                        icon = Icons.Filled.Key,
                        hint = "Enter your Brave Search API key"
                    )
                }
            }

            // ── Logs ───────────────────────────────────────────────────────
            SettingsSectionHeader("Developer")
            ListItem(
                headlineContent = { Text("View Logs") },
                supportingContent = { Text("App logs and debug info") },
                leadingContent = { Icon(Icons.Filled.Terminal, null) },
                trailingContent = { Icon(Icons.Filled.ChevronRight, null) },
                modifier = Modifier.clickable_compat(onNavigateToLogs)
            )

            // ── About ──────────────────────────────────────────────────────
            SettingsSectionHeader("About")
            ListItem(
                headlineContent = { Text("Androllama") },
                supportingContent = { Text("Version ${BuildConfig.APP_VERSION} · Local LLM on Android via Ollama + Termux") },
                leadingContent = { Icon(Icons.Filled.Info, null) }
            )

            Spacer(Modifier.height(32.dp))

            // Save button at bottom
            Button(
                onClick = viewModel::saveAll,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Icon(Icons.Filled.Save, null)
                Spacer(Modifier.width(8.dp))
                Text("Save Settings")
            }

            if (state.isSaved) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "✓ Settings saved",
                    color = com.dickshmiggletm.androllama.ui.theme.OllamaGreen,
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }

            Spacer(Modifier.height(80.dp))
        }
    }
}

// ─── Setting Components ───────────────────────────────────────────────────────

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 4.dp)
    )
    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
}

@Composable
private fun SettingsTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    hint: String = ""
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        label = { Text(label) },
        leadingIcon = { Icon(icon, null) },
        supportingText = if (hint.isNotBlank()) ({ Text(hint, style = MaterialTheme.typography.bodySmall) }) else null,
        singleLine = true
    )
}

@Composable
private fun SettingsSwitch(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String = "",
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = if (subtitle.isNotBlank()) ({ Text(subtitle, style = MaterialTheme.typography.bodySmall) }) else null,
        leadingContent = { Icon(icon, null) },
        trailingContent = {
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    )
}

// Avoids naming conflict with clickable Modifier
private fun Modifier.clickable_compat(onClick: () -> Unit): Modifier =
    this.then(androidx.compose.foundation.clickable(onClick = onClick))
