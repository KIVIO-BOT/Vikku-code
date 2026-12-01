package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.CodeFormatter
import com.example.engine.LocalRuntimeEngine
import com.example.ui.DevToolsState
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.VikkuBlue
import com.example.ui.theme.VikkuCoral
import com.example.ui.theme.VikkuCyan
import com.example.ui.theme.VikkuEmerald

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevToolsScreen(
    isWideScreen: Boolean,
    devToolsState: DevToolsState,
    onBack: () -> Unit,
    onExecuteHttp: (String, String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tools = listOf(
        "JSON Formatter",
        "HTML/CSS/JS Formatter",
        "Base64",
        "Regex Tester",
        "Color Picker",
        "UUID Generator",
        "Hash Generator",
        "SQL Runner",
        "API Tester"
    )
    var selectedTool by remember { mutableIntStateOf(0) }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        TopAppBar(
            title = { Text("Developer Tools") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
        )

        if (isWideScreen) {
            // Desktop DevToys-inspired split layout (Reference Image 2)
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .width(210.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .verticalScroll(rememberScrollState())
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    tools.forEachIndexed { idx, name ->
                        Surface(
                            onClick = { selectedTool = idx },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selectedTool == idx) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selectedTool == idx) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                ) {
                    ToolBodyContent(selectedTool, isWideScreen = true, devToolsState, onExecuteHttp)
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tools.forEachIndexed { idx, name ->
                    FilterChip(
                        selected = selectedTool == idx,
                        onClick = { selectedTool = idx },
                        label = { Text(name) }
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                ToolBodyContent(selectedTool, isWideScreen = false, devToolsState, onExecuteHttp)
            }
        }
    }
}

@Composable
private fun ToolBodyContent(
    toolIndex: Int,
    isWideScreen: Boolean,
    devToolsState: DevToolsState,
    onExecuteHttp: (String, String, String, String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    when (toolIndex) {
        0 -> { // JSON Formatter & Validator
            var input by remember { mutableStateOf("""{"app":"Vikku Code","features":["Editor","Vikku AI","APK Builder"],"freeTier":true}""") }
            var indent by remember { mutableIntStateOf(2) }
            var sortKeys by remember { mutableStateOf(false) }
            var output by remember { mutableStateOf("") }
            var error by remember { mutableStateOf<String?>(null) }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(selected = indent == 2, onClick = { indent = 2 }, label = { Text("2 Spaces") })
                    FilterChip(selected = indent == 4, onClick = { indent = 4 }, label = { Text("4 Spaces") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = sortKeys, onCheckedChange = { sortKeys = it })
                        Text("Sort Keys", fontSize = 12.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        CodeFormatter.formatJson(input, indent, sortKeys)
                            .onSuccess { output = it; error = null }
                            .onFailure { error = it.message }
                    }) { Text("Format & Validate") }
                    OutlinedButton(onClick = {
                        CodeFormatter.minifyJson(input)
                            .onSuccess { output = it; error = null }
                            .onFailure { error = it.message }
                    }) { Text("Minify") }
                }
                error?.let { StatusPill(it, VikkuCoral) }
                if (isWideScreen) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(value = input, onValueChange = { input = it }, label = { Text("Input JSON") }, minLines = 10, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = output, onValueChange = {}, readOnly = true, label = { Text("Output") }, minLines = 10, modifier = Modifier.weight(1f))
                    }
                } else {
                    OutlinedTextField(value = input, onValueChange = { input = it }, label = { Text("Input JSON") }, minLines = 5, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = output, onValueChange = {}, readOnly = true, label = { Text("Formatted Output") }, minLines = 6, modifier = Modifier.fillMaxWidth())
                }
                if (output.isNotBlank()) {
                    OutlinedButton(onClick = { clipboard.setText(AnnotatedString(output)) }) {
                        Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy Output")
                    }
                }
            }
        }
        1 -> { // HTML / CSS / JS Formatter
            var lang by remember { mutableStateOf("html") }
            var input by remember { mutableStateOf("<div><h1>Vikku Code</h1><p>Mobile IDE</p></div>") }
            var output by remember { mutableStateOf("") }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("html", "css", "javascript", "xml").forEach { l ->
                        FilterChip(selected = lang == l, onClick = { lang = l }, label = { Text(l.uppercase()) })
                    }
                }
                OutlinedTextField(value = input, onValueChange = { input = it }, label = { Text("Raw Code") }, minLines = 5, modifier = Modifier.fillMaxWidth())
                Button(onClick = {
                    CodeFormatter.formatForLanguage(input, lang).onSuccess { output = it }
                }) { Text("Format ${lang.uppercase()}") }
                OutlinedTextField(value = output, onValueChange = {}, readOnly = true, label = { Text("Formatted Code") }, minLines = 6, modifier = Modifier.fillMaxWidth())
            }
        }
        2 -> { // Base64
            var plain by remember { mutableStateOf("Vikku Code • Android IDE") }
            var encoded by remember { mutableStateOf("") }
            var urlSafe by remember { mutableStateOf(false) }
            var err by remember { mutableStateOf<String?>(null) }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = urlSafe, onCheckedChange = { urlSafe = it })
                    Text("URL-Safe Base64")
                }
                OutlinedTextField(value = plain, onValueChange = { plain = it }, label = { Text("Plain Text") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { encoded = CodeFormatter.encodeBase64(plain, urlSafe); err = null }) { Text("Encode →") }
                    OutlinedButton(onClick = {
                        CodeFormatter.decodeBase64(encoded, urlSafe)
                            .onSuccess { plain = it; err = null }
                            .onFailure { err = it.message }
                    }) { Text("← Decode") }
                }
                err?.let { StatusPill(it, VikkuCoral) }
                OutlinedTextField(value = encoded, onValueChange = { encoded = it }, label = { Text("Base64 Output") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            }
        }
        3 -> { // Regex Tester
            var pattern by remember { mutableStateOf("""\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}\b""") }
            var sample by remember { mutableStateOf("Contact dev@vikkucode.dev or support@example.org for builds.") }
            var ignoreCase by remember { mutableStateOf(true) }
            val result = remember(pattern, sample, ignoreCase) {
                CodeFormatter.testRegex(pattern, sample, ignoreCase, multiline = true)
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = pattern, onValueChange = { pattern = it }, label = { Text("Regex Pattern") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = ignoreCase, onCheckedChange = { ignoreCase = it })
                    Text("Case Insensitive (i)")
                }
                OutlinedTextField(value = sample, onValueChange = { sample = it }, label = { Text("Test String") }, minLines = 4, modifier = Modifier.fillMaxWidth())
                result.fold(
                    onSuccess = { matches ->
                        StatusPill("${matches.size} match(es) found", if (matches.isNotEmpty()) VikkuEmerald else VikkuCyan)
                        matches.forEachIndexed { i, m ->
                            Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                Text("Match #${i + 1} [${m.start}..${m.end}]: ${m.fullMatch}", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, modifier = Modifier.fillMaxWidth().padding(8.dp))
                            }
                        }
                    },
                    onFailure = { StatusPill("Invalid Regex: ${it.message}", VikkuCoral) }
                )
            }
        }
        4 -> { // Color Picker
            var red by remember { mutableFloatStateOf(37f) }
            var green by remember { mutableFloatStateOf(137f) }
            var blue by remember { mutableFloatStateOf(255f) }
            val r = red.toInt()
            val g = green.toInt()
            val b = blue.toInt()
            val hex = String.format("#%02X%02X%02X", r, g, b)
            val color = Color(r, g, b)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = color,
                    modifier = Modifier.fillMaxWidth().height(90.dp)
                ) {}
                Text("HEX: $hex  •  RGB($r, $g, $b)", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.titleMedium)
                Text("Red ($r)")
                Slider(value = red, onValueChange = { red = it }, valueRange = 0f..255f)
                Text("Green ($g)")
                Slider(value = green, onValueChange = { green = it }, valueRange = 0f..255f)
                Text("Blue ($b)")
                Slider(value = blue, onValueChange = { blue = it }, valueRange = 0f..255f)
                Button(onClick = { clipboard.setText(AnnotatedString(hex)) }) { Text("Copy $hex") }
            }
        }
        5 -> { // UUID Generator
            var count by remember { mutableIntStateOf(5) }
            var upper by remember { mutableStateOf(false) }
            var noHyphens by remember { mutableStateOf(false) }
            var uuids by remember { mutableStateOf(CodeFormatter.generateUuids(5, false, false)) }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 5, 10).forEach { c ->
                        FilterChip(selected = count == c, onClick = { count = c }, label = { Text("$c UUIDs") })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = upper, onCheckedChange = { upper = it })
                    Text("Uppercase")
                    Spacer(Modifier.width(12.dp))
                    Checkbox(checked = noHyphens, onCheckedChange = { noHyphens = it })
                    Text("No Hyphens")
                }
                Button(onClick = { uuids = CodeFormatter.generateUuids(count, upper, noHyphens) }) { Text("Generate UUID v4") }
                uuids.forEach { u ->
                    Surface(onClick = { clipboard.setText(AnnotatedString(u)) }, shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Text(u, fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, modifier = Modifier.fillMaxWidth().padding(10.dp))
                    }
                }
            }
        }
        6 -> { // Hash Generator
            var text by remember { mutableStateOf("Vikku Code") }
            val hashes = remember(text) { CodeFormatter.computeHashes(text) }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Input Text") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                hashes.forEach { (algo, digest) ->
                    Surface(onClick = { clipboard.setText(AnnotatedString(digest)) }, shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                            Text(algo, style = MaterialTheme.typography.labelMedium, color = VikkuCyan)
                            Text(digest, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
        7 -> { // SQL Formatter & Local SQLite Runner
            var sql by remember { mutableStateOf("CREATE TABLE tools (id INTEGER PRIMARY KEY, name TEXT); INSERT INTO tools (name) VALUES ('JSON'), ('Regex'), ('SQLite'); SELECT * FROM tools;") }
            var res by remember { mutableStateOf(LocalRuntimeEngine.executeSqlScript(sql)) }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = sql, onValueChange = { sql = it }, label = { Text("SQLite Query") }, minLines = 5, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { res = LocalRuntimeEngine.executeSqlScript(sql) }) { Text("Execute SQL") }
                    OutlinedButton(onClick = { CodeFormatter.formatSql(sql).onSuccess { sql = it } }) { Text("Format SQL") }
                }
                StatusPill(res.error ?: res.message, if (res.error != null) VikkuCoral else VikkuEmerald)
                if (res.columns.isNotEmpty()) {
                    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                            Text(res.columns.joinToString(" | "), fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = VikkuCyan)
                            res.rows.forEach { r ->
                                Text(r.joinToString(" | "), fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
        else -> { // HTTP API Request Builder
            var method by remember { mutableStateOf("GET") }
            var url by remember { mutableStateOf("https://api.github.com/zen") }
            var headers by remember { mutableStateOf("Accept: application/json") }
            var body by remember { mutableStateOf("") }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("GET", "POST", "PUT", "DELETE").forEach { m ->
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) })
                    }
                }
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Request URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = headers, onValueChange = { headers = it }, label = { Text("Headers (Key: Value)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                if (method != "GET" && method != "DELETE") {
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("JSON Body") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                }
                Button(onClick = { onExecuteHttp(method, url, headers, body) }, enabled = !devToolsState.isHttpLoading) {
                    Text(if (devToolsState.isHttpLoading) "Sending..." else "Send HTTP Request")
                }
                if (devToolsState.isHttpLoading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                devToolsState.httpResponse?.let { resp ->
                    StatusPill(
                        label = resp.error ?: "HTTP ${resp.statusCode} • ${resp.durationMs}ms",
                        accent = if (resp.error != null || resp.statusCode >= 400) VikkuCoral else VikkuEmerald
                    )
                    if (resp.body.isNotBlank()) {
                        val pretty = CodeFormatter.formatJson(resp.body).getOrDefault(resp.body)
                        Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceContainerLowest, border = BorderStroke(1.dp, VikkuBlue.copy(alpha = 0.4f))) {
                            Text(pretty, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, modifier = Modifier.fillMaxWidth().padding(10.dp))
                        }
                    }
                }
            }
        }
    }
}
