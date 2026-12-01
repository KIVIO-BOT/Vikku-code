package com.example.engine

import com.example.data.local.ProjectEntity
import com.example.data.local.WorkspaceManager
import com.example.data.remote.GitHubRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class TerminalLine(
    val text: String,
    val isError: Boolean = false,
    val isAccent: Boolean = false
)

data class TerminalSession(
    val id: String,
    val title: String,
    val currentRelDir: String = "",
    val lines: List<TerminalLine> = listOf(
        TerminalLine("Vikku Code Workspace Shell • Type 'help' for commands.", isAccent = true)
    ),
    val history: List<String> = emptyList()
)

class TerminalEngine(
    private val workspace: WorkspaceManager,
    private val gitHubRepository: GitHubRepository
) {
    suspend fun execute(
        session: TerminalSession,
        project: ProjectEntity,
        rawCommand: String,
        onRunJs: suspend (String) -> String,
        onWorkspaceMutated: suspend () -> Unit
    ): Pair<TerminalSession, Boolean> = withContext(Dispatchers.IO) {
        val trimmed = rawCommand.trim()
        if (trimmed.isEmpty()) return@withContext session to false

        val projectRoot = File(project.rootPath).apply { mkdirs() }
        var cwd = resolveInProject(projectRoot, session.currentRelDir) ?: projectRoot

        val promptPath = if (session.currentRelDir.isBlank()) "~/${project.name}" else "~/${project.name}/${session.currentRelDir}"
        val newLines = session.lines.toMutableList()
        newLines.add(TerminalLine("$promptPath $ $trimmed", isAccent = true))
        val newHistory = (session.history + trimmed).takeLast(60)

        val parts = tokenize(trimmed)
        val cmd = parts.firstOrNull()?.lowercase().orEmpty()
        val args = parts.drop(1)
        var nextRelDir = session.currentRelDir
        var clearRequested = false

        when (cmd) {
            "clear", "cls" -> {
                clearRequested = true
            }
            "help" -> {
                newLines.add(TerminalLine("Workspace Commands: pwd, ls [-la], cd <dir>, cat <file>, head <file>, tail <file>, mkdir <dir>, touch <file>, rm <path>, cp <src> <dst>, mv <src> <dst>, find <name>, grep <text> [file], tree, wc <file>, echo <text>"))
                newLines.add(TerminalLine("Dev Commands: sql <query>, js <expr>, format <file>, validate <file>"))
                newLines.add(TerminalLine("Git Commands: git status, git branch, git pull, git commit -m \"msg\", git push"))
                newLines.add(TerminalLine("Note: Android apps cannot spawn unbundled Linux binaries (gcc/python3); use the Run button's Cloud Sandbox for Python/C/C++/Java/PHP."))
            }
            "pwd" -> {
                newLines.add(TerminalLine(cwd.absolutePath))
            }
            "ls", "dir" -> {
                val targetArg = args.firstOrNull { !it.startsWith("-") }
                val targetDir = if (targetArg != null) resolveInProject(cwd, targetArg, projectRoot) else cwd
                if (targetDir == null || !targetDir.exists()) {
                    newLines.add(TerminalLine("ls: cannot access '$targetArg': No such file or directory", isError = true))
                } else {
                    val showHidden = args.any { it.contains("a") }
                    val showLong = args.any { it.contains("l") }
                    val entries = targetDir.listFiles()
                        ?.filter { (showHidden || !it.name.startsWith(".")) && it.name != ".vikku_git_snapshot" }
                        ?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
                        .orEmpty()
                    if (entries.isEmpty()) {
                        newLines.add(TerminalLine("(empty directory)"))
                    } else if (showLong) {
                        entries.forEach { f ->
                            val kind = if (f.isDirectory) "d" else "-"
                            newLines.add(TerminalLine("$kind  ${f.length().toString().padStart(8)}  ${f.name}${if (f.isDirectory) "/" else ""}"))
                        }
                    } else {
                        newLines.add(TerminalLine(entries.joinToString("   ") { if (it.isDirectory) "${it.name}/" else it.name }))
                    }
                }
            }
            "cd" -> {
                val target = args.firstOrNull() ?: ""
                val resolved = if (target.isEmpty() || target == "~") projectRoot else resolveInProject(cwd, target, projectRoot)
                if (resolved == null || !resolved.exists() || !resolved.isDirectory) {
                    newLines.add(TerminalLine("cd: $target: No such directory inside project", isError = true))
                } else {
                    nextRelDir = if (resolved.canonicalPath == projectRoot.canonicalPath) "" else resolved.relativeTo(projectRoot).path.replace('\\', '/')
                }
            }
            "cat" -> {
                val target = args.firstOrNull()
                val file = target?.let { resolveInProject(cwd, it, projectRoot) }
                if (file == null || !file.isFile) {
                    newLines.add(TerminalLine("cat: ${target ?: ""}: File not found", isError = true))
                } else {
                    file.readText().lines().take(200).forEach { newLines.add(TerminalLine(it)) }
                }
            }
            "head" -> {
                val file = args.firstOrNull()?.let { resolveInProject(cwd, it, projectRoot) }
                if (file == null || !file.isFile) newLines.add(TerminalLine("head: file not found", isError = true))
                else file.readText().lines().take(15).forEach { newLines.add(TerminalLine(it)) }
            }
            "tail" -> {
                val file = args.firstOrNull()?.let { resolveInProject(cwd, it, projectRoot) }
                if (file == null || !file.isFile) newLines.add(TerminalLine("tail: file not found", isError = true))
                else file.readText().lines().takeLast(15).forEach { newLines.add(TerminalLine(it)) }
            }
            "mkdir" -> {
                val name = args.firstOrNull()
                val dir = name?.let { resolveInProject(cwd, it, projectRoot) }
                if (dir == null) newLines.add(TerminalLine("mkdir: missing or invalid path", isError = true))
                else {
                    dir.mkdirs()
                    onWorkspaceMutated()
                    newLines.add(TerminalLine("Created directory: $name"))
                }
            }
            "touch" -> {
                val name = args.firstOrNull()
                val file = name?.let { resolveInProject(cwd, it, projectRoot) }
                if (file == null) newLines.add(TerminalLine("touch: missing or invalid file name", isError = true))
                else {
                    file.parentFile?.mkdirs()
                    if (!file.exists()) file.writeText("")
                    onWorkspaceMutated()
                    newLines.add(TerminalLine("Touched $name"))
                }
            }
            "rm" -> {
                val name = args.firstOrNull { !it.startsWith("-") }
                val target = name?.let { resolveInProject(cwd, it, projectRoot) }
                if (target == null || !target.exists() || target.canonicalPath == projectRoot.canonicalPath) {
                    newLines.add(TerminalLine("rm: cannot remove '$name'", isError = true))
                } else {
                    val rel = target.relativeTo(projectRoot).path.replace('\\', '/')
                    workspace.moveToRecycleBin(project, rel)
                    onWorkspaceMutated()
                    newLines.add(TerminalLine("Moved '$rel' to Recycle Bin"))
                }
            }
            "cp" -> {
                if (args.size < 2) newLines.add(TerminalLine("Usage: cp <src> <dst>", isError = true))
                else {
                    val src = resolveInProject(cwd, args[0], projectRoot)
                    val dst = resolveInProject(cwd, args[1], projectRoot)
                    if (src == null || !src.exists() || dst == null) newLines.add(TerminalLine("cp: invalid path", isError = true))
                    else {
                        src.copyRecursively(dst, overwrite = true)
                        onWorkspaceMutated()
                        newLines.add(TerminalLine("Copied ${args[0]} -> ${args[1]}"))
                    }
                }
            }
            "mv" -> {
                if (args.size < 2) newLines.add(TerminalLine("Usage: mv <src> <dst>", isError = true))
                else {
                    val src = resolveInProject(cwd, args[0], projectRoot)
                    val dst = resolveInProject(cwd, args[1], projectRoot)
                    if (src == null || !src.exists() || dst == null) newLines.add(TerminalLine("mv: invalid path", isError = true))
                    else {
                        src.copyRecursively(dst, overwrite = true)
                        src.deleteRecursively()
                        onWorkspaceMutated()
                        newLines.add(TerminalLine("Moved ${args[0]} -> ${args[1]}"))
                    }
                }
            }
            "tree" -> {
                projectRoot.walkTopDown()
                    .filter { !it.path.contains(".vikku_git_snapshot") }
                    .take(80)
                    .forEach { f ->
                        if (f.canonicalPath != projectRoot.canonicalPath) {
                            val rel = f.relativeTo(projectRoot).path.replace('\\', '/')
                            newLines.add(TerminalLine(if (f.isDirectory) "$rel/" else rel))
                        }
                    }
            }
            "find" -> {
                val pattern = args.firstOrNull().orEmpty()
                val matches = projectRoot.walkTopDown()
                    .filter { it.name.contains(pattern, ignoreCase = true) && !it.path.contains(".vikku_git_snapshot") }
                    .take(50)
                    .toList()
                if (matches.isEmpty()) newLines.add(TerminalLine("No matching files"))
                else matches.forEach { newLines.add(TerminalLine(it.relativeTo(projectRoot).path.replace('\\', '/'))) }
            }
            "grep" -> {
                val q = args.firstOrNull()
                if (q.isNullOrBlank()) newLines.add(TerminalLine("Usage: grep <query>", isError = true))
                else {
                    val hits = workspace.searchInProject(project, q)
                    if (hits.isEmpty()) newLines.add(TerminalLine("No matches for '$q'"))
                    else hits.take(40).forEach { newLines.add(TerminalLine("${it.relativePath}:${it.lineNumber}: ${it.linePreview}")) }
                }
            }
            "wc" -> {
                val file = args.firstOrNull()?.let { resolveInProject(cwd, it, projectRoot) }
                if (file == null || !file.isFile) newLines.add(TerminalLine("wc: file not found", isError = true))
                else {
                    val txt = file.readText()
                    val words = txt.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.size
                    newLines.add(TerminalLine("${txt.lines().size} lines  $words words  ${file.length()} bytes  ${file.name}"))
                }
            }
            "echo" -> newLines.add(TerminalLine(trimmed.removePrefix("echo").trim()))
            "sql" -> {
                val query = trimmed.removePrefix("sql").trim()
                if (query.isEmpty()) newLines.add(TerminalLine("Usage: sql SELECT ...", isError = true))
                else {
                    val res = LocalRuntimeEngine.executeSqlScript(query)
                    if (res.error != null) newLines.add(TerminalLine(res.error, isError = true))
                    else {
                        newLines.add(TerminalLine(res.message))
                        if (res.columns.isNotEmpty()) {
                            newLines.add(TerminalLine(res.columns.joinToString(" | "), isAccent = true))
                            res.rows.take(25).forEach { r -> newLines.add(TerminalLine(r.joinToString(" | "))) }
                        }
                    }
                }
            }
            "js" -> {
                val expr = trimmed.removePrefix("js").trim()
                if (expr.isEmpty()) newLines.add(TerminalLine("Usage: js <expression>", isError = true))
                else newLines.add(TerminalLine(onRunJs(expr)))
            }
            "format" -> {
                val file = args.firstOrNull()?.let { resolveInProject(cwd, it, projectRoot) }
                if (file == null || !file.isFile) newLines.add(TerminalLine("format: file not found", isError = true))
                else {
                    val spec = LanguageRegistry.detectFromFileName(file.name)
                    CodeFormatter.formatForLanguage(file.readText(), spec.id)
                        .onSuccess { formatted ->
                            file.writeText(formatted)
                            onWorkspaceMutated()
                            newLines.add(TerminalLine("Formatted ${file.name} (${spec.displayName})"))
                        }
                        .onFailure { err -> newLines.add(TerminalLine("Format error: ${err.message}", isError = true)) }
                }
            }
            "validate" -> {
                val file = args.firstOrNull()?.let { resolveInProject(cwd, it, projectRoot) }
                if (file == null || !file.isFile) newLines.add(TerminalLine("validate: file not found", isError = true))
                else {
                    when (file.extension.lowercase()) {
                        "json" -> CodeFormatter.formatJson(file.readText())
                            .onSuccess { newLines.add(TerminalLine("Valid JSON: ${file.name}")) }
                            .onFailure { newLines.add(TerminalLine("JSON Error: ${it.message}", isError = true)) }
                        "xml" -> CodeFormatter.validateXml(file.readText())
                            .onSuccess { newLines.add(TerminalLine("Valid XML: ${file.name}")) }
                            .onFailure { newLines.add(TerminalLine("XML Error: ${it.message}", isError = true)) }
                        else -> newLines.add(TerminalLine("Validated ${file.name} (${file.length()} bytes)"))
                    }
                }
            }
            "git" -> {
                val sub = args.firstOrNull()?.lowercase().orEmpty()
                when (sub) {
                    "status" -> {
                        val st = gitHubRepository.computeLocalStatus(project)
                        newLines.add(TerminalLine("On branch ${st.branch} • Remote: ${st.repoFullName ?: "not linked"}"))
                        if (!st.hasChanges) newLines.add(TerminalLine("Working tree clean"))
                        else {
                            st.modifiedFiles.forEach { newLines.add(TerminalLine("  modified: $it")) }
                            st.addedFiles.forEach { newLines.add(TerminalLine("  untracked: $it")) }
                            st.deletedFiles.forEach { newLines.add(TerminalLine("  deleted: $it")) }
                        }
                    }
                    "branch" -> {
                        val repo = project.githubRepoFullName
                        if (repo == null) newLines.add(TerminalLine("* ${project.githubBranch ?: "main"} (local)"))
                        else {
                            gitHubRepository.listBranches(repo)
                                .onSuccess { list -> list.forEach { b -> newLines.add(TerminalLine(if (b.name == project.githubBranch) "* ${b.name}" else "  ${b.name}")) } }
                                .onFailure { newLines.add(TerminalLine("git branch error: ${it.message}", isError = true)) }
                        }
                    }
                    "pull" -> {
                        gitHubRepository.pullChanges(project)
                            .onSuccess { count ->
                                onWorkspaceMutated()
                                newLines.add(TerminalLine("Pulled $count file(s) from ${project.githubRepoFullName}"))
                            }
                            .onFailure { newLines.add(TerminalLine("git pull failed: ${it.message}", isError = true)) }
                    }
                    "push", "commit" -> {
                        val msgIdx = args.indexOf("-m")
                        val msg = if (msgIdx >= 0 && msgIdx + 1 < args.size) args[msgIdx + 1] else "Update from Vikku Code Terminal"
                        gitHubRepository.commitAndPush(project, msg)
                            .onSuccess { sha -> newLines.add(TerminalLine("Committed & pushed to GitHub (${sha.take(7)})")) }
                            .onFailure { newLines.add(TerminalLine("git $sub failed: ${it.message}", isError = true)) }
                    }
                    else -> newLines.add(TerminalLine("Supported git subcommands: status, branch, pull, commit -m \"msg\", push"))
                }
            }
            "python", "python3", "gcc", "g++", "javac", "java", "node", "npm", "php" -> {
                newLines.add(
                    TerminalLine(
                        "Android restriction: '$cmd' is not bundled as a local native binary. Open the file in Editor and tap 'Cloud Run' to execute it in the Cloud Sandbox.",
                        isError = true
                    )
                )
            }
            else -> {
                newLines.add(TerminalLine("$cmd: command not found. Type 'help' for supported workspace & git commands.", isError = true))
            }
        }

        val finalLines = if (clearRequested) {
            listOf(TerminalLine("Terminal cleared.", isAccent = true))
        } else {
            newLines.takeLast(300)
        }

        session.copy(
            currentRelDir = nextRelDir,
            lines = finalLines,
            history = newHistory
        ) to true
    }

    private fun resolveInProject(base: File, rel: String, projectRoot: File = base): File? {
        val target = File(base, rel)
        return runCatching {
            val c = target.canonicalPath
            val r = projectRoot.canonicalPath
            if (c == r || c.startsWith("$r${File.separator}")) target else null
        }.getOrNull()
    }

    private fun tokenize(input: String): List<String> {
        val tokens = mutableListOf<String>()
        val sb = StringBuilder()
        var quote: Char? = null
        for (ch in input) {
            when {
                quote != null -> {
                    if (ch == quote) quote = null else sb.append(ch)
                }
                ch == '"' || ch == '\'' -> quote = ch
                ch.isWhitespace() -> {
                    if (sb.isNotEmpty()) {
                        tokens.add(sb.toString())
                        sb.clear()
                    }
                }
                else -> sb.append(ch)
            }
        }
        if (sb.isNotEmpty()) tokens.add(sb.toString())
        return tokens
    }
}
