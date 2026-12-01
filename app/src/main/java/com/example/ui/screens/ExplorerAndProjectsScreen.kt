package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.local.DownloadEntry
import com.example.data.local.FileRecordEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.RecycleBinEntity
import com.example.engine.LanguageRegistry
import com.example.engine.LearningCatalog
import com.example.ui.IdeWorkspaceSummary
import com.example.ui.components.FileExplorerTreePanel
import com.example.ui.components.LanguageBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.VikkuAmber
import com.example.ui.theme.VikkuBlue
import com.example.ui.theme.VikkuCoral
import com.example.ui.theme.VikkuEmerald
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExplorerAndProjectsScreen(
    initialTab: Int,
    activeProject: ProjectEntity?,
    projects: List<ProjectEntity>,
    workspaceSummary: IdeWorkspaceSummary,
    downloads: List<DownloadEntry>,
    recycleBin: List<RecycleBinEntity>,
    favoriteFiles: List<FileRecordEntity>,
    recentFiles: List<FileRecordEntity>,
    onBack: () -> Unit,
    onOpenProject: (ProjectEntity) -> Unit,
    onCreateFromTemplate: (String, String) -> Unit,
    onDeleteProject: (ProjectEntity) -> Unit,
    onToggleProjectFavorite: (ProjectEntity) -> Unit,
    onOpenFileInEditor: (String) -> Unit,
    onOpenFileRecord: (FileRecordEntity) -> Unit,
    onOpenExample: (String, String) -> Unit,
    onImportZipProject: (Uri) -> Unit,
    onExtractZipIntoCurrent: (Uri) -> Unit,
    onExportZip: (Uri) -> Unit,
    onImportSingleFile: (Uri) -> Unit,
    onImportSafFolder: (Uri) -> Unit,
    onDeleteDownload: (DownloadEntry) -> Unit,
    onRestoreTrash: (RecycleBinEntity) -> Unit,
    onDeleteTrashForever: (RecycleBinEntity) -> Unit,
    onEmptyTrash: () -> Unit,
    onCreateFile: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameItem: (String, String) -> Unit,
    onCopyItem: (String, Boolean) -> Unit,
    onPasteItem: (String) -> Unit,
    onDeleteFile: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 7)) }
    val tabTitles = listOf("Projects", "Examples", "Templates", "Files", "Downloads", "Recycle Bin", "Favorites", "Recent")

    var showCreateDialog by remember { mutableStateOf<String?>(null) } // templateId
    var newProjectName by remember { mutableStateOf("") }
    var fileDialogMode by remember { mutableStateOf<String?>(null) } // "file" or "folder" or "rename"
    var fileDialogTarget by remember { mutableStateOf("") }
    var fileDialogText by remember { mutableStateOf("") }

    val importZipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(onImportZipProject)
    }
    val extractZipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(onExtractZipIntoCurrent)
    }
    val exportZipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        uri?.let(onExportZip)
    }
    val importFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(onImportSingleFile)
    }
    val safFolderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let(onImportSafFolder)
    }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        TopAppBar(
            title = { Text("Workspace & Files") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
        )

        ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 8.dp) {
            tabTitles.forEachIndexed { idx, title ->
                Tab(selected = selectedTab == idx, onClick = { selectedTab = idx }, text = { Text(title) })
            }
        }

        when (selectedTab) {
            0 -> { // Projects
                LazyColumn(
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { newProjectName = ""; showCreateDialog = "html_starter" },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("New Project")
                            }
                            OutlinedButton(
                                onClick = { importZipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*")) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Unarchive, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Import ZIP")
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { safFolderLauncher.launch(null) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.FolderOpen, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Open SAF Folder")
                            }
                            OutlinedButton(
                                onClick = {
                                    val name = (activeProject?.name ?: "project") + ".zip"
                                    exportZipLauncher.launch(name)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Archive, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Export ZIP")
                            }
                        }
                    }
                    items(projects, key = { it.id }) { proj ->
                        val isActive = proj.id == activeProject?.id
                        Surface(
                            onClick = { onOpenProject(proj) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, if (isActive) VikkuBlue else MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(proj.name, style = MaterialTheme.typography.titleMedium)
                                        if (isActive) StatusPill("Active", VikkuEmerald)
                                        proj.githubRepoFullName?.let { StatusPill(it, VikkuBlue) }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(proj.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onToggleProjectFavorite(proj) }) {
                                    Icon(
                                        if (proj.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                                        contentDescription = "Favorite project",
                                        tint = VikkuAmber
                                    )
                                }
                                IconButton(onClick = { onDeleteProject(proj) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete project", tint = VikkuCoral)
                                }
                            }
                        }
                    }
                }
            }
            1 -> { // Examples
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(LearningCatalog.topics) { topic ->
                        val spec = LanguageRegistry.byId(topic.languageId)
                        Surface(
                            onClick = { onOpenExample(topic.fileName, topic.exampleCode) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                LanguageBadge(spec)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(topic.title, style = MaterialTheme.typography.titleSmall)
                                    Text(topic.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill("Open", VikkuBlue)
                            }
                        }
                    }
                }
            }
            2 -> { // Templates
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(LearningCatalog.templates) { tpl ->
                        val spec = LanguageRegistry.byId(tpl.languageId)
                        Surface(
                            onClick = {
                                newProjectName = tpl.title
                                showCreateDialog = tpl.id
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                LanguageBadge(spec)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tpl.title, style = MaterialTheme.typography.titleSmall)
                                    Text(tpl.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill("Use", VikkuEmerald)
                            }
                        }
                    }
                }
            }
            3 -> { // Files
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = { importFileLauncher.launch(arrayOf("*/*")) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.FileOpen, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Import File")
                        }
                        OutlinedButton(onClick = { extractZipLauncher.launch(arrayOf("application/zip", "*/*")) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Unarchive, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Extract ZIP")
                        }
                    }
                    FileExplorerTreePanel(
                        rootTree = workspaceSummary.rootTree,
                        activeFilePath = null,
                        onOpenFile = onOpenFileInEditor,
                        onCreateFile = { parent -> fileDialogTarget = parent; fileDialogText = ""; fileDialogMode = "file" },
                        onCreateFolder = { parent -> fileDialogTarget = parent; fileDialogText = ""; fileDialogMode = "folder" },
                        onRename = { rel, cur -> fileDialogTarget = rel; fileDialogText = cur; fileDialogMode = "rename" },
                        onCopy = onCopyItem,
                        onPaste = onPasteItem,
                        onDelete = onDeleteFile,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            4 -> { // Downloads
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (downloads.isEmpty()) {
                        item {
                            Text("No exported ZIPs or downloaded APKs yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    items(downloads) { item ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${item.sizeBytes / 1024} KB", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = {
                                    runCatching {
                                        val file = File(item.absolutePath)
                                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = if (item.name.endsWith(".apk")) "application/vnd.android.package-archive" else "application/zip"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Share ${item.name}"))
                                    }
                                }) {
                                    Icon(Icons.Default.Share, contentDescription = "Share file", tint = VikkuBlue)
                                }
                                IconButton(onClick = { onDeleteDownload(item) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete download", tint = VikkuCoral)
                                }
                            }
                        }
                    }
                }
            }
            5 -> { // Recycle Bin
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (recycleBin.isNotEmpty()) {
                        item {
                            OutlinedButton(onClick = onEmptyTrash, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.DeleteForever, null, tint = VikkuCoral)
                                Spacer(Modifier.width(6.dp))
                                Text("Empty Recycle Bin", color = VikkuCoral)
                            }
                        }
                    } else {
                        item { Text("Recycle Bin is empty.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    items(recycleBin, key = { it.id }) { item ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.originalName, style = MaterialTheme.typography.titleSmall)
                                    Text(item.originalRelativePath, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onRestoreTrash(item) }) {
                                    Icon(Icons.Default.Restore, contentDescription = "Restore", tint = VikkuEmerald)
                                }
                                IconButton(onClick = { onDeleteTrashForever(item) }) {
                                    Icon(Icons.Default.DeleteForever, contentDescription = "Delete permanently", tint = VikkuCoral)
                                }
                            }
                        }
                    }
                }
            }
            6 -> { // Favorites
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val favProjects = projects.filter { it.isFavorite }
                    if (favProjects.isEmpty() && favoriteFiles.isEmpty()) {
                        item { Text("Star projects or files to access them quickly here.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    items(favProjects) { p ->
                        Surface(onClick = { onOpenProject(p) }, shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Star, null, tint = VikkuAmber)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(p.name, style = MaterialTheme.typography.titleSmall)
                                    Text("Favorite Project", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    items(favoriteFiles) { f ->
                        Surface(onClick = { onOpenFileRecord(f) }, shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                LanguageBadge(LanguageRegistry.detectFromFileName(f.fileName), size = 32.dp)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(f.fileName, style = MaterialTheme.typography.titleSmall)
                                    Text(f.relativePath, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            7 -> { // Recent Files
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (recentFiles.isEmpty()) {
                        item { Text("No recent files yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    items(recentFiles) { f ->
                        Surface(onClick = { onOpenFileRecord(f) }, shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                LanguageBadge(LanguageRegistry.detectFromFileName(f.fileName), size = 32.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(f.fileName, style = MaterialTheme.typography.titleSmall)
                                    Text(f.relativePath, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill("Open", VikkuBlue)
                            }
                        }
                    }
                }
            }
        }
    }

    showCreateDialog?.let { templateId ->
        AlertDialog(
            onDismissRequest = { showCreateDialog = null },
            title = { Text("Create Project") },
            text = {
                OutlinedTextField(
                    value = newProjectName,
                    onValueChange = { newProjectName = it },
                    label = { Text("Project Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onCreateFromTemplate(newProjectName.ifBlank { "My Project" }, templateId)
                    showCreateDialog = null
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = null }) { Text("Cancel") } }
        )
    }

    fileDialogMode?.let { mode ->
        AlertDialog(
            onDismissRequest = { fileDialogMode = null },
            title = { Text(when (mode) { "folder" -> "New Folder"; "rename" -> "Rename"; else -> "New File" }) },
            text = {
                OutlinedTextField(
                    value = fileDialogText,
                    onValueChange = { fileDialogText = it },
                    label = { Text("Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val v = fileDialogText.trim()
                    if (v.isNotEmpty()) {
                        when (mode) {
                            "file" -> onCreateFile(if (fileDialogTarget.isBlank()) v else "$fileDialogTarget/$v")
                            "folder" -> onCreateFolder(if (fileDialogTarget.isBlank()) v else "$fileDialogTarget/$v")
                            "rename" -> onRenameItem(fileDialogTarget, v)
                        }
                    }
                    fileDialogMode = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { fileDialogMode = null }) { Text("Cancel") } }
        )
    }
}
