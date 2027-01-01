package com.example.engine

import android.content.Context
import com.example.chess.ChessGame
import com.example.model.AnalysisResult
import com.example.model.EngineScore
import com.example.model.PieceColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PredictedMoveStep(
    val plyOffset: Int, // 1..maxPlies
    val moveNumber: Int,
    val color: PieceColor,
    val san: String,
    val uci: String,
    val from: String,
    val to: String,
    val fenBefore: String,
    val fenAfter: String,
    val isCapture: Boolean,
    val isCheck: Boolean,
    val isCastle: Boolean,
    val isPromotion: Boolean,
    val score: EngineScore? = null
)

data class ContinuationForecast(
    val engineName: String,
    val baseFen: String,
    val steps: List<PredictedMoveStep>,
    val terminalNoteEn: String? = null,
    val terminalNoteFa: String? = null
)

data class MoveCheckVerdict(
    val accepted: Boolean,
    val bestUci: String?,
    val bestSan: String?,
    val playedEvalLossCp: Int
)

/**
 * Computes real engine replies, Move-2 fairness checks, and up to 5-move (10-ply)
 * continuation previews using Stockfish 19 WASM if installed, or strengthened
 * LocalChessEngine as an automatic offline fallback.
 */
object ContinuationPredictor {

    private suspend fun analyzeSmart(
        context: Context,
        engineMode: String,
        fen: String,
        sfDepth: Int,
        localDepth: Int,
        multiPv: Int = 1,
        sfTimeoutMs: Long = 3000L,
        localTimeoutMs: Long = 700L
    ): Pair<String, AnalysisResult>? {
        val sfVariant = StockfishManager.resolveActiveVariant(context, engineMode)
        if (sfVariant != null) {
            val sfRes = runCatching {
                StockfishWebViewEngine.analyzePosition(
                    context = context,
                    variant = sfVariant,
                    fen = fen,
                    requestedDepth = sfDepth,
                    multiPv = multiPv,
                    timeoutMs = sfTimeoutMs
                )
            }.getOrNull()
            if (sfRes != null && (sfRes.bestMoveUci != null || sfRes.lines.isNotEmpty())) {
                return sfVariant.displayName to sfRes
            }
        }
        val localRes = runCatching {
            LocalChessEngine.analyzePosition(
                fen = fen,
                requestedDepth = localDepth,
                multiPv = multiPv,
                timeoutMs = localTimeoutMs
            )
        }.getOrNull() ?: return null
        return "Local Kotlin Engine" to localRes
    }

    suspend fun predictBestReply(
        context: Context,
        engineMode: String,
        fen: String
    ): PredictedMoveStep? = withContext(Dispatchers.Default) {
        val game = runCatching { ChessGame(fen) }.getOrNull() ?: return@withContext null
        if (game.isGameOver()) return@withContext null
        val (_, res) = analyzeSmart(
            context = context,
            engineMode = engineMode,
            fen = fen,
            sfDepth = 9,
            localDepth = 3,
            multiPv = 1,
            sfTimeoutMs = 2400L,
            localTimeoutMs = 650L
        ) ?: return@withContext null
        val uci = res.bestMoveUci ?: res.lines.firstOrNull()?.pvUci?.firstOrNull() ?: return@withContext null
        applyStep(game, uci, plyOffset = 1, score = res.score)
    }

    suspend fun evaluateCandidateMove(
        context: Context,
        engineMode: String,
        fen: String,
        playedUci: String,
        curatedBestUci: String? = null
    ): MoveCheckVerdict = withContext(Dispatchers.Default) {
        if (curatedBestUci != null && (playedUci.equals(curatedBestUci, true) ||
                (playedUci.length == 4 && curatedBestUci.startsWith(playedUci, true)))
        ) {
            return@withContext MoveCheckVerdict(true, curatedBestUci, null, 0)
        }
        val game = runCatching { ChessGame(fen) }.getOrNull()
            ?: return@withContext MoveCheckVerdict(false, curatedBestUci, null, 999)
        val turn = game.turn
        val (_, bestRes) = analyzeSmart(
            context = context,
            engineMode = engineMode,
            fen = fen,
            sfDepth = 9,
            localDepth = 3,
            multiPv = 2,
            sfTimeoutMs = 2600L,
            localTimeoutMs = 750L
        ) ?: return@withContext MoveCheckVerdict(true, playedUci, null, 0)

        val bestUci = bestRes.bestMoveUci ?: bestRes.lines.firstOrNull()?.pvUci?.firstOrNull()
        val bestSan = bestRes.bestMoveSan ?: bestRes.lines.firstOrNull()?.pvSan?.firstOrNull()

        if (bestUci != null && (playedUci.equals(bestUci, true) ||
                (playedUci.length == 4 && bestUci.startsWith(playedUci, true)))
        ) {
            return@withContext MoveCheckVerdict(true, bestUci, bestSan, 0)
        }

        // Also accept MultiPV #2 if close to best
        val matchedLine = bestRes.lines.firstOrNull { line ->
            val first = line.pvUci.firstOrNull() ?: return@firstOrNull false
            playedUci.equals(first, true) || (playedUci.length == 4 && first.startsWith(playedUci, true))
        }
        val bestCp = scoreForTurnCp(bestRes.score, turn)
        if (matchedLine != null) {
            val loss = (bestCp - scoreForTurnCp(matchedLine.score, turn)).coerceAtLeast(0)
            if (loss <= 95) {
                return@withContext MoveCheckVerdict(true, bestUci, bestSan, loss)
            }
        }

        // Score the user's actual move quickly for honest fairness (avoid rejecting strong equivalents)
        val afterGame = ChessGame(fen)
        val applied = afterGame.moveUci(playedUci)
            ?: return@withContext MoveCheckVerdict(false, bestUci, bestSan, 999)
        if (afterGame.isCheckmate()) {
            return@withContext MoveCheckVerdict(true, playedUci, applied.san, 0)
        }
        val (_, afterRes) = analyzeSmart(
            context = context,
            engineMode = engineMode,
            fen = afterGame.toFen(),
            sfDepth = 7,
            localDepth = 2,
            multiPv = 1,
            sfTimeoutMs = 1800L,
            localTimeoutMs = 450L
        ) ?: return@withContext MoveCheckVerdict(false, bestUci, bestSan, 200)

        val playedCp = scoreForTurnCp(afterRes.score, turn)
        val loss = (bestCp - playedCp).coerceAtLeast(0)
        MoveCheckVerdict(
            accepted = loss <= 95,
            bestUci = bestUci,
            bestSan = bestSan,
            playedEvalLossCp = loss
        )
    }

    /**
     * Predicts up to [maxFullMoves] full moves (default 5 moves = 10 plies) ahead
     * from [startFen] using Stockfish 19 if installed, else strengthened LocalChessEngine.
     */
    suspend fun predictContinuation(
        context: Context,
        engineMode: String,
        startFen: String,
        maxFullMoves: Int = 5
    ): ContinuationForecast = withContext(Dispatchers.Default) {
        val maxPlies = (maxFullMoves * 2).coerceIn(2, 12)
        val steps = mutableListOf<PredictedMoveStep>()
        var cursorFen = startFen
        var engineLabel = "Local Kotlin Engine"
        var terminalEn: String? = null
        var terminalFa: String? = null

        val initialGame = runCatching { ChessGame(startFen) }.getOrNull()
        if (initialGame == null) {
            return@withContext ContinuationForecast(engineLabel, startFen, emptyList())
        }
        if (initialGame.isCheckmate()) {
            return@withContext ContinuationForecast(
                engineLabel,
                startFen,
                emptyList(),
                terminalNoteEn = "Checkmate!",
                terminalNoteFa = "کیش و مات!"
            )
        }
        if (initialGame.isGameOver()) {
            return@withContext ContinuationForecast(
                engineLabel,
                startFen,
                emptyList(),
                terminalNoteEn = "Game over (draw/stalemate).",
                terminalNoteFa = "پایان بازی (مساوی / پات)."
            )
        }

        val sfVariant = StockfishManager.resolveActiveVariant(context, engineMode)
        var guard = 0
        while (steps.size < maxPlies && guard < 12) {
            guard++
            val cursorGame = runCatching { ChessGame(cursorFen) }.getOrNull() ?: break
            if (cursorGame.isCheckmate()) {
                terminalEn = "Checkmate in ${steps.size} plies."
                terminalFa = "کیش و مات در ${steps.size} نیم‌حرکت."
                break
            }
            if (cursorGame.isGameOver()) {
                terminalEn = "Forced draw / stalemate."
                terminalFa = "تساوی / پات اجباری."
                break
            }

            val analyzed = analyzeSmart(
                context = context,
                engineMode = engineMode,
                fen = cursorFen,
                sfDepth = 10,
                localDepth = 3,
                multiPv = 1,
                sfTimeoutMs = 3000L,
                localTimeoutMs = 600L
            ) ?: break

            engineLabel = analyzed.first
            val res = analyzed.second
            val pv = res.lines.firstOrNull()?.pvUci
                ?: listOfNotNull(res.bestMoveUci)
            if (pv.isEmpty()) break

            val takeFromPv = if (sfVariant != null && engineLabel == sfVariant.displayName) pv.size else minOf(pv.size, 3)
            var addedAny = false
            for (uci in pv.take(takeFromPv)) {
                if (steps.size >= maxPlies) break
                val g = runCatching { ChessGame(cursorFen) }.getOrNull() ?: break
                val step = applyStep(
                    game = g,
                    uci = uci,
                    plyOffset = steps.size + 1,
                    score = res.score
                ) ?: break
                steps.add(step)
                cursorFen = step.fenAfter
                addedAny = true
                if (g.isCheckmate()) {
                    terminalEn = "Checkmate line!"
                    terminalFa = "خط منجر به کیش و مات!"
                    break
                }
                if (g.isGameOver()) {
                    terminalEn = "Draw / stalemate line."
                    terminalFa = "خط منجر به مساوی یا پات."
                    break
                }
            }
            if (!addedAny || terminalEn != null) break
        }

        ContinuationForecast(
            engineName = engineLabel,
            baseFen = startFen,
            steps = steps,
            terminalNoteEn = terminalEn,
            terminalNoteFa = terminalFa
        )
    }

    private fun applyStep(
        game: ChessGame,
        uci: String,
        plyOffset: Int,
        score: EngineScore?
    ): PredictedMoveStep? {
        val fenBefore = game.toFen()
        val moveNumber = game.fullmoveNumber
        val color = game.turn
        val applied = game.moveUci(uci) ?: return null
        val isCheck = game.inCheck(game.turn)
        return PredictedMoveStep(
            plyOffset = plyOffset,
            moveNumber = moveNumber,
            color = color,
            san = applied.san,
            uci = applied.move.uci,
            from = applied.move.fromSq,
            to = applied.move.toSq,
            fenBefore = fenBefore,
            fenAfter = applied.fenAfter,
            isCapture = applied.move.captured != null,
            isCheck = isCheck,
            isCastle = applied.move.isCastleKingSide || applied.move.isCastleQueenSide,
            isPromotion = applied.move.promotion != null,
            score = score
        )
    }

    private fun scoreForTurnCp(score: EngineScore, turn: PieceColor): Int {
        val sign = if (turn == PieceColor.WHITE) 1 else -1
        return when {
            score.mate != null -> {
                val m = score.mate
                val raw = if (m > 0) 20000 - m * 100 else -20000 - m * 100
                raw * sign
            }
            else -> (score.cp ?: 0) * sign
        }
    }
}
