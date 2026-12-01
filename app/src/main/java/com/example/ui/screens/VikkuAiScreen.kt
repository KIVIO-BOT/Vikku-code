package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.ChangeOperation
import com.example.ai.ProposedFileChange
import com.example.core.AiLanguage
import com.example.core.IdeSettings
import com.example.data.local.AiSessionEntity
import com.example.data.local.ProjectEntity
import com.example.ui.AiUiMessage
import com.example.ui.components.DiffPreviewBlock
import com.example.ui.components.StatusPill
import com.example.ui.theme.VikkuAmber
import com.example.ui.theme.VikkuBlue
import com.example.ui.theme.VikkuCoral
import com.example.ui.theme.VikkuCyan
import com.example.ui.theme.VikkuEmerald
import com.example.ui.theme.VikkuViolet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VikkuAiScreen(
    activeProject: ProjectEntity?,
    activeFilePath: String?,
    sessions: List<AiSessionEntity>,
    activeSessionId: String?,
    messages: List<AiUiMessage>,
    streamingText: String,
    toolActivity: String?,
    isBusy: Boolean,
    errorMessage: String?,
    settings: IdeSettings,
    initialPrompt: String?,
    onBack: () -> Unit,
    onNewChat: () -> Unit,
    onClearChat: () -> Unit,
    onSelectSession: (String) -> Unit,
    onToggleLanguage: () -> Unit,
    onSelectModel: (String) -> Unit,
    onSendPrompt: (String, Boolean) -> Unit,
    onApplyChanges: (String, List<ProposedFileChange>) -> Unit,
    onRejectChanges: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by remember(initialPrompt) { mutableStateOf(initialPrompt.orEmpty()) }
    var fastStreamMode by remember { mutableStateOf(false) }
    var showHistoryMenu by remember { mutableStateOf(false) }
    var showModelMenu by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, streamingText) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        TopAppBar(
            title = {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = VikkuViolet, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Vikku AI Agent", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "${settings.aiModel} • ${if (settings.aiLanguage == AiLanguage.HINDI) "हिंदी (Hindi)" else "English"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                IconButton(onClick = onToggleLanguage) {
                    Icon(Icons.Default.Translate, contentDescription = "Switch English/Hindi", tint = VikkuCyan)
                }
                Box {
                    IconButton(onClick = { showHistoryMenu = true }) {
                        Icon(Icons.Default.History, contentDescription = "Chat history")
                    }
                    DropdownMenu(expanded = showHistoryMenu, onDismissRequest = { showHistoryMenu = false }) {
                        sessions.forEach { sess ->
                            DropdownMenuItem(
                                text = { Text(sess.title, maxLines = 1) },
                                onClick = {
                                    showHistoryMenu = false
                                    onSelectSession(sess.id)
                                }
                            )
                        }
                    }
                }
                IconButton(onClick = onNewChat) {
                    Icon(Icons.Default.AddComment, contentDescription = "New Chat")
                }
                IconButton(onClick = onClearChat) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = "Clear Chat")
                }
            }
        )

        // Context + Mode Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(
                label = "Project: ${activeProject?.name ?: "None"}",
                accent = VikkuBlue
            )
            Box {
                FilterChip(
                    selected = false,
                    onClick = { showModelMenu = true },
                    label = { Text(settings.aiModel, fontSize = 11.sp) }
                )
                DropdownMenu(expanded = showModelMenu, onDismissRequest = { showModelMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("gemini-3.8-flash (Free Tier Default)") },
                        onClick = { showModelMenu = false; onSelectModel("gemini-3.8-flash") }
                    )
                    DropdownMenuItem(
                        text = { Text("gemini-3.5-flash-lite (Ultra Fast Free)") },
                        onClick = { showModelMenu = false; onSelectModel("gemini-3.5-flash-lite") }
                    )
                }
            }
            FilterChip(
                selected = !fastStreamMode,
                onClick = { fastStreamMode = false },
                label = { Text("Agent + Tools", fontSize = 11.sp) }
            )
            FilterChip(
                selected = fastStreamMode,
                onClick = { fastStreamMode = true },
                label = { Text("Fast Stream", fontSize = 11.sp) }
            )
        }

        // Quick Developer Prompt Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val quickPrompts = listOf(
                "Explain Code" to "Explain ${activeFilePath ?: "the open project"} clearly.",
                "हिंदी में समझाएं" to "Explain ${activeFilePath ?: "this code"} in simple Hindi.",
                "Fix Errors" to "Inspect ${activeFilePath ?: "the project"} for bugs or errors and propose fixes.",
                "Refactor" to "Refactor ${activeFilePath ?: "the open file"} for cleaner structure and performance.",
                "Build Login+Dash" to "Create a professional responsive website with login, registration and dashboard inside this project.",
                "Project Audit" to "List all files, analyze the project architecture, and suggest improvements."
            )
            quickPrompts.forEach { (label, prompt) ->
                Surface(
                    onClick = { onSendPrompt(prompt, fastStreamMode) },
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                }
            }
        }

        // Error Banner (transparent quota/App Check surfacing)
        errorMessage?.let { err ->
            Surface(
                color = VikkuCoral.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, VikkuCoral),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = err,
                    color = VikkuCoral,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        // Chat Stream
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty() && streamingText.isBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Vikku AI • Project-Aware Coding Agent", style = MaterialTheme.typography.titleMedium, color = VikkuCyan)
                            Text(
                                "Ask me in English or Hindi to inspect files, explain code, debug errors, refactor modules, or build full multi-file features. All proposed file edits show a diff for your approval before applying.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                val isUser = msg.role == "user"
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(0.94f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (msg.toolLogs.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    msg.toolLogs.forEach { t ->
                                        StatusPill(label = t, accent = VikkuCyan)
                                    }
                                }
                            }
                            Text(
                                text = msg.content,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )

                            // Proposed File Changes Review & Diff Card
                            if (msg.proposedChanges.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, VikkuBlue.copy(alpha = 0.5f))
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Build, contentDescription = null, tint = VikkuAmber, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                "Proposed File Changes (${msg.proposedChanges.size})",
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                        }
                                        msg.proposedChanges.forEach { change ->
                                            val opColor = when (change.operation) {
                                                ChangeOperation.CREATE -> VikkuEmerald
                                                ChangeOperation.EDIT -> VikkuAmber
                                                ChangeOperation.DELETE -> VikkuCoral
                                            }
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    StatusPill(change.operation.name, opColor)
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(change.relativePath, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                                }
                                                if (change.description.isNotBlank()) {
                                                    Text(change.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                if (change.operation != ChangeOperation.DELETE) {
                                                    DiffPreviewBlock(change.oldContent, change.newContent)
                                                }
                                            }
                                        }

                                        when (msg.changesStatus) {
                                            "applied" -> StatusPill("Changes Applied to Workspace", VikkuEmerald)
                                            "rejected" -> StatusPill("Changes Rejected", VikkuCoral)
                                            else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(
                                                    onClick = { onApplyChanges(msg.id, msg.proposedChanges) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = VikkuEmerald),
                                                    modifier = Modifier.weight(1f).testTag("ai_apply_changes_btn")
                                                ) {
                                                    Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Approve & Apply")
                                                }
                                                OutlinedButton(
                                                    onClick = { onRejectChanges(msg.id) },
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(Icons.Default.Close, null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Reject")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isBusy) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(0.9f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = toolActivity?.let { "Running tool: $it" } ?: "Vikku AI is thinking...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = VikkuCyan
                                )
                            }
                            if (streamingText.isNotBlank()) {
                                Text(streamingText, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }

        // Input Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Describe code, bug, or feature (English/Hindi)...") },
                maxLines = 4,
                modifier = Modifier.weight(1f).testTag("ai_prompt_input")
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    val q = inputText.trim()
                    if (q.isNotEmpty()) {
                        onSendPrompt(q, fastStreamMode)
                        inputText = ""
                    }
                },
                enabled = !isBusy && inputText.isNotBlank(),
                modifier = Modifier.height(52.dp).testTag("ai_send_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send prompt")
            }
        }
    }
}
