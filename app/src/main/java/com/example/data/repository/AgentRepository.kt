package com.example.data.repository

import com.example.data.local.AgentMode
import com.example.data.local.AgentModePrefs
import com.example.data.local.dao.AgentDao
import com.example.data.local.entities.AiProviderKeyEntity
import com.example.data.local.entities.ChatMessageEntity
import com.example.data.local.entities.CodeDiffEntity
import com.example.data.local.entities.ConnectionConfigEntity
import com.example.data.local.entities.ProjectFileEntity
import com.example.data.remote.ConnectionState
import com.example.data.remote.LocalFolderAgentEngine
import com.example.data.remote.WebSocketManager
import com.example.data.remote.models.WsAgentMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AgentRepository(
    private val agentDao: AgentDao,
    private val webSocketManager: WebSocketManager,
    private val localFolderAgentEngine: LocalFolderAgentEngine,
    private val agentModePrefs: AgentModePrefs
) {
    private val scope = CoroutineScope(Dispatchers.IO + Job())

    val agentMode: StateFlow<AgentMode> = agentModePrefs.agentMode
        .stateIn(scope, SharingStarted.Eagerly, AgentMode.VPS)

    val localFolderDisplayName: StateFlow<String?> = agentModePrefs.localFolderDisplayName
        .stateIn(scope, SharingStarted.Eagerly, null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val connectionState: StateFlow<ConnectionState> = agentModePrefs.agentMode.flatMapLatest { mode ->
        when (mode) {
            AgentMode.VPS -> webSocketManager.connectionState
            AgentMode.LOCAL_FOLDER -> localFolderAgentEngine.connectionState
        }
    }.stateIn(scope, SharingStarted.Eagerly, ConnectionState.Disconnected)

    val allChatMessages: Flow<List<ChatMessageEntity>> = agentDao.getAllChatMessages()
    val allDiffs: Flow<List<CodeDiffEntity>> = agentDao.getAllDiffs()
    val pendingDiffs: Flow<List<CodeDiffEntity>> = agentDao.getPendingDiffs()
    val allProjectFiles: Flow<List<ProjectFileEntity>> = agentDao.getAllProjectFiles()
    val connectionConfig: Flow<ConnectionConfigEntity?> = agentDao.getActiveConnectionConfig()

    val allAiKeys: Flow<List<AiProviderKeyEntity>> = agentDao.getAllAiKeys()
    val activeAiKey: Flow<AiProviderKeyEntity?> = agentDao.getActiveAiKey()

    init {
        listenToIncomingMessages(webSocketManager.incomingMessages)
        listenToIncomingMessages(localFolderAgentEngine.incomingMessages)
        restoreLocalFolderStateIfNeeded()
        seedDefaultProjectFilesIfEmpty()
        seedDefaultAiKeysIfEmpty()
    }

    /** Re-attaches the local engine to its persisted folder on process start, so the "Connecté"
     * state and file access survive an app restart without asking the user to re-pick a folder. */
    private fun restoreLocalFolderStateIfNeeded() {
        scope.launch {
            agentModePrefs.agentMode.combine(agentModePrefs.localFolderUri) { mode, uri -> mode to uri }
                .collect { (mode, uri) ->
                    if (mode == AgentMode.LOCAL_FOLDER && !uri.isNullOrBlank()) {
                        localFolderAgentEngine.setRootFolder(uri)
                    }
                }
        }
    }

    private fun listenToIncomingMessages(messages: Flow<WsAgentMessage>) {
        scope.launch {
            messages.collect { msg ->
                when (msg.type) {
                    "log" -> {
                        if (!msg.message.isNullOrBlank()) {
                            agentDao.insertChatMessage(
                                ChatMessageEntity(
                                    sender = "vps_terminal",
                                    content = msg.message,
                                    messageType = "log"
                                )
                            )
                        }
                    }
                    "diff" -> {
                        if (msg.diffId != null && msg.filePath != null && msg.newContent != null) {
                            agentDao.insertOrUpdateDiff(
                                CodeDiffEntity(
                                    diffId = msg.diffId,
                                    filePath = msg.filePath,
                                    oldContent = msg.oldContent ?: "",
                                    newContent = msg.newContent,
                                    additions = msg.additions,
                                    deletions = msg.deletions,
                                    status = "pending"
                                )
                            )

                            // Notice message in chat
                            agentDao.insertChatMessage(
                                ChatMessageEntity(
                                    sender = "agent",
                                    content = "Nouveau diff proposé pour: ${msg.filePath} (+${msg.additions}/-${msg.deletions})",
                                    messageType = "diff_notice"
                                )
                            )
                        }
                    }
                    "status" -> {
                        if (!msg.message.isNullOrBlank()) {
                            agentDao.insertChatMessage(
                                ChatMessageEntity(
                                    sender = "agent",
                                    content = msg.message,
                                    messageType = "status"
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    suspend fun setAgentMode(mode: AgentMode) {
        agentModePrefs.setAgentMode(mode)
    }

    /** Called right after the user picks a folder via the SAF picker; the caller must already
     * have taken the persistable URI permission before invoking this. */
    suspend fun setLocalFolder(treeUriString: String, displayName: String) {
        agentModePrefs.setLocalFolder(treeUriString, displayName)
        localFolderAgentEngine.setRootFolder(treeUriString)
        agentModePrefs.setAgentMode(AgentMode.LOCAL_FOLDER)
    }

    suspend fun connectToAgent(serverIp: String, port: Int, token: String, autoReconnect: Boolean, demoMode: Boolean) {
        val config = ConnectionConfigEntity(
            serverIp = serverIp,
            port = port,
            token = token,
            autoReconnect = autoReconnect,
            useDemoMode = demoMode,
            isLastUsed = true
        )
        agentDao.saveConnectionConfig(config)
        webSocketManager.connect(serverIp, port, token, autoReconnect, demoMode)
    }

    suspend fun disconnect() {
        webSocketManager.disconnect()
    }

    suspend fun sendUserPrompt(promptText: String) {
        if (promptText.isBlank()) return

        // Insert user prompt to DB
        agentDao.insertChatMessage(
            ChatMessageEntity(
                sender = "user",
                content = promptText,
                messageType = "text"
            )
        )

        when (agentMode.value) {
            AgentMode.VPS -> webSocketManager.sendPrompt(promptText)
            AgentMode.LOCAL_FOLDER -> {
                val key = activeAiKey.firstOrNull()
                if (key == null || key.apiKey.isBlank()) {
                    agentDao.insertChatMessage(
                        ChatMessageEntity(
                            sender = "agent",
                            content = "Ajoute une clé API dans l'onglet \"Comptes IA & Clés API\" avant d'utiliser le mode dossier local.",
                            messageType = "status"
                        )
                    )
                    return
                }
                val model = key.selectedModel.ifBlank { "gemini-2.5-flash" }
                localFolderAgentEngine.sendPrompt(promptText, key.apiKey, model)
            }
        }
    }

    suspend fun approveDiff(diffId: String) {
        agentDao.updateDiffStatus(diffId, "approved")

        // Update file content in local project cache if matching
        val diffList = allDiffs.firstOrNull()
        val diff = diffList?.find { it.diffId == diffId }

        when (agentMode.value) {
            AgentMode.VPS -> webSocketManager.sendDiffAction(diffId, "approve")
            AgentMode.LOCAL_FOLDER -> {
                if (diff != null) {
                    localFolderAgentEngine.writeFileToTree(diff.filePath, diff.newContent)
                        .onSuccess {
                            agentDao.insertChatMessage(
                                ChatMessageEntity(
                                    sender = "agent",
                                    content = "Fichier '${diff.filePath}' mis à jour sur l'appareil.",
                                    messageType = "status"
                                )
                            )
                        }
                        .onFailure { e ->
                            agentDao.insertChatMessage(
                                ChatMessageEntity(
                                    sender = "agent",
                                    content = "Échec de l'écriture de '${diff.filePath}': ${e.localizedMessage ?: e.toString()}",
                                    messageType = "status"
                                )
                            )
                        }
                }
                localFolderAgentEngine.sendDiffAction(diffId, "approve")
            }
        }

        if (diff != null) {
            val fileName = diff.filePath.substringAfterLast("/")
            val extension = fileName.substringAfterLast(".", "kt")
            agentDao.insertOrUpdateFile(
                ProjectFileEntity(
                    path = diff.filePath,
                    fileName = fileName,
                    language = extension,
                    content = diff.newContent,
                    isModifiedByAgent = true
                )
            )
        }
    }

    suspend fun rejectDiff(diffId: String) {
        agentDao.updateDiffStatus(diffId, "rejected")
        when (agentMode.value) {
            AgentMode.VPS -> webSocketManager.sendDiffAction(diffId, "reject")
            AgentMode.LOCAL_FOLDER -> localFolderAgentEngine.sendDiffAction(diffId, "reject")
        }
    }

    suspend fun approveAllPendingDiffs() {
        val pending = pendingDiffs.firstOrNull().orEmpty()
        agentDao.updateAllPendingDiffsStatus("approved")
        if (agentMode.value == AgentMode.LOCAL_FOLDER) {
            pending.forEach { diff ->
                localFolderAgentEngine.writeFileToTree(diff.filePath, diff.newContent)
            }
        }
    }

    suspend fun rejectAllPendingDiffs() {
        agentDao.updateAllPendingDiffsStatus("rejected")
    }

    suspend fun clearChatLogs() {
        agentDao.clearChatHistory()
    }

    suspend fun saveAiProviderKey(
        providerId: String,
        displayName: String,
        apiKey: String,
        selectedModel: String,
        customAvailableModels: String = "",
        accountEmail: String? = null,
        isConnected: Boolean = true,
        isActive: Boolean = false
    ) {
        val keyEntity = AiProviderKeyEntity(
            providerId = providerId,
            displayName = displayName,
            apiKey = apiKey,
            selectedModel = selectedModel,
            customAvailableModels = customAvailableModels,
            accountEmail = accountEmail,
            isConnected = isConnected,
            isActive = isActive,
            lastUpdated = System.currentTimeMillis()
        )
        agentDao.insertOrUpdateAiKey(keyEntity)
        if (isActive) {
            agentDao.setActiveAiProvider(providerId)
        }
    }

    suspend fun fetchAndStoreModelsForProvider(providerId: String, apiKey: String): List<String> {
        val fetchedModels = kotlinx.coroutines.withContext(Dispatchers.IO) {
            fetchModelsFromApi(providerId, apiKey)
        }
        val existingEntity = agentDao.getAllAiKeys().firstOrNull()?.find { it.providerId == providerId }
        val modelsString = fetchedModels.joinToString(",")
        
        if (existingEntity != null) {
            val updated = existingEntity.copy(
                apiKey = apiKey.ifBlank { existingEntity.apiKey },
                customAvailableModels = modelsString,
                selectedModel = if (fetchedModels.contains(existingEntity.selectedModel)) existingEntity.selectedModel else fetchedModels.firstOrNull() ?: existingEntity.selectedModel,
                lastUpdated = System.currentTimeMillis()
            )
            agentDao.insertOrUpdateAiKey(updated)
        }
        return fetchedModels
    }

    private fun fetchModelsFromApi(providerId: String, apiKey: String): List<String> {
        val models = mutableListOf<String>()
        try {
            if (apiKey.isNotBlank()) {
                val urlString = when (providerId) {
                    "google_gemini" -> "https://generativelanguage.googleapis.com/v1beta/models?key=$apiKey"
                    "openai" -> "https://api.openai.com/v1/models"
                    "moonshot_kimi" -> "https://api.moonshot.cn/v1/models"
                    "anthropic_claude" -> "https://api.anthropic.com/v1/models"
                    else -> ""
                }
                if (urlString.isNotEmpty()) {
                    val url = java.net.URL(urlString)
                    val connection = url.openConnection() as java.net.HttpURLConnection
                    connection.requestMethod = "GET"
                    connection.connectTimeout = 5000
                    connection.readTimeout = 5000
                    if (providerId == "openai" || providerId == "moonshot_kimi") {
                        connection.setRequestProperty("Authorization", "Bearer $apiKey")
                    } else if (providerId == "anthropic_claude") {
                        connection.setRequestProperty("x-api-key", apiKey)
                        connection.setRequestProperty("anthropic-version", "2023-06-01")
                    }
                    
                    if (connection.responseCode == 200) {
                        val stream = connection.inputStream
                        val responseText = stream.bufferedReader().use { it.readText() }
                        val json = org.json.JSONObject(responseText)
                        if (json.has("models")) {
                            val arr = json.getJSONArray("models")
                            for (i in 0 until arr.length()) {
                                val item = arr.getJSONObject(i)
                                val name = if (item.has("name")) item.getString("name") else item.optString("id")
                                val cleanName = name.removePrefix("models/")
                                if (cleanName.isNotBlank() && !models.contains(cleanName)) {
                                    models.add(cleanName)
                                }
                            }
                        } else if (json.has("data")) {
                            val arr = json.getJSONArray("data")
                            for (i in 0 until arr.length()) {
                                val item = arr.getJSONObject(i)
                                val id = item.getString("id")
                                if (id.isNotBlank() && !models.contains(id)) {
                                    models.add(id)
                                }
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        if (models.isEmpty()) {
            when (providerId) {
                "google_gemini" -> models.addAll(listOf("gemini-3.5-flash", "gemini-3.1-pro-preview", "gemini-2.5-flash", "gemini-2.5-pro", "gemini-2.0-flash", "gemini-1.5-pro", "gemini-1.5-flash"))
                "anthropic_claude" -> models.addAll(listOf("claude-3-7-sonnet", "claude-3-5-sonnet", "claude-3-5-haiku", "claude-3-opus", "claude-3-haiku"))
                "moonshot_kimi" -> models.addAll(listOf("kimi-latest", "kimi-k1.5", "moonshot-v1-8k", "moonshot-v1-32k", "moonshot-v1-128k"))
                "openai" -> models.addAll(listOf("gpt-4o", "gpt-4o-mini", "o1", "o3-mini", "deepseek-v3", "deepseek-r1", "llama-3.3-70b"))
                else -> models.addAll(listOf("default-model"))
            }
        }
        return models
    }

    suspend fun setActiveAiProvider(providerId: String) {
        agentDao.setActiveAiProvider(providerId)
    }

    private fun seedDefaultAiKeysIfEmpty() {
        scope.launch {
            val existing = agentDao.getAllAiKeys().firstOrNull()
            if (existing.isNullOrEmpty()) {
                val defaultKeys = listOf(
                    AiProviderKeyEntity(
                        providerId = "google_gemini",
                        displayName = "Google Gemini",
                        apiKey = "",
                        selectedModel = "gemini-3.5-flash",
                        customAvailableModels = "gemini-3.5-flash,gemini-3.1-pro-preview,gemini-2.5-flash,gemini-2.5-pro,gemini-2.0-flash,gemini-1.5-pro",
                        accountEmail = "dev.user@gmail.com",
                        isConnected = true,
                        isActive = true
                    ),
                    AiProviderKeyEntity(
                        providerId = "anthropic_claude",
                        displayName = "Anthropic Claude",
                        apiKey = "",
                        selectedModel = "claude-3-5-sonnet",
                        customAvailableModels = "claude-3-7-sonnet,claude-3-5-sonnet,claude-3-5-haiku,claude-3-opus,claude-3-haiku",
                        accountEmail = null,
                        isConnected = false,
                        isActive = false
                    ),
                    AiProviderKeyEntity(
                        providerId = "moonshot_kimi",
                        displayName = "Moonshot Kimi AI",
                        apiKey = "",
                        selectedModel = "kimi-latest",
                        customAvailableModels = "kimi-latest,kimi-k1.5,moonshot-v1-8k,moonshot-v1-32k,moonshot-v1-128k",
                        accountEmail = null,
                        isConnected = false,
                        isActive = false
                    ),
                    AiProviderKeyEntity(
                        providerId = "openai",
                        displayName = "OpenAI / Custom LLM",
                        apiKey = "",
                        selectedModel = "gpt-4o",
                        customAvailableModels = "gpt-4o,gpt-4o-mini,o1,o3-mini,deepseek-v3,deepseek-r1,llama-3.3-70b",
                        accountEmail = null,
                        isConnected = false,
                        isActive = false
                    )
                )
                defaultKeys.forEach { agentDao.insertOrUpdateAiKey(it) }
            }
        }
    }

    private fun seedDefaultProjectFilesIfEmpty() {
        scope.launch {
            val existing = agentDao.getAllProjectFiles().firstOrNull()
            if (existing.isNullOrEmpty()) {
                val defaultFiles = listOf(
                    ProjectFileEntity(
                        path = "server/src/routes/authController.ts",
                        fileName = "authController.ts",
                        language = "ts",
                        content = """
import { Request, Response } from 'express';

export class AuthController {
  public async login(req: Request, res: Response): Promise<Response> {
    const { email, password } = req.body;
    // Agent VPS de vérification
    if (!email || !password) {
      return res.status(400).json({ error: 'Email and password required' });
    }
    return res.status(200).json({ token: 'vps_tailscale_token_sample' });
  }
}
                        """.trimIndent()
                    ),
                    ProjectFileEntity(
                        path = "app/src/main/java/com/example/services/ApiService.kt",
                        fileName = "ApiService.kt",
                        language = "kt",
                        content = """
package com.example.services

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ApiService {
    suspend fun fetchUserData(userId: String): UserData = withContext(Dispatchers.IO) {
        UserData(id = userId, name = "VS Code Agent User")
    }
}

data class UserData(val id: String, val name: String)
                        """.trimIndent()
                    ),
                    ProjectFileEntity(
                        path = "docker-compose.yml",
                        fileName = "docker-compose.yml",
                        language = "yaml",
                        content = """
version: '3.8'
services:
  vps-agent:
    image: vscode-agent:latest
    ports:
      - "8080:8080"
    environment:
      - TAILSCALE_IP=100.115.92.4
      - AGENT_ENV=production
                        """.trimIndent()
                    )
                )
                agentDao.insertAllFiles(defaultFiles)
            }
        }
    }
}
