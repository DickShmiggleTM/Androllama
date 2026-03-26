package com.dickshmiggletm.androllama.data.repository

import android.content.Context
import android.net.Uri
import com.dickshmiggletm.androllama.data.api.OllamaClient
import com.dickshmiggletm.androllama.data.db.dao.RagDao
import com.dickshmiggletm.androllama.data.db.entities.RagChunkEntity
import com.dickshmiggletm.androllama.data.db.entities.RagDocumentEntity
import com.dickshmiggletm.androllama.data.preferences.AppPreferences
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.sqrt

@Singleton
class RagRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ragDao: RagDao,
    private val ollamaClient: OllamaClient,
    private val preferences: AppPreferences
) {
    private val CHUNK_SIZE = 512      // tokens approx, measured in chars × 0.75
    private val CHUNK_OVERLAP = 64
    private val CHAR_MULTIPLIER = 4   // ~4 chars per token

    // ── Document ingestion ────────────────────────────────────────────────────

    fun getAllDocuments(): Flow<List<RagDocumentEntity>> = ragDao.getAllDocuments()

    suspend fun ingestDocument(
        uri: Uri,
        collectionName: String = "default",
        tags: String = ""
    ): RagDocumentEntity = withContext(Dispatchers.IO) {
        val contentResolver = context.contentResolver
        val mimeType = contentResolver.getType(uri) ?: "text/plain"
        val fileName = getFileName(uri)

        val text = when {
            mimeType == "application/pdf" -> extractPdfText(contentResolver.openInputStream(uri)!!)
            mimeType.startsWith("text/") -> contentResolver.openInputStream(uri)!!.bufferedReader().readText()
            mimeType == "text/html" || fileName.endsWith(".html") ->
                Jsoup.parse(contentResolver.openInputStream(uri)!!.bufferedReader().readText()).text()
            else -> contentResolver.openInputStream(uri)!!.bufferedReader().readText()
        }

        val fileSize = contentResolver.openInputStream(uri)?.use { it.available().toLong() } ?: 0L

        val document = RagDocumentEntity(
            id = UUID.randomUUID().toString(),
            name = fileName,
            path = uri.toString(),
            mimeType = mimeType,
            fileSize = fileSize,
            embeddingModel = preferences.activeEmbeddingModelFlow.first(),
            collectionName = collectionName,
            tags = tags
        )
        ragDao.insertDocument(document)

        // Start indexing
        indexDocument(document, text)
        document
    }

    private suspend fun indexDocument(document: RagDocumentEntity, text: String) {
        val embeddingModel = preferences.activeEmbeddingModelFlow.first()
        val chunks = chunkText(text)
        val chunkEntities = mutableListOf<RagChunkEntity>()

        for ((index, chunk) in chunks.withIndex()) {
            val embedding = ollamaClient.embed(embeddingModel, chunk)
            chunkEntities.add(
                RagChunkEntity(
                    id = UUID.randomUUID().toString(),
                    documentId = document.id,
                    content = chunk,
                    chunkIndex = index,
                    embedding = floatArrayToBytes(embedding.toFloatArray()),
                    tokenCount = chunk.length / CHAR_MULTIPLIER
                )
            )
        }

        ragDao.insertChunks(chunkEntities)
        ragDao.markDocumentIndexed(
            id = document.id,
            indexed = true,
            timestamp = System.currentTimeMillis(),
            chunkCount = chunkEntities.size
        )
    }

    // ── Similarity Search ─────────────────────────────────────────────────────

    suspend fun search(
        query: String,
        collection: String = "default",
        topK: Int = 3,
        threshold: Float = 0.3f
    ): List<SearchResult> = withContext(Dispatchers.Default) {
        val embeddingModel = preferences.activeEmbeddingModelFlow.first()
        val queryEmbedding = ollamaClient.embed(embeddingModel, query).toFloatArray()

        val allChunks = ragDao.getAllChunksInCollection(collection)

        allChunks.map { chunk ->
            val chunkEmbedding = bytesToFloatArray(chunk.embedding)
            val similarity = cosineSimilarity(queryEmbedding, chunkEmbedding)
            SearchResult(chunk = chunk, similarity = similarity)
        }
            .filter { it.similarity >= threshold }
            .sortedByDescending { it.similarity }
            .take(topK)
    }

    suspend fun deleteDocument(documentId: String) {
        ragDao.deleteChunksForDocument(documentId)
        ragDao.deleteDocumentById(documentId)
    }

    // ── Text Chunking ─────────────────────────────────────────────────────────

    private fun chunkText(text: String): List<String> {
        val chunkCharSize = CHUNK_SIZE * CHAR_MULTIPLIER
        val overlapCharSize = CHUNK_OVERLAP * CHAR_MULTIPLIER
        val chunks = mutableListOf<String>()

        // Split on paragraph boundaries first, then by size
        val paragraphs = text.split(Regex("\n{2,}")).filter { it.isNotBlank() }
        val currentChunk = StringBuilder()

        for (paragraph in paragraphs) {
            if (currentChunk.length + paragraph.length > chunkCharSize && currentChunk.isNotEmpty()) {
                chunks.add(currentChunk.toString().trim())
                // Keep overlap from end of current chunk
                val overlap = currentChunk.toString().takeLast(overlapCharSize)
                currentChunk.clear()
                currentChunk.append(overlap)
            }
            currentChunk.append(paragraph).append("\n\n")
        }
        if (currentChunk.isNotBlank()) {
            chunks.add(currentChunk.toString().trim())
        }

        return chunks.ifEmpty { listOf(text.take(chunkCharSize)) }
    }

    // ── PDF Extraction ────────────────────────────────────────────────────────

    private fun extractPdfText(inputStream: InputStream): String {
        return PDDocument.load(inputStream).use { doc ->
            PDFTextStripper().getText(doc)
        }
    }

    // ── Embedding Math ────────────────────────────────────────────────────────

    private fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size) return 0f
        var dot = 0f
        var normA = 0f
        var normB = 0f
        for (i in a.indices) {
            dot += a[i] * b[i]
            normA += a[i] * a[i]
            normB += b[i] * b[i]
        }
        val denom = sqrt(normA) * sqrt(normB)
        return if (denom == 0f) 0f else dot / denom
    }

    private fun floatArrayToBytes(floats: FloatArray): ByteArray {
        val buffer = ByteBuffer.allocate(floats.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        floats.forEach { buffer.putFloat(it) }
        return buffer.array()
    }

    private fun bytesToFloatArray(bytes: ByteArray): FloatArray {
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        return FloatArray(bytes.size / 4) { buffer.getFloat() }
    }

    private fun getFileName(uri: Uri): String {
        return uri.lastPathSegment ?: "document_${System.currentTimeMillis()}"
    }

    private fun List<Float>.toFloatArray(): FloatArray = FloatArray(size) { this[it] }
}

data class SearchResult(
    val chunk: RagChunkEntity,
    val similarity: Float
)
