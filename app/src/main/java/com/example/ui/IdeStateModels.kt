package com.example.ui

import com.example.ai.ProposedFileChange
import com.example.data.local.ProjectSearchHit
import com.example.data.local.WorkspaceFileNode
import com.example.data.remote.GitHubBranchDto
import com.example.data.remote.GitHubRepoDto
import com.example.data.remote.HttpTestResponse
import com.example.data.remote.LocalGitStatus
import com.example.data.remote.WorkflowRunDto
import com.example.engine.LanguageSpec
import com.example.engine.SqlExecutionResult

data class OpenEditorTab(
    val relativePath: String,
    val absolutePath: String,
    val fileName: String,
    val content: String,
    val savedContent: String,
    val language: LanguageSpec
) {
    val isDirty: Boolean get() = content != savedContent
}

data class EditorDiagnostic(
    val line: Int,
    val message: String
)

data class ConsoleLogEntry(
    val level: String, // "LOG", "WARN", "ERROR", "INFO"
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class AiUiMessage(
    val id: String,
    val role: String,
    val content: String,
    val toolLogs: List<String> = emptyList(),
    val proposedChanges: List<ProposedFileChange> = emptyList(),
    val changesStatus: String? = null // "pending", "applied", "rejected"
)

data class GitUiState(
    val isSignedIn: Boolean = false,
    val username: String? = null,
    val isBusy: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val repos: List<GitHubRepoDto> = emptyList(),
    val branches: List<GitHubBranchDto> = emptyList(),
    val localStatus: LocalGitStatus? = null,
    val workflowRuns: List<WorkflowRunDto> = emptyList(),
    val selectedRunLogs: String = ""
)

data class RunOutputState(
    val isRunning: Boolean = false,
    val modeLabel: String = "",
    val consoleLogs: List<ConsoleLogEntry> = emptyList(),
    val sqlResult: SqlExecutionResult? = null,
    val previewHtml: String = "",
    val previewVersion: Int = 0,
    val runSequence: Int = 0,
    val lastExecutionKind: com.example.engine.ExecutionKind? = null,
    val runtimeNotice: String? = null
)

data class SearchUiState(
    val query: String = "",
    val hits: List<ProjectSearchHit> = emptyList(),
    val isSearching: Boolean = false
)

data class DevToolsState(
    val httpResponse: HttpTestResponse? = null,
    val isHttpLoading: Boolean = false
)

data class IdeWorkspaceSummary(
    val rootTree: WorkspaceFileNode? = null,
    val flatFiles: List<String> = emptyList()
)
