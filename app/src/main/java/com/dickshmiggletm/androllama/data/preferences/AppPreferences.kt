package com.dickshmiggletm.androllama.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dickshmiggletm.androllama.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "androllama_prefs")

@Singleton
class AppPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val dataStore = context.dataStore

    // ── Keys ──────────────────────────────────────────────────────────────────

    companion object {
        val OLLAMA_BASE_URL = stringPreferencesKey("ollama_base_url")
        val ACTIVE_MODEL = stringPreferencesKey("active_model")
        val ACTIVE_EMBEDDING_MODEL = stringPreferencesKey("active_embedding_model")
        val SYSTEM_PROMPT = stringPreferencesKey("system_prompt")
        val TEMPERATURE = floatPreferencesKey("temperature")
        val TOP_P = floatPreferencesKey("top_p")
        val TOP_K = intPreferencesKey("top_k")
        val NUM_CTX = intPreferencesKey("num_ctx")
        val NUM_THREADS = intPreferencesKey("num_threads")
        val THEME_MODE = stringPreferencesKey("theme_mode")  // system | light | dark
        val WEB_SEARCH_ENABLED = booleanPreferencesKey("web_search_enabled")
        val WEB_SEARCH_ENGINE = stringPreferencesKey("web_search_engine")
        val BRAVE_API_KEY = stringPreferencesKey("brave_api_key")
        val RAG_ENABLED = booleanPreferencesKey("rag_enabled")
        val RAG_TOP_K = intPreferencesKey("rag_top_k")
        val RAG_SIMILARITY_THRESHOLD = floatPreferencesKey("rag_similarity_threshold")
        val TOOL_EXECUTION_ENABLED = booleanPreferencesKey("tool_execution_enabled")
        val STREAMING_ENABLED = booleanPreferencesKey("streaming_enabled")
        val SEND_ON_ENTER = booleanPreferencesKey("send_on_enter")
        val FONT_SIZE = intPreferencesKey("font_size")  // 12-20
        val SHOW_TOKEN_STATS = booleanPreferencesKey("show_token_stats")
        val AUTO_TITLE = booleanPreferencesKey("auto_title")
        val MAX_HISTORY_MESSAGES = intPreferencesKey("max_history_messages")
        val KEEP_ALIVE = stringPreferencesKey("keep_alive")  // e.g. "5m"
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val CONNECTION_TIMEOUT = intPreferencesKey("connection_timeout")  // seconds
        val ONBOARDING_COMPLETE = booleanPreferencesKey("onboarding_complete")
    }

    // ── Flows ─────────────────────────────────────────────────────────────────

    val ollamaBaseUrlFlow: Flow<String> = dataStore.data
        .map { it[OLLAMA_BASE_URL] ?: BuildConfig.OLLAMA_DEFAULT_HOST }

    val activeModelFlow: Flow<String> = dataStore.data
        .map { it[ACTIVE_MODEL] ?: "" }

    val activeEmbeddingModelFlow: Flow<String> = dataStore.data
        .map { it[ACTIVE_EMBEDDING_MODEL] ?: "nomic-embed-text" }

    val themeModeFlow: Flow<String> = dataStore.data
        .map { it[THEME_MODE] ?: "system" }

    val webSearchEnabledFlow: Flow<Boolean> = dataStore.data
        .map { it[WEB_SEARCH_ENABLED] ?: false }

    val ragEnabledFlow: Flow<Boolean> = dataStore.data
        .map { it[RAG_ENABLED] ?: false }

    val toolExecutionEnabledFlow: Flow<Boolean> = dataStore.data
        .map { it[TOOL_EXECUTION_ENABLED] ?: true }

    val streamingEnabledFlow: Flow<Boolean> = dataStore.data
        .map { it[STREAMING_ENABLED] ?: true }

    val temperatureFlow: Flow<Float> = dataStore.data
        .map { it[TEMPERATURE] ?: 0.7f }

    val systemPromptFlow: Flow<String> = dataStore.data
        .map { it[SYSTEM_PROMPT] ?: "You are a helpful AI assistant." }

    val showTokenStatsFlow: Flow<Boolean> = dataStore.data
        .map { it[SHOW_TOKEN_STATS] ?: false }

    val sendOnEnterFlow: Flow<Boolean> = dataStore.data
        .map { it[SEND_ON_ENTER] ?: true }

    val ragTopKFlow: Flow<Int> = dataStore.data
        .map { it[RAG_TOP_K] ?: 3 }

    val onboardingCompleteFlow: Flow<Boolean> = dataStore.data
        .map { it[ONBOARDING_COMPLETE] ?: false }

    // ── Blocking reads (for use in non-suspend contexts) ──────────────────────

    fun ollamaBaseUrl(): String = runBlocking {
        dataStore.data.first()[OLLAMA_BASE_URL] ?: BuildConfig.OLLAMA_DEFAULT_HOST
    }

    // ── Writes ────────────────────────────────────────────────────────────────

    suspend fun setOllamaBaseUrl(url: String) {
        dataStore.edit { it[OLLAMA_BASE_URL] = url }
    }

    suspend fun setActiveModel(model: String) {
        dataStore.edit { it[ACTIVE_MODEL] = model }
    }

    suspend fun setActiveEmbeddingModel(model: String) {
        dataStore.edit { it[ACTIVE_EMBEDDING_MODEL] = model }
    }

    suspend fun setThemeMode(mode: String) {
        dataStore.edit { it[THEME_MODE] = mode }
    }

    suspend fun setTemperature(temp: Float) {
        dataStore.edit { it[TEMPERATURE] = temp }
    }

    suspend fun setSystemPrompt(prompt: String) {
        dataStore.edit { it[SYSTEM_PROMPT] = prompt }
    }

    suspend fun setWebSearchEnabled(enabled: Boolean) {
        dataStore.edit { it[WEB_SEARCH_ENABLED] = enabled }
    }

    suspend fun setWebSearchEngine(engine: String) {
        dataStore.edit { it[WEB_SEARCH_ENGINE] = engine }
    }

    suspend fun setBraveApiKey(key: String) {
        dataStore.edit { it[BRAVE_API_KEY] = key }
    }

    suspend fun setRagEnabled(enabled: Boolean) {
        dataStore.edit { it[RAG_ENABLED] = enabled }
    }

    suspend fun setToolExecutionEnabled(enabled: Boolean) {
        dataStore.edit { it[TOOL_EXECUTION_ENABLED] = enabled }
    }

    suspend fun setStreamingEnabled(enabled: Boolean) {
        dataStore.edit { it[STREAMING_ENABLED] = enabled }
    }

    suspend fun setNumCtx(ctx: Int) {
        dataStore.edit { it[NUM_CTX] = ctx }
    }

    suspend fun setNumThreads(threads: Int) {
        dataStore.edit { it[NUM_THREADS] = threads }
    }

    suspend fun setSendOnEnter(enabled: Boolean) {
        dataStore.edit { it[SEND_ON_ENTER] = enabled }
    }

    suspend fun setShowTokenStats(show: Boolean) {
        dataStore.edit { it[SHOW_TOKEN_STATS] = show }
    }

    suspend fun setRagTopK(k: Int) {
        dataStore.edit { it[RAG_TOP_K] = k }
    }

    suspend fun setOnboardingComplete(complete: Boolean) {
        dataStore.edit { it[ONBOARDING_COMPLETE] = complete }
    }

    suspend fun getAllSettings(): Map<String, Any?> {
        val prefs = dataStore.data.first()
        return mapOf(
            "ollamaBaseUrl" to (prefs[OLLAMA_BASE_URL] ?: BuildConfig.OLLAMA_DEFAULT_HOST),
            "activeModel" to (prefs[ACTIVE_MODEL] ?: ""),
            "temperature" to (prefs[TEMPERATURE] ?: 0.7f),
            "numCtx" to (prefs[NUM_CTX] ?: 4096),
            "numThreads" to (prefs[NUM_THREADS] ?: 4),
            "webSearchEnabled" to (prefs[WEB_SEARCH_ENABLED] ?: false),
            "ragEnabled" to (prefs[RAG_ENABLED] ?: false),
            "toolExecutionEnabled" to (prefs[TOOL_EXECUTION_ENABLED] ?: true),
            "streamingEnabled" to (prefs[STREAMING_ENABLED] ?: true),
        )
    }
}
