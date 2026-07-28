package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AgentMode
import com.example.data.local.entities.AiProviderKeyEntity
import com.example.data.local.entities.ChatMessageEntity
import com.example.data.local.entities.CodeDiffEntity
import com.example.data.local.entities.ConnectionConfigEntity
import com.example.data.local.entities.ProjectFileEntity
import com.example.data.remote.ConnectionState
import com.example.data.repository.AgentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed class UiState<out T> {
    object Loading : UiState<Nothing>()
    data class Success<T>(val data: T) : UiState<T>()
    data class Error(val errorMessage: String) : UiState<Nothing>()
}

class AgentViewModel(private val repository: AgentRepository) : ViewModel() {

    val connectionState: StateFlow<ConnectionState> = repository.connectionState

    val agentMode: StateFlow<AgentMode> = repository.agentMode

    val localFolderDisplayName: StateFlow<String?> = repository.localFolderDisplayName

    val allAiKeys: StateFlow<List<AiProviderKeyEntity>> = repository.allAiKeys
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val activeAiKey: StateFlow<AiProviderKeyEntity?> = repository.activeAiKey
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val chatMessages: StateFlow<List<ChatMessageEntity>> = repository.allChatMessages
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val allDiffs: StateFlow<List<CodeDiffEntity>> = repository.allDiffs
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val pendingDiffs: StateFlow<List<CodeDiffEntity>> = repository.pendingDiffs
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val projectFiles: StateFlow<List<ProjectFileEntity>> = repository.allProjectFiles
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val connectionConfig: StateFlow<ConnectionConfigEntity?> = repository.connectionConfig
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    private val _selectedFile = MutableStateFlow<ProjectFileEntity?>(null)
    val selectedFile: StateFlow<ProjectFileEntity?> = _selectedFile.asStateFlow()

    private val _actionState = MutableStateFlow<UiState<String>>(UiState.Success("Prêt"))
    val actionState: StateFlow<UiState<String>> = _actionState.asStateFlow()

    init {
        // Auto-connect only applies to VPS mode; local folder mode restores itself from the
        // persisted URI inside AgentRepository's own init.
        viewModelScope.launch {
            if (repository.agentMode.value == AgentMode.VPS) {
                connectVps("100.115.92.4", 8080, "", autoReconnect = true, demoMode = true)
            }
        }
    }

    fun selectFile(file: ProjectFileEntity) {
        _selectedFile.value = file
    }

    fun sendPrompt(promptText: String) {
        if (promptText.isBlank()) return
        _actionState.value = UiState.Loading
        viewModelScope.launch {
            try {
                repository.sendUserPrompt(promptText)
                _actionState.value = UiState.Success("Instruction envoyée")
            } catch (e: Exception) {
                _actionState.value = UiState.Error(e.localizedMessage ?: "Erreur d'envoi")
            }
        }
    }

    fun approveDiff(diffId: String) {
        _actionState.value = UiState.Loading
        viewModelScope.launch {
            try {
                repository.approveDiff(diffId)
                _actionState.value = UiState.Success("Diff approuvé")
            } catch (e: Exception) {
                _actionState.value = UiState.Error(e.localizedMessage ?: "Erreur d'approbation")
            }
        }
    }

    fun rejectDiff(diffId: String) {
        _actionState.value = UiState.Loading
        viewModelScope.launch {
            try {
                repository.rejectDiff(diffId)
                _actionState.value = UiState.Success("Diff rejeté")
            } catch (e: Exception) {
                _actionState.value = UiState.Error(e.localizedMessage ?: "Erreur de rejet")
            }
        }
    }

    fun approveAllDiffs() {
        _actionState.value = UiState.Loading
        viewModelScope.launch {
            try {
                repository.approveAllPendingDiffs()
                _actionState.value = UiState.Success("Tous les diffs ont été validés")
            } catch (e: Exception) {
                _actionState.value = UiState.Error(e.localizedMessage ?: "Erreur")
            }
        }
    }

    fun rejectAllDiffs() {
        _actionState.value = UiState.Loading
        viewModelScope.launch {
            try {
                repository.rejectAllPendingDiffs()
                _actionState.value = UiState.Success("Tous les diffs ont été rejetés")
            } catch (e: Exception) {
                _actionState.value = UiState.Error(e.localizedMessage ?: "Erreur")
            }
        }
    }

    fun setAgentMode(mode: AgentMode) {
        viewModelScope.launch {
            try {
                repository.setAgentMode(mode)
            } catch (e: Exception) {
                _actionState.value = UiState.Error(e.localizedMessage ?: "Erreur de changement de mode")
            }
        }
    }

    fun setLocalFolder(treeUriString: String, displayName: String) {
        viewModelScope.launch {
            try {
                repository.setLocalFolder(treeUriString, displayName)
                _actionState.value = UiState.Success("Dossier local sélectionné : $displayName")
            } catch (e: Exception) {
                _actionState.value = UiState.Error(e.localizedMessage ?: "Erreur de sélection du dossier")
            }
        }
    }

    fun connectVps(ip: String, port: Int, token: String, autoReconnect: Boolean, demoMode: Boolean) {
        _actionState.value = UiState.Loading
        viewModelScope.launch {
            try {
                repository.setAgentMode(AgentMode.VPS)
                repository.connectToAgent(ip, port, token, autoReconnect, demoMode)
                _actionState.value = UiState.Success("Connecté au VPS")
            } catch (e: Exception) {
                _actionState.value = UiState.Error(e.localizedMessage ?: "Erreur de connexion")
            }
        }
    }

    fun disconnectVps() {
        viewModelScope.launch {
            try {
                repository.disconnect()
                _actionState.value = UiState.Success("Déconnecté")
            } catch (e: Exception) {
                _actionState.value = UiState.Error(e.localizedMessage ?: "Erreur")
            }
        }
    }

    fun clearChatLogs() {
        viewModelScope.launch {
            try {
                repository.clearChatLogs()
            } catch (e: Exception) {
                _actionState.value = UiState.Error("Erreur d'effacement")
            }
        }
    }

    fun saveAiKey(
        providerId: String,
        displayName: String,
        apiKey: String,
        selectedModel: String,
        customAvailableModels: String = "",
        accountEmail: String? = null,
        isConnected: Boolean = true,
        isActive: Boolean = false
    ) {
        viewModelScope.launch {
            try {
                repository.saveAiProviderKey(
                    providerId = providerId,
                    displayName = displayName,
                    apiKey = apiKey,
                    selectedModel = selectedModel,
                    customAvailableModels = customAvailableModels,
                    accountEmail = accountEmail,
                    isConnected = isConnected,
                    isActive = isActive
                )
                _actionState.value = UiState.Success("Configuration IA enregistrée")
            } catch (e: Exception) {
                _actionState.value = UiState.Error(e.localizedMessage ?: "Erreur de sauvegarde IA")
            }
        }
    }

    fun fetchModelsForProvider(providerId: String, apiKey: String, onResult: (List<String>) -> Unit = {}) {
        viewModelScope.launch {
            try {
                val models = repository.fetchAndStoreModelsForProvider(providerId, apiKey)
                onResult(models)
                _actionState.value = UiState.Success("${models.size} modèles mis à jour !")
            } catch (e: Exception) {
                _actionState.value = UiState.Error(e.localizedMessage ?: "Erreur de mise à jour des modèles")
                onResult(emptyList())
            }
        }
    }

    fun setActiveAiProvider(providerId: String) {
        viewModelScope.launch {
            try {
                repository.setActiveAiProvider(providerId)
                _actionState.value = UiState.Success("Fournisseur IA actif modifié")
            } catch (e: Exception) {
                _actionState.value = UiState.Error(e.localizedMessage ?: "Erreur d'activation IA")
            }
        }
    }

    class Factory(private val repository: AgentRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AgentViewModel(repository) as T
        }
    }
}
