package com.dickshmiggletm.androllama.data.api

import com.google.gson.annotations.SerializedName
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// ─── Chat Models ──────────────────────────────────────────────────────────────

@Serializable
data class ChatMessage(
    val role: String,       // "system" | "user" | "assistant" | "tool"
    val content: String,
    @SerialName("tool_calls") val toolCalls: List<ToolCall>? = null,
    val images: List<String>? = null  // base64-encoded for multimodal
)

@Serializable
data class ToolCall(
    val function: ToolCallFunction
)

@Serializable
data class ToolCallFunction(
    val name: String,
    val arguments: Map<String, @Serializable(with = AnySerializer::class) Any>
)

@Serializable
data class ChatRequest(
    val model: String,
    val messages: List<ChatMessage>,
    val stream: Boolean = true,
    val tools: List<OllamaTool>? = null,
    val options: ModelOptions? = null,
    @SerialName("keep_alive") val keepAlive: String? = null
)

@Serializable
data class ChatResponse(
    val model: String,
    @SerialName("created_at") val createdAt: String,
    val message: ChatMessage?,
    val done: Boolean,
    @SerialName("total_duration") val totalDuration: Long? = null,
    @SerialName("load_duration") val loadDuration: Long? = null,
    @SerialName("prompt_eval_count") val promptEvalCount: Int? = null,
    @SerialName("eval_count") val evalCount: Int? = null,
    @SerialName("eval_duration") val evalDuration: Long? = null
)

// ─── Generate Models ──────────────────────────────────────────────────────────

@Serializable
data class GenerateRequest(
    val model: String,
    val prompt: String,
    val stream: Boolean = true,
    val system: String? = null,
    val context: List<Int>? = null,
    val options: ModelOptions? = null,
    @SerialName("keep_alive") val keepAlive: String? = null
)

@Serializable
data class GenerateResponse(
    val model: String,
    @SerialName("created_at") val createdAt: String,
    val response: String,
    val done: Boolean,
    val context: List<Int>? = null,
    @SerialName("total_duration") val totalDuration: Long? = null,
    @SerialName("eval_count") val evalCount: Int? = null
)

// ─── Model Management ─────────────────────────────────────────────────────────

@Serializable
data class ModelInfo(
    val name: String,
    @SerialName("modified_at") val modifiedAt: String? = null,
    val size: Long? = null,
    val digest: String? = null,
    val details: ModelDetails? = null
)

@Serializable
data class ModelDetails(
    val format: String? = null,
    val family: String? = null,
    val families: List<String>? = null,
    @SerialName("parameter_size") val parameterSize: String? = null,
    @SerialName("quantization_level") val quantizationLevel: String? = null
)

@Serializable
data class ModelsResponse(
    val models: List<ModelInfo>
)

@Serializable
data class PullRequest(
    val name: String,
    val stream: Boolean = true
)

@Serializable
data class PullResponse(
    val status: String,
    val digest: String? = null,
    val total: Long? = null,
    val completed: Long? = null
)

@Serializable
data class DeleteModelRequest(
    val name: String
)

// ─── Embeddings ───────────────────────────────────────────────────────────────

@Serializable
data class EmbeddingRequest(
    val model: String,
    val prompt: String
)

@Serializable
data class EmbeddingResponse(
    val embedding: List<Float>
)

// ─── Tool Definition (OpenAI-compatible format used by Ollama) ────────────────

@Serializable
data class OllamaTool(
    val type: String = "function",
    val function: OllamaToolFunction
)

@Serializable
data class OllamaToolFunction(
    val name: String,
    val description: String,
    val parameters: ToolParameters
)

@Serializable
data class ToolParameters(
    val type: String = "object",
    val properties: Map<String, ToolProperty>,
    val required: List<String> = emptyList()
)

@Serializable
data class ToolProperty(
    val type: String,
    val description: String,
    val enum: List<String>? = null
)

// ─── Options ──────────────────────────────────────────────────────────────────

@Serializable
data class ModelOptions(
    val temperature: Float? = null,
    @SerialName("top_p") val topP: Float? = null,
    @SerialName("top_k") val topK: Int? = null,
    @SerialName("num_ctx") val numCtx: Int? = null,
    @SerialName("num_thread") val numThread: Int? = null,
    @SerialName("num_gpu") val numGpu: Int? = null,
    @SerialName("repeat_penalty") val repeatPenalty: Float? = null,
    val seed: Int? = null,
    val stop: List<String>? = null
)

// ─── Status ───────────────────────────────────────────────────────────────────

@Serializable
data class OllamaStatus(
    val version: String? = null
)

@Serializable
data class RunningModels(
    val models: List<RunningModel>
)

@Serializable
data class RunningModel(
    val name: String,
    val model: String,
    val size: Long,
    val digest: String,
    @SerialName("expires_at") val expiresAt: String
)
