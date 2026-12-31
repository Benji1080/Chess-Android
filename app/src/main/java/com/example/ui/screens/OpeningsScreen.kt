package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.chess.identifyOpening
import com.example.model.Language
import com.example.model.OpeningEntry
import com.example.model.PieceColor
import com.example.model.UserPreferences
import com.example.ui.components.ChessBoardView
import com.example.ui.components.ChessPrimaryButton
import com.example.ui.i18n.tr
import com.example.ui.theme.ChessColors
import com.example.ui.theme.JetBrainsMonoFamily
import java.util.UUID

private enum class RepFilter { ALL, WHITE, BLACK }

@Composable
fun OpeningsScreen(
    language: Language,
    prefs: UserPreferences,
    openings: List<OpeningEntry>,
    onSaveOpening: (OpeningEntry) -> Unit,
    onDeleteOpening: (String) -> Unit
) {
    val context = LocalContext.current
    var filter by remember { mutableStateOf(RepFilter.ALL) }
    var expandedId by remember { mutableStateOf<String?>(openings.firstOrNull()?.id) }
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = remember(openings, filter) {
        when (filter) {
            RepFilter.ALL -> openings
            RepFilter.WHITE -> openings.filter { it.color == PieceColor.WHITE }
            RepFilter.BLACK -> openings.filter { it.color == PieceColor.BLACK }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ChessColors.Canvas),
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
                    Text(tr(language, "رپرتوار و هوش گشایش", "Opening Repertoire"), style = MaterialTheme.typography.titleLarge)
                    Text(
                        tr(language, "${openings.size} گشایش ذخیره‌شده", "${openings.size} repertoire entries"),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = filter == RepFilter.ALL,
                        onClick = { filter = RepFilter.ALL },
                        label = { Text(tr(language, "همه", "All")) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChessColors.ChessGreen.copy(alpha = 0.22f),
                            selectedLabelColor = ChessColors.ChessGreen
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = filter == RepFilter.WHITE,
                        onClick = { filter = RepFilter.WHITE },
                        label = { Text(tr(language, "سفید", "White")) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChessColors.ChessGreen.copy(alpha = 0.22f),
                            selectedLabelColor = ChessColors.ChessGreen
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = filter == RepFilter.BLACK,
                        onClick = { filter = RepFilter.BLACK },
                        label = { Text(tr(language, "سیاه", "Black")) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChessColors.ChessGreen.copy(alpha = 0.22f),
                            selectedLabelColor = ChessColors.ChessGreen
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            ChessPrimaryButton(
                text = tr(language, "افزودن گشایش جدید", "Add Custom Opening"),
                testTag = "openings_add_btn",
                onClick = { showAddDialog = true },
                leading = { Icon(Icons.Filled.Add, null, tint = ChessColors.ChessGreenInk, modifier = Modifier.size(18.dp)) }
            )
        }

        items(filtered, key = { it.id }) { op ->
            val expanded = expandedId == op.id
            Surface(
                color = ChessColors.Surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, if (expanded) ChessColors.LineStrong else ChessColors.Hairline, RoundedCornerShape(12.dp))
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandedId = if (expanded) null else op.id }
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = ChessColors.Gold.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        op.eco,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = ChessColors.Gold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    tr(language, op.nameFa, op.name),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ChessColors.Ivory
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (op.color == PieceColor.WHITE) tr(language, "رپرتوار سفید", "White repertoire")
                                else tr(language, "رپرتوار سیاه", "Black repertoire"),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Icon(
                            if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            tint = ChessColors.IvoryMuted
                        )
                    }

                    AnimatedVisibility(visible = expanded) {
                        Column(
                            modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val parsedOp = remember(op.id, op.pgn) { ChessGame.parsePgn(op.pgn) }
                            val opPositions = remember(op.id, op.pgn) {
                                if (parsedOp == null) listOf(op.fen)
                                else {
                                    val g = runCatching { ChessGame(parsedOp.startFen) }.getOrElse { ChessGame(START_FEN) }
                                    val list = mutableListOf(g.toFen())
                                    parsedOp.moves.forEach { m -> g.applyLegalMove(m); list.add(g.toFen()) }
                                    list
                                }
                            }
                            var opPly by remember(op.id) { mutableIntStateOf(opPositions.lastIndex) }
                            val safeOpPly = opPly.coerceIn(0, opPositions.lastIndex)
                            val opLastMove = if (safeOpPly > 0) parsedOp?.moves?.getOrNull(safeOpPly - 1) else null

                            ChessBoardView(
                                fen = opPositions[safeOpPly],
                                flipped = op.color == PieceColor.BLACK,
                                interactive = false,
                                boardThemeId = prefs.boardTheme,
                                pieceSetId = prefs.pieceSet,
                                showCoordinates = prefs.boardCoordinates,
                                lastMoveFrom = opLastMove?.fromSq,
                                lastMoveTo = opLastMove?.toSq
                            )
                            if (opPositions.size > 1) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(onClick = { opPly = 0 }) {
                                            Icon(Icons.Filled.FirstPage, "Start", tint = ChessColors.Ivory)
                                        }
                                        IconButton(onClick = {
                                            val next = (safeOpPly - 1).coerceAtLeast(0)
                                            opPly = next
                                            if (next > 0) {
                                                val mv = parsedOp?.moves?.getOrNull(next - 1)
                                                val san = parsedOp?.sanMoves?.getOrNull(next - 1) ?: ""
                                                if (mv != null) {
                                                    ChessSoundPlayer.playMove(context, mv.captured != null, san.contains("+") || san.contains("#"), mv.isCastleKingSide || mv.isCastleQueenSide, mv.promotion != null)
                                                }
                                            }
                                        }) {
                                            Icon(Icons.Filled.ChevronLeft, "Previous", tint = ChessColors.Ivory)
                                        }
                                        Text(
                                            "$safeOpPly / ${opPositions.lastIndex}",
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 12.sp,
                                            color = ChessColors.IvoryMuted
                                        )
                                        IconButton(onClick = {
                                            val next = (safeOpPly + 1).coerceAtMost(opPositions.lastIndex)
                                            if (next != safeOpPly) {
                                                opPly = next
                                                val mv = parsedOp?.moves?.getOrNull(next - 1)
                                                val san = parsedOp?.sanMoves?.getOrNull(next - 1) ?: ""
                                                if (mv != null) {
                                                    ChessSoundPlayer.playMove(context, mv.captured != null, san.contains("+") || san.contains("#"), mv.isCastleKingSide || mv.isCastleQueenSide, mv.promotion != null)
                                                }
                                            }
                                        }) {
                                            Icon(Icons.Filled.ChevronRight, "Next", tint = ChessColors.Ivory)
                                        }
                                    }
                                }
                            }
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    op.pgn,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 12.sp,
                                    color = ChessColors.ChessGreen
                                )
                            }
                            if (op.plansEn.isNotBlank() || op.plansFa.isNotBlank()) {
                                Column {
                                    Text(tr(language, "طرح‌های اصلی", "Key Plans"), color = ChessColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text(tr(language, op.plansFa.ifBlank { op.plansEn }, op.plansEn.ifBlank { op.plansFa }), style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            if (op.pawnStructureEn.isNotBlank() || op.pawnStructureFa.isNotBlank()) {
                                Column {
                                    Text(tr(language, "ساختار پیاده‌ای", "Pawn Structure"), color = ChessColors.Blue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        tr(language, op.pawnStructureFa.ifBlank { op.pawnStructureEn }, op.pawnStructureEn.ifBlank { op.pawnStructureFa }),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                IconButton(onClick = { onDeleteOpening(op.id) }) {
                                    Icon(Icons.Filled.Delete, tr(language, "حذف", "Delete"), tint = ChessColors.Danger)
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showAddDialog) {
        AddOpeningDialog(
            language = language,
            onDismiss = { showAddDialog = false },
            onSave = { entry ->
                onSaveOpening(entry)
                expandedId = entry.id
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun AddOpeningDialog(
    language: Language,
    onDismiss: () -> Unit,
    onSave: (OpeningEntry) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var pgn by remember { mutableStateOf("1. e4 c6 2. d4 d5") }
    var color by remember { mutableStateOf(PieceColor.BLACK) }
    var plans by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChessColors.Surface,
        title = { Text(tr(language, "گشایش جدید", "New Opening Line"), color = ChessColors.Ivory) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(tr(language, "نام گشایش", "Opening name")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = color == PieceColor.WHITE,
                        onClick = { color = PieceColor.WHITE },
                        label = { Text(tr(language, "سفید", "White")) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = color == PieceColor.BLACK,
                        onClick = { color = PieceColor.BLACK },
                        label = { Text(tr(language, "سیاه", "Black")) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = pgn,
                        onValueChange = { pgn = it; error = null },
                        label = { Text("PGN") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = plans,
                    onValueChange = { plans = it },
                    label = { Text(tr(language, "طرح‌ها و یادداشت‌ها", "Plans & notes")) },
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Text(it, color = ChessColors.Danger, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsed = ChessGame.parsePgn(pgn)
                if (parsed == null || parsed.sanMoves.isEmpty()) {
                    error = tr(language, "فرمت PGN نامعتبر است.", "Invalid PGN line.")
                    return@TextButton
                }
                val match = identifyOpening(parsed.sanMoves)
                val finalName = name.trim().ifBlank { match.opening?.name ?: "Custom Line" }
                val eco = match.opening?.eco ?: "A00"
                onSave(
                    OpeningEntry(
                        id = "rep_${UUID.randomUUID().toString().take(8)}",
                        eco = eco,
                        name = finalName,
                        nameFa = finalName,
                        color = color,
                        pgn = pgn.trim(),
                        fen = parsed.finalGame.toFen(),
                        plansEn = plans.trim(),
                        plansFa = plans.trim(),
                        pawnStructureEn = "",
                        pawnStructureFa = "",
                        keyMovesSan = parsed.sanMoves.take(10)
                    )
                )
            }) { Text(tr(language, "ذخیره", "Save"), color = ChessColors.ChessGreen) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr(language, "انصراف", "Cancel"), color = ChessColors.IvoryMuted) }
        }
    )
}
