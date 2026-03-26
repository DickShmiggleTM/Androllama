package com.dickshmiggletm.androllama.data.repository

import android.content.Context
import com.dickshmiggletm.androllama.data.api.OllamaTool
import com.dickshmiggletm.androllama.data.api.OllamaToolFunction
import com.dickshmiggletm.androllama.data.api.ToolParameters
import com.dickshmiggletm.androllama.data.api.ToolProperty
import com.dickshmiggletm.androllama.data.db.entities.ToolEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class ToolExecutionResult(
    val toolName: String,
    val success: Boolean,
    val output: String,
    val errorMessage: String? = null,
    val durationMs: Long = 0
)

data class ToolExecutionProgress(
    val toolName: String,
    val status: Status,
    val message: String = ""
) {
    enum class Status { STARTING, RUNNING, COMPLETED, FAILED }
}

@Singleton
class ToolExecutionEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val toolRepository: ToolRepository,
    private val logRepository: LogRepository,
    private val json: Json
) {
    companion object {
        private const val TAG = "ToolExecutionEngine"
        private val ALLOWED_COMMANDS = setOf("shell", "python", "python3", "node", "bash")
    }

    // ── Convert ToolEntity to OllamaTool format ────────────────────────────────

    suspend fun getOllamaTools(toolIds: List<String>? = null): List<OllamaTool> {
        val tools = if (toolIds == null) {
            val flow = toolRepository.getEnabledTools()
            kotlinx.coroutines.flow.first(flow)
        } else {
            toolIds.mapNotNull { toolRepository.getToolById(it) }
        }

        return tools.map { toolEntity ->
            val schemaJson = json.parseToJsonElement(toolEntity.inputSchemaJson).jsonObject
            val properties = schemaJson["properties"]?.jsonObject?.entries?.associate { (key, value) ->
                val propObj = value.jsonObject
                key to ToolProperty(
                    type = propObj["type"]?.jsonPrimitive?.content ?: "string",
                    description = propObj["description"]?.jsonPrimitive?.content ?: "",
                    enum = propObj["enum"]?.let { enumEl ->
                        (enumEl as? kotlinx.serialization.json.JsonArray)
                            ?.map { it.jsonPrimitive.content }
                    }
                )
            } ?: emptyMap()

            val required = (schemaJson["required"] as? kotlinx.serialization.json.JsonArray)
                ?.map { it.jsonPrimitive.content } ?: emptyList()

            OllamaTool(
                function = OllamaToolFunction(
                    name = toolEntity.name,
                    description = toolEntity.description,
                    parameters = ToolParameters(properties = properties, required = required)
                )
            )
        }
    }

    // ── Execute a tool call ───────────────────────────────────────────────────

    fun executeTool(
        toolName: String,
        arguments: Map<String, Any>
    ): Flow<ToolExecutionProgress> = flow {
        val start = System.currentTimeMillis()

        emit(ToolExecutionProgress(toolName, ToolExecutionProgress.Status.STARTING, "Looking up tool..."))

        val tool = toolRepository.getToolByName(toolName)
        if (tool == null) {
            emit(ToolExecutionProgress(toolName, ToolExecutionProgress.Status.FAILED, "Tool not found: $toolName"))
            return@flow
        }

        if (!tool.isEnabled) {
            emit(ToolExecutionProgress(toolName, ToolExecutionProgress.Status.FAILED, "Tool is disabled: $toolName"))
            return@flow
        }

        emit(ToolExecutionProgress(toolName, ToolExecutionProgress.Status.RUNNING, "Executing..."))

        val result = runCatching {
            when (tool.commandType) {
                "shell", "bash" -> executeShellCommand(tool, arguments)
                "python", "python3" -> executePythonScript(tool, arguments)
                "node" -> executeNodeScript(tool, arguments)
                "builtin" -> executeBuiltin(tool, arguments)
                else -> throw IllegalArgumentException("Unknown command type: ${tool.commandType}")
            }
        }

        val duration = System.currentTimeMillis() - start

        result.onSuccess { output ->
            toolRepository.recordToolUse(tool.id)
            logRepository.i(TAG, "Tool '$toolName' completed in ${duration}ms")
            emit(ToolExecutionProgress(toolName, ToolExecutionProgress.Status.COMPLETED, output))
        }.onFailure { error ->
            logRepository.e(TAG, "Tool '$toolName' failed: ${error.message}", error)
            emit(ToolExecutionProgress(toolName, ToolExecutionProgress.Status.FAILED, error.message ?: "Unknown error"))
        }
    }.flowOn(Dispatchers.IO)

    // ── Shell execution ───────────────────────────────────────────────────────

    private fun executeShellCommand(tool: ToolEntity, args: Map<String, Any>): String {
        // Substitute argument placeholders in the command
        var command = interpolateArgs(tool.commandContent, args)

        // Write to temp script file and execute
        val scriptFile = File(context.cacheDir, "tool_${tool.id}_${System.currentTimeMillis()}.sh")
        scriptFile.writeText("#!/bin/sh\n$command\n")
        scriptFile.setExecutable(true)

        return runProcess(
            listOf("/bin/sh", scriptFile.absolutePath),
            tool.timeoutSeconds.toLong()
        ).also { scriptFile.delete() }
    }

    private fun executePythonScript(tool: ToolEntity, args: Map<String, Any>): String {
        val scriptFile = File(context.cacheDir, "tool_${tool.id}_${System.currentTimeMillis()}.py")
        val argsJson = json.encodeToString(
            kotlinx.serialization.serializer<Map<String, String>>(),
            args.mapValues { it.value.toString() }
        )
        // Inject args as JSON-parseable string at top of script
        scriptFile.writeText("import json\n_ARGS = json.loads(r'''$argsJson''')\n\n${tool.commandContent}\n")

        val python = findPython()
        return runProcess(
            listOf(python, scriptFile.absolutePath),
            tool.timeoutSeconds.toLong()
        ).also { scriptFile.delete() }
    }

    private fun executeNodeScript(tool: ToolEntity, args: Map<String, Any>): String {
        val scriptFile = File(context.cacheDir, "tool_${tool.id}_${System.currentTimeMillis()}.js")
        val argsJson = json.encodeToString(
            kotlinx.serialization.serializer<Map<String, String>>(),
            args.mapValues { it.value.toString() }
        )
        scriptFile.writeText("const _ARGS = $argsJson;\n\n${tool.commandContent}\n")

        return runProcess(
            listOf("node", scriptFile.absolutePath),
            tool.timeoutSeconds.toLong()
        ).also { scriptFile.delete() }
    }

    private fun executeBuiltin(tool: ToolEntity, args: Map<String, Any>): String {
        // Builtin tools are handled by the engine directly
        return when (tool.name) {
            "get_datetime" -> java.time.LocalDateTime.now().toString()
            "get_system_info" -> buildSystemInfo()
            else -> "Builtin tool '${tool.name}' executed"
        }
    }

    private fun runProcess(command: List<String>, timeoutSeconds: Long): String {
        val process = ProcessBuilder(command)
            .redirectErrorStream(true)
            .start()

        val output = process.inputStream.bufferedReader().readText()
        val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)

        if (!finished) {
            process.destroyForcibly()
            throw RuntimeException("Tool execution timed out after ${timeoutSeconds}s")
        }

        val exitCode = process.exitValue()
        if (exitCode != 0) {
            throw RuntimeException("Tool exited with code $exitCode: $output")
        }

        return output.trim()
    }

    private fun interpolateArgs(template: String, args: Map<String, Any>): String {
        var result = template
        args.forEach { (key, value) ->
            result = result.replace("{{$key}}", value.toString())
                .replace("\${$key}", value.toString())
        }
        return result
    }

    private fun findPython(): String =
        listOf("python3", "python", "/data/data/com.termux/files/usr/bin/python3")
            .firstOrNull { runCatching { Runtime.getRuntime().exec(arrayOf(it, "--version")).waitFor() == 0 }.getOrDefault(false) }
            ?: "python3"

    private fun buildSystemInfo(): String {
        val runtime = Runtime.getRuntime()
        return """
            Android API: ${android.os.Build.VERSION.SDK_INT}
            Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}
            Cores: ${runtime.availableProcessors()}
            Max Heap: ${runtime.maxMemory() / 1024 / 1024}MB
            Free Heap: ${runtime.freeMemory() / 1024 / 1024}MB
        """.trimIndent()
    }
}
