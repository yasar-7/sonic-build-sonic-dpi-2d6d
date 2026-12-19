package com.example

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.shortcuts.ShortcutHelper
import com.example.dpi.ShizukuDpiEngine
import com.example.ui.MainViewModel
import com.example.ui.SonicDestination
import com.example.ui.screens.DeveloperStudioScreen
import com.example.ui.screens.DpiManagerScreen
import com.example.ui.screens.ExtensionsScreen
import com.example.ui.screens.FileReaderScreen
import com.example.ui.screens.GamingAutomationScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OfflineAiScreen
import com.example.ui.screens.ProjectExplorerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShortcutsScreen
import com.example.ui.screens.UpdateStudioScreen
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SonicDpiTheme
import com.example.ui.theme.SonicVisualTokens
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.parseHexColor
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        ShizukuDpiEngine.initialize()
        handleShortcutIntent(intent)

        setContent {
            val themes by viewModel.themes.collectAsStateWithLifecycle()
            val activeTheme = themes.firstOrNull { it.isActive }
            val tokens = remember(activeTheme) {
                if (activeTheme == null) SonicVisualTokens()
                else SonicVisualTokens(
                    accent = parseHexColor(activeTheme.accentHex),
                    secondaryAccent = parseHexColor(activeTheme.secondaryAccentHex),
                    cornerRadius = activeTheme.cornerRadiusDp.dp,
                    glassAlpha = activeTheme.cardGlassAlpha,
                    spacingScale = activeTheme.spacingScale,
                    buttonStyle = activeTheme.buttonStyle
                )
            }

            SonicDpiTheme(tokens = tokens) {
                SonicAppShell(
                    viewModel = viewModel,
                    onConnectShizuku = {
                        ShizukuDpiEngine.requestAuthorization(this@MainActivity) { granted, message ->
                            viewModel.refreshSystemState()
                            viewModel.notifyMessage(message)
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShortcutIntent(intent)
    }

    private fun handleShortcutIntent(intent: Intent?) {
        val action = intent?.action ?: return
        when (action) {
            ShortcutHelper.ACTION_GAMING -> viewModel.applyGamingMode(launchGame = true)
            ShortcutHelper.ACTION_NORMAL -> viewModel.restoreNormalMode()
            ShortcutHelper.ACTION_EMERGENCY -> viewModel.emergencyReset()
            ShortcutHelper.ACTION_PROFILE -> {
                val id = intent.getLongExtra(ShortcutHelper.EXTRA_PROFILE_ID, -1L)
                val prof = viewModel.profiles.value.find { it.id == id }
                if (prof != null) viewModel.applyGamingMode(prof, launchGame = false)
            }
        }
    }
}

private fun destinationIcon(dest: SonicDestination): ImageVector = when (dest) {
    SonicDestination.HOME -> Icons.Rounded.Home
    SonicDestination.DPI_MANAGER -> Icons.Rounded.Tune
    SonicDestination.SHORTCUTS -> Icons.Rounded.Widgets
    SonicDestination.GAMING -> Icons.Rounded.Gamepad
    SonicDestination.FILE_READER -> Icons.Rounded.Description
    SonicDestination.OFFLINE_AI -> Icons.Rounded.AutoAwesome
    SonicDestination.PROJECT_EXPLORER -> Icons.Rounded.FolderOpen
    SonicDestination.DEV_STUDIO -> Icons.Rounded.Code
    SonicDestination.EXTENSIONS -> Icons.Rounded.Extension
    SonicDestination.UPDATE_STUDIO -> Icons.Rounded.SystemUpdateAlt
    SonicDestination.SETTINGS -> Icons.Rounded.Settings
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SonicAppShell(viewModel: MainViewModel, onConnectShizuku: () -> Unit) {
    val current by viewModel.currentDestination.collectAsStateWithLifecycle()
    val toast by viewModel.toastMessage.collectAsStateWithLifecycle()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toast) {
        toast?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    if (current != SonicDestination.HOME) {
        BackHandler { viewModel.navigate(SonicDestination.HOME) }
    }

    val bottomTabs = remember {
        listOf(
            SonicDestination.HOME,
            SonicDestination.DPI_MANAGER,
            SonicDestination.FILE_READER,
            SonicDestination.OFFLINE_AI,
            SonicDestination.DEV_STUDIO
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(AmoledBlack)) {
        val isExpanded = maxWidth >= 840.dp

        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = Color(0xFF06090F),
                    drawerContentColor = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.width(292.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 12.dp, horizontal = 8.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(
                                "SONIC AI DPI",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "No-Root AMOLED Utility & Studio",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        HorizontalDivider(color = Color(0x1EFFFFFF), modifier = Modifier.padding(vertical = 8.dp))
                        SonicDestination.entries.forEach { dest ->
                            NavigationDrawerItem(
                                icon = { Icon(destinationIcon(dest), contentDescription = null, modifier = Modifier.size(20.dp)) },
                                label = { Text(dest.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                selected = current == dest,
                                onClick = {
                                    viewModel.navigate(dest)
                                    scope.launch { drawerState.close() }
                                },
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    unselectedContainerColor = Color.Transparent,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = MaterialTheme.colorScheme.onBackground
                                ),
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                if (isExpanded) {
                    NavigationRail(
                        containerColor = ObsidianSurface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                    ) {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Rounded.Menu, contentDescription = "All Modules", tint = MaterialTheme.colorScheme.primary)
                        }
                        bottomTabs.forEach { dest ->
                            NavigationRailItem(
                                selected = current == dest,
                                onClick = { viewModel.navigate(dest) },
                                icon = { Icon(destinationIcon(dest), contentDescription = dest.shortLabel) },
                                label = { Text(dest.shortLabel) }
                            )
                        }
                    }
                }

                Scaffold(
                    containerColor = AmoledBlack,
                    contentWindowInsets = WindowInsets.statusBars,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color(0xFF05080F),
                                titleContentColor = MaterialTheme.colorScheme.onBackground
                            ),
                            navigationIcon = {
                                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                    Icon(Icons.Rounded.Menu, contentDescription = "Open module menu", tint = MaterialTheme.colorScheme.primary)
                                }
                            },
                            title = {
                                Text(
                                    current.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    },
                    bottomBar = {
                        if (!isExpanded) {
                            NavigationBar(
                                containerColor = Color(0xFF06090F),
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                bottomTabs.forEach { dest ->
                                    NavigationBarItem(
                                        selected = current == dest,
                                        onClick = { viewModel.navigate(dest) },
                                        icon = { Icon(destinationIcon(dest), contentDescription = dest.shortLabel) },
                                        label = { Text(dest.shortLabel, maxLines = 1) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                            unselectedIconColor = TextSecondary,
                                            unselectedTextColor = TextSecondary
                                        )
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .background(AmoledBlack)
                    ) {
                        when (current) {
                            SonicDestination.HOME -> HomeScreen(viewModel)
                            SonicDestination.DPI_MANAGER -> DpiManagerScreen(viewModel)
                            SonicDestination.SHORTCUTS -> ShortcutsScreen(viewModel)
                            SonicDestination.GAMING -> GamingAutomationScreen(viewModel)
                            SonicDestination.FILE_READER -> FileReaderScreen(viewModel)
                            SonicDestination.OFFLINE_AI -> OfflineAiScreen(viewModel)
                            SonicDestination.PROJECT_EXPLORER -> ProjectExplorerScreen(viewModel)
                            SonicDestination.DEV_STUDIO -> DeveloperStudioScreen(viewModel)
                            SonicDestination.EXTENSIONS -> ExtensionsScreen(viewModel)
                            SonicDestination.UPDATE_STUDIO -> UpdateStudioScreen(viewModel)
                            SonicDestination.SETTINGS -> SettingsScreen(viewModel, onConnectShizuku)
                        }
                    }
                }
            }
        }
    }
}
