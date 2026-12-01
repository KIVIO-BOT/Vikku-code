package com.example.ui

import android.app.Application
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiAgentEvent
import com.example.ai.ChangeOperation
import com.example.ai.ProposedFileChange
import com.example.ai.VikkuAiEngine
import com.example.core.AiLanguage
import com.example.core.IdeSettings
import com.example.core.LayoutMode
import com.example.core.PreviewViewport
import com.example.core.SecureTokenStore
import com.example.core.SettingsDataStore
import com.example.core.ThemeMode
import com.example.data.local.AiMessageEntity
import com.example.data.local.AiSessionEntity
import com.example.data.local.BuildRecordEntity
import com.example.data.local.DownloadEntry
import com.example.data.local.FileRecordEntity
import com.example.data.local.IdeDatabase
import com.example.data.local.ProjectEntity
import com.example.data.local.RecycleBinEntity
import com.example.data.local.WorkspaceManager
import com.example.data.remote.CloudRunnerService
import com.example.data.remote.GitHubRepoDto
import com.example.data.remote.GitHubRepository
import com.example.engine.ApkBuildConfig
import com.example.engine.ApkProjectGenerator
import com.example.engine.CodeFormatter
import com.example.engine.ExecutionKind
import com.example.engine.LanguageRegistry
import com.example.engine.LocalRuntimeEngine
import com.example.engine.TerminalEngine
import com.example.engine.TerminalSession
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class IdeViewModel(application: Application) : AndroidViewModel(application) {

    private val db = IdeDatabase.getInstance(application)
    private val dao = db.ideDao()
    val settingsStore = SettingsDataStore(application)
    private val tokenStore = SecureTokenStore(application)
    val workspace = WorkspaceManager(application, dao)
    val gitHubRepo = GitHubRepository(tokenStore, workspace, dao)
    private val cloudRunner = CloudRunnerService()
    private val terminalEngine = TerminalEngine(workspace, gitHubRepo)
    private val aiEngine = VikkuAiEngine(workspace)

    val settings: StateFlow<IdeSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), IdeSettings())

    val projects: StateFlow<List<ProjectEntity>> = dao.observeProjects()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteFiles: StateFlow<List<FileRecordEntity>> = dao.observeFavoriteFiles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentFiles: StateFlow<List<FileRecordEntity>> = dao.observeRecentFiles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recycleBin: StateFlow<List<RecycleBinEntity>> = dao.observeRecycleBin()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val buildHistory: StateFlow<List<BuildRecordEntity>> = dao.observeBuildHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val aiSessions: StateFlow<List<AiSessionEntity>> = dao.observeAiSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeProject = MutableStateFlow<ProjectEntity?>(null)
    val activeProject: StateFlow<ProjectEntity?> = _activeProject.asStateFlow()

    private val _workspaceSummary = MutableStateFlow(IdeWorkspaceSummary())
    val workspaceSummary: StateFlow<IdeWorkspaceSummary> = _workspaceSummary.asStateFlow()

    private val _openTabs = MutableStateFlow<List<OpenEditorTab>>(emptyList())
    val openTabs: StateFlow<List<OpenEditorTab>> = _openTabs.asStateFlow()

    private val _activeTabPath = MutableStateFlow<String?>(null)
    val activeTabPath: StateFlow<String?> = _activeTabPath.asStateFlow()

    val activeTab: StateFlow<OpenEditorTab?> = combine(_openTabs, _activeTabPath) { tabs, path ->
        tabs.firstOrNull { it.relativePath == path } ?: tabs.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _diagnostics = MutableStateFlow<List<EditorDiagnostic>>(emptyList())
    val diagnostics: StateFlow<List<EditorDiagnostic>> = _diagnostics.asStateFlow()

    private val _cursorPos = MutableStateFlow(1 to 1)
    val cursorPos: StateFlow<Pair<Int, Int>> = _cursorPos.asStateFlow()

    private val _runOutput = MutableStateFlow(RunOutputState())
    val runOutput: StateFlow<RunOutputState> = _runOutput.asStateFlow()

    private val _terminalSessions = MutableStateFlow(
        listOf(TerminalSession(id = "term-1", title = "Terminal 1"))
    )
    val terminalSessions: StateFlow<List<TerminalSession>> = _terminalSessions.asStateFlow()

    private val _activeTerminalId = MutableStateFlow("term-1")
    val activeTerminalId: StateFlow<String> = _activeTerminalId.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _downloads = MutableStateFlow<List<DownloadEntry>>(emptyList())
    val downloads: StateFlow<List<DownloadEntry>> = _downloads.asStateFlow()

    private val _gitState = MutableStateFlow(
        GitUiState(
            isSignedIn = gitHubRepo.isSignedIn(),
            username = gitHubRepo.currentUsername()
        )
    )
    val gitState: StateFlow<GitUiState> = _gitState.asStateFlow()

    private val _activeAiSessionId = MutableStateFlow<String?>(null)
    val activeAiSessionId: StateFlow<String?> = _activeAiSessionId.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val aiMessages: StateFlow<List<AiUiMessage>> = _activeAiSessionId.flatMapLatest { sid ->
        if (sid == null) flowOf(emptyList())
        else dao.observeAiMessages(sid).map { list -> list.map { it.toUiMessage() } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _aiStreamingText = MutableStateFlow("")
    val aiStreamingText: StateFlow<String> = _aiStreamingText.asStateFlow()

    private val _aiToolActivity = MutableStateFlow<String?>(null)
    val aiToolActivity: StateFlow<String?> = _aiToolActivity.asStateFlow()

    private val _isAiBusy = MutableStateFlow(false)
    val isAiBusy: StateFlow<Boolean> = _isAiBusy.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

    private val _devToolsState = MutableStateFlow(DevToolsState())
    val devToolsState: StateFlow<DevToolsState> = _devToolsState.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _editorCommand = MutableStateFlow<Pair<Long, String>?>(null)
    val editorCommand: StateFlow<Pair<Long, String>?> = _editorCommand.asStateFlow()

    private var autoSaveJob: Job? = null
    private var clipboardFilePath: Pair<String, Boolean>? = null // relativePath to isCut

    init {
        viewModelScope.launch {
            val starter = workspace.ensureStarterProjects()
            openProjectInternal(starter)
            refreshDownloads()
            ensureAiSession()
            if (gitHubRepo.isSignedIn()) {
                refreshGitHubRepos()
            }
        }
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun showBanner(msg: String) {
        _bannerMessage.value = msg
    }

    // --- Project & Workspace ---

    private suspend fun openProjectInternal(
        project: ProjectEntity,
        targetFileRelPath: String? = null
    ) {
        val updated = project.copy(lastOpenedAt = System.currentTimeMillis())
        dao.upsertProject(updated)
        _activeProject.value = updated
        _openTabs.value = emptyList()
        _activeTabPath.value = null

        val tree = workspace.getFileTree(updated)
        val flat = workspace.listFlatFiles(updated)
        _workspaceSummary.value = IdeWorkspaceSummary(tree, flat)

        val st = gitHubRepo.computeLocalStatus(updated)
        _gitState.update { it.copy(localStatus = st) }

        val entry = targetFileRelPath?.takeIf { flat.contains(it) || File(updated.rootPath, it).exists() }
            ?: flat.firstOrNull { it.equals("index.html", true) }
            ?: flat.firstOrNull { !it.startsWith(".") }
        if (entry != null) {
            openFileInternal(updated, entry)
        }
    }

    private suspend fun openFileInternal(project: ProjectEntity, relativePath: String) {
        val existing = _openTabs.value.firstOrNull { it.relativePath == relativePath }
        if (existing != null) {
            _activeTabPath.value = existing.relativePath
            return
        }
        runCatching {
            val content = workspace.readFile(project, relativePath)
            val abs = File(project.rootPath, relativePath).absolutePath
            val name = relativePath.substringAfterLast('/')
            val tab = OpenEditorTab(
                relativePath = relativePath,
                absolutePath = abs,
                fileName = name,
                content = content,
                savedContent = content,
                language = LanguageRegistry.detectFromFileName(name)
            )
            _openTabs.update { it + tab }
            _activeTabPath.value = relativePath
            workspace.recordFileOpened(project.id, abs, relativePath, name)
        }.onFailure {
            showBanner("Unable to open $relativePath: ${it.message}")
        }
    }

    fun openProject(project: ProjectEntity) {
        viewModelScope.launch {
            openProjectInternal(project)
        }
    }

    fun refreshFileTree() {
        val project = _activeProject.value ?: return
        viewModelScope.launch {
            val tree = workspace.getFileTree(project)
            val flat = workspace.listFlatFiles(project)
            _workspaceSummary.value = IdeWorkspaceSummary(tree, flat)
        }
    }

    fun createProjectFromTemplate(name: String, templateId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val proj = workspace.createProjectFromTemplate(name, templateId)
            openProjectInternal(proj)
            showBanner("Created project '${proj.name}'")
            onDone()
        }
    }

    fun deleteProject(project: ProjectEntity) {
        viewModelScope.launch {
            workspace.deleteProject(project)
            if (_activeProject.value?.id == project.id) {
                val remaining = projects.value.firstOrNull { it.id != project.id }
                    ?: workspace.ensureStarterProjects()
                openProjectInternal(remaining)
            }
            showBanner("Deleted project '${project.name}'")
        }
    }

    fun toggleProjectFavorite(project: ProjectEntity) {
        viewModelScope.launch {
            val updated = project.copy(isFavorite = !project.isFavorite)
            dao.upsertProject(updated)
            if (_activeProject.value?.id == project.id) _activeProject.value = updated
        }
    }

    // --- Editor Tabs & File Operations ---

    fun openFile(relativePath: String) {
        val project = _activeProject.value ?: return
        viewModelScope.launch {
            openFileInternal(project, relativePath)
        }
    }

    fun openAbsoluteFile(record: FileRecordEntity) {
        viewModelScope.launch {
            val proj = dao.getProjectById(record.projectId)
            if (proj != null && _activeProject.value?.id != proj.id) {
                openProjectInternal(proj, targetFileRelPath = record.relativePath)
            } else {
                val active = _activeProject.value ?: return@launch
                openFileInternal(active, record.relativePath)
            }
        }
    }

    fun openExampleSnippet(fileName: String, code: String) {
        val project = _activeProject.value ?: return
        viewModelScope.launch {
            workspace.writeFile(project, "examples/$fileName", code)
            refreshFileTree()
            openFileInternal(project, "examples/$fileName")
        }
    }

    fun selectTab(relativePath: String) {
        _activeTabPath.value = relativePath
    }

    fun closeTab(relativePath: String) {
        _openTabs.update { tabs ->
            val filtered = tabs.filterNot { it.relativePath == relativePath }
            if (_activeTabPath.value == relativePath) {
                _activeTabPath.value = filtered.lastOrNull()?.relativePath
            }
            filtered
        }
    }

    fun updateActiveEditorContent(newContent: String) {
        val path = _activeTabPath.value ?: return
        _openTabs.update { tabs ->
            tabs.map { if (it.relativePath == path) it.copy(content = newContent) else it }
        }
        if (settings.value.autoSave) {
            autoSaveJob?.cancel()
            autoSaveJob = viewModelScope.launch {
                delay(700)
                saveTab(path)
                if (settings.value.previewAutoRefresh && _runOutput.value.previewHtml.isNotBlank()) {
                    runActiveProject(silent = true)
                }
            }
        }
    }

    fun saveActiveTab() {
        val path = _activeTabPath.value ?: return
        viewModelScope.launch {
            saveTab(path)
            showBanner("Saved $path")
        }
    }

    private suspend fun saveTab(relativePath: String) {
        val project = _activeProject.value ?: return
        val tab = _openTabs.value.firstOrNull { it.relativePath == relativePath } ?: return
        if (!tab.isDirty) return
        workspace.writeFile(project, relativePath, tab.content)
        _openTabs.update { tabs ->
            tabs.map { if (it.relativePath == relativePath) it.copy(savedContent = tab.content) else it }
        }
        refreshGitStatus()
    }

    fun createFile(relativePath: String, initialContent: String = "") {
        val project = _activeProject.value ?: return
        viewModelScope.launch {
            runCatching {
                workspace.writeFile(project, relativePath, initialContent)
                refreshFileTree()
                openFile(relativePath)
            }.onFailure { showBanner("Create file failed: ${it.message}") }
        }
    }

    fun createFolder(relativePath: String) {
        val project = _activeProject.value ?: return
        viewModelScope.launch {
            runCatching {
                workspace.createFolder(project, relativePath)
                refreshFileTree()
            }.onFailure { showBanner("Create folder failed: ${it.message}") }
        }
    }

    fun renameItem(relativePath: String, newName: String) {
        val project = _activeProject.value ?: return
        viewModelScope.launch {
            runCatching {
                workspace.renameFileOrFolder(project, relativePath, newName)
                closeTab(relativePath)
                refreshFileTree()
                showBanner("Renamed to $newName")
            }.onFailure { showBanner("Rename failed: ${it.message}") }
        }
    }

    fun copyForPaste(relativePath: String, cut: Boolean) {
        clipboardFilePath = relativePath to cut
        showBanner(if (cut) "Ready to move: $relativePath" else "Copied: $relativePath")
    }

    fun pasteIntoFolder(targetFolderRel: String) {
        val project = _activeProject.value ?: return
        val clip = clipboardFilePath ?: return
        viewModelScope.launch {
            runCatching {
                if (clip.second) {
                    workspace.moveFileOrFolder(project, clip.first, targetFolderRel)
                    clipboardFilePath = null
                } else {
                    workspace.copyFileOrFolder(project, clip.first, targetFolderRel)
                }
                refreshFileTree()
                showBanner("Pasted successfully")
            }.onFailure { showBanner("Paste failed: ${it.message}") }
        }
    }

    fun deleteToRecycleBin(relativePath: String) {
        val project = _activeProject.value ?: return
        viewModelScope.launch {
            closeTab(relativePath)
            workspace.moveToRecycleBin(project, relativePath)
            refreshFileTree()
            showBanner("Moved '$relativePath' to Recycle Bin")
        }
    }

    fun restoreFromRecycleBin(item: RecycleBinEntity) {
        viewModelScope.launch {
            val ok = workspace.restoreFromRecycleBin(item)
            refreshFileTree()
            showBanner(if (ok) "Restored ${item.originalName}" else "Original project no longer exists")
        }
    }

    fun permanentlyDeleteTrash(item: RecycleBinEntity) {
        viewModelScope.launch { workspace.permanentlyDeleteTrashItem(item) }
    }

    fun emptyRecycleBin() {
        viewModelScope.launch {
            workspace.emptyRecycleBin()
            showBanner("Recycle Bin emptied")
        }
    }

    fun toggleFavoriteActiveFile() {
        val project = _activeProject.value ?: return
        val tab = activeTab.value ?: return
        viewModelScope.launch {
            val fav = workspace.toggleFileFavorite(project.id, tab.absolutePath, tab.relativePath, tab.fileName)
            showBanner(if (fav) "Added ${tab.fileName} to Favorites" else "Removed from Favorites")
        }
    }

    fun searchProject(query: String) {
        val project = _activeProject.value ?: return
        _searchState.update { it.copy(query = query, isSearching = true) }
        viewModelScope.launch {
            val hits = workspace.searchInProject(project, query)
            _searchState.update { it.copy(hits = hits, isSearching = false) }
        }
    }

    // --- SAF & ZIP ---

    fun importZipProject(uri: Uri) {
        viewModelScope.launch {
            runCatching { workspace.importZipAsProject(uri) }
                .onSuccess { proj ->
                    openProjectInternal(proj)
                    showBanner("Imported ZIP project: ${proj.name}")
                }
                .onFailure { showBanner("ZIP import failed: ${it.message}") }
        }
    }

    fun extractZipIntoCurrent(uri: Uri) {
        val proj = _activeProject.value ?: return
        viewModelScope.launch {
            runCatching { workspace.extractZipIntoProject(proj, uri) }
                .onSuccess { count ->
                    refreshFileTree()
                    showBanner("Extracted $count file(s) into ${proj.name}")
                }
                .onFailure { showBanner("Extract failed: ${it.message}") }
        }
    }

    fun exportCurrentProjectToZip(uri: Uri) {
        val proj = _activeProject.value ?: return
        viewModelScope.launch {
            runCatching { workspace.exportProjectToZipUri(proj, uri) }
                .onSuccess { bytes ->
                    refreshDownloads()
                    showBanner("Exported ${proj.name}.zip (${bytes / 1024} KB)")
                }
                .onFailure { showBanner("Export failed: ${it.message}") }
        }
    }

    fun importSingleFile(uri: Uri) {
        val proj = _activeProject.value ?: return
        viewModelScope.launch {
            runCatching { workspace.importSingleFileFromSaf(proj, uri) }
                .onSuccess { rel ->
                    refreshFileTree()
                    openFileInternal(proj, rel)
                    showBanner("Imported $rel")
                }
                .onFailure { showBanner("Import failed: ${it.message}") }
        }
    }

    fun importSafFolder(uri: Uri) {
        viewModelScope.launch {
            runCatching { workspace.importSafTreeAsProject(uri) }
                .onSuccess { proj ->
                    openProjectInternal(proj)
                    showBanner("Opened folder '${proj.name}'")
                }
                .onFailure { showBanner("Folder import failed: ${it.message}") }
        }
    }

    fun refreshDownloads() {
        viewModelScope.launch { _downloads.value = workspace.listDownloads() }
    }

    fun deleteDownload(entry: DownloadEntry) {
        viewModelScope.launch {
            workspace.deleteDownload(entry.absolutePath)
            refreshDownloads()
        }
    }

    // --- Editor Bridge & Commands ---

    fun updateCursorPosition(line: Int, col: Int) {
        _cursorPos.value = line to col
    }

    fun updateDiagnostics(jsonStr: String) {
        runCatching {
            val arr = JSONArray(jsonStr)
            val list = (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                EditorDiagnostic(obj.optInt("line", 1), obj.optString("message"))
            }
            _diagnostics.value = list
        }
    }

    fun sendEditorCommand(jsCall: String) {
        _editorCommand.value = System.nanoTime() to jsCall
    }

    fun formatActiveFile() {
        val tab = activeTab.value ?: return
        CodeFormatter.formatForLanguage(tab.content, tab.language.id, settings.value.tabSize)
            .onSuccess { formatted ->
                updateActiveEditorContent(formatted)
                val escaped = JSONObject.quote(formatted)
                sendEditorCommand("VikkuEditor.setDocument($escaped, '${tab.language.editorMode}')")
                showBanner("Formatted ${tab.fileName}")
            }
            .onFailure { showBanner("Format error: ${it.message}") }
    }

    // --- Execution & Live Preview ---

    fun appendConsoleLog(level: String, message: String) {
        _runOutput.update { state ->
            state.copy(consoleLogs = (state.consoleLogs + ConsoleLogEntry(level, message)).takeLast(200))
        }
    }

    fun clearConsole() {
        _runOutput.update { it.copy(consoleLogs = emptyList(), sqlResult = null) }
    }

    fun runActiveProject(silent: Boolean = false) {
        val project = _activeProject.value ?: return
        val tab = activeTab.value
        val overrides = _openTabs.value.associate { it.relativePath to it.content }

        viewModelScope.launch {
            if (!silent) {
                _runOutput.update { it.copy(isRunning = true, runtimeNotice = null) }
            }
            val lang = tab?.language ?: LanguageRegistry.byId("html")

            when (lang.executionKind) {
                ExecutionKind.WEB_PREVIEW, ExecutionKind.MARKDOWN_PREVIEW -> {
                    val entry = if (lang.id == "markdown" || lang.id == "html") tab?.relativePath ?: "index.html" else "index.html"
                    val html = LocalRuntimeEngine.buildPreviewHtml(
                        projectDir = File(project.rootPath),
                        entryFileName = entry,
                        overrideContents = overrides,
                        desktopViewport = settings.value.previewViewport == PreviewViewport.DESKTOP
                    )
                    _runOutput.update {
                        it.copy(
                            isRunning = false,
                            modeLabel = if (lang.id == "markdown") "Markdown Live Preview" else "Live Website Preview",
                            previewHtml = html,
                            previewVersion = it.previewVersion + 1,
                            runSequence = if (silent) it.runSequence else it.runSequence + 1,
                            lastExecutionKind = lang.executionKind
                        )
                    }
                }
                ExecutionKind.SQLITE_LOCAL -> {
                    val result = LocalRuntimeEngine.executeSqlScript(tab?.content.orEmpty())
                    val logs = buildList {
                        add(ConsoleLogEntry(if (result.error == null) "INFO" else "ERROR", result.error ?: result.message))
                    }
                    _runOutput.update {
                        it.copy(
                            isRunning = false,
                            modeLabel = "Local SQLite Engine",
                            sqlResult = result,
                            consoleLogs = (it.consoleLogs + logs).takeLast(200),
                            runSequence = if (silent) it.runSequence else it.runSequence + 1,
                            lastExecutionKind = lang.executionKind
                        )
                    }
                }
                ExecutionKind.JS_CONSOLE -> {
                    val output = evaluateJsInWebView(tab?.content.orEmpty())
                    _runOutput.update {
                        it.copy(
                            isRunning = false,
                            modeLabel = "Local V8 JavaScript Console",
                            consoleLogs = (it.consoleLogs + output.lines().filter { l -> l.isNotEmpty() }.map { line ->
                                ConsoleLogEntry(if (line.startsWith("[Error]")) "ERROR" else "LOG", line)
                            }).takeLast(200),
                            runSequence = if (silent) it.runSequence else it.runSequence + 1,
                            lastExecutionKind = lang.executionKind
                        )
                    }
                }
                ExecutionKind.CLOUD_SANDBOX -> {
                    cloudRunner.runInCloudSandbox(
                        endpointUrl = settings.value.cloudRunnerUrl,
                        languageId = lang.id,
                        fileName = tab?.fileName ?: "main",
                        sourceCode = tab?.content.orEmpty()
                    ).onSuccess { res ->
                        val newLogs = mutableListOf<ConsoleLogEntry>()
                        newLogs.add(ConsoleLogEntry("INFO", "Cloud Sandbox (${res.runtimeLabel}) exited with code ${res.exitCode}"))
                        if (res.stdout.isNotBlank()) newLogs.add(ConsoleLogEntry("LOG", res.stdout.trimEnd()))
                        if (res.stderr.isNotBlank()) newLogs.add(ConsoleLogEntry("ERROR", res.stderr.trimEnd()))
                        _runOutput.update {
                            it.copy(
                                isRunning = false,
                                modeLabel = "Cloud Sandbox (${lang.displayName})",
                                consoleLogs = (it.consoleLogs + newLogs).takeLast(200),
                                runtimeNotice = "Executed remotely via configured Cloud Sandbox",
                                runSequence = if (silent) it.runSequence else it.runSequence + 1,
                                lastExecutionKind = lang.executionKind
                            )
                        }
                    }.onFailure { err ->
                        _runOutput.update {
                            it.copy(
                                isRunning = false,
                                modeLabel = "Cloud Sandbox (${lang.displayName})",
                                consoleLogs = (it.consoleLogs + ConsoleLogEntry(
                                    "ERROR",
                                    "Cloud Sandbox unavailable: ${err.message}"
                                )).takeLast(200),
                                runtimeNotice = "External Cloud Sandbox endpoint required for ${lang.displayName}",
                                runSequence = if (silent) it.runSequence else it.runSequence + 1,
                                lastExecutionKind = lang.executionKind
                            )
                        }
                    }
                }
                ExecutionKind.STATIC_INSPECT -> {
                    val msg = when (lang.id) {
                        "json" -> CodeFormatter.formatJson(tab?.content.orEmpty()).fold(
                            onSuccess = { "JSON is valid (${tab?.fileName})" },
                            onFailure = { "JSON error: ${it.message}" }
                        )
                        "xml" -> CodeFormatter.validateXml(tab?.content.orEmpty()).fold(
                            onSuccess = { it },
                            onFailure = { "XML error: ${it.message}" }
                        )
                        else -> "${lang.displayName} is inspected in the editor. ${lang.executionNote}."
                    }
                    _runOutput.update {
                        it.copy(
                            isRunning = false,
                            modeLabel = "${lang.displayName} Inspector",
                            consoleLogs = (it.consoleLogs + ConsoleLogEntry("INFO", msg)).takeLast(200),
                            runSequence = if (silent) it.runSequence else it.runSequence + 1,
                            lastExecutionKind = lang.executionKind
                        )
                    }
                }
            }
        }
    }

    suspend fun evaluateJsInWebView(script: String): String = withContext(Dispatchers.Main) {
        val deferred = CompletableDeferred<String>()
        val logs = mutableListOf<String>()
        val handler = Handler(Looper.getMainLooper())
        val webView = WebView(getApplication())
        webView.settings.javaScriptEnabled = true

        fun finishOnce() {
            if (deferred.isCompleted) return
            val out = if (logs.isEmpty()) "(Executed with no console output)" else logs.joinToString("\n")
            webView.destroy()
            deferred.complete(out)
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(cm: ConsoleMessage): Boolean {
                val prefix = if (cm.messageLevel() == ConsoleMessage.MessageLevel.ERROR) "[Error] " else ""
                logs.add("$prefix${cm.message()}")
                return true
            }
        }
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                handler.postDelayed({ finishOnce() }, 120)
            }
        }

        val safeScript = script.replace("</script", "<\\/script", ignoreCase = true)
        val wrapped = """
            <!DOCTYPE html><html><body>
            <script>
              window.onerror = function(msg) { console.error(String(msg)); return true; };
              window.onunhandledrejection = function(e) { console.error(String(e && e.reason || 'Unhandled promise rejection')); };
            </script>
            <script>
              (function(){
                const __res = (function(){ $safeScript })();
                if (__res !== undefined) console.log(String(__res));
              })();
            </script>
            </body></html>
        """.trimIndent()
        webView.loadDataWithBaseURL("https://vikkucode.local/", wrapped, "text/html", "UTF-8", null)
        handler.postDelayed({ finishOnce() }, 2500)
        deferred.await()
    }

    // --- Integrated Terminal ---

    fun addTerminalSession() {
        val nextNum = _terminalSessions.value.size + 1
        val newSess = TerminalSession(id = "term-${UUID.randomUUID().toString().take(4)}", title = "Terminal $nextNum")
        _terminalSessions.update { it + newSess }
        _activeTerminalId.value = newSess.id
    }

    fun selectTerminalSession(id: String) {
        _activeTerminalId.value = id
    }

    fun closeTerminalSession(id: String) {
        if (_terminalSessions.value.size <= 1) return
        _terminalSessions.update { list ->
            val filtered = list.filterNot { it.id == id }
            if (_activeTerminalId.value == id) _activeTerminalId.value = filtered.first().id
            filtered
        }
    }

    fun clearActiveTerminal() {
        val tid = _activeTerminalId.value
        _terminalSessions.update { list ->
            list.map { s ->
                if (s.id == tid) s.copy(lines = listOf(com.example.engine.TerminalLine("Terminal cleared.", isAccent = true)))
                else s
            }
        }
    }

    fun runTerminalCommand(command: String) {
        val project = _activeProject.value ?: return
        val tid = _activeTerminalId.value
        val current = _terminalSessions.value.firstOrNull { it.id == tid } ?: return

        viewModelScope.launch {
            val (updated, _) = terminalEngine.execute(
                session = current,
                project = project,
                rawCommand = command,
                onRunJs = { expr -> evaluateJsInWebView("return ($expr);") },
                onWorkspaceMutated = { refreshFileTree() }
            )
            _terminalSessions.update { list -> list.map { if (it.id == tid) updated else it } }
        }
    }

    // --- VIKKU AI Agent ---

    private suspend fun ensureAiSession(): String {
        val current = _activeAiSessionId.value
        if (current != null) return current
        val latest = dao.getLatestAiSession()
        if (latest != null) {
            _activeAiSessionId.value = latest.id
            return latest.id
        }
        val id = "ai-${UUID.randomUUID().toString().take(8)}"
        dao.upsertAiSession(
            AiSessionEntity(id = id, title = "Vikku AI Session", projectId = _activeProject.value?.id)
        )
        _activeAiSessionId.value = id
        return id
    }

    fun startNewAiSession() {
        viewModelScope.launch {
            val id = "ai-${UUID.randomUUID().toString().take(8)}"
            dao.upsertAiSession(
                AiSessionEntity(id = id, title = "New Coding Chat", projectId = _activeProject.value?.id)
            )
            _activeAiSessionId.value = id
            _aiError.value = null
            _aiStreamingText.value = ""
        }
    }

    fun selectAiSession(sessionId: String) {
        _activeAiSessionId.value = sessionId
        _aiError.value = null
    }

    fun clearCurrentAiChat() {
        val sid = _activeAiSessionId.value ?: return
        viewModelScope.launch {
            dao.clearAiMessages(sid)
            _aiError.value = null
            _aiStreamingText.value = ""
        }
    }

    fun sendAiPrompt(prompt: String, fastStreamOnly: Boolean = false) {
        val clean = prompt.trim()
        if (clean.isEmpty() || _isAiBusy.value) return

        viewModelScope.launch {
            val sid = ensureAiSession()
            _aiError.value = null
            _isAiBusy.value = true
            _aiStreamingText.value = ""
            _aiToolActivity.value = null

            val userMsg = AiMessageEntity(
                id = UUID.randomUUID().toString(),
                sessionId = sid,
                role = "user",
                content = clean
            )
            dao.upsertAiMessage(userMsg)
            dao.upsertAiSession(
                AiSessionEntity(
                    id = sid,
                    title = clean.take(38),
                    projectId = _activeProject.value?.id,
                    updatedAt = System.currentTimeMillis()
                )
            )

            val historySnippet = aiMessages.value
                .filter { it.id != userMsg.id }
                .takeLast(6)
                .joinToString("\n") {
                    "${it.role}: ${it.content.take(400)}"
                }
            val activeTabNow = activeTab.value
            val activeTerm = _terminalSessions.value.firstOrNull { it.id == _activeTerminalId.value }

            aiEngine.runAgentTurn(
                prompt = clean,
                project = _activeProject.value,
                activeFilePath = activeTabNow?.relativePath,
                activeFileContent = activeTabNow?.content,
                terminalSession = activeTerm,
                chatHistoryText = historySnippet,
                modelName = settings.value.aiModel,
                language = settings.value.aiLanguage,
                fastStreamOnly = fastStreamOnly
            ).collect { event ->
                when (event) {
                    is AiAgentEvent.ToolActivity -> _aiToolActivity.value = event.label
                    is AiAgentEvent.TextChunk -> _aiStreamingText.value = event.fullText
                    is AiAgentEvent.Completed -> {
                        _aiToolActivity.value = null
                        _aiStreamingText.value = ""
                        _isAiBusy.value = false
                        val propJson = serializeProposals(event.proposedChanges)
                        dao.upsertAiMessage(
                            AiMessageEntity(
                                id = UUID.randomUUID().toString(),
                                sessionId = sid,
                                role = "assistant",
                                content = event.finalText,
                                toolSummary = event.toolLogs.takeIf { it.isNotEmpty() }?.joinToString(" • "),
                                proposedChangesJson = propJson,
                                changesStatus = if (event.proposedChanges.isNotEmpty()) "pending" else null
                            )
                        )
                    }
                    is AiAgentEvent.Error -> {
                        _aiToolActivity.value = null
                        _aiStreamingText.value = ""
                        _isAiBusy.value = false
                        _aiError.value = event.message
                    }
                }
            }
        }
    }

    fun applyProposedChanges(messageId: String, changes: List<ProposedFileChange>) {
        val project = _activeProject.value ?: return
        viewModelScope.launch {
            for (c in changes) {
                when (c.operation) {
                    ChangeOperation.CREATE, ChangeOperation.EDIT -> {
                        workspace.writeFile(project, c.relativePath, c.newContent)
                        _openTabs.update { tabs ->
                            tabs.map {
                                if (it.relativePath == c.relativePath) {
                                    it.copy(content = c.newContent, savedContent = c.newContent)
                                } else it
                            }
                        }
                    }
                    ChangeOperation.DELETE -> {
                        closeTab(c.relativePath)
                        workspace.moveToRecycleBin(project, c.relativePath)
                    }
                }
            }
            val currentMsg = aiMessages.value.firstOrNull { it.id == messageId }
            if (currentMsg != null) {
                dao.upsertAiMessage(
                    AiMessageEntity(
                        id = currentMsg.id,
                        sessionId = _activeAiSessionId.value ?: return@launch,
                        role = currentMsg.role,
                        content = currentMsg.content,
                        toolSummary = currentMsg.toolLogs.takeIf { it.isNotEmpty() }?.joinToString(" • "),
                        proposedChangesJson = serializeProposals(currentMsg.proposedChanges),
                        changesStatus = "applied"
                    )
                )
            }
            refreshFileTree()
            val firstWritten = changes.firstOrNull { it.operation != ChangeOperation.DELETE }
            if (firstWritten != null) openFile(firstWritten.relativePath)
            showBanner("Applied ${changes.size} AI change(s)")
        }
    }

    fun rejectProposedChanges(messageId: String) {
        val sid = _activeAiSessionId.value ?: return
        val currentMsg = aiMessages.value.firstOrNull { it.id == messageId } ?: return
        viewModelScope.launch {
            dao.upsertAiMessage(
                AiMessageEntity(
                    id = currentMsg.id,
                    sessionId = sid,
                    role = currentMsg.role,
                    content = currentMsg.content,
                    toolSummary = currentMsg.toolLogs.takeIf { it.isNotEmpty() }?.joinToString(" • "),
                    proposedChangesJson = serializeProposals(currentMsg.proposedChanges),
                    changesStatus = "rejected"
                )
            )
        }
    }

    // --- Git & GitHub + APK Builder ---

    fun signInGitHub(pat: String) {
        viewModelScope.launch {
            _gitState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            gitHubRepo.signInWithToken(pat)
                .onSuccess { user ->
                    _gitState.update {
                        it.copy(
                            isSignedIn = true,
                            username = user.login,
                            isBusy = false,
                            statusMessage = "Signed in as @${user.login}"
                        )
                    }
                    refreshGitHubRepos()
                }
                .onFailure { err ->
                    _gitState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    fun signOutGitHub() {
        gitHubRepo.signOut()
        _gitState.value = GitUiState()
    }

    fun refreshGitHubRepos() {
        viewModelScope.launch {
            _gitState.update { it.copy(isBusy = true, errorMessage = null) }
            gitHubRepo.listRepositories()
                .onSuccess { list -> _gitState.update { it.copy(isBusy = false, repos = list) } }
                .onFailure { err -> _gitState.update { it.copy(isBusy = false, errorMessage = err.message) } }
        }
    }

    fun createAndConnectRepo(name: String, isPrivate: Boolean) {
        val project = _activeProject.value ?: return
        viewModelScope.launch {
            _gitState.update { it.copy(isBusy = true, errorMessage = null) }
            gitHubRepo.createRepository(name, project.description, isPrivate)
                .onSuccess { repo ->
                    connectProjectToRepo(repo)
                    refreshGitHubRepos()
                }
                .onFailure { err -> _gitState.update { it.copy(isBusy = false, errorMessage = err.message) } }
        }
    }

    fun connectProjectToRepo(repo: GitHubRepoDto) {
        val project = _activeProject.value ?: return
        viewModelScope.launch {
            val updated = project.copy(
                githubRepoFullName = repo.fullName,
                githubBranch = repo.defaultBranch
            )
            dao.upsertProject(updated)
            _activeProject.value = updated
            _gitState.update { it.copy(isBusy = false, statusMessage = "Linked to ${repo.fullName}") }
            refreshGitStatus()
            refreshBranchesAndRuns()
        }
    }

    fun cloneRepoAsProject(repo: GitHubRepoDto) {
        viewModelScope.launch {
            _gitState.update { it.copy(isBusy = true, errorMessage = null) }
            gitHubRepo.cloneRepository(repo)
                .onSuccess { proj ->
                    _gitState.update { it.copy(isBusy = false, statusMessage = "Cloned ${repo.fullName}") }
                    openProjectInternal(proj)
                }
                .onFailure { err -> _gitState.update { it.copy(isBusy = false, errorMessage = err.message) } }
        }
    }

    fun refreshGitStatus() {
        val project = _activeProject.value ?: return
        viewModelScope.launch {
            val st = gitHubRepo.computeLocalStatus(project)
            _gitState.update { it.copy(localStatus = st) }
        }
    }

    fun refreshBranchesAndRuns() {
        val repo = _activeProject.value?.githubRepoFullName ?: return
        viewModelScope.launch {
            gitHubRepo.listBranches(repo).onSuccess { branches ->
                _gitState.update { it.copy(branches = branches) }
            }
            gitHubRepo.listWorkflowRuns(repo).onSuccess { runs ->
                _gitState.update { it.copy(workflowRuns = runs) }
            }
        }
    }

    fun switchBranch(branch: String) {
        val project = _activeProject.value ?: return
        viewModelScope.launch {
            val updated = project.copy(githubBranch = branch)
            dao.upsertProject(updated)
            _activeProject.value = updated
            refreshGitStatus()
            showBanner("Switched branch to $branch")
        }
    }

    fun createBranch(newBranch: String) {
        val project = _activeProject.value ?: return
        val repo = project.githubRepoFullName ?: return
        viewModelScope.launch {
            _gitState.update { it.copy(isBusy = true, errorMessage = null) }
            gitHubRepo.createBranch(repo, newBranch, project.githubBranch ?: "main")
                .onSuccess { created ->
                    switchBranch(created)
                    refreshBranchesAndRuns()
                    _gitState.update { it.copy(isBusy = false, statusMessage = "Created branch $created") }
                }
                .onFailure { err -> _gitState.update { it.copy(isBusy = false, errorMessage = err.message) } }
        }
    }

    fun pullFromGitHub() {
        val project = _activeProject.value ?: return
        viewModelScope.launch {
            _gitState.update { it.copy(isBusy = true, errorMessage = null) }
            gitHubRepo.pullChanges(project)
                .onSuccess { count ->
                    // Refresh any open tabs from pulled disk content
                    val refreshedTabs = _openTabs.value.map { tab ->
                        val f = File(project.rootPath, tab.relativePath)
                        if (f.exists()) {
                            val diskText = f.readText()
                            tab.copy(content = diskText, savedContent = diskText)
                        } else tab
                    }
                    _openTabs.value = refreshedTabs
                    refreshFileTree()
                    refreshGitStatus()
                    _gitState.update { it.copy(isBusy = false, statusMessage = "Pulled $count file(s)") }
                }
                .onFailure { err -> _gitState.update { it.copy(isBusy = false, errorMessage = err.message) } }
        }
    }

    fun commitAndPush(commitMessage: String) {
        val project = _activeProject.value ?: return
        viewModelScope.launch {
            _gitState.update { it.copy(isBusy = true, errorMessage = null) }
            gitHubRepo.commitAndPush(project, commitMessage)
                .onSuccess { sha ->
                    refreshGitStatus()
                    refreshBranchesAndRuns()
                    _gitState.update { it.copy(isBusy = false, statusMessage = "Pushed commit ${sha.take(7)}") }
                }
                .onFailure { err -> _gitState.update { it.copy(isBusy = false, errorMessage = err.message) } }
        }
    }

    fun buildApkViaGitHubActions(apkConfig: ApkBuildConfig, isHtmlWrapper: Boolean) {
        val project = _activeProject.value ?: return
        val repo = project.githubRepoFullName
        if (repo.isNullOrBlank()) {
            _gitState.update { it.copy(errorMessage = "Link a GitHub repository first to run GitHub Actions APK builds.") }
            return
        }
        viewModelScope.launch {
            _gitState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = "Preparing Android Gradle project...") }
            val sourceDir = if (isHtmlWrapper) {
                val outDir = File(getApplication<Application>().cacheDir, "apk_build_${project.id}").apply {
                    deleteRecursively()
                    mkdirs()
                }
                ApkProjectGenerator.generateAndroidWebViewProject(
                    context = getApplication(),
                    sourceProjectDir = File(project.rootPath),
                    targetAndroidDir = outDir,
                    config = apkConfig
                )
                outDir
            } else {
                // Ensure .github/workflows/build.yml exists in native project
                val wf = File(project.rootPath, ".github/workflows/build.yml")
                if (!wf.exists()) {
                    wf.parentFile?.mkdirs()
                    wf.writeText(
                        """name: Build Android APK
on: [push, workflow_dispatch]
jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: 'temurin'
          java-version: '17'
      - uses: android-actions/setup-android@v3
      - uses: gradle/actions/setup-gradle@v4
      - run: gradle assembleDebug --no-daemon
      - uses: actions/upload-artifact@v4
        with:
          name: app-debug-apk
          path: app/build/outputs/apk/debug/*.apk
          if-no-files-found: error
""".trimIndent()
                    )
                }
                null
            }

            _gitState.update { it.copy(statusMessage = "Pushing project to $repo & triggering GitHub Actions...") }
            gitHubRepo.commitAndPush(
                project = project,
                commitMessage = "Trigger Vikku Code APK Build (${apkConfig.appName})",
                sourceOverrideDir = sourceDir
            ).onSuccess { sha ->
                delay(2000)
                val runs = gitHubRepo.listWorkflowRuns(repo).getOrDefault(emptyList())
                val latestRun = runs.firstOrNull()
                dao.upsertBuildRecord(
                    BuildRecordEntity(
                        id = UUID.randomUUID().toString(),
                        projectId = project.id,
                        projectName = apkConfig.appName,
                        repoFullName = repo,
                        branch = project.githubBranch ?: "main",
                        runId = latestRun?.id ?: 0L,
                        status = latestRun?.conclusion ?: latestRun?.status ?: "queued",
                        summary = "Commit ${sha.take(7)} • ${if (isHtmlWrapper) "WebView APK" else "Gradle APK"}"
                    )
                )
                _gitState.update {
                    it.copy(
                        isBusy = false,
                        workflowRuns = runs,
                        statusMessage = "Build workflow triggered (${sha.take(7)}). Refresh status to monitor progress."
                    )
                }
            }.onFailure { err ->
                dao.upsertBuildRecord(
                    BuildRecordEntity(
                        id = UUID.randomUUID().toString(),
                        projectId = project.id,
                        projectName = apkConfig.appName,
                        repoFullName = repo,
                        branch = project.githubBranch ?: "main",
                        runId = 0L,
                        status = "error",
                        summary = err.message ?: "Push failed"
                    )
                )
                _gitState.update { it.copy(isBusy = false, errorMessage = err.message) }
            }
        }
    }

    fun inspectWorkflowRunLogs(runId: Long) {
        val repo = _activeProject.value?.githubRepoFullName ?: return
        viewModelScope.launch {
            _gitState.update { it.copy(isBusy = true, errorMessage = null) }
            gitHubRepo.getRunJobsAndLogs(repo, runId)
                .onSuccess { (_, logText) ->
                    _gitState.update { it.copy(isBusy = false, selectedRunLogs = logText) }
                }
                .onFailure { err ->
                    _gitState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    fun downloadRunApk(runId: Long) {
        val project = _activeProject.value ?: return
        val repo = project.githubRepoFullName ?: return
        viewModelScope.launch {
            _gitState.update { it.copy(isBusy = true, errorMessage = null) }
            gitHubRepo.downloadApkArtifact(repo, runId)
                .onSuccess { apkFile ->
                    refreshDownloads()
                    dao.upsertBuildRecord(
                        BuildRecordEntity(
                            id = "run-$runId",
                            projectId = project.id,
                            projectName = project.name,
                            repoFullName = repo,
                            branch = project.githubBranch ?: "main",
                            runId = runId,
                            status = "success",
                            summary = "APK downloaded: ${apkFile.name}",
                            apkDownloadPath = apkFile.absolutePath
                        )
                    )
                    _gitState.update {
                        it.copy(isBusy = false, statusMessage = "Downloaded ${apkFile.name} to Downloads!")
                    }
                }
                .onFailure { err ->
                    _gitState.update { it.copy(isBusy = false, errorMessage = err.message) }
                }
        }
    }

    // --- DevTools HTTP ---

    fun runHttpRequest(method: String, url: String, headersRaw: String, body: String) {
        viewModelScope.launch {
            _devToolsState.update { it.copy(isHttpLoading = true) }
            val headers = headersRaw.lines()
                .mapNotNull { line ->
                    val idx = line.indexOf(':')
                    if (idx > 0) line.substring(0, idx).trim() to line.substring(idx + 1).trim() else null
                }
                .toMap()
            val resp = cloudRunner.executeHttpRequest(method, url, headers, body)
            _devToolsState.update { it.copy(isHttpLoading = false, httpResponse = resp) }
        }
    }

    // --- Settings ---

    fun updateSettings(transform: (IdeSettings) -> IdeSettings) {
        viewModelScope.launch { settingsStore.updateSettings(transform) }
    }

    fun toggleThemeQuick() {
        updateSettings {
            it.copy(themeMode = if (it.themeMode == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK)
        }
    }

    fun toggleLayoutModeQuick(currentlyDesktop: Boolean) {
        updateSettings {
            it.copy(layoutMode = if (currentlyDesktop) LayoutMode.MOBILE else LayoutMode.DESKTOP)
        }
    }

    // --- Helpers ---

    private fun serializeProposals(list: List<ProposedFileChange>): String? {
        if (list.isEmpty()) return null
        val arr = JSONArray()
        list.forEach { c ->
            arr.put(JSONObject().apply {
                put("operation", c.operation.name)
                put("relativePath", c.relativePath)
                put("description", c.description)
                put("oldContent", c.oldContent)
                put("newContent", c.newContent)
            })
        }
        return arr.toString()
    }

    private fun AiMessageEntity.toUiMessage(): AiUiMessage {
        val proposals = proposedChangesJson?.let { raw ->
            runCatching {
                val arr = JSONArray(raw)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    ProposedFileChange(
                        operation = ChangeOperation.valueOf(o.getString("operation")),
                        relativePath = o.getString("relativePath"),
                        description = o.optString("description"),
                        oldContent = o.optString("oldContent"),
                        newContent = o.optString("newContent")
                    )
                }
            }.getOrDefault(emptyList())
        } ?: emptyList()

        return AiUiMessage(
            id = id,
            role = role,
            content = content,
            toolLogs = toolSummary?.split(" • ")?.filter { it.isNotBlank() } ?: emptyList(),
            proposedChanges = proposals,
            changesStatus = changesStatus
        )
    }
}
