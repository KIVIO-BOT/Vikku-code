package com.example.data.remote

import android.util.Base64
import com.example.core.SecureTokenStore
import com.example.data.local.IdeDao
import com.example.data.local.ProjectEntity
import com.example.data.local.WorkspaceManager
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.json.JSONObject
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

data class LocalGitStatus(
    val branch: String,
    val repoFullName: String?,
    val modifiedFiles: List<String>,
    val addedFiles: List<String>,
    val deletedFiles: List<String>
) {
    val hasChanges: Boolean get() = modifiedFiles.isNotEmpty() || addedFiles.isNotEmpty() || deletedFiles.isNotEmpty()
}

class GitHubRepository(
    private val tokenStore: SecureTokenStore,
    private val workspace: WorkspaceManager,
    private val dao: IdeDao
) {
    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val api: GitHubApi = Retrofit.Builder()
        .baseUrl("https://api.github.com/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(GitHubApi::class.java)

    private fun authHeader(): String {
        val token = tokenStore.getGitHubToken()
            ?: throw IllegalStateException("GitHub account not connected. Sign in with a Personal Access Token first.")
        return "Bearer $token"
    }

    suspend fun signInWithToken(token: String): Result<GitHubUserDto> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = token.trim()
            require(clean.isNotEmpty()) { "Token cannot be empty" }
            val user = api.getAuthenticatedUser("Bearer $clean")
            tokenStore.saveGitHubToken(clean)
            tokenStore.saveGitHubUser(user.login, user.avatarUrl)
            user
        }
    }

    fun signOut() = tokenStore.clearGitHubToken()

    fun currentUsername(): String? = tokenStore.getGitHubUser()

    fun isSignedIn(): Boolean = tokenStore.getGitHubToken() != null

    suspend fun listRepositories(): Result<List<GitHubRepoDto>> = withContext(Dispatchers.IO) {
        runCatching { api.listUserRepos(authHeader()) }
    }

    suspend fun createRepository(name: String, description: String, isPrivate: Boolean): Result<GitHubRepoDto> =
        withContext(Dispatchers.IO) {
            runCatching {
                api.createRepo(
                    authHeader(),
                    CreateRepoRequest(name = name.trim(), description = description.trim(), private = isPrivate)
                )
            }
        }

    suspend fun listBranches(repoFullName: String): Result<List<GitHubBranchDto>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val (owner, repo) = splitRepo(repoFullName)
                api.listBranches(authHeader(), owner, repo)
            }
        }

    suspend fun createBranch(repoFullName: String, newBranch: String, fromBranch: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val (owner, repo) = splitRepo(repoFullName)
                val auth = authHeader()
                val baseRef = api.getBranchRef(auth, owner, repo, fromBranch)
                api.createRef(
                    auth,
                    owner,
                    repo,
                    CreateRefRequest(ref = "refs/heads/${newBranch.trim()}", sha = baseRef.obj.sha)
                )
                newBranch.trim()
            }
        }

    suspend fun cloneRepository(repo: GitHubRepoDto): Result<ProjectEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val (owner, name) = splitRepo(repo.fullName)
            val auth = authHeader()
            val response = api.downloadZipball(auth, owner, name, repo.defaultBranch)
            if (!response.isSuccessful) {
                throw IllegalStateException("GitHub clone failed (HTTP ${response.code()})")
            }
            val body = response.body() ?: throw IllegalStateException("Empty repository archive")
            val projectId = "gh-${name.lowercase().replace(Regex("[^a-z0-9]+"), "-")}-${UUID.randomUUID().toString().take(5)}"
            val destDir = File(workspace.projectsRoot, projectId).apply { mkdirs() }
            val destCanonical = destDir.canonicalPath

            body.byteStream().use { raw ->
                ZipInputStream(BufferedInputStream(raw)).use { zis ->
                    var entry: ZipEntry? = zis.nextEntry
                    while (entry != null) {
                        // GitHub zipballs have a top-level "<owner>-<repo>-<sha>/" prefix
                        val stripped = entry.name.substringAfter('/', "")
                        if (stripped.isNotEmpty()) {
                            val outFile = File(destDir, stripped)
                            if (outFile.canonicalPath.startsWith("$destCanonical${File.separator}")) {
                                if (entry.isDirectory) {
                                    outFile.mkdirs()
                                } else {
                                    outFile.parentFile?.mkdirs()
                                    FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }

            saveSnapshot(destDir)
            val entity = ProjectEntity(
                id = projectId,
                name = repo.name,
                type = detectType(destDir),
                description = repo.description ?: "Cloned from ${repo.fullName}",
                rootPath = destDir.absolutePath,
                githubRepoFullName = repo.fullName,
                githubBranch = repo.defaultBranch
            )
            dao.upsertProject(entity)
            entity
        }
    }

    suspend fun pullChanges(project: ProjectEntity): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val fullName = project.githubRepoFullName
                ?: throw IllegalStateException("Project is not linked to a GitHub repository.")
            val branch = project.githubBranch ?: "main"
            val (owner, repo) = splitRepo(fullName)
            val response = api.downloadZipball(authHeader(), owner, repo, branch)
            if (!response.isSuccessful) throw IllegalStateException("Pull failed (HTTP ${response.code()})")
            val body = response.body() ?: throw IllegalStateException("Empty archive from GitHub")
            val destDir = File(project.rootPath)
            val destCanonical = destDir.canonicalPath
            var updatedCount = 0

            body.byteStream().use { raw ->
                ZipInputStream(BufferedInputStream(raw)).use { zis ->
                    var entry: ZipEntry? = zis.nextEntry
                    while (entry != null) {
                        val stripped = entry.name.substringAfter('/', "")
                        if (stripped.isNotEmpty()) {
                            val outFile = File(destDir, stripped)
                            if (outFile.canonicalPath.startsWith("$destCanonical${File.separator}")) {
                                if (entry.isDirectory) {
                                    outFile.mkdirs()
                                } else {
                                    outFile.parentFile?.mkdirs()
                                    FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                                    updatedCount++
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }
            saveSnapshot(destDir)
            updatedCount
        }
    }

    suspend fun commitAndPush(
        project: ProjectEntity,
        commitMessage: String,
        sourceOverrideDir: File? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val fullName = project.githubRepoFullName
                ?: throw IllegalStateException("Connect a GitHub repository first.")
            val branch = project.githubBranch ?: "main"
            val (owner, repo) = splitRepo(fullName)
            val auth = authHeader()

            val headRef = api.getBranchRef(auth, owner, repo, branch)
            val parentCommit = api.getCommit(auth, owner, repo, headRef.obj.sha)

            val uploadRoot = sourceOverrideDir ?: File(project.rootPath)
            val treeEntries = mutableListOf<GitTreeEntryInput>()
            uploadRoot.walkTopDown()
                .filter { it.isFile && !it.path.contains(".vikku_git_snapshot") && !it.path.contains(".git/") }
                .forEach { file ->
                    val rel = file.relativeTo(uploadRoot).path.replace('\\', '/')
                    val encoded = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
                    val blob = api.createBlob(auth, owner, repo, CreateBlobRequest(content = encoded, encoding = "base64"))
                    treeEntries.add(GitTreeEntryInput(path = rel, sha = blob.sha))
                }

            require(treeEntries.isNotEmpty()) { "No files to commit." }

            val newTree = api.createTree(
                auth,
                owner,
                repo,
                CreateTreeRequest(baseTree = parentCommit.tree.sha, tree = treeEntries)
            )
            val newCommit = api.createCommit(
                auth,
                owner,
                repo,
                CreateCommitRequest(
                    message = commitMessage.trim().ifBlank { "Update from Vikku Code" },
                    tree = newTree.sha,
                    parents = listOf(headRef.obj.sha)
                )
            )
            api.updateBranchRef(auth, owner, repo, branch, UpdateRefRequest(sha = newCommit.sha))

            if (sourceOverrideDir == null) {
                saveSnapshot(uploadRoot)
                dao.upsertProject(project.copy(lastCommitSha = newCommit.sha))
            }
            newCommit.sha
        }
    }

    suspend fun computeLocalStatus(project: ProjectEntity): LocalGitStatus = withContext(Dispatchers.IO) {
        val root = File(project.rootPath)
        val snapshot = loadSnapshot(root)
        val current = mutableMapOf<String, String>()
        root.walkTopDown()
            .filter { it.isFile && !it.path.contains(".vikku_git_snapshot") }
            .forEach { file ->
                val rel = file.relativeTo(root).path.replace('\\', '/')
                current[rel] = sha256(file.readBytes())
            }
        val modified = current.filter { (k, v) -> snapshot.containsKey(k) && snapshot[k] != v }.keys.sorted()
        val added = current.filter { (k, _) -> !snapshot.containsKey(k) }.keys.sorted()
        val deleted = snapshot.filter { (k, _) -> !current.containsKey(k) }.keys.sorted()
        LocalGitStatus(
            branch = project.githubBranch ?: "main",
            repoFullName = project.githubRepoFullName,
            modifiedFiles = modified,
            addedFiles = added,
            deletedFiles = deleted
        )
    }

    suspend fun listWorkflowRuns(repoFullName: String): Result<List<WorkflowRunDto>> = withContext(Dispatchers.IO) {
        runCatching {
            val (owner, repo) = splitRepo(repoFullName)
            api.listWorkflowRuns(authHeader(), owner, repo).workflowRuns
        }
    }

    suspend fun getRunJobsAndLogs(repoFullName: String, runId: Long): Result<Pair<List<WorkflowJobDto>, String>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val (owner, repo) = splitRepo(repoFullName)
                val auth = authHeader()
                val jobs = api.listRunJobs(auth, owner, repo, runId).jobs
                val logText = buildString {
                    for (job in jobs) {
                        appendLine("=== Job: ${job.name} (${job.conclusion ?: job.status}) ===")
                        for (step in job.steps) {
                            appendLine("  [${step.conclusion ?: step.status}] ${step.number}. ${step.name}")
                        }
                        runCatching {
                            val logResp = api.downloadJobLogs(auth, owner, repo, job.id)
                            if (logResp.isSuccessful) {
                                val raw = logResp.body()?.string().orEmpty()
                                if (raw.isNotBlank()) {
                                    appendLine(raw.lines().takeLast(80).joinToString("\n"))
                                }
                            }
                        }
                    }
                }
                jobs to logText
            }
        }

    suspend fun downloadApkArtifact(repoFullName: String, runId: Long): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val (owner, repo) = splitRepo(repoFullName)
                val auth = authHeader()
                val artifacts = api.listRunArtifacts(auth, owner, repo, runId).artifacts
                val apkArtifact = artifacts.firstOrNull { !it.expired }
                    ?: throw IllegalStateException("No APK artifact found for run #$runId")
                val resp = api.downloadArtifactZip(auth, owner, repo, apkArtifact.id)
                if (!resp.isSuccessful) throw IllegalStateException("Artifact download failed (HTTP ${resp.code()})")
                val body = resp.body() ?: throw IllegalStateException("Empty artifact stream")

                var extractedApk: File? = null
                body.byteStream().use { raw ->
                    ZipInputStream(BufferedInputStream(raw)).use { zis ->
                        var entry: ZipEntry? = zis.nextEntry
                        while (entry != null) {
                            if (!entry.isDirectory && entry.name.endsWith(".apk", ignoreCase = true)) {
                                val outName = "${repo}_run${runId}_${File(entry.name).name}"
                                val outFile = File(workspace.downloadsRoot, outName)
                                FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                                extractedApk = outFile
                                break
                            }
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                }
                extractedApk ?: throw IllegalStateException("ZIP artifact did not contain an .apk file")
            }
        }

    private fun saveSnapshot(root: File) {
        val obj = JSONObject()
        root.walkTopDown()
            .filter { it.isFile && !it.path.contains(".vikku_git_snapshot") }
            .forEach { file ->
                val rel = file.relativeTo(root).path.replace('\\', '/')
                obj.put(rel, sha256(file.readBytes()))
            }
        File(root, ".vikku_git_snapshot").writeText(obj.toString())
    }

    private fun loadSnapshot(root: File): Map<String, String> {
        val file = File(root, ".vikku_git_snapshot")
        if (!file.exists()) return emptyMap()
        return runCatching {
            val obj = JSONObject(file.readText())
            obj.keys().asSequence().associateWith { obj.getString(it) }
        }.getOrDefault(emptyMap())
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun splitRepo(fullName: String): Pair<String, String> {
        val parts = fullName.trim().split("/")
        require(parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
            "Repository must be in owner/repo format"
        }
        return parts[0] to parts[1]
    }

    private fun detectType(dir: File): String {
        val names = dir.walkTopDown().maxDepth(2).map { it.name.lowercase() }.toSet()
        return when {
            names.contains("build.gradle.kts") || names.contains("build.gradle") -> "android"
            names.any { it.endsWith(".html") } -> "web"
            else -> "multi"
        }
    }
}
