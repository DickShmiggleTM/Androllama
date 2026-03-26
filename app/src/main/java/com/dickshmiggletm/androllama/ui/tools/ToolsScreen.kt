package com.dickshmiggletm.androllama.ui.tools

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.dickshmiggletm.androllama.data.repository.ToolRepository
import com.dickshmiggletm.androllama.domain.model.ToolCommandType
import com.dickshmiggletm.androllama.domain.model.toDomain
import com.dickshmiggletm.androllama.ui.theme.OllamaGreen
import com.dickshmiggletm.androllama.ui.theme.TerminalGreen
import com.dickshmiggletm.androllama.util.BuiltinToolSeeder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ToolsUiState(
    val tools: List<ToolEntity> = emptyList(),
    val isLoading: Boolean = false,
    val showCreateDialog: Boolean = false,
    val newToolName: String = "",
    val newToolDescription: String = "",
    val newToolType: String = "shell",
    val newToolCommand: String = "",
    val newToolSchema: String = """{"type":"object","properties":{"input":{"type":"string","description":"Input"}},"required":["input"]}""",
    val error: String? = null,
    val filterQuery: String = ""
)

// Expose _uiState for inline state updates in Composables
@Suppress("PropertyName")

@HiltViewModel
class ToolsViewModel @Inject constructor(
    private val toolRepository: ToolRepository,
    private val builtinToolSeeder: BuiltinToolSeeder
) : ViewModel() {

    val _uiState = MutableStateFlow(ToolsUiState())
    val uiState: StateFlow<ToolsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            builtinToolSeeder.seedIfNeeded()
        }
        viewModelScope.launch {
            toolRepository.getAllTools().collect { tools ->
                _uiState.update { it.copy(tools = tools) }
            }
        }
    }

    fun toggleTool(id: String, enabled: Boolean) {
        viewModelScope.launch { toolRepository.setToolEnabled(id, enabled) }
    }

    fun deleteTool(id: String) {
        viewModelScope.launch { toolRepository.deleteTool(id) }
    }

    fun createTool() {
        val state = _uiState.value
        if (state.newToolName.isBlank() || state.newToolCommand.isBlank()) {
            _uiState.update { it.copy(error = "Name and command are required") }
            return
        }

        viewModelScope.launch {
            toolRepository.createTool(
                name = state.newToolName.trim().replace(" ", "_"),
                description = state.newToolDescription,
                commandType = state.newToolType,
                commandContent = state.newToolCommand,
                inputSchemaJson = state.newToolSchema
            )
            _uiState.update { it.copy(
                showCreateDialog = false,
                newToolName = "", newToolDescription = "",
                newToolCommand = "", newToolType = "shell"
            )}
        }
    }

    fun setFilter(q: String) = _uiState.update { it.copy(filterQuery = q) }
    fun showCreate() = _uiState.update { it.copy(showCreateDialog = true) }
    fun dismissCreate() = _uiState.update { it.copy(showCreateDialog = false) }
    fun dismissError() = _uiState.update { it.copy(error = null) }

    fun filteredTools(): List<ToolEntity> {
        val q = _uiState.value.filterQuery
        return _uiState.value.tools.filter {
            q.isBlank() || it.name.contains(q, ignoreCase = true) || it.description.contains(q, ignoreCase = true)
        }
    }
}

@Composable
fun ToolsScreen(
    onToolClick: (String) -> Unit,
    viewModel: ToolsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val filtered = viewModel.filteredTools()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tools") },
                actions = {
                    IconButton(onClick = viewModel::showCreate) {
                        Icon(Icons.Filled.Add, "Create tool")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = viewModel::showCreate) {
                Icon(Icons.Filled.Add, "Create tool")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = state.filterQuery,
                onValueChange = viewModel::setFilter,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text("Search tools") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                singleLine = true,
                shape = RoundedCornerShape(24.dp)
            )

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.Extension, null, modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(16.dp))
                        Text("No tools yet. Create one!", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 88.dp, start = 16.dp, end = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filtered, key = { it.id }) { tool ->
                        ToolCard(
                            tool = tool,
                            onToggle = { enabled -> viewModel.toggleTool(tool.id, enabled) },
                            onDelete = { viewModel.deleteTool(tool.id) },
                            onClick = { onToolClick(tool.id) }
                        )
                    }
                }
            }
        }
    }

    // Create tool dialog
    if (state.showCreateDialog) {
        CreateToolDialog(state, viewModel)
    }
}

@Composable
private fun ToolCard(
    tool: ToolEntity,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onClick: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val domain = tool.toDomain()

    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (tool.isEnabled) MaterialTheme.colorScheme.surface
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tool.name, fontWeight = FontWeight.Medium,
                        color = if (tool.isEnabled) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant)
                    if (tool.isBuiltin) {
                        SuggestionChip(
                            onClick = {},
                            label = { Text("builtin", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.height(20.dp)
                        )
                    }
                }
                Text(
                    tool.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
                    CommandTypeChip(domain.commandType)
                    if (tool.useCount > 0) {
                        Text(
                            "Used ${tool.useCount}×",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }

            Switch(
                checked = tool.isEnabled,
                onCheckedChange = onToggle,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Box {
                IconButton(onClick = { showMenu = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.MoreVert, "Options", modifier = Modifier.size(18.dp))
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    if (!tool.isBuiltin) {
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
}

@Composable
private fun CommandTypeChip(type: ToolCommandType) {
    val (label, color) = when (type) {
        ToolCommandType.SHELL -> "Shell" to TerminalGreen
        ToolCommandType.PYTHON -> "Python" to MaterialTheme.colorScheme.secondary
        ToolCommandType.NODE -> "Node.js" to MaterialTheme.colorScheme.tertiary
        ToolCommandType.BUILTIN -> "Built-in" to OllamaGreen
    }
    SuggestionChip(
        onClick = {},
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        modifier = Modifier.height(20.dp),
        colors = SuggestionChipDefaults.suggestionChipColors(labelColor = color)
    )
}

@Composable
private fun CreateToolDialog(state: ToolsUiState, viewModel: ToolsViewModel) {
    val commandTypes = listOf("shell", "python", "node")
    var selectedType by remember { mutableStateOf(state.newToolType) }

    AlertDialog(
        onDismissRequest = viewModel::dismissCreate,
        title = { Text("Create Tool") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.newToolName,
                    onValueChange = { viewModel._uiState.value = state.copy(newToolName = it) },
                    label = { Text("Tool Name") },
                    placeholder = { Text("e.g. calculate_math") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = state.newToolDescription,
                    onValueChange = { viewModel._uiState.value = state.copy(newToolDescription = it) },
                    label = { Text("Description") },
                    placeholder = { Text("What does this tool do?") },
                    modifier = Modifier.fillMaxWidth()
                )

                // Command type selector
                Text("Command Type", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    commandTypes.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = {
                                selectedType = type
                                viewModel._uiState.value = state.copy(newToolType = type)
                            },
                            label = { Text(type) }
                        )
                    }
                }

                OutlinedTextField(
                    value = state.newToolCommand,
                    onValueChange = { viewModel._uiState.value = state.copy(newToolCommand = it) },
                    label = { Text("Command / Script") },
                    placeholder = {
                        Text(when (selectedType) {
                            "python" -> "# Python script\nprint('Hello from tool!')"
                            "node" -> "// Node.js script\nconsole.log('Hello!');"
                            else -> "#!/bin/sh\necho 'Hello from tool!'"
                        })
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                    maxLines = 10
                )
            }
        },
        confirmButton = {
            Button(onClick = viewModel::createTool) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = viewModel::dismissCreate) { Text("Cancel") }
        }
    )
}
