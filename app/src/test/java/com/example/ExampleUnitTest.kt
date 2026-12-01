package com.example

import com.example.engine.ApkProjectGenerator
import com.example.engine.CodeFormatter
import com.example.engine.ExecutionKind
import com.example.engine.LanguageRegistry
import com.example.engine.LearningCatalog
import com.example.engine.LocalRuntimeEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

class ExampleUnitTest {

    @Test
    fun `language registry maps all core languages accurately`() {
        assertEquals(ExecutionKind.WEB_PREVIEW, LanguageRegistry.detectFromFileName("index.html").executionKind)
        assertEquals(ExecutionKind.SQLITE_LOCAL, LanguageRegistry.detectFromFileName("schema.sql").executionKind)
        assertEquals(ExecutionKind.JS_CONSOLE, LanguageRegistry.detectFromFileName("app.js").executionKind)
        assertEquals(ExecutionKind.CLOUD_SANDBOX, LanguageRegistry.detectFromFileName("main.py").executionKind)
        assertEquals(ExecutionKind.CLOUD_SANDBOX, LanguageRegistry.detectFromFileName("main.cpp").executionKind)
        assertTrue(LanguageRegistry.languages.size >= 15)
    }

    @Test
    fun `code formatters format html css sql and hash tools work`() {
        val html = CodeFormatter.formatXmlOrHtml("<div><h1>Vikku</h1><p>IDE</p></div>", 2).getOrThrow()
        assertTrue(html.contains("  <h1>"))

        val css = CodeFormatter.formatCss("body{color:#fff;margin:0;}").getOrThrow()
        assertTrue(css.contains("color: #fff;") || css.contains("color:#fff;"))

        val sql = CodeFormatter.formatSql("select * from users where id=1").getOrThrow()
        assertTrue(sql.contains("\nFROM") && sql.contains("\nWHERE"))

        val hashes = CodeFormatter.computeHashes("Vikku Code")
        assertEquals(64, hashes["SHA-256"]?.length)

        val uuids = CodeFormatter.generateUuids(3, uppercase = true, noHyphens = true)
        assertEquals(3, uuids.size)
        assertFalse(uuids[0].contains("-"))
    }

    @Test
    fun `regex tester finds matches`() {
        val matches = CodeFormatter.testRegex("\\d+", "Build 12 and 45", ignoreCase = false, multiline = false).getOrThrow()
        assertEquals(2, matches.size)
        assertEquals("12", matches[0].fullMatch)
        assertEquals("45", matches[1].fullMatch)
    }

    @Test
    fun `local web preview bundles relative css js and desktop viewport`() {
        val dir = createTempDirectory("vikku_web_test").toFile()
        try {
            File(dir, "index.html").writeText("<html><head><link rel=\"stylesheet\" href=\"app.css\"></head><body><script src=\"app.js\"></script></body></html>")
            File(dir, "app.css").writeText("body { color: #2589ff; }")
            File(dir, "app.js").writeText("console.log('ready');")

            val bundled = LocalRuntimeEngine.buildPreviewHtml(dir, "index.html", desktopViewport = true)
            assertTrue(bundled.contains("color: #2589ff;"))
            assertTrue(bundled.contains("console.log('ready');"))
            assertTrue(bundled.contains("width=1280"))
            assertTrue(bundled.contains("__vikkuHooked"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `apk generator sanitizes package ids and splash hex colors`() {
        assertEquals("com.vikku.app123app", ApkProjectGenerator.sanitizePackageId("Com.Vikku.123App!"))
        assertEquals("com.vikku.webapp", ApkProjectGenerator.sanitizePackageId("singleword"))
        assertEquals("#1A2B3C", ApkProjectGenerator.sanitizeSplashHex("  #1A2B3C "))
        assertEquals("#0B1220", ApkProjectGenerator.sanitizeSplashHex("invalid-color"))
    }

    @Test
    fun `learning catalog includes templates topics and challenges`() {
        assertTrue(LearningCatalog.templates.size >= 8)
        assertTrue(LearningCatalog.topics.isNotEmpty())
        assertTrue(LearningCatalog.challenges.isNotEmpty())
    }
}
