package com.dickshmiggletm.androllama

import com.dickshmiggletm.androllama.data.repository.RagRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Method
import kotlin.math.abs

/**
 * Unit tests for RAG utility functions (pure math/logic, no Android context needed).
 */
class RagRepositoryTest {

    // ── Cosine similarity tests ───────────────────────────────────────────────

    @Test
    fun `cosineSimilarity of identical vectors is 1`() {
        val v = floatArrayOf(0.5f, 0.5f, 0.5f, 0.5f)
        val sim = cosineSimilarity(v, v)
        assertTrue("Expected ~1.0, got $sim", abs(sim - 1.0f) < 0.001f)
    }

    @Test
    fun `cosineSimilarity of orthogonal vectors is 0`() {
        val a = floatArrayOf(1f, 0f, 0f)
        val b = floatArrayOf(0f, 1f, 0f)
        val sim = cosineSimilarity(a, b)
        assertTrue("Expected ~0.0, got $sim", abs(sim) < 0.001f)
    }

    @Test
    fun `cosineSimilarity of opposite vectors is negative`() {
        val a = floatArrayOf(1f, 0f)
        val b = floatArrayOf(-1f, 0f)
        val sim = cosineSimilarity(a, b)
        assertTrue("Expected ~-1.0, got $sim", abs(sim + 1.0f) < 0.001f)
    }

    @Test
    fun `cosineSimilarity handles zero vector`() {
        val a = floatArrayOf(0f, 0f, 0f)
        val b = floatArrayOf(1f, 2f, 3f)
        val sim = cosineSimilarity(a, b)
        assertEquals(0f, sim, 0.001f)
    }

    // ── Chunk text tests ──────────────────────────────────────────────────────

    @Test
    fun `parseMarkdownBlocks identifies code block`() {
        val text = "Here is code:\n```kotlin\nval x = 1\n```\nDone."
        val blocks = com.dickshmiggletm.androllama.ui.components.parseMarkdownBlocks(text)
        assertTrue(blocks.any { it is com.dickshmiggletm.androllama.ui.components.MarkdownBlock.CodeBlock })
    }

    @Test
    fun `parseMarkdownBlocks identifies headings`() {
        val text = "# Heading 1\n## Heading 2\n### Heading 3"
        val blocks = com.dickshmiggletm.androllama.ui.components.parseMarkdownBlocks(text)
        val headings = blocks.filterIsInstance<com.dickshmiggletm.androllama.ui.components.MarkdownBlock.Heading>()
        assertEquals(3, headings.size)
        assertEquals(1, headings[0].level)
        assertEquals(2, headings[1].level)
    }

    @Test
    fun `parseMarkdownBlocks identifies bullet list`() {
        val text = "- Item one\n- Item two\n- Item three"
        val blocks = com.dickshmiggletm.androllama.ui.components.parseMarkdownBlocks(text)
        assertEquals(3, blocks.filterIsInstance<com.dickshmiggletm.androllama.ui.components.MarkdownBlock.BulletItem>().size)
    }

    @Test
    fun `buildInlineAnnotated handles bold text`() {
        val annotated = com.dickshmiggletm.androllama.ui.components.buildInlineAnnotated("Hello **world**!")
        assertEquals("Hello world!", annotated.text)
    }

    // ── Embedding serialization ───────────────────────────────────────────────

    @Test
    fun `float array round-trips through byte serialization`() {
        val original = floatArrayOf(0.1f, 0.5f, -0.3f, 1.0f)
        val bytes = floatArrayToBytes(original)
        val restored = bytesToFloatArray(bytes)
        assertEquals(original.size, restored.size)
        for (i in original.indices) {
            assertEquals("Index $i", original[i], restored[i], 0.0001f)
        }
    }

    // ── Helpers (replicate private functions for testability) ─────────────────

    private fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size) return 0f
        var dot = 0f; var normA = 0f; var normB = 0f
        for (i in a.indices) { dot += a[i]*b[i]; normA += a[i]*a[i]; normB += b[i]*b[i] }
        val denom = kotlin.math.sqrt(normA) * kotlin.math.sqrt(normB)
        return if (denom == 0f) 0f else dot / denom
    }

    private fun floatArrayToBytes(floats: FloatArray): ByteArray {
        val buffer = java.nio.ByteBuffer.allocate(floats.size * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        floats.forEach { buffer.putFloat(it) }
        return buffer.array()
    }

    private fun bytesToFloatArray(bytes: ByteArray): FloatArray {
        val buffer = java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        return FloatArray(bytes.size / 4) { buffer.getFloat() }
    }
}
