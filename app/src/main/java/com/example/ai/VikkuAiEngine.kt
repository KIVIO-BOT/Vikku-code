package com.example.ai

import android.util.Log
import com.example.core.AiLanguage
import com.example.data.local.ProjectEntity
import com.example.data.local.WorkspaceManager
import com.example.engine.LocalRuntimeEngine
import com.example.engine.TerminalSession
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private const val TAG = "VikkuAiEngine"

enum class ChangeOperation { CREATE, EDIT, DELETE }

data class ProposedFileChange(
    val operation: ChangeOperation,
    val relativePath: String,
    val description: String,
    val oldContent: String = "",
    val newContent: String = ""
)

sealed interface AiAgentEvent {
    data class ToolActivity(val label: String) : AiAgentEvent
    data class TextChunk(val fullText: String) : AiAgentEvent
    data class Completed(
        val finalText: String,
        val toolLogs: List<String>,
        val proposedChanges: List<ProposedFileChange>
    ) : AiAgentEvent
    data class Error(val message: String) : AiAgentEvent
}

class VikkuAiEngine(
    private val workspace: WorkspaceManager
) {
    private val agentPlanSchema = Schema.obj(
        properties = mapOf(
            "action" to Schema.enumeration(
                values = listOf("call_tools", "respond"),
                description = "Choose call_tools to inspect/run project files first, or respond when ready to answer and/or propose file changes."
            ),
            "toolCalls" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "tool" to Schema.enumeration(
                            values = listOf(
                                "list_files",
                                "read_file",
                                "search_project",
                                "run_project",
                                "get_terminal_output"
                            ),
                            description = "Read-only inspection or execution tool name"
                        ),
                        "argument" to Schema.string(
                            description = "File path for read_file, query for search_project, or empty string otherwise"
                        )
                    ),
                    optionalProperties = listOf("argument")
                ),
                description = "Inspection tools to run before finalizing response"
            ),
            "proposedChanges" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "operation" to Schema.enumeration(
                            values = listOf("CREATE", "EDIT", "DELETE"),
                            description = "File operation type"
                        ),
                        "relativePath" to Schema.string(description = "Relative file path inside project"),
                        "description" to Schema.string(description = "Short explanation of this file change"),
                        "newContent" to Schema.string(description = "Complete file content for CREATE or EDIT, empty for DELETE")
                    ),
                    optionalProperties = listOf("newContent")
                ),
                description = "Files to create, edit, or delete (awaiting user approval)"
            ),
            "reply" to Schema.string(description = "Helpful explanation or answer for the user")
        ),
        optionalProperties = listOf("toolCalls", "proposedChanges", "reply")
    )

    private fun plannerModel(modelName: String) = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = agentPlanSchema
            temperature = 0.2f
        },
        systemInstruction = content {
            text(
                """You are VIKKU AI, an expert Android, Web, and multi-language software engineering agent embedded inside the VIKKU CODE IDE.
You have controlled access to the user's open project through tools:
- list_files(): lists all files in the open project
- read_file(path): reads a project file
- search_project(query): searches text across project files
- run_project(): runs the HTML/JS/SQL project and returns output
- get_terminal_output(): reads the latest terminal session lines
And you can propose file changes (CREATE, EDIT, DELETE) in `proposedChanges` — these will be reviewed and approved by the user before being written to disk.
Rules:
1. When the user asks to inspect, debug, refactor, or build features for the open project, call `list_files` / `read_file` first if you haven't read the relevant files yet.
2. When proposing CREATE or EDIT, always supply complete, production-ready source code in `newContent` (no placeholders or ellipses).
3. Respect the requested response language (English or Hindi).
4. Never fabricate terminal or runtime output — use `run_project` or `get_terminal_output`."""
            )
        }
    )

    private fun streamingChatModel(modelName: String) = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content {
            text(
                "You are VIKKU AI inside VIKKU CODE IDE. Provide clear, concise, accurate coding guidance. Support English and Hindi fluently as requested."
            )
        }
    )

    fun runAgentTurn(
        prompt: String,
        project: ProjectEntity?,
        activeFilePath: String?,
        activeFileContent: String?,
        terminalSession: TerminalSession?,
        chatHistoryText: String,
        modelName: String,
        language: AiLanguage,
        fastStreamOnly: Boolean = false
    ): Flow<AiAgentEvent> = flow {
        val langInstruction = if (language == AiLanguage.HINDI) {
            "Respond in natural, clear Hindi (Devanagari script) with technical code terms in English."
        } else {
            "Respond in clear, concise English."
        }

        try {
            if (fastStreamOnly || project == null) {
                val model = streamingChatModel(modelName)
                val fullPrompt = buildString {
                    appendLine(langInstruction)
                    if (chatHistoryText.isNotBlank()) {
                        appendLine("Recent conversation:\n$chatHistoryText")
                    }
                    if (!activeFilePath.isNullOrBlank()) {
                        appendLine("Currently open file ($activeFilePath):")
                        appendLine("```")
                        appendLine(activeFileContent?.take(6000).orEmpty())
                        appendLine("```")
                    }
                    appendLine("User request: $prompt")
                }
                val accumulated = StringBuilder()
                withTimeout(60_000L) {
                    model.generateContentStream(fullPrompt).collect { chunk ->
                        val t = chunk.text.orEmpty()
                        if (t.isNotEmpty()) {
                            accumulated.append(t)
                            emit(AiAgentEvent.TextChunk(accumulated.toString()))
                        }
                    }
                }
                val finalText = accumulated.toString().ifBlank { "No response generated." }
                emit(AiAgentEvent.Completed(finalText, emptyList(), emptyList()))
                return@flow
            }

            // Agentic Tool Loop (up to 4 tool rounds) with streaming fallback on schema/JSON mismatch
            val toolLogs = mutableListOf<String>()
            val contextScratchpad = StringBuilder()
            contextScratchpad.appendLine("Active Project: ${project.name} (type: ${project.type})")
            if (!activeFilePath.isNullOrBlank()) {
                contextScratchpad.appendLine("Active Open Editor File: $activeFilePath")
                contextScratchpad.appendLine("```\n${activeFileContent?.take(5000).orEmpty()}\n```")
            }
            if (chatHistoryText.isNotBlank()) {
                contextScratchpad.appendLine("Recent conversation:\n$chatHistoryText")
            }

            val planner = plannerModel(modelName)
            var finalReply = ""
            var finalProposals = emptyList<ProposedFileChange>()

            try {
                for (step in 1..4) {
                    val turnPrompt = buildString {
                        appendLine(langInstruction)
                        appendLine(contextScratchpad.toString())
                        appendLine("User request: $prompt")
                        if (step == 4) {
                            appendLine("This is the final step. Set action='respond' and provide your final reply and any proposedChanges.")
                        }
                    }

                    val response = withTimeout(60_000L) {
                        planner.generateContent(turnPrompt)
                    }
                    val rawJson = response.text ?: throw IllegalStateException("AI returned an empty response.")
                    val json = JSONObject(rawJson)
                    val action = json.optString("action", "respond")

                    val calls = json.optJSONArray("toolCalls") ?: JSONArray()
                    if (action == "call_tools" && calls.length() > 0 && step < 4) {
                        for (i in 0 until calls.length()) {
                            val callObj = calls.getJSONObject(i)
                            val toolName = callObj.optString("tool")
                            val arg = callObj.optString("argument", "")
                            val label = "$toolName(${arg.take(36)})"
                            emit(AiAgentEvent.ToolActivity(label))
                            toolLogs.add(label)

                            val toolOutput = executeReadOnlyTool(
                                tool = toolName,
                                argument = arg,
                                project = project,
                                terminalSession = terminalSession
                            )
                            contextScratchpad.appendLine("\n[Tool Result: $label]")
                            contextScratchpad.appendLine(toolOutput.take(6000))
                        }
                    } else {
                        finalReply = json.optString("reply", "")
                        val propArr = json.optJSONArray("proposedChanges") ?: JSONArray()
                        val proposals = mutableListOf<ProposedFileChange>()
                        for (i in 0 until propArr.length()) {
                            val p = propArr.getJSONObject(i)
                            val opStr = p.optString("operation", "EDIT").uppercase()
                            val op = runCatching { ChangeOperation.valueOf(opStr) }.getOrDefault(ChangeOperation.EDIT)
                            val relPath = p.optString("relativePath").trim().trimStart('/')
                            if (relPath.isNotEmpty()) {
                                val existing = runCatching { workspace.readFile(project, relPath) }.getOrDefault("")
                                proposals.add(
                                    ProposedFileChange(
                                        operation = op,
                                        relativePath = relPath,
                                        description = p.optString("description", "${op.name} $relPath"),
                                        oldContent = existing,
                                        newContent = p.optString("newContent", "")
                                    )
                                )
                            }
                        }
                        finalProposals = proposals
                        break
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage.orEmpty()
                val isCriticalAuthOrQuota = msg.contains("403") ||
                    msg.contains("App Check", true) ||
                    msg.contains("429") ||
                    msg.contains("quota", true) ||
                    msg.contains("RESOURCE_EXHAUSTED", true) ||
                    e is TimeoutCancellationException
                if (isCriticalAuthOrQuota) throw e
                Log.w(TAG, "Structured planner failed; falling back to context streaming", e)
                finalReply = ""
            }

            if (finalReply.isBlank() && finalProposals.isNotEmpty()) {
                finalReply = "Prepared ${finalProposals.size} proposed file change(s). Review the diff below and tap Apply to save them to your project."
            } else if (finalReply.isBlank()) {
                val streamer = streamingChatModel(modelName)
                val acc = StringBuilder()
                withTimeout(60_000L) {
                    streamer.generateContentStream("$langInstruction\n${contextScratchpad}\nUser request: $prompt").collect { chunk ->
                        val t = chunk.text.orEmpty()
                        if (t.isNotEmpty()) {
                            acc.append(t)
                            emit(AiAgentEvent.TextChunk(acc.toString()))
                        }
                    }
                }
                finalReply = acc.toString().ifBlank { "Completed analysis." }
            } else {
                emit(AiAgentEvent.TextChunk(finalReply))
            }

            emit(AiAgentEvent.Completed(finalReply, toolLogs, finalProposals))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Vikku AI request timed out", e)
            emit(AiAgentEvent.Error("Request timed out after 60 seconds. Check your network and try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Vikku AI failed", e)
            val rawMsg = e.localizedMessage ?: "AI request failed."
            val friendly = when {
                rawMsg.contains("429") || rawMsg.contains("quota", true) || rawMsg.contains("RESOURCE_EXHAUSTED", true) ->
                    "Free-tier rate limit or quota reached for $modelName. Wait a moment or switch to gemini-3.5-flash-lite in Settings. ($rawMsg)"
                rawMsg.contains("403") || rawMsg.contains("App Check", true) ->
                    "Firebase App Check attestation error (HTTP 403): $rawMsg"
                else -> rawMsg
            }
            emit(AiAgentEvent.Error(friendly))
        }
    }

    private suspend fun executeReadOnlyTool(
        tool: String,
        argument: String,
        project: ProjectEntity,
        terminalSession: TerminalSession?
    ): String {
        return when (tool) {
            "list_files" -> {
                val files = workspace.listFlatFiles(project)
                if (files.isEmpty()) "(Project has no files yet)" else files.joinToString("\n")
            }
            "read_file" -> {
                runCatching { workspace.readFile(project, argument) }
                    .getOrElse { "Error reading '$argument': ${it.message}" }
            }
            "search_project" -> {
                val hits = workspace.searchInProject(project, argument)
                if (hits.isEmpty()) "No matches found for '$argument'"
                else hits.take(30).joinToString("\n") { "${it.relativePath}:${it.lineNumber}: ${it.linePreview}" }
            }
            "run_project" -> {
                val dir = File(project.rootPath)
                val files = workspace.listFlatFiles(project)
                val sqlFile = files.firstOrNull { it.endsWith(".sql", true) }
                when {
                    sqlFile != null -> {
                        val res = LocalRuntimeEngine.executeSqlScript(workspace.readFile(project, sqlFile))
                        if (res.error != null) "SQL Error: ${res.error}"
                        else "${res.message}\n${res.columns.joinToString(" | ")}\n${res.rows.take(15).joinToString("\n") { it.joinToString(" | ") }}"
                    }
                    files.any { it.endsWith(".html", true) } -> {
                        "Web project ready (HTML/CSS/JS). Files: ${files.joinToString(", ")}. User can inspect live DOM/console in Live Preview."
                    }
                    else -> "Project files: ${files.joinToString(", ")}"
                }
            }
            "get_terminal_output" -> {
                terminalSession?.lines?.takeLast(25)?.joinToString("\n") { it.text }
                    ?: "No terminal output recorded yet."
            }
            else -> "Unknown tool: $tool"
        }
    }
}
