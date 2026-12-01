package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.AiLanguage
import com.example.core.LayoutMode
import com.example.core.PreviewViewport
import com.example.core.configureAppCheck
import com.example.ui.IdeViewModel
import com.example.ui.screens.AppRoutes
import com.example.ui.screens.DevToolsScreen
import com.example.ui.screens.ExplorerAndProjectsScreen
import com.example.ui.screens.GitAndApkBuilderScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.LearnPracticeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VikkuAiScreen
import com.example.ui.screens.WorkspaceIdeScreen
import com.example.ui.theme.VikkuCodeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val viewModel: IdeViewModel = viewModel()
            VikkuCodeRoot(viewModel = viewModel)
        }
    }
}

@Composable
private fun VikkuCodeRoot(viewModel: IdeViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val workspaceSummary by viewModel.workspaceSummary.collectAsStateWithLifecycle()
    val openTabs by viewModel.openTabs.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val cursorPos by viewModel.cursorPos.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val runOutput by viewModel.runOutput.collectAsStateWithLifecycle()
    val terminalSessions by viewModel.terminalSessions.collectAsStateWithLifecycle()
    val activeTerminalId by viewModel.activeTerminalId.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val recycleBin by viewModel.recycleBin.collectAsStateWithLifecycle()
    val favoriteFiles by viewModel.favoriteFiles.collectAsStateWithLifecycle()
    val recentFiles by viewModel.recentFiles.collectAsStateWithLifecycle()
    val gitState by viewModel.gitState.collectAsStateWithLifecycle()
    val buildHistory by viewModel.buildHistory.collectAsStateWithLifecycle()
    val aiSessions by viewModel.aiSessions.collectAsStateWithLifecycle()
    val activeAiSessionId by viewModel.activeAiSessionId.collectAsStateWithLifecycle()
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val aiStreamingText by viewModel.aiStreamingText.collectAsStateWithLifecycle()
    val aiToolActivity by viewModel.aiToolActivity.collectAsStateWithLifecycle()
    val isAiBusy by viewModel.isAiBusy.collectAsStateWithLifecycle()
    val aiError by viewModel.aiError.collectAsStateWithLifecycle()
    val devToolsState by viewModel.devToolsState.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val pendingJsCommand by viewModel.editorCommand.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingAiDraft by remember { mutableStateOf<String?>(null) }

    fun safePopBack() {
        if (navController.previousBackStackEntry != null) {
            navController.popBackStack()
        }
    }

    fun navigateToWorkspace(tab: String? = null) {
        val target = if (tab != null) "${AppRoutes.WORKSPACE}?tab=$tab" else AppRoutes.WORKSPACE
        navController.navigate(target) {
            popUpTo(AppRoutes.HOME) { inclusive = false }
            launchSingleTop = true
        }
    }

    LaunchedEffect(bannerMessage) {
        bannerMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    VikkuCodeTheme(themeMode = settings.themeMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 700.dp
            val isDesktopMode = when (settings.layoutMode) {
                LayoutMode.DESKTOP -> true
                LayoutMode.MOBILE -> false
                LayoutMode.AUTO -> isWideScreen
            }

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = AppRoutes.HOME,
                    modifier = Modifier.fillMaxSize().padding(innerPadding)
                ) {
                    composable(AppRoutes.HOME) {
                        HomeDashboardScreen(
                            activeProject = activeProject,
                            projectCount = projects.size,
                            recentCount = recentFiles.size,
                            favoritesCount = favoriteFiles.size,
                            trashCount = recycleBin.size,
                            downloadsCount = downloads.size,
                            themeMode = settings.themeMode,
                            isDesktopMode = isDesktopMode,
                            isWideScreen = isWideScreen,
                            onNavigate = { route ->
                                if (route == AppRoutes.WORKSPACE || route.startsWith("${AppRoutes.WORKSPACE}?")) {
                                    navigateToWorkspace(
                                        tab = route.substringAfter("tab=", "").takeIf { route.contains("tab=") && it.isNotBlank() }
                                    )
                                } else {
                                    navController.navigate(route) { launchSingleTop = true }
                                }
                            },
                            onOpenExplorerTab = { tabIdx ->
                                navController.navigate("${AppRoutes.EXPLORER}?tab=$tabIdx") { launchSingleTop = true }
                            },
                            onQuickRun = {
                                viewModel.runActiveProject()
                                navigateToWorkspace("preview")
                            },
                            onQuickLanguageSelect = { langId ->
                                navController.navigate("${AppRoutes.LEARN}?lang=$langId") { launchSingleTop = true }
                            },
                            onToggleTheme = { viewModel.toggleThemeQuick() },
                            onToggleDesktopMode = { viewModel.toggleLayoutModeQuick(isDesktopMode) }
                        )
                    }

                    composable(
                        route = "${AppRoutes.WORKSPACE}?tab={tab}",
                        arguments = listOf(navArgument("tab") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        })
                    ) { entry ->
                        val initialTab = entry.arguments?.getString("tab")
                        WorkspaceIdeScreen(
                            initialBottomTab = initialTab,
                            activeProject = activeProject,
                            workspaceSummary = workspaceSummary,
                            openTabs = openTabs,
                            activeTab = activeTab,
                            cursorPos = cursorPos,
                            diagnostics = diagnostics,
                            runOutput = runOutput,
                            terminalSessions = terminalSessions,
                            activeTerminalId = activeTerminalId,
                            searchState = searchState,
                            settings = settings,
                            isDesktopMode = isDesktopMode,
                            pendingJsCommand = pendingJsCommand,
                            onBack = ::safePopBack,
                            onToggleDesktopMode = { viewModel.toggleLayoutModeQuick(isDesktopMode) },
                            onSelectTab = viewModel::selectTab,
                            onCloseTab = viewModel::closeTab,
                            onOpenFile = viewModel::openFile,
                            onContentChanged = viewModel::updateActiveEditorContent,
                            onCursorChanged = viewModel::updateCursorPosition,
                            onDiagnosticsChanged = viewModel::updateDiagnostics,
                            onSave = viewModel::saveActiveTab,
                            onFormat = viewModel::formatActiveFile,
                            onRunProject = { viewModel.runActiveProject() },
                            onEditorCommand = viewModel::sendEditorCommand,
                            onToggleFavoriteFile = viewModel::toggleFavoriteActiveFile,
                            onCreateFile = { path -> viewModel.createFile(path) },
                            onCreateFolder = viewModel::createFolder,
                            onRenameItem = viewModel::renameItem,
                            onCopyItem = viewModel::copyForPaste,
                            onPasteItem = viewModel::pasteIntoFolder,
                            onDeleteItem = viewModel::deleteToRecycleBin,
                            onSearchProject = viewModel::searchProject,
                            onConsoleLog = viewModel::appendConsoleLog,
                            onClearConsole = viewModel::clearConsole,
                            onTogglePreviewViewport = {
                                viewModel.updateSettings {
                                    it.copy(
                                        previewViewport = if (it.previewViewport == PreviewViewport.DESKTOP)
                                            PreviewViewport.MOBILE else PreviewViewport.DESKTOP
                                    )
                                }
                                viewModel.runActiveProject(silent = true)
                            },
                            onSelectTerminal = viewModel::selectTerminalSession,
                            onAddTerminal = viewModel::addTerminalSession,
                            onCloseTerminal = viewModel::closeTerminalSession,
                            onClearTerminal = viewModel::clearActiveTerminal,
                            onRunTerminalCommand = viewModel::runTerminalCommand,
                            onAskVikkuAi = { prompt ->
                                pendingAiDraft = prompt
                                navController.navigate(AppRoutes.AI) { launchSingleTop = true }
                            }
                        )
                    }

                    composable(AppRoutes.AI) {
                        VikkuAiScreen(
                            activeProject = activeProject,
                            activeFilePath = activeTab?.relativePath,
                            sessions = aiSessions,
                            activeSessionId = activeAiSessionId,
                            messages = aiMessages,
                            streamingText = aiStreamingText,
                            toolActivity = aiToolActivity,
                            isBusy = isAiBusy,
                            errorMessage = aiError,
                            settings = settings,
                            initialPrompt = pendingAiDraft,
                            onBack = {
                                pendingAiDraft = null
                                safePopBack()
                            },
                            onNewChat = viewModel::startNewAiSession,
                            onClearChat = viewModel::clearCurrentAiChat,
                            onSelectSession = viewModel::selectAiSession,
                            onToggleLanguage = {
                                viewModel.updateSettings {
                                    it.copy(
                                        aiLanguage = if (it.aiLanguage == AiLanguage.ENGLISH)
                                            AiLanguage.HINDI else AiLanguage.ENGLISH
                                    )
                                }
                            },
                            onSelectModel = { model ->
                                viewModel.updateSettings { it.copy(aiModel = model) }
                            },
                            onSendPrompt = { prompt, fast ->
                                pendingAiDraft = null
                                viewModel.sendAiPrompt(prompt, fast)
                            },
                            onApplyChanges = viewModel::applyProposedChanges,
                            onRejectChanges = viewModel::rejectProposedChanges
                        )
                    }

                    composable(
                        route = "${AppRoutes.EXPLORER}?tab={tab}",
                        arguments = listOf(navArgument("tab") {
                            type = NavType.IntType
                            defaultValue = 0
                        })
                    ) { entry ->
                        val tabIdx = entry.arguments?.getInt("tab") ?: 0
                        ExplorerAndProjectsScreen(
                            initialTab = tabIdx,
                            activeProject = activeProject,
                            projects = projects,
                            workspaceSummary = workspaceSummary,
                            downloads = downloads,
                            recycleBin = recycleBin,
                            favoriteFiles = favoriteFiles,
                            recentFiles = recentFiles,
                            onBack = ::safePopBack,
                            onOpenProject = { proj ->
                                viewModel.openProject(proj)
                                navigateToWorkspace()
                            },
                            onCreateFromTemplate = { name, tpl ->
                                viewModel.createProjectFromTemplate(name, tpl) {
                                    navigateToWorkspace()
                                }
                            },
                            onDeleteProject = viewModel::deleteProject,
                            onToggleProjectFavorite = viewModel::toggleProjectFavorite,
                            onOpenFileInEditor = { rel ->
                                viewModel.openFile(rel)
                                navigateToWorkspace()
                            },
                            onOpenFileRecord = { rec ->
                                viewModel.openAbsoluteFile(rec)
                                navigateToWorkspace()
                            },
                            onOpenExample = { fileName, code ->
                                viewModel.openExampleSnippet(fileName, code)
                                navigateToWorkspace()
                            },
                            onImportZipProject = viewModel::importZipProject,
                            onExtractZipIntoCurrent = viewModel::extractZipIntoCurrent,
                            onExportZip = viewModel::exportCurrentProjectToZip,
                            onImportSingleFile = viewModel::importSingleFile,
                            onImportSafFolder = viewModel::importSafFolder,
                            onDeleteDownload = viewModel::deleteDownload,
                            onRestoreTrash = viewModel::restoreFromRecycleBin,
                            onDeleteTrashForever = viewModel::permanentlyDeleteTrash,
                            onEmptyTrash = viewModel::emptyRecycleBin,
                            onCreateFile = { p -> viewModel.createFile(p) },
                            onCreateFolder = viewModel::createFolder,
                            onRenameItem = viewModel::renameItem,
                            onCopyItem = viewModel::copyForPaste,
                            onPasteItem = viewModel::pasteIntoFolder,
                            onDeleteFile = viewModel::deleteToRecycleBin
                        )
                    }

                    composable(
                        route = "${AppRoutes.GIT_APK}?tab={tab}",
                        arguments = listOf(navArgument("tab") {
                            type = NavType.StringType
                            defaultValue = "git"
                        })
                    ) { entry ->
                        val initialTab = entry.arguments?.getString("tab") ?: "git"
                        GitAndApkBuilderScreen(
                            initialTab = initialTab,
                            activeProject = activeProject,
                            gitState = gitState,
                            buildHistory = buildHistory,
                            onBack = ::safePopBack,
                            onSignIn = viewModel::signInGitHub,
                            onSignOut = viewModel::signOutGitHub,
                            onRefreshRepos = viewModel::refreshGitHubRepos,
                            onCreateAndConnectRepo = viewModel::createAndConnectRepo,
                            onConnectRepo = viewModel::connectProjectToRepo,
                            onCloneRepo = { repo ->
                                viewModel.cloneRepoAsProject(repo)
                            },
                            onRefreshBranchesAndRuns = viewModel::refreshBranchesAndRuns,
                            onSwitchBranch = viewModel::switchBranch,
                            onCreateBranch = viewModel::createBranch,
                            onPull = viewModel::pullFromGitHub,
                            onCommitAndPush = viewModel::commitAndPush,
                            onBuildApk = viewModel::buildApkViaGitHubActions,
                            onInspectRunLogs = viewModel::inspectWorkflowRunLogs,
                            onDownloadRunApk = viewModel::downloadRunApk
                        )
                    }

                    composable(AppRoutes.DEV_TOOLS) {
                        DevToolsScreen(
                            isWideScreen = isWideScreen,
                            devToolsState = devToolsState,
                            onBack = ::safePopBack,
                            onExecuteHttp = viewModel::runHttpRequest
                        )
                    }

                    composable(
                        route = "${AppRoutes.LEARN}?lang={lang}",
                        arguments = listOf(navArgument("lang") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        })
                    ) { entry ->
                        val lang = entry.arguments?.getString("lang")
                        LearnPracticeScreen(
                            initialLanguageFilter = lang,
                            onBack = ::safePopBack,
                            onOpenInEditor = { name, code ->
                                viewModel.openExampleSnippet(name, code)
                                navigateToWorkspace()
                            },
                            onAskAiExplain = { prompt ->
                                pendingAiDraft = prompt
                                navController.navigate(AppRoutes.AI) { launchSingleTop = true }
                            },
                            onRunJs = viewModel::evaluateJsInWebView
                        )
                    }

                    composable(AppRoutes.SETTINGS) {
                        SettingsScreen(
                            settings = settings,
                            onBack = ::safePopBack,
                            onUpdateSettings = viewModel::updateSettings
                        )
                    }
                }
            }
        }
    }
}
