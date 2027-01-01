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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.ChessSoundPlayer
import com.example.chess.ChessGame
import com.example.engine.ContinuationForecast
import com.example.learning.CompiledOpeningPuzzle
import com.example.learning.OpeningPuzzleProgress
import com.example.learning.OpeningPuzzlesData
import com.example.model.Language
import com.example.model.PieceColor
import com.example.model.UserPreferences
import com.example.ui.components.BoardArrow
import com.example.ui.components.ChessBoardView
import com.example.ui.components.ChessPrimaryButton
import com.example.ui.components.ContinuationForecastCard
import com.example.ui.i18n.tr
import com.example.ui.theme.ChessColors
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun OpeningPuzzlesScreen(
    language: Language,
    prefs: UserPreferences,
    progress: OpeningPuzzleProgress,
    onPredictContinuation: suspend (fen: String) -> ContinuationForecast,
    onUpdateProgress: (OpeningPuzzleProgress) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pool = remember { OpeningPuzzlesData.COMPILED }
    var currentPuzzle by remember {
        mutableStateOf(OpeningPuzzlesData.selectNext(pool, progress))
    }
    var stepIdx by remember { mutableIntStateOf(0) }
    var correctUserMoves by remember { mutableIntStateOf(0) }
    var boardFen by remember { mutableStateOf(currentPuzzle?.fen ?: "") }
    var lastFrom by remember { mutableStateOf<String?>(currentPuzzle?.lastSetupFrom) }
    var lastTo by remember { mutableStateOf<String?>(currentPuzzle?.lastSetupTo) }
    var usedHint by remember { mutableStateOf(false) }
    var madeMiss by remember { mutableStateOf(false) }
    var showHintArrow by remember { mutableStateOf(false) }
    var waitingOpponent by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("playing") } // playing | wrong | solved
    var lastDelta by remember { mutableStateOf<Int?>(null) }

    // 5-move continuation forecast (triggered automatically after user guesses Move 1 & Move 2!)
    var forecastLoading by remember { mutableStateOf(false) }
    var forecast by remember { mutableStateOf<ContinuationForecast?>(null) }
    var forecastPly by remember { mutableIntStateOf(0) }
    var forecastAutoPlay by remember { mutableStateOf(false) }
    var baseAfterForecastFrom by remember { mutableStateOf<String?>(null) }
    var baseAfterForecastTo by remember { mutableStateOf<String?>(null) }
    var forecastTriggeredForPuzzle by remember { mutableStateOf(false) }

    fun loadPuzzle(p: CompiledOpeningPuzzle?) {
        currentPuzzle = p
        stepIdx = 0
        correctUserMoves = 0
        boardFen = p?.fen ?: ""
        lastFrom = p?.lastSetupFrom
        lastTo = p?.lastSetupTo
        usedHint = false
        madeMiss = false
        showHintArrow = false
        waitingOpponent = false
        status = "playing"
        lastDelta = null
        forecastLoading = false
        forecast = null
        forecastPly = 0
        forecastAutoPlay = false
        baseAfterForecastFrom = null
        baseAfterForecastTo = null
        forecastTriggeredForPuzzle = false
    }

    fun triggerForecast(fen: String, fromSq: String?, toSq: String?) {
        if (forecastTriggeredForPuzzle) return
        forecastTriggeredForPuzzle = true
        baseAfterForecastFrom = fromSq
        baseAfterForecastTo = toSq
        forecastLoading = true
        forecast = null
        forecastPly = 0
        forecastAutoPlay = false
        scope.launch {
            val res = onPredictContinuation(fen)
            forecast = res
            forecastLoading = false
        }
    }

    fun jumpForecastPly(target: Int) {
        val fc = forecast ?: return
        val clamped = target.coerceIn(0, fc.steps.size)
        if (clamped == forecastPly) return
        forecastPly = clamped
        if (clamped == 0) {
            boardFen = fc.baseFen
            lastFrom = baseAfterForecastFrom
            lastTo = baseAfterForecastTo
            ChessSoundPlayer.playMove(context)
        } else {
            val st = fc.steps[clamped - 1]
            boardFen = st.fenAfter
            lastFrom = st.from
            lastTo = st.to
            ChessSoundPlayer.playMove(
                context,
                isCapture = st.isCapture,
                isCheck = st.isCheck,
                isCastle = st.isCastle,
                isPromotion = st.isPromotion
            )
        }
    }

    LaunchedEffect(forecastAutoPlay, forecastPly, forecast) {
        val fc = forecast ?: return@LaunchedEffect
        if (!forecastAutoPlay) return@LaunchedEffect
        if (forecastPly >= fc.steps.size) {
            forecastAutoPlay = false
            return@LaunchedEffect
        }
        delay(720L)
        jumpForecastPly(forecastPly + 1)
    }

    LaunchedEffect(currentPuzzle?.id) {
        if (currentPuzzle == null && pool.isNotEmpty()) {
            loadPuzzle(OpeningPuzzlesData.selectNext(pool, progress))
        }
    }

    val hintArrows = remember(currentPuzzle, stepIdx, showHintArrow, prefs.showArrows) {
        val p = currentPuzzle ?: return@remember emptyList()
        if (!prefs.showArrows || !showHintArrow) return@remember emptyList()
        val st = p.steps.getOrNull(stepIdx) ?: return@remember emptyList()
        listOf(BoardArrow(st.from, st.to, ChessColors.ChessGreen.copy(alpha = 0.85f)))
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ChessColors.Canvas),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Adaptive Rating Header
        item {
            Surface(
                color = ChessColors.Surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ChessColors.LineStrong, RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                tr(language, "پازل‌های تطبیقی گشایش", "Adaptive Opening Puzzles"),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                tr(
                                    language,
                                    "اوج: ${progress.peakRating} · حل بدون خطا: ${progress.cleanSolves}/${progress.attempts}",
                                    "Peak: ${progress.peakRating} · Clean: ${progress.cleanSolves}/${progress.attempts}"
                                ),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.LocalFireDepartment,
                                null,
                                tint = if (progress.currentStreak > 0) ChessColors.Orange else ChessColors.IvoryDim,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "${progress.currentStreak}",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = ChessColors.Ivory
                            )
                            Spacer(Modifier.width(10.dp))
                            Surface(
                                color = ChessColors.ChessGreen.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    "${progress.rating}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = ChessColors.ChessGreen,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            tr(language, "حالت چالش سخت‌تر (+95 Elo)", "Stretch mode (+95 Elo)"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChessColors.IvoryMuted
                        )
                        Switch(
                            checked = progress.stretchMode,
                            onCheckedChange = { checked ->
                                onUpdateProgress(progress.copy(stretchMode = checked))
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = ChessColors.ChessGreen),
                            modifier = Modifier.testTag("opening_stretch_toggle")
                        )
                    }
                }
            }
        }

        // Opening family filter chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = progress.selectedOpenings.isEmpty(),
                    onClick = {
                        val nextProg = progress.copy(selectedOpenings = emptySet())
                        onUpdateProgress(nextProg)
                        loadPuzzle(OpeningPuzzlesData.selectNext(pool, nextProg, currentPuzzle?.id))
                    },
                    label = { Text(tr(language, "همه گشایش‌ها", "All Openings")) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ChessColors.ChessGreen.copy(alpha = 0.22f),
                        selectedLabelColor = ChessColors.ChessGreen
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                OpeningPuzzlesData.FAMILIES.forEach { fam ->
                    val sel = fam.id in progress.selectedOpenings
                    FilterChip(
                        selected = sel,
                        onClick = {
                            val nextSet = if (sel) progress.selectedOpenings - fam.id else progress.selectedOpenings + fam.id
                            val nextProg = progress.copy(selectedOpenings = nextSet)
                            onUpdateProgress(nextProg)
                            loadPuzzle(OpeningPuzzlesData.selectNext(pool, nextProg))
                        },
                        label = { Text(tr(language, fam.nameFa, fam.nameEn)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChessColors.Gold.copy(alpha = 0.22f),
                            selectedLabelColor = ChessColors.Gold
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        val p = currentPuzzle
        if (p != null) {
            item {
                Surface(
                    color = ChessColors.Surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${p.eco} · ${tr(language, p.tagFa, p.tagEn)}",
                                color = ChessColors.Gold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                color = if (correctUserMoves >= 2 || status == "solved")
                                    ChessColors.ChessGreen.copy(alpha = 0.18f)
                                else ChessColors.Blue.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    when {
                                        correctUserMoves >= 2 || status == "solved" ->
                                            tr(language, "پیش‌بینی ۵ حرکت فعال", "5-Move Forecast")
                                        correctUserMoves == 1 ->
                                            tr(language, "حرکت ۲ از ۲", "Move 2 / 2")
                                        else ->
                                            tr(language, "حرکت ۱ از ۲", "Move 1 / 2")
                                    },
                                    color = if (correctUserMoves >= 2 || status == "solved")
                                        ChessColors.ChessGreen else ChessColors.Blue,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "${p.rating}",
                                fontFamily = JetBrainsMonoFamily,
                                color = ChessColors.IvoryMuted,
                                fontSize = 12.sp
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            tr(language, p.promptFa, p.promptEn),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChessColors.Ivory
                        )
                    }
                }
            }

            item {
                ChessBoardView(
                    fen = boardFen,
                    flipped = p.sideToMove == PieceColor.BLACK,
                    interactive = status == "playing" && !waitingOpponent && forecastPly == 0,
                    allowedColor = p.sideToMove,
                    boardThemeId = prefs.boardTheme,
                    pieceSetId = prefs.pieceSet,
                    showCoordinates = prefs.boardCoordinates,
                    lastMoveFrom = lastFrom,
                    lastMoveTo = lastTo,
                    arrows = hintArrows,
                    onMove = { from, to, promo ->
                        if (status != "playing" || waitingOpponent) return@ChessBoardView
                        val expected = p.steps.getOrNull(stepIdx) ?: return@ChessBoardView
                        val g = ChessGame(boardFen)
                        val applied = g.move(from, to, promo) ?: return@ChessBoardView
                        if (applied.move.uci.equals(expected.uci, ignoreCase = true) ||
                            (promo == null && expected.uci.startsWith(applied.move.uci, ignoreCase = true))
                        ) {
                            ChessSoundPlayer.playMove(
                                context,
                                isCapture = applied.move.captured != null,
                                isCheck = g.inCheck(g.turn),
                                isCastle = applied.move.isCastleKingSide || applied.move.isCastleQueenSide,
                                isPromotion = applied.move.promotion != null
                            )
                            boardFen = expected.fenAfter
                            lastFrom = expected.from
                            lastTo = expected.to
                            showHintArrow = false
                            correctUserMoves += 1
                            val nextIdx = stepIdx + 1

                            if (nextIdx >= p.steps.size) {
                                status = "solved"
                                ChessSoundPlayer.playSuccess(context)
                                val outcome = when {
                                    madeMiss -> "miss"
                                    usedHint -> "hint"
                                    else -> "clean"
                                }
                                val (nextProg, delta) = OpeningPuzzlesData.applyOutcome(progress, p, outcome)
                                lastDelta = delta
                                onUpdateProgress(nextProg)
                                triggerForecast(expected.fenAfter, expected.from, expected.to)
                            } else {
                                // Opponent replies, then trigger 5-move forecast synced to resulting board state
                                val userJustNailedMove2 = correctUserMoves == 2
                                stepIdx = nextIdx
                                val oppStep = p.steps[nextIdx]
                                waitingOpponent = true
                                scope.launch {
                                    delay(440L)
                                    ChessSoundPlayer.playMove(
                                        context,
                                        isCapture = oppStep.san.contains("x"),
                                        isCheck = oppStep.san.contains("+") || oppStep.san.contains("#"),
                                        isCastle = oppStep.san.startsWith("O-O")
                                    )
                                    boardFen = oppStep.fenAfter
                                    lastFrom = oppStep.from
                                    lastTo = oppStep.to
                                    stepIdx = nextIdx + 1
                                    waitingOpponent = false
                                    if (stepIdx >= p.steps.size) {
                                        status = "solved"
                                        ChessSoundPlayer.playSuccess(context)
                                        val outcome = when {
                                            madeMiss -> "miss"
                                            usedHint -> "hint"
                                            else -> "clean"
                                        }
                                        val (nextProg, delta) = OpeningPuzzlesData.applyOutcome(progress, p, outcome)
                                        lastDelta = delta
                                        onUpdateProgress(nextProg)
                                        triggerForecast(oppStep.fenAfter, oppStep.from, oppStep.to)
                                    } else if (userJustNailedMove2) {
                                        triggerForecast(oppStep.fenAfter, oppStep.from, oppStep.to)
                                    }
                                }
                            }
                        } else {
                            madeMiss = true
                            status = "wrong"
                            lastFrom = from
                            lastTo = to
                            ChessSoundPlayer.playWrong(context)
                        }
                    }
                )
            }

            if (status == "wrong") {
                item {
                    Surface(
                        color = ChessColors.Danger.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ChessColors.Danger.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                tr(language, "این حرکت پاسخ دقیق نبود.", "That wasn't the sharpest move."),
                                color = ChessColors.Danger,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                            Text(
                                tr(language, "تلاش مجدد", "Retry"),
                                color = ChessColors.Ivory,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ChessColors.SurfaceElevated)
                                    .clickable { status = "playing" }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            if (status == "solved") {
                item {
                    Surface(
                        color = ChessColors.ChessGreen.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ChessColors.ChessGreen.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    tr(language, "پازل حل شد!", "Puzzle Solved!"),
                                    color = ChessColors.ChessGreen,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                lastDelta?.let { d ->
                                    Text(
                                        if (d >= 0) "+$d Elo" else "$d Elo",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = if (d >= 0) ChessColors.ChessGreen else ChessColors.Danger
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                tr(language, p.lessonFa, p.lessonEn),
                                style = MaterialTheme.typography.bodyMedium,
                                color = ChessColors.Ivory
                            )
                            Spacer(Modifier.height(6.dp))
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    p.steps.joinToString(" ") { it.san },
                                    fontFamily = JetBrainsMonoFamily,
                                    color = ChessColors.Gold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            // 5-Move Continuation Forecast Card (unlocked after Move 1 & Move 2!)
            item {
                ContinuationForecastCard(
                    language = language,
                    loading = forecastLoading,
                    forecast = forecast,
                    previewPlyIndex = forecastPly,
                    autoPlaying = forecastAutoPlay,
                    onSelectPly = {
                        forecastAutoPlay = false
                        jumpForecastPly(it)
                    },
                    onToggleAutoPlay = {
                        val fc = forecast ?: return@ContinuationForecastCard
                        if (!forecastAutoPlay && forecastPly >= fc.steps.size) {
                            jumpForecastPly(0)
                        }
                        forecastAutoPlay = !forecastAutoPlay
                    },
                    onResetToBase = {
                        forecastAutoPlay = false
                        jumpForecastPly(0)
                    }
                )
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
                                usedHint = true
                                showHintArrow = true
                            }
                            .testTag("opening_puzzle_hint_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(Icons.Filled.Lightbulb, null, tint = ChessColors.Gold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr(language, "راهنما", "Hint"), color = ChessColors.Ivory, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                    }
                    Surface(
                        color = ChessColors.SurfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .border(1.dp, ChessColors.LineStrong, RoundedCornerShape(10.dp))
                            .clickable { loadPuzzle(p) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(Icons.Filled.Refresh, null, tint = ChessColors.IvoryMuted, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr(language, "از ابتدا", "Restart"), color = ChessColors.IvoryMuted, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                ChessPrimaryButton(
                    text = tr(language, "پازل بعدی", "Next Puzzle"),
                    testTag = "opening_puzzle_next_btn",
                    onClick = {
                        loadPuzzle(OpeningPuzzlesData.selectNext(pool, progress, currentPuzzle?.id))
                    },
                    leading = {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = ChessColors.ChessGreenInk, modifier = Modifier.size(18.dp))
                    }
                )
            }
        }

        // Opening mastery summary
        item {
            Surface(
                color = ChessColors.Surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                    Text(
                        tr(language, "تسلط بر خانواده‌های گشایش", "Mastery by Opening"),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    OpeningPuzzlesData.FAMILIES.forEachIndexed { i, fam ->
                        if (i > 0) HorizontalDivider(color = ChessColors.Hairline)
                        val st = progress.byOpening[fam.id]
                        val pct = if (st != null && st.attempts > 0) (st.cleanSolves * 100) / st.attempts else null
                        Column(modifier = Modifier.padding(vertical = 8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "${fam.eco} · ${tr(language, fam.nameFa, fam.nameEn)}",
                                    color = ChessColors.Ivory,
                                    fontSize = 13.sp
                                )
                                Text(
                                    if (st != null && pct != null) "$pct% (${st.cleanSolves}/${st.attempts})"
                                    else tr(language, "شروع نشده", "Not started"),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    color = if (pct != null && pct >= 70) ChessColors.ChessGreen else ChessColors.IvoryDim
                                )
                            }
                            if (pct != null) {
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(ChessColors.SurfaceInset)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth((pct / 100f).coerceIn(0f, 1f))
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(ChessColors.ChessGreen)
                                    )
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
