package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface IdeDao {

    // Projects
    @Query("SELECT * FROM projects ORDER BY lastOpenedAt DESC")
    fun observeProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProject(id: String)

    // File Favorites & Recents
    @Query("SELECT * FROM file_records WHERE isFavorite = 1 ORDER BY lastOpenedAt DESC")
    fun observeFavoriteFiles(): Flow<List<FileRecordEntity>>

    @Query("SELECT * FROM file_records ORDER BY lastOpenedAt DESC LIMIT 30")
    fun observeRecentFiles(): Flow<List<FileRecordEntity>>

    @Query("SELECT * FROM file_records WHERE absolutePath = :path LIMIT 1")
    suspend fun getFileRecord(path: String): FileRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFileRecord(record: FileRecordEntity)

    @Query("DELETE FROM file_records WHERE absolutePath = :path")
    suspend fun deleteFileRecord(path: String)

    @Query("DELETE FROM file_records WHERE projectId = :projectId")
    suspend fun deleteFileRecordsForProject(projectId: String)

    // Recycle Bin
    @Query("SELECT * FROM recycle_bin ORDER BY deletedAt DESC")
    fun observeRecycleBin(): Flow<List<RecycleBinEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecycleBinItem(item: RecycleBinEntity)

    @Query("DELETE FROM recycle_bin WHERE id = :id")
    suspend fun deleteRecycleBinItem(id: String)

    @Query("DELETE FROM recycle_bin")
    suspend fun clearRecycleBin()

    // AI Sessions & Messages
    @Query("SELECT * FROM ai_sessions ORDER BY updatedAt DESC")
    fun observeAiSessions(): Flow<List<AiSessionEntity>>

    @Query("SELECT * FROM ai_sessions ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getLatestAiSession(): AiSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAiSession(session: AiSessionEntity)

    @Query("DELETE FROM ai_sessions WHERE id = :sessionId")
    suspend fun deleteAiSession(sessionId: String)

    @Query("SELECT * FROM ai_messages WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    fun observeAiMessages(sessionId: String): Flow<List<AiMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAiMessage(message: AiMessageEntity)

    @Query("DELETE FROM ai_messages WHERE sessionId = :sessionId")
    suspend fun clearAiMessages(sessionId: String)

    // Build History
    @Query("SELECT * FROM build_history ORDER BY createdAt DESC")
    fun observeBuildHistory(): Flow<List<BuildRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBuildRecord(record: BuildRecordEntity)
}
