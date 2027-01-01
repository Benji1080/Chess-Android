package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ChessComApi
import com.example.model.Language
import com.example.model.NavRoute
import com.example.ui.components.routeIcon
import com.example.ui.i18n.ALL_NAV_ITEMS
import com.example.ui.i18n.NAV_GROUP_LABELS
import com.example.ui.i18n.navTitle
import com.example.ui.i18n.tr
import com.example.ui.screens.DailyTrainingScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EndgamesScreen
import com.example.ui.screens.GameAnalysisScreen
import com.example.ui.screens.GameLibraryScreen
import com.example.ui.screens.OpeningPuzzlesScreen
import com.example.ui.screens.OpeningsScreen
import com.example.ui.screens.PersonalPuzzlesScreen
import com.example.ui.screens.PlayVsBotScreen
import com.example.ui.screens.PlayerProfileScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ChessColors
import com.example.ui.theme.ChessEvolutionTheme
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: MainViewModel = viewModel()
            ChessEvolutionAppShell(vm)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChessEvolutionAppShell(vm: MainViewModel) {
    val prefs by vm.prefs.collectAsState()
    val ready by vm.ready.collectAsState()
    val currentRoute by vm.currentRoute.collectAsState()
    val activeGameId by vm.activeGameId.collectAsState()
    val games by vm.games.collectAsState()
    val puzzles by vm.puzzles.collectAsState()
    val attempts by vm.attempts.collectAsState()
    val sessions by vm.sessions.collectAsState()
    val openings by vm.openings.collectAsState()
    val snapshots by vm.snapshots.collectAsState()
    val dueCount by vm.duePuzzlesCount.collectAsState()
    val openingPuzzleProgress by vm.openingPuzzleProgress.collectAsState()
    val masteredCheckmates by vm.masteredCheckmates.collectAsState()
    val analysisProgress by vm.analysisProgress.collectAsState()
    val toastMessage by vm.toastMessage.collectAsState()
    val chessComState by vm.chessComState.collectAsState()
    val pendingChessComQuery by vm.pendingChessComQuery.collectAsState()
    val stockfishState by vm.stockfishState.collectAsState()

    val lang = prefs.language
    val layoutDir = if (lang == Language.FA) LayoutDirection.Rtl else LayoutDirection.Ltr
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showSearchDialog by remember { mutableStateOf(false) }

    val activeGame = remember(games, activeGameId) {
        games.find { it.id == activeGameId } ?: games.firstOrNull()
    }
    val dailyPlan = remember(sessions, puzzles, attempts, prefs.dailyTargetMinutes) {
        vm.currentDailyPlan(sessions, puzzles, attempts, prefs.dailyTargetMinutes)
    }

    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.clearToast()
        }
    }

    BackHandler(enabled = drawerState.isOpen || currentRoute != NavRoute.DASHBOARD) {
        if (drawerState.isOpen) {
            scope.launch { drawerState.close() }
        } else {
            vm.navigateBack()
        }
    }

    ChessEvolutionTheme(language = lang) {
        CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = ChessColors.Surface,
                        drawerContentColor = ChessColors.Ivory,
                        modifier = Modifier.widthIn(max = 300.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "Chess Evolution AI",
                                color = ChessColors.Ivory,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                            Text(
                                text = tr(lang, "آفلاین · کاملاً محلی · بدون سرور پولی", "Offline · Local-first · Zero paid APIs"),
                                color = ChessColors.ChessGreen,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                            )
                            HorizontalDivider(color = ChessColors.Hairline)
                            LazyColumn(modifier = Modifier.weight(1f)) {
                                val groups = listOf("play_analyze", "train", "study", "insights")
                                groups.forEach { groupKey ->
                                    val groupLabel = NAV_GROUP_LABELS[groupKey]?.let { tr(lang, it.first, it.second) } ?: groupKey
                                    item {
                                        Text(
                                            groupLabel,
                                            color = ChessColors.IvoryDim,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                        )
                                    }
                                    val groupItems = ALL_NAV_ITEMS.filter { it.group == groupKey }
                                    items(groupItems, key = { it.route.route }) { item ->
                                        NavigationDrawerItem(
                                            label = {
                                                Text(
                                                    tr(lang, item.fa, item.en),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            icon = { Icon(routeIcon(item.route), null, modifier = Modifier.size(20.dp)) },
                                            badge = if (item.route == NavRoute.PUZZLES && dueCount > 0) {
                                                {
                                                    Badge(containerColor = ChessColors.ChessGreen, contentColor = ChessColors.ChessGreenInk) {
                                                        Text("$dueCount")
                                                    }
                                                }
                                            } else null,
                                            selected = currentRoute == item.route,
                                            onClick = {
                                                vm.navigate(item.route)
                                                scope.launch { drawerState.close() }
                                            },
                                            colors = NavigationDrawerItemDefaults.colors(
                                                selectedContainerColor = ChessColors.ChessGreen.copy(alpha = 0.18f),
                                                selectedIconColor = ChessColors.ChessGreen,
                                                selectedTextColor = ChessColors.Ivory,
                                                unselectedIconColor = ChessColors.IvoryMuted,
                                                unselectedTextColor = ChessColors.IvoryMuted
                                            ),
                                            modifier = Modifier.padding(vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize().background(ChessColors.Canvas)) {
                    val isWide = maxWidth >= 840.dp

                    Row(modifier = Modifier.fillMaxSize()) {
                        if (isWide) {
                            NavigationRail(
                                containerColor = ChessColors.Surface,
                                contentColor = ChessColors.Ivory,
                                modifier = Modifier
                                    .windowInsetsPadding(WindowInsets.statusBars)
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                            ) {
                                listOf(
                                    NavRoute.DASHBOARD,
                                    NavRoute.PLAY,
                                    NavRoute.ANALYSIS,
                                    NavRoute.LIBRARY,
                                    NavRoute.PUZZLES,
                                    NavRoute.TRAINING,
                                    NavRoute.OPENINGS,
                                    NavRoute.ENDGAMES,
                                    NavRoute.SETTINGS
                                ).forEach { route ->
                                    NavigationRailItem(
                                        selected = currentRoute == route,
                                        onClick = { vm.navigate(route) },
                                        icon = {
                                            if (route == NavRoute.PUZZLES && dueCount > 0) {
                                                BadgedBox(badge = { Badge(containerColor = ChessColors.ChessGreen) { Text("$dueCount", color = ChessColors.ChessGreenInk) } }) {
                                                    Icon(routeIcon(route), navTitle(route, lang))
                                                }
                                            } else {
                                                Icon(routeIcon(route), navTitle(route, lang))
                                            }
                                        },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = ChessColors.ChessGreen,
                                            indicatorColor = ChessColors.ChessGreen.copy(alpha = 0.18f),
                                            unselectedIconColor = ChessColors.IvoryDim
                                        )
                                    )
                                }
                            }
                        }

                        Scaffold(
                            containerColor = ChessColors.Canvas,
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            topBar = {
                                TopAppBar(
                                    colors = TopAppBarDefaults.topAppBarColors(
                                        containerColor = ChessColors.Surface,
                                        titleContentColor = ChessColors.Ivory
                                    ),
                                    navigationIcon = {
                                        IconButton(
                                            onClick = { scope.launch { drawerState.open() } },
                                            modifier = Modifier.testTag("top_menu_btn")
                                        ) {
                                            Icon(Icons.Filled.Menu, tr(lang, "منو", "Menu"), tint = ChessColors.Ivory)
                                        }
                                    },
                                    title = {
                                        Text(
                                            text = navTitle(currentRoute, lang),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 17.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    actions = {
                                        IconButton(
                                            onClick = { showSearchDialog = true },
                                            modifier = Modifier.testTag("top_search_btn")
                                        ) {
                                            Icon(Icons.Filled.Search, tr(lang, "جستجو", "Quick Jump"), tint = ChessColors.IvoryMuted)
                                        }
                                        Surface(
                                            color = ChessColors.SurfaceElevated,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .padding(end = 10.dp)
                                                .heightIn(min = 36.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .border(1.dp, ChessColors.LineStrong, RoundedCornerShape(8.dp))
                                                .clickable {
                                                    vm.updatePreferences { p ->
                                                        p.copy(language = if (p.language == Language.FA) Language.EN else Language.FA)
                                                    }
                                                }
                                                .testTag("top_lang_toggle")
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            ) {
                                                Text(
                                                    text = if (lang == Language.FA) "EN" else "فا",
                                                    color = ChessColors.ChessGreen,
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                    }
                                )
                            },
                            bottomBar = {
                                if (!isWide) {
                                    NavigationBar(
                                        containerColor = ChessColors.Surface,
                                        windowInsets = WindowInsets.navigationBars
                                    ) {
                                        val tabs = listOf(
                                            Triple(NavRoute.DASHBOARD, tr(lang, "خانه", "Home"), routeIcon(NavRoute.DASHBOARD)),
                                            Triple(NavRoute.PLAY, tr(lang, "بازی", "Play"), routeIcon(NavRoute.PLAY)),
                                            Triple(NavRoute.PUZZLES, tr(lang, "معما", "Puzzles"), routeIcon(NavRoute.PUZZLES)),
                                            Triple(NavRoute.ANALYSIS, tr(lang, "تحلیل", "Review"), routeIcon(NavRoute.ANALYSIS))
                                        )
                                        tabs.forEach { (route, label, icon) ->
                                            NavigationBarItem(
                                                selected = currentRoute == route,
                                                onClick = { vm.navigate(route) },
                                                icon = {
                                                    if (route == NavRoute.PUZZLES && dueCount > 0) {
                                                        BadgedBox(badge = { Badge(containerColor = ChessColors.ChessGreen) { Text("$dueCount", color = ChessColors.ChessGreenInk) } }) {
                                                            Icon(icon, label)
                                                        }
                                                    } else {
                                                        Icon(icon, label)
                                                    }
                                                },
                                                label = { Text(label, maxLines = 1, fontSize = 11.sp) },
                                                colors = NavigationBarItemDefaults.colors(
                                                    selectedIconColor = ChessColors.ChessGreen,
                                                    selectedTextColor = ChessColors.ChessGreen,
                                                    indicatorColor = ChessColors.ChessGreen.copy(alpha = 0.16f),
                                                    unselectedIconColor = ChessColors.IvoryDim,
                                                    unselectedTextColor = ChessColors.IvoryDim
                                                )
                                            )
                                        }
                                        NavigationBarItem(
                                            selected = currentRoute !in tabs.map { it.first },
                                            onClick = { scope.launch { drawerState.open() } },
                                            icon = { Icon(Icons.Filled.MoreHoriz, tr(lang, "بیشتر", "More")) },
                                            label = { Text(tr(lang, "بیشتر", "More"), maxLines = 1, fontSize = 11.sp) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = ChessColors.ChessGreen,
                                                selectedTextColor = ChessColors.ChessGreen,
                                                indicatorColor = ChessColors.ChessGreen.copy(alpha = 0.16f),
                                                unselectedIconColor = ChessColors.IvoryDim,
                                                unselectedTextColor = ChessColors.IvoryDim
                                            )
                                        )
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                                    .background(ChessColors.Canvas),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                if (!ready) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = ChessColors.ChessGreen)
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .widthIn(max = if (isWide) 880.dp else 1000.dp)
                                    ) {
                                        when (currentRoute) {
                                            NavRoute.DASHBOARD -> DashboardScreen(
                                                language = lang,
                                                prefs = prefs,
                                                games = games,
                                                puzzles = puzzles,
                                                attempts = attempts,
                                                sessions = sessions,
                                                duePuzzlesCount = dueCount,
                                                dailyPlan = dailyPlan,
                                                onNavigate = { vm.navigate(it) },
                                                onOpenGame = { vm.openGameForAnalysis(it) }
                                            )
                                            NavRoute.PLAY -> PlayVsBotScreen(
                                                language = lang,
                                                prefs = prefs,
                                                onSaveAndAnalyze = { g -> vm.saveGame(g, openAnalysis = true) },
                                                onSaveGame = { g ->
                                                    vm.saveGame(g, openAnalysis = false)
                                                    vm.showToast(tr(lang, "بازی در کتابخانه ذخیره شد.", "Game saved to Library."))
                                                }
                                            )
                                            NavRoute.ANALYSIS -> GameAnalysisScreen(
                                                language = lang,
                                                prefs = prefs,
                                                game = activeGame,
                                                progress = analysisProgress,
                                                onRunAnalysis = { g -> vm.runFullAnalysis(g, prefs.defaultDepth) },
                                                onCancelAnalysis = { vm.cancelAnalysis() },
                                                onExtractPuzzles = { g ->
                                                    val n = vm.extractPuzzlesFromGame(g)
                                                    vm.showToast(
                                                        if (n > 0) tr(lang, "$n معمای جدید ساخته شد!", "$n new puzzles extracted!")
                                                        else tr(lang, "معمای جدیدی یافت نشد.", "No new puzzles found.")
                                                    )
                                                },
                                                onOpenEngineSettings = { vm.navigate(NavRoute.SETTINGS) }
                                            )
                                            NavRoute.LIBRARY -> GameLibraryScreen(
                                                language = lang,
                                                games = games,
                                                chessComState = chessComState,
                                                pendingChessComQuery = pendingChessComQuery,
                                                onConsumePendingQuery = { vm.consumePendingChessComQuery() },
                                                onFetchChessCom = { user, limit, done ->
                                                    vm.fetchChessComGames(user, limit, done)
                                                },
                                                onClearChessComStatus = { vm.clearChessComStatus() },
                                                onOpenGame = { vm.openGameForAnalysis(it) },
                                                onDeleteGame = { vm.deleteGame(it) },
                                                onImportPgn = { raw -> vm.importPgns(raw) },
                                                onMessage = { vm.showToast(it) }
                                            )
                                            NavRoute.PUZZLES -> PersonalPuzzlesScreen(
                                                language = lang,
                                                prefs = prefs,
                                                puzzles = puzzles,
                                                onPredictReply = { fen -> vm.predictPuzzleReply(fen) },
                                                onEvaluateCandidate = { fen, played, best ->
                                                    vm.evaluatePuzzleCandidate(fen, played, best)
                                                },
                                                onPredictContinuation = { fen ->
                                                    vm.predictFiveMoveContinuation(fen, maxFullMoves = 5)
                                                },
                                                onRecordAttempt = { p, ok, ms, hint, uci ->
                                                    vm.recordPuzzleAttempt(p, ok, ms, hint, uci)
                                                },
                                                onDeletePuzzle = { vm.deletePuzzle(it) },
                                                onClearAll = { vm.clearAllPuzzles() },
                                                onNavigate = { vm.navigate(it) }
                                            )
                                            NavRoute.OPENING_PUZZLES -> OpeningPuzzlesScreen(
                                                language = lang,
                                                prefs = prefs,
                                                progress = openingPuzzleProgress,
                                                onPredictContinuation = { fen ->
                                                    vm.predictFiveMoveContinuation(fen, maxFullMoves = 5)
                                                },
                                                onUpdateProgress = { vm.updateOpeningPuzzleProgress(it) }
                                            )
                                            NavRoute.TRAINING -> DailyTrainingScreen(
                                                language = lang,
                                                prefs = prefs,
                                                dailyPlan = dailyPlan,
                                                sessions = sessions,
                                                onChangeTargetMinutes = { m ->
                                                    vm.updatePreferences { it.copy(dailyTargetMinutes = m) }
                                                },
                                                onLogSession = { cat, mins, notes ->
                                                    vm.logTrainingSession(cat, mins, notes)
                                                    vm.showToast(tr(lang, "$mins دقیقه ثبت شد.", "Logged $mins min."))
                                                },
                                                onDeleteSession = { vm.deleteTrainingSession(it) },
                                                onNavigate = { vm.navigate(it) }
                                            )
                                            NavRoute.OPENINGS -> OpeningsScreen(
                                                language = lang,
                                                prefs = prefs,
                                                openings = openings,
                                                onSaveOpening = { vm.saveOpening(it) },
                                                onDeleteOpening = { vm.deleteOpening(it) }
                                            )
                                            NavRoute.ENDGAMES -> EndgamesScreen(
                                                language = lang,
                                                prefs = prefs,
                                                masteredCheckmates = masteredCheckmates,
                                                onMarkMastered = { vm.markCheckmateMastered(it) }
                                            )
                                            NavRoute.INTELLIGENCE -> PlayerProfileScreen(
                                                language = lang,
                                                prefs = prefs,
                                                games = games,
                                                attempts = attempts,
                                                sessions = sessions
                                            )
                                            NavRoute.PROGRESS -> ProgressScreen(
                                                language = lang,
                                                games = games,
                                                attempts = attempts,
                                                sessions = sessions,
                                                snapshots = snapshots
                                            )
                                            NavRoute.SETTINGS -> SettingsScreen(
                                                language = lang,
                                                prefs = prefs,
                                                stockfishState = stockfishState,
                                                onUpdatePrefs = { vm.updatePreferences(it) },
                                                onDownloadStockfish = { vm.downloadStockfish(it) },
                                                onCancelStockfishDownload = { vm.cancelStockfishDownload() },
                                                onDeleteStockfish = { vm.deleteStockfish(it) },
                                                onExportBackup = { vm.exportBackupJson() },
                                                onRestoreBackup = { vm.restoreBackupJson(it) },
                                                onWipeAll = { vm.wipeAllData() },
                                                onShowToast = { vm.showToast(it) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showSearchDialog) {
                var query by remember { mutableStateOf("") }
                val hits = remember(query) {
                    val q = query.trim().lowercase()
                    if (q.isEmpty()) ALL_NAV_ITEMS
                    else ALL_NAV_ITEMS.filter {
                        it.en.lowercase().contains(q) || it.fa.contains(q) || it.route.route.contains(q)
                    }
                }
                AlertDialog(
                    onDismissRequest = { showSearchDialog = false },
                    containerColor = ChessColors.Surface,
                    title = { Text(tr(lang, "پرش سریع", "Quick Jump"), color = ChessColors.Ivory) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                placeholder = {
                                    Text(tr(lang, "جستجوی بخش یا یوزر Chess.com...", "Search screens or Chess.com user..."))
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            val looksLikeUser = ChessComApi.isLikelyUsername(query)
                            if (looksLikeUser) {
                                val normalized = ChessComApi.normalizeUsername(query)
                                Surface(
                                    color = ChessColors.ChessGreen.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, ChessColors.ChessGreen.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                        .clickable {
                                            showSearchDialog = false
                                            vm.requestChessComSearch(normalized)
                                        }
                                        .testTag("quick_search_chesscom_btn")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                                    ) {
                                        Icon(Icons.Filled.PersonSearch, null, tint = ChessColors.ChessGreen, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            tr(lang, "جستجو و دریافت «$normalized» از Chess.com", "Search Chess.com user '$normalized'"),
                                            color = ChessColors.ChessGreen,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                            LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                                items(hits, key = { it.route.route }) { item ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                vm.navigate(item.route)
                                                showSearchDialog = false
                                            }
                                            .padding(horizontal = 10.dp, vertical = 12.dp)
                                    ) {
                                        Icon(routeIcon(item.route), null, tint = ChessColors.ChessGreen, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Text(tr(lang, item.fa, item.en), color = ChessColors.Ivory, fontSize = 14.sp)
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showSearchDialog = false }) {
                            Text(tr(lang, "بستن", "Close"), color = ChessColors.IvoryMuted)
                        }
                    }
                )
            }
        }
    }
}
