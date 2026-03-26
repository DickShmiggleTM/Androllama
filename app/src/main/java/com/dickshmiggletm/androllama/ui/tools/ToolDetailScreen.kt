package com.dickshmiggletm.androllama.ui.tools

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.dickshmiggletm.androllama.data.db.entities.ToolEntity
import com.dickshmiggletm.androllama.data.repository.ToolExecutionEngine
import com.dickshmiggletm.androllama.data.repository.ToolExecutionProgress
import com.dickshmiggletm.androllama.data.repository.ToolRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ToolDetailUiState(
    val tool: ToolEntity? = null,
    val isLoading: Boolean = false,
    val testInput: String = "",
    val testOutput: String = "",
    val isTesting: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class ToolDetailViewModel @Inject constructor(
    private val toolRepository: ToolRepository,
    private val executionEngine: ToolExecutionEngine
) : ViewModel() {

    @Suppress("PropertyName")
    val _uiState = MutableStateFlow(ToolDetailUiState())
    val uiState: StateFlow<ToolDetailUiState> = _uiState.asStateFlow()

    fun load(toolId: String) {
        viewModelScope.launch {
            val tool = toolRepository.getToolById(toolId)
            _uiState.update { it.copy(tool = tool) }
        }
    }

    fun setTestInput(input: String) = _uiState.update { it.copy(testInput = input) }

    fun runTest() {
        val tool = _uiState.value.tool ?: return
        val inputText = _uiState.value.testInput

        _uiState.update { it.copy(isTesting = true, testOutput = "") }

        viewModelScope.launch {
            executionEngine.executeTool(
                toolName = tool.name,
                arguments = mapOf("input" to inputText)
            ).collect { progress ->
                when (progress.status) {
                    ToolExecutionProgress.Status.COMPLETED ->
                        _uiState.update { it.copy(testOutput = progress.message, isTesting = false) }
                    ToolExecutionProgress.Status.FAILED ->
                        _uiState.update { it.copy(testOutput = "Error: ${progress.message}", isTesting = false) }
                    else ->
                        _uiState.update { it.copy(testOutput = progress.message) }
                }
            }
        }
    }
}

@Composable
fun ToolDetailScreen(
    toolId: String,
    onBack: () -> Unit,
    viewModel: ToolDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(toolId) { viewModel.load(toolId) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.tool?.name ?: "Tool") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back") } }
            )
        }
    ) { padding ->
        val tool = state.tool ?: run {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header card
            Card {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(tool.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(tool.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(onClick = {}, label = { Text(tool.commandType) })
                        AssistChip(onClick = {}, label = { Text("v${tool.version}") })
                        if (tool.useCount > 0) {
                            AssistChip(onClick = {}, label = { Text("Used ${tool.useCount}×") })
                        }
                    }
                }
            }

            // Command content
            SectionCard(title = "Script / Command") {
                Text(
                    tool.commandContent,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Input schema
            SectionCard(title = "Input Schema") {
                Text(
                    tool.inputSchemaJson,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Test runner
            SectionCard(title = "Test Tool") {
                OutlinedTextField(
                    value = state.testInput,
                    onValueChange = viewModel::setTestInput,
                    label = { Text("Test Input (JSON or plain text)") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 5
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = viewModel::runTest,
                    enabled = !state.isTesting
                ) {
                    if (state.isTesting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("Run Test")
                }

                if (state.testOutput.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        Text(
                            state.testOutput,
                            modifier = Modifier.padding(8.dp),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}
