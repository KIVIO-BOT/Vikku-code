package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String, // "web", "android", "python", "java", "cpp", "sql", "node", "multi"
    val description: String,
    val rootPath: String,
    val githubRepoFullName: String? = null,
    val githubBranch: String? = null,
    val lastCommitSha: String? = null,
    val isFavorite: Boolean = false,
    val lastOpenedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "file_records")
data class FileRecordEntity(
    @PrimaryKey val absolutePath: String,
    val projectId: String,
    val relativePath: String,
    val fileName: String,
    val isFavorite: Boolean = false,
    val lastOpenedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "recycle_bin")
data class RecycleBinEntity(
    @PrimaryKey val id: String,
    val originalName: String,
    val originalProjectId: String,
    val originalRelativePath: String,
    val trashPath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val deletedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ai_sessions")
data class AiSessionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val projectId: String?,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ai_messages")
data class AiMessageEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val role: String, // "user", "assistant", "tool"
    val content: String,
    val toolSummary: String? = null,
    val proposedChangesJson: String? = null,
    val changesStatus: String? = null, // "pending", "applied", "rejected"
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "build_history")
data class BuildRecordEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val projectName: String,
    val repoFullName: String,
    val branch: String,
    val runId: Long,
    val status: String, // "queued", "in_progress", "success", "failure", "error"
    val summary: String,
    val apkDownloadPath: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
