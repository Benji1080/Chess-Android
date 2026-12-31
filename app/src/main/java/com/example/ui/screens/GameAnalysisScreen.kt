package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.LastPage
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.ChessGame
import com.example.chess.START_FEN
import com.example.engine.formatEvalLabel
import com.example.model.EngineScore
import com.example.model.Language
import com.example.model.MoveClassification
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GameAnalysisScreen(
    language: Language,
    prefs: UserPreferences,
    game: StoredGame?,
    progress: AnalysisProgressState,
    onRunAnalysis: (StoredGame) -> Unit,
    onCancelAnalysis: () -> Unit,
    onExtractPuzzles: (StoredGame) -> Unit
) {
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

    val safePly = plyIndex.coerceIn(0, positions.lastIndex)
    val currentFen = positions[safePly]
    val lastMove = if (safePly > 0) parsed?.moves?.getOrNull(safePly - 1) else null
    val analyzedMove = if (safePly > 0) game.analyzedMoves.getOrNull(safePly - 1) else null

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

    val arrows = remember(showArrows, analyzedMove) {
        if (!showArrows || analyzedMove?.bestMoveUci == null || analyzedMove.bestMoveUci.length < 4) emptyList()
        else listOf(
            BoardArrow(
                analyzedMove.bestMoveUci.substring(0, 2),
                analyzedMove.bestMoveUci.substring(2, 4),
                ChessColors.ChessGreen.copy(alpha = 0.85f)
            )
        )
    }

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
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                IconButton(onClick = { flipped = !flipped }) {
                    Icon(Icons.Filled.SwapVert, tr(language, "چرخاندن صفحه", "Flip board"), tint = ChessColors.IvoryMuted)
                }
            }
        }

        // Eval bar
        item { EvalBar(score = evalScore) }

        // Interactive Board
        item {
            ChessBoardView(
                fen = currentFen,
                flipped = flipped,
                interactive = false,
                boardThemeId = prefs.boardTheme,
                pieceSetId = prefs.pieceSet,
                showCoordinates = prefs.boardCoordinates,
                lastMoveFrom = lastMove?.fromSq,
                lastMoveTo = lastMove?.toSq,
                moveBadge = analyzedMove?.classification,
                arrows = arrows
            )
        }

        // Playback Controls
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
                    IconButton(onClick = { plyIndex = 0 }) {
                        Icon(Icons.Filled.FirstPage, "Start", tint = ChessColors.Ivory)
                    }
                    IconButton(onClick = { plyIndex = (safePly - 1).coerceAtLeast(0) }) {
                        Icon(Icons.Filled.ChevronLeft, "Previous", tint = ChessColors.Ivory)
                    }
                    Text(
                        text = "$safePly / ${sanMoves.size}",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.sp,
                        color = ChessColors.IvoryMuted
                    )
                    IconButton(onClick = { plyIndex = (safePly + 1).coerceAtMost(positions.lastIndex) }) {
                        Icon(Icons.Filled.ChevronRight, "Next", tint = ChessColors.Ivory)
                    }
                    IconButton(onClick = { plyIndex = positions.lastIndex }) {
                        Icon(Icons.Filled.LastPage, "End", tint = ChessColors.Ivory)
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
                    modifier = Modifier.fillMaxWidth().border(1.dp, ChessColors.ChessGreen, RoundedCornerShape(12.dp)).padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                tr(language, "در حال تحلیل محلی: ${progress.done} / ${progress.total}", "Analyzing locally: ${progress.done} / ${progress.total}"),
                                color = ChessColors.Ivory, fontWeight = FontWeight.SemiBold, fontSize = 13.sp
                            )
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
                                .padding(vertical = 12.dp, horizontal = 8.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Lightbulb, null, tint = ChessColors.Gold, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(tr(language, "ساخت معما", "Puzzles"), color = ChessColors.Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }

        // Coach Card for Selected Move
        if (analyzedMove != null) {
            item {
                val meta = CLASSIFICATION_META[analyzedMove.classification]
                Surface(
                    color = ChessColors.Surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, (meta?.color ?: ChessColors.Hairline).copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(meta?.color ?: ChessColors.IvoryDim)
                                ) {
                                    Text(meta?.symbol ?: "?", color = Color.White, fontWeight = FontWeight.ExtraBold, fontFamily = JetBrainsMonoFamily, fontSize = 12.sp)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        "${analyzedMove.moveNumber}. ${analyzedMove.san} — ${tr(language, meta?.fa ?: "", meta?.en ?: "")}",
                                        color = ChessColors.Ivory, fontWeight = FontWeight.Bold, fontSize = 14.sp
                                    )
                                    Text(
                                        "Eval ${formatEvalLabel(analyzedMove.evalAfter)} · CPL ${analyzedMove.centipawnLoss}",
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
                                    color = ChessColors.ChessGreen, fontSize = 11.sp
                                )
                            }
                        }
                        Text(
                            tr(language, analyzedMove.explanationFa, analyzedMove.explanationEn),
                            color = ChessColors.IvoryMuted, fontSize = 12.5.sp
                        )
                        if (analyzedMove.bestMoveSan != null && analyzedMove.bestMoveSan != analyzedMove.san) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    "Best: ${analyzedMove.bestMoveSan}" + if (analyzedMove.pvSan.size > 1) " (${analyzedMove.pvSan.take(4).joinToString(" ")})" else "",
                                    fontFamily = JetBrainsMonoFamily, fontSize = 11.5.sp, color = ChessColors.ChessGreen
                                )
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
                onSelectPly = { plyIndex = it }
            )
        }

        // Summary Stats
        game.summary?.let { s ->
            item {
                Surface(
                    color = ChessColors.Surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp)).padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(tr(language, "دقت سفید", "White Accuracy"), color = ChessColors.IvoryDim, fontSize = 11.sp)
                                Text("%.1f%%".format(s.whiteAccuracy), fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = ChessColors.Ivory)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(tr(language, "دقت سیاه", "Black Accuracy"), color = ChessColors.IvoryDim, fontSize = 11.sp)
                                Text("%.1f%%".format(s.blackAccuracy), fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = ChessColors.Ivory)
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                MoveClassification.BRILLIANT,
                                MoveClassification.GREAT,
                                MoveClassification.BEST,
                                MoveClassification.INACCURACY,
                                MoveClassification.MISTAKE,
                                MoveClassification.BLUNDER
                            ).forEach { cls ->
                                val w = s.whiteCounts[cls] ?: 0
                                val b = s.blackCounts[cls] ?: 0
                                if (w + b > 0) {
                                    val meta = CLASSIFICATION_META[cls] ?: return@forEach
                                    Surface(color = meta.color.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            "${meta.symbol} ${tr(language, meta.fa, meta.en)}: $w/$b",
                                            color = meta.color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
                    modifier = Modifier.fillMaxWidth().border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp)).padding(12.dp)
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        sanMoves.forEachIndexed { idx, san ->
                            val ply = idx + 1
                            val isSelected = ply == safePly
                            val mvCls = game.analyzedMoves.getOrNull(idx)?.classification
                            val badgeColor = mvCls?.let { CLASSIFICATION_META[it]?.color }
                            Surface(
                                color = if (isSelected) ChessColors.ChessGreen else ChessColors.SurfaceElevated,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.clickable { plyIndex = ply }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)) {
                                    if (idx % 2 == 0) {
                                        Text("${idx / 2 + 1}. ", color = if (isSelected) ChessColors.ChessGreenInk else ChessColors.IvoryDim, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp)
                                    }
                                    Text(san, color = if (isSelected) ChessColors.ChessGreenInk else ChessColors.Ivory, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp)
                                    if (badgeColor != null && mvCls in setOf(MoveClassification.BLUNDER, MoveClassification.MISTAKE, MoveClassification.BRILLIANT, MoveClassification.INACCURACY)) {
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
