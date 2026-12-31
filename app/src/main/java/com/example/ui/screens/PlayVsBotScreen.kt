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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.ChessSoundPlayer
import com.example.chess.ChessGame
import com.example.chess.START_FEN
import com.example.engine.LocalChessEngine
import com.example.model.Language
import com.example.model.PieceColor
import com.example.model.PieceType
import com.example.model.StoredGame
import com.example.model.UserPreferences
import com.example.play.SparringAndClock
import com.example.ui.components.ChessBoardView
import com.example.ui.components.ChessPrimaryButton
import com.example.ui.components.MaterialBar
import com.example.ui.i18n.tr
import com.example.ui.theme.ChessColors
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

@Composable
fun PlayVsBotScreen(
    language: Language,
    prefs: UserPreferences,
    onSaveAndAnalyze: (StoredGame) -> Unit,
    onSaveGame: (StoredGame) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var playing by remember { mutableStateOf(false) }
    var selectedTierId by remember { mutableStateOf("club") }
    var colorChoice by remember { mutableStateOf("w") } // w | b | random
    var timeControlId by remember { mutableStateOf("rapid_10_0") }

    var game by remember { mutableStateOf(ChessGame(START_FEN)) }
    var fen by remember { mutableStateOf(START_FEN) }
    var playerColor by remember { mutableStateOf(PieceColor.WHITE) }
    var flipped by remember { mutableStateOf(false) }
    var lastFrom by remember { mutableStateOf<String?>(null) }
    var lastTo by remember { mutableStateOf<String?>(null) }
    var sanHistory by remember { mutableStateOf<List<String>>(emptyList()) }
    var botThinking by remember { mutableStateOf(false) }
    var botJob by remember { mutableStateOf<Job?>(null) }
    var gameResult by remember { mutableStateOf<String?>(null) }
    var resultReason by remember { mutableStateOf("") }
    var savedGame by remember { mutableStateOf<StoredGame?>(null) }

    var whiteMs by remember { mutableLongStateOf(600_000L) }
    var blackMs by remember { mutableLongStateOf(600_000L) }
    val tier = SparringAndClock.getTier(selectedTierId)
    val tc = SparringAndClock.getTimeControl(timeControlId)

    fun finishGame(result: String, reason: String) {
        if (gameResult != null) return
        botJob?.cancel()
        botJob = null
        botThinking = false
        gameResult = result
        resultReason = reason
        ChessSoundPlayer.playGameOver(context)
        if (game.getSanHistory().isNotEmpty()) {
            val stored = SparringAndClock.buildSparringStoredGame(game, playerColor, prefs.playerName, prefs.playerElo, tier, result)
            savedGame = stored
            onSaveGame(stored)
        }
    }

    fun triggerBotTurn() {
        if (gameResult != null || game.isGameOver() || game.turn == playerColor) return
        botJob?.cancel()
        val activeGameRef = game
        botThinking = true
        botJob = scope.launch {
            val currentFen = activeGameRef.toFen()
            delay(220)
            val res = withContext(Dispatchers.Default) {
                LocalChessEngine.analyzePosition(currentFen, tier.depth, tier.multiPv, tier.timeoutMs)
            }
            if (game !== activeGameRef || gameResult != null || activeGameRef.turn == playerColor) {
                botThinking = false
                return@launch
            }
            val uci = SparringAndClock.chooseBotMove(currentFen, res.lines, res.bestMoveUci, tier)
            if (uci != null && gameResult == null && game.turn != playerColor) {
                val applied = game.moveUci(uci)
                if (applied != null) {
                    if (tc.incrementSeconds > 0) {
                        if (applied.move.color == PieceColor.WHITE) whiteMs += tc.incrementSeconds * 1000L
                        else blackMs += tc.incrementSeconds * 1000L
                    }
                    fen = game.toFen()
                    lastFrom = applied.move.fromSq
                    lastTo = applied.move.toSq
                    sanHistory = game.getSanHistory()
                    ChessSoundPlayer.playMove(
                        context = context,
                        isCapture = applied.move.captured != null,
                        isCheck = game.inCheck(),
                        isCastle = applied.move.isCastleKingSide || applied.move.isCastleQueenSide,
                        isPromotion = applied.move.promotion != null
                    )
                    if (game.isCheckmate()) {
                        val r = if (game.turn == PieceColor.WHITE) "0-1" else "1-0"
                        finishGame(r, tr(language, "کیش و مات", "Checkmate"))
                    } else if (game.isDraw()) {
                        finishGame("1/2-1/2", tr(language, "مساوی", "Draw"))
                    }
                }
            }
            botThinking = false
        }
    }

    fun startNewGame() {
        botJob?.cancel()
        botJob = null
        val resolved = when (colorChoice) {
            "b" -> PieceColor.BLACK
            "random" -> if (Random.nextBoolean()) PieceColor.WHITE else PieceColor.BLACK
            else -> PieceColor.WHITE
        }
        game = ChessGame(START_FEN)
        fen = START_FEN
        playerColor = resolved
        flipped = resolved == PieceColor.BLACK
        lastFrom = null
        lastTo = null
        sanHistory = emptyList()
        gameResult = null
        resultReason = ""
        savedGame = null
        botThinking = false
        whiteMs = tc.baseSeconds * 1000L
        blackMs = tc.baseSeconds * 1000L
        playing = true
        if (resolved == PieceColor.BLACK) triggerBotTurn()
    }

    // Drift-free chess clock ticker
    LaunchedEffect(playing, gameResult, tc.id) {
        if (!playing || gameResult != null || tc.baseSeconds <= 0) return@LaunchedEffect
        var lastTick = System.currentTimeMillis()
        while (playing && gameResult == null) {
            delay(100)
            val now = System.currentTimeMillis()
            val dt = now - lastTick
            lastTick = now
            if (game.turn == PieceColor.WHITE) {
                whiteMs = (whiteMs - dt).coerceAtLeast(0L)
                if (whiteMs == 0L) finishGame("0-1", tr(language, "اتمام زمان سفید", "White flagged"))
            } else {
                blackMs = (blackMs - dt).coerceAtLeast(0L)
                if (blackMs == 0L) finishGame("1-0", tr(language, "اتمام زمان سیاه", "Black flagged"))
            }
        }
    }

    if (!playing) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().background(ChessColors.Canvas),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(tr(language, "بازی تمرینی با موتور محلی", "Play vs Local Engine"), style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    tr(language, "کاملاً آفلاین روی دستگاه شما. پس از پایان، بازی ذخیره و آماده تحلیل می‌شود.", "100% offline on-device sparring. Games auto-save for instant review."),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            item {
                Surface(
                    color = ChessColors.Surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr(language, "سطح حریف", "Opponent Strength"), style = MaterialTheme.typography.titleMedium)
                        SparringAndClock.SPARRING_TIERS.forEach { t ->
                            val selected = t.id == selectedTierId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) ChessColors.ChessGreen.copy(alpha = 0.16f) else ChessColors.SurfaceElevated)
                                    .border(1.dp, if (selected) ChessColors.ChessGreen else ChessColors.Hairline, RoundedCornerShape(10.dp))
                                    .clickable { selectedTierId = t.id }
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tr(language, t.nameFa, t.nameEn), color = ChessColors.Ivory, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text(tr(language, t.labelFa, t.labelEn), color = ChessColors.IvoryDim, fontSize = 11.5.sp)
                                }
                                Text("~${t.approxElo}", fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = if (selected) ChessColors.ChessGreen else ChessColors.Gold)
                            }
                        }
                    }
                }
            }
            item {
                Surface(
                    color = ChessColors.Surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(tr(language, "رنگ مهره‌ها", "Play As"), style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("w" to tr(language, "سفید", "White"), "random" to tr(language, "تصادفی", "Random"), "b" to tr(language, "سیاه", "Black")).forEach { (id, lbl) ->
                                FilterChip(
                                    selected = colorChoice == id,
                                    onClick = { colorChoice = id },
                                    label = { Text(lbl) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ChessColors.ChessGreen,
                                        selectedLabelColor = ChessColors.ChessGreenInk
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        Text(tr(language, "کنترل زمان", "Time Control"), style = MaterialTheme.typography.titleMedium)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SparringAndClock.TIME_CONTROLS.forEach { preset ->
                                FilterChip(
                                    selected = timeControlId == preset.id,
                                    onClick = { timeControlId = preset.id },
                                    label = { Text(tr(language, preset.labelFa, preset.labelEn)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ChessColors.ChessGreen,
                                        selectedLabelColor = ChessColors.ChessGreenInk
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }
            }
            item {
                ChessPrimaryButton(
                    text = tr(language, "شروع بازی", "Start Game"),
                    testTag = "start_bot_game_btn",
                    onClick = { startNewGame() }
                )
            }
        }
        return
    }

    val topColor = if (flipped) PieceColor.WHITE else PieceColor.BLACK
    val bottomColor = topColor.opposite()

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(ChessColors.Canvas),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            PlayerBar(
                name = if (topColor == playerColor) prefs.playerName else "${tr(language, tier.nameFa, tier.nameEn)} (~${tier.approxElo})",
                fen = fen,
                color = topColor,
                pieceSetId = prefs.pieceSet,
                clockMs = if (tc.baseSeconds > 0) (if (topColor == PieceColor.WHITE) whiteMs else blackMs) else null,
                isActive = game.turn == topColor && gameResult == null,
                thinking = botThinking && topColor != playerColor
            )
        }
        item {
            ChessBoardView(
                fen = fen,
                flipped = flipped,
                interactive = gameResult == null && !botThinking && game.turn == playerColor,
                allowedColor = playerColor,
                boardThemeId = prefs.boardTheme,
                pieceSetId = prefs.pieceSet,
                showCoordinates = prefs.boardCoordinates,
                lastMoveFrom = lastFrom,
                lastMoveTo = lastTo,
                onMove = { from, to, promo ->
                    val applied = game.move(from, to, promo) ?: return@ChessBoardView
                    if (tc.incrementSeconds > 0) {
                        if (applied.move.color == PieceColor.WHITE) whiteMs += tc.incrementSeconds * 1000L
                        else blackMs += tc.incrementSeconds * 1000L
                    }
                    fen = game.toFen()
                    lastFrom = applied.move.fromSq
                    lastTo = applied.move.toSq
                    sanHistory = game.getSanHistory()
                    ChessSoundPlayer.playMove(
                        context = context,
                        isCapture = applied.move.captured != null,
                        isCheck = game.inCheck(),
                        isCastle = applied.move.isCastleKingSide || applied.move.isCastleQueenSide,
                        isPromotion = applied.move.promotion != null
                    )
                    when {
                        game.isCheckmate() -> finishGame(if (game.turn == PieceColor.WHITE) "0-1" else "1-0", tr(language, "کیش و مات", "Checkmate"))
                        game.isDraw() -> finishGame("1/2-1/2", tr(language, "مساوی", "Draw"))
                        else -> triggerBotTurn()
                    }
                }
            )
        }
        item {
            PlayerBar(
                name = if (bottomColor == playerColor) prefs.playerName else "${tr(language, tier.nameFa, tier.nameEn)} (~${tier.approxElo})",
                fen = fen,
                color = bottomColor,
                pieceSetId = prefs.pieceSet,
                clockMs = if (tc.baseSeconds > 0) (if (bottomColor == PieceColor.WHITE) whiteMs else blackMs) else null,
                isActive = game.turn == bottomColor && gameResult == null,
                thinking = botThinking && bottomColor != playerColor
            )
        }

        // Game Controls Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconButton(onClick = { flipped = !flipped }) {
                    Icon(Icons.Filled.SwapVert, tr(language, "چرخاندن صفحه", "Flip board"), tint = ChessColors.IvoryMuted)
                }
                IconButton(
                    enabled = gameResult == null && !botThinking && sanHistory.size >= 2,
                    onClick = {
                        game.undo()
                        game.undo()
                        fen = game.toFen()
                        sanHistory = game.getSanHistory()
                        val last = game.getMoveHistory().lastOrNull()
                        lastFrom = last?.fromSq
                        lastTo = last?.toSq
                    }
                ) {
                    Icon(Icons.AutoMirrored.Filled.Undo, tr(language, "برگشت", "Undo"), tint = ChessColors.IvoryMuted)
                }
                IconButton(
                    enabled = gameResult == null,
                    onClick = {
                        val r = if (playerColor == PieceColor.WHITE) "0-1" else "1-0"
                        finishGame(r, tr(language, "تسلیم", "Resignation"))
                    }
                ) {
                    Icon(Icons.Filled.Flag, tr(language, "تسلیم", "Resign"), tint = ChessColors.Danger)
                }
                IconButton(onClick = {
                    botJob?.cancel()
                    botJob = null
                    botThinking = false
                    playing = false
                }) {
                    Icon(Icons.Filled.Refresh, tr(language, "بازی جدید", "New Game"), tint = ChessColors.ChessGreen)
                }
            }
        }

        gameResult?.let { res ->
            item {
                Surface(
                    color = ChessColors.Surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, ChessColors.ChessGreen, RoundedCornerShape(12.dp))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$res · $resultReason", style = MaterialTheme.typography.titleLarge, color = ChessColors.Gold)
                        savedGame?.let { sg ->
                            ChessPrimaryButton(
                                text = tr(language, "تحلیل این بازی", "Analyze This Game"),
                                onClick = { onSaveAndAnalyze(sg) },
                                leading = { Icon(Icons.Filled.Science, null, tint = ChessColors.ChessGreenInk, modifier = Modifier.size(18.dp)) }
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    botJob?.cancel()
                                    botJob = null
                                    botThinking = false
                                    playing = false
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Text(
                                tr(language, "تنظیم بازی جدید", "Play Again"),
                                color = ChessColors.ChessGreen,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Move List (LTR)
        item {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Surface(
                    color = ChessColors.Surface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, ChessColors.Hairline, RoundedCornerShape(10.dp))
                ) {
                    Box(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        if (sanHistory.isEmpty()) {
                            Text(tr(language, "نوبت حرکت اول...", "Waiting for first move..."), color = ChessColors.IvoryDim, fontSize = 12.sp)
                        } else {
                            Text(
                                text = sanHistory.chunked(2).mapIndexed { idx, pair ->
                                    "${idx + 1}. ${pair.joinToString(" ")}"
                                }.joinToString("   "),
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                color = ChessColors.IvoryMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerBar(
    name: String,
    fen: String,
    color: PieceColor,
    pieceSetId: String,
    clockMs: Long?,
    isActive: Boolean,
    thinking: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ChessColors.Surface)
            .border(1.dp, if (isActive) ChessColors.ChessGreen else ChessColors.Hairline, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (color == PieceColor.WHITE) Color(0xFFF2F0EC) else Color(0xFF1A1917))
                        .border(1.dp, ChessColors.LineStrong, RoundedCornerShape(3.dp))
                )
                Spacer(Modifier.width(8.dp))
                Text(name, color = ChessColors.Ivory, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                if (thinking) {
                    Spacer(Modifier.width(8.dp))
                    CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp, color = ChessColors.ChessGreen)
                }
            }
            MaterialBar(fen = fen, side = color, pieceSetId = pieceSetId)
        }
        if (clockMs != null) {
            val critical = clockMs <= 10_000L && isActive
            Surface(
                color = if (critical) ChessColors.Danger.copy(alpha = 0.25f) else if (isActive) ChessColors.Ivory else ChessColors.SurfaceInset,
                shape = RoundedCornerShape(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Icon(
                        Icons.Filled.Timer, null,
                        tint = if (critical) ChessColors.Danger else if (isActive) ChessColors.SurfaceInset else ChessColors.IvoryDim,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = SparringAndClock.formatClockMs(clockMs),
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = if (critical) ChessColors.Danger else if (isActive) ChessColors.SurfaceInset else ChessColors.IvoryMuted
                    )
                }
            }
        }
    }
}
