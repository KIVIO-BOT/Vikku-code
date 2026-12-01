package com.example.engine

import android.database.sqlite.SQLiteDatabase
import java.io.File

data class SqlExecutionResult(
    val columns: List<String>,
    val rows: List<List<String>>,
    val statementsExecuted: Int,
    val affectedRows: Int,
    val durationMs: Long,
    val message: String,
    val error: String? = null
)

object LocalRuntimeEngine {

    fun executeSqlScript(sqlScript: String): SqlExecutionResult {
        val start = System.currentTimeMillis()
        var db: SQLiteDatabase? = null
        return try {
            db = SQLiteDatabase.create(null)
            val statements = splitSqlStatements(sqlScript)
            var lastCols = emptyList<String>()
            var lastRows = emptyList<List<String>>()
            var executed = 0
            var totalAffected = 0

            for (stmt in statements) {
                val trimmed = stmt.trim()
                if (trimmed.isEmpty()) continue
                val upper = trimmed.uppercase()
                if (upper.startsWith("SELECT") || upper.startsWith("PRAGMA") || upper.startsWith("WITH") || upper.startsWith("EXPLAIN")) {
                    db.rawQuery(trimmed, null).use { cursor ->
                        lastCols = cursor.columnNames.toList()
                        val rows = mutableListOf<List<String>>()
                        while (cursor.moveToNext() && rows.size < 250) {
                            val row = (0 until cursor.columnCount).map { idx ->
                                cursor.getString(idx) ?: "NULL"
                            }
                            rows.add(row)
                        }
                        lastRows = rows
                    }
                } else {
                    db.execSQL(trimmed)
                    if (upper.startsWith("INSERT") || upper.startsWith("UPDATE") || upper.startsWith("DELETE")) {
                        db.rawQuery("SELECT changes()", null).use { c ->
                            if (c.moveToFirst()) totalAffected += c.getInt(0)
                        }
                    }
                }
                executed++
            }
            val elapsed = System.currentTimeMillis() - start
            val summary = if (lastCols.isNotEmpty()) {
                "Executed $executed statement(s) • ${lastRows.size} row(s) returned in ${elapsed}ms"
            } else {
                "Executed $executed statement(s) • $totalAffected row(s) affected in ${elapsed}ms"
            }
            SqlExecutionResult(
                columns = lastCols,
                rows = lastRows,
                statementsExecuted = executed,
                affectedRows = totalAffected,
                durationMs = elapsed,
                message = summary
            )
        } catch (e: Exception) {
            SqlExecutionResult(
                columns = emptyList(),
                rows = emptyList(),
                statementsExecuted = 0,
                affectedRows = 0,
                durationMs = System.currentTimeMillis() - start,
                message = "SQL execution failed",
                error = e.localizedMessage ?: e.toString()
            )
        } finally {
            db?.close()
        }
    }

    private fun splitSqlStatements(sql: String): List<String> {
        val cleaned = sql.lines()
            .filterNot { it.trim().startsWith("--") }
            .joinToString("\n")
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inSingleQuote = false
        for (ch in cleaned) {
            if (ch == '\'') inSingleQuote = !inSingleQuote
            if (ch == ';' && !inSingleQuote) {
                result.add(current.toString())
                current.clear()
            } else {
                current.append(ch)
            }
        }
        if (current.isNotBlank()) result.add(current.toString())
        return result
    }

    fun buildPreviewHtml(
        projectDir: File,
        entryFileName: String,
        overrideContents: Map<String, String> = emptyMap(),
        desktopViewport: Boolean = false
    ): String {
        val diagnosticHook = """
<script>
(function(){
  if (window.__vikkuHooked) return;
  window.__vikkuHooked = true;
  window.addEventListener('error', function(e) {
    console.error('[RuntimeError] ' + e.message + ' (line ' + (e.lineno || 0) + ')');
  });
  window.addEventListener('unhandledrejection', function(e) {
    console.error('[PromiseRejection] ' + (e.reason && e.reason.message ? e.reason.message : e.reason));
  });
})();
</script>
""".trimIndent()

        val entryFile = File(projectDir, entryFileName)
        val raw = overrideContents[entryFileName]
            ?: if (entryFile.exists()) entryFile.readText() else ""

        if (entryFileName.endsWith(".md", ignoreCase = true) || entryFileName.endsWith(".markdown", ignoreCase = true)) {
            return renderMarkdownToHtml(raw)
        }

        if (!entryFileName.endsWith(".html", ignoreCase = true) && !entryFileName.endsWith(".htm", ignoreCase = true)) {
            // Find index.html if available
            val indexHtml = File(projectDir, "index.html")
            if (indexHtml.exists()) {
                return buildPreviewHtml(projectDir, "index.html", overrideContents, desktopViewport)
            }
            return """<!DOCTYPE html><html><body style="background:#0b1220;color:#e2e8f0;font-family:monospace;padding:16px;">
                <p>No HTML entry file found. Create <b>index.html</b> to render a live website preview.</p></body></html>"""
        }

        var html = raw
        // Inline local CSS <link rel="stylesheet" href="...">
        val cssLinkRegex = Regex("""<link\s+[^>]*href=["']([^"']+\.css)["'][^>]*>""", RegexOption.IGNORE_CASE)
        html = cssLinkRegex.replace(html) { match ->
            val href = match.groupValues[1]
            if (href.startsWith("http://") || href.startsWith("https://")) {
                match.value
            } else {
                val cssContent = readRelativeOverrideOrFile(projectDir, href, overrideContents)
                if (cssContent != null) "<style>\n$cssContent\n</style>" else match.value
            }
        }

        // Inline local JS/JSX <script src="..."> (preserving type="text/babel" if present)
        val scriptRegex = Regex("""<script([^>]*)src=["']([^"']+)["']([^>]*)>\s*</script>""", RegexOption.IGNORE_CASE)
        html = scriptRegex.replace(html) { match ->
            val before = match.groupValues[1]
            val src = match.groupValues[2]
            val after = match.groupValues[3]
            if (src.startsWith("http://") || src.startsWith("https://")) {
                match.value
            } else {
                val jsContent = readRelativeOverrideOrFile(projectDir, src, overrideContents)
                if (jsContent != null) "<script$before$after>\n$jsContent\n</script>" else match.value
            }
        }

        if (desktopViewport) {
            val viewportMeta = """<meta name="viewport" content="width=1280, initial-scale=0.35">"""
            val vpRegex = Regex("""<meta\s+name=["']viewport["'][^>]*>""", RegexOption.IGNORE_CASE)
            html = if (vpRegex.containsMatchIn(html)) {
                html.replace(vpRegex, viewportMeta)
            } else if (html.contains("<head>", ignoreCase = true)) {
                html.replaceFirst("<head>", "<head>\n$viewportMeta", ignoreCase = true)
            } else {
                "$viewportMeta\n$html"
            }
        }

        return if (html.contains("</head>", ignoreCase = true)) {
            html.replaceFirst("</head>", "$diagnosticHook\n</head>", ignoreCase = true)
        } else {
            "$diagnosticHook\n$html"
        }
    }

    private fun readRelativeOverrideOrFile(
        projectDir: File,
        relativePath: String,
        overrides: Map<String, String>
    ): String? {
        val clean = relativePath.trimStart('/', '.', '\\')
        overrides[clean]?.let { return it }
        val file = File(projectDir, clean)
        if (file.canonicalPath.startsWith("${projectDir.canonicalPath}${File.separator}") && file.exists() && file.isFile) {
            return file.readText()
        }
        return null
    }

    fun renderMarkdownToHtml(markdown: String): String {
        val escaped = markdown
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        val lines = escaped.lines()
        val body = StringBuilder()
        var inCode = false
        for (line in lines) {
            if (line.trim().startsWith("```")) {
                body.append(if (inCode) "</code></pre>" else "<pre><code>")
                inCode = !inCode
                continue
            }
            if (inCode) {
                body.append(line).append("\n")
                continue
            }
            when {
                line.startsWith("### ") -> body.append("<h3>").append(line.drop(4)).append("</h3>")
                line.startsWith("## ") -> body.append("<h2>").append(line.drop(3)).append("</h2>")
                line.startsWith("# ") -> body.append("<h1>").append(line.drop(2)).append("</h1>")
                line.startsWith("- ") || line.startsWith("* ") -> body.append("<li>").append(line.drop(2)).append("</li>")
                line.isBlank() -> body.append("<br/>")
                else -> {
                    var p = line
                        .replace(Regex("""\*\*(.+?)\*\*"""), "<b>$1</b>")
                        .replace(Regex("""`([^`]+)`"""), "<code>$1</code>")
                    body.append("<p>").append(p).append("</p>")
                }
            }
        }
        return """<!DOCTYPE html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
<style>body{background:#0b1220;color:#e2e8f0;font-family:system-ui,sans-serif;padding:20px;line-height:1.6}
h1,h2,h3{color:#38bdf8;margin:12px 0 6px}pre{background:#151f32;padding:12px;border-radius:10px;overflow-x:auto}
code{font-family:monospace;color:#7dd3fc}li{margin-left:20px}</style></head><body>$body</body></html>"""
    }
}
