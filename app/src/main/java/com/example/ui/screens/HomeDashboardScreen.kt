package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.ThemeMode
import com.example.data.local.ProjectEntity
import com.example.engine.LanguageRegistry
import com.example.ui.components.LanguageBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.VikkuBrandMark
import com.example.ui.theme.VikkuAmber
import com.example.ui.theme.VikkuBlue
import com.example.ui.theme.VikkuCyan
import com.example.ui.theme.VikkuEmerald
import com.example.ui.theme.VikkuViolet

object AppRoutes {
    const val HOME = "home"
    const val WORKSPACE = "workspace"
    const val AI = "ai"
    const val EXPLORER = "explorer"
    const val GIT_APK = "git_apk"
    const val DEV_TOOLS = "dev_tools"
    const val LEARN = "learn"
    const val SETTINGS = "settings"
}

@Composable
fun HomeDashboardScreen(
    activeProject: ProjectEntity?,
    projectCount: Int,
    recentCount: Int,
    favoritesCount: Int,
    trashCount: Int,
    downloadsCount: Int,
    themeMode: ThemeMode,
    isDesktopMode: Boolean,
    isWideScreen: Boolean,
    onNavigate: (String) -> Unit,
    onOpenExplorerTab: (Int) -> Unit,
    onQuickRun: () -> Unit,
    onQuickLanguageSelect: (String) -> Unit,
    onToggleTheme: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. VIKKU CODE Hero Banner (Reference Image 1 Aesthetic)
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = BorderStroke(
                    1.dp,
                    Brush.linearGradient(listOf(VikkuCyan.copy(alpha = 0.55f), VikkuBlue.copy(alpha = 0.25f)))
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF071124),
                                    Color(0xFF0E2144),
                                    Color(0xFF071022)
                                )
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                VikkuBrandMark(size = 56.dp)
                                Spacer(Modifier.width(14.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "Vikku ",
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Code",
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = VikkuBlue,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "Code • Learn • Build • Grow",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFCBD5E1)
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = onToggleTheme,
                                    modifier = Modifier.testTag("home_theme_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (themeMode == ThemeMode.DARK) Icons.Default.LightMode else Icons.Default.DarkMode,
                                        contentDescription = "Toggle theme",
                                        tint = VikkuAmber
                                    )
                                }
                                IconButton(
                                    onClick = onToggleDesktopMode,
                                    modifier = Modifier.testTag("home_mode_toggle")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DesktopWindows,
                                        contentDescription = "Toggle Desktop Coding Mode",
                                        tint = if (isDesktopMode) VikkuCyan else Color(0xFF94A3B8)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ACTIVE WORKSPACE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VikkuCyan
                                )
                                Text(
                                    text = activeProject?.name ?: "No Project Open",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                QuickIconPill(
                                    icon = Icons.Default.Terminal,
                                    desc = "Terminal",
                                    tint = Color.White,
                                    onClick = { onNavigate("${AppRoutes.WORKSPACE}?tab=terminal") },
                                    tag = "quick_terminal_btn"
                                )
                                QuickIconPill(
                                    icon = Icons.Default.PlayArrow,
                                    desc = "Run Project",
                                    tint = VikkuEmerald,
                                    onClick = onQuickRun,
                                    tag = "quick_run_btn"
                                )
                                QuickIconPill(
                                    icon = Icons.Default.Settings,
                                    desc = "Settings",
                                    tint = Color(0xFFCBD5E1),
                                    onClick = { onNavigate(AppRoutes.SETTINGS) },
                                    tag = "quick_settings_btn"
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Supported Languages Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Languages & Runtimes", style = MaterialTheme.typography.titleMedium)
                    StatusPill(
                        label = if (isDesktopMode) "Desktop Mode" else "Mobile Mode",
                        accent = VikkuBlue
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LanguageRegistry.homeLanguageChips.forEach { spec ->
                        Surface(
                            onClick = { onQuickLanguageSelect(spec.id) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                LanguageBadge(spec = spec, size = 38.dp)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = spec.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Main IDE Tools Grid
        item {
            Text("Developer Workstation", style = MaterialTheme.typography.titleMedium)
        }
        item {
            val actions = listOf(
                HomeActionItem("Code Editor", "Multi-tab syntax & IntelliSense", Icons.Default.Code, VikkuBlue, "nav_editor") {
                    onNavigate(AppRoutes.WORKSPACE)
                },
                HomeActionItem("AI Assistant", "Vikku AI project agent", Icons.Default.AutoAwesome, VikkuViolet, "nav_ai") {
                    onNavigate(AppRoutes.AI)
                },
                HomeActionItem("Learn & Practice", "Tutorials, examples & challenges", Icons.AutoMirrored.Filled.LibraryBooks, VikkuCyan, "nav_learn") {
                    onNavigate(AppRoutes.LEARN)
                },
                HomeActionItem("Run & Debug", "Live preview, SQLite & console", Icons.Default.PlayArrow, VikkuEmerald, "nav_run") {
                    onQuickRun()
                },
                HomeActionItem("Build Projects", "APK packager & GitHub Actions", Icons.Default.RocketLaunch, VikkuAmber, "nav_build") {
                    onNavigate("${AppRoutes.GIT_APK}?tab=apk")
                },
                HomeActionItem("Dev Tools", "JSON, Regex, Base64, API tester", Icons.Default.Handyman, Color(0xFFEC4899), "nav_devtools") {
                    onNavigate(AppRoutes.DEV_TOOLS)
                },
                HomeActionItem("Git & GitHub", "Auth, clone, commit, push, branch", Icons.Default.Build, Color(0xFFF97316), "nav_git") {
                    onNavigate("${AppRoutes.GIT_APK}?tab=git")
                },
                HomeActionItem("Terminal", "Multi-session workspace shell", Icons.Default.Terminal, Color(0xFF14B8A6), "nav_terminal") {
                    onNavigate("${AppRoutes.WORKSPACE}?tab=terminal")
                },
                HomeActionItem("Settings", "Theme, fonts, layout & AI model", Icons.Default.Settings, Color(0xFF64748B), "nav_settings") {
                    onNavigate(AppRoutes.SETTINGS)
                }
            )
            val cols = if (isWideScreen) 3 else 2
            ActionGrid(items = actions, columns = cols)
        }

        // 4. Workspace & Files Hub (Projects, Examples, Templates, Files, Downloads, Recycle Bin, Favorites, Recent)
        item {
            Text("Workspace & Files", style = MaterialTheme.typography.titleMedium)
        }
        item {
            val folders = listOf(
                HomeActionItem("Projects", "$projectCount project(s)", Icons.Default.Folder, VikkuAmber, "hub_projects") { onOpenExplorerTab(0) },
                HomeActionItem("Examples", "Runnable demos", Icons.Default.Code, VikkuCyan, "hub_examples") { onOpenExplorerTab(1) },
                HomeActionItem("Templates", "8 starter kits", Icons.Default.ViewModule, VikkuViolet, "hub_templates") { onOpenExplorerTab(2) },
                HomeActionItem("Files", "Explorer & SAF", Icons.Default.FolderOpen, VikkuBlue, "hub_files") { onOpenExplorerTab(3) },
                HomeActionItem("Downloads", "$downloadsCount file(s)", Icons.Default.Download, VikkuEmerald, "hub_downloads") { onOpenExplorerTab(4) },
                HomeActionItem("Recycle Bin", "$trashCount item(s)", Icons.Default.DeleteOutline, Color(0xFFEF4444), "hub_trash") { onOpenExplorerTab(5) },
                HomeActionItem("Favorites", "$favoritesCount starred", Icons.Default.Star, VikkuAmber, "hub_favorites") { onOpenExplorerTab(6) },
                HomeActionItem("Recent Files", "$recentCount recent", Icons.Default.History, Color(0xFF94A3B8), "hub_recent") { onOpenExplorerTab(7) }
            )
            ActionGrid(items = folders, columns = if (isWideScreen) 4 else 2)
        }
    }
}

private data class HomeActionItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val tag: String,
    val onClick: () -> Unit
)

@Composable
private fun ActionGrid(items: List<HomeActionItem>, columns: Int) {
    val rows = items.chunked(columns)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { item ->
                    Surface(
                        onClick = item.onClick,
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .weight(1f)
                            .testTag(item.tag)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = item.accent.copy(alpha = 0.16f),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.title,
                                        tint = item.accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                repeat(columns - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun QuickIconPill(
    icon: ImageVector,
    desc: String,
    tint: Color,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF162440),
        border = BorderStroke(1.dp, Color(0xFF28406C)),
        modifier = Modifier.size(44.dp).testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(20.dp))
        }
    }
}
