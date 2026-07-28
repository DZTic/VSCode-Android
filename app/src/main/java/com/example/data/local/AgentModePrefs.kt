package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.agentPrefsDataStore by preferencesDataStore(name = "agent_prefs")

/** How the agent talks to a project: over a remote VPS, or directly on a local folder. */
enum class AgentMode {
    VPS,
    LOCAL_FOLDER;

    companion object {
        fun fromStorageValue(value: String?): AgentMode =
            entries.find { it.name == value } ?: VPS
    }
}

/**
 * Small DataStore-backed store for the connection mode and the persisted local folder URI.
 *
 * Kept separate from Room on purpose: these are simple app-level settings, not user data, and
 * using DataStore here avoids bumping the Room schema version (which would wipe existing data
 * such as saved AI provider keys via fallbackToDestructiveMigration()).
 */
class AgentModePrefs(private val context: Context) {

    private object Keys {
        val MODE = stringPreferencesKey("agent_mode")
        val LOCAL_FOLDER_URI = stringPreferencesKey("local_folder_uri")
        val LOCAL_FOLDER_NAME = stringPreferencesKey("local_folder_name")
    }

    val agentMode: Flow<AgentMode> = context.agentPrefsDataStore.data.map {
        AgentMode.fromStorageValue(it[Keys.MODE])
    }

    val localFolderUri: Flow<String?> = context.agentPrefsDataStore.data.map {
        it[Keys.LOCAL_FOLDER_URI]
    }

    val localFolderDisplayName: Flow<String?> = context.agentPrefsDataStore.data.map {
        it[Keys.LOCAL_FOLDER_NAME]
    }

    suspend fun setAgentMode(mode: AgentMode) {
        context.agentPrefsDataStore.edit { it[Keys.MODE] = mode.name }
    }

    suspend fun setLocalFolder(uri: String, displayName: String) {
        context.agentPrefsDataStore.edit {
            it[Keys.LOCAL_FOLDER_URI] = uri
            it[Keys.LOCAL_FOLDER_NAME] = displayName
        }
    }
}
