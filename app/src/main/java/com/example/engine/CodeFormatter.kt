package com.example.engine

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import org.xml.sax.InputSource
import java.io.StringReader
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.UUID
import javax.xml.parsers.DocumentBuilderFactory

data class RegexMatchItem(
    val fullMatch: String,
    val start: Int,
    val end: Int,
    val groups: List<String>
)

object CodeFormatter {

    fun formatForLanguage(code: String, languageId: String, tabSize: Int = 2): Result<String> {
        return when (languageId.lowercase()) {
            "json" -> formatJson(code, tabSize)
            "html", "xml" -> formatXmlOrHtml(code, tabSize)
            "css" -> formatCss(code, tabSize)
            "javascript", "typescript", "react", "nodejs", "java", "c", "cpp", "php", "kotlin" ->
                formatBraceLanguage(code, tabSize)
            "sql" -> formatSql(code)
            else -> Result.success(code.lines().joinToString("\n") { it.trimEnd() })
        }
    }

    fun formatJson(input: String, indentSpaces: Int = 2, sortKeys: Boolean = false): Result<String> = runCatching {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return@runCatching ""
        when {
            trimmed.startsWith("{") -> {
                val obj = JSONObject(trimmed)
                val normalized = if (sortKeys) sortJsonObject(obj) else obj
                normalized.toString(indentSpaces)
            }
            trimmed.startsWith("[") -> {
                val arr = JSONArray(trimmed)
                val normalized = if (sortKeys) sortJsonArray(arr) else arr
                normalized.toString(indentSpaces)
            }
            else -> throw IllegalArgumentException("JSON must start with '{' or '['")
        }
    }

    fun minifyJson(input: String): Result<String> = runCatching {
        val trimmed = input.trim()
        when {
            trimmed.startsWith("{") -> JSONObject(trimmed).toString()
            trimmed.startsWith("[") -> JSONArray(trimmed).toString()
            else -> throw IllegalArgumentException("Invalid JSON root")
        }
    }

    private fun sortJsonObject(obj: JSONObject): JSONObject {
        val sorted = JSONObject()
        val keys = obj.keys().asSequence().toList().sorted()
        for (k in keys) {
            val v = obj.get(k)
            sorted.put(
                k,
                when (v) {
                    is JSONObject -> sortJsonObject(v)
                    is JSONArray -> sortJsonArray(v)
                    else -> v
                }
            )
        }
        return sorted
    }

    private fun sortJsonArray(arr: JSONArray): JSONArray {
        val sorted = JSONArray()
        for (i in 0 until arr.length()) {
            val v = arr.get(i)
            sorted.put(
                when (v) {
                    is JSONObject -> sortJsonObject(v)
                    is JSONArray -> sortJsonArray(v)
                    else -> v
                }
            )
        }
        return sorted
    }

    fun validateXml(input: String): Result<String> = runCatching {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }
        factory.newDocumentBuilder().parse(InputSource(StringReader(input)))
        "Valid XML document"
    }

    fun formatXmlOrHtml(input: String, tabSize: Int = 2): Result<String> = runCatching {
        val indentUnit = " ".repeat(tabSize)
        val tokens = input.replace(Regex(">\\s+<"), "><")
            .replace("<", "\n<")
            .replace(">", ">\n")
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val voidTags = setOf("meta", "link", "br", "hr", "img", "input", "source", "area", "base", "col", "embed", "param", "track", "wbr")
        val sb = StringBuilder()
        var depth = 0
        for (token in tokens) {
            val isClosing = token.startsWith("</")
            val isSelfClosing = token.endsWith("/>") || token.startsWith("<!") || token.startsWith("<?")
            val tagName = token.removePrefix("<").removePrefix("/").substringBefore(" ").substringBefore(">").lowercase()
            if (isClosing) {
                depth = (depth - 1).coerceAtLeast(0)
            }
            sb.append(indentUnit.repeat(depth)).append(token).append("\n")
            if (token.startsWith("<") && !isClosing && !isSelfClosing && tagName !in voidTags) {
                depth++
            }
        }
        sb.toString().trimEnd()
    }

    fun formatCss(input: String, tabSize: Int = 2): Result<String> = runCatching {
        val indent = " ".repeat(tabSize)
        val cleaned = input.replace(Regex("\\s+"), " ")
            .replace("{", " {\n$indent")
            .replace(";", ";\n$indent")
            .replace("}", "\n}\n")
        cleaned.lines()
            .map { line ->
                val t = line.trim()
                when {
                    t == "}" -> "}"
                    t.endsWith("{") -> t
                    t.isEmpty() -> ""
                    else -> "$indent$t"
                }
            }
            .filterIndexed { idx, line -> !(idx > 0 && line.isEmpty() && cleaned.lines()[idx - 1].isEmpty()) }
            .joinToString("\n")
            .trim()
    }

    fun formatBraceLanguage(input: String, tabSize: Int = 2): Result<String> = runCatching {
        val indentUnit = " ".repeat(tabSize)
        var depth = 0
        val out = mutableListOf<String>()
        for (raw in input.lines()) {
            val line = raw.trim()
            if (line.isEmpty()) {
                out.add("")
                continue
            }
            if (line.startsWith("}") || line.startsWith("]") || line.startsWith(")")) {
                depth = (depth - 1).coerceAtLeast(0)
            }
            out.add(indentUnit.repeat(depth) + line)
            val opens = line.count { it == '{' } - line.count { it == '}' }
            if (opens > 0) {
                depth += opens
            } else if (opens < 0 && !(line.startsWith("}"))) {
                depth = (depth + opens).coerceAtLeast(0)
            }
        }
        out.joinToString("\n")
    }

    fun formatSql(input: String): Result<String> = runCatching {
        val keywords = listOf(
            "SELECT", "FROM", "WHERE", "GROUP BY", "ORDER BY", "HAVING",
            "INSERT INTO", "VALUES", "UPDATE", "SET", "DELETE FROM",
            "CREATE TABLE", "INNER JOIN", "LEFT JOIN", "RIGHT JOIN", "ON", "LIMIT"
        )
        var formatted = input.replace(Regex("\\s+"), " ").trim()
        for (kw in keywords) {
            formatted = formatted.replace(Regex("\\b$kw\\b", RegexOption.IGNORE_CASE), "\n$kw")
        }
        formatted.replace(";", ";\n").trim()
    }

    fun encodeBase64(text: String, urlSafe: Boolean = false): String {
        val flags = if (urlSafe) Base64.URL_SAFE or Base64.NO_WRAP else Base64.NO_WRAP
        return Base64.encodeToString(text.toByteArray(StandardCharsets.UTF_8), flags)
    }

    fun decodeBase64(encoded: String, urlSafe: Boolean = false): Result<String> = runCatching {
        val flags = if (urlSafe) Base64.URL_SAFE or Base64.NO_WRAP else Base64.NO_WRAP
        String(Base64.decode(encoded.trim(), flags), StandardCharsets.UTF_8)
    }

    fun testRegex(pattern: String, text: String, ignoreCase: Boolean, multiline: Boolean): Result<List<RegexMatchItem>> =
        runCatching {
            val options = mutableSetOf<RegexOption>()
            if (ignoreCase) options += RegexOption.IGNORE_CASE
            if (multiline) options += RegexOption.MULTILINE
            val regex = Regex(pattern, options)
            regex.findAll(text).take(100).map { match ->
                RegexMatchItem(
                    fullMatch = match.value,
                    start = match.range.first,
                    end = match.range.last + 1,
                    groups = match.groupValues.drop(1)
                )
            }.toList()
        }

    fun computeHashes(input: String): Map<String, String> {
        val bytes = input.toByteArray(StandardCharsets.UTF_8)
        return listOf("MD5", "SHA-1", "SHA-256", "SHA-512").associateWith { algo ->
            val digest = MessageDigest.getInstance(algo).digest(bytes)
            digest.joinToString("") { "%02x".format(it) }
        }
    }

    fun generateUuids(count: Int, uppercase: Boolean, noHyphens: Boolean): List<String> =
        (1..count.coerceIn(1, 50)).map {
            var uuid = UUID.randomUUID().toString()
            if (noHyphens) uuid = uuid.replace("-", "")
            if (uppercase) uuid = uuid.uppercase()
            uuid
        }
}
