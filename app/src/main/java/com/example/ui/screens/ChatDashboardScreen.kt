package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.entities.ChatMessageEntity
import com.example.ui.theme.DiffGreenText
import com.example.ui.theme.DiffRedText
import com.example.ui.theme.VsCodeCardBackground
import com.example.ui.theme.VsCodeCyanAccent
import com.example.ui.theme.VsCodePurpleAI
import com.example.ui.viewmodel.UiState

enum class ChatFilter {
    ALL,
    PROMPTS,
    LOGS
}

@Composable
fun ChatDashboardScreen(
    messages: List<ChatMessageEntity>,
    actionState: UiState<String>,
    onSendPrompt: (String) -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    var promptInput by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(ChatFilter.ALL) }
    val listState = rememberLazyListState()

    // Auto scroll to bottom when new log comes
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val filteredMessages = when (selectedFilter) {
        ChatFilter.PROMPTS -> messages.filter { it.sender == "user" || it.sender == "agent" }
        ChatFilter.LOGS -> messages.filter { it.messageType == "log" }
        ChatFilter.ALL -> messages
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Info Bar & Filter Chips
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = VsCodeCyanAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.chat_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onClearLogs) {
                            Icon(
                                imageVector = Icons.Default.ClearAll,
                                contentDescription = stringResource(R.string.cd_clear_logs),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.chat_subtitle),
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Filters
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedFilter == ChatFilter.ALL,
                        onClick = { selectedFilter = ChatFilter.ALL },
                        label = { Text(stringResource(R.string.chat_filter_all)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VsCodeCyanAccent.copy(alpha = 0.2f),
                            selectedLabelColor = VsCodeCyanAccent
                        )
                    )
                    FilterChip(
                        selected = selectedFilter == ChatFilter.PROMPTS,
                        onClick = { selectedFilter = ChatFilter.PROMPTS },
                        label = { Text(stringResource(R.string.chat_filter_prompts)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VsCodeCyanAccent.copy(alpha = 0.2f),
                            selectedLabelColor = VsCodeCyanAccent
                        )
                    )
                    FilterChip(
                        selected = selectedFilter == ChatFilter.LOGS,
                        onClick = { selectedFilter = ChatFilter.LOGS },
                        label = { Text(stringResource(R.string.chat_filter_logs)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VsCodeCyanAccent.copy(alpha = 0.2f),
                            selectedLabelColor = VsCodeCyanAccent
                        )
                    )
                }
            }
        }

        // Messages / Execution Log feed
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
        ) {
            if (filteredMessages.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Terminal,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.chat_agent_idle),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredMessages) { msg ->
                        ChatMessageRow(message = msg)
                    }
                }
            }
        }

        // Action State / Loading indicator
        AnimatedVisibility(visible = actionState is UiState.Loading) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = VsCodePurpleAI.copy(alpha = 0.15f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = VsCodeCyanAccent,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.chat_agent_thinking),
                        style = MaterialTheme.typography.labelSmall.copy(color = VsCodeCyanAccent)
                    )
                }
            }
        }

        // Quick Suggestion Chips
        QuickSuggestionsRow(
            onSuggestionClicked = { suggestion ->
                promptInput = suggestion
            }
        )

        // Bottom Input Row
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 8.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    promptInput = "Crée une route d'authentification JWT"
                }) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = stringResource(R.string.cd_voice_input),
                        tint = VsCodeCyanAccent
                    )
                }

                OutlinedTextField(
                    value = promptInput,
                    onValueChange = { promptInput = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.chat_input_placeholder),
                            fontSize = 12.sp
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VsCodeCyanAccent,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    maxLines = 3
                )

                IconButton(
                    onClick = {
                        if (promptInput.isNotBlank()) {
                            onSendPrompt(promptInput)
                            promptInput = ""
                        }
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(VsCodeCyanAccent)
                ) {
                    Icon(
                        imageVector = Icons.Default.Send,
                        contentDescription = stringResource(R.string.cd_send_prompt),
                        tint = Color.Black
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickSuggestionsRow(onSuggestionClicked: (String) -> Unit) {
    val suggestions = listOf(
        stringResource(R.string.chat_quick_prompt_1),
        stringResource(R.string.chat_quick_prompt_2),
        stringResource(R.string.chat_quick_prompt_3),
        stringResource(R.string.chat_quick_prompt_4)
    )

    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(suggestions) { suggestion ->
            Card(
                onClick = { onSuggestionClicked(suggestion) },
                colors = CardDefaults.cardColors(containerColor = VsCodeCardBackground),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = suggestion,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 11.sp
                    ),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun ChatMessageRow(message: ChatMessageEntity) {
    when (message.sender) {
        "user" -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp))
                        .background(VsCodeCyanAccent.copy(alpha = 0.2f))
                        .padding(12.dp)
                ) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
            }
        }
        "vps_terminal" -> {
            val isExec = message.content.contains("$>") || message.content.contains("git")
            val isSuccess = message.content.contains("succès") || message.content.contains("success")
            val isError = message.content.contains("error") || message.content.contains("erreur")

            val textColor = when {
                isExec -> VsCodeCyanAccent
                isSuccess -> DiffGreenText
                isError -> DiffRedText
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(VsCodeCardBackground)
                    .padding(8.dp)
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Default.Terminal,
                        contentDescription = null,
                        tint = textColor,
                        modifier = Modifier
                            .size(14.dp)
                            .padding(top = 2.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            color = textColor,
                            fontSize = 11.sp
                        )
                    )
                }
            }
        }
        else -> {
            // Agent / System
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 4.dp))
                        .background(VsCodePurpleAI.copy(alpha = 0.2f))
                        .padding(12.dp)
                ) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
            }
        }
    }
}
