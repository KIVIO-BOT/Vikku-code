package com.example.data.local

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class WorkspaceFileNode(
    val name: String,
    val relativePath: String,
    val absolutePath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val children: List<WorkspaceFileNode> = emptyList()
)

data class ProjectSearchHit(
    val relativePath: String,
    val absolutePath: String,
    val lineNumber: Int,
    val linePreview: String
)

data class DownloadEntry(
    val name: String,
    val absolutePath: String,
    val sizeBytes: Long,
    val lastModified: Long
)

class WorkspaceManager(
    private val context: Context,
    private val dao: IdeDao
) {
    val workspaceRoot: File = File(context.filesDir, "vikku_workspace").apply { mkdirs() }
    val projectsRoot: File = File(workspaceRoot, "projects").apply { mkdirs() }
    val downloadsRoot: File = File(context.filesDir, "vikku_downloads").apply { mkdirs() }
    val trashRoot: File = File(context.filesDir, "vikku_trash").apply { mkdirs() }

    private fun resolveSafeChild(baseDir: File, relativePath: String): File {
        val cleaned = relativePath.trim().trimStart('/', '\\')
        if (cleaned.isEmpty()) return baseDir
        val target = File(baseDir, cleaned)
        val baseCanonical = baseDir.canonicalPath
        val targetCanonical = target.canonicalPath
        if (targetCanonical != baseCanonical && !targetCanonical.startsWith("$baseCanonical${File.separator}")) {
            throw SecurityException("Path escapes workspace boundary: $relativePath")
        }
        return target
    }

    suspend fun ensureStarterProjects(): ProjectEntity = withContext(Dispatchers.IO) {
        val firstWeb = ProjectEntity(
            id = "vikku-web-starter",
            name = "Vikku Web Studio",
            type = "web",
            description = "Responsive HTML5, CSS3 & JavaScript interactive web workspace",
            rootPath = File(projectsRoot, "vikku-web-starter").absolutePath,
            isFavorite = true
        )
        val webDir = File(firstWeb.rootPath)
        if (!webDir.exists() || (webDir.listFiles()?.isEmpty() != false)) {
            webDir.mkdirs()
            File(webDir, "index.html").writeText(
                """<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>Vikku Code • Live Web App</title>
  <link rel="stylesheet" href="styles.css" />
</head>
<body>
  <main class="shell">
    <header class="hero">
      <span class="badge">&lt;/&gt; VIKKU CODE</span>
      <h1>Build Fast on Mobile</h1>
      <p>Edit HTML, CSS, and JavaScript live with instant preview &amp; console inspection.</p>
      <div class="actions">
        <button id="countBtn" class="btn-primary">Run Action (0)</button>
        <button id="themeBtn" class="btn-ghost">Toggle Accent</button>
      </div>
    </header>
    <section class="grid" id="cards"></section>
  </main>
  <script src="app.js"></script>
</body>
</html>
""".trimIndent()
            )
            File(webDir, "styles.css").writeText(
                """* { box-sizing: border-box; margin: 0; padding: 0; }
:root {
  --bg: #070d1a;
  --card: #111b2e;
  --accent: #2589ff;
  --text: #f1f5f9;
  --muted: #94a3b8;
}
body {
  font-family: system-ui, -apple-system, sans-serif;
  background: radial-gradient(circle at top right, #0f274e, var(--bg));
  color: var(--text);
  min-height: 100vh;
  padding: 24px;
}
.shell { max-width: 780px; margin: 0 auto; }
.hero {
  background: var(--card);
  border: 1px solid #22324f;
  border-radius: 18px;
  padding: 24px;
  margin-bottom: 18px;
}
.badge {
  display: inline-block;
  font-size: 12px;
  font-weight: 700;
  color: #38bdf8;
  background: rgba(37,137,255,0.16);
  padding: 6px 10px;
  border-radius: 999px;
  margin-bottom: 12px;
}
h1 { font-size: 28px; margin-bottom: 8px; }
p { color: var(--muted); line-height: 1.5; margin-bottom: 16px; }
.actions { display: flex; gap: 10px; flex-wrap: wrap; }
button {
  border: none;
  border-radius: 10px;
  padding: 10px 16px;
  font-weight: 600;
  cursor: pointer;
}
.btn-primary { background: var(--accent); color: #fff; }
.btn-ghost { background: #1c2a45; color: var(--text); }
.grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(180px, 1fr)); gap: 12px; }
.tile {
  background: var(--card);
  border: 1px solid #22324f;
  border-radius: 14px;
  padding: 16px;
}
.tile h3 { font-size: 15px; margin-bottom: 6px; color: #38bdf8; }
.tile p { font-size: 13px; margin: 0; }
""".trimIndent()
            )
            File(webDir, "app.js").writeText(
                """const features = [
  { title: "Code Editor", desc: "Syntax highlight, IntelliSense & folding" },
  { title: "Live Preview", desc: "Mobile & Desktop viewport inspection" },
  { title: "Vikku AI", desc: "Agentic code edits with diff approval" }
];

const cards = document.getElementById("cards");
cards.innerHTML = features.map(f =>
  '<article class="tile"><h3>' + f.title + '</h3><p>' + f.desc + '</p></article>'
).join("");

let count = 0;
const countBtn = document.getElementById("countBtn");
countBtn.addEventListener("click", () => {
  count++;
  countBtn.textContent = "Run Action (" + count + ")";
  console.log("Vikku Web Studio button clicked:", count);
});

const accents = ["#2589ff", "#22c55e", "#a855f7", "#06b6d4"];
let accentIdx = 0;
document.getElementById("themeBtn").addEventListener("click", () => {
  accentIdx = (accentIdx + 1) % accents.length;
  document.documentElement.style.setProperty("--accent", accents[accentIdx]);
  console.info("Accent updated to", accents[accentIdx]);
});
""".trimIndent()
            )
            dao.upsertProject(firstWeb)
        } else if (dao.getProjectById(firstWeb.id) == null) {
            dao.upsertProject(firstWeb)
        }

        val sqlProject = ProjectEntity(
            id = "vikku-sql-js-lab",
            name = "SQL & JS Lab",
            type = "sql",
            description = "Local SQLite queries, JavaScript algorithms & Markdown notes",
            rootPath = File(projectsRoot, "vikku-sql-js-lab").absolutePath
        )
        val sqlDir = File(sqlProject.rootPath)
        if (!sqlDir.exists() || (sqlDir.listFiles()?.isEmpty() != false)) {
            sqlDir.mkdirs()
            File(sqlDir, "queries.sql").writeText(
                """-- Runs directly on Vikku Code's local SQLite engine!
CREATE TABLE developers (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  name TEXT NOT NULL,
  language TEXT NOT NULL,
  stars INTEGER DEFAULT 0
);

INSERT INTO developers (name, language, stars) VALUES
  ('Aarav', 'Kotlin', 140),
  ('Priya', 'TypeScript', 215),
  ('Vikram', 'Python', 180);

SELECT name, language, stars
FROM developers
ORDER BY stars DESC;
""".trimIndent()
            )
            File(sqlDir, "algorithms.js").writeText(
                """// Runs in local V8 JavaScript Console
function fibonacci(n) {
  const seq = [0, 1];
  for (let i = 2; i < n; i++) {
    seq.push(seq[i - 1] + seq[i - 2]);
  }
  return seq.slice(0, n);
}

console.log("Fibonacci(10):", JSON.stringify(fibonacci(10)));
console.log("Timestamp:", new Date().toISOString());
""".trimIndent()
            )
            File(sqlDir, "README.md").writeText(
                """# SQL & JS Lab

- Open `queries.sql` and tap **Run** to execute queries on the built-in SQLite runtime.
- Open `algorithms.js` and tap **Run** to inspect console output.
""".trimIndent()
            )
            dao.upsertProject(sqlProject)
        } else if (dao.getProjectById(sqlProject.id) == null) {
            dao.upsertProject(sqlProject)
        }

        dao.getProjectById(firstWeb.id) ?: firstWeb
    }

    suspend fun createProjectFromTemplate(
        name: String,
        templateId: String
    ): ProjectEntity = withContext(Dispatchers.IO) {
        val cleanName = name.trim().ifBlank { "Untitled Project" }
        val slug = cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "project" }
        val id = "$slug-${UUID.randomUUID().toString().take(6)}"
        val dir = File(projectsRoot, id).apply { mkdirs() }

        val type = when (templateId) {
            "html_starter", "login_dashboard", "react_cdn" -> "web"
            "node_api" -> "node"
            "python_cli" -> "python"
            "java_app" -> "java"
            "cpp_app" -> "cpp"
            "sql_lab" -> "sql"
            "android_webview" -> "android"
            else -> "web"
        }

        when (templateId) {
            "login_dashboard" -> {
                File(dir, "index.html").writeText(
                    """<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>$cleanName</title>
  <link rel="stylesheet" href="style.css" />
</head>
<body>
  <div class="auth-card" id="authView">
    <h2>Welcome Back</h2>
    <p class="sub">Sign in to access your workspace</p>
    <input id="email" type="email" placeholder="developer@vikkucode.dev" />
    <input id="password" type="password" placeholder="Password (min 4 chars)" />
    <button id="loginBtn">Sign In</button>
    <p id="authError" class="err"></p>
  </div>
  <div class="dashboard hidden" id="dashView">
    <nav class="topbar">
      <strong>$cleanName</strong>
      <button id="logoutBtn">Sign Out</button>
    </nav>
    <section class="stats">
      <div class="stat"><span>Active Builds</span><strong>12</strong></div>
      <div class="stat"><span>Open PRs</span><strong>4</strong></div>
      <div class="stat"><span>Test Pass</span><strong>99.2%</strong></div>
    </section>
  </div>
  <script src="main.js"></script>
</body>
</html>
""".trimIndent()
                )
                File(dir, "style.css").writeText(
                    """* { box-sizing: border-box; font-family: system-ui, sans-serif; }
body { margin: 0; background: #09111f; color: #f8fafc; min-height: 100vh; display: grid; place-items: center; padding: 16px; }
.auth-card, .dashboard { width: 100%; max-width: 420px; background: #131e33; border: 1px solid #243554; border-radius: 16px; padding: 24px; }
.hidden { display: none; }
input { width: 100%; padding: 12px; margin: 8px 0; border-radius: 10px; border: 1px solid #2c4063; background: #0b1424; color: #fff; }
button { width: 100%; padding: 12px; border: none; border-radius: 10px; background: #2589ff; color: #fff; font-weight: 600; cursor: pointer; margin-top: 8px; }
.sub { color: #94a3b8; font-size: 14px; }
.err { color: #f87171; font-size: 13px; min-height: 18px; }
.topbar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 16px; }
.topbar button { width: auto; padding: 8px 12px; margin: 0; background: #1e293b; }
.stats { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; }
.stat { background: #0b1424; padding: 12px; border-radius: 12px; text-align: center; }
.stat span { display: block; font-size: 11px; color: #94a3b8; }
.stat strong { font-size: 18px; color: #38bdf8; }
""".trimIndent()
                )
                File(dir, "main.js").writeText(
                    """const authView = document.getElementById("authView");
const dashView = document.getElementById("dashView");
const authError = document.getElementById("authError");

document.getElementById("loginBtn").addEventListener("click", () => {
  const email = document.getElementById("email").value.trim();
  const pass = document.getElementById("password").value;
  if (!email.includes("@") || pass.length < 4) {
    authError.textContent = "Enter a valid email and 4+ character password.";
    return;
  }
  authError.textContent = "";
  authView.classList.add("hidden");
  dashView.classList.remove("hidden");
  console.log("Authenticated user:", email);
});

document.getElementById("logoutBtn").addEventListener("click", () => {
  dashView.classList.add("hidden");
  authView.classList.remove("hidden");
});
""".trimIndent()
                )
            }
            "react_cdn" -> {
                File(dir, "index.html").writeText(
                    """<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>$cleanName (React)</title>
  <script crossorigin src="https://unpkg.com/react@18/umd/react.development.js"></script>
  <script crossorigin src="https://unpkg.com/react-dom@18/umd/react-dom.development.js"></script>
  <script src="https://unpkg.com/@babel/standalone/babel.min.js"></script>
  <style>
    body { margin: 0; font-family: system-ui, sans-serif; background: #0a101d; color: #f1f5f9; padding: 24px; }
    .card { max-width: 460px; margin: 0 auto; background: #131c31; border: 1px solid #263757; border-radius: 16px; padding: 20px; }
    button { background: #2589ff; color: white; border: none; padding: 10px 16px; border-radius: 10px; font-weight: 600; cursor: pointer; }
  </style>
</head>
<body>
  <div id="root"></div>
  <script type="text/babel" src="App.jsx"></script>
</body>
</html>
""".trimIndent()
                )
                File(dir, "App.jsx").writeText(
                    """function App() {
  const [tasks, setTasks] = React.useState(["Configure Vikku Code", "Ship Mobile App"]);
  const [input, setInput] = React.useState("");

  const addTask = () => {
    if (!input.trim()) return;
    setTasks([...tasks, input.trim()]);
    setInput("");
  };

  return (
    <div className="card">
      <h2>$cleanName</h2>
      <div style={{ display: "flex", gap: "8px", marginBottom: "12px" }}>
        <input
          value={input}
          onChange={e => setInput(e.target.value)}
          placeholder="New task..."
          style={{ flex: 1, padding: "10px", borderRadius: "8px", border: "1px solid #334155", background: "#09101d", color: "#fff" }}
        />
        <button onClick={addTask}>Add</button>
      </div>
      <ul>
        {tasks.map((t, i) => <li key={i} style={{ marginBottom: "6px" }}>{t}</li>)}
      </ul>
    </div>
  );
}

ReactDOM.createRoot(document.getElementById("root")).render(<App />);
""".trimIndent()
                )
            }
            "python_cli" -> {
                File(dir, "main.py").writeText(
                    """# Python Starter Project
def greet(name: str) -> str:
    return f"Hello from {name} in Vikku Code!"

if __name__ == "__main__":
    languages = ["Python", "Kotlin", "TypeScript", "SQL"]
    print(greet("$cleanName"))
    for idx, lang in enumerate(languages, 1):
        print(f"{idx}. {lang}")
""".trimIndent()
                )
            }
            "java_app" -> {
                File(dir, "Main.java").writeText(
                    """public class Main {
    public static void main(String[] args) {
        System.out.println("Hello from $cleanName!");
        for (int i = 1; i <= 5; i++) {
            System.out.println("Step " + i);
        }
    }
}
""".trimIndent()
                )
            }
            "cpp_app" -> {
                File(dir, "main.cpp").writeText(
                    """#include <iostream>
#include <vector>
using namespace std;

int main() {
    vector<int> nums = {1, 2, 3, 5, 8};
    cout << "Vikku Code C++: $cleanName" << endl;
    for (int n : nums) {
        cout << n << " ";
    }
    cout << endl;
    return 0;
}
""".trimIndent()
                )
            }
            "node_api" -> {
                File(dir, "package.json").writeText(
                    """{
  "name": "$slug",
  "version": "1.0.0",
  "main": "server.js",
  "scripts": { "start": "node server.js" }
}
""".trimIndent()
                )
                File(dir, "server.js").writeText(
                    """// Node.js / Express style handler
function handleRequest(req) {
  return {
    status: 200,
    service: "$cleanName",
    timestamp: new Date().toISOString()
  };
}

console.log(JSON.stringify(handleRequest({ path: "/health" }), null, 2));
""".trimIndent()
                )
            }
            "sql_lab" -> {
                File(dir, "schema.sql").writeText(
                    """CREATE TABLE notes (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  title TEXT NOT NULL,
  done INTEGER DEFAULT 0
);
INSERT INTO notes (title, done) VALUES ('Setup Vikku Code', 1), ('Test SQLite', 0);
SELECT * FROM notes;
""".trimIndent()
                )
            }
            else -> {
                File(dir, "index.html").writeText(
                    """<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>$cleanName</title>
  <link rel="stylesheet" href="styles.css" />
</head>
<body>
  <div class="container">
    <h1>$cleanName</h1>
    <p>Created with Vikku Code.</p>
    <button onclick="sayHi()">Test Script</button>
  </div>
  <script src="script.js"></script>
</body>
</html>
""".trimIndent()
                )
                File(dir, "styles.css").writeText(
                    """body { font-family: system-ui, sans-serif; background: #0b1220; color: #f1f5f9; padding: 24px; }
.container { max-width: 640px; margin: 0 auto; background: #151f32; padding: 24px; border-radius: 16px; border: 1px solid #24334f; }
button { background: #2589ff; color: #fff; border: none; padding: 10px 16px; border-radius: 10px; font-weight: 600; cursor: pointer; }
""".trimIndent()
                )
                File(dir, "script.js").writeText(
                    """function sayHi() {
  console.log("Hello from $cleanName!");
  alert("Hello from $cleanName!");
}
""".trimIndent()
                )
            }
        }

        val entity = ProjectEntity(
            id = id,
            name = cleanName,
            type = type,
            description = "$templateId workspace",
            rootPath = dir.absolutePath
        )
        dao.upsertProject(entity)
        entity
    }

    suspend fun getFileTree(project: ProjectEntity): WorkspaceFileNode = withContext(Dispatchers.IO) {
        val root = File(project.rootPath).apply { mkdirs() }
        buildTreeRecursive(root, root)
    }

    private fun buildTreeRecursive(root: File, current: File): WorkspaceFileNode {
        val rel = if (current.canonicalPath == root.canonicalPath) "" else current.relativeTo(root).path.replace('\\', '/')
        val children = if (current.isDirectory) {
            current.listFiles()
                ?.filter { it.name != ".vikku_git_snapshot" }
                ?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
                ?.map { buildTreeRecursive(root, it) }
                ?: emptyList()
        } else {
            emptyList()
        }
        return WorkspaceFileNode(
            name = current.name,
            relativePath = rel,
            absolutePath = current.absolutePath,
            isDirectory = current.isDirectory,
            sizeBytes = if (current.isFile) current.length() else 0L,
            lastModified = current.lastModified(),
            children = children
        )
    }

    suspend fun listFlatFiles(project: ProjectEntity): List<String> = withContext(Dispatchers.IO) {
        val root = File(project.rootPath)
        if (!root.exists()) return@withContext emptyList()
        root.walkTopDown()
            .filter { it.isFile && !it.path.contains(".vikku_git_snapshot") }
            .map { it.relativeTo(root).path.replace('\\', '/') }
            .sorted()
            .toList()
    }

    suspend fun readFile(project: ProjectEntity, relativePath: String): String = withContext(Dispatchers.IO) {
        val file = resolveSafeChild(File(project.rootPath), relativePath)
        if (!file.exists() || !file.isFile) throw IllegalArgumentException("File not found: $relativePath")
        file.readText()
    }

    suspend fun readAbsoluteFile(absolutePath: String): String = withContext(Dispatchers.IO) {
        val file = File(absolutePath)
        if (!file.exists() || !file.isFile) throw IllegalArgumentException("File not found")
        file.readText()
    }

    suspend fun writeFile(project: ProjectEntity, relativePath: String, content: String): File = withContext(Dispatchers.IO) {
        val file = resolveSafeChild(File(project.rootPath), relativePath)
        file.parentFile?.mkdirs()
        file.writeText(content)
        recordFileOpened(project.id, file.absolutePath, relativePath, file.name)
        file
    }

    suspend fun createFolder(project: ProjectEntity, relativePath: String): File = withContext(Dispatchers.IO) {
        val folder = resolveSafeChild(File(project.rootPath), relativePath)
        folder.mkdirs()
        folder
    }

    suspend fun renameFileOrFolder(
        project: ProjectEntity,
        relativePath: String,
        newName: String
    ): File = withContext(Dispatchers.IO) {
        val cleanNew = newName.trim()
        require(cleanNew.isNotEmpty() && !cleanNew.contains('/') && !cleanNew.contains('\\')) {
            "Invalid file name"
        }
        val source = resolveSafeChild(File(project.rootPath), relativePath)
        val target = File(source.parentFile ?: File(project.rootPath), cleanNew)
        val baseCanonical = File(project.rootPath).canonicalPath
        if (!target.canonicalPath.startsWith("$baseCanonical${File.separator}")) {
            throw SecurityException("Invalid rename path")
        }
        if (target.exists()) throw IllegalStateException("$cleanNew already exists")
        if (!source.renameTo(target)) throw IllegalStateException("Could not rename ${source.name}")
        dao.deleteFileRecord(source.absolutePath)
        target
    }

    suspend fun copyFileOrFolder(
        project: ProjectEntity,
        sourceRelativePath: String,
        targetFolderRelativePath: String
    ): File = withContext(Dispatchers.IO) {
        val root = File(project.rootPath)
        val source = resolveSafeChild(root, sourceRelativePath)
        val destFolder = resolveSafeChild(root, targetFolderRelativePath).apply { mkdirs() }
        var dest = File(destFolder, source.name)
        if (dest.exists()) {
            val base = source.nameWithoutExtension
            val ext = if (source.extension.isNotEmpty()) ".${source.extension}" else ""
            dest = File(destFolder, "${base}_copy$ext")
        }
        source.copyRecursively(dest, overwrite = true)
        dest
    }

    suspend fun moveFileOrFolder(
        project: ProjectEntity,
        sourceRelativePath: String,
        targetFolderRelativePath: String
    ): File = withContext(Dispatchers.IO) {
        val root = File(project.rootPath)
        val source = resolveSafeChild(root, sourceRelativePath)
        val destFolder = resolveSafeChild(root, targetFolderRelativePath).apply { mkdirs() }
        val dest = File(destFolder, source.name)
        if (dest.exists()) throw IllegalStateException("Destination already contains ${source.name}")
        source.copyRecursively(dest, overwrite = false)
        source.deleteRecursively()
        dao.deleteFileRecord(source.absolutePath)
        dest
    }

    suspend fun moveToRecycleBin(project: ProjectEntity, relativePath: String) = withContext(Dispatchers.IO) {
        val root = File(project.rootPath)
        val target = resolveSafeChild(root, relativePath)
        if (!target.exists()) return@withContext

        val trashId = UUID.randomUUID().toString()
        val trashItemDir = File(trashRoot, trashId).apply { mkdirs() }
        val trashedFile = File(trashItemDir, target.name)
        val size = if (target.isFile) target.length() else target.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        target.copyRecursively(trashedFile, overwrite = true)
        target.deleteRecursively()
        dao.deleteFileRecord(target.absolutePath)

        dao.insertRecycleBinItem(
            RecycleBinEntity(
                id = trashId,
                originalName = target.name,
                originalProjectId = project.id,
                originalRelativePath = relativePath,
                trashPath = trashedFile.absolutePath,
                isDirectory = trashedFile.isDirectory,
                sizeBytes = size
            )
        )
    }

    suspend fun restoreFromRecycleBin(item: RecycleBinEntity): Boolean = withContext(Dispatchers.IO) {
        val project = dao.getProjectById(item.originalProjectId) ?: return@withContext false
        val root = File(project.rootPath)
        val dest = resolveSafeChild(root, item.originalRelativePath)
        val src = File(item.trashPath)
        if (!src.exists()) {
            dao.deleteRecycleBinItem(item.id)
            return@withContext false
        }
        dest.parentFile?.mkdirs()
        src.copyRecursively(dest, overwrite = true)
        src.parentFile?.deleteRecursively()
        dao.deleteRecycleBinItem(item.id)
        true
    }

    suspend fun permanentlyDeleteTrashItem(item: RecycleBinEntity) = withContext(Dispatchers.IO) {
        File(item.trashPath).parentFile?.deleteRecursively()
        dao.deleteRecycleBinItem(item.id)
    }

    suspend fun emptyRecycleBin() = withContext(Dispatchers.IO) {
        trashRoot.listFiles()?.forEach { it.deleteRecursively() }
        dao.clearRecycleBin()
    }

    suspend fun deleteProject(project: ProjectEntity) = withContext(Dispatchers.IO) {
        File(project.rootPath).deleteRecursively()
        dao.deleteFileRecordsForProject(project.id)
        dao.deleteProject(project.id)
    }

    suspend fun recordFileOpened(
        projectId: String,
        absolutePath: String,
        relativePath: String,
        fileName: String
    ) = withContext(Dispatchers.IO) {
        val existing = dao.getFileRecord(absolutePath)
        dao.upsertFileRecord(
            FileRecordEntity(
                absolutePath = absolutePath,
                projectId = projectId,
                relativePath = relativePath,
                fileName = fileName,
                isFavorite = existing?.isFavorite ?: false,
                lastOpenedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun toggleFileFavorite(
        projectId: String,
        absolutePath: String,
        relativePath: String,
        fileName: String
    ): Boolean = withContext(Dispatchers.IO) {
        val existing = dao.getFileRecord(absolutePath)
        val nextFav = !(existing?.isFavorite ?: false)
        dao.upsertFileRecord(
            FileRecordEntity(
                absolutePath = absolutePath,
                projectId = projectId,
                relativePath = relativePath,
                fileName = fileName,
                isFavorite = nextFav,
                lastOpenedAt = System.currentTimeMillis()
            )
        )
        nextFav
    }

    suspend fun searchInProject(project: ProjectEntity, query: String): List<ProjectSearchHit> =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) return@withContext emptyList()
            val root = File(project.rootPath)
            if (!root.exists()) return@withContext emptyList()
            val hits = mutableListOf<ProjectSearchHit>()
            root.walkTopDown()
                .filter { it.isFile && it.length() < 512_000 && !it.path.contains(".vikku_git_snapshot") }
                .forEach { file ->
                    val rel = file.relativeTo(root).path.replace('\\', '/')
                    runCatching {
                        file.bufferedReader().useLines { lines ->
                            lines.forEachIndexed { idx, line ->
                                if (line.contains(query, ignoreCase = true) && hits.size < 150) {
                                    hits.add(
                                        ProjectSearchHit(
                                            relativePath = rel,
                                            absolutePath = file.absolutePath,
                                            lineNumber = idx + 1,
                                            linePreview = line.trim().take(120)
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            hits
        }

    suspend fun importZipAsProject(zipUri: Uri, projectName: String? = null): ProjectEntity =
        withContext(Dispatchers.IO) {
            val fileName = resolveDisplayName(zipUri)?.removeSuffix(".zip") ?: "Imported Project"
            val finalName = projectName?.takeIf { it.isNotBlank() } ?: fileName
            val id = "zip-${UUID.randomUUID().toString().take(8)}"
            val destDir = File(projectsRoot, id).apply { mkdirs() }
            val destCanonical = destDir.canonicalPath

            context.contentResolver.openInputStream(zipUri)?.use { input ->
                ZipInputStream(BufferedInputStream(input)).use { zis ->
                    var entry: ZipEntry? = zis.nextEntry
                    while (entry != null) {
                        val outFile = File(destDir, entry.name)
                        val outCanonical = outFile.canonicalPath
                        if (!outCanonical.startsWith("$destCanonical${File.separator}") && outCanonical != destCanonical) {
                            throw SecurityException("Blocked unsafe zip entry: ${entry.name}")
                        }
                        if (entry.isDirectory) {
                            outFile.mkdirs()
                        } else {
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { fos ->
                                zis.copyTo(fos)
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } ?: throw IllegalStateException("Could not open ZIP stream")

            // If zip wrapped everything inside a single top folder, keep structure intact
            val detectedType = detectProjectType(destDir)
            val project = ProjectEntity(
                id = id,
                name = finalName,
                type = detectedType,
                description = "Imported from ZIP",
                rootPath = destDir.absolutePath
            )
            dao.upsertProject(project)
            project
        }

    suspend fun extractZipIntoProject(project: ProjectEntity, zipUri: Uri): Int =
        withContext(Dispatchers.IO) {
            val destDir = File(project.rootPath)
            val destCanonical = destDir.canonicalPath
            var count = 0
            context.contentResolver.openInputStream(zipUri)?.use { input ->
                ZipInputStream(BufferedInputStream(input)).use { zis ->
                    var entry: ZipEntry? = zis.nextEntry
                    while (entry != null) {
                        val outFile = File(destDir, entry.name)
                        val outCanonical = outFile.canonicalPath
                        if (!outCanonical.startsWith("$destCanonical${File.separator}") && outCanonical != destCanonical) {
                            throw SecurityException("Blocked unsafe zip entry: ${entry.name}")
                        }
                        if (entry.isDirectory) {
                            outFile.mkdirs()
                        } else {
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                            count++
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }
            count
        }

    suspend fun exportProjectToZipUri(project: ProjectEntity, outUri: Uri): Long =
        withContext(Dispatchers.IO) {
            val root = File(project.rootPath)
            context.contentResolver.openOutputStream(outUri)?.use { os ->
                ZipOutputStream(BufferedOutputStream(os)).use { zos ->
                    root.walkTopDown()
                        .filter { it.isFile && !it.path.contains(".vikku_git_snapshot") }
                        .forEach { file ->
                            val entryName = file.relativeTo(root).path.replace('\\', '/')
                            zos.putNextEntry(ZipEntry(entryName))
                            file.inputStream().use { it.copyTo(zos) }
                            zos.closeEntry()
                        }
                }
            } ?: throw IllegalStateException("Could not write export ZIP")
            val archiveCopy = File(downloadsRoot, "${project.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.zip")
            archiveCopy.outputStream().use { os ->
                ZipOutputStream(BufferedOutputStream(os)).use { zos ->
                    root.walkTopDown()
                        .filter { it.isFile && !it.path.contains(".vikku_git_snapshot") }
                        .forEach { file ->
                            val entryName = file.relativeTo(root).path.replace('\\', '/')
                            zos.putNextEntry(ZipEntry(entryName))
                            file.inputStream().use { it.copyTo(zos) }
                            zos.closeEntry()
                        }
                }
            }
            archiveCopy.length()
        }

    suspend fun importSingleFileFromSaf(project: ProjectEntity, fileUri: Uri): String =
        withContext(Dispatchers.IO) {
            val name = resolveDisplayName(fileUri) ?: "imported_${System.currentTimeMillis()}.txt"
            val dest = resolveSafeChild(File(project.rootPath), name)
            context.contentResolver.openInputStream(fileUri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: throw IllegalStateException("Unable to read selected file")
            dest.relativeTo(File(project.rootPath)).path.replace('\\', '/')
        }

    suspend fun importSafTreeAsProject(treeUri: Uri): ProjectEntity = withContext(Dispatchers.IO) {
        val docId = DocumentsContract.getTreeDocumentId(treeUri)
        val folderName = docId.substringAfterLast(':').substringAfterLast('/').ifBlank { "SAF Workspace" }
        val id = "saf-${UUID.randomUUID().toString().take(8)}"
        val destDir = File(projectsRoot, id).apply { mkdirs() }
        copySafDocumentTree(treeUri, docId, destDir)
        val project = ProjectEntity(
            id = id,
            name = folderName,
            type = detectProjectType(destDir),
            description = "Imported via Storage Access Framework",
            rootPath = destDir.absolutePath
        )
        dao.upsertProject(project)
        project
    }

    private fun copySafDocumentTree(treeUri: Uri, parentDocId: String, destDir: File) {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val childId = cursor.getString(0)
                val name = cursor.getString(1) ?: continue
                val mime = cursor.getString(2) ?: ""
                if (name.startsWith(".git") || name == "build" || name == ".gradle") continue
                val outTarget = File(destDir, name)
                if (!outTarget.canonicalPath.startsWith("${destDir.canonicalPath}${File.separator}")) continue
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    outTarget.mkdirs()
                    copySafDocumentTree(treeUri, childId, outTarget)
                } else {
                    val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                    context.contentResolver.openInputStream(fileUri)?.use { input ->
                        outTarget.outputStream().use { output -> input.copyTo(output) }
                    }
                }
            }
        }
    }

    suspend fun listDownloads(): List<DownloadEntry> = withContext(Dispatchers.IO) {
        downloadsRoot.listFiles()
            ?.filter { it.isFile }
            ?.sortedByDescending { it.lastModified() }
            ?.map {
                DownloadEntry(
                    name = it.name,
                    absolutePath = it.absolutePath,
                    sizeBytes = it.length(),
                    lastModified = it.lastModified()
                )
            } ?: emptyList()
    }

    suspend fun deleteDownload(path: String) = withContext(Dispatchers.IO) {
        val target = File(path)
        if (target.canonicalPath.startsWith("${downloadsRoot.canonicalPath}${File.separator}")) {
            target.delete()
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    return cursor.getString(0)
                }
            }
        return uri.lastPathSegment
    }

    private fun detectProjectType(dir: File): String {
        val names = dir.walkTopDown().maxDepth(3).map { it.name.lowercase() }.toSet()
        return when {
            names.contains("build.gradle.kts") || names.contains("build.gradle") -> "android"
            names.any { it.endsWith(".html") } -> "web"
            names.any { it.endsWith(".py") } -> "python"
            names.any { it.endsWith(".java") } -> "java"
            names.any { it.endsWith(".cpp") || it.endsWith(".c") } -> "cpp"
            names.any { it.endsWith(".sql") } -> "sql"
            else -> "multi"
        }
    }
}
