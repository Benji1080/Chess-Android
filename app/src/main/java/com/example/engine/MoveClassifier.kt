package com.example.engine

import com.example.chess.ChessGame
import com.example.chess.isBookMove
import com.example.chess.materialForSide
import com.example.chess.squareToIndex
import com.example.model.AnalysisResult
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
        // Direct material offer
        if (after < before && oppBefore - oppAfter <= before - after) return true
        // Piece placed onto an attacked square where it can be captured profitably
        if (playedUci.length < 4) return false
        val chessAfter = ChessGame(fenAfter)
        val toIdx = squareToIndex(playedUci.substring(2, 4))
        val movedPiece = chessAfter.pieceAt(toIdx) ?: return false
        if (movedPiece.type == PieceType.PAWN || movedPiece.type == PieceType.KING) return false
        val oppCaptured = oppBefore - oppAfter
        chessAfter.isAttacked(toIdx, opp) && oppCaptured <= movedPiece.type.value - 1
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
    bestMoveSan: String?,
    secondBestScore: EngineScore?,
    isBook: Boolean
): ClassifyOutput {
    val beforeExp = expectedScoreForMover(evalBefore, color)
    val afterExp = expectedScoreForMover(evalAfter, color)
    val loss = max(0.0, beforeExp - afterExp)
    val cpLoss = computeCentipawnLoss(evalBefore, evalAfter, color)
    val isEngineBest = bestMoveUci != null && playedUci == bestMoveUci
    val alt = bestMoveSan?.takeIf { it != playedSan }
    val evalAfterLabel = formatEvalLabel(evalAfter)
    val evalBeforeLabel = formatEvalLabel(evalBefore)

    val hadForcedMate = evalBefore.mate != null &&
        ((color == PieceColor.WHITE && evalBefore.mate > 0) || (color == PieceColor.BLACK && evalBefore.mate < 0))
    val keptForcedMate = evalAfter.mate != null &&
        ((color == PieceColor.WHITE && evalAfter.mate > 0) || (color == PieceColor.BLACK && evalAfter.mate < 0))

    if (isBook && loss < 0.045) {
        return ClassifyOutput(
            MoveClassification.BOOK, beforeExp, afterExp, loss, cpLoss, false,
            "$playedSan follows established opening theory ($evalAfterLabel).",
            "حرکت $playedSan مطابق تئوری معتبر گشایش است (ارزیابی: $evalAfterLabel)."
        )
    }

    val secondGap = if (secondBestScore != null) {
        expectedScoreForMover(evalBefore, color) - expectedScoreForMover(secondBestScore, color)
    } else 0.0
    val onlyGoodMove = (isEngineBest || loss <= 0.015) && secondGap >= 0.11

    val sacrifice = isMoveSacrifice(fenBefore, fenAfter, color, playedUci)
    val evalAfterMoverCp = scoreToMoverCp(evalAfter, color)

    val cls: MoveClassification
    var critical = false
    val en: String
    val fa: String

    when {
        sacrifice && (isEngineBest || loss <= 0.025) && evalAfterMoverCp >= -60 && beforeExp < 0.96 -> {
            cls = MoveClassification.BRILLIANT; critical = true
            en = "Brilliant sacrifice! $playedSan puts material on the line while keeping or seizing the advantage ($evalBeforeLabel → $evalAfterLabel)."
            fa = "حرکت درخشان (!!)! قربانی تاکتیکی $playedSan با وجود در خطر گذاشتن مهره، برتری یا نجات بازی را رقم می‌زند ($evalBeforeLabel ← $evalAfterLabel)."
        }
        onlyGoodMove && afterExp >= 0.40 -> {
            cls = MoveClassification.GREAT; critical = true
            en = "Great move! $playedSan was the only strong reply preserving the position ($evalAfterLabel)."
            fa = "حرکت عالی (!)! $playedSan تنها پاسخ دقیق برای حفظ برتری یا نجات پوزیسیون بود ($evalAfterLabel)."
        }
        isEngineBest || loss <= 0.012 -> {
            cls = MoveClassification.BEST
            en = "Coach: $playedSan is the top engine choice ($evalAfterLabel)."
            fa = "مربی: حرکت $playedSan بهترین انتخاب موتور در این وضعیت است ($evalAfterLabel)."
        }
        loss <= 0.032 -> {
            cls = MoveClassification.EXCELLENT
            en = "Coach: $playedSan is very accurate ($evalAfterLabel). Nearly identical to ${alt ?: "the top move"}."
            fa = "مربی: حرکت $playedSan بسیار دقیق است ($evalAfterLabel) و تقریباً هم‌ارز ${alt ?: "بهترین حرکت"} است."
        }
        loss <= 0.068 -> {
            cls = MoveClassification.GOOD
            en = "Coach: $playedSan is solid ($evalAfterLabel), though ${alt ?: "a slightly sharper move"} kept more pressure."
            fa = "مربی: حرکت $playedSan قابل قبول است ($evalAfterLabel)، اما ${alt ?: "گزینه دقیق‌تر"} فشار بیشتری حفظ می‌کرد."
        }
        hadForcedMate && !keptForcedMate -> {
            cls = MoveClassification.MISSED_WIN; critical = true
            en = "Missed Win! $playedSan missed a forced checkmate. Better was ${alt ?: "the forcing line"}."
            fa = "فرصت از دست رفته! با $playedSan یک مات اجباری از دست رفت. بهترین حرکت: ${alt ?: "شاخه اجباری"}."
        }
        beforeExp >= 0.78 && afterExp <= 0.58 && loss >= 0.16 -> {
            cls = MoveClassification.MISSED_WIN; critical = true
            en = "Missed Win! $playedSan let a winning edge slip ($evalBeforeLabel → $evalAfterLabel). Look at ${alt ?: "the engine line"}."
            fa = "فرصت از دست رفته! $playedSan برتری قاطع برنده را از دست داد ($evalBeforeLabel ← $evalAfterLabel). حرکت بهتر: ${alt ?: "پیشنهاد موتور"}."
        }
        loss <= 0.12 -> {
            cls = MoveClassification.INACCURACY
            en = "Inaccuracy: $playedSan loses ~%.2f pawns ($evalBeforeLabel → $evalAfterLabel).".format(cpLoss / 100.0) +
                (if (alt != null) " Coach prefers $alt." else "")
            fa = "بی‌دقتی: حرکت $playedSan حدود %.2f پیاده افت دارد ($evalBeforeLabel ← $evalAfterLabel).".format(cpLoss / 100.0) +
                (if (alt != null) " پیشنهاد مربی: $alt." else "")
        }
        loss <= 0.215 -> {
            cls = MoveClassification.MISTAKE; critical = true
            en = "Mistake! $playedSan drops ~%.2f pawns ($evalBeforeLabel → $evalAfterLabel).".format(cpLoss / 100.0) +
                (if (alt != null) " Better was $alt." else "")
            fa = "اشتباه! حرکت $playedSan حدود %.2f پیاده افت داشت ($evalBeforeLabel ← $evalAfterLabel).".format(cpLoss / 100.0) +
                (if (alt != null) " حرکت بهتر: $alt." else "")
        }
        else -> {
            cls = MoveClassification.BLUNDER; critical = true
            en = "Blunder! $playedSan is a serious error (~%.2f pawns lost, $evalBeforeLabel → $evalAfterLabel).".format(cpLoss / 100.0) +
                (if (alt != null) " You should play $alt instead." else "")
            fa = "اشتباه فاحش (??)! حرکت $playedSan حدود %.2f پیاده از دست داد ($evalBeforeLabel ← $evalAfterLabel).".format(cpLoss / 100.0) +
                (if (alt != null) " بهترین حرکت $alt بود." else "")
        }
    }

    return ClassifyOutput(cls, beforeExp, afterExp, loss, cpLoss, critical, en, fa)
}

/**
 * Runs full incremental move-by-move analysis on a StoredGame using either
 * Stockfish 19 WASM (if downloaded & enabled) or the strengthened LocalChessEngine.
 */
suspend fun analyzeStoredGame(
    game: StoredGame,
    depth: Int = 3,
    engineName: String = "Local Kotlin Engine",
    analyzer: suspend (fen: String, depth: Int, multiPv: Int, timeoutMs: Long) -> AnalysisResult = { fen, d, mpv, t ->
        LocalChessEngine.analyzePosition(fen, d, mpv, t)
    },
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

    val perMoveTimeout = when {
        engineName.contains("Stockfish") -> 4500L
        depth >= 4 -> 3200L
        else -> 2400L
    }

    var prevEvalResult = analyzer(replay.toFen(), depth, 2, perMoveTimeout)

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
                if (replay.turn == PieceColor.BLACK) EngineScore(cp = null, mate = 1)
                else EngineScore(cp = null, mate = -1)
            } else {
                EngineScore(cp = 0, mate = null)
            }
            prevEvalResult.copy(
                fen = fenAfter,
                score = score,
                lines = emptyList(),
                bestMoveUci = null,
                bestMoveSan = null,
                achievedDepth = depth
            )
        } else {
            analyzer(fenAfter, depth, 2, perMoveTimeout)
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
            bestMoveSan = prevEvalResult.bestMoveSan,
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
        engineName = engineName,
        completedAt = System.currentTimeMillis()
    )

    return game.copy(
        analyzedMoves = analyzed,
        summary = summary,
        updatedAt = System.currentTimeMillis()
    )
}
