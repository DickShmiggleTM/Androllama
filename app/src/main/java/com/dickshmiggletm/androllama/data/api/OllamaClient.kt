package com.dickshmiggletm.androllama.data.api

import com.dickshmiggletm.androllama.data.preferences.AppPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Low-level streaming client for Ollama. Uses OkHttp directly for
 * NDJSON streaming, bypassing Retrofit's non-streaming limitations.
 */
@Singleton
class OllamaClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val preferences: AppPreferences,
    private val json: Json
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    // ── Chat Streaming ────────────────────────────────────────────────────────

    fun streamChat(request: ChatRequest): Flow<ChatResponse> = flow {
        val baseUrl = preferences.ollamaBaseUrl()
        val requestJson = json.encodeToString(ChatRequest.serializer(), request)

        val httpRequest = Request.Builder()
            .url("$baseUrl/api/chat")
            .post(requestJson.toRequestBody(jsonMediaType))
            .build()

        val response = okHttpClient.newCall(httpRequest).execute()

        if (!response.isSuccessful) {
            throw OllamaException("Chat failed: HTTP ${response.code} - ${response.message}")
        }

        response.body?.use { body ->
            body.source().let { source ->
                while (!source.exhausted()) {
                    val line = source.readUtf8Line() ?: break
                    if (line.isBlank()) continue
                    val chunk = json.decodeFromString(ChatResponse.serializer(), line)
                    emit(chunk)
                    if (chunk.done) break
                }
            }
        } ?: throw OllamaException("Empty response body from chat endpoint")
    }.flowOn(Dispatchers.IO)

    // ── Generate Streaming ────────────────────────────────────────────────────

    fun streamGenerate(request: GenerateRequest): Flow<GenerateResponse> = flow {
        val baseUrl = preferences.ollamaBaseUrl()
        val requestJson = json.encodeToString(GenerateRequest.serializer(), request)

        val httpRequest = Request.Builder()
            .url("$baseUrl/api/generate")
            .post(requestJson.toRequestBody(jsonMediaType))
            .build()

        val response = okHttpClient.newCall(httpRequest).execute()

        if (!response.isSuccessful) {
            throw OllamaException("Generate failed: HTTP ${response.code} - ${response.message}")
        }

        response.body?.use { body ->
            body.source().let { source ->
                while (!source.exhausted()) {
                    val line = source.readUtf8Line() ?: break
                    if (line.isBlank()) continue
                    val chunk = json.decodeFromString(GenerateResponse.serializer(), line)
                    emit(chunk)
                    if (chunk.done) break
                }
            }
        } ?: throw OllamaException("Empty response body from generate endpoint")
    }.flowOn(Dispatchers.IO)

    // ── Model Pull Streaming ──────────────────────────────────────────────────

    fun streamPull(modelName: String): Flow<PullResponse> = flow {
        val baseUrl = preferences.ollamaBaseUrl()
        val request = PullRequest(name = modelName)
        val requestJson = json.encodeToString(PullRequest.serializer(), request)

        val httpRequest = Request.Builder()
            .url("$baseUrl/api/pull")
            .post(requestJson.toRequestBody(jsonMediaType))
            .build()

        val response = okHttpClient.newCall(httpRequest).execute()

        if (!response.isSuccessful) {
            throw OllamaException("Pull failed: HTTP ${response.code}")
        }

        response.body?.use { body ->
            body.source().let { source ->
                while (!source.exhausted()) {
                    val line = source.readUtf8Line() ?: break
                    if (line.isBlank()) continue
                    val chunk = json.decodeFromString(PullResponse.serializer(), line)
                    emit(chunk)
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    // ── Embeddings ────────────────────────────────────────────────────────────

    suspend fun embed(model: String, text: String): List<Float> = withContext(Dispatchers.IO) {
        val baseUrl = preferences.ollamaBaseUrl()
        val request = EmbeddingRequest(model = model, prompt = text)
        val requestJson = json.encodeToString(EmbeddingRequest.serializer(), request)

        val httpRequest = Request.Builder()
            .url("$baseUrl/api/embeddings")
            .post(requestJson.toRequestBody(jsonMediaType))
            .build()

        val response = okHttpClient.newCall(httpRequest).execute()

        if (!response.isSuccessful) {
            throw OllamaException("Embedding failed: HTTP ${response.code}")
        }

        val responseBody = response.body?.string()
            ?: throw OllamaException("Empty embedding response")

        json.decodeFromString(EmbeddingResponse.serializer(), responseBody).embedding
    }

    // ── Health Check ──────────────────────────────────────────────────────────

    suspend fun checkHealth(): Boolean = withContext(Dispatchers.IO) {
        try {
            val baseUrl = preferences.ollamaBaseUrl()
            val request = Request.Builder().url("$baseUrl/api/version").get().build()
            val response = okHttpClient.newCall(request).execute()
            response.isSuccessful
        } catch (e: Exception) {
            false
        }
    }
}

class OllamaException(message: String, cause: Throwable? = null) : Exception(message, cause)
