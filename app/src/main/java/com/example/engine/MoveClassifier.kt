package com.example.engine

import com.example.chess.ChessGame
import com.example.chess.isBookMove
import com.example.chess.materialForSide
import com.example.chess.squareToIndex
import com.example.model.AnalyzedMove
import com.example.model.EngineScore
import com.example.model.GameSummaryStats
import com.example.model.MoveClassification
import com.example.model.PieceColor
import com.example.model.PieceType
import com.example.model.StoredGame
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

fun scoreToMoverCp(score: EngineScore, color: PieceColor): Double {
    val sign = if (color == PieceColor.WHITE) 1.0 else -1.0
    if (score.mate != null) {
        if (score.mate == 0) return -10000.0
        val mag = 10000.0 - min(80, kotlin.math.abs(score.mate)) * 50.0
        return if (score.mate * sign > 0) mag else -mag
    }
    return (score.cp ?: 0) * sign
}

/** Logistic expected-score curve mapping centipawns (mover perspective) to [0..1]. */
fun expectedScoreForMover(score: EngineScore, color: PieceColor): Double {
    val cp = scoreToMoverCp(score, color)
    return 1.0 / (1.0 + exp(-0.00368208 * cp))
}

fun computeCentipawnLoss(before: EngineScore, after: EngineScore, color: PieceColor): Int {
    val diff = scoreToMoverCp(before, color) - scoreToMoverCp(after, color)
    return diff.toInt().coerceIn(0, 1500)
}

fun moveAccuracyPercent(expectedScoreLoss: Double): Double {
    val clamped = expectedScoreLoss.coerceIn(0.0, 1.0)
    return (100.0 * exp(-3.45 * clamped)).coerceIn(0.0, 100.0)
}

fun averageAccuracyPercent(losses: List<Double>): Double {
    if (losses.isEmpty()) return 0.0
    val total = losses.sumOf { moveAccuracyPercent(it) }
    return kotlin.math.round((total / losses.size) * 10.0) / 10.0
}

fun emptyClassificationCounts(): MutableMap<MoveClassification, Int> {
    val map = mutableMapOf<MoveClassification, Int>()
    for (c in MoveClassification.entries) map[c] = 0
    return map
}

fun formatEvalLabel(score: EngineScore): String {
    if (score.mate != null) {
        return if (score.mate == 0) "M0"
        else if (score.mate > 0) "M${score.mate}"
        else "-M${kotlin.math.abs(score.mate)}"
    }
    val pawns = (score.cp ?: 0) / 100.0
    return if (pawns >= 0) "+%.2f".format(pawns) else "%.2f".format(pawns)
}

private fun isMoveSacrifice(fenBefore: String, fenAfter: String, color: PieceColor, playedUci: String): Boolean {
    return try {
        val before = materialForSide(fenBefore, color)
        val after = materialForSide(fenAfter, color)
        val opp = color.opposite()
        val oppBefore = materialForSide(fenBefore, opp)
        val oppAfter = materialForSide(fenAfter, opp)
        if (after < before && oppBefore - oppAfter <= before - after) return true
        val chessAfter = ChessGame(fenAfter)
        val toIdx = squareToIndex(playedUci.substring(2, 4))
        val movedPiece = chessAfter.pieceAt(toIdx) ?: return false
        if (movedPiece.type == PieceType.PAWN || movedPiece.type == PieceType.KING) return false
        val oppCaptured = oppBefore - oppAfter
        chessAfter.isAttacked(toIdx, opp) && oppCaptured < movedPiece.type.value - 1
    } catch (_: Exception) {
        false
    }
}

data class ClassifyOutput(
    val classification: MoveClassification,
    val expectedScoreBefore: Double,
    val expectedScoreAfter: Double,
    val expectedScoreLoss: Double,
    val centipawnLoss: Int,
    val isCritical: Boolean,
    val explanationEn: String,
    val explanationFa: String
)

fun classifyMove(
    fenBefore: String,
    fenAfter: String,
    playedUci: String,
    playedSan: String,
    color: PieceColor,
    evalBefore: EngineScore,
    evalAfter: EngineScore,
    bestMoveUci: String?,
    secondBestScore: EngineScore?,
    isBook: Boolean
): ClassifyOutput {
    val beforeExp = expectedScoreForMover(evalBefore, color)
    val afterExp = expectedScoreForMover(evalAfter, color)
    val loss = max(0.0, beforeExp - afterExp)
    val cpLoss = computeCentipawnLoss(evalBefore, evalAfter, color)
    val isEngineBest = bestMoveUci != null && playedUci == bestMoveUci

    val hadForcedMate = evalBefore.mate != null &&
        ((color == PieceColor.WHITE && evalBefore.mate > 0) || (color == PieceColor.BLACK && evalBefore.mate < 0))
    val keptForcedMate = evalAfter.mate != null &&
        ((color == PieceColor.WHITE && evalAfter.mate > 0) || (color == PieceColor.BLACK && evalAfter.mate < 0))

    if (isBook && loss < 0.04) {
        return ClassifyOutput(
            MoveClassification.BOOK, beforeExp, afterExp, loss, cpLoss, false,
            "$playedSan follows established opening theory.",
            "حرکت $playedSan مطابق تئوری معتبر گشایش است."
        )
    }

    val onlyGoodMove = if (isEngineBest && secondBestScore != null) {
        expectedScoreForMover(evalBefore, color) - expectedScoreForMover(secondBestScore, color) >= 0.14
    } else false

    val sacrifice = isEngineBest && isMoveSacrifice(fenBefore, fenAfter, color, playedUci)
    val evalAfterRank = scoreToMoverCp(evalAfter, color)

    val cls: MoveClassification
    var critical = false
    val en: String
    val fa: String

    when {
        sacrifice && isEngineBest && evalAfterRank >= -50 && beforeExp < 0.94 && (onlyGoodMove || evalAfterRank >= 150) -> {
            cls = MoveClassification.BRILLIANT; critical = true
            en = "A tactical sacrifice ($playedSan) that leaves material hanging while preserving or winning the position."
            fa = "قربانی تاکتیکی درخشان ($playedSan) که برتری یا نجات پوزیسیون را حفظ می‌کند."
        }
        onlyGoodMove && loss <= 0.025 && afterExp >= 0.45 -> {
            cls = MoveClassification.GREAT; critical = true
            en = "$playedSan was the only move maintaining a clear edge or saving the position."
            fa = "حرکت $playedSan تنها حرکت نجات‌بخش یا حفظ‌کننده برتری بود."
        }
        isEngineBest || loss <= 0.01 -> {
            cls = MoveClassification.BEST
            en = "$playedSan matches the engine's top choice at the searched depth."
            fa = "حرکت $playedSan بهترین انتخاب موتور در عمق جستجو شده است."
        }
        loss <= 0.03 -> {
            cls = MoveClassification.EXCELLENT
            en = "$playedSan is nearly indistinguishable from the top engine move."
            fa = "حرکت $playedSan بسیار دقیق است و تقریباً هم‌ارز بهترین حرکت است."
        }
        loss <= 0.065 -> {
            cls = MoveClassification.GOOD
            en = "$playedSan keeps the position playable with only minor imprecision."
            fa = "حرکت $playedSan حرکتی قابل قبول با افت جزئی است."
        }
        hadForcedMate && !keptForcedMate -> {
            cls = MoveClassification.MISSED_WIN; critical = true
            en = "$playedSan missed a forced checkmate sequence."
            fa = "حرکت $playedSan فرصت مات اجباری را از دست داد."
        }
        beforeExp >= 0.80 && afterExp <= 0.58 && loss >= 0.18 -> {
            cls = MoveClassification.MISSED_WIN; critical = true
            en = "$playedSan let a winning advantage slip away."
            fa = "حرکت $playedSan برتری قاطع برنده را از دست داد."
        }
        loss <= 0.115 -> {
            cls = MoveClassification.INACCURACY
            en = "$playedSan drops precision (~%.2f pawns). Consider the stronger alternative.".format(cpLoss / 100.0)
            fa = "حرکت $playedSan دقت کمتری دارد (حدود %.2f پیاده افت).".format(cpLoss / 100.0)
        }
        loss <= 0.21 -> {
            cls = MoveClassification.MISTAKE; critical = true
            en = "$playedSan makes a significant concession (~%.2f pawns).".format(cpLoss / 100.0)
            fa = "حرکت $playedSan اشتباه قابل توجهی است (حدود %.2f پیاده افت).".format(cpLoss / 100.0)
        }
        else -> {
            cls = MoveClassification.BLUNDER; critical = true
            en = "$playedSan is a serious blunder (~%.2f pawns lost). Review the tactical refutation.".format(cpLoss / 100.0)
            fa = "حرکت $playedSan اشتباه فاحش است (حدود %.2f پیاده افت). حتماً پاسخ حریف را بررسی کنید.".format(cpLoss / 100.0)
        }
    }

    return ClassifyOutput(cls, beforeExp, afterExp, loss, cpLoss, critical, en, fa)
}

/**
 * Runs full incremental move-by-move analysis on a StoredGame using LocalChessEngine.
 * Reports progress (0..1) so the UI updates smoothly.
 */
suspend fun analyzeStoredGame(
    game: StoredGame,
    depth: Int = 2,
    onProgress: (done: Int, total: Int, latest: AnalyzedMove?) -> Unit = { _, _, _ -> }
): StoredGame {
    val parsed = ChessGame.parsePgn(game.pgn) ?: return game
    val replay = ChessGame(parsed.startFen)
    val moves = parsed.moves
    val total = moves.size
    if (total == 0) return game

    val analyzed = mutableListOf<AnalyzedMove>()
    val sanSoFar = mutableListOf<String>()
    val wLosses = mutableListOf<Double>()
    val bLosses = mutableListOf<Double>()
    val wCounts = emptyClassificationCounts()
    val bCounts = emptyClassificationCounts()
    val criticalPlies = mutableListOf<Int>()
    var depthSum = 0

    var prevEvalResult = LocalChessEngine.analyzePosition(
        fen = replay.toFen(),
        requestedDepth = depth,
        multiPv = 2,
        timeoutMs = 1800L
    )

    for (i in moves.indices) {
        currentCoroutineContext().ensureActive()
        val m = moves[i]
        val ply = i + 1
        val moveNumber = (i / 2) + 1
        val color = m.color
        val fenBefore = replay.toFen()
        val applied = replay.applyLegalMove(m)
        sanSoFar.add(applied.san)
        val fenAfter = applied.fenAfter
        val isBook = isBookMove(sanSoFar)

        val nextEvalResult = if (replay.isGameOver()) {
            val score = if (replay.isCheckmate()) {
                // side to move is checkmated
                val mateFor = if (replay.turn == PieceColor.BLACK) 0 else 0
                EngineScore(cp = null, mate = mateFor).let {
                    if (replay.turn == PieceColor.BLACK) EngineScore(cp = 10000, mate = null)
                    else EngineScore(cp = -10000, mate = null)
                }
            } else {
                EngineScore(cp = 0, mate = null)
            }
            prevEvalResult.copy(fen = fenAfter, score = score, lines = emptyList(), bestMoveUci = null, bestMoveSan = null, achievedDepth = depth)
        } else {
            LocalChessEngine.analyzePosition(
                fen = fenAfter,
                requestedDepth = depth,
                multiPv = 2,
                timeoutMs = 1800L
            )
        }

        val secondScore = prevEvalResult.lines.getOrNull(1)?.score
        val cls = classifyMove(
            fenBefore = fenBefore,
            fenAfter = fenAfter,
            playedUci = m.uci,
            playedSan = applied.san,
            color = color,
            evalBefore = prevEvalResult.score,
            evalAfter = nextEvalResult.score,
            bestMoveUci = prevEvalResult.bestMoveUci,
            secondBestScore = secondScore,
            isBook = isBook
        )

        val item = AnalyzedMove(
            ply = ply,
            moveNumber = moveNumber,
            color = color,
            san = applied.san,
            uci = m.uci,
            from = m.fromSq,
            to = m.toSq,
            fenBefore = fenBefore,
            fenAfter = fenAfter,
            evalBefore = prevEvalResult.score,
            evalAfter = nextEvalResult.score,
            expectedScoreBefore = cls.expectedScoreBefore,
            expectedScoreAfter = cls.expectedScoreAfter,
            expectedScoreLoss = cls.expectedScoreLoss,
            centipawnLoss = cls.centipawnLoss,
            bestMoveUci = prevEvalResult.bestMoveUci,
            bestMoveSan = prevEvalResult.bestMoveSan,
            pvSan = prevEvalResult.lines.firstOrNull()?.pvSan ?: emptyList(),
            secondBestScore = secondScore,
            classification = cls.classification,
            achievedDepth = prevEvalResult.achievedDepth,
            isCritical = cls.isCritical,
            explanationEn = cls.explanationEn,
            explanationFa = cls.explanationFa
        )
        analyzed.add(item)
        depthSum += prevEvalResult.achievedDepth
        if (color == PieceColor.WHITE) {
            wLosses.add(cls.expectedScoreLoss)
            wCounts[cls.classification] = (wCounts[cls.classification] ?: 0) + 1
        } else {
            bLosses.add(cls.expectedScoreLoss)
            bCounts[cls.classification] = (bCounts[cls.classification] ?: 0) + 1
        }
        if (cls.isCritical) criticalPlies.add(ply)

        onProgress(ply, total, item)
        prevEvalResult = nextEvalResult
    }

    val summary = GameSummaryStats(
        whiteAccuracy = averageAccuracyPercent(wLosses),
        blackAccuracy = averageAccuracyPercent(bLosses),
        whiteCounts = wCounts,
        blackCounts = bCounts,
        criticalMoments = criticalPlies,
        requestedDepth = depth,
        avgAchievedDepth = if (total > 0) depthSum.toDouble() / total else 0.0,
        accuracyModel = "sigmoid-cp",
        completedAt = System.currentTimeMillis()
    )

    return game.copy(
        analyzedMoves = analyzed,
        summary = summary,
        updatedAt = System.currentTimeMillis()
    )
}
