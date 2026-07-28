package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.AgentModePrefs
import com.example.data.local.AppDatabase
import com.example.data.remote.LocalFolderAgentEngine
import com.example.data.remote.WebSocketManager
import com.example.data.repository.AgentRepository
import com.example.ui.components.TopStatusHeader
import com.example.ui.screens.ChatDashboardScreen
import com.example.ui.screens.CodeEditorScreen
import com.example.ui.screens.DiffReviewScreen
import com.example.ui.screens.VpsSettingsScreen
import com.example.ui.theme.DiffGreenText
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.VsCodeCyanAccent
import com.example.ui.viewmodel.AgentViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val db = AppDatabase.getInstance(applicationContext)
        val webSocketManager = WebSocketManager()
        val localFolderAgentEngine = LocalFolderAgentEngine(applicationContext)
        val agentModePrefs = AgentModePrefs(applicationContext)
        val repository = AgentRepository(db.agentDao(), webSocketManager, localFolderAgentEngine, agentModePrefs)
        val viewModelFactory = AgentViewModel.Factory(repository)

        setContent {
            MyApplicationTheme {
                val viewModel: AgentViewModel = viewModel(factory = viewModelFactory)
                VsCodeAgentApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun VsCodeAgentApp(viewModel: AgentViewModel) {
    val navController = rememberNavController()

    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val allDiffs by viewModel.allDiffs.collectAsStateWithLifecycle()
    val pendingDiffs by viewModel.pendingDiffs.collectAsStateWithLifecycle()
    val projectFiles by viewModel.projectFiles.collectAsStateWithLifecycle()
    val selectedFile by viewModel.selectedFile.collectAsStateWithLifecycle()
    val connectionConfig by viewModel.connectionConfig.collectAsStateWithLifecycle()
    val actionState by viewModel.actionState.collectAsStateWithLifecycle()

    val aiKeys by viewModel.allAiKeys.collectAsStateWithLifecycle()
    val activeAiKey by viewModel.activeAiKey.collectAsStateWithLifecycle()
    val agentMode by viewModel.agentMode.collectAsStateWithLifecycle()
    val localFolderDisplayName by viewModel.localFolderDisplayName.collectAsStateWithLifecycle()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: "chat"

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopStatusHeader(
                connectionState = connectionState,
                vpsIp = connectionConfig?.serverIp ?: "100.115.92.4",
                pendingDiffsCount = pendingDiffs.size,
                activeAiName = activeAiKey?.displayName ?: "Google Gemini",
                onOpenDiffsClick = {
                    navController.navigate("diffs") {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            ) {
                // Tab 1: Chat Agent
                NavigationBarItem(
                    selected = currentRoute == "chat",
                    onClick = {
                        navController.navigate("chat") {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Message,
                            contentDescription = stringResource(R.string.cd_nav_chat)
                        )
                    },
                    label = { Text(stringResource(R.string.nav_chat)) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.Black,
                        selectedTextColor = VsCodeCyanAccent,
                        indicatorColor = VsCodeCyanAccent
                    )
                )

                // Tab 2: Code Editor
                NavigationBarItem(
                    selected = currentRoute == "editor",
                    onClick = {
                        navController.navigate("editor") {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = stringResource(R.string.cd_nav_editor)
                        )
                    },
                    label = { Text(stringResource(R.string.nav_editor)) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.Black,
                        selectedTextColor = VsCodeCyanAccent,
                        indicatorColor = VsCodeCyanAccent
                    )
                )

                // Tab 3: Diff Reviewer
                NavigationBarItem(
                    selected = currentRoute == "diffs",
                    onClick = {
                        navController.navigate("diffs") {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (pendingDiffs.isNotEmpty()) {
                                    Badge(containerColor = DiffGreenText, contentColor = Color.Black) {
                                        Text("${pendingDiffs.size}")
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.RateReview,
                                contentDescription = stringResource(R.string.cd_nav_diff)
                            )
                        }
                    },
                    label = { Text(stringResource(R.string.nav_diffs)) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.Black,
                        selectedTextColor = VsCodeCyanAccent,
                        indicatorColor = VsCodeCyanAccent
                    )
                )

                // Tab 4: VPS Connection Settings
                NavigationBarItem(
                    selected = currentRoute == "settings",
                    onClick = {
                        navController.navigate("settings") {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Cable,
                            contentDescription = stringResource(R.string.cd_nav_settings)
                        )
                    },
                    label = { Text(stringResource(R.string.nav_settings)) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.Black,
                        selectedTextColor = VsCodeCyanAccent,
                        indicatorColor = VsCodeCyanAccent
                    )
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "chat",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("chat") {
                ChatDashboardScreen(
                    messages = chatMessages,
                    actionState = actionState,
                    onSendPrompt = { prompt ->
                        viewModel.sendPrompt(prompt)
                    },
                    onClearLogs = {
                        viewModel.clearChatLogs()
                    }
                )
            }

            composable("editor") {
                CodeEditorScreen(
                    files = projectFiles,
                    selectedFile = selectedFile,
                    onFileSelected = { file ->
                        viewModel.selectFile(file)
                    }
                )
            }

            composable("diffs") {
                DiffReviewScreen(
                    diffs = allDiffs,
                    actionState = actionState,
                    onApproveDiff = { diffId ->
                        viewModel.approveDiff(diffId)
                    },
                    onRejectDiff = { diffId ->
                        viewModel.rejectDiff(diffId)
                    },
                    onApproveAll = {
                        viewModel.approveAllDiffs()
                    },
                    onRejectAll = {
                        viewModel.rejectAllDiffs()
                    }
                )
            }

            composable("settings") {
                VpsSettingsScreen(
                    currentConfig = connectionConfig,
                    connectionState = connectionState,
                    aiKeys = aiKeys,
                    activeAiKey = activeAiKey,
                    agentMode = agentMode,
                    localFolderDisplayName = localFolderDisplayName,
                    onSetAgentMode = { mode ->
                        viewModel.setAgentMode(mode)
                    },
                    onPickLocalFolder = { treeUriString, displayName ->
                        viewModel.setLocalFolder(treeUriString, displayName)
                    },
                    onSaveAndConnect = { ip, port, token, autoReconnect, demoMode ->
                        viewModel.connectVps(ip, port, token, autoReconnect, demoMode)
                    },
                    onDisconnect = {
                        viewModel.disconnectVps()
                    },
                    onSaveAiKey = { providerId, displayName, apiKey, model, customAvailableModels, email, isConnected, isActive ->
                        viewModel.saveAiKey(providerId, displayName, apiKey, model, customAvailableModels, email, isConnected, isActive)
                    },
                    onSelectActiveAi = { providerId ->
                        viewModel.setActiveAiProvider(providerId)
                    },
                    onFetchModels = { providerId, apiKey, onResult ->
                        viewModel.fetchModelsForProvider(providerId, apiKey, onResult)
                    }
                )
            }
        }
    }
}
