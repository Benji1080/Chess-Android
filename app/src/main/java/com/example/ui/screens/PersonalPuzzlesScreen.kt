package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.ChessSoundPlayer
import com.example.chess.ChessGame
import com.example.learning.SpacedRepetition
import com.example.model.Language
import com.example.model.NavRoute
import com.example.model.PersonalPuzzle
import com.example.model.PieceColor
import com.example.model.PieceType
import com.example.model.UserPreferences
import com.example.ui.components.BoardArrow
import com.example.ui.components.ChessBoardView
import com.example.ui.components.ChessPrimaryButton
import com.example.ui.i18n.THEME_LABELS
import com.example.ui.i18n.tr
import com.example.ui.theme.ChessColors
import com.example.ui.theme.JetBrainsMonoFamily

private enum class PuzzleFilter { DUE, ALL, PERSONAL }
private enum class PuzzleAttemptState { SOLVING, CORRECT, WRONG, REVEALED }

@Composable
fun PersonalPuzzlesScreen(
    language: Language,
    prefs: UserPreferences,
    puzzles: List<PersonalPuzzle>,
    onRecordAttempt: (PersonalPuzzle, Boolean, Long, Boolean, String) -> Unit,
    onDeletePuzzle: (String) -> Unit,
    onClearAll: () -> Unit,
    onNavigate: (NavRoute) -> Unit
) {
    val context = LocalContext.current
    var filter by remember { mutableStateOf(PuzzleFilter.DUE) }
    var currentId by remember { mutableStateOf<String?>(null) }
    var attemptState by remember { mutableStateOf(PuzzleAttemptState.SOLVING) }
    var usedHint by remember { mutableStateOf(false) }
    var showHintArrow by remember { mutableStateOf(false) }
    var startTimeMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var boardFen by remember { mutableStateOf("") }
    var lastFrom by remember { mutableStateOf<String?>(null) }
    var lastTo by remember { mutableStateOf<String?>(null) }
    var wrongCount by remember { mutableIntStateOf(0) }
    var confirmClear by remember { mutableStateOf(false) }

    val dueCount = remember(puzzles) { puzzles.count { SpacedRepetition.isPuzzleDue(it) } }
    val personalCount = remember(puzzles) { puzzles.count { !it.isSample } }

    val filtered = remember(puzzles, filter) {
        when (filter) {
            PuzzleFilter.DUE -> puzzles.filter { SpacedRepetition.isPuzzleDue(it) }
                .sortedBy { it.nextReviewAt }
            PuzzleFilter.ALL -> puzzles.sortedBy { it.nextReviewAt }
            PuzzleFilter.PERSONAL -> puzzles.filter { !it.isSample }
                .sortedBy { it.nextReviewAt }
        }
    }

    val activePuzzle = remember(filtered, currentId) {
        filtered.find { it.id == currentId } ?: filtered.firstOrNull()
    }

    LaunchedEffect(activePuzzle?.id) {
        if (activePuzzle != null) {
            currentId = activePuzzle.id
            boardFen = activePuzzle.fen
            attemptState = PuzzleAttemptState.SOLVING
            usedHint = false
            showHintArrow = false
            lastFrom = null
            lastTo = null
            wrongCount = 0
            startTimeMs = System.currentTimeMillis()
        }
    }

    fun moveToNext() {
        if (filtered.isEmpty()) return
        val idx = filtered.indexOfFirst { it.id == activePuzzle?.id }
        val next = filtered[(idx + 1) % filtered.size]
        currentId = next.id
        boardFen = next.fen
        attemptState = PuzzleAttemptState.SOLVING
        usedHint = false
        showHintArrow = false
        lastFrom = null
        lastTo = null
        wrongCount = 0
        startTimeMs = System.currentTimeMillis()
    }

    val hintArrows = remember(activePuzzle, showHintArrow, attemptState, prefs.showArrows) {
        if (!prefs.showArrows || activePuzzle == null) return@remember emptyList()
        if (showHintArrow || attemptState == PuzzleAttemptState.REVEALED || attemptState == PuzzleAttemptState.CORRECT) {
            val uci = activePuzzle.solutionUci.firstOrNull() ?: return@remember emptyList()
            if (uci.length >= 4) listOf(BoardArrow(uci.substring(0, 2), uci.substring(2, 4), ChessColors.ChessGreen.copy(alpha = 0.85f)))
            else emptyList()
        } else emptyList()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ChessColors.Canvas),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header stats & filter chips
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        tr(language, "معماهای تکرار فاصله‌دار", "Spaced-Repetition Puzzles"),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        tr(
                            language,
                            "$dueCount سررسید · $personalCount شخصی از بازی‌های شما",
                            "$dueCount due · $personalCount personal from your games"
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (puzzles.isNotEmpty()) {
                    IconButton(
                        onClick = { confirmClear = true },
                        modifier = Modifier.testTag("puzzles_clear_all_btn")
                    ) {
                        Icon(
                            Icons.Filled.DeleteSweep,
                            contentDescription = tr(language, "پاک کردن همه", "Clear all"),
                            tint = ChessColors.IvoryMuted
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = filter == PuzzleFilter.DUE,
                    onClick = { filter = PuzzleFilter.DUE },
                    label = { Text(tr(language, "سررسید ($dueCount)", "Due ($dueCount)")) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ChessColors.ChessGreen.copy(alpha = 0.22f),
                        selectedLabelColor = ChessColors.ChessGreen
                    ),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("puzzles_filter_due")
                )
                FilterChip(
                    selected = filter == PuzzleFilter.ALL,
                    onClick = { filter = PuzzleFilter.ALL },
                    label = { Text(tr(language, "همه (${puzzles.size})", "All (${puzzles.size})")) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ChessColors.ChessGreen.copy(alpha = 0.22f),
                        selectedLabelColor = ChessColors.ChessGreen
                    ),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("puzzles_filter_all")
                )
                FilterChip(
                    selected = filter == PuzzleFilter.PERSONAL,
                    onClick = { filter = PuzzleFilter.PERSONAL },
                    label = { Text(tr(language, "شخصی ($personalCount)", "Personal ($personalCount)")) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ChessColors.ChessGreen.copy(alpha = 0.22f),
                        selectedLabelColor = ChessColors.ChessGreen
                    ),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("puzzles_filter_personal")
                )
            }
        }

        if (activePuzzle == null) {
            item {
                Surface(
                    color = ChessColors.Surface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ChessColors.Hairline, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.CheckCircle, null, tint = ChessColors.ChessGreen, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(
                            when (filter) {
                                PuzzleFilter.DUE -> tr(language, "همه معماهای سررسیدشده مرور شدند!", "All due puzzles reviewed!")
                                PuzzleFilter.PERSONAL -> tr(language, "هنوز معمای شخصی ساخته نشده است", "No personal puzzles yet")
                                PuzzleFilter.ALL -> tr(language, "هیچ معمایی موجود نیست", "No puzzles available")
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            tr(
                                language,
                                "برای ساخت معماهای جدید از اشتباهات واقعی، یک بازی را تحلیل کنید.",
                                "Analyze a game to extract new puzzles from real mistakes."
                            ),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(14.dp))
                        ChessPrimaryButton(
                            text = tr(language, "رفتن به تحلیل بازی", "Go to Game Analysis"),
                            onClick = { onNavigate(NavRoute.LIBRARY) },
                            testTag = "puzzles_empty_go_library"
                        )
                    }
                }
            }
        } else {
            val themeLabel = THEME_LABELS[activePuzzle.theme]?.let { tr(language, it.first, it.second) }
                ?: activePuzzle.theme.code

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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    color = ChessColors.Gold.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        themeLabel,
                                        color = ChessColors.Gold,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (activePuzzle.sideToMove == PieceColor.WHITE)
                                        tr(language, "نوبت سفید", "White to move")
                                    else tr(language, "نوبت سیاه", "Black to move"),
                                    color = ChessColors.Ivory,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = "~${activePuzzle.difficulty}",
                                color = ChessColors.IvoryMuted,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            tr(language, activePuzzle.goalFa, activePuzzle.goalEn),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChessColors.Ivory
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${activePuzzle.sourceGameTitle} · #${activePuzzle.sourceMoveNumber} · " +
                                tr(language, "فاصله مرور: ${activePuzzle.intervalDays} روز", "Interval: ${activePuzzle.intervalDays}d"),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            // Board
            item {
                ChessBoardView(
                    fen = boardFen.ifBlank { activePuzzle.fen },
                    flipped = activePuzzle.sideToMove == PieceColor.BLACK,
                    interactive = attemptState == PuzzleAttemptState.SOLVING,
                    allowedColor = activePuzzle.sideToMove,
                    boardThemeId = prefs.boardTheme,
                    pieceSetId = prefs.pieceSet,
                    showCoordinates = prefs.boardCoordinates,
                    lastMoveFrom = lastFrom,
                    lastMoveTo = lastTo,
                    arrows = hintArrows,
                    onMove = { from, to, promo ->
                        if (attemptState != PuzzleAttemptState.SOLVING) return@ChessBoardView
                        val g = ChessGame(activePuzzle.fen)
                        val applied = g.move(from, to, promo) ?: return@ChessBoardView
                        val uci = applied.move.uci
                        val accepted = activePuzzle.acceptedFirstMovesUci.ifEmpty {
                            listOfNotNull(activePuzzle.solutionUci.firstOrNull())
                        }
                        val isCorrect = accepted.any { it.equals(uci, ignoreCase = true) } ||
                            (promo == null && accepted.any { it.startsWith(uci, ignoreCase = true) })
                        val elapsed = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(100L)
                        lastFrom = from
                        lastTo = to
                        if (isCorrect) {
                            boardFen = applied.fenAfter
                            attemptState = PuzzleAttemptState.CORRECT
                            ChessSoundPlayer.playMove(
                                context,
                                isCapture = applied.move.captured != null,
                                isCheck = g.inCheck(g.turn),
                                isCastle = applied.move.isCastleKingSide || applied.move.isCastleQueenSide,
                                isPromotion = applied.move.promotion != null
                            )
                            ChessSoundPlayer.playSuccess(context)
                            onRecordAttempt(activePuzzle, true, elapsed, usedHint, uci)
                        } else {
                            wrongCount += 1
                            boardFen = applied.fenAfter
                            attemptState = PuzzleAttemptState.WRONG
                            ChessSoundPlayer.playWrong(context)
                            if (wrongCount == 1) {
                                onRecordAttempt(activePuzzle, false, elapsed, usedHint, uci)
                            }
                        }
                    }
                )
            }

            // Feedback Banner
            if (attemptState != PuzzleAttemptState.SOLVING) {
                item {
                    val (bg, fg, title) = when (attemptState) {
                        PuzzleAttemptState.CORRECT -> Triple(
                            ChessColors.ChessGreen.copy(alpha = 0.18f),
                            ChessColors.ChessGreen,
                            tr(language, "آفرین! بهترین حرکت را پیدا کردید.", "Correct! You found the best move.")
                        )
                        PuzzleAttemptState.WRONG -> Triple(
                            ChessColors.Danger.copy(alpha = 0.18f),
                            ChessColors.Danger,
                            tr(language, "دقیق نیست — دوباره امتحان کنید یا راهنمایی بگیرید.", "Not quite — try again or view a hint.")
                        )
                        else -> Triple(
                            ChessColors.Blue.copy(alpha = 0.18f),
                            ChessColors.Blue,
                            tr(language, "پاسخ نمایش داده شد", "Solution revealed")
                        )
                    }
                    Surface(
                        color = bg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, fg.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                            Text(title, color = fg, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            if (attemptState == PuzzleAttemptState.CORRECT || attemptState == PuzzleAttemptState.REVEALED) {
                                Spacer(Modifier.height(6.dp))
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = buildString {
                                            if (activePuzzle.mistakeSan != null) append("Played: ${activePuzzle.mistakeSan}  →  ")
                                            append("Solution: ${activePuzzle.solutionSan.joinToString(" ")}")
                                        },
                                        fontFamily = JetBrainsMonoFamily,
                                        color = ChessColors.Ivory,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Action Controls
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (attemptState == PuzzleAttemptState.WRONG) {
                        ActionTileButton(
                            text = tr(language, "تلاش مجدد", "Retry"),
                            icon = Icons.Filled.Refresh,
                            onClick = {
                                boardFen = activePuzzle.fen
                                lastFrom = null
                                lastTo = null
                                attemptState = PuzzleAttemptState.SOLVING
                            },
                            modifier = Modifier.weight(1f).testTag("puzzle_retry_btn")
                        )
                    } else {
                        ActionTileButton(
                            text = tr(language, "راهنما", "Hint"),
                            icon = Icons.Filled.Lightbulb,
                            onClick = {
                                usedHint = true
                                showHintArrow = true
                            },
                            modifier = Modifier.weight(1f).testTag("puzzle_hint_btn")
                        )
                    }
                    ActionTileButton(
                        text = tr(language, "نمایش پاسخ", "Solution"),
                        icon = Icons.Filled.Visibility,
                        onClick = {
                            usedHint = true
                            showHintArrow = true
                            attemptState = PuzzleAttemptState.REVEALED
                            val g = ChessGame(activePuzzle.fen)
                            activePuzzle.solutionUci.firstOrNull()?.let { u ->
                                if (u.length >= 4) {
                                    val p = if (u.length >= 5) PieceType.fromCode(u[4]) else null
                                    g.move(u.substring(0, 2), u.substring(2, 4), p)?.let {
                                        boardFen = it.fenAfter
                                        lastFrom = it.move.fromSq
                                        lastTo = it.move.toSq
                                    }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("puzzle_reveal_btn")
                    )
                    ActionTileButton(
                        text = tr(language, "حذف", "Delete"),
                        icon = Icons.Filled.Delete,
                        tint = ChessColors.Danger,
                        onClick = { onDeletePuzzle(activePuzzle.id) },
                        modifier = Modifier.weight(0.8f).testTag("puzzle_delete_btn")
                    )
                }
                Spacer(Modifier.height(10.dp))
                ChessPrimaryButton(
                    text = tr(language, "معمای بعدی", "Next Puzzle"),
                    onClick = { moveToNext() },
                    testTag = "puzzle_next_btn",
                    leading = {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = ChessColors.ChessGreenInk, modifier = Modifier.size(18.dp))
                    }
                )
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = ChessColors.Surface,
            title = { Text(tr(language, "حذف همه معماها؟", "Clear all puzzles?"), color = ChessColors.Ivory) },
            text = {
                Text(
                    tr(language, "تمام معماهای ذخیره‌شده و برنامه مرور آن‌ها حذف خواهد شد.", "All stored puzzles and review schedules will be removed."),
                    color = ChessColors.IvoryMuted
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    onClearAll()
                }) { Text(tr(language, "حذف", "Clear"), color = ChessColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(tr(language, "انصراف", "Cancel"), color = ChessColors.IvoryMuted)
                }
            }
        )
    }
}

@Composable
private fun ActionTileButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = ChessColors.Ivory
) {
    Surface(
        color = ChessColors.SurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, ChessColors.LineStrong, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Icon(icon, contentDescription = text, tint = tint, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(text, color = tint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}
