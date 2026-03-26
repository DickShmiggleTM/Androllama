package com.dickshmiggletm.androllama.ui.rag

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.dickshmiggletm.androllama.data.db.entities.RagDocumentEntity
import com.dickshmiggletm.androllama.data.preferences.AppPreferences
import com.dickshmiggletm.androllama.data.repository.RagRepository
import com.dickshmiggletm.androllama.ui.theme.OllamaGreen
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RagUiState(
    val documents: List<RagDocumentEntity> = emptyList(),
    val isIndexing: Boolean = false,
    val indexingDocName: String = "",
    val error: String? = null,
    val searchQuery: String = "",
    val searchResults: List<com.dickshmiggletm.androllama.data.repository.SearchResult> = emptyList(),
    val isSearching: Boolean = false,
    val embeddingModel: String = "nomic-embed-text",
    val activeCollection: String = "default"
)

@HiltViewModel
class RagViewModel @Inject constructor(
    private val ragRepository: RagRepository,
    private val preferences: AppPreferences
) : ViewModel() {

    val _uiState = MutableStateFlow(RagUiState())
    val uiState: StateFlow<RagUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            preferences.activeEmbeddingModelFlow.collect { model ->
                _uiState.update { it.copy(embeddingModel = model) }
            }
        }
        viewModelScope.launch {
            ragRepository.getAllDocuments().collect { docs ->
                _uiState.update { it.copy(documents = docs) }
            }
        }
    }

    fun ingestDocument(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isIndexing = true, indexingDocName = uri.lastPathSegment ?: "document") }
            runCatching {
                ragRepository.ingestDocument(uri, _uiState.value.activeCollection)
            }.onFailure { e ->
                _uiState.update { it.copy(error = "Indexing failed: ${e.message}") }
            }
            _uiState.update { it.copy(isIndexing = false, indexingDocName = "") }
        }
    }

    fun deleteDocument(id: String) {
        viewModelScope.launch { ragRepository.deleteDocument(id) }
    }

    fun search() {
        val query = _uiState.value.searchQuery
        if (query.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSearching = true, searchResults = emptyList()) }
            val results = ragRepository.search(query, _uiState.value.activeCollection, topK = 5)
            _uiState.update { it.copy(searchResults = results, isSearching = false) }
        }
    }

    fun setSearchQuery(q: String) = _uiState.update { it.copy(searchQuery = q) }
    fun dismissError() = _uiState.update { it.copy(error = null) }
}

@Composable
fun RagScreen(
    sharedFileUri: Uri? = null,
    viewModel: RagViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Auto-ingest shared file
    LaunchedEffect(sharedFileUri) {
        sharedFileUri?.let { viewModel.ingestDocument(it) }
    }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.ingestDocument(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("RAG Documents") })
        },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                filePicker.launch(arrayOf(
                    "application/pdf", "text/plain", "text/markdown",
                    "text/html", "application/msword",
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                ))
            }) {
                Icon(Icons.Filled.Add, "Add document")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {

            // Error banner
            state.error?.let { err ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(err, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onErrorContainer)
                        TextButton(onClick = viewModel::dismissError) { Text("OK") }
                    }
                }
            }

            // Indexing progress
            if (state.isIndexing) {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text("Indexing ${state.indexingDocName}...")
                    }
                }
            }

            // Search bar
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = viewModel::setSearchQuery,
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Test search query") },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp)
                )
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = viewModel::search) {
                    if (state.isSearching) CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    else Icon(Icons.Filled.Search, "Search")
                }
            }

            // Search results
            if (state.searchResults.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Search Results", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        state.searchResults.forEach { result ->
                            Column(modifier = Modifier.padding(bottom = 8.dp)) {
                                Text(
                                    "Score: ${"%.3f".format(result.similarity)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OllamaGreen
                                )
                                Text(
                                    result.chunk.content.take(200),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            // Embedding model info
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Memory, null, modifier = Modifier.size(16.dp), tint = OllamaGreen)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Embedding: ${state.embeddingModel}",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            // Documents list
            if (state.documents.isEmpty() && !state.isIndexing) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.Description, null, modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(16.dp))
                        Text("No documents indexed.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Tap + to add a PDF, text, or markdown file.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline)
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item { Text("Documents (${state.documents.size})",
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 4.dp)) }

                    items(state.documents, key = { it.id }) { doc ->
                        DocumentCard(doc = doc, onDelete = { viewModel.deleteDocument(doc.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun DocumentCard(doc: RagDocumentEntity, onDelete: () -> Unit) {
    var showMenu by remember { mutableStateOf(false) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                when {
                    doc.mimeType == "application/pdf" -> Icons.Filled.PictureAsPdf
                    doc.mimeType.startsWith("text/") -> Icons.Filled.Description
                    else -> Icons.Filled.InsertDriveFile
                },
                null,
                tint = if (doc.isIndexed) OllamaGreen else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(36.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(doc.name, fontWeight = FontWeight.Medium, maxLines = 1)
                Text(
                    "${formatSize(doc.fileSize)} · ${doc.chunkCount} chunks · ${doc.collectionName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!doc.isIndexed) {
                    Text("Indexing...", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error)
                }
            }

            Box {
                IconButton(onClick = { showMenu = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.MoreVert, "Options", modifier = Modifier.size(18.dp))
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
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

private fun formatSize(bytes: Long): String = when {
    bytes >= 1_000_000 -> "%.1f MB".format(bytes / 1_000_000.0)
    bytes >= 1_000 -> "${bytes / 1_000} KB"
    else -> "$bytes B"
}
