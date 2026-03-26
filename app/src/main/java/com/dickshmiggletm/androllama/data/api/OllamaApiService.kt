package com.dickshmiggletm.androllama.data.api

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Streaming

/**
 * Retrofit interface for the Ollama REST API.
 * Streaming endpoints return ResponseBody for manual SSE/NDJSON parsing.
 */
interface OllamaApiService {

    // ── Version / Health ──────────────────────────────────────────────────────

    @GET("api/version")
    suspend fun getVersion(): Response<OllamaStatus>

    // ── Models ────────────────────────────────────────────────────────────────

    @GET("api/tags")
    suspend fun listModels(): Response<ModelsResponse>

    @GET("api/ps")
    suspend fun listRunningModels(): Response<RunningModels>

    @POST("api/pull")
    @Streaming
    suspend fun pullModel(@Body request: PullRequest): Response<ResponseBody>

    @DELETE("api/delete")
    suspend fun deleteModel(@Body request: DeleteModelRequest): Response<Unit>

    // ── Chat (streaming) ──────────────────────────────────────────────────────

    @POST("api/chat")
    @Streaming
    suspend fun chat(@Body request: ChatRequest): Response<ResponseBody>

    // ── Generate (streaming) ──────────────────────────────────────────────────

    @POST("api/generate")
    @Streaming
    suspend fun generate(@Body request: GenerateRequest): Response<ResponseBody>

    // ── Embeddings ────────────────────────────────────────────────────────────

    @POST("api/embeddings")
    suspend fun embed(@Body request: EmbeddingRequest): Response<EmbeddingResponse>
}
