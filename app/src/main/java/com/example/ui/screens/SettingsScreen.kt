package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.AiLanguage
import com.example.core.EditorFontFamily
import com.example.core.IdeSettings
import com.example.core.LayoutMode
import com.example.core.PreviewViewport
import com.example.core.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: IdeSettings,
    onBack: () -> Unit,
    onUpdateSettings: ((IdeSettings) -> IdeSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    var runnerUrl by remember(settings.cloudRunnerUrl) { mutableStateOf(settings.cloudRunnerUrl) }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        TopAppBar(
            title = { Text("IDE Settings") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SettingsSection("Appearance & Interface Mode") {
                    Text("Theme", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                                label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                    Text("Layout Mode", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LayoutMode.entries.forEach { lm ->
                            FilterChip(
                                selected = settings.layoutMode == lm,
                                onClick = { onUpdateSettings { it.copy(layoutMode = lm) } },
                                label = { Text(lm.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                }
            }

            item {
                SettingsSection("Code Editor") {
                    Text("Font Size: ${settings.editorFontSize}sp", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = settings.editorFontSize.toFloat(),
                        onValueChange = { v -> onUpdateSettings { it.copy(editorFontSize = v.toInt()) } },
                        valueRange = 10f..24f
                    )
                    Text("Font Family", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EditorFontFamily.entries.forEach { ff ->
                            FilterChip(
                                selected = settings.editorFontFamily == ff,
                                onClick = { onUpdateSettings { it.copy(editorFontFamily = ff) } },
                                label = { Text(ff.name.replace('_', ' ')) }
                            )
                        }
                    }
                    Text("Tab Size", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 4, 8).forEach { ts ->
                            FilterChip(
                                selected = settings.tabSize == ts,
                                onClick = { onUpdateSettings { it.copy(tabSize = ts) } },
                                label = { Text("$ts spaces") }
                            )
                        }
                    }
                    SettingToggleRow("Auto Save", settings.autoSave) { v -> onUpdateSettings { it.copy(autoSave = v) } }
                    SettingToggleRow("Word Wrap", settings.wordWrap) { v -> onUpdateSettings { it.copy(wordWrap = v) } }
                    SettingToggleRow("Line Numbers", settings.lineNumbers) { v -> onUpdateSettings { it.copy(lineNumbers = v) } }
                    SettingToggleRow("IntelliSense Autocomplete", settings.autoComplete) { v -> onUpdateSettings { it.copy(autoComplete = v) } }
                    SettingToggleRow("Quick Symbol Keyboard Bar", settings.showQuickKeysBar) { v -> onUpdateSettings { it.copy(showQuickKeysBar = v) } }
                }
            }

            item {
                SettingsSection("Terminal & Live Preview") {
                    Text("Terminal Font Size: ${settings.terminalFontSize}sp", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = settings.terminalFontSize.toFloat(),
                        onValueChange = { v -> onUpdateSettings { it.copy(terminalFontSize = v.toInt()) } },
                        valueRange = 10f..20f
                    )
                    Text("Default Preview Viewport", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PreviewViewport.entries.forEach { vp ->
                            FilterChip(
                                selected = settings.previewViewport == vp,
                                onClick = { onUpdateSettings { it.copy(previewViewport = vp) } },
                                label = { Text(vp.name) }
                            )
                        }
                    }
                    SettingToggleRow("Auto-Refresh Preview on Save", settings.previewAutoRefresh) { v ->
                        onUpdateSettings { it.copy(previewAutoRefresh = v) }
                    }
                }
            }

            item {
                SettingsSection("Vikku AI & Cloud Runner") {
                    Text("Gemini Free-Tier Model", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("gemini-3.8-flash", "gemini-3.5-flash-lite").forEach { m ->
                            FilterChip(
                                selected = settings.aiModel == m,
                                onClick = { onUpdateSettings { it.copy(aiModel = m) } },
                                label = { Text(m) }
                            )
                        }
                    }
                    Text("AI Explanation Language", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = settings.aiLanguage == AiLanguage.ENGLISH,
                            onClick = { onUpdateSettings { it.copy(aiLanguage = AiLanguage.ENGLISH) } },
                            label = { Text("English") }
                        )
                        FilterChip(
                            selected = settings.aiLanguage == AiLanguage.HINDI,
                            onClick = { onUpdateSettings { it.copy(aiLanguage = AiLanguage.HINDI) } },
                            label = { Text("Hindi (हिंदी)") }
                        )
                    }
                    OutlinedTextField(
                        value = runnerUrl,
                        onValueChange = {
                            runnerUrl = it
                            onUpdateSettings { s -> s.copy(cloudRunnerUrl = it) }
                        },
                        label = { Text("Cloud Sandbox Endpoint (Python/C++/Java/PHP)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun SettingToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
