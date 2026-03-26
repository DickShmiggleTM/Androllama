package com.dickshmiggletm.androllama.data.db.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// ─── Conversations ────────────────────────────────────────────────────────────

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val model: String,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "system_prompt") val systemPrompt: String? = null,
    @ColumnInfo(name = "is_pinned") val isPinned: Boolean = false
)

// ─── Messages ─────────────────────────────────────────────────────────────────

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversation_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("conversation_id")]
)
data class MessageEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "conversation_id") val conversationId: String,
    val role: String,    // user | assistant | system | tool
    val content: String,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "tool_calls") val toolCallsJson: String? = null,
    @ColumnInfo(name = "tool_name") val toolName: String? = null,  // for role=tool responses
    @ColumnInfo(name = "total_duration") val totalDuration: Long? = null,
    @ColumnInfo(name = "eval_count") val evalCount: Int? = null,
    @ColumnInfo(name = "is_error") val isError: Boolean = false
)

// ─── Tool Definitions ─────────────────────────────────────────────────────────

@Entity(tableName = "tools")
data class ToolEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val version: String = "1.0.0",
    val author: String? = null,
    @ColumnInfo(name = "command_type") val commandType: String,  // shell | python | node | binary
    @ColumnInfo(name = "command_content") val commandContent: String,
    @ColumnInfo(name = "input_schema") val inputSchemaJson: String,
    @ColumnInfo(name = "output_schema") val outputSchemaJson: String? = null,
    @ColumnInfo(name = "is_enabled") val isEnabled: Boolean = true,
    @ColumnInfo(name = "is_builtin") val isBuiltin: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "last_used") val lastUsed: Long? = null,
    @ColumnInfo(name = "use_count") val useCount: Int = 0,
    @ColumnInfo(name = "timeout_seconds") val timeoutSeconds: Int = 30,
    @ColumnInfo(name = "requires_network") val requiresNetwork: Boolean = false,
    @ColumnInfo(name = "icon_name") val iconName: String? = null,
    val tags: String = ""  // comma-separated
)

// ─── RAG Documents ────────────────────────────────────────────────────────────

@Entity(tableName = "rag_documents")
data class RagDocumentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val path: String,
    @ColumnInfo(name = "mime_type") val mimeType: String,
    @ColumnInfo(name = "file_size") val fileSize: Long,
    @ColumnInfo(name = "chunk_count") val chunkCount: Int = 0,
    @ColumnInfo(name = "embedding_model") val embeddingModel: String,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "indexed_at") val indexedAt: Long? = null,
    @ColumnInfo(name = "is_indexed") val isIndexed: Boolean = false,
    val tags: String = "",
    @ColumnInfo(name = "collection_name") val collectionName: String = "default"
)

// ─── RAG Chunks ───────────────────────────────────────────────────────────────

@Entity(
    tableName = "rag_chunks",
    foreignKeys = [
        ForeignKey(
            entity = RagDocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["document_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("document_id")]
)
data class RagChunkEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "document_id") val documentId: String,
    val content: String,
    @ColumnInfo(name = "chunk_index") val chunkIndex: Int,
    val embedding: ByteArray,  // float32 array serialized as bytes
    @ColumnInfo(name = "page_number") val pageNumber: Int? = null,
    @ColumnInfo(name = "token_count") val tokenCount: Int = 0
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as RagChunkEntity
        return id == other.id && documentId == other.documentId && embedding.contentEquals(other.embedding)
    }

    override fun hashCode(): Int = 31 * id.hashCode() + embedding.contentHashCode()
}

// ─── App Logs ─────────────────────────────────────────────────────────────────

@Entity(tableName = "app_logs")
data class AppLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val level: String,    // DEBUG | INFO | WARN | ERROR
    val tag: String,
    val message: String,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    val throwable: String? = null
)

// ─── Web Search Cache ─────────────────────────────────────────────────────────

@Entity(tableName = "web_search_cache")
data class WebSearchCacheEntity(
    @PrimaryKey val query: String,
    @ColumnInfo(name = "results_json") val resultsJson: String,
    @ColumnInfo(name = "cached_at") val cachedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "expires_at") val expiresAt: Long
)
