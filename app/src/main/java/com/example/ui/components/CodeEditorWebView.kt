package com.example.ui.components

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.IdeSettings
import com.example.core.ThemeMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import org.json.JSONObject

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CodeEditorWebView(
    documentKey: String,
    initialContent: String,
    languageMode: String,
    settings: IdeSettings,
    isDarkTheme: Boolean,
    pendingJsCommand: Pair<Long, String>?,
    onContentChanged: (String) -> Unit,
    onCursorChanged: (Int, Int) -> Unit,
    onDiagnosticsChanged: (String) -> Unit,
    onSaveShortcut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val onContentChangedState by rememberUpdatedState(onContentChanged)
    val onCursorChangedState by rememberUpdatedState(onCursorChanged)
    val onDiagnosticsChangedState by rememberUpdatedState(onDiagnosticsChanged)
    val onSaveShortcutState by rememberUpdatedState(onSaveShortcut)

    var pageLoaded by remember { mutableStateOf(false) }
    var lastLoadedDocKey by remember { mutableStateOf("") }
    var lastSyncedText by remember { mutableStateOf<String?>(null) }

    val webView = remember {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            this.settings.javaScriptEnabled = true
            this.settings.domStorageEnabled = true
            this.settings.allowFileAccess = true
            isFocusable = true
            isFocusableInTouchMode = true

            addJavascriptInterface(object {
                @JavascriptInterface
                fun onContentChanged(newText: String) {
                    post {
                        lastSyncedText = newText
                        onContentChangedState(newText)
                    }
                }

                @JavascriptInterface
                fun onCursorChanged(line: Int, col: Int) {
                    post { onCursorChangedState(line, col) }
                }

                @JavascriptInterface
                fun onDiagnostics(json: String) {
                    post { onDiagnosticsChangedState(json) }
                }

                @JavascriptInterface
                fun onSaveShortcut() {
                    post { onSaveShortcutState() }
                }
            }, "VikkuBridge")

            webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(cm: ConsoleMessage): Boolean {
                    if (cm.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                        android.util.Log.w("CodeEditorWebView", "${cm.message()} (L${cm.lineNumber()})")
                    }
                    return true
                }
            }

            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    pageLoaded = true
                }
            }
            loadUrl("file:///android_asset/vikku_editor.html")
        }
    }

    DisposableEffect(Unit) {
        onDispose { webView.destroy() }
    }

    // Push document when tab changes or when external action (Format / AI Apply / Git Pull) updates text
    LaunchedEffect(pageLoaded, documentKey, initialContent) {
        if (pageLoaded && (lastLoadedDocKey != documentKey || initialContent != lastSyncedText)) {
            lastLoadedDocKey = documentKey
            lastSyncedText = initialContent
            val quoted = JSONObject.quote(initialContent)
            webView.evaluateJavascript(
                "VikkuEditor.setDocument($quoted, '$languageMode')",
                null
            )
        }
    }

    // Apply editor settings dynamically
    LaunchedEffect(pageLoaded, settings, isDarkTheme) {
        if (pageLoaded) {
            val themeStr = if (isDarkTheme || settings.themeMode == ThemeMode.DARK) "dark" else "light"
            val cfg = JSONObject().apply {
                put("theme", themeStr)
                put("fontSize", settings.editorFontSize)
                put("fontFamily", settings.editorFontFamily.name)
                put("tabSize", settings.tabSize)
                put("wordWrap", settings.wordWrap)
                put("lineNumbers", settings.lineNumbers)
                put("autoComplete", settings.autoComplete)
            }
            webView.evaluateJavascript("VikkuEditor.configure($cfg)", null)
        }
    }

    // Execute imperative commands (insert snippet, undo, redo, find, format)
    LaunchedEffect(pageLoaded, pendingJsCommand) {
        if (pageLoaded && pendingJsCommand != null) {
            webView.evaluateJavascript(pendingJsCommand.second, null)
        }
    }

    AndroidView(
        factory = { webView },
        modifier = modifier
    )
}

@Composable
fun QuickSymbolAccessoryBar(
    onInsertSnippet: (String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onComment: () -> Unit,
    onDuplicate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val symbols = listOf(
        "TAB" to "  ",
        "{" to "{}",
        "}" to "}",
        "(" to "()",
        ")" to ")",
        "[" to "[]",
        "<" to "<",
        ">" to ">",
        "/" to "/",
        ";" to ";",
        "=" to " = ",
        "\"" to "\"\"",
        "=>" to " => "
    )
    Surface(
        modifier = modifier.fillMaxWidth().height(42.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuickBarChip("Undo", onClick = onUndo)
            QuickBarChip("Redo", onClick = onRedo)
            QuickBarChip("//", onClick = onComment)
            QuickBarChip("Dup", onClick = onDuplicate)
            symbols.forEach { (label, snippet) ->
                QuickBarChip(label = label, onClick = { onInsertSnippet(snippet) })
            }
        }
    }
}

@Composable
private fun QuickBarChip(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LiveWebsitePreviewWebView(
    htmlContent: String,
    version: Int,
    onConsoleLog: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val onConsoleState by rememberUpdatedState(onConsoleLog)
    var lastRenderedVersion by remember { mutableStateOf(-1) }

    val webView = remember {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            this.settings.javaScriptEnabled = true
            this.settings.domStorageEnabled = true
            this.settings.useWideViewPort = true
            this.settings.loadWithOverviewMode = true
            webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(cm: ConsoleMessage): Boolean {
                    val lvl = when (cm.messageLevel()) {
                        ConsoleMessage.MessageLevel.ERROR -> "ERROR"
                        ConsoleMessage.MessageLevel.WARNING -> "WARN"
                        else -> "LOG"
                    }
                    onConsoleState(lvl, "${cm.message()} (L${cm.lineNumber()})")
                    return true
                }
            }
            webViewClient = WebViewClient()
        }
    }

    DisposableEffect(Unit) {
        onDispose { webView.destroy() }
    }

    LaunchedEffect(version, htmlContent) {
        if (htmlContent.isNotBlank() && lastRenderedVersion != version) {
            lastRenderedVersion = version
            webView.loadDataWithBaseURL(
                "https://vikkucode.local/",
                htmlContent,
                "text/html",
                "UTF-8",
                null
            )
        }
    }

    AndroidView(factory = { webView }, modifier = modifier)
}
