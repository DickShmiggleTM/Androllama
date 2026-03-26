package com.dickshmiggletm.androllama.data.repository

import com.dickshmiggletm.androllama.data.api.ModelInfo
import com.dickshmiggletm.androllama.data.api.OllamaApiService
import com.dickshmiggletm.androllama.data.api.OllamaClient
import com.dickshmiggletm.androllama.data.api.OllamaException
import com.dickshmiggletm.androllama.data.api.PullResponse
import com.dickshmiggletm.androllama.data.api.RunningModel
import com.dickshmiggletm.androllama.data.preferences.AppPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ModelRepository @Inject constructor(
    private val apiService: OllamaApiService,
    private val ollamaClient: OllamaClient,
    private val preferences: AppPreferences
) {

    suspend fun listModels(): Result<List<ModelInfo>> = runCatching {
        val response = apiService.listModels()
        if (response.isSuccessful) {
            response.body()?.models ?: emptyList()
        } else {
            throw OllamaException("Failed to list models: ${response.code()} ${response.message()}")
        }
    }

    suspend fun listRunningModels(): Result<List<RunningModel>> = runCatching {
        val response = apiService.listRunningModels()
        if (response.isSuccessful) {
            response.body()?.models ?: emptyList()
        } else {
            throw OllamaException("Failed to list running models: ${response.code()}")
        }
    }

    fun pullModel(modelName: String): Flow<PullResponse> =
        ollamaClient.streamPull(modelName)

    suspend fun deleteModel(modelName: String): Result<Unit> = runCatching {
        val response = apiService.deleteModel(
            com.dickshmiggletm.androllama.data.api.DeleteModelRequest(name = modelName)
        )
        if (!response.isSuccessful) {
            throw OllamaException("Failed to delete model: ${response.code()}")
        }
    }

    suspend fun checkConnection(): Boolean = ollamaClient.checkHealth()

    suspend fun setActiveModel(model: String) = preferences.setActiveModel(model)

    suspend fun getActiveModel(): String = preferences.activeModelFlow.first()

    // Curated list of recommended models for Android hardware
    fun getRecommendedModels(): List<RecommendedModel> = listOf(
        RecommendedModel("llama3.2:1b", "Llama 3.2 1B", "~0.8GB", "Fast, very lightweight"),
        RecommendedModel("llama3.2:3b", "Llama 3.2 3B", "~2GB", "Good balance for most tasks"),
        RecommendedModel("qwen2.5:0.5b", "Qwen 2.5 0.5B", "~0.4GB", "Ultra-lightweight"),
        RecommendedModel("qwen2.5:1.5b", "Qwen 2.5 1.5B", "~1GB", "Lightweight, multilingual"),
        RecommendedModel("qwen2.5:3b", "Qwen 2.5 3B", "~1.9GB", "Capable, multilingual"),
        RecommendedModel("phi3.5:mini", "Phi 3.5 Mini", "~2.2GB", "Microsoft's efficient model"),
        RecommendedModel("gemma2:2b", "Gemma 2 2B", "~1.6GB", "Google's lightweight model"),
        RecommendedModel("nomic-embed-text", "Nomic Embed Text", "~0.3GB", "Embedding model for RAG"),
        RecommendedModel("mxbai-embed-large", "MxBai Embed Large", "~0.7GB", "High-quality embeddings"),
    )
}

data class RecommendedModel(
    val name: String,
    val displayName: String,
    val size: String,
    val description: String,
    val isEmbedding: Boolean = name.contains("embed")
)
