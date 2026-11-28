package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Style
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
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.AppLanguage
import com.example.data.model.ThemeMode
import com.example.ui.AppStrings
import com.example.ui.LexiViewModel
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FoldersScreen
import com.example.ui.screens.GlobalSearchScreen
import com.example.ui.screens.LearnScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.MatchGameScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SetDetailScreen
import com.example.ui.screens.SetsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatisticsScreen
import com.example.ui.screens.StudyScreen
import com.example.ui.screens.TestScreen
import com.example.ui.screens.WritingPracticeScreen
import kotlinx.coroutines.launch

data class NavDestinationItem(
    val route: String,
    val icon: ImageVector
)

val AllNavDestinations = listOf(
    NavDestinationItem("dashboard", Icons.Rounded.Home),
    NavDestinationItem("sets", Icons.Rounded.Layers),
    NavDestinationItem("study", Icons.Rounded.Style),
    NavDestinationItem("learn", Icons.Rounded.Psychology),
    NavDestinationItem("test", Icons.Rounded.Quiz),
    NavDestinationItem("match", Icons.Rounded.Extension),
    NavDestinationItem("writing", Icons.Rounded.EditNote),
    NavDestinationItem("library", Icons.Rounded.Book),
    NavDestinationItem("statistics", Icons.Rounded.AutoGraph),
    NavDestinationItem("folders", Icons.Rounded.Folder),
    NavDestinationItem("settings", Icons.Rounded.Settings)
)

val BottomNavRoutes = listOf("dashboard", "sets", "study", "library", "statistics")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LexiApp(viewModel: LexiViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (!state.isLoaded) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("LexiMaster", style = MaterialTheme.typography.headlineMedium)
        }
        return
    }

    if (!state.settings.onboardingCompleted) {
        OnboardingScreen(
            onComplete = { lang, goal, cats, firstSet ->
                viewModel.completeOnboarding(lang, goal, cats, firstSet)
            },
            onSkip = {
                viewModel.completeOnboarding(AppLanguage.EN, 50, emptyList(), null)
            }
        )
        return
    }

    val navController = rememberNavController()
    val navBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStack?.destination?.route ?: "dashboard"
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun launchModeWithSet(route: String, setId: String?) {
        viewModel.selectSetForMode(setId)
        navigateTopLevel(route)
    }

    val isFullScreenSubroute = currentRoute.startsWith("set_detail") || currentRoute == "search"

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 700.dp

        val mainContent: @Composable () -> Unit = {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    if (!isFullScreenSubroute) {
                        TopAppBar(
                            title = {
                                Text(
                                    text = AppStrings.navLabel(state.settings.language, currentRoute),
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            navigationIcon = {
                                if (!isWide) {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.testTag("open_drawer_btn")
                                    ) {
                                        Icon(Icons.Rounded.Menu, contentDescription = "Open navigation menu")
                                    }
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = { navController.navigate("search") },
                                    modifier = Modifier.testTag("topbar_search_btn")
                                ) {
                                    Icon(Icons.Rounded.Search, contentDescription = "Global search")
                                }
                                IconButton(
                                    onClick = {
                                        val next = if (state.settings.themeMode == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK
                                        viewModel.setThemeMode(next)
                                    },
                                    modifier = Modifier.testTag("topbar_theme_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (state.settings.themeMode == ThemeMode.DARK) {
                                            Icons.Rounded.LightMode
                                        } else {
                                            Icons.Rounded.DarkMode
                                        },
                                        contentDescription = "Toggle theme"
                                    )
                                }
                            }
                        )
                    }
                },
                bottomBar = {
                    if (!isWide && !isFullScreenSubroute) {
                        NavigationBar {
                            BottomNavRoutes.forEach { route ->
                                val item = AllNavDestinations.first { it.route == route }
                                NavigationBarItem(
                                    selected = currentRoute == route,
                                    onClick = { navigateTopLevel(route) },
                                    icon = { Icon(item.icon, contentDescription = null) },
                                    label = {
                                        Text(
                                            text = AppStrings.navLabel(state.settings.language, route),
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier.testTag("bottom_nav_$route")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isWide && !isFullScreenSubroute) {
                        NavigationRail(
                            modifier = Modifier
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                        ) {
                            Spacer(modifier = Modifier.height(8.dp))
                            AllNavDestinations.forEach { dest ->
                                val label = AppStrings.navLabel(state.settings.language, dest.route)
                                NavigationRailItem(
                                    selected = currentRoute == dest.route,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = { Icon(dest.icon, contentDescription = label) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("rail_nav_${dest.route}")
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = "dashboard",
                        modifier = Modifier.weight(1f)
                    ) {
                        composable("dashboard") {
                            DashboardScreen(
                                state = state,
                                onNavigate = { navigateTopLevel(it) },
                                onOpenSet = { navController.navigate("set_detail/$it") },
                                onOpenSearch = { navController.navigate("search") },
                                onSelectDailyGoal = { g ->
                                    viewModel.updateSettings { it.copy(dailyGoal = g, newCardsPerDay = g) }
                                },
                                onToggleFavoriteSet = { viewModel.toggleSetFavorite(it) },
                                onStartStudyWithSet = { launchModeWithSet("study", it) },
                                onSpeak = { txt, slow -> viewModel.speak(txt, slow) }
                            )
                        }
                        composable("sets") {
                            SetsScreen(
                                state = state,
                                onOpenSet = { navController.navigate("set_detail/$it") },
                                onCreateSet = { t, d, c, col, tags, fid, diff, cb ->
                                    viewModel.createSet(t, d, c, col, tags, fid, diff, cb)
                                },
                                onUpdateSet = { viewModel.updateSet(it) },
                                onDeleteSet = { viewModel.deleteSet(it) },
                                onDuplicateSet = { viewModel.duplicateSet(it) },
                                onToggleFavorite = { viewModel.toggleSetFavorite(it) },
                                onMoveToFolder = { sid, fid -> viewModel.moveSetToFolder(sid, fid) }
                            )
                        }
                        composable(
                            route = "set_detail/{setId}",
                            arguments = listOf(navArgument("setId") { type = NavType.StringType })
                        ) { entry ->
                            val setId = entry.arguments?.getString("setId").orEmpty()
                            SetDetailScreen(
                                setId = setId,
                                state = state,
                                onBack = { navController.popBackStack() },
                                onStartMode = { route, sid -> launchModeWithSet(route, sid) },
                                onUpsertCard = { viewModel.upsertCard(it) },
                                onAddBulkCards = { sid, drafts -> viewModel.addBulkCards(sid, drafts) },
                                onDeleteCard = { viewModel.deleteCard(it) },
                                onToggleCardFavorite = { viewModel.toggleCardFavorite(it) },
                                onSpeak = { txt, slow -> viewModel.speak(txt, slow) },
                                onExportSet = { sid, fmt -> viewModel.repository.exportSet(sid, fmt) },
                                onToast = { viewModel.showToast(it) }
                            )
                        }
                        composable("study") {
                            StudyScreen(
                                state = state,
                                onSelectSet = { viewModel.selectSetForMode(it) },
                                onRateCard = { card, rating, ms -> viewModel.rateStudyCard(card, rating, ms) },
                                onToggleFavorite = { viewModel.toggleCardFavorite(it) },
                                onSpeak = { txt, slow -> viewModel.speak(txt, slow) },
                                onToggleAutoSpeak = { enabled ->
                                    viewModel.updateSettings { it.copy(autoSpeakInStudy = enabled) }
                                },
                                onUpsertCard = { viewModel.upsertCard(it) }
                            )
                        }
                        composable("learn") {
                            LearnScreen(
                                state = state,
                                onSelectSet = { viewModel.selectSetForMode(it) },
                                onRecordAttempt = { c, ok, m, ms -> viewModel.recordModeAttempt(c, ok, m, ms) },
                                onSpeak = { txt, slow -> viewModel.speak(txt, slow) }
                            )
                        }
                        composable("test") {
                            TestScreen(
                                state = state,
                                onSelectSet = { viewModel.selectSetForMode(it) },
                                onRecordAttempt = { c, ok, m, ms -> viewModel.recordModeAttempt(c, ok, m, ms) },
                                onSpeak = { txt, slow -> viewModel.speak(txt, slow) }
                            )
                        }
                        composable("match") {
                            MatchGameScreen(
                                state = state,
                                onSelectSet = { viewModel.selectSetForMode(it) },
                                onSaveMatchRecord = { sid, diff, ms, score ->
                                    viewModel.saveMatchResult(sid, diff, ms, score)
                                },
                                onRecordAttempt = { c, ok, m, ms ->
                                    viewModel.recordModeAttempt(c, ok, m, ms, advanceSrs = false)
                                }
                            )
                        }
                        composable("writing") {
                            WritingPracticeScreen(
                                state = state,
                                onSelectSet = { viewModel.selectSetForMode(it) },
                                onUpdateTolerance = { tol ->
                                    viewModel.updateSettings { it.copy(spellingTolerance = tol) }
                                },
                                onRecordAttempt = { c, ok, m, ms -> viewModel.recordModeAttempt(c, ok, m, ms) },
                                onSpeak = { txt, slow -> viewModel.speak(txt, slow) }
                            )
                        }
                        composable("library") {
                            LibraryScreen(
                                state = state,
                                onOpenSet = { navController.navigate("set_detail/$it") },
                                onToggleFavorite = { viewModel.toggleSetFavorite(it) },
                                onAddCustomCategory = { viewModel.addCustomCategory(it) },
                                onImportDraftsIntoSet = { title, cat, drafts, cb ->
                                    viewModel.importDraftsAsNewSet(title, cat, drafts, cb)
                                }
                            )
                        }
                        composable("statistics") {
                            StatisticsScreen(
                                state = state,
                                onOpenSet = { navController.navigate("set_detail/$it") },
                                onSpeak = { txt, slow -> viewModel.speak(txt, slow) }
                            )
                        }
                        composable("folders") {
                            FoldersScreen(
                                state = state,
                                onOpenSet = { navController.navigate("set_detail/$it") },
                                onCreateFolder = { n, col, pid -> viewModel.createFolder(n, col, pid) },
                                onRenameFolder = { f, n, col -> viewModel.renameFolder(f, n, col) },
                                onDeleteFolder = { viewModel.deleteFolder(it) },
                                onMoveSetToFolder = { sid, fid -> viewModel.moveSetToFolder(sid, fid) },
                                onToggleFavoriteSet = { viewModel.toggleSetFavorite(it) }
                            )
                        }
                        composable("settings") {
                            SettingsScreen(
                                state = state,
                                onUpdateSettings = { viewModel.updateSettings(it) },
                                onExportFullBackup = { viewModel.repository.exportFullBackup() },
                                onRestoreBackup = { raw, replace -> viewModel.restoreBackup(raw, replace) },
                                onResetProgress = { viewModel.resetProgress() },
                                onResetApp = { viewModel.resetApplication() },
                                onSpeakSample = { txt, slow -> viewModel.speak(txt, slow) },
                                onToast = { viewModel.showToast(it) }
                            )
                        }
                        composable("search") {
                            GlobalSearchScreen(
                                state = state,
                                onBack = { navController.popBackStack() },
                                onOpenSet = { navController.navigate("set_detail/$it") },
                                onSpeak = { txt, slow -> viewModel.speak(txt, slow) }
                            )
                        }
                    }
                }
            }
        }

        if (isWide) {
            mainContent()
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(modifier = Modifier.width(290.dp)) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp)
                        ) {
                            Text(
                                text = "LexiMaster",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                            Text(
                                text = "Learn words. Remember forever.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(8.dp))
                            AllNavDestinations.forEach { dest ->
                                val label = AppStrings.navLabel(state.settings.language, dest.route)
                                NavigationDrawerItem(
                                    label = { Text(label) },
                                    selected = currentRoute == dest.route,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        navigateTopLevel(dest.route)
                                    },
                                    icon = { Icon(dest.icon, contentDescription = null) },
                                    modifier = Modifier.testTag("drawer_nav_${dest.route}")
                                )
                            }
                        }
                    }
                },
                content = mainContent
            )
        }
    }
}
