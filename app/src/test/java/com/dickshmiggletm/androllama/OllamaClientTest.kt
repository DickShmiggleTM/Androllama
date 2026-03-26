package com.dickshmiggletm.androllama

import com.dickshmiggletm.androllama.data.api.ChatMessage
import com.dickshmiggletm.androllama.data.api.ChatRequest
import com.dickshmiggletm.androllama.data.api.ChatResponse
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests for JSON serialization of Ollama API models.
 */
class OllamaClientTest {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }

    @Test
    fun `ChatResponse deserializes streaming chunk correctly`() {
        val ndjsonLine = """{"model":"llama3.2:3b","created_at":"2024-01-01T00:00:00Z","message":{"role":"assistant","content":"Hello"},"done":false}"""
        val response = json.decodeFromString(ChatResponse.serializer(), ndjsonLine)
        assertEquals("llama3.2:3b", response.model)
        assertEquals("Hello", response.message?.content)
        assertEquals(false, response.done)
    }

    @Test
    fun `ChatResponse deserializes final chunk with stats`() {
        val ndjsonLine = """{"model":"llama3.2:3b","created_at":"2024-01-01T00:00:00Z","message":{"role":"assistant","content":""},"done":true,"total_duration":1234567890,"eval_count":42}"""
        val response = json.decodeFromString(ChatResponse.serializer(), ndjsonLine)
        assertTrue(response.done)
        assertEquals(42, response.evalCount)
        assertEquals(1234567890L, response.totalDuration)
    }

    @Test
    fun `ChatRequest serializes correctly`() {
        val request = ChatRequest(
            model = "llama3.2:3b",
            messages = listOf(
                ChatMessage(role = "user", content = "Hello!")
            ),
            stream = true
        )
        val serialized = json.encodeToString(ChatRequest.serializer(), request)
        assertTrue(serialized.contains("\"model\":\"llama3.2:3b\""))
        assertTrue(serialized.contains("\"stream\":true"))
        assertTrue(serialized.contains("Hello!"))
    }

    @Test
    fun `ChatMessage with tool calls deserializes correctly`() {
        val json2 = """{"role":"assistant","content":"","tool_calls":[{"function":{"name":"get_datetime","arguments":{}}}]}"""
        val msg = json.decodeFromString(ChatMessage.serializer(), json2)
        assertEquals("assistant", msg.role)
        assertNotNull(msg.toolCalls)
        assertEquals("get_datetime", msg.toolCalls!!.first().function.name)
    }
}
