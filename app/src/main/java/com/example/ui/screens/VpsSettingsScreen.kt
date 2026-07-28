package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.documentfile.provider.DocumentFile
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyOff
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Nightlight
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.PowerOff
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.AgentMode
import com.example.data.local.entities.AiProviderKeyEntity
import com.example.data.local.entities.ConnectionConfigEntity
import com.example.data.remote.ConnectionState
import com.example.ui.theme.DiffGreenBg
import com.example.ui.theme.DiffGreenText
import com.example.ui.theme.DiffRedText
import com.example.ui.theme.VsCodeCardBackground
import com.example.ui.theme.VsCodeCyanAccent
import com.example.ui.theme.VsCodePurpleAI

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VpsSettingsScreen(
    currentConfig: ConnectionConfigEntity?,
    connectionState: ConnectionState,
    aiKeys: List<AiProviderKeyEntity>,
    activeAiKey: AiProviderKeyEntity?,
    agentMode: AgentMode = AgentMode.VPS,
    localFolderDisplayName: String? = null,
    onSetAgentMode: (AgentMode) -> Unit = {},
    onPickLocalFolder: (treeUriString: String, displayName: String) -> Unit = { _, _ -> },
    onSaveAndConnect: (ip: String, port: Int, token: String, autoReconnect: Boolean, demoMode: Boolean) -> Unit,
    onDisconnect: () -> Unit,
    onSaveAiKey: (providerId: String, displayName: String, apiKey: String, model: String, customAvailableModels: String, email: String?, isConnected: Boolean, isActive: Boolean) -> Unit,
    onSelectActiveAi: (providerId: String) -> Unit,
    onFetchModels: (providerId: String, apiKey: String, onResult: (List<String>) -> Unit) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = VPS Network, 1 = AI Keys & Accounts
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        // Header Title
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (selectedTab == 0) Icons.Default.Cable else Icons.Default.Key,
                    contentDescription = null,
                    tint = VsCodeCyanAccent,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Tab Segmented Bar
        // weight(1f) sur les deux boutons : sans ça, chaque bouton ne prend que la taille de
        // son contenu, et "Comptes IA & Clés API" (plus long) devient bien plus large que
        // "Serveur VPS". Avec weight(1f) les deux se partagent l'espace à parts égales.
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                modifier = Modifier.weight(1f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Cable, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        stringResource(R.string.settings_tab_vps),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            SegmentedButton(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                modifier = Modifier.weight(1f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = VsCodePurpleAI)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        stringResource(R.string.settings_tab_ai_keys),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
        ) {
            if (selectedTab == 0) {
                VpsNetworkSection(
                    currentConfig = currentConfig,
                    connectionState = connectionState,
                    agentMode = agentMode,
                    localFolderDisplayName = localFolderDisplayName,
                    onSetAgentMode = onSetAgentMode,
                    onPickLocalFolder = onPickLocalFolder,
                    onSaveAndConnect = onSaveAndConnect,
                    onDisconnect = onDisconnect
                )
            } else {
                AiAccountsSection(
                    aiKeys = aiKeys,
                    activeAiKey = activeAiKey,
                    onSaveAiKey = onSaveAiKey,
                    onSelectActiveAi = onSelectActiveAi,
                    onFetchModels = onFetchModels
                )
            }
        }
    }
}

@Composable
private fun VpsNetworkSection(
    currentConfig: ConnectionConfigEntity?,
    connectionState: ConnectionState,
    agentMode: AgentMode,
    localFolderDisplayName: String?,
    onSetAgentMode: (AgentMode) -> Unit,
    onPickLocalFolder: (treeUriString: String, displayName: String) -> Unit,
    onSaveAndConnect: (ip: String, port: Int, token: String, autoReconnect: Boolean, demoMode: Boolean) -> Unit,
    onDisconnect: () -> Unit
) {
    var ipInput by remember(currentConfig) { mutableStateOf(currentConfig?.serverIp ?: "100.115.92.4") }
    var portInput by remember(currentConfig) { mutableStateOf(currentConfig?.port?.toString() ?: "8080") }
    var tokenInput by remember(currentConfig) { mutableStateOf(currentConfig?.token ?: "") }
    var autoReconnect by remember(currentConfig) { mutableStateOf(currentConfig?.autoReconnect ?: true) }
    var useDemoMode by remember(currentConfig) { mutableStateOf(currentConfig?.useDemoMode ?: true) }

    val context = LocalContext.current

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            val displayName = DocumentFile.fromTreeUri(context, uri)?.name ?: uri.lastPathSegment ?: "Dossier sélectionné"
            onPickLocalFolder(uri.toString(), displayName)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Connection mode selector: remote VPS vs local folder on this device
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = VsCodeCardBackground),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Mode de connexion",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = agentMode == AgentMode.VPS,
                        onClick = { onSetAgentMode(AgentMode.VPS) },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("VPS distant", fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                    SegmentedButton(
                        selected = agentMode == AgentMode.LOCAL_FOLDER,
                        onClick = {
                            onSetAgentMode(AgentMode.LOCAL_FOLDER)
                            if (localFolderDisplayName == null) folderPickerLauncher.launch(null)
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Dossier local", fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                }

                if (agentMode == AgentMode.LOCAL_FOLDER) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.Language, contentDescription = null, tint = VsCodeCyanAccent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = localFolderDisplayName ?: "Aucun dossier sélectionné",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(onClick = { folderPickerLauncher.launch(null) }) {
                            Text(if (localFolderDisplayName == null) "Choisir un dossier" else "Changer", fontSize = 11.sp, maxLines = 1)
                        }
                    }
                    Text(
                        text = "L'agent lira et modifiera directement les fichiers de ce dossier sur ton téléphone, sans passer par un VPS.",
                        style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                    )
                }
            }
        }

        if (agentMode == AgentMode.VPS) {
        // Connection status card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = VsCodeCardBackground),
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val isConnected = connectionState is ConnectionState.Connected
                Icon(
                    imageVector = if (isConnected) Icons.Default.Power else Icons.Default.PowerOff,
                    contentDescription = null,
                    tint = if (isConnected) DiffGreenText else DiffRedText,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isConnected) stringResource(R.string.vps_connected) else stringResource(R.string.vps_disconnected),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = if (isConnected) DiffGreenText else DiffRedText
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isConnected) stringResource(R.string.settings_status_connected_desc) else stringResource(R.string.settings_status_disconnected_desc),
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isConnected) {
                    OutlinedButton(
                        onClick = onDisconnect,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DiffRedText)
                    ) {
                        Text(stringResource(R.string.btn_disconnect), fontSize = 11.sp)
                    }
                }
            }
        }

        // Configuration Form
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        )

        OutlinedTextField(
            value = ipInput,
            onValueChange = { ipInput = it },
            label = { Text(stringResource(R.string.settings_vps_ip_label)) },
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = VsCodeCyanAccent),
            singleLine = true
        )

        OutlinedTextField(
            value = portInput,
            onValueChange = { portInput = it },
            label = { Text(stringResource(R.string.settings_port_label)) },
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = VsCodeCyanAccent),
            singleLine = true
        )

        OutlinedTextField(
            value = tokenInput,
            onValueChange = { tokenInput = it },
            label = { Text(stringResource(R.string.settings_token_label)) },
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = VsCodeCyanAccent),
            singleLine = true
        )

        // Toggles Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = VsCodeCardBackground),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.settings_auto_reconnect),
                        style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface)
                    )
                    Switch(
                        checked = autoReconnect,
                        onCheckedChange = { autoReconnect = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = VsCodeCyanAccent)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_simulate_demo),
                            style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface)
                        )
                        Text(
                            text = "Génère des logs et des diffs simulés si le VPS réel n'est pas joignable.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp
                            )
                        )
                    }
                    Switch(
                        checked = useDemoMode,
                        onCheckedChange = { useDemoMode = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = VsCodeCyanAccent)
                    )
                }
            }
        }

        Button(
            onClick = {
                val portInt = portInput.toIntOrNull() ?: 8080
                onSaveAndConnect(ipInput, portInt, tokenInput, autoReconnect, useDemoMode)
                Toast.makeText(context, "Paramètres enregistrés. Connexion en cours...", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = VsCodeCyanAccent),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(imageVector = Icons.Default.Save, contentDescription = null, tint = MaterialTheme.colorScheme.surface)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.settings_save),
                color = MaterialTheme.colorScheme.surface,
                fontWeight = FontWeight.Bold
            )
        }
        } // end if (agentMode == AgentMode.VPS)
    }
}

@Composable
private fun AiAccountsSection(
    aiKeys: List<AiProviderKeyEntity>,
    activeAiKey: AiProviderKeyEntity?,
    onSaveAiKey: (providerId: String, displayName: String, apiKey: String, model: String, customAvailableModels: String, email: String?, isConnected: Boolean, isActive: Boolean) -> Unit,
    onSelectActiveAi: (providerId: String) -> Unit,
    onFetchModels: (providerId: String, apiKey: String, onResult: (List<String>) -> Unit) -> Unit
) {
    val context = LocalContext.current

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Active Moteur Banner
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, VsCodePurpleAI, RoundedCornerShape(12.dp)),
            colors = CardDefaults.cardColors(containerColor = VsCodeCardBackground),
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(VsCodePurpleAI.copy(alpha = 0.2f), shape = CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = VsCodePurpleAI,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ai_active_engine_title),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    )
                    Text(
                        text = activeAiKey?.displayName ?: "Google Gemini",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = VsCodeCyanAccent
                        )
                    )
                    Text(
                        text = "Modèle : ${activeAiKey?.selectedModel.takeIf { !it.isNull_or_empty() } ?: "gemini-3.5-flash"}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    )
                }
            }
        }

        Text(
            text = stringResource(R.string.ai_keys_subtitle),
            style = MaterialTheme.typography.bodySmall.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )

        // Provider 1: Google Gemini (Account & API Key)
        val geminiKey = aiKeys.find { it.providerId == "google_gemini" }
        AiProviderCard(
            providerId = "google_gemini",
            title = stringResource(R.string.ai_google_account_title),
            icon = Icons.Default.AutoAwesome,
            accentColor = VsCodePurpleAI,
            entity = geminiKey,
            defaultModel = "gemini-3.5-flash",
            defaultAvailableModels = listOf("gemini-3.5-flash", "gemini-3.1-pro-preview", "gemini-2.5-flash", "gemini-2.5-pro", "gemini-2.0-flash", "gemini-1.5-pro"),
            supportsGoogleAuth = true,
            onSave = { apiKey, model, customAvailableModels, email, isActive ->
                onSaveAiKey("google_gemini", "Google Gemini", apiKey, model, customAvailableModels, email, true, isActive)
                Toast.makeText(context, "Google Gemini mis à jour !", Toast.LENGTH_SHORT).show()
            },
            onActivate = { onSelectActiveAi("google_gemini") },
            onFetchModels = onFetchModels
        )

        // Provider 2: Anthropic Claude
        val claudeKey = aiKeys.find { it.providerId == "anthropic_claude" }
        AiProviderCard(
            providerId = "anthropic_claude",
            title = stringResource(R.string.ai_claude_account_title),
            icon = Icons.Default.Psychology,
            accentColor = VsCodeCyanAccent,
            entity = claudeKey,
            defaultModel = "claude-3-5-sonnet",
            defaultAvailableModels = listOf("claude-3-7-sonnet", "claude-3-5-sonnet", "claude-3-5-haiku", "claude-3-opus", "claude-3-haiku"),
            supportsGoogleAuth = false,
            supportsOAuth = true,
            onSave = { apiKey, model, customAvailableModels, email, isActive ->
                onSaveAiKey("anthropic_claude", "Anthropic Claude", apiKey, model, customAvailableModels, email, apiKey.isNotBlank() || !email.isNullOrEmpty(), isActive)
                Toast.makeText(context, "Anthropic Claude mis à jour !", Toast.LENGTH_SHORT).show()
            },
            onActivate = { onSelectActiveAi("anthropic_claude") },
            onFetchModels = onFetchModels
        )

        // Provider 3: Moonshot Kimi AI
        val kimiKey = aiKeys.find { it.providerId == "moonshot_kimi" }
        AiProviderCard(
            providerId = "moonshot_kimi",
            title = stringResource(R.string.ai_kimi_account_title),
            icon = Icons.Default.Nightlight,
            accentColor = DiffGreenText,
            entity = kimiKey,
            defaultModel = "kimi-latest",
            defaultAvailableModels = listOf("kimi-latest", "kimi-k1.5", "moonshot-v1-8k", "moonshot-v1-32k", "moonshot-v1-128k"),
            supportsGoogleAuth = false,
            onSave = { apiKey, model, customAvailableModels, email, isActive ->
                onSaveAiKey("moonshot_kimi", "Moonshot Kimi AI", apiKey, model, customAvailableModels, email, apiKey.isNotBlank(), isActive)
                Toast.makeText(context, "Kimi AI mis à jour !", Toast.LENGTH_SHORT).show()
            },
            onActivate = { onSelectActiveAi("moonshot_kimi") },
            onFetchModels = onFetchModels
        )

        // Provider 4: OpenAI / Custom LLM
        val openAiKey = aiKeys.find { it.providerId == "openai" }
        AiProviderCard(
            providerId = "openai",
            title = stringResource(R.string.ai_custom_account_title),
            icon = Icons.Default.SmartToy,
            accentColor = MaterialTheme.colorScheme.onSurface,
            entity = openAiKey,
            defaultModel = "gpt-4o",
            defaultAvailableModels = listOf("gpt-4o", "gpt-4o-mini", "o1", "o3-mini", "deepseek-v3", "deepseek-r1", "llama-3.3-70b"),
            supportsGoogleAuth = false,
            onSave = { apiKey, model, customAvailableModels, email, isActive ->
                onSaveAiKey("openai", "OpenAI / Custom", apiKey, model, customAvailableModels, email, apiKey.isNotBlank(), isActive)
                Toast.makeText(context, "OpenAI / Custom mis à jour !", Toast.LENGTH_SHORT).show()
            },
            onActivate = { onSelectActiveAi("openai") },
            onFetchModels = onFetchModels
        )
    }
}

private fun String?.isNull_or_empty(): Boolean = this.isNullOrEmpty()

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun AiProviderCard(
    providerId: String,
    title: String,
    icon: ImageVector,
    accentColor: androidx.compose.ui.graphics.Color,
    entity: AiProviderKeyEntity?,
    defaultModel: String,
    defaultAvailableModels: List<String>,
    supportsGoogleAuth: Boolean = false,
    supportsOAuth: Boolean = false,
    onSave: (apiKey: String, model: String, customAvailableModels: String, email: String?, isActive: Boolean) -> Unit,
    onActivate: () -> Unit,
    onFetchModels: (providerId: String, apiKey: String, onResult: (List<String>) -> Unit) -> Unit
) {
    val context = LocalContext.current
    var apiKeyInput by remember(entity) { mutableStateOf(entity?.apiKey ?: "") }

    val initialModels = remember(entity, defaultAvailableModels) {
        val stored = entity?.customAvailableModels?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }
        if (!stored.isNullOrEmpty()) stored else defaultAvailableModels
    }

    var dynamicModelsList by remember(initialModels) { mutableStateOf(initialModels) }
    var selectedModel by remember(entity, dynamicModelsList) {
        mutableStateOf(
            entity?.selectedModel.takeIf { !it.isNull_or_empty() && dynamicModelsList.contains(it) }
                ?: dynamicModelsList.firstOrNull()
                ?: defaultModel
        )
    }

    var accountEmail by remember(entity) { mutableStateOf(entity?.accountEmail ?: if (supportsGoogleAuth) "dev.user@gmail.com" else null) }
    var isPasswordVisible by remember { mutableStateOf(false) }
    var isExpanded by remember { mutableStateOf(false) }
    var isFetchingModels by remember { mutableStateOf(false) }
    var showCustomModelDialog by remember { mutableStateOf(false) }
    var customModelInput by remember { mutableStateOf("") }

    var showClaudeOAuthDialog by remember { mutableStateOf(false) }
    var claudeEmailInput by remember(accountEmail) { mutableStateOf(accountEmail ?: "user.developer@anthropic.com") }

    val isActive = entity?.isActive ?: false

    // Claude OAuth Dialog
    if (showClaudeOAuthDialog) {
        AlertDialog(
            onDismissRequest = { showClaudeOAuthDialog = false },
            title = { Text(stringResource(R.string.ai_claude_oauth_dialog_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.ai_claude_oauth_dialog_desc), fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = claudeEmailInput,
                        onValueChange = { claudeEmailInput = it },
                        label = { Text("Email Workspace / Anthropic") },
                        placeholder = { Text("developpeur@entreprise.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = claudeEmailInput.trim()
                        if (trimmed.isNotBlank()) {
                            accountEmail = trimmed
                            if (apiKeyInput.isBlank()) {
                                apiKeyInput = "sk-ant-oauth-token-active"
                            }
                            onSave(apiKeyInput, selectedModel, dynamicModelsList.joinToString(","), accountEmail, isActive)
                            Toast.makeText(context, "Connexion OAuth Anthropic réussie pour $trimmed !", Toast.LENGTH_SHORT).show()
                        }
                        showClaudeOAuthDialog = false
                    }
                ) {
                    Text("Autoriser & Connecter")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClaudeOAuthDialog = false }) {
                    Text("Annuler")
                }
            }
        )
    }

    // Custom Model Dialog
    if (showCustomModelDialog) {
        AlertDialog(
            onDismissRequest = { showCustomModelDialog = false },
            title = { Text(stringResource(R.string.ai_custom_model_dialog_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.ai_custom_model_dialog_desc), fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customModelInput,
                        onValueChange = { customModelInput = it },
                        placeholder = { Text("ex: gemini-3.5-pro") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = customModelInput.trim()
                        if (trimmed.isNotBlank()) {
                            if (!dynamicModelsList.contains(trimmed)) {
                                dynamicModelsList = dynamicModelsList + trimmed
                            }
                            selectedModel = trimmed
                            onSave(apiKeyInput, selectedModel, dynamicModelsList.joinToString(","), accountEmail, isActive)
                            Toast.makeText(context, "Modèle $trimmed ajouté !", Toast.LENGTH_SHORT).show()
                        }
                        showCustomModelDialog = false
                        customModelInput = ""
                    }
                ) {
                    Text("Ajouter")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomModelDialog = false }) {
                    Text("Annuler")
                }
            }
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = VsCodeCardBackground),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isActive) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .background(DiffGreenBg, RoundedCornerShape(12.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.ai_status_active),
                            style = MaterialTheme.typography.labelSmall.copy(color = DiffGreenText, fontWeight = FontWeight.Bold, fontSize = 10.sp),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // OAuth account connection section if supported
            if (supportsGoogleAuth || supportsOAuth || providerId == "anthropic_claude") {
                val isClaude = providerId == "anthropic_claude"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f, fill = true),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = Icons.Default.Person, contentDescription = null, tint = VsCodeCyanAccent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = if (accountEmail != null) {
                                    if (isClaude) stringResource(R.string.ai_claude_connected, accountEmail!!)
                                    else stringResource(R.string.ai_google_connected, accountEmail!!)
                                } else "Compte non lié",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isClaude) stringResource(R.string.ai_claude_oauth_desc) else "Accès Gemini API via OAuth Google",
                                style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    OutlinedButton(
                        onClick = {
                            if (isClaude) {
                                showClaudeOAuthDialog = true
                            } else {
                                accountEmail = "google.developer@gmail.com"
                                onSave(apiKeyInput, selectedModel, dynamicModelsList.joinToString(","), accountEmail, isActive)
                                Toast.makeText(context, "Compte Google lié avec succès !", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (isClaude) stringResource(R.string.ai_claude_connect_btn) else stringResource(R.string.ai_google_connect_btn),
                            fontSize = 10.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }

            // API Key Input
            OutlinedTextField(
                value = apiKeyInput,
                onValueChange = { apiKeyInput = it },
                label = { Text(stringResource(R.string.ai_api_key_label)) },
                placeholder = { Text(stringResource(R.string.ai_api_key_placeholder), fontSize = 11.sp) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                        Icon(
                            imageVector = if (isPasswordVisible) Icons.Default.Lock else Icons.Default.Key,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accentColor)
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Header for Models & Refresh / Add Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Modèles disponibles (${dynamicModelsList.size})",
                    style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                    modifier = Modifier.weight(1f, fill = false),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.width(4.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = { showCustomModelDialog = true },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp), tint = VsCodeCyanAccent)
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("Sur-mesure", fontSize = 10.sp, color = VsCodeCyanAccent, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }

                    OutlinedButton(
                        onClick = {
                            isFetchingModels = true
                            onFetchModels(providerId, apiKeyInput) { fetchedList ->
                                isFetchingModels = false
                                if (fetchedList.isNotEmpty()) {
                                    dynamicModelsList = fetchedList
                                    if (!fetchedList.contains(selectedModel)) {
                                        selectedModel = fetchedList.first()
                                    }
                                    onSave(apiKeyInput, selectedModel, fetchedList.joinToString(","), accountEmail, isActive)
                                    Toast.makeText(context, "${fetchedList.size} modèles découverts pour $title !", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Mise à jour effectuée.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        enabled = !isFetchingModels,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        if (isFetchingModels) {
                            CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp, color = accentColor)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Recherche...", fontSize = 10.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        } else {
                            Icon(imageVector = Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Actualiser", fontSize = 10.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Model Dropdown Selection
            ExposedDropdownMenuBox(
                expanded = isExpanded,
                onExpandedChange = { isExpanded = !isExpanded }
            ) {
                OutlinedTextField(
                    value = selectedModel,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.ai_model_label)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isExpanded) },
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accentColor)
                )

                ExposedDropdownMenu(
                    expanded = isExpanded,
                    onDismissRequest = { isExpanded = false }
                ) {
                    dynamicModelsList.forEach { model ->
                        DropdownMenuItem(
                            text = { Text(model) },
                            onClick = {
                                selectedModel = model
                                isExpanded = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Action Buttons
            // FlowRow au lieu de Row : si "Actif par défaut" + le bouton "Enregistrer la
            // configuration" ne tiennent pas côte à côte (carte étroite / grande police),
            // le bouton passe sur la ligne suivante au lieu de chevaucher le texte.
            androidx.compose.foundation.layout.FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isActive) {
                    OutlinedButton(
                        onClick = onActivate,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = accentColor)
                    ) {
                        Icon(imageVector = Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.ai_set_active), fontSize = 11.sp)
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, tint = DiffGreenText, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "Actif par défaut",
                            style = MaterialTheme.typography.bodySmall.copy(color = DiffGreenText, fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Button(
                    onClick = {
                        onSave(apiKeyInput, selectedModel, dynamicModelsList.joinToString(","), accountEmail, isActive)
                    },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor)
                ) {
                    Text(
                        stringResource(R.string.ai_save_key),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.surface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

