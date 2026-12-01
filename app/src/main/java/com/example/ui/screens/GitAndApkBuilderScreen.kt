package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.BuildRecordEntity
import com.example.data.local.ProjectEntity
import com.example.data.remote.GitHubRepoDto
import com.example.engine.ApkBuildConfig
import com.example.ui.GitUiState
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.VikkuAmber
import com.example.ui.theme.VikkuBlue
import com.example.ui.theme.VikkuCoral
import com.example.ui.theme.VikkuCyan
import com.example.ui.theme.VikkuEmerald

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GitAndApkBuilderScreen(
    initialTab: String,
    activeProject: ProjectEntity?,
    gitState: GitUiState,
    buildHistory: List<BuildRecordEntity>,
    onBack: () -> Unit,
    onSignIn: (String) -> Unit,
    onSignOut: () -> Unit,
    onRefreshRepos: () -> Unit,
    onCreateAndConnectRepo: (String, Boolean) -> Unit,
    onConnectRepo: (GitHubRepoDto) -> Unit,
    onCloneRepo: (GitHubRepoDto) -> Unit,
    onRefreshBranchesAndRuns: () -> Unit,
    onSwitchBranch: (String) -> Unit,
    onCreateBranch: (String) -> Unit,
    onPull: () -> Unit,
    onCommitAndPush: (String) -> Unit,
    onBuildApk: (ApkBuildConfig, Boolean) -> Unit,
    onInspectRunLogs: (Long) -> Unit,
    onDownloadRunApk: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(if (initialTab == "apk") 1 else 0) }
    var patInput by remember { mutableStateOf("") }
    var commitMessage by remember { mutableStateOf("Update from Vikku Code") }
    var newRepoName by remember { mutableStateOf("") }
    var newRepoPrivate by remember { mutableStateOf(false) }
    var showCreateRepoDialog by remember { mutableStateOf(false) }
    var newBranchName by remember { mutableStateOf("") }
    var showBranchDialog by remember { mutableStateOf(false) }

    // APK Builder fields
    var isHtmlWrapper by remember(activeProject) { mutableStateOf(activeProject?.type != "android") }
    var appName by remember(activeProject) { mutableStateOf(activeProject?.name ?: "Vikku WebApp") }
    var packageId by remember { mutableStateOf("com.vikkucode.webapp") }
    var versionName by remember { mutableStateOf("1.0.0") }
    var splashHex by remember { mutableStateOf("#0B1220") }
    var splashTitle by remember { mutableStateOf("Starting...") }
    var permInternet by remember { mutableStateOf(true) }
    var permCamera by remember { mutableStateOf(false) }
    var permLocation by remember { mutableStateOf(false) }
    var permVibrate by remember { mutableStateOf(false) }
    var pickedIconUri by remember { mutableStateOf<Uri?>(null) }

    val iconPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        pickedIconUri = uri
    }

    LaunchedEffect(activeProject?.githubRepoFullName) {
        if (gitState.isSignedIn && !activeProject?.githubRepoFullName.isNullOrBlank()) {
            onRefreshBranchesAndRuns()
        }
    }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        TopAppBar(
            title = { Text("GitHub & APK Builder") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                if (gitState.isSignedIn) {
                    TextButton(onClick = onSignOut) { Text("Sign Out") }
                }
            }
        )

        if (gitState.isBusy) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        gitState.errorMessage?.let { err ->
            Surface(
                color = VikkuCoral.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, VikkuCoral),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(err, color = VikkuCoral, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
            }
        }
        gitState.statusMessage?.let { msg ->
            Surface(
                color = VikkuEmerald.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, VikkuEmerald),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(msg, color = VikkuEmerald, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
            }
        }

        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Git & GitHub") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("APK Builder") })
        }

        if (selectedTab == 0) {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!gitState.isSignedIn) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Connect GitHub Account", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Enter a GitHub Personal Access Token (classic or fine-grained with repo & workflow scopes). Stored encrypted in Android Keystore.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = patInput,
                                    onValueChange = { patInput = it },
                                    label = { Text("GitHub Personal Access Token") },
                                    visualTransformation = PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("github_pat_input")
                                )
                                Button(
                                    onClick = { onSignIn(patInput); patInput = "" },
                                    enabled = patInput.isNotBlank() && !gitState.isBusy,
                                    modifier = Modifier.fillMaxWidth().testTag("github_signin_btn")
                                ) {
                                    Text("Authenticate with GitHub")
                                }
                            }
                        }
                    }
                } else {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("@${gitState.username ?: "github"}", style = MaterialTheme.typography.titleMedium, color = VikkuCyan)
                                        Text(
                                            "Active Project: ${activeProject?.name ?: "None"}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    StatusPill(
                                        label = activeProject?.githubRepoFullName ?: "Unlinked",
                                        accent = if (activeProject?.githubRepoFullName != null) VikkuEmerald else VikkuAmber
                                    )
                                }

                                if (activeProject?.githubRepoFullName != null) {
                                    gitState.localStatus?.let { st ->
                                        Text(
                                            "Branch: ${st.branch} • Modified: ${st.modifiedFiles.size}, Added: ${st.addedFiles.size}, Deleted: ${st.deletedFiles.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    OutlinedTextField(
                                        value = commitMessage,
                                        onValueChange = { commitMessage = it },
                                        label = { Text("Commit message") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onCommitAndPush(commitMessage) },
                                            enabled = !gitState.isBusy,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.CloudUpload, null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Commit & Push")
                                        }
                                        OutlinedButton(
                                            onClick = onPull,
                                            enabled = !gitState.isBusy,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.CloudDownload, null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Pull")
                                        }
                                    }
                                    // Branches
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Branches (${gitState.branches.size})", style = MaterialTheme.typography.titleSmall)
                                        TextButton(onClick = { newBranchName = ""; showBranchDialog = true }) {
                                            Text("+ New Branch")
                                        }
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        gitState.branches.forEach { b ->
                                            FilterChip(
                                                selected = b.name == activeProject.githubBranch,
                                                onClick = { onSwitchBranch(b.name) },
                                                label = { Text(b.name, fontSize = 11.sp) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Your GitHub Repositories", style = MaterialTheme.typography.titleMedium)
                            Row {
                                TextButton(onClick = { newRepoName = activeProject?.name?.lowercase()?.replace(" ", "-") ?: ""; showCreateRepoDialog = true }) {
                                    Text("+ New Repo")
                                }
                                IconButton(onClick = onRefreshRepos) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Refresh repositories")
                                }
                            }
                        }
                    }

                    items(gitState.repos, key = { it.id }) { repo ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(repo.fullName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${if (repo.private) "Private" else "Public"} • ${repo.defaultBranch}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { onConnectRepo(repo) }) { Text("Link") }
                                TextButton(onClick = { onCloneRepo(repo) }) { Text("Clone") }
                            }
                        }
                    }
                }
            }
        } else {
            // APK BUILDER & GITHUB ACTIONS MONITOR
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Build Android APK via GitHub Actions", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Packages HTML/CSS/JS into an Android WebView Gradle app (or uses your native Gradle project) with .github/workflows/build.yml and builds a real APK on GitHub Actions.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = isHtmlWrapper, onClick = { isHtmlWrapper = true }, label = { Text("HTML → WebView APK") })
                                FilterChip(selected = !isHtmlWrapper, onClick = { isHtmlWrapper = false }, label = { Text("Native Android Gradle") })
                            }
                            if (isHtmlWrapper) {
                                OutlinedTextField(value = appName, onValueChange = { appName = it }, label = { Text("Application Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = packageId, onValueChange = { packageId = it }, label = { Text("Package ID (e.g. com.vikku.app)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(value = versionName, onValueChange = { versionName = it }, label = { Text("Version") }, singleLine = true, modifier = Modifier.weight(1f))
                                    OutlinedTextField(value = splashHex, onValueChange = { splashHex = it }, label = { Text("Splash Hex") }, singleLine = true, modifier = Modifier.weight(1f))
                                }
                                OutlinedTextField(value = splashTitle, onValueChange = { splashTitle = it }, label = { Text("Splash Screen Text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedButton(
                                    onClick = { iconPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Image, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (pickedIconUri == null) "Select App Icon (Photo Picker)" else "Custom Icon Selected")
                                }
                                Text("Supported Permissions", style = MaterialTheme.typography.labelLarge)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = permInternet, onCheckedChange = { permInternet = it })
                                    Text("INTERNET", fontSize = 12.sp)
                                    Spacer(Modifier.width(12.dp))
                                    Checkbox(checked = permCamera, onCheckedChange = { permCamera = it })
                                    Text("CAMERA", fontSize = 12.sp)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = permLocation, onCheckedChange = { permLocation = it })
                                    Text("LOCATION", fontSize = 12.sp)
                                    Spacer(Modifier.width(12.dp))
                                    Checkbox(checked = permVibrate, onCheckedChange = { permVibrate = it })
                                    Text("VIBRATE", fontSize = 12.sp)
                                }
                            }

                            Button(
                                onClick = {
                                    onBuildApk(
                                        ApkBuildConfig(
                                            appName = appName,
                                            packageId = packageId,
                                            versionName = versionName,
                                            splashBackgroundHex = splashHex,
                                            splashTitle = splashTitle,
                                            permInternet = permInternet,
                                            permCamera = permCamera,
                                            permLocation = permLocation,
                                            permVibrate = permVibrate,
                                            customIconUri = pickedIconUri
                                        ),
                                        isHtmlWrapper
                                    )
                                },
                                enabled = !gitState.isBusy,
                                modifier = Modifier.fillMaxWidth().testTag("build_apk_btn")
                            ) {
                                Icon(Icons.Default.RocketLaunch, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Push & Build APK on GitHub Actions")
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("GitHub Actions Workflow Runs", style = MaterialTheme.typography.titleMedium)
                        IconButton(onClick = onRefreshBranchesAndRuns) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh build runs")
                        }
                    }
                }

                items(gitState.workflowRuns, key = { it.id }) { run ->
                    val statusColor = when (run.conclusion ?: run.status) {
                        "success" -> VikkuEmerald
                        "failure", "cancelled" -> VikkuCoral
                        else -> VikkuAmber
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(run.name ?: "Run #${run.id}", style = MaterialTheme.typography.titleSmall)
                                StatusPill(run.conclusion ?: run.status ?: "unknown", statusColor)
                            }
                            Text("Branch: ${run.headBranch ?: "-"} • ${run.createdAt ?: ""}", style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { onInspectRunLogs(run.id) }) { Text("Build Logs") }
                                if (run.conclusion == "success") {
                                    Button(onClick = { onDownloadRunApk(run.id) }) {
                                        Icon(Icons.Default.Download, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Download APK")
                                    }
                                }
                            }
                        }
                    }
                }

                if (gitState.selectedRunLogs.isNotBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, VikkuBlue)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Build Logs & Error Report", style = MaterialTheme.typography.titleSmall, color = VikkuCyan)
                                Spacer(Modifier.height(6.dp))
                                Text(gitState.selectedRunLogs, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                            }
                        }
                    }
                }

                if (buildHistory.isNotEmpty()) {
                    item { Text("Local Build History", style = MaterialTheme.typography.titleMedium) }
                    items(buildHistory, key = { it.id }) { rec ->
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${rec.projectName} (${rec.repoFullName})", style = MaterialTheme.typography.titleSmall)
                                    Text(rec.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill(rec.status, if (rec.status == "success") VikkuEmerald else VikkuAmber)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateRepoDialog) {
        AlertDialog(
            onDismissRequest = { showCreateRepoDialog = false },
            title = { Text("Create GitHub Repository") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newRepoName, onValueChange = { newRepoName = it }, label = { Text("Repository Name") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = newRepoPrivate, onCheckedChange = { newRepoPrivate = it })
                        Text("Private repository")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (newRepoName.isNotBlank()) onCreateAndConnectRepo(newRepoName, newRepoPrivate)
                    showCreateRepoDialog = false
                }) { Text("Create & Link") }
            },
            dismissButton = { TextButton(onClick = { showCreateRepoDialog = false }) { Text("Cancel") } }
        )
    }

    if (showBranchDialog) {
        AlertDialog(
            onDismissRequest = { showBranchDialog = false },
            title = { Text("Create New Branch") },
            text = {
                OutlinedTextField(value = newBranchName, onValueChange = { newBranchName = it }, label = { Text("Branch Name") }, singleLine = true)
            },
            confirmButton = {
                Button(onClick = {
                    if (newBranchName.isNotBlank()) onCreateBranch(newBranchName)
                    showBranchDialog = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showBranchDialog = false }) { Text("Cancel") } }
        )
    }
}
