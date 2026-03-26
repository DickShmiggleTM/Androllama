package com.dickshmiggletm.androllama.ui.logs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.dickshmiggletm.androllama.data.db.entities.AppLogEntity
import com.dickshmiggletm.androllama.data.repository.LogRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

data class LogsUiState(
    val logs: List<AppLogEntity> = emptyList(),
    val levelFilter: String = "ALL",
    val autoScroll: Boolean = true
)

@HiltViewModel
class LogsViewModel @Inject constructor(private val logRepository: LogRepository) : ViewModel() {

    val _uiState = MutableStateFlow(LogsUiState())
    val uiState: StateFlow<LogsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            logRepository.getRecentLogs(1000).collect { logs ->
                val filtered = if (_uiState.value.levelFilter == "ALL") logs
                else logs.filter { it.level == _uiState.value.levelFilter }
                _uiState.update { it.copy(logs = filtered) }
            }
        }
    }

    fun setFilter(level: String) = _uiState.update { it.copy(levelFilter = level) }

    fun clearLogs() {
        viewModelScope.launch { logRepository.clearLogs() }
    }
}

@Composable
fun LogsScreen(
    onBack: () -> Unit,
    viewModel: LogsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    LaunchedEffect(state.logs.size) {
        if (state.autoScroll && state.logs.isNotEmpty()) {
            listState.animateScrollToItem(state.logs.size - 1)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Logs") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back") }
                },
                actions = {
                    IconButton(onClick = viewModel::clearLogs) {
                        Icon(Icons.Filled.DeleteSweep, "Clear logs")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).background(Color(0xFF0D1117))) {

            // Level filter chips
            Row(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("ALL", "DEBUG", "INFO", "WARN", "ERROR").forEach { level ->
                    FilterChip(
                        selected = state.levelFilter == level,
                        onClick = { viewModel.setFilter(level) },
                        label = { Text(level, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = levelColor(level).copy(alpha = 0.3f),
                            selectedLabelColor = levelColor(level)
                        )
                    )
                }
            }

            if (state.logs.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No logs", color = Color(0xFF8B949E), fontFamily = FontFamily.Monospace)
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(4.dp)
                ) {
                    items(state.logs, key = { it.id }) { log ->
                        LogLine(log)
                    }
                }
            }
        }
    }
}

@Composable
private fun LogLine(log: AppLogEntity) {
    val color = levelColor(log.level)
    val time = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(Date(log.createdAt))

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 1.dp)) {
        Row {
            Text(
                time,
                color = Color(0xFF8B949E),
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                modifier = Modifier.width(80.dp)
            )
            Text(
                log.level.take(1),
                color = color,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(12.dp)
            )
            Text(
                "[${log.tag}] ",
                color = Color(0xFF8B949E),
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp
            )
            Text(
                log.message,
                color = color,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp
            )
        }
        log.throwable?.let { trace ->
            Text(
                trace.lines().take(3).joinToString("\n"),
                color = MaterialTheme.colorScheme.error,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                modifier = Modifier.padding(start = 96.dp)
            )
        }
    }
}

@Composable
private fun levelColor(level: String): Color = when (level) {
    "DEBUG" -> Color(0xFF8B949E)
    "INFO" -> Color(0xFF3FB950)
    "WARN" -> Color(0xFFD29922)
    "ERROR" -> Color(0xFFF85149)
    else -> Color(0xFFCDD9E5)
}
