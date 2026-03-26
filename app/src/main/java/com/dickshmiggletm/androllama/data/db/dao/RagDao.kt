package com.dickshmiggletm.androllama.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.dickshmiggletm.androllama.data.db.entities.RagChunkEntity
import com.dickshmiggletm.androllama.data.db.entities.RagDocumentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RagDao {

    // ── Documents ─────────────────────────────────────────────────────────────

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(document: RagDocumentEntity)

    @Update
    suspend fun updateDocument(document: RagDocumentEntity)

    @Delete
    suspend fun deleteDocument(document: RagDocumentEntity)

    @Query("SELECT * FROM rag_documents ORDER BY created_at DESC")
    fun getAllDocuments(): Flow<List<RagDocumentEntity>>

    @Query("SELECT * FROM rag_documents WHERE collection_name = :collection ORDER BY created_at DESC")
    fun getDocumentsByCollection(collection: String): Flow<List<RagDocumentEntity>>

    @Query("SELECT * FROM rag_documents WHERE id = :id")
    suspend fun getDocumentById(id: String): RagDocumentEntity?

    @Query("UPDATE rag_documents SET is_indexed = :indexed, indexed_at = :timestamp, chunk_count = :chunkCount WHERE id = :id")
    suspend fun markDocumentIndexed(id: String, indexed: Boolean, timestamp: Long, chunkCount: Int)

    @Query("DELETE FROM rag_documents WHERE id = :id")
    suspend fun deleteDocumentById(id: String)

    @Query("SELECT DISTINCT collection_name FROM rag_documents")
    suspend fun getAllCollections(): List<String>

    // ── Chunks ────────────────────────────────────────────────────────────────

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChunk(chunk: RagChunkEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChunks(chunks: List<RagChunkEntity>)

    @Query("SELECT * FROM rag_chunks WHERE document_id = :documentId ORDER BY chunk_index ASC")
    suspend fun getChunksForDocument(documentId: String): List<RagChunkEntity>

    @Query("DELETE FROM rag_chunks WHERE document_id = :documentId")
    suspend fun deleteChunksForDocument(documentId: String)

    @Query("SELECT COUNT(*) FROM rag_chunks WHERE document_id = :documentId")
    suspend fun getChunkCountForDocument(documentId: String): Int

    // All chunks for similarity search (embedding is loaded in-memory for cosine similarity)
    @Query("""
        SELECT rc.* FROM rag_chunks rc
        INNER JOIN rag_documents rd ON rc.document_id = rd.id
        WHERE rd.collection_name = :collection
    """)
    suspend fun getAllChunksInCollection(collection: String): List<RagChunkEntity>

    @Query("SELECT rc.* FROM rag_chunks rc WHERE rc.id IN (:ids)")
    suspend fun getChunksByIds(ids: List<String>): List<RagChunkEntity>
}
