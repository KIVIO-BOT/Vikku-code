package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FormatAlignLeft
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Web
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.IdeSettings
import com.example.core.PreviewViewport
import com.example.core.ThemeMode
import com.example.data.local.ProjectEntity
import com.example.engine.ExecutionKind
import com.example.engine.TerminalSession
import com.example.ui.ConsoleLogEntry
import com.example.ui.EditorDiagnostic
import com.example.ui.IdeWorkspaceSummary
import com.example.ui.OpenEditorTab
import com.example.ui.RunOutputState
import com.example.ui.SearchUiState
import com.example.ui.components.CodeEditorWebView
import com.example.ui.components.FileExplorerTreePanel
import com.example.ui.components.IntegratedTerminalPanel
import com.example.ui.components.LiveWebsitePreviewWebView
import com.example.ui.components.ProjectSearchPanel
import com.example.ui.components.QuickSymbolAccessoryBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.VikkuAmber
import com.example.ui.theme.VikkuBlue
import com.example.ui.theme.VikkuCoral
import com.example.ui.theme.VikkuCyan
import com.example.ui.theme.VikkuEmerald
import com.example.ui.theme.VikkuViolet
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceIdeScreen(
    initialBottomTab: String?,
    activeProject: ProjectEntity?,
    workspaceSummary: IdeWorkspaceSummary,
    openTabs: List<OpenEditorTab>,
    activeTab: OpenEditorTab?,
    cursorPos: Pair<Int, Int>,
    diagnostics: List<EditorDiagnostic>,
    runOutput: RunOutputState,
    terminalSessions: List<TerminalSession>,
    activeTerminalId: String,
    searchState: SearchUiState,
    settings: IdeSettings,
    isDesktopMode: Boolean,
    pendingJsCommand: Pair<Long, String>?,
    onBack: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onOpenFile: (String) -> Unit,
    onContentChanged: (String) -> Unit,
    onCursorChanged: (Int, Int) -> Unit,
    onDiagnosticsChanged: (String) -> Unit,
    onSave: () -> Unit,
    onFormat: () -> Unit,
    onRunProject: () -> Unit,
    onEditorCommand: (String) -> Unit,
    onToggleFavoriteFile: () -> Unit,
    onCreateFile: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameItem: (String, String) -> Unit,
    onCopyItem: (String, Boolean) -> Unit,
    onPasteItem: (String) -> Unit,
    onDeleteItem: (String) -> Unit,
    onSearchProject: (String) -> Unit,
    onConsoleLog: (String, String) -> Unit,
    onClearConsole: () -> Unit,
    onTogglePreviewViewport: () -> Unit,
    onSelectTerminal: (String) -> Unit,
    onAddTerminal: () -> Unit,
    onCloseTerminal: (String) -> Unit,
    onClearTerminal: () -> Unit,
    onRunTerminalCommand: (String) -> Unit,
    onAskVikkuAi: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    // Bottom / secondary mode for Mobile or Desktop panels
    var mobileMode by remember { mutableIntStateOf(0) } // 0: Editor, 1: Preview, 2: Terminal, 3: Console/SQL
    var desktopShowLeft by remember { mutableStateOf(true) }
    var desktopLeftTab by remember { mutableIntStateOf(0) } // 0: Files, 1: Search
    var desktopShowRight by remember { mutableStateOf(true) }
    var desktopShowBottom by remember { mutableStateOf(true) }
    var desktopBottomTab by remember { mutableIntStateOf(0) } // 0: Terminal, 1: Console, 2: Problems
    var showMobileDrawer by remember { mutableStateOf(false) }
    var showFindBar by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }

    // File CRUD dialogs
    var createFileParent by remember { mutableStateOf<String?>(null) }
    var createFolderParent by remember { mutableStateOf<String?>(null) }
    var renameTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var dialogText by remember { mutableStateOf("") }

    LaunchedEffect(initialBottomTab) {
        when (initialBottomTab) {
            "terminal" -> {
                mobileMode = 2
                desktopShowBottom = true
                desktopBottomTab = 0
            }
            "preview" -> {
                mobileMode = 1
                desktopShowRight = true
            }
        }
    }

    var lastSeenRunSequence by remember { mutableIntStateOf(runOutput.runSequence) }
    LaunchedEffect(runOutput.runSequence) {
        if (runOutput.runSequence > lastSeenRunSequence) {
            lastSeenRunSequence = runOutput.runSequence
            val isWebOutput = runOutput.lastExecutionKind == ExecutionKind.WEB_PREVIEW ||
                runOutput.lastExecutionKind == ExecutionKind.MARKDOWN_PREVIEW
            if (!isDesktopMode) {
                mobileMode = if (isWebOutput) 1 else 3
            } else {
                if (isWebOutput) {
                    desktopShowRight = true
                } else {
                    desktopShowBottom = true
                    desktopBottomTab = 1
                }
            }
        }
    }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // IDE Top Toolbar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("ide_back_btn")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Home")
                }
                IconButton(
                    onClick = {
                        if (isDesktopMode) desktopShowLeft = !desktopShowLeft else showMobileDrawer = true
                    },
                    modifier = Modifier.testTag("ide_explorer_btn")
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = "Toggle Explorer", tint = VikkuAmber)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeProject?.name ?: "Vikku Code",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeTab?.relativePath ?: "No file selected",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { showFindBar = !showFindBar }) {
                    Icon(Icons.Default.Search, contentDescription = "Find and Replace")
                }
                IconButton(onClick = onFormat) {
                    Icon(Icons.Default.FormatAlignLeft, contentDescription = "Format Code")
                }
                IconButton(onClick = onSave) {
                    Icon(Icons.Default.Save, contentDescription = "Save File")
                }
                IconButton(
                    onClick = { onAskVikkuAi("Analyze and help with ${activeTab?.fileName ?: "this project"}") },
                    modifier = Modifier.testTag("ide_ai_btn")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = "Ask Vikku AI", tint = VikkuViolet)
                }
                IconButton(
                    onClick = onToggleDesktopMode,
                    modifier = Modifier.testTag("ide_desktop_mode_btn")
                ) {
                    Icon(
                        imageVector = if (isDesktopMode) Icons.Default.Smartphone else Icons.Default.DesktopWindows,
                        contentDescription = "Switch Desktop/Mobile Mode",
                        tint = VikkuCyan
                    )
                }
                Surface(
                    onClick = onRunProject,
                    shape = RoundedCornerShape(10.dp),
                    color = VikkuEmerald.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, VikkuEmerald.copy(alpha = 0.6f)),
                    modifier = Modifier.padding(end = 4.dp).testTag("ide_run_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Run", tint = VikkuEmerald, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Run", style = MaterialTheme.typography.labelLarge, color = VikkuEmerald)
                    }
                }
            }
        }

        if (runOutput.isRunning) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        // Find & Replace Bar
        if (showFindBar) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 3.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = findQuery,
                        onValueChange = { findQuery = it },
                        label = { Text("Find", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = replaceQuery,
                        onValueChange = { replaceQuery = it },
                        label = { Text("Replace", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { onEditorCommand("VikkuEditor.findNext(${JSONObject.quote(findQuery)})") }) {
                        Text("Next")
                    }
                    TextButton(onClick = {
                        onEditorCommand("VikkuEditor.replaceAll(${JSONObject.quote(findQuery)}, ${JSONObject.quote(replaceQuery)})")
                    }) {
                        Text("All")
                    }
                }
            }
        }

        if (isDesktopMode) {
            // DESKTOP CODING MODE: Left Sidebar + Center Editor + Right Preview + Bottom Terminal/Console
            Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Row(modifier = Modifier.weight(if (desktopShowBottom) 0.64f else 1f).fillMaxWidth()) {
                    // Left Sidebar
                    if (desktopShowLeft) {
                        Column(
                            modifier = Modifier
                                .width(230.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        ) {
                            TabRow(selectedTabIndex = desktopLeftTab) {
                                Tab(selected = desktopLeftTab == 0, onClick = { desktopLeftTab = 0 }, text = { Text("Files", fontSize = 11.sp) })
                                Tab(selected = desktopLeftTab == 1, onClick = { desktopLeftTab = 1 }, text = { Text("Search", fontSize = 11.sp) })
                            }
                            if (desktopLeftTab == 0) {
                                FileExplorerTreePanel(
                                    rootTree = workspaceSummary.rootTree,
                                    activeFilePath = activeTab?.relativePath,
                                    onOpenFile = onOpenFile,
                                    onCreateFile = { parent -> dialogText = ""; createFileParent = parent },
                                    onCreateFolder = { parent -> dialogText = ""; createFolderParent = parent },
                                    onRename = { rel, cur -> dialogText = cur; renameTarget = rel to cur },
                                    onCopy = onCopyItem,
                                    onPaste = onPasteItem,
                                    onDelete = onDeleteItem
                                )
                            } else {
                                ProjectSearchPanel(
                                    query = searchState.query,
                                    hits = searchState.hits,
                                    onSearch = onSearchProject,
                                    onOpenHit = { onOpenFile(it.relativePath) }
                                )
                            }
                        }
                        VerticalDivider()
                    }

                    // Center Editor Area
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        EditorTabsBar(
                            openTabs = openTabs,
                            activeTab = activeTab,
                            onSelectTab = onSelectTab,
                            onCloseTab = onCloseTab,
                            onToggleFavorite = onToggleFavoriteFile
                        )
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            EditorMainHost(
                                activeTab = activeTab,
                                settings = settings,
                                pendingJsCommand = pendingJsCommand,
                                onContentChanged = onContentChanged,
                                onCursorChanged = onCursorChanged,
                                onDiagnosticsChanged = onDiagnosticsChanged,
                                onSave = onSave
                            )
                        }
                        if (settings.showQuickKeysBar && activeTab != null) {
                            QuickSymbolAccessoryBar(
                                onInsertSnippet = { snip -> onEditorCommand("VikkuEditor.insertText(${JSONObject.quote(snip)})") },
                                onUndo = { onEditorCommand("VikkuEditor.undo()") },
                                onRedo = { onEditorCommand("VikkuEditor.redo()") },
                                onComment = {
                                    val prefix = activeTab.language.lineComment.substringBefore(' ').ifBlank { "//" }
                                    onEditorCommand("VikkuEditor.toggleComment(${JSONObject.quote(prefix)})")
                                },
                                onDuplicate = { onEditorCommand("VikkuEditor.duplicateLine()") }
                            )
                        }
                    }

                    // Right Preview / Output Panel
                    if (desktopShowRight) {
                        VerticalDivider()
                        Box(
                            modifier = Modifier
                                .weight(0.75f)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.surface)
                        ) {
                            PreviewAndOutputPane(
                                runOutput = runOutput,
                                settings = settings,
                                onRun = onRunProject,
                                onToggleViewport = onTogglePreviewViewport,
                                onConsoleLog = onConsoleLog,
                                onAskAiFix = onAskVikkuAi
                            )
                        }
                    }
                }

                // Bottom Terminal / Console / Problems Panel
                if (desktopShowBottom) {
                    HorizontalDivider()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.36f)
                            .heightIn(min = 110.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                BottomPanelChip("Terminal", desktopBottomTab == 0) { desktopBottomTab = 0 }
                                BottomPanelChip("Console (${runOutput.consoleLogs.size})", desktopBottomTab == 1) { desktopBottomTab = 1 }
                                BottomPanelChip("Problems (${diagnostics.size})", desktopBottomTab == 2) { desktopBottomTab = 2 }
                            }
                            Row {
                                TextButton(onClick = { desktopShowRight = !desktopShowRight }) {
                                    Text(if (desktopShowRight) "Hide Preview" else "Show Preview", fontSize = 11.sp)
                                }
                                IconButton(onClick = { desktopShowBottom = false }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = "Close bottom panel", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        when (desktopBottomTab) {
                            0 -> IntegratedTerminalPanel(
                                sessions = terminalSessions,
                                activeSessionId = activeTerminalId,
                                fontSizeSp = settings.terminalFontSize,
                                onSelectSession = onSelectTerminal,
                                onAddSession = onAddTerminal,
                                onCloseSession = onCloseTerminal,
                                onClearSession = onClearTerminal,
                                onRunCommand = onRunTerminalCommand
                            )
                            1 -> ConsoleAndSqlPane(runOutput, onClearConsole, onAskVikkuAi)
                            else -> ProblemsPane(diagnostics, onAskVikkuAi)
                        }
                    }
                }
            }
        } else {
            // NORMAL MOBILE MODE: Clean full-width tabs + quick bottom workspace mode switcher
            EditorTabsBar(
                openTabs = openTabs,
                activeTab = activeTab,
                onSelectTab = onSelectTab,
                onCloseTab = onCloseTab,
                onToggleFavorite = onToggleFavoriteFile
            )

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (mobileMode) {
                    0 -> Column(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            EditorMainHost(
                                activeTab = activeTab,
                                settings = settings,
                                pendingJsCommand = pendingJsCommand,
                                onContentChanged = onContentChanged,
                                onCursorChanged = onCursorChanged,
                                onDiagnosticsChanged = onDiagnosticsChanged,
                                onSave = onSave
                            )
                        }
                        if (settings.showQuickKeysBar && activeTab != null) {
                            QuickSymbolAccessoryBar(
                                onInsertSnippet = { snip -> onEditorCommand("VikkuEditor.insertText(${JSONObject.quote(snip)})") },
                                onUndo = { onEditorCommand("VikkuEditor.undo()") },
                                onRedo = { onEditorCommand("VikkuEditor.redo()") },
                                onComment = {
                                    val prefix = activeTab.language.lineComment.substringBefore(' ').ifBlank { "//" }
                                    onEditorCommand("VikkuEditor.toggleComment(${JSONObject.quote(prefix)})")
                                },
                                onDuplicate = { onEditorCommand("VikkuEditor.duplicateLine()") }
                            )
                        }
                    }
                    1 -> PreviewAndOutputPane(
                        runOutput = runOutput,
                        settings = settings,
                        onRun = onRunProject,
                        onToggleViewport = onTogglePreviewViewport,
                        onConsoleLog = onConsoleLog,
                        onAskAiFix = onAskVikkuAi
                    )
                    2 -> IntegratedTerminalPanel(
                        sessions = terminalSessions,
                        activeSessionId = activeTerminalId,
                        fontSizeSp = settings.terminalFontSize,
                        onSelectSession = onSelectTerminal,
                        onAddSession = onAddTerminal,
                        onCloseSession = onCloseTerminal,
                        onClearSession = onClearTerminal,
                        onRunCommand = onRunTerminalCommand
                    )
                    else -> ConsoleAndSqlPane(runOutput, onClearConsole, onAskVikkuAi)
                }
            }

            // Mobile Mode Bottom Switcher
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 4.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    MobileTabButton("Editor", Icons.Default.Code, mobileMode == 0) { mobileMode = 0 }
                    MobileTabButton("Preview", Icons.Default.Web, mobileMode == 1) {
                        mobileMode = 1
                        if (runOutput.previewHtml.isBlank()) onRunProject()
                    }
                    MobileTabButton("Terminal", Icons.Default.Terminal, mobileMode == 2) { mobileMode = 2 }
                    MobileTabButton("Console (${runOutput.consoleLogs.size})", Icons.Default.PlayArrow, mobileMode == 3) { mobileMode = 3 }
                }
            }
        }

        // VS Code Status Bar
        Surface(color = VikkuBlue) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${activeProject?.githubBranch ?: "local"} • ${activeTab?.language?.displayName ?: "Idle"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (isDesktopMode && !desktopShowBottom) {
                        Text(
                            "Show Terminal",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.clickable { desktopShowBottom = true }
                        )
                    }
                    Text(
                        text = "Ln ${cursorPos.first}, Col ${cursorPos.second} • ${diagnostics.size} err",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
        }
    }

    // Mobile Explorer & Search Bottom Sheet
    if (showMobileDrawer) {
        ModalBottomSheet(onDismissRequest = { showMobileDrawer = false }) {
            var sheetTab by remember { mutableIntStateOf(0) }
            Column(modifier = Modifier.fillMaxWidth().height(460.dp)) {
                TabRow(selectedTabIndex = sheetTab) {
                    Tab(selected = sheetTab == 0, onClick = { sheetTab = 0 }, text = { Text("Files") })
                    Tab(selected = sheetTab == 1, onClick = { sheetTab = 1 }, text = { Text("Search Project") })
                }
                if (sheetTab == 0) {
                    FileExplorerTreePanel(
                        rootTree = workspaceSummary.rootTree,
                        activeFilePath = activeTab?.relativePath,
                        onOpenFile = {
                            onOpenFile(it)
                            showMobileDrawer = false
                        },
                        onCreateFile = { parent -> dialogText = ""; createFileParent = parent },
                        onCreateFolder = { parent -> dialogText = ""; createFolderParent = parent },
                        onRename = { rel, cur -> dialogText = cur; renameTarget = rel to cur },
                        onCopy = onCopyItem,
                        onPaste = onPasteItem,
                        onDelete = onDeleteItem
                    )
                } else {
                    ProjectSearchPanel(
                        query = searchState.query,
                        hits = searchState.hits,
                        onSearch = onSearchProject,
                        onOpenHit = {
                            onOpenFile(it.relativePath)
                            showMobileDrawer = false
                        }
                    )
                }
            }
        }
    }

    // File / Folder CRUD Dialogs
    createFileParent?.let { parent ->
        AlertDialog(
            onDismissRequest = { createFileParent = null },
            title = { Text("New File") },
            text = {
                OutlinedTextField(
                    value = dialogText,
                    onValueChange = { dialogText = it },
                    label = { Text("File name (e.g. app.js, page.html)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val path = if (parent.isBlank()) dialogText.trim() else "$parent/${dialogText.trim()}"
                    if (path.isNotBlank()) onCreateFile(path)
                    createFileParent = null
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { createFileParent = null }) { Text("Cancel") } }
        )
    }

    createFolderParent?.let { parent ->
        AlertDialog(
            onDismissRequest = { createFolderParent = null },
            title = { Text("New Folder") },
            text = {
                OutlinedTextField(
                    value = dialogText,
                    onValueChange = { dialogText = it },
                    label = { Text("Folder name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val path = if (parent.isBlank()) dialogText.trim() else "$parent/${dialogText.trim()}"
                    if (path.isNotBlank()) onCreateFolder(path)
                    createFolderParent = null
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { createFolderParent = null }) { Text("Cancel") } }
        )
    }

    renameTarget?.let { (relPath, _) ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename") },
            text = {
                OutlinedTextField(
                    value = dialogText,
                    onValueChange = { dialogText = it },
                    label = { Text("New name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (dialogText.isNotBlank()) onRenameItem(relPath, dialogText.trim())
                    renameTarget = null
                }) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun EditorTabsBar(
    openTabs: List<OpenEditorTab>,
    activeTab: OpenEditorTab?,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onToggleFavorite: () -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            openTabs.forEach { tab ->
                val selected = tab.relativePath == activeTab?.relativePath
                Surface(
                    onClick = { onSelectTab(tab.relativePath) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = (if (tab.isDirty) "● " else "") + tab.fileName,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Close ${tab.fileName}",
                            modifier = Modifier.size(14.dp).clickable { onCloseTab(tab.relativePath) }
                        )
                    }
                }
            }
            if (activeTab != null) {
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Star, contentDescription = "Star file", tint = VikkuAmber, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun EditorMainHost(
    activeTab: OpenEditorTab?,
    settings: IdeSettings,
    pendingJsCommand: Pair<Long, String>?,
    onContentChanged: (String) -> Unit,
    onCursorChanged: (Int, Int) -> Unit,
    onDiagnosticsChanged: (String) -> Unit,
    onSave: () -> Unit
) {
    if (activeTab == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(48.dp), tint = VikkuBlue)
                Spacer(Modifier.height(8.dp))
                Text("Open a file from Explorer to start coding", style = MaterialTheme.typography.bodyMedium)
            }
        }
    } else {
        CodeEditorWebView(
            documentKey = activeTab.relativePath,
            initialContent = activeTab.content,
            languageMode = activeTab.language.editorMode,
            settings = settings,
            isDarkTheme = settings.themeMode != ThemeMode.LIGHT,
            pendingJsCommand = pendingJsCommand,
            onContentChanged = onContentChanged,
            onCursorChanged = onCursorChanged,
            onDiagnosticsChanged = onDiagnosticsChanged,
            onSaveShortcut = onSave,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun PreviewAndOutputPane(
    runOutput: RunOutputState,
    settings: IdeSettings,
    onRun: () -> Unit,
    onToggleViewport: () -> Unit,
    onConsoleLog: (String, String) -> Unit,
    onAskAiFix: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = runOutput.modeLabel.ifBlank { "Live Website Preview" },
                style = MaterialTheme.typography.labelMedium,
                color = VikkuCyan
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleViewport, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = if (settings.previewViewport == PreviewViewport.DESKTOP)
                            Icons.Default.DesktopWindows else Icons.Default.PhoneAndroid,
                        contentDescription = "Toggle Mobile/Desktop Preview",
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onRun, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh Preview", modifier = Modifier.size(18.dp))
                }
            }
        }
        if (runOutput.sqlResult != null || (runOutput.previewHtml.isBlank() && runOutput.consoleLogs.isNotEmpty())) {
            ConsoleAndSqlPane(runOutput = runOutput, onClear = {}, onAskAiFix = onAskAiFix)
        } else if (runOutput.previewHtml.isNotBlank()) {
            LiveWebsitePreviewWebView(
                htmlContent = runOutput.previewHtml,
                version = runOutput.previewVersion,
                onConsoleLog = onConsoleLog,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        } else {
            Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Tap Run to launch live website preview, JS console, or SQLite output.", style = MaterialTheme.typography.bodySmall)
                    Button(onClick = onRun) { Text("Run Now") }
                }
            }
        }
    }
}

@Composable
private fun ConsoleAndSqlPane(
    runOutput: RunOutputState,
    onClear: () -> Unit,
    onAskAiFix: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        runOutput.runtimeNotice?.let { notice ->
            item { StatusPill(notice, VikkuAmber) }
        }
        runOutput.sqlResult?.let { sql ->
            item {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, if (sql.error != null) VikkuCoral else VikkuEmerald)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                        Text(sql.error ?: sql.message, style = MaterialTheme.typography.labelMedium, color = if (sql.error != null) VikkuCoral else VikkuEmerald)
                        if (sql.columns.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(sql.columns.joinToString(" | "), fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = VikkuCyan)
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            sql.rows.forEach { row ->
                                Text(row.joinToString(" | "), fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
        items(runOutput.consoleLogs) { entry ->
            ConsoleRow(entry, onAskAiFix)
        }
    }
}

@Composable
private fun ConsoleRow(entry: ConsoleLogEntry, onAskAiFix: (String) -> Unit) {
    val color = when (entry.level) {
        "ERROR" -> VikkuCoral
        "WARN" -> VikkuAmber
        "INFO" -> VikkuCyan
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "[${entry.level}] ${entry.message}",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 12.sp,
            color = color,
            modifier = Modifier.weight(1f)
        )
        if (entry.level == "ERROR") {
            TextButton(onClick = { onAskAiFix("Fix this runtime error: ${entry.message}") }) {
                Text("AI Fix", fontSize = 11.sp, color = VikkuViolet)
            }
        }
    }
}

@Composable
private fun ProblemsPane(diagnostics: List<EditorDiagnostic>, onAskAiFix: (String) -> Unit) {
    if (diagnostics.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Text("No syntax problems detected in active file.", style = MaterialTheme.typography.bodySmall, color = VikkuEmerald)
        }
    } else {
        LazyColumn(modifier = Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(diagnostics) { d ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Line ${d.line}: ${d.message}", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = VikkuCoral, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onAskAiFix("Fix syntax error at line ${d.line}: ${d.message}") }) {
                        Text("Fix with AI", fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomPanelChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) VikkuCyan else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
    )
}

@Composable
private fun MobileTabButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
