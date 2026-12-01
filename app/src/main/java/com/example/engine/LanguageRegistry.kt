package com.example.engine

import androidx.compose.ui.graphics.Color

enum class ExecutionKind {
    WEB_PREVIEW,      // HTML, CSS, React HTML -> Live WebView
    JS_CONSOLE,       // JS, Node.js -> Local WebView V8 Console
    SQLITE_LOCAL,     // SQL -> Local Android SQLiteDatabase
    MARKDOWN_PREVIEW, // MD -> Rendered HTML Preview
    CLOUD_SANDBOX,    // Python, Java, C, C++, PHP, TypeScript -> Remote Sandbox Runner
    STATIC_INSPECT    // JSON, XML, Gradle, YAML -> Validation & Formatting
}

data class LanguageSpec(
    val id: String,
    val displayName: String,
    val shortBadge: String,
    val badgeColor: Color,
    val extensions: List<String>,
    val editorMode: String,
    val executionKind: ExecutionKind,
    val lineComment: String,
    val executionNote: String
)

object LanguageRegistry {
    val languages: List<LanguageSpec> = listOf(
        LanguageSpec("html", "HTML", "HTML", Color(0xFFE34F26), listOf("html", "htm"), "html", ExecutionKind.WEB_PREVIEW, "<!-- -->", "Runs locally in Live WebView"),
        LanguageSpec("css", "CSS", "CSS", Color(0xFF1572B6), listOf("css"), "css", ExecutionKind.WEB_PREVIEW, "/* */", "Previews with HTML in WebView"),
        LanguageSpec("javascript", "JavaScript", "JS", Color(0xFFF7DF1E), listOf("js", "mjs"), "javascript", ExecutionKind.JS_CONSOLE, "//", "Runs locally in V8 JS Engine"),
        LanguageSpec("typescript", "TypeScript", "TS", Color(0xFF3178C6), listOf("ts", "tsx"), "typescript", ExecutionKind.CLOUD_SANDBOX, "//", "Cloud Sandbox execution"),
        LanguageSpec("react", "React", "JSX", Color(0xFF61DAFB), listOf("jsx"), "javascript", ExecutionKind.WEB_PREVIEW, "//", "Runs in WebView with Babel"),
        LanguageSpec("nodejs", "Node.js", "NODE", Color(0xFF339933), listOf("cjs"), "javascript", ExecutionKind.CLOUD_SANDBOX, "//", "Cloud Sandbox / Local JS Console"),
        LanguageSpec("python", "Python", "PY", Color(0xFF3776AB), listOf("py"), "python", ExecutionKind.CLOUD_SANDBOX, "#", "Cloud Sandbox execution"),
        LanguageSpec("java", "Java", "JAVA", Color(0xFFEA2D2E), listOf("java"), "java", ExecutionKind.CLOUD_SANDBOX, "//", "Cloud Sandbox / Gradle APK"),
        LanguageSpec("c", "C", "C", Color(0xFF00599C), listOf("c", "h"), "c", ExecutionKind.CLOUD_SANDBOX, "//", "Cloud Sandbox execution"),
        LanguageSpec("cpp", "C++", "C++", Color(0xFF659AD2), listOf("cpp", "cc", "hpp"), "cpp", ExecutionKind.CLOUD_SANDBOX, "//", "Cloud Sandbox execution"),
        LanguageSpec("php", "PHP", "PHP", Color(0xFF777BB4), listOf("php"), "php", ExecutionKind.CLOUD_SANDBOX, "//", "Cloud Sandbox execution"),
        LanguageSpec("sql", "SQL", "SQL", Color(0xFF00758F), listOf("sql"), "sql", ExecutionKind.SQLITE_LOCAL, "--", "Runs locally on SQLite"),
        LanguageSpec("json", "JSON", "JSON", Color(0xFFF59E0B), listOf("json"), "json", ExecutionKind.STATIC_INSPECT, "", "Built-in JSON validator"),
        LanguageSpec("xml", "XML", "XML", Color(0xFFFB923C), listOf("xml"), "xml", ExecutionKind.STATIC_INSPECT, "<!-- -->", "Built-in XML validator"),
        LanguageSpec("markdown", "Markdown", "MD", Color(0xFF94A3B8), listOf("md", "markdown"), "markdown", ExecutionKind.MARKDOWN_PREVIEW, "", "Live Markdown preview"),
        LanguageSpec("kotlin", "Kotlin", "KT", Color(0xFF7F52FF), listOf("kt", "kts"), "java", ExecutionKind.STATIC_INSPECT, "//", "Builds via GitHub Actions Gradle")
    )

    val homeLanguageChips: List<LanguageSpec> = listOf(
        byId("javascript"), byId("python"), byId("c"), byId("cpp"),
        byId("html"), byId("css"), byId("java"), byId("php"),
        byId("react"), byId("nodejs"), byId("sql"), byId("typescript")
    )

    fun byId(id: String): LanguageSpec =
        languages.firstOrNull { it.id == id } ?: languages.first()

    fun detectFromFileName(fileName: String): LanguageSpec {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return languages.firstOrNull { ext in it.extensions }
            ?: LanguageSpec("text", "Plain Text", "TXT", Color(0xFF64748B), listOf("txt"), "text", ExecutionKind.STATIC_INSPECT, "#", "Plain text file")
    }
}
