package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "vikku_ide_settings")

enum class ThemeMode { DARK, LIGHT, SYSTEM }
enum class LayoutMode { AUTO, MOBILE, DESKTOP }
enum class EditorFontFamily { JETBRAINS_MONO, SPACE_GROTESK, MONOSPACE }
enum class PreviewViewport { MOBILE, DESKTOP }
enum class AiLanguage { ENGLISH, HINDI }

data class IdeSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val layoutMode: LayoutMode = LayoutMode.AUTO,
    val editorFontSize: Int = 14,
    val editorFontFamily: EditorFontFamily = EditorFontFamily.JETBRAINS_MONO,
    val tabSize: Int = 2,
    val autoSave: Boolean = true,
    val wordWrap: Boolean = false,
    val lineNumbers: Boolean = true,
    val autoComplete: Boolean = true,
    val showQuickKeysBar: Boolean = true,
    val terminalFontSize: Int = 13,
    val previewViewport: PreviewViewport = PreviewViewport.MOBILE,
    val previewAutoRefresh: Boolean = true,
    val aiModel: String = "gemini-3.8-flash",
    val aiLanguage: AiLanguage = AiLanguage.ENGLISH,
    val cloudRunnerUrl: String = "https://emkc.org/api/v2/piston/execute"
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LAYOUT_MODE = stringPreferencesKey("layout_mode")
        val EDITOR_FONT_SIZE = intPreferencesKey("editor_font_size")
        val EDITOR_FONT_FAMILY = stringPreferencesKey("editor_font_family")
        val TAB_SIZE = intPreferencesKey("tab_size")
        val AUTO_SAVE = booleanPreferencesKey("auto_save")
        val WORD_WRAP = booleanPreferencesKey("word_wrap")
        val LINE_NUMBERS = booleanPreferencesKey("line_numbers")
        val AUTO_COMPLETE = booleanPreferencesKey("auto_complete")
        val SHOW_QUICK_KEYS = booleanPreferencesKey("show_quick_keys")
        val TERMINAL_FONT_SIZE = intPreferencesKey("terminal_font_size")
        val PREVIEW_VIEWPORT = stringPreferencesKey("preview_viewport")
        val PREVIEW_AUTO_REFRESH = booleanPreferencesKey("preview_auto_refresh")
        val AI_MODEL = stringPreferencesKey("ai_model")
        val AI_LANGUAGE = stringPreferencesKey("ai_language")
        val CLOUD_RUNNER_URL = stringPreferencesKey("cloud_runner_url")
    }

    val settingsFlow: Flow<IdeSettings> = context.dataStore.data.map { prefs ->
        IdeSettings(
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name)
            }.getOrDefault(ThemeMode.DARK),
            layoutMode = runCatching {
                LayoutMode.valueOf(prefs[Keys.LAYOUT_MODE] ?: LayoutMode.AUTO.name)
            }.getOrDefault(LayoutMode.AUTO),
            editorFontSize = (prefs[Keys.EDITOR_FONT_SIZE] ?: 14).coerceIn(10, 24),
            editorFontFamily = runCatching {
                EditorFontFamily.valueOf(prefs[Keys.EDITOR_FONT_FAMILY] ?: EditorFontFamily.JETBRAINS_MONO.name)
            }.getOrDefault(EditorFontFamily.JETBRAINS_MONO),
            tabSize = (prefs[Keys.TAB_SIZE] ?: 2).coerceIn(2, 8),
            autoSave = prefs[Keys.AUTO_SAVE] ?: true,
            wordWrap = prefs[Keys.WORD_WRAP] ?: false,
            lineNumbers = prefs[Keys.LINE_NUMBERS] ?: true,
            autoComplete = prefs[Keys.AUTO_COMPLETE] ?: true,
            showQuickKeysBar = prefs[Keys.SHOW_QUICK_KEYS] ?: true,
            terminalFontSize = (prefs[Keys.TERMINAL_FONT_SIZE] ?: 13).coerceIn(10, 20),
            previewViewport = runCatching {
                PreviewViewport.valueOf(prefs[Keys.PREVIEW_VIEWPORT] ?: PreviewViewport.MOBILE.name)
            }.getOrDefault(PreviewViewport.MOBILE),
            previewAutoRefresh = prefs[Keys.PREVIEW_AUTO_REFRESH] ?: true,
            aiModel = prefs[Keys.AI_MODEL] ?: "gemini-3.8-flash",
            aiLanguage = runCatching {
                AiLanguage.valueOf(prefs[Keys.AI_LANGUAGE] ?: AiLanguage.ENGLISH.name)
            }.getOrDefault(AiLanguage.ENGLISH),
            cloudRunnerUrl = prefs[Keys.CLOUD_RUNNER_URL] ?: "https://emkc.org/api/v2/piston/execute"
        )
    }

    suspend fun updateSettings(transform: (IdeSettings) -> IdeSettings) {
        context.dataStore.edit { prefs ->
            val current = IdeSettings(
                themeMode = runCatching { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name) }.getOrDefault(ThemeMode.DARK),
                layoutMode = runCatching { LayoutMode.valueOf(prefs[Keys.LAYOUT_MODE] ?: LayoutMode.AUTO.name) }.getOrDefault(LayoutMode.AUTO),
                editorFontSize = prefs[Keys.EDITOR_FONT_SIZE] ?: 14,
                editorFontFamily = runCatching { EditorFontFamily.valueOf(prefs[Keys.EDITOR_FONT_FAMILY] ?: EditorFontFamily.JETBRAINS_MONO.name) }.getOrDefault(EditorFontFamily.JETBRAINS_MONO),
                tabSize = prefs[Keys.TAB_SIZE] ?: 2,
                autoSave = prefs[Keys.AUTO_SAVE] ?: true,
                wordWrap = prefs[Keys.WORD_WRAP] ?: false,
                lineNumbers = prefs[Keys.LINE_NUMBERS] ?: true,
                autoComplete = prefs[Keys.AUTO_COMPLETE] ?: true,
                showQuickKeysBar = prefs[Keys.SHOW_QUICK_KEYS] ?: true,
                terminalFontSize = prefs[Keys.TERMINAL_FONT_SIZE] ?: 13,
                previewViewport = runCatching { PreviewViewport.valueOf(prefs[Keys.PREVIEW_VIEWPORT] ?: PreviewViewport.MOBILE.name) }.getOrDefault(PreviewViewport.MOBILE),
                previewAutoRefresh = prefs[Keys.PREVIEW_AUTO_REFRESH] ?: true,
                aiModel = prefs[Keys.AI_MODEL] ?: "gemini-3.8-flash",
                aiLanguage = runCatching { AiLanguage.valueOf(prefs[Keys.AI_LANGUAGE] ?: AiLanguage.ENGLISH.name) }.getOrDefault(AiLanguage.ENGLISH),
                cloudRunnerUrl = prefs[Keys.CLOUD_RUNNER_URL] ?: "https://emkc.org/api/v2/piston/execute"
            )
            val updated = transform(current)
            prefs[Keys.THEME_MODE] = updated.themeMode.name
            prefs[Keys.LAYOUT_MODE] = updated.layoutMode.name
            prefs[Keys.EDITOR_FONT_SIZE] = updated.editorFontSize
            prefs[Keys.EDITOR_FONT_FAMILY] = updated.editorFontFamily.name
            prefs[Keys.TAB_SIZE] = updated.tabSize
            prefs[Keys.AUTO_SAVE] = updated.autoSave
            prefs[Keys.WORD_WRAP] = updated.wordWrap
            prefs[Keys.LINE_NUMBERS] = updated.lineNumbers
            prefs[Keys.AUTO_COMPLETE] = updated.autoComplete
            prefs[Keys.SHOW_QUICK_KEYS] = updated.showQuickKeysBar
            prefs[Keys.TERMINAL_FONT_SIZE] = updated.terminalFontSize
            prefs[Keys.PREVIEW_VIEWPORT] = updated.previewViewport.name
            prefs[Keys.PREVIEW_AUTO_REFRESH] = updated.previewAutoRefresh
            prefs[Keys.AI_MODEL] = updated.aiModel
            prefs[Keys.AI_LANGUAGE] = updated.aiLanguage.name
            prefs[Keys.CLOUD_RUNNER_URL] = updated.cloudRunnerUrl
        }
    }
}
