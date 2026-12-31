package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.LastPage
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.ChessSoundPlayer
import com.example.chess.ChessGame
import com.example.chess.START_FEN
import com.example.engine.StockfishManager
import com.example.engine.formatEvalLabel
import com.example.model.EngineScore
import com.example.model.Language
import com.example.model.MoveClassification
import com.example.model.PieceColor
import com.example.model.StoredGame
import com.example.model.UserPreferences
import com.example.ui.components.BoardArrow
import com.example.ui.components.ChessBoardView
import com.example.ui.components.ChessPrimaryButton
import com.example.ui.components.EvalBar
import com.example.ui.components.EvaluationGraph
import com.example.ui.i18n.CLASSIFICATION_META
import com.example.ui.i18n.tr
import com.example.ui.theme.ChessColors
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.viewmodel.AnalysisProgressState
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GameAnalysisScreen(
    language: Language,
    prefs: UserPreferences,
    game: StoredGame?,
    progress: AnalysisProgressState,
    onRunAnalysis: (StoredGame) -> Unit,
    onCancelAnalysis: () -> Unit,
    onExtractPuzzles: (StoredGame) -> Unit,
    onOpenEngineSettings: () -> Unit
) {
    val context = LocalContext.current

    if (game == null) {
        Box(
            modifier = Modifier.fillMaxSize().background(ChessColors.Canvas).padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                tr(language, "یک بازی از کتابخانه انتخاب کنید یا با موتور بازی کنید.", "Select a game from Library or play a sparring match to analyze."),
                color = ChessColors.IvoryMuted
            )
        }
        return
    }

    val parsed = remember(game.id, game.pgn) { ChessGame.parsePgn(game.pgn) }
    val positions = remember(game.id, game.pgn) {
        if (parsed == null) listOf(START_FEN)
        else {
            val g = runCatching { ChessGame(parsed.startFen) }.getOrElse { ChessGame(START_FEN) }
            val list = mutableListOf(g.toFen())
            parsed.moves.forEach { m ->
                g.applyLegalMove(m)
                list.add(g.toFen())
            }
            list
        }
    }
    val sanMoves = parsed?.sanMoves ?: emptyList()
    var plyIndex by remember(game.id) { mutableIntStateOf(0) }
    var flipped by remember { mutableStateOf(false) }
    var showArrows by remember(prefs.showArrows) { mutableStateOf(prefs.showArrows) }
    var autoPlaying by remember(game.id) { mutableStateOf(false) }

    // Interactive "Retry Mistake" state
    var retryMode by remember(game.id, plyIndex) { mutableStateOf(false) }
    var retryResult by remember(game.id, plyIndex) { mutableStateOf<String?>(null) } // null | correct | wrong

    val safePly = plyIndex.coerceIn(0, positions.lastIndex)
    val currentFen = positions[safePly]
    val lastMove = if (safePly > 0) parsed?.moves?.getOrNull(safePly - 1) else null
    val analyzedMove = if (safePly > 0) game.analyzedMoves.getOrNull(safePly - 1) else null

    val activeEngineLabel = remember(prefs.engineMode, language) {
        StockfishManager.activeEngineLabel(context, prefs.engineMode, language == Language.FA)
    }

    val criticalMoves = remember(game.analyzedMoves) {
        game.analyzedMoves.filter {
            it.classification in setOf(
                MoveClassification.BRILLIANT,
                MoveClassification.GREAT,
                MoveClassification.MISSED_WIN,
                MoveClassification.MISTAKE,
                MoveClassification.BLUNDER
            )
        }
    }

    fun jumpToPly(target: Int, withSound: Boolean = true) {
        val clamped = target.coerceIn(0, positions.lastIndex)
        val changed = clamped != plyIndex
        plyIndex = clamped
        if (withSound && changed && clamped > 0) {
            val mv = parsed?.moves?.getOrNull(clamped - 1)
            val san = sanMoves.getOrNull(clamped - 1) ?: ""
            if (mv != null) {
                ChessSoundPlayer.playMove(
                    context = context,
                    isCapture = mv.captured != null,
                    isCheck = san.contains("+") || san.contains("#"),
                    isCastle = mv.isCastleKingSide || mv.isCastleQueenSide,
                    isPromotion = mv.promotion != null
                )
            }
        }
    }

    // Auto-play Coach Review loop
    LaunchedEffect(autoPlaying, safePly, positions.lastIndex) {
        if (!autoPlaying) return@LaunchedEffect
        if (safePly >= positions.lastIndex) {
            autoPlaying = false
            return@LaunchedEffect
        }
        delay(900L)
        jumpToPly(safePly + 1, withSound = true)
    }

    val evalScore: EngineScore = remember(safePly, game.analyzedMoves) {
        when {
            safePly == 0 -> game.analyzedMoves.firstOrNull()?.evalBefore ?: EngineScore(0, null)
            analyzedMove != null -> analyzedMove.evalAfter
            else -> EngineScore(0, null)
        }
    }

    val evalSeries = remember(game.analyzedMoves) {
        if (game.analyzedMoves.isEmpty()) emptyList()
        else listOf(game.analyzedMoves.first().evalBefore) + game.analyzedMoves.map { it.evalAfter }
    }

    val arrows = remember(showArrows, analyzedMove, retryMode) {
        if (!showArrows || retryMode || analyzedMove == null) emptyList()
        else buildList {
            val best = analyzedMove.bestMoveUci
            val isBad = analyzedMove.classification in setOf(
                MoveClassification.BLUNDER,
                MoveClassification.MISTAKE,
                MoveClassification.MISSED_WIN,
                MoveClassification.INACCURACY
            )
            if (isBad && analyzedMove.from.length == 2 && analyzedMove.to.length == 2) {
                add(BoardArrow(analyzedMove.from, analyzedMove.to, ChessColors.Danger.copy(alpha = 0.72f)))
            }
            if (best != null && best.length >= 4 && best != analyzedMove.uci) {
                add(BoardArrow(best.substring(0, 2), best.substring(2, 4), ChessColors.ChessGreen.copy(alpha = 0.88f)))
            }
        }
    }

    val displayFen = if (retryMode && analyzedMove != null) analyzedMove.fenBefore else currentFen

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(ChessColors.Canvas),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text("${game.white} vs ${game.black}", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(
                        "${game.date} · ${game.openingName ?: game.openingEco ?: ""} · ${game.result}",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { flipped = !flipped }) {
                    Icon(Icons.Filled.SwapVert, tr(language, "چرخاندن صفحه", "Flip board"), tint = ChessColors.IvoryMuted)
                }
            }
        }

        // Engine Status Chip
        item {
            Surface(
                color = ChessColors.Surface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ChessColors.Hairline, RoundedCornerShape(10.dp))
                    .clickable { onOpenEngineSettings() }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Memory, null, tint = ChessColors.ChessGreen, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            activeEngineLabel,
                            color = ChessColors.Ivory,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        tr(language, "مدیریت موتور", "Change"),
                        color = ChessColors.ChessGreen,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Eval bar
        item { EvalBar(score = evalScore) }

        // Interactive Board (supports Retry Mistake mode!)
        item {
            ChessBoardView(
                fen = displayFen,
                flipped = flipped,
                interactive = retryMode && retryResult != "correct",
                allowedColor = if (retryMode) analyzedMove?.color else null,
                boardThemeId = prefs.boardTheme,
                pieceSetId = prefs.pieceSet,
                showCoordinates = prefs.boardCoordinates,
                lastMoveFrom = if (retryMode) null else lastMove?.fromSq,
                lastMoveTo = if (retryMode) null else lastMove?.toSq,
                moveBadge = if (retryMode) null else analyzedMove?.classification,
                arrows = arrows,
                onMove = { from, to, promo ->
                    if (!retryMode || analyzedMove == null) return@ChessBoardView
                    val g = runCatching { ChessGame(analyzedMove.fenBefore) }.getOrNull() ?: return@ChessBoardView
                    val applied = g.move(from, to, promo) ?: return@ChessBoardView
                    val best = analyzedMove.bestMoveUci ?: ""
                    if (applied.move.uci.equals(best, ignoreCase = true) ||
                        (promo == null && best.startsWith(applied.move.uci, ignoreCase = true))
                    ) {
                        retryResult = "correct"
                        ChessSoundPlayer.playSuccess(context)
                    } else {
                        retryResult = "wrong"
                        ChessSoundPlayer.playWrong(context)
                    }
                }
            )
        }

        // Playback Controls + Prev/Next Critical + Auto-Play
        item {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ChessColors.Surface)
                        .border(1.dp, ChessColors.Hairline, RoundedCornerShape(10.dp))
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { autoPlaying = false; jumpToPly(0, false) }) {
                        Icon(Icons.Filled.FirstPage, "Start", tint = ChessColors.Ivory)
                    }
                    IconButton(
                        enabled = criticalMoves.isNotEmpty(),
                        onClick = {
                            autoPlaying = false
                            val prev = criticalMoves.lastOrNull { it.ply < safePly }?.ply ?: criticalMoves.lastOrNull()?.ply
                            if (prev != null) jumpToPly(prev)
                        }
                    ) {
                        Icon(Icons.Filled.SkipPrevious, "Previous key moment", tint = if (criticalMoves.isNotEmpty()) ChessColors.Gold else ChessColors.IvoryDim)
                    }
                    IconButton(onClick = { autoPlaying = false; jumpToPly(safePly - 1) }) {
                        Icon(Icons.Filled.ChevronLeft, "Previous", tint = ChessColors.Ivory)
                    }
                    IconButton(onClick = {
                        if (safePly >= positions.lastIndex) jumpToPly(0, false)
                        autoPlaying = !autoPlaying
                    }) {
                        Icon(
                            if (autoPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            if (autoPlaying) "Pause" else "Auto play",
                            tint = ChessColors.ChessGreen
                        )
                    }
                    IconButton(onClick = { autoPlaying = false; jumpToPly(safePly + 1) }) {
                        Icon(Icons.Filled.ChevronRight, "Next", tint = ChessColors.Ivory)
                    }
                    IconButton(
                        enabled = criticalMoves.isNotEmpty(),
                        onClick = {
                            autoPlaying = false
                            val next = criticalMoves.firstOrNull { it.ply > safePly }?.ply ?: criticalMoves.firstOrNull()?.ply
                            if (next != null) jumpToPly(next)
                        }
                    ) {
                        Icon(Icons.Filled.SkipNext, "Next key moment", tint = if (criticalMoves.isNotEmpty()) ChessColors.Gold else ChessColors.IvoryDim)
                    }
                    IconButton(onClick = { autoPlaying = false; jumpToPly(positions.lastIndex) }) {
                        Icon(Icons.AutoMirrored.Filled.LastPage, "End", tint = ChessColors.Ivory)
                    }
                }
            }
        }

        // Analysis Action Bar
        item {
            if (progress.running && progress.gameId == game.id) {
                Surface(
                    color = ChessColors.Surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, ChessColors.ChessGreen, RoundedCornerShape(12.dp))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    tr(language, "در حال تحلیل: ${progress.done} / ${progress.total}", "Analyzing: ${progress.done} / ${progress.total}"),
                                    color = ChessColors.Ivory, fontWeight = FontWeight.SemiBold, fontSize = 13.sp
                                )
                                if (progress.engineName.isNotBlank()) {
                                    Text(progress.engineName, color = ChessColors.ChessGreen, fontSize = 11.sp)
                                }
                            }
                            IconButton(onClick = onCancelAnalysis) {
                                Icon(Icons.Filled.Close, "Cancel", tint = ChessColors.Danger)
                            }
                        }
                        LinearProgressIndicator(
                            progress = { if (progress.total > 0) progress.done.toFloat() / progress.total else 0f },
                            modifier = Modifier.fillMaxWidth(),
                            color = ChessColors.ChessGreen,
                            trackColor = ChessColors.SurfaceInset
                        )
                    }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ChessPrimaryButton(
                        text = if (game.summary != null) tr(language, "تحلیل مجدد", "Re-Analyze") else tr(language, "تحلیل کامل بازی", "Run Full Analysis"),
                        testTag = "run_analysis_btn",
                        onClick = { onRunAnalysis(game) },
                        modifier = Modifier.weight(1.3f),
                        leading = { Icon(Icons.Filled.Science, null, tint = ChessColors.ChessGreenInk, modifier = Modifier.size(18.dp)) }
                    )
                    if (game.analyzedMoves.isNotEmpty()) {
                        Surface(
                            color = ChessColors.SurfaceElevated,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .border(1.dp, ChessColors.Gold.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .clickable { onExtractPuzzles(game) }
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Lightbulb, null, tint = ChessColors.Gold, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(tr(language, "ساخت معما", "Puzzles"), color = ChessColors.Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Coach Card for Selected Move (or Coach Overview Prompt at ply 0)
        if (analyzedMove != null) {
            item {
                val meta = CLASSIFICATION_META[analyzedMove.classification]
                val isError = analyzedMove.classification in setOf(
                    MoveClassification.BLUNDER,
                    MoveClassification.MISTAKE,
                    MoveClassification.MISSED_WIN
                )
                Surface(
                    color = ChessColors.Surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, (meta?.color ?: ChessColors.Hairline).copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(meta?.color ?: ChessColors.IvoryDim)
                                ) {
                                    Text(meta?.symbol ?: "?", color = Color.White, fontWeight = FontWeight.ExtraBold, fontFamily = JetBrainsMonoFamily, fontSize = 12.sp)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        "${analyzedMove.moveNumber}. ${analyzedMove.san} — ${tr(language, meta?.fa ?: "", meta?.en ?: "")}",
                                        color = ChessColors.Ivory, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "Eval ${formatEvalLabel(analyzedMove.evalAfter)} · CPL ${analyzedMove.centipawnLoss} · Depth ${analyzedMove.achievedDepth}",
                                        fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = ChessColors.IvoryDim
                                    )
                                }
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showArrows = !showArrows }
                                    .padding(horizontal = 8.dp)
                            ) {
                                Text(
                                    tr(language, if (showArrows) "فلش روشن" else "فلش خاموش", if (showArrows) "Arrows On" else "Arrows Off"),
                                    color = ChessColors.ChessGreen, fontSize = 11.sp, fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Text(
                            tr(language, analyzedMove.explanationFa, analyzedMove.explanationEn),
                            color = ChessColors.IvoryMuted, fontSize = 13.sp, lineHeight = 19.sp
                        )

                        if (analyzedMove.bestMoveSan != null && analyzedMove.bestMoveSan != analyzedMove.san) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    "Best: ${analyzedMove.bestMoveSan}" + if (analyzedMove.pvSan.size > 1) "  (${analyzedMove.pvSan.take(5).joinToString(" ")})" else "",
                                    fontFamily = JetBrainsMonoFamily, fontSize = 11.5.sp, color = ChessColors.ChessGreen
                                )
                            }
                        }

                        if (isError && analyzedMove.bestMoveUci != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = if (retryMode) ChessColors.Gold.copy(alpha = 0.2f) else ChessColors.SurfaceElevated,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .border(1.dp, ChessColors.Gold.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                        .clickable {
                                            retryMode = !retryMode
                                            retryResult = null
                                        }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        Icon(Icons.Filled.Replay, null, tint = ChessColors.Gold, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            tr(language, if (retryMode) "بازگشت به بازی" else "تلاش دوباره", if (retryMode) "Exit Retry" else "Retry Move"),
                                            color = ChessColors.Gold,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                                if (retryMode) {
                                    Text(
                                        when (retryResult) {
                                            "correct" -> tr(language, "آفرین! بهترین حرکت را یافتید.", "Correct! Best move found.")
                                            "wrong" -> tr(language, "دقیق نبود، دوباره تلاش کنید.", "Not quite, try again.")
                                            else -> tr(language, "بهترین حرکت را روی صفحه بازی کنید.", "Play the best move on the board.")
                                        },
                                        color = when (retryResult) {
                                            "correct" -> ChessColors.ChessGreen
                                            "wrong" -> ChessColors.Danger
                                            else -> ChessColors.IvoryMuted
                                        },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else if (game.summary != null) {
            item {
                Surface(
                    color = ChessColors.Surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, ChessColors.ChessGreen.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(tr(language, "مربی آماده مرور است", "Coach Review Ready"), color = ChessColors.ChessGreen, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(
                            tr(
                                language,
                                "برای دیدن توضیح مربی روی حرکات درخشان (!!)، اشتباهات (?) و فاحش (??)، روی دکمه‌های پرش یا حرکات کلیدی زیر بزنید.",
                                "Step through moves or tap any key moment below to read coach feedback for brilliant moves (!!), mistakes (?), and blunders (??)."
                            ),
                            color = ChessColors.IvoryMuted,
                            fontSize = 12.5.sp
                        )
                    }
                }
            }
        }

        // Key Moments Strip (Brilliant, Great, Missed Win, Mistake, Blunder)
        if (criticalMoves.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        tr(language, "لحظات کلیدی مربی (${criticalMoves.size})", "Coach Key Moments (${criticalMoves.size})"),
                        style = MaterialTheme.typography.titleSmall,
                        color = ChessColors.Ivory
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        criticalMoves.forEach { mv ->
                            val meta = CLASSIFICATION_META[mv.classification] ?: return@forEach
                            val selected = mv.ply == safePly
                            Surface(
                                color = if (selected) meta.color.copy(alpha = 0.28f) else ChessColors.Surface,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .border(1.dp, meta.color.copy(alpha = if (selected) 1f else 0.5f), RoundedCornerShape(10.dp))
                                    .clickable {
                                        autoPlaying = false
                                        jumpToPly(mv.ply)
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(meta.color)
                                    ) {
                                        Text(meta.symbol, color = Color.White, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.ExtraBold, fontSize = 10.sp)
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text(
                                            "${mv.moveNumber}.${if (mv.color == PieceColor.BLACK) ".." else ""} ${mv.san}",
                                            color = ChessColors.Ivory,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Evaluation Graph
        item {
            EvaluationGraph(
                scores = evalSeries,
                currentPly = safePly,
                onSelectPly = {
                    autoPlaying = false
                    jumpToPly(it)
                }
            )
        }

        // Summary Stats (Full Coach Breakdown)
        game.summary?.let { s ->
            item {
                Surface(
                    color = ChessColors.Surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(tr(language, "گزارش مربی", "Coach Report"), style = MaterialTheme.typography.titleMedium, color = ChessColors.Ivory)
                            Text(
                                "${s.engineName} · D%.1f/%d".format(s.avgAchievedDepth, s.requestedDepth),
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.5.sp,
                                color = ChessColors.IvoryDim
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(tr(language, "دقت سفید", "White Accuracy"), color = ChessColors.IvoryDim, fontSize = 11.sp)
                                Text("%.1f%%".format(s.whiteAccuracy), fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = ChessColors.Ivory)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(tr(language, "دقت سیاه", "Black Accuracy"), color = ChessColors.IvoryDim, fontSize = 11.sp)
                                Text("%.1f%%".format(s.blackAccuracy), fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = ChessColors.Ivory)
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                MoveClassification.BRILLIANT,
                                MoveClassification.GREAT,
                                MoveClassification.BEST,
                                MoveClassification.EXCELLENT,
                                MoveClassification.BOOK,
                                MoveClassification.INACCURACY,
                                MoveClassification.MISTAKE,
                                MoveClassification.MISSED_WIN,
                                MoveClassification.BLUNDER
                            ).forEach { cls ->
                                val w = s.whiteCounts[cls] ?: 0
                                val b = s.blackCounts[cls] ?: 0
                                if (w + b > 0) {
                                    val meta = CLASSIFICATION_META[cls] ?: return@forEach
                                    Surface(color = meta.color.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            "${meta.symbol} ${tr(language, meta.fa, meta.en)}: $w / $b",
                                            color = meta.color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Interactive Move Chips
        item {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Surface(
                    color = ChessColors.Surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp))
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        sanMoves.forEachIndexed { idx, san ->
                            val ply = idx + 1
                            val isSelected = ply == safePly
                            val mvCls = game.analyzedMoves.getOrNull(idx)?.classification
                            val badgeColor = mvCls?.let { CLASSIFICATION_META[it]?.color }
                            Surface(
                                color = if (isSelected) ChessColors.ChessGreen else ChessColors.SurfaceElevated,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.clickable {
                                    autoPlaying = false
                                    jumpToPly(ply)
                                }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)) {
                                    if (idx % 2 == 0) {
                                        Text("${idx / 2 + 1}. ", color = if (isSelected) ChessColors.ChessGreenInk else ChessColors.IvoryDim, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp)
                                    }
                                    Text(san, color = if (isSelected) ChessColors.ChessGreenInk else ChessColors.Ivory, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp)
                                    if (badgeColor != null && mvCls in setOf(
                                            MoveClassification.BLUNDER,
                                            MoveClassification.MISTAKE,
                                            MoveClassification.BRILLIANT,
                                            MoveClassification.GREAT,
                                            MoveClassification.MISSED_WIN,
                                            MoveClassification.INACCURACY
                                        )
                                    ) {
                                        Spacer(Modifier.width(3.dp))
                                        Box(modifier = Modifier.size(6.dp).clip(RoundedCornerShape(3.dp)).background(badgeColor))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}
