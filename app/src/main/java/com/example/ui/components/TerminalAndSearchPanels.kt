package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ProjectSearchHit
import com.example.data.local.WorkspaceFileNode
import com.example.engine.LanguageRegistry
import com.example.engine.TerminalSession
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.VikkuCoral
import com.example.ui.theme.VikkuCyan

@Composable
fun IntegratedTerminalPanel(
    sessions: List<TerminalSession>,
    activeSessionId: String,
    fontSizeSp: Int,
    onSelectSession: (String) -> Unit,
    onAddSession: () -> Unit,
    onCloseSession: (String) -> Unit,
    onClearSession: () -> Unit,
    onRunCommand: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val active = sessions.firstOrNull { it.id == activeSessionId } ?: sessions.first()
    var commandText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(active.lines.size) {
        if (active.lines.isNotEmpty()) {
            listState.animateScrollToItem(active.lines.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
    ) {
        // Session bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                sessions.forEach { sess ->
                    val selected = sess.id == active.id
                    Surface(
                        onClick = { onSelectSession(sess.id) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = sess.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (sessions.size > 1) {
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close session",
                                    modifier = Modifier.size(14.dp).clickable { onCloseSession(sess.id) }
                                )
                            }
                        }
                    }
                }
                IconButton(onClick = onAddSession, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Add, contentDescription = "New terminal session", modifier = Modifier.size(18.dp))
                }
            }
            IconButton(
                onClick = {
                    val all = active.lines.joinToString("\n") { it.text }
                    clipboard.setText(AnnotatedString(all))
                },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Copy terminal output", modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = onClearSession, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.DeleteSweep, contentDescription = "Clear terminal", modifier = Modifier.size(18.dp))
            }
        }

        // Quick command chips + history
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("ls -la", "tree", "git status", "help").forEach { quick ->
                Surface(
                    onClick = { onRunCommand(quick) },
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        quick,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            active.history.takeLast(5).reversed().forEach { hist ->
                Surface(
                    onClick = { commandText = hist },
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Text(
                        "↑ $hist",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = VikkuCyan,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Output lines
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            items(active.lines) { line ->
                Text(
                    text = line.text,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = fontSizeSp.sp,
                    lineHeight = (fontSizeSp + 5).sp,
                    color = when {
                        line.isError -> VikkuCoral
                        line.isAccent -> VikkuCyan
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )
            }
        }

        // Compact Command input
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("$", fontFamily = JetBrainsMonoFontFamily, color = VikkuCyan, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(8.dp))
            androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f)) {
                if (commandText.isEmpty()) {
                    Text(
                        text = "Enter command (ls, sql SELECT 1, git status)...",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = commandText,
                    onValueChange = { commandText = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = fontSizeSp.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (commandText.isNotBlank()) {
                                onRunCommand(commandText)
                                commandText = ""
                            }
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            IconButton(
                onClick = {
                    if (commandText.isNotBlank()) {
                        onRunCommand(commandText)
                        commandText = ""
                    }
                },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Execute command", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun FileExplorerTreePanel(
    rootTree: WorkspaceFileNode?,
    activeFilePath: String?,
    onOpenFile: (String) -> Unit,
    onCreateFile: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onRename: (String, String) -> Unit,
    onCopy: (String, Boolean) -> Unit,
    onPaste: (String) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val expandedState = remember { mutableStateMapOf<String, Boolean>("" to true) }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("EXPLORER", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row {
                IconButton(onClick = { onCreateFile("") }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Add, contentDescription = "New File", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { onCreateFolder("") }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = "New Folder", modifier = Modifier.size(18.dp))
                }
            }
        }
        if (rootTree == null) {
            Text("No active workspace", modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(flattenVisibleTree(rootTree, expandedState, 0), key = { it.first.absolutePath }) { (node, depth) ->
                    FileTreeRow(
                        node = node,
                        depth = depth,
                        isExpanded = expandedState[node.relativePath] == true,
                        isSelected = node.relativePath == activeFilePath,
                        onToggleExpand = {
                            expandedState[node.relativePath] = !(expandedState[node.relativePath] == true)
                        },
                        onOpen = { onOpenFile(node.relativePath) },
                        onCreateFileIn = { onCreateFile(node.relativePath) },
                        onCreateFolderIn = { onCreateFolder(node.relativePath) },
                        onRename = { onRename(node.relativePath, node.name) },
                        onCopy = { cut -> onCopy(node.relativePath, cut) },
                        onPaste = { onPaste(if (node.isDirectory) node.relativePath else node.relativePath.substringBeforeLast('/', "")) },
                        onDelete = { onDelete(node.relativePath) }
                    )
                }
            }
        }
    }
}

private fun flattenVisibleTree(
    node: WorkspaceFileNode,
    expanded: Map<String, Boolean>,
    depth: Int
): List<Pair<WorkspaceFileNode, Int>> {
    val result = mutableListOf<Pair<WorkspaceFileNode, Int>>()
    if (node.relativePath.isNotEmpty()) {
        result.add(node to depth)
    }
    if (node.isDirectory && (node.relativePath.isEmpty() || expanded[node.relativePath] == true)) {
        val nextDepth = if (node.relativePath.isEmpty()) 0 else depth + 1
        node.children.forEach { child ->
            result.addAll(flattenVisibleTree(child, expanded, nextDepth))
        }
    }
    return result
}

@Composable
private fun FileTreeRow(
    node: WorkspaceFileNode,
    depth: Int,
    isExpanded: Boolean,
    isSelected: Boolean,
    onToggleExpand: () -> Unit,
    onOpen: () -> Unit,
    onCreateFileIn: () -> Unit,
    onCreateFolderIn: () -> Unit,
    onRename: () -> Unit,
    onCopy: (Boolean) -> Unit,
    onPaste: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val bg = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .clickable { if (node.isDirectory) onToggleExpand() else onOpen() }
            .padding(start = (10 + depth * 14).dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (node.isDirectory) {
            Icon(
                imageVector = if (isExpanded) Icons.Default.ExpandMore else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFFFBBF24))
        } else {
            val spec = LanguageRegistry.detectFromFileName(node.name)
            Icon(
                Icons.AutoMirrored.Filled.InsertDriveFile,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = spec.badgeColor
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = node.name,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Default.MoreVert, contentDescription = "File actions", modifier = Modifier.size(15.dp))
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            if (node.isDirectory) {
                DropdownMenuItem(text = { Text("New File Here") }, onClick = { menuOpen = false; onCreateFileIn() })
                DropdownMenuItem(text = { Text("New Folder Here") }, onClick = { menuOpen = false; onCreateFolderIn() })
                DropdownMenuItem(text = { Text("Paste Here") }, onClick = { menuOpen = false; onPaste() })
            }
            DropdownMenuItem(
                text = { Text("Rename") },
                leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, null) },
                onClick = { menuOpen = false; onRename() }
            )
            DropdownMenuItem(
                text = { Text("Copy") },
                leadingIcon = { Icon(Icons.Default.ContentCopy, null) },
                onClick = { menuOpen = false; onCopy(false) }
            )
            DropdownMenuItem(
                text = { Text("Cut / Move") },
                onClick = { menuOpen = false; onCopy(true) }
            )
            DropdownMenuItem(
                text = { Text("Move to Recycle Bin", color = VikkuCoral) },
                leadingIcon = { Icon(Icons.Default.Delete, null, tint = VikkuCoral) },
                onClick = { menuOpen = false; onDelete() }
            )
        }
    }
}

@Composable
fun ProjectSearchPanel(
    query: String,
    hits: List<ProjectSearchHit>,
    onSearch: (String) -> Unit,
    onOpenHit: (ProjectSearchHit) -> Unit,
    modifier: Modifier = Modifier
) {
    var input by remember(query) { mutableStateOf(query) }
    Column(modifier = modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = input,
            onValueChange = {
                input = it
                onSearch(it)
            },
            label = { Text("Search across project files") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(hits) { hit ->
                Surface(
                    onClick = { onOpenHit(hit) },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                        Text(
                            "${hit.relativePath}:${hit.lineNumber}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            hit.linePreview,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
