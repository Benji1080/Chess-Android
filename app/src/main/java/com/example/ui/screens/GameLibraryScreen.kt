package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.ChessComApi
import com.example.model.Language
import com.example.model.StoredGame
import com.example.ui.components.ChessPrimaryButton
import com.example.ui.i18n.tr
import com.example.ui.theme.ChessColors
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.viewmodel.ChessComSearchState

@Composable
fun GameLibraryScreen(
    language: Language,
    games: List<StoredGame>,
    chessComState: ChessComSearchState,
    pendingChessComQuery: String?,
    onConsumePendingQuery: () -> String?,
    onFetchChessCom: (String, Int, (ChessComSearchState) -> Unit) -> Unit,
    onClearChessComStatus: () -> Unit,
    onOpenGame: (String) -> Unit,
    onDeleteGame: (String) -> Unit,
    onImportPgn: (String) -> Int,
    onMessage: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") } // all | chess.com | analyzed | sparring | sample
    var showImportDialog by remember { mutableStateOf(false) }
    var importTab by remember { mutableIntStateOf(0) } // 0 = Chess.com, 1 = PGN
    var chessComUserInput by remember { mutableStateOf("") }
    var fetchLimit by remember { mutableIntStateOf(20) }
    var pgnText by remember { mutableStateOf("") }

    fun triggerChessComFetch(raw: String, closeDialogOnSuccess: Boolean = false) {
        val clean = ChessComApi.normalizeUsername(raw)
        if (clean.isEmpty()) return
        query = clean
        chessComUserInput = clean
        onFetchChessCom(clean, fetchLimit) { done ->
            if (done.errorEn != null) {
                onMessage(tr(language, done.errorFa ?: "خطا در دریافت بازی‌ها", done.errorEn))
            } else if (done.profile != null) {
                if (closeDialogOnSuccess) showImportDialog = false
                val msg = if (done.importedCount > 0) {
                    tr(
                        language,
                        "${done.importedCount} بازی از ${done.profile.username} اضافه شد",
                        "Imported ${done.importedCount} game(s) for ${done.profile.username}"
                    )
                } else {
                    tr(
                        language,
                        "همه بازی‌های اخیر ${done.profile.username} قبلاً اضافه شده بود.",
                        "All recent games for ${done.profile.username} are already imported."
                    )
                }
                onMessage(msg)
            }
        }
    }

    LaunchedEffect(pendingChessComQuery) {
        if (!pendingChessComQuery.isNullOrBlank()) {
            val q = onConsumePendingQuery()
            if (!q.isNullOrBlank()) {
                filter = "all"
                triggerChessComFetch(q, closeDialogOnSuccess = false)
            }
        }
    }

    val filtered = remember(games, query, filter) {
        games.filter { g ->
            val matchFilter = when (filter) {
                "chess.com" -> g.source == "chess.com"
                "analyzed" -> g.summary != null
                "sparring" -> g.source == "sparring"
                "sample" -> g.source == "sample"
                else -> true
            }
            val q = ChessComApi.normalizeUsername(query).lowercase()
            val matchQuery = q.isEmpty() ||
                g.white.lowercase().contains(q) ||
                g.black.lowercase().contains(q) ||
                (g.openingName?.lowercase()?.contains(q) == true) ||
                (g.openingEco?.lowercase()?.contains(q) == true)
            matchFilter && matchQuery
        }
    }

    val canFetchQuery = remember(query) { ChessComApi.isLikelyUsername(query) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(ChessColors.Canvas),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(tr(language, "کتابخانه بازی‌ها", "Game Library"), style = MaterialTheme.typography.headlineMedium)
                    Text(tr(language, "${games.size} بازی ذخیره شده محلی", "${games.size} games stored locally"), style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.width(8.dp))
                ChessPrimaryButton(
                    text = tr(language, "افزودن بازی", "Import"),
                    testTag = "open_import_pgn_btn",
                    onClick = {
                        if (ChessComApi.isLikelyUsername(query)) {
                            chessComUserInput = ChessComApi.normalizeUsername(query)
                            importTab = 0
                        }
                        showImportDialog = true
                    },
                    modifier = Modifier.width(136.dp),
                    leading = { Icon(Icons.Filled.Add, null, tint = ChessColors.ChessGreenInk, modifier = Modifier.size(16.dp)) }
                )
            }
        }

        // Unified Search Bar (local library + direct Chess.com username lookup)
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = {
                    Text(
                        tr(language, "یوزر Chess.com یا نام بازیکن / گشایش...", "Chess.com username, player, or opening..."),
                        color = ChessColors.IvoryDim
                    )
                },
                leadingIcon = { Icon(Icons.Filled.Search, null, tint = ChessColors.IvoryDim) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = {
                            query = ""
                            onClearChessComStatus()
                        }) {
                            Icon(Icons.Filled.Close, tr(language, "پاک کردن", "Clear"), tint = ChessColors.IvoryMuted)
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        if (canFetchQuery && !chessComState.loading) {
                            triggerChessComFetch(query)
                        }
                    }
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ChessColors.ChessGreen,
                    unfocusedBorderColor = ChessColors.LineStrong,
                    focusedTextColor = ChessColors.Ivory,
                    unfocusedTextColor = ChessColors.Ivory,
                    focusedContainerColor = ChessColors.Surface,
                    unfocusedContainerColor = ChessColors.Surface
                ),
                modifier = Modifier.fillMaxWidth().testTag("library_search_input")
            )
        }

        // Inline Chess.com Lookup Action whenever a valid username is entered
        if (canFetchQuery) {
            item {
                val normalized = ChessComApi.normalizeUsername(query)
                Surface(
                    color = ChessColors.Surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ChessColors.ChessGreen.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .clickable(enabled = !chessComState.loading) { triggerChessComFetch(normalized) }
                        .testTag("library_chesscom_lookup_btn")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            if (chessComState.loading) {
                                CircularProgressIndicator(
                                    color = ChessColors.ChessGreen,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Icon(Icons.Filled.CloudDownload, null, tint = ChessColors.ChessGreen, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (chessComState.loading) {
                                        tr(language, "در حال دریافت بازی‌های «$normalized»...", "Fetching games for '$normalized'...")
                                    } else {
                                        tr(language, "جستجو و دریافت از Chess.com: $normalized", "Fetch Chess.com games for $normalized")
                                    },
                                    color = ChessColors.Ivory,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    tr(language, "دریافت تا $fetchLimit بازی استاندارد اخیر با PGN", "Pulls up to $fetchLimit recent standard games with PGN"),
                                    color = ChessColors.IvoryDim,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Chess.com Fetch Result / Error Banner
        if (chessComState.errorEn != null) {
            item {
                Surface(
                    color = ChessColors.Danger.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ChessColors.Danger.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            tr(language, chessComState.errorFa ?: chessComState.errorEn, chessComState.errorEn),
                            color = ChessColors.Danger,
                            fontSize = 12.5.sp,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onClearChessComStatus) {
                            Icon(Icons.Filled.Close, tr(language, "بستن", "Dismiss"), tint = ChessColors.IvoryDim)
                        }
                    }
                }
            }
        } else if (chessComState.profile != null && !chessComState.loading) {
            val prof = chessComState.profile
            item {
                Surface(
                    color = ChessColors.ChessGreen.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ChessColors.ChessGreen.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            if (prof.avatarUrl != null) {
                                AsyncImage(
                                    model = prof.avatarUrl,
                                    contentDescription = prof.username,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(36.dp).clip(CircleShape)
                                )
                                Spacer(Modifier.width(10.dp))
                            }
                            Column {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        buildString {
                                            if (prof.title != null) append("${prof.title} ")
                                            append(prof.username)
                                        },
                                        color = ChessColors.Ivory,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp
                                    )
                                }
                                Text(
                                    tr(
                                        language,
                                        "${chessComState.importedCount} بازی جدید اضافه شد" +
                                            if (chessComState.skippedCount > 0) " · ${chessComState.skippedCount} تکراری" else "",
                                        "${chessComState.importedCount} new added" +
                                            if (chessComState.skippedCount > 0) " · ${chessComState.skippedCount} already saved" else ""
                                    ),
                                    color = ChessColors.ChessGreen,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                        IconButton(onClick = onClearChessComStatus) {
                            Icon(Icons.Filled.Close, tr(language, "بستن", "Dismiss"), tint = ChessColors.IvoryDim)
                        }
                    }
                }
            }
        }

        // Filter Chips
        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "all" to tr(language, "همه", "All"),
                    "chess.com" to "Chess.com",
                    "analyzed" to tr(language, "تحلیل‌شده", "Analyzed"),
                    "sparring" to tr(language, "با موتور", "Sparring"),
                    "sample" to tr(language, "نمونه", "Samples")
                ).forEach { (id, lbl) ->
                    FilterChip(
                        selected = filter == id,
                        onClick = { filter = id },
                        label = { Text(lbl) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChessColors.ChessGreen,
                            selectedLabelColor = ChessColors.ChessGreenInk
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Surface(
                    color = ChessColors.Surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp)).padding(24.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            tr(language, "بازی محلی‌ای با این فیلتر پیدا نشد.", "No local games match this filter."),
                            color = ChessColors.IvoryMuted,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (canFetchQuery && !chessComState.loading) {
                            Text(
                                tr(
                                    language,
                                    "برای جستجو و دریافت بازی‌های آنلاین، دکمه «جستجو و دریافت از Chess.com» بالا را بزنید.",
                                    "Tap 'Fetch Chess.com games' above to pull online games for this username."
                                ),
                                color = ChessColors.IvoryDim,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { g ->
                Surface(
                    color = ChessColors.Surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp))
                        .clickable { onOpenGame(g.id) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    "${g.white} — ${g.black}",
                                    color = ChessColors.Ivory,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "${g.date} · ${g.openingName ?: g.openingEco ?: "Open"} · ${g.moveCount} ${tr(language, "حرکت", "moves")} · ${g.result}",
                                color = ChessColors.IvoryDim,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    color = if (g.source == "chess.com") ChessColors.Blue.copy(alpha = 0.2f) else ChessColors.SurfaceElevated,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        g.source.uppercase(),
                                        color = if (g.source == "chess.com") ChessColors.Blue else ChessColors.IvoryMuted,
                                        fontSize = 10.sp,
                                        fontFamily = JetBrainsMonoFamily,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                if (g.summary != null) {
                                    Surface(color = ChessColors.ChessGreen.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            "%.0f%% / %.0f%%".format(g.summary.whiteAccuracy, g.summary.blackAccuracy),
                                            color = ChessColors.ChessGreen,
                                            fontSize = 10.sp,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Row {
                            IconButton(onClick = { onOpenGame(g.id) }) {
                                Icon(Icons.Filled.Science, tr(language, "تحلیل", "Analyze"), tint = ChessColors.ChessGreen)
                            }
                            IconButton(onClick = { onDeleteGame(g.id) }) {
                                Icon(Icons.Filled.DeleteOutline, tr(language, "حذف", "Delete"), tint = ChessColors.IvoryDim)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { if (!chessComState.loading) showImportDialog = false },
            containerColor = ChessColors.Surface,
            title = { Text(tr(language, "وارد کردن بازی", "Import Games"), color = ChessColors.Ivory) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TabRow(
                        selectedTabIndex = importTab,
                        containerColor = ChessColors.SurfaceInset,
                        contentColor = ChessColors.ChessGreen,
                        indicator = { tabPositions ->
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(tabPositions[importTab]),
                                color = ChessColors.ChessGreen
                            )
                        },
                        modifier = Modifier.clip(RoundedCornerShape(8.dp))
                    ) {
                        Tab(
                            selected = importTab == 0,
                            onClick = { importTab = 0 },
                            text = { Text("Chess.com", fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("import_tab_chesscom")
                        )
                        Tab(
                            selected = importTab == 1,
                            onClick = { importTab = 1 },
                            text = { Text("PGN", fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("import_tab_pgn")
                        )
                    }

                    if (importTab == 0) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            OutlinedTextField(
                                value = chessComUserInput,
                                onValueChange = {
                                    chessComUserInput = it
                                    if (chessComState.errorEn != null) onClearChessComStatus()
                                },
                                label = { Text("Chess.com username") },
                                placeholder = { Text("e.g. Hikaru, MagnusCarlsen", color = ChessColors.IvoryDim) },
                                leadingIcon = { Icon(Icons.Filled.PersonSearch, null, tint = ChessColors.ChessGreen) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        if (ChessComApi.isLikelyUsername(chessComUserInput) && !chessComState.loading) {
                                            triggerChessComFetch(chessComUserInput, closeDialogOnSuccess = true)
                                        }
                                    }
                                ),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ChessColors.ChessGreen,
                                    unfocusedBorderColor = ChessColors.LineStrong,
                                    focusedTextColor = ChessColors.Ivory,
                                    unfocusedTextColor = ChessColors.Ivory
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("import_chesscom_input")
                            )
                        }
                        Text(
                            tr(language, "تعداد بازی‌های اخیر:", "Recent games to fetch:"),
                            color = ChessColors.IvoryMuted,
                            fontSize = 12.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(10, 20, 40).forEach { count ->
                                FilterChip(
                                    selected = fetchLimit == count,
                                    onClick = { fetchLimit = count },
                                    label = { Text("$count", fontFamily = JetBrainsMonoFamily) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ChessColors.ChessGreen.copy(alpha = 0.22f),
                                        selectedLabelColor = ChessColors.ChessGreen
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        if (chessComState.loading) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(color = ChessColors.ChessGreen, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                Text(tr(language, "در حال اتصال به Chess.com...", "Connecting to Chess.com..."), color = ChessColors.IvoryMuted, fontSize = 12.sp)
                            }
                        }
                        chessComState.errorEn?.let { err ->
                            Text(tr(language, chessComState.errorFa ?: err, err), color = ChessColors.Danger, fontSize = 12.sp)
                        }
                    } else {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            OutlinedTextField(
                                value = pgnText,
                                onValueChange = { pgnText = it },
                                placeholder = { Text("1. e4 e5 2. Nf3 Nc6 3. Bc4 ...", color = ChessColors.IvoryDim) },
                                minLines = 6,
                                maxLines = 12,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ChessColors.ChessGreen,
                                    unfocusedBorderColor = ChessColors.LineStrong,
                                    focusedTextColor = ChessColors.Ivory,
                                    unfocusedTextColor = ChessColors.Ivory
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("import_pgn_input")
                            )
                        }
                    }
                }
            },
            confirmButton = {
                if (importTab == 0) {
                    TextButton(
                        enabled = !chessComState.loading && chessComUserInput.isNotBlank(),
                        onClick = { triggerChessComFetch(chessComUserInput, closeDialogOnSuccess = true) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                tr(language, "جستجو و دریافت", "Fetch Games"),
                                color = if (!chessComState.loading && chessComUserInput.isNotBlank()) ChessColors.ChessGreen else ChessColors.IvoryDim,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else {
                    TextButton(onClick = {
                        val count = onImportPgn(pgnText)
                        if (count > 0) {
                            onMessage(tr(language, "$count بازی اضافه شد", "Imported $count game(s)"))
                            pgnText = ""
                            showImportDialog = false
                        } else {
                            onMessage(tr(language, "متن PGN معتبر نیست", "Invalid PGN text"))
                        }
                    }) {
                        Text(tr(language, "وارد کردن", "Import"), color = ChessColors.ChessGreen, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !chessComState.loading,
                    onClick = { showImportDialog = false }
                ) {
                    Text(tr(language, "انصراف", "Cancel"), color = ChessColors.IvoryMuted)
                }
            }
        )
    }
}
