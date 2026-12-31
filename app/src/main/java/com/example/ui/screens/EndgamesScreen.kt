package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.ChessSoundPlayer
import com.example.chess.ChessGame
import com.example.content.CurriculumData
import com.example.learning.CheckmateHint
import com.example.learning.CheckmateStage
import com.example.learning.CheckmateTrainerLogic
import com.example.model.Language
import com.example.model.PieceColor
import com.example.model.UserPreferences
import com.example.ui.components.BoardArrow
import com.example.ui.components.ChessBoardView
import com.example.ui.components.ChessPrimaryButton
import com.example.ui.i18n.tr
import com.example.ui.theme.ChessColors
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun EndgamesScreen(
    language: Language,
    prefs: UserPreferences,
    masteredCheckmates: Set<String>,
    onMarkMastered: (String) -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChessColors.Canvas)
    ) {
        TabRow(
            selectedTabIndex = tabIndex,
            containerColor = ChessColors.Surface,
            contentColor = ChessColors.ChessGreen,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[tabIndex]),
                    color = ChessColors.ChessGreen
                )
            }
        ) {
            Tab(
                selected = tabIndex == 0,
                onClick = { tabIndex = 0 },
                text = { Text(tr(language, "درس‌های آخربازی", "Endgame Lessons"), fontWeight = FontWeight.SemiBold) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("endgames_tab_lessons")
            )
            Tab(
                selected = tabIndex == 1,
                onClick = { tabIndex = 1 },
                text = {
                    Text(
                        tr(language, "تمرین کیش و مات", "Checkmate Trainer"),
                        fontWeight = FontWeight.SemiBold
                    )
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("endgames_tab_checkmates")
            )
        }

        if (tabIndex == 0) {
            EndgameLessonsTab(language, prefs)
        } else {
            CheckmateTrainerTab(language, prefs, masteredCheckmates, onMarkMastered)
        }
    }
}

@Composable
private fun EndgameLessonsTab(language: Language, prefs: UserPreferences) {
    val context = LocalContext.current
    val lessons = CurriculumData.ENDGAME_LESSONS
    var selectedId by remember { mutableStateOf(lessons.first().id) }
    val lesson = remember(selectedId) { lessons.find { it.id == selectedId } ?: lessons.first() }
    var boardFen by remember(lesson.id) { mutableStateOf(lesson.fen) }
    var lastFrom by remember(lesson.id) { mutableStateOf<String?>(null) }
    var lastTo by remember(lesson.id) { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                lessons.forEach { item ->
                    FilterChip(
                        selected = item.id == lesson.id,
                        onClick = { selectedId = item.id },
                        label = { Text(tr(language, item.titleFa, item.titleEn), maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChessColors.ChessGreen.copy(alpha = 0.22f),
                            selectedLabelColor = ChessColors.ChessGreen
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }
        item {
            Surface(
                color = ChessColors.Surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.School, null, tint = ChessColors.Gold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${lesson.topic} · ${lesson.targetResult.uppercase()}",
                            color = ChessColors.Gold,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(tr(language, lesson.titleFa, lesson.titleEn), style = MaterialTheme.typography.titleMedium)
                    Text(tr(language, lesson.goalFa, lesson.goalEn), style = MaterialTheme.typography.bodyMedium, color = ChessColors.Ivory)
                    Text(tr(language, lesson.ideaFa, lesson.ideaEn), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            ChessBoardView(
                fen = boardFen,
                flipped = lesson.sideToMove == PieceColor.BLACK,
                interactive = true,
                boardThemeId = prefs.boardTheme,
                pieceSetId = prefs.pieceSet,
                showCoordinates = prefs.boardCoordinates,
                lastMoveFrom = lastFrom,
                lastMoveTo = lastTo,
                onMove = { from, to, promo ->
                    val g = ChessGame(boardFen)
                    val applied = g.move(from, to, promo) ?: return@ChessBoardView
                    boardFen = applied.fenAfter
                    lastFrom = from
                    lastTo = to
                    ChessSoundPlayer.playMove(
                        context,
                        isCapture = applied.move.captured != null,
                        isCheck = g.inCheck(g.turn),
                        isCastle = applied.move.isCastleKingSide || applied.move.isCastleQueenSide,
                        isPromotion = applied.move.promotion != null
                    )
                }
            )
        }
        item {
            Surface(
                color = ChessColors.Surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tr(language, "خط کلیدی", "Key Line"), style = MaterialTheme.typography.bodySmall)
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                lesson.keyLineSan.joinToString(" "),
                                fontFamily = JetBrainsMonoFamily,
                                color = ChessColors.ChessGreen,
                                fontSize = 13.sp
                            )
                        }
                    }
                    Surface(
                        color = ChessColors.SurfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .border(1.dp, ChessColors.LineStrong, RoundedCornerShape(8.dp))
                            .clickable {
                                boardFen = lesson.fen
                                lastFrom = null
                                lastTo = null
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Filled.Refresh, null, tint = ChessColors.IvoryMuted, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr(language, "بازنشانی", "Reset"), color = ChessColors.Ivory, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun CheckmateTrainerTab(
    language: Language,
    prefs: UserPreferences,
    masteredCheckmates: Set<String>,
    onMarkMastered: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val patterns = CheckmateTrainerLogic.PATTERNS
    var patternId by remember { mutableStateOf(patterns.first().id) }
    val pattern = remember(patternId) { patterns.find { it.id == patternId } ?: patterns.first() }
    var stage by remember(pattern.id) { mutableStateOf(pattern.stages.first()) }
    var boardFen by remember(stage.id) { mutableStateOf(stage.fen) }
    var lastFrom by remember(stage.id) { mutableStateOf<String?>(null) }
    var lastTo by remember(stage.id) { mutableStateOf<String?>(null) }
    var hint by remember(stage.id) { mutableStateOf<CheckmateHint?>(null) }
    var status by remember(stage.id) { mutableStateOf("playing") } // playing | mate | draw
    var defenderThinking by remember(stage.id) { mutableStateOf(false) }

    val box = remember(boardFen, stage.patternId) {
        if (stage.patternId in listOf("kr_vs_k", "kq_vs_k", "krr_vs_k")) {
            CheckmateTrainerLogic.computeConfinementBox(boardFen, stage.playerColor)?.squares ?: emptySet()
        } else emptySet()
    }
    val corners = remember(stage.patternId) {
        if (stage.patternId == "kbn_vs_k") setOf("a8", "h1") else emptySet()
    }
    val hintArrows = remember(hint, prefs.showArrows) {
        val h = hint ?: return@remember emptyList()
        if (!prefs.showArrows) emptyList()
        else listOf(BoardArrow(h.from, h.to, ChessColors.Gold.copy(alpha = 0.85f)))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                patterns.forEach { p ->
                    FilterChip(
                        selected = p.id == pattern.id,
                        onClick = { patternId = p.id },
                        label = { Text(tr(language, p.titleFa, p.badge)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChessColors.Gold.copy(alpha = 0.22f),
                            selectedLabelColor = ChessColors.Gold
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pattern.stages.forEach { st ->
                    val done = st.id in masteredCheckmates
                    FilterChip(
                        selected = st.id == stage.id,
                        onClick = { stage = st },
                        leadingIcon = if (done) {
                            { Icon(Icons.Filled.CheckCircle, null, tint = ChessColors.ChessGreen, modifier = Modifier.size(16.dp)) }
                        } else null,
                        label = { Text(tr(language, st.titleFa, st.titleEn)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChessColors.ChessGreen.copy(alpha = 0.22f),
                            selectedLabelColor = ChessColors.ChessGreen
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        item {
            Surface(
                color = ChessColors.Surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(tr(language, stage.goalFa, stage.goalEn), color = ChessColors.Ivory, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text(tr(language, stage.tipFa, stage.tipEn), style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        item {
            ChessBoardView(
                fen = boardFen,
                flipped = stage.playerColor == PieceColor.BLACK,
                interactive = status == "playing" && !defenderThinking,
                allowedColor = stage.playerColor,
                boardThemeId = prefs.boardTheme,
                pieceSetId = prefs.pieceSet,
                showCoordinates = prefs.boardCoordinates,
                lastMoveFrom = lastFrom,
                lastMoveTo = lastTo,
                arrows = hintArrows,
                highlightSquares = box,
                targetCorners = corners,
                onMove = { from, to, promo ->
                    if (status != "playing" || defenderThinking) return@ChessBoardView
                    val g = ChessGame(boardFen)
                    val applied = g.move(from, to, promo) ?: return@ChessBoardView
                    boardFen = applied.fenAfter
                    lastFrom = from
                    lastTo = to
                    hint = null
                    ChessSoundPlayer.playMove(
                        context,
                        isCapture = applied.move.captured != null,
                        isCheck = g.inCheck(g.turn),
                        isCastle = applied.move.isCastleKingSide || applied.move.isCastleQueenSide,
                        isPromotion = applied.move.promotion != null
                    )
                    when {
                        g.isCheckmate() -> {
                            status = "mate"
                            ChessSoundPlayer.playSuccess(context)
                            onMarkMastered(stage.id)
                        }
                        g.isDraw() -> status = "draw"
                        else -> {
                            defenderThinking = true
                            val nextFen = applied.fenAfter
                            scope.launch {
                                delay(360L)
                                val reply = CheckmateTrainerLogic.pickDefenderMove(nextFen)
                                if (reply != null) {
                                    val dg = ChessGame(nextFen)
                                    val dApplied = dg.move(reply.fromSq, reply.toSq, reply.promotion)
                                    if (dApplied != null) {
                                        boardFen = dApplied.fenAfter
                                        lastFrom = dApplied.move.fromSq
                                        lastTo = dApplied.move.toSq
                                        ChessSoundPlayer.playMove(context, dApplied.move.captured != null, dg.inCheck(dg.turn))
                                        if (dg.isDraw()) status = "draw"
                                    }
                                }
                                defenderThinking = false
                            }
                        }
                    }
                }
            )
        }

        hint?.let { h ->
            item {
                Surface(
                    color = ChessColors.Gold.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ChessColors.Gold.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                ) {
                    Text(
                        "${h.san} — ${tr(language, h.reasonFa, h.reasonEn)}",
                        color = ChessColors.Gold,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        if (status == "mate" || status == "draw") {
            item {
                val isMate = status == "mate"
                val accent = if (isMate) ChessColors.ChessGreen else ChessColors.Orange
                Surface(
                    color = accent.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                ) {
                    Text(
                        if (isMate) tr(language, "کیش و مات! این مرحله با موفقیت تکمیل شد.", "Checkmate! Stage mastered.")
                        else tr(language, "بازی مساوی/پات شد. دوباره تلاش کنید.", "Draw / Stalemate. Try again."),
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Surface(
                    color = ChessColors.SurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .border(1.dp, ChessColors.LineStrong, RoundedCornerShape(10.dp))
                        .clickable {
                            hint = CheckmateTrainerLogic.computeHint(boardFen, stage.playerColor)
                        }
                        .testTag("checkmate_hint_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(Icons.Filled.Lightbulb, null, tint = ChessColors.Gold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr(language, "راهنمای مربی", "Coach Hint"), color = ChessColors.Ivory, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
                Surface(
                    color = ChessColors.SurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .border(1.dp, ChessColors.LineStrong, RoundedCornerShape(10.dp))
                        .clickable {
                            boardFen = stage.fen
                            lastFrom = null
                            lastTo = null
                            hint = null
                            status = "playing"
                            defenderThinking = false
                        }
                        .testTag("checkmate_reset_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(Icons.Filled.Refresh, null, tint = ChessColors.IvoryMuted, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr(language, "بازنشانی", "Reset"), color = ChessColors.IvoryMuted, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }
            val nextStageIdx = pattern.stages.indexOfFirst { it.id == stage.id } + 1
            if (status == "mate" && nextStageIdx < pattern.stages.size) {
                Spacer(Modifier.height(10.dp))
                ChessPrimaryButton(
                    text = tr(language, "مرحله بعدی", "Next Stage"),
                    onClick = { stage = pattern.stages[nextStageIdx] }
                )
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}
