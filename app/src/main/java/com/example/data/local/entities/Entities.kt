package com.example.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vps_connections")
data class ConnectionConfigEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val serverIp: String = "100.115.92.4",
    val port: Int = 8080,
    val token: String = "",
    val autoReconnect: Boolean = true,
    val useDemoMode: Boolean = true,
    val isLastUsed: Boolean = true
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val sender: String, // "user", "agent", "system"
    val content: String,
    val messageType: String = "text", // "text", "log", "diff_notice"
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "code_diffs")
data class CodeDiffEntity(
    @PrimaryKey val diffId: String,
    val filePath: String,
    val oldContent: String,
    val newContent: String,
    val additions: Int,
    val deletions: Int,
    val status: String = "pending", // "pending", "approved", "rejected"
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "project_files")
data class ProjectFileEntity(
    @PrimaryKey val path: String,
    val fileName: String,
    val language: String,
    val content: String,
    val isModifiedByAgent: Boolean = false,
    val lastUpdated: Long = System.currentTimeMillis()
)

@Entity(tableName = "ai_provider_keys")
data class AiProviderKeyEntity(
    @PrimaryKey val providerId: String, // "google_gemini", "anthropic_claude", "moonshot_kimi", "openai", "custom"
    val displayName: String,
    val apiKey: String = "",
    val selectedModel: String = "",
    val customAvailableModels: String = "", // Comma-separated list of models
    val accountEmail: String? = null,
    val isConnected: Boolean = false,
    val isActive: Boolean = false,
    val lastUpdated: Long = System.currentTimeMillis()
)
