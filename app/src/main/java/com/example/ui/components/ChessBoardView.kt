package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.chess.ChessGame
import com.example.chess.ChessThemes
import com.example.chess.START_FEN
import com.example.chess.computeMaterialDiff
import com.example.chess.indexOf
import com.example.chess.indexToSquare
import com.example.chess.squareToIndex
import com.example.engine.formatEvalLabel
import com.example.model.EngineScore
import com.example.model.MoveClassification
import com.example.model.PieceColor
import com.example.model.PieceType
import com.example.ui.i18n.CLASSIFICATION_META
import com.example.ui.theme.ChessColors
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh

data class BoardArrow(
    val from: String,
    val to: String,
    val color: Color = Color(0xCC81B64C)
)

/**
 * Interactive, accessible, strictly-LTR Jetpack Compose chessboard powered by ChessGame
 * and bundled real piece PNGs + board WEBP textures.
 */
@Composable
fun ChessBoardView(
    fen: String,
    modifier: Modifier = Modifier,
    flipped: Boolean = false,
    interactive: Boolean = true,
    allowedColor: PieceColor? = null,
    boardThemeId: String = ChessThemes.DEFAULT_BOARD_THEME,
    pieceSetId: String = ChessThemes.DEFAULT_PIECE_SET,
    showCoordinates: Boolean = true,
    lastMoveFrom: String? = null,
    lastMoveTo: String? = null,
    moveBadge: MoveClassification? = null,
    arrows: List<BoardArrow> = emptyList(),
    highlightSquares: Set<String> = emptySet(),
    targetCorners: Set<String> = emptySet(),
    onMove: (from: String, to: String, promotion: PieceType?) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    val game = remember(fen) { runCatching { ChessGame(fen) }.getOrElse { ChessGame(START_FEN) } }
    val boardTheme = remember(boardThemeId) { ChessThemes.getBoardTheme(boardThemeId) }
    val pieceSet = remember(pieceSetId) { ChessThemes.getPieceSet(pieceSetId) }
    val kingInCheckSq = remember(fen) {
        if (game.inCheck(game.turn)) indexToSquare(game.findKing(game.turn)) else null
    }

    var selectedSq by remember(fen) { mutableStateOf<String?>(null) }
    var pendingPromotion by remember(fen) { mutableStateOf<Pair<String, String>?>(null) }

    val legalTargets = remember(fen, selectedSq) {
        val sel = selectedSq ?: return@remember emptyMap()
        game.legalMovesFrom(sel).associateBy { it.toSq }
    }

    fun handleSquareTap(sq: String) {
        if (!interactive) return
        val sel = selectedSq
        if (sel != null) {
            if (sel == sq) {
                selectedSq = null
                return
            }
            if (legalTargets.containsKey(sq)) {
                if (game.isPromotionMove(sel, sq)) {
                    pendingPromotion = sel to sq
                } else {
                    selectedSq = null
                    onMove(sel, sq, null)
                }
                return
            }
        }
        val piece = game.pieceAt(sq)
        if (piece != null && piece.color == game.turn && (allowedColor == null || piece.color == allowedColor)) {
            selectedSq = sq
        } else {
            selectedSq = null
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, ChessColors.LineStrong, RoundedCornerShape(8.dp))
                .testTag("chess_board")
        ) {
            val boardSizeDp = maxWidth
            val sqSize = boardSizeDp / 8f

            // Background board texture (authentic WEBP) with fallback grid
            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    for (r in 0..7) {
                        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            for (f in 0..7) {
                                val isLight = (r + f) % 2 == 0
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .background(Color(if (isLight) boardTheme.lightHex else boardTheme.darkHex))
                                )
                            }
                        }
                    }
                }
                AsyncImage(
                    model = ImageRequest.Builder(context).data(boardTheme.assetPath).crossfade(false).build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Interactive 8x8 grid with highlights, pieces, dots, and coordinates
            Column(modifier = Modifier.fillMaxSize()) {
                for (visRow in 0..7) {
                    val rank = if (flipped) visRow else 7 - visRow
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        for (visCol in 0..7) {
                            val file = if (flipped) 7 - visCol else visCol
                            val idx = indexOf(file, rank)
                            val sq = indexToSquare(idx)
                            val isLight = (visRow + visCol) % 2 == 0
                            val isSelected = selectedSq == sq
                            val isLast = sq == lastMoveFrom || sq == lastMoveTo
                            val isCheck = sq == kingInCheckSq
                            val isTarget = legalTargets.containsKey(sq)
                            val isBoxed = sq in highlightSquares
                            val isCorner = sq in targetCorners
                            val piece = game.pieceAt(idx)

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable(enabled = interactive) { handleSquareTap(sq) }
                                    .testTag("sq_$sq")
                            ) {
                                if (isLast || isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                (if (isLight) ChessColors.HighlightLight else ChessColors.HighlightDark)
                                                    .copy(alpha = if (isSelected) 0.68f else 0.50f)
                                            )
                                    )
                                }
                                if (isBoxed) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(ChessColors.Blue.copy(alpha = 0.24f))
                                    )
                                }
                                if (isCorner) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .border(2.dp, ChessColors.Gold.copy(alpha = 0.9f))
                                    )
                                }
                                if (isCheck) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.radialGradient(
                                                    listOf(Color(0xE0E53935), Color(0x88E53935), Color.Transparent)
                                                )
                                            )
                                    )
                                }

                                // Piece PNG
                                if (piece != null) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(pieceSet.pieceAssetPath(piece.color, piece.type))
                                            .crossfade(false)
                                            .build(),
                                        contentDescription = "${piece.color.code}${piece.type.code} on $sq",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding((sqSize * 0.04f))
                                    )
                                }

                                // Legal move indicator dot / capture ring
                                if (isTarget) {
                                    if (piece != null) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(2.dp)
                                                .border(4.dp, Color(0x48000000), CircleShape)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(sqSize * 0.30f)
                                                .align(Alignment.Center)
                                                .clip(CircleShape)
                                                .background(Color(0x40000000))
                                        )
                                    }
                                }

                                // Coordinates
                                if (showCoordinates) {
                                    val coordColor = Color(if (isLight) boardTheme.coordOnLightHex else boardTheme.coordOnDarkHex)
                                    if (visCol == 0) {
                                        Text(
                                            text = "${rank + 1}",
                                            color = coordColor,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = JetBrainsMonoFamily,
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(start = 2.dp, top = 1.dp)
                                        )
                                    }
                                    if (visRow == 7) {
                                        Text(
                                            text = "${'a' + file}",
                                            color = coordColor,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = JetBrainsMonoFamily,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(end = 2.dp, bottom = 0.dp)
                                        )
                                    }
                                }

                                // Move classification badge on destination square
                                if (moveBadge != null && sq == lastMoveTo) {
                                    val meta = CLASSIFICATION_META[moveBadge]
                                    if (meta != null) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .offset(x = (-1).dp, y = 1.dp)
                                                .size((sqSize * 0.40f).coerceAtLeast(16.dp))
                                                .shadow(2.dp, CircleShape)
                                                .clip(CircleShape)
                                                .background(meta.color)
                                                .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape)
                                        ) {
                                            Text(
                                                text = meta.symbol,
                                                color = Color.White,
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontFamily = JetBrainsMonoFamily
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Arrows overlay
            if (arrows.isNotEmpty()) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cell = size.width / 8f
                    fun centerOf(sq: String): Offset? {
                        val idx = squareToIndex(sq)
                        if (idx < 0) return null
                        val file = idx % 8
                        val rank = 7 - (idx / 8)
                        val visCol = if (flipped) 7 - file else file
                        val visRow = if (flipped) rank else 7 - rank
                        return Offset((visCol + 0.5f) * cell, (visRow + 0.5f) * cell)
                    }

                    for (arrow in arrows) {
                        val start = centerOf(arrow.from) ?: continue
                        val end = centerOf(arrow.to) ?: continue
                        val angle = atan2(end.y - start.y, end.x - start.x)
                        val headLen = cell * 0.34f
                        val shaftEnd = Offset(end.x - headLen * 0.65f * cos(angle), end.y - headLen * 0.65f * sin(angle))
                        drawLine(
                            color = arrow.color,
                            start = start,
                            end = shaftEnd,
                            strokeWidth = cell * 0.16f,
                            cap = StrokeCap.Round
                        )
                        val p1 = Offset(end.x - headLen * cos(angle - 0.52f), end.y - headLen * sin(angle - 0.52f))
                        val p2 = Offset(end.x - headLen * cos(angle + 0.52f), end.y - headLen * sin(angle + 0.52f))
                        val path = Path().apply {
                            moveTo(end.x, end.y)
                            lineTo(p1.x, p1.y)
                            lineTo(p2.x, p2.y)
                            close()
                        }
                        drawPath(path, arrow.color)
                    }
                }
            }
        }
    }

    pendingPromotion?.let { (from, to) ->
        val promoColor = game.turn
        AlertDialog(
            onDismissRequest = { pendingPromotion = null },
            containerColor = ChessColors.Surface,
            title = { Text("Promote Pawn", color = ChessColors.Ivory) },
            text = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT).forEach { pt ->
                        Surface(
                            color = ChessColors.SurfaceElevated,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .size(56.dp)
                                .clickable {
                                    pendingPromotion = null
                                    selectedSq = null
                                    onMove(from, to, pt)
                                }
                        ) {
                            AsyncImage(
                                model = pieceSet.pieceAssetPath(promoColor, pt),
                                contentDescription = pt.name,
                                modifier = Modifier.fillMaxSize().padding(6.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pendingPromotion = null }) {
                    Text("Cancel", color = ChessColors.IvoryMuted)
                }
            }
        )
    }
}

@Composable
fun MaterialBar(
    fen: String,
    side: PieceColor,
    pieceSetId: String = ChessThemes.DEFAULT_PIECE_SET,
    modifier: Modifier = Modifier
) {
    val diff = remember(fen) { computeMaterialDiff(fen) }
    val pieces = if (side == PieceColor.WHITE) diff.capturedByWhite else diff.capturedByBlack
    val ahead = if (side == PieceColor.WHITE) diff.whiteAhead else diff.blackAhead
    val enemyColor = side.opposite()
    val pieceSet = remember(pieceSetId) { ChessThemes.getPieceSet(pieceSetId) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = modifier.height(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy((-4).dp)
        ) {
            pieces.take(10).forEach { pt ->
                AsyncImage(
                    model = pieceSet.pieceAssetPath(enemyColor, pt),
                    contentDescription = pt.name,
                    modifier = Modifier.size(16.dp)
                )
            }
            if (ahead > 0) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "+$ahead",
                    color = ChessColors.IvoryMuted,
                    fontSize = 11.sp,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun EvalBar(
    score: EngineScore,
    modifier: Modifier = Modifier
) {
    val whiteRatioTarget = remember(score) {
        when {
            score.mate != null -> if (score.mate > 0) 0.98f else if (score.mate < 0) 0.02f else 0.5f
            else -> {
                val cp = (score.cp ?: 0).toDouble()
                (0.5 + 0.48 * tanh(cp / 420.0)).toFloat().coerceIn(0.04f, 0.96f)
            }
        }
    }
    val whiteRatio by animateFloatAsState(
        targetValue = whiteRatioTarget,
        animationSpec = tween(280),
        label = "eval_ratio"
    )
    val label = remember(score) { formatEvalLabel(score) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF1A1917))
                .border(1.dp, ChessColors.LineStrong, RoundedCornerShape(6.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(whiteRatio)
                    .background(Color(0xFFEBE9E4))
            )
            Text(
                text = label,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = if (whiteRatio > 0.52f) Color(0xFF1A1917) else Color(0xFFEBE9E4),
                modifier = Modifier
                    .align(if (whiteRatio > 0.52f) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 8.dp)
            )
        }
    }
}

@Composable
fun EvaluationGraph(
    scores: List<EngineScore>,
    currentPly: Int,
    onSelectPly: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(ChessColors.SurfaceInset)
                .border(1.dp, ChessColors.Hairline, RoundedCornerShape(10.dp))
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            if (scores.isEmpty()) {
                Text(
                    text = "Run analysis to view evaluation graph",
                    color = ChessColors.IvoryDim,
                    fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val midY = h / 2f
                    // Zero line
                    drawLine(Color(0x33FFFFFF), Offset(0f, midY), Offset(w, midY), strokeWidth = 1f)

                    val norm = scores.map { s ->
                        when {
                            s.mate != null -> if (s.mate > 0) 1f else if (s.mate < 0) -1f else 0f
                            else -> tanh((s.cp ?: 0) / 380.0).toFloat()
                        }
                    }
                    val stepX = if (norm.size > 1) w / (norm.size - 1) else w

                    val fillPath = Path().apply {
                        moveTo(0f, midY)
                        norm.forEachIndexed { idx, v ->
                            val x = idx * stepX
                            val y = midY - v * (midY * 0.88f)
                            lineTo(x, y)
                        }
                        lineTo((norm.size - 1) * stepX, midY)
                        close()
                    }
                    drawPath(fillPath, Color(0x44F2F0EC))

                    val linePath = Path().apply {
                        norm.forEachIndexed { idx, v ->
                            val x = idx * stepX
                            val y = midY - v * (midY * 0.88f)
                            if (idx == 0) moveTo(x, y) else lineTo(x, y)
                        }
                    }
                    drawPath(
                        linePath,
                        Color(0xFFEBE9E4),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5f)
                    )

                    if (currentPly in norm.indices) {
                        val cx = currentPly * stepX
                        val cy = midY - norm[currentPly] * (midY * 0.88f)
                        drawLine(ChessColors.ChessGreen, Offset(cx, 0f), Offset(cx, h), strokeWidth = 2f)
                        drawCircle(ChessColors.ChessGreen, radius = 5f, center = Offset(cx, cy))
                    }
                }
                // Invisible touch scrub strip across graph
                Row(modifier = Modifier.fillMaxSize()) {
                    scores.indices.forEach { idx ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable { onSelectPly(idx) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ChessPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTag: String? = null,
    leading: (@Composable () -> Unit)? = null
) {
    val bg = if (enabled) ChessColors.ChessGreen else ChessColors.SurfaceElevated
    val shadowColor = if (enabled) ChessColors.ChessGreenShadow else Color(0xFF1A1917)
    val contentColor = if (enabled) ChessColors.ChessGreenInk else ChessColors.IvoryDim
    Box(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(RoundedCornerShape(10.dp))
            .background(shadowColor)
            .padding(bottom = 3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(bg)
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                color = contentColor,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1
            )
        }
    }
}
