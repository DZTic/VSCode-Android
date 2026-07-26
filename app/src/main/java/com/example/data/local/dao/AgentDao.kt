package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entities.AiProviderKeyEntity
import com.example.data.local.entities.ChatMessageEntity
import com.example.data.local.entities.CodeDiffEntity
import com.example.data.local.entities.ConnectionConfigEntity
import com.example.data.local.entities.ProjectFileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AgentDao {

    // Connection Config
    @Query("SELECT * FROM vps_connections ORDER BY id DESC LIMIT 1")
    fun getActiveConnectionConfig(): Flow<ConnectionConfigEntity?>

    @Query("SELECT * FROM vps_connections ORDER BY id DESC LIMIT 1")
    suspend fun getActiveConnectionConfigSync(): ConnectionConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveConnectionConfig(config: ConnectionConfigEntity)

    // AI Provider Keys & Accounts
    @Query("SELECT * FROM ai_provider_keys ORDER BY providerId ASC")
    fun getAllAiKeys(): Flow<List<AiProviderKeyEntity>>

    @Query("SELECT * FROM ai_provider_keys WHERE isActive = 1 LIMIT 1")
    fun getActiveAiKey(): Flow<AiProviderKeyEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateAiKey(keyEntity: AiProviderKeyEntity)

    @Query("UPDATE ai_provider_keys SET isActive = CASE WHEN providerId = :activeProviderId THEN 1 ELSE 0 END")
    suspend fun setActiveAiProvider(activeProviderId: String)

    // Chat & Logs
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    fun getAllChatMessages(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessage(message: ChatMessageEntity)

    @Query("DELETE FROM chat_messages")
    suspend fun clearChatHistory()

    // Diffs
    @Query("SELECT * FROM code_diffs ORDER BY timestamp DESC")
    fun getAllDiffs(): Flow<List<CodeDiffEntity>>

    @Query("SELECT * FROM code_diffs WHERE status = 'pending' ORDER BY timestamp DESC")
    fun getPendingDiffs(): Flow<List<CodeDiffEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateDiff(diff: CodeDiffEntity)

    @Query("UPDATE code_diffs SET status = :status WHERE diffId = :diffId")
    suspend fun updateDiffStatus(diffId: String, status: String)

    @Query("UPDATE code_diffs SET status = :status WHERE status = 'pending'")
    suspend fun updateAllPendingDiffsStatus(status: String)

    // Project Files
    @Query("SELECT * FROM project_files ORDER BY path ASC")
    fun getAllProjectFiles(): Flow<List<ProjectFileEntity>>

    @Query("SELECT * FROM project_files WHERE path = :path LIMIT 1")
    suspend fun getProjectFileByPath(path: String): ProjectFileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateFile(file: ProjectFileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllFiles(files: List<ProjectFileEntity>)
}
