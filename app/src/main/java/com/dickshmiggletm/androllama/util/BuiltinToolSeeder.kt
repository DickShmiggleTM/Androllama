package com.dickshmiggletm.androllama.util

import com.dickshmiggletm.androllama.data.db.entities.ToolEntity
import com.dickshmiggletm.androllama.data.repository.ToolRepository
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Seeds built-in tools on first launch. These are always available to the LLM.
 */
@Singleton
class BuiltinToolSeeder @Inject constructor(
    private val toolRepository: ToolRepository
) {
    suspend fun seedIfNeeded() {
        // Check if already seeded
        val existing = toolRepository.getToolByName("get_datetime")
        if (existing != null) return

        val builtins = listOf(
            // ── Time & Date ─────────────────────────────────────────────────
            ToolEntity(
                id = UUID.randomUUID().toString(),
                name = "get_datetime",
                description = "Get the current date and time",
                commandType = "builtin",
                commandContent = "builtin:get_datetime",
                inputSchemaJson = """{"type":"object","properties":{},"required":[]}""",
                isBuiltin = true,
                tags = "time,date,system"
            ),

            // ── System Info ─────────────────────────────────────────────────
            ToolEntity(
                id = UUID.randomUUID().toString(),
                name = "get_system_info",
                description = "Get device system information (CPU, memory, Android version)",
                commandType = "builtin",
                commandContent = "builtin:get_system_info",
                inputSchemaJson = """{"type":"object","properties":{},"required":[]}""",
                isBuiltin = true,
                tags = "system,device,info"
            ),

            // ── Calculator ──────────────────────────────────────────────────
            ToolEntity(
                id = UUID.randomUUID().toString(),
                name = "calculate",
                description = "Evaluate a mathematical expression and return the result",
                commandType = "shell",
                commandContent = """echo "{{expression}}" | bc -l""",
                inputSchemaJson = """{
                    "type": "object",
                    "properties": {
                        "expression": {
                            "type": "string",
                            "description": "Mathematical expression to evaluate, e.g. '2 + 2 * 10'"
                        }
                    },
                    "required": ["expression"]
                }""".trimIndent(),
                isBuiltin = true,
                tags = "math,calculate,arithmetic"
            ),

            // ── Read File ───────────────────────────────────────────────────
            ToolEntity(
                id = UUID.randomUUID().toString(),
                name = "read_file",
                description = "Read the contents of a file from the filesystem",
                commandType = "shell",
                commandContent = """cat "{{path}}" | head -c 4000""",
                inputSchemaJson = """{
                    "type": "object",
                    "properties": {
                        "path": {
                            "type": "string",
                            "description": "Absolute path to the file to read"
                        }
                    },
                    "required": ["path"]
                }""".trimIndent(),
                isBuiltin = true,
                requiresNetwork = false,
                tags = "file,read,filesystem"
            ),

            // ── List Directory ──────────────────────────────────────────────
            ToolEntity(
                id = UUID.randomUUID().toString(),
                name = "list_directory",
                description = "List files in a directory",
                commandType = "shell",
                commandContent = """ls -la "{{path}}" 2>&1 | head -50""",
                inputSchemaJson = """{
                    "type": "object",
                    "properties": {
                        "path": {
                            "type": "string",
                            "description": "Directory path to list"
                        }
                    },
                    "required": ["path"]
                }""".trimIndent(),
                isBuiltin = true,
                tags = "file,directory,list"
            ),

            // ── Termux command ──────────────────────────────────────────────
            ToolEntity(
                id = UUID.randomUUID().toString(),
                name = "run_shell_command",
                description = "Run a shell command in Termux and return the output. Use with caution.",
                commandType = "shell",
                commandContent = """{{command}} 2>&1 | head -c 2000""",
                inputSchemaJson = """{
                    "type": "object",
                    "properties": {
                        "command": {
                            "type": "string",
                            "description": "The shell command to execute"
                        }
                    },
                    "required": ["command"]
                }""".trimIndent(),
                isBuiltin = true,
                tags = "shell,command,termux",
                isEnabled = false  // disabled by default for safety
            ),

            // ── Python eval ─────────────────────────────────────────────────
            ToolEntity(
                id = UUID.randomUUID().toString(),
                name = "python_eval",
                description = "Execute a Python snippet and return stdout",
                commandType = "python",
                commandContent = """
# Tool receives _ARGS dict automatically
code = _ARGS.get('code', '')
import io, sys
buf = io.StringIO()
sys.stdout = buf
try:
    exec(compile(code, '<input>', 'exec'))
finally:
    sys.stdout = sys.__stdout__
print(buf.getvalue())
""".trimIndent(),
                inputSchemaJson = """{
                    "type": "object",
                    "properties": {
                        "code": {
                            "type": "string",
                            "description": "Python code to execute"
                        }
                    },
                    "required": ["code"]
                }""".trimIndent(),
                isBuiltin = true,
                tags = "python,code,eval",
                timeoutSeconds = 15
            )
        )

        toolRepository.seedBuiltinTools(builtins)
    }
}
