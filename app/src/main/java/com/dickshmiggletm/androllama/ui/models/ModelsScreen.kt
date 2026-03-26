package com.dickshmiggletm.androllama.ui.models

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.dickshmiggletm.androllama.data.api.ModelInfo
import com.dickshmiggletm.androllama.data.api.PullResponse
import com.dickshmiggletm.androllama.data.preferences.AppPreferences
import com.dickshmiggletm.androllama.data.repository.ModelRepository
import com.dickshmiggletm.androllama.data.repository.RecommendedModel
import com.dickshmiggletm.androllama.ui.theme.OllamaGreen
import com.dickshmiggletm.androllama.ui.theme.TerminalGreen
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ModelsUiState(
    val installedModels: List<ModelInfo> = emptyList(),
    val isLoading: Boolean = false,
    val activeModel: String = "",
    val pullingModel: String? = null,
    val pullProgress: Float = 0f,
    val pullStatus: String = "",
    val error: String? = null,
    val showPullDialog: Boolean = false,
    val pullInput: String = "",
    val showRecommended: Boolean = true
)

@HiltViewModel
class ModelsViewModel @Inject constructor(
    private val modelRepository: ModelRepository,
    private val preferences: AppPreferences
) : ViewModel() {

    val _uiState = MutableStateFlow(ModelsUiState())
    val uiState: StateFlow<ModelsUiState> = _uiState.asStateFlow()

    val recommendedModels = modelRepository.getRecommendedModels()

    init {
        viewModelScope.launch {
            preferences.activeModelFlow.collect { model ->
                _uiState.update { it.copy(activeModel = model) }
            }
        }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            modelRepository.listModels()
                .onSuccess { models ->
                    _uiState.update { it.copy(installedModels = models, isLoading = false) }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, error = e.message) }
                }
        }
    }

    fun setActiveModel(name: String) {
        viewModelScope.launch {
            preferences.setActiveModel(name)
            _uiState.update { it.copy(activeModel = name) }
        }
    }

    fun deleteModel(name: String) {
        viewModelScope.launch {
            modelRepository.deleteModel(name)
                .onSuccess { refresh() }
                .onFailure { e -> _uiState.update { it.copy(error = e.message) } }
        }
    }

    fun startPull(modelName: String) {
        if (modelName.isBlank()) return
        _uiState.update { it.copy(pullingModel = modelName, pullProgress = 0f, pullStatus = "Starting...", showPullDialog = false) }

        viewModelScope.launch {
            modelRepository.pullModel(modelName).collect { response ->
                val progress = if (response.total != null && response.total > 0) {
                    (response.completed ?: 0).toFloat() / response.total.toFloat()
                } else 0f

                _uiState.update {
                    it.copy(
                        pullProgress = progress,
                        pullStatus = response.status
                    )
                }

                if (response.status == "success") {
                    _uiState.update { it.copy(pullingModel = null) }
                    refresh()
                }
            }
        }
    }

    fun cancelPull() = _uiState.update { it.copy(pullingModel = null, pullProgress = 0f) }

    fun showPullDialog() = _uiState.update { it.copy(showPullDialog = true) }
    fun dismissPullDialog() = _uiState.update { it.copy(showPullDialog = false) }
    fun setPullInput(input: String) = _uiState.update { it.copy(pullInput = input) }
    fun dismissError() = _uiState.update { it.copy(error = null) }
}

@Composable
fun ModelsScreen(viewModel: ModelsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Models") },
                actions = {
                    IconButton(onClick = viewModel::refresh) {
                        Icon(Icons.Filled.Refresh, "Refresh")
                    }
                    IconButton(onClick = viewModel::showPullDialog) {
                        Icon(Icons.Filled.Download, "Pull model")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Pull progress
            if (state.pullingModel != null) {
                item {
                    PullProgressCard(
                        modelName = state.pullingModel!!,
                        progress = state.pullProgress,
                        status = state.pullStatus,
                        onCancel = viewModel::cancelPull
                    )
                }
            }

            // Error
            state.error?.let { err ->
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Error, null, tint = MaterialTheme.colorScheme.onErrorContainer)
                            Spacer(Modifier.width(8.dp))
                            Text(err, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onErrorContainer)
                            TextButton(onClick = viewModel::dismissError) { Text("OK") }
                        }
                    }
                }
            }

            // Installed models section
            item {
                SectionHeader("Installed Models (${state.installedModels.size})")
            }

            if (state.isLoading) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            } else if (state.installedModels.isEmpty()) {
                item {
                    Text(
                        "No models installed. Pull a model below or from the Ollama model library.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            } else {
                items(state.installedModels) { model ->
                    InstalledModelCard(
                        model = model,
                        isActive = model.name == state.activeModel,
                        onSetActive = { viewModel.setActiveModel(model.name) },
                        onDelete = { viewModel.deleteModel(model.name) }
                    )
                }
            }

            // Recommended models
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionHeader("Recommended for Android", modifier = Modifier.weight(1f))
                    TextButton(onClick = { viewModel.startPull("") }) { }  // spacer
                }
            }

            items(viewModel.recommendedModels) { rec ->
                RecommendedModelCard(
                    model = rec,
                    isInstalled = state.installedModels.any { it.name == rec.name },
                    isPulling = state.pullingModel == rec.name,
                    onPull = { viewModel.startPull(rec.name) },
                    onSetActive = { viewModel.setActiveModel(rec.name) }
                )
            }
        }
    }

    // Pull dialog
    if (state.showPullDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissPullDialog,
            title = { Text("Pull Model") },
            text = {
                Column {
                    Text("Enter a model name from the Ollama library:", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = state.pullInput,
                        onValueChange = viewModel::setPullInput,
                        placeholder = { Text("e.g. llama3.2:3b") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.startPull(state.pullInput) },
                    enabled = state.pullInput.isNotBlank()
                ) { Text("Pull") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissPullDialog) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun InstalledModelCard(
    model: ModelInfo,
    isActive: Boolean,
    onSetActive: () -> Unit,
    onDelete: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surface
        ),
        border = if (isActive) BorderStroke(2.dp, OllamaGreen) else null
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(model.name, fontWeight = FontWeight.Medium)
                    if (isActive) {
                        Spacer(Modifier.width(8.dp))
                        AssistChip(
                            onClick = {},
                            label = { Text("Active", style = MaterialTheme.typography.labelSmall) },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = OllamaGreen.copy(alpha = 0.2f),
                                labelColor = OllamaGreen
                            ),
                            modifier = Modifier.height(20.dp)
                        )
                    }
                }
                model.details?.let { details ->
                    Text(
                        "${details.parameterSize ?: ""} · ${details.quantizationLevel ?: ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                model.size?.let { size ->
                    Text(
                        formatSize(size),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }

            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Filled.MoreVert, "Options")
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    if (!isActive) {
                        DropdownMenuItem(
                            text = { Text("Set as Active") },
                            leadingIcon = { Icon(Icons.Filled.Check, null) },
                            onClick = { onSetActive(); showMenu = false }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { onDelete(); showMenu = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun RecommendedModelCard(
    model: RecommendedModel,
    isInstalled: Boolean,
    isPulling: Boolean,
    onPull: () -> Unit,
    onSetActive: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(model.displayName, fontWeight = FontWeight.Medium)
                Text(
                    "${model.size} · ${model.description}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    model.name,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.outline
                )
            }
            Spacer(Modifier.width(8.dp))
            when {
                isInstalled -> OutlinedButton(onClick = onSetActive) { Text("Use") }
                isPulling -> CircularProgressIndicator(modifier = Modifier.size(24.dp))
                else -> Button(onClick = onPull) {
                    Icon(Icons.Filled.Download, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Pull")
                }
            }
        }
    }
}

@Composable
private fun PullProgressCard(
    modelName: String,
    progress: Float,
    status: String,
    onCancel: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Pulling $modelName", fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                TextButton(onClick = onCancel) { Text("Cancel") }
            }
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            Text(status, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = modifier.padding(vertical = 4.dp)
    )
}

private fun formatSize(bytes: Long): String = when {
    bytes >= 1_000_000_000 -> "%.1f GB".format(bytes / 1_000_000_000.0)
    bytes >= 1_000_000 -> "%.1f MB".format(bytes / 1_000_000.0)
    else -> "${bytes / 1_000} KB"
}

// Kotlin alias for BorderStroke
private typealias BorderStroke = androidx.compose.foundation.BorderStroke
