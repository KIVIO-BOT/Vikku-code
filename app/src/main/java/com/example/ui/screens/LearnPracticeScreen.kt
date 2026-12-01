package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.LanguageRegistry
import com.example.engine.LearningCatalog
import com.example.engine.LocalRuntimeEngine
import com.example.ui.components.LanguageBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.VikkuBlue
import com.example.ui.theme.VikkuCoral
import com.example.ui.theme.VikkuCyan
import com.example.ui.theme.VikkuEmerald
import com.example.ui.theme.VikkuViolet
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearnPracticeScreen(
    initialLanguageFilter: String?,
    onBack: () -> Unit,
    onOpenInEditor: (String, String) -> Unit,
    onAskAiExplain: (String) -> Unit,
    onRunJs: suspend (String) -> String,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var langFilter by remember(initialLanguageFilter) { mutableStateOf(initialLanguageFilter ?: "all") }
    val scope = rememberCoroutineScope()

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        TopAppBar(
            title = { Text("Learn & Practice") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
        )

        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Tutorials & Examples") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Challenges & Practice") })
        }

        if (selectedTab == 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("all", "html", "javascript", "sql", "python", "java", "cpp").forEach { id ->
                    FilterChip(
                        selected = langFilter == id,
                        onClick = { langFilter = id },
                        label = { Text(if (id == "all") "All" else LanguageRegistry.byId(id).displayName) }
                    )
                }
            }

            val filtered = LearningCatalog.topics.filter { langFilter == "all" || it.languageId == langFilter }
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { topic ->
                    val spec = LanguageRegistry.byId(topic.languageId)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LanguageBadge(spec)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(topic.title, style = MaterialTheme.typography.titleMedium)
                                    Text("${spec.displayName} • ${topic.level}", style = MaterialTheme.typography.labelSmall, color = VikkuCyan)
                                }
                            }
                            Text(topic.explanation, style = MaterialTheme.typography.bodySmall)
                            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceContainerLowest) {
                                Text(
                                    topic.exampleCode,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    modifier = Modifier.fillMaxWidth().padding(10.dp)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onOpenInEditor(topic.fileName, topic.exampleCode) }) {
                                    Text("Try in Editor")
                                }
                                OutlinedButton(onClick = { onAskAiExplain("Explain this ${spec.displayName} concept in detail and give another example:\n${topic.exampleCode}") }) {
                                    Text("Ask AI", color = VikkuViolet)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(LearningCatalog.challenges, key = { it.id }) { ch ->
                    var code by remember(ch.id) { mutableStateOf(ch.starterCode) }
                    var checkResult by remember(ch.id) { mutableStateOf<Pair<Boolean, String>?>(null) }
                    val spec = LanguageRegistry.byId(ch.languageId)

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    LanguageBadge(spec, size = 32.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(ch.title, style = MaterialTheme.typography.titleMedium)
                                }
                                StatusPill(ch.difficulty, VikkuBlue)
                            }
                            Text(ch.prompt, style = MaterialTheme.typography.bodySmall)
                            OutlinedTextField(
                                value = code,
                                onValueChange = { code = it },
                                label = { Text("Practice Editor (${spec.displayName})") },
                                textStyle = MaterialTheme.typography.labelMedium,
                                minLines = 5,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    scope.launch {
                                        if (ch.languageId == "sql") {
                                            val sqlRes = LocalRuntimeEngine.executeSqlScript(code)
                                            val flat = sqlRes.rows.flatten().joinToString(" ")
                                            val passed = sqlRes.error == null && flat.contains(ch.expectedSubstring)
                                            checkResult = passed to (sqlRes.error ?: if (passed) "Passed! Output: $flat" else "Expected '${ch.expectedSubstring}', got: $flat")
                                        } else {
                                            val out = onRunJs(code)
                                            val passed = out.contains(ch.expectedSubstring)
                                            checkResult = passed to if (passed) "Passed! Output: $out" else "Expected '${ch.expectedSubstring}', got: $out"
                                        }
                                    }
                                }) {
                                    Text("Run & Verify")
                                }
                                OutlinedButton(onClick = { onAskAiExplain("Review my solution for '${ch.title}':\n$code") }) {
                                    Text("AI Hint / Review")
                                }
                            }
                            checkResult?.let { (passed, msg) ->
                                StatusPill(msg, if (passed) VikkuEmerald else VikkuCoral)
                            }
                        }
                    }
                }
            }
        }
    }
}
