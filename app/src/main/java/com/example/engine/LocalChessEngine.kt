package com.example.engine

import com.example.chess.ChessGame
import com.example.chess.ChessMove
import com.example.chess.fileOf
import com.example.chess.rankOf
import com.example.model.AnalysisResult
import com.example.model.EngineLine
import com.example.model.EngineScore
import com.example.model.PieceColor
import com.example.model.PieceType
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.math.abs

/**
 * Pure Kotlin local alpha-beta + quiescence search chess engine with tapered
 * piece-square tables, MVV-LVA move ordering, and MultiPV analysis.
 * Zero network calls, zero paid APIs, cooperative coroutine cancellation.
 */
object LocalChessEngine {
    private const val MATE_SCORE = 30000
    private const val INF = 40000

    private val PIECE_VAL = mapOf(
        PieceType.PAWN to 100,
        PieceType.KNIGHT to 320,
        PieceType.BISHOP to 330,
        PieceType.ROOK to 500,
        PieceType.QUEEN to 900,
        PieceType.KING to 20000
    )

    // White perspective piece-square tables (index 0 = a8 .. 63 = h1)
    private val PAWN_PST = intArrayOf(
         0,  0,  0,  0,  0,  0,  0,  0,
        50, 50, 50, 50, 50, 50, 50, 50,
        10, 10, 20, 30, 30, 20, 10, 10,
         5,  5, 10, 25, 25, 10,  5,  5,
         0,  0,  0, 20, 20,  0,  0,  0,
         5, -5,-10,  0,  0,-10, -5,  5,
         5, 10, 10,-20,-20, 10, 10,  5,
         0,  0,  0,  0,  0,  0,  0,  0
    )

    private val KNIGHT_PST = intArrayOf(
       -50,-40,-30,-30,-30,-30,-40,-50,
       -40,-20,  0,  0,  0,  0,-20,-40,
       -30,  0, 10, 15, 15, 10,  0,-30,
       -30,  5, 15, 20, 20, 15,  5,-30,
       -30,  0, 15, 20, 20, 15,  0,-30,
       -30,  5, 10, 15, 15, 10,  5,-30,
       -40,-20,  0,  5,  5,  0,-20,-40,
       -50,-40,-30,-30,-30,-30,-40,-50
    )

    private val BISHOP_PST = intArrayOf(
       -20,-10,-10,-10,-10,-10,-10,-20,
       -10,  0,  0,  0,  0,  0,  0,-10,
       -10,  0,  5, 10, 10,  5,  0,-10,
       -10,  5,  5, 10, 10,  5,  5,-10,
       -10,  0, 10, 10, 10, 10,  0,-10,
       -10, 10, 10, 10, 10, 10, 10,-10,
       -10,  5,  0,  0,  0,  0,  5,-10,
       -20,-10,-10,-10,-10,-10,-10,-20
    )

    private val ROOK_PST = intArrayOf(
         0,  0,  0,  0,  0,  0,  0,  0,
         5, 10, 10, 10, 10, 10, 10,  5,
        -5,  0,  0,  0,  0,  0,  0, -5,
        -5,  0,  0,  0,  0,  0,  0, -5,
        -5,  0,  0,  0,  0,  0,  0, -5,
        -5,  0,  0,  0,  0,  0,  0, -5,
        -5,  0,  0,  0,  0,  0,  0, -5,
         0,  0,  0,  5,  5,  0,  0,  0
    )

    private val QUEEN_PST = intArrayOf(
       -20,-10,-10, -5, -5,-10,-10,-20,
       -10,  0,  0,  0,  0,  0,  0,-10,
       -10,  0,  5,  5,  5,  5,  0,-10,
        -5,  0,  5,  5,  5,  5,  0, -5,
         0,  0,  5,  5,  5,  5,  0, -5,
       -10,  5,  5,  5,  5,  5,  0,-10,
       -10,  0,  5,  0,  0,  0,  0,-10,
       -20,-10,-10, -5, -5,-10,-10,-20
    )

    private val KING_MG_PST = intArrayOf(
       -30,-40,-40,-50,-50,-40,-40,-30,
       -30,-40,-40,-50,-50,-40,-40,-30,
       -30,-40,-40,-50,-50,-40,-40,-30,
       -30,-40,-40,-50,-50,-40,-40,-30,
       -20,-30,-30,-40,-40,-30,-30,-20,
       -10,-20,-20,-20,-20,-20,-20,-10,
        20, 20,  0,  0,  0,  0, 20, 20,
        20, 30, 10,  0,  0, 10, 30, 20
    )

    private val KING_EG_PST = intArrayOf(
       -50,-40,-30,-20,-20,-30,-40,-50,
       -30,-20,-10,  0,  0,-10,-20,-30,
       -30,-10, 20, 30, 30, 20,-10,-30,
       -30,-10, 30, 40, 40, 30,-10,-30,
       -30,-10, 30, 40, 40, 30,-10,-30,
       -30,-10, 20, 30, 30, 20,-10,-30,
       -30,-30,  0,  0,  0,  0,-30,-30,
       -50,-30,-30,-30,-30,-30,-30,-50
    )

    private fun mirrorIndex(idx: Int): Int {
        val f = idx % 8
        val r = idx / 8
        return (7 - r) * 8 + f
    }

    /** Returns evaluation from White's perspective in centipawns. */
    fun evaluateWhite(game: ChessGame): Int {
        var score = 0
        var nonPawnMaterial = 0
        var wBishops = 0
        var bBishops = 0

        for (i in 0..63) {
            val p = game.pieceAt(i) ?: continue
            if (p.type != PieceType.PAWN && p.type != PieceType.KING) {
                nonPawnMaterial += PIECE_VAL[p.type] ?: 0
            }
            if (p.type == PieceType.BISHOP) {
                if (p.color == PieceColor.WHITE) wBishops++ else bBishops++
            }
        }
        val isEndgame = nonPawnMaterial <= 2600

        for (i in 0..63) {
            val p = game.pieceAt(i) ?: continue
            val pstIdx = if (p.color == PieceColor.WHITE) i else mirrorIndex(i)
            val base = PIECE_VAL[p.type] ?: 0
            val bonus = when (p.type) {
                PieceType.PAWN -> PAWN_PST[pstIdx]
                PieceType.KNIGHT -> KNIGHT_PST[pstIdx]
                PieceType.BISHOP -> BISHOP_PST[pstIdx]
                PieceType.ROOK -> ROOK_PST[pstIdx]
                PieceType.QUEEN -> QUEEN_PST[pstIdx]
                PieceType.KING -> if (isEndgame) KING_EG_PST[pstIdx] else KING_MG_PST[pstIdx]
            }
            val total = base + bonus
            score += if (p.color == PieceColor.WHITE) total else -total
        }
        if (wBishops >= 2) score += 30
        if (bBishops >= 2) score -= 30
        return score
    }

    private fun scoreOrder(m: ChessMove): Int {
        var s = 0
        if (m.captured != null) {
            s += 1000 + (PIECE_VAL[m.captured] ?: 0) * 10 - (PIECE_VAL[m.piece] ?: 0)
        }
        if (m.promotion != null) {
            s += 900 + (PIECE_VAL[m.promotion] ?: 0)
        }
        if (m.isCastleKingSide || m.isCastleQueenSide) s += 60
        // Slight center bonus for quiet ordering
        val f = fileOf(m.to)
        val r = rankOf(m.to)
        if (f in 2..5 && r in 2..5) s += 12
        return s
    }

    private class SearchContext(val deadlineMs: Long, var nodes: Long = 0L, var aborted: Boolean = false)

    private fun rawToEngineScore(raw: Int, sideToMove: PieceColor): EngineScore {
        val whiteRaw = if (sideToMove == PieceColor.WHITE) raw else -raw
        if (abs(whiteRaw) > MATE_SCORE - 200) {
            val pliesToMate = MATE_SCORE - abs(whiteRaw)
            val fullMoves = ((pliesToMate + 1) / 2).coerceAtLeast(1)
            return EngineScore(cp = null, mate = if (whiteRaw > 0) fullMoves else -fullMoves)
        }
        return EngineScore(cp = whiteRaw, mate = null)
    }

    private fun quiesce(game: ChessGame, alphaInit: Int, beta: Int, qDepth: Int, ctx: SearchContext): Int {
        ctx.nodes++
        if (ctx.nodes and 1023L == 0L && System.currentTimeMillis() > ctx.deadlineMs) {
            ctx.aborted = true
            return 0
        }
        val sign = if (game.turn == PieceColor.WHITE) 1 else -1
        val standPat = evaluateWhite(game) * sign
        if (standPat >= beta) return beta
        var alpha = if (standPat > alphaInit) standPat else alphaInit
        if (qDepth <= 0) return standPat

        val captures = game.legalMoves(capturesOnly = true).sortedByDescending { scoreOrder(it) }
        for (m in captures) {
            game.makeMoveInternal(m)
            val score = -quiesce(game, -beta, -alpha, qDepth - 1, ctx)
            game.unmakeMoveInternal()
            if (ctx.aborted) return 0
            if (score >= beta) return beta
            if (score > alpha) alpha = score
        }
        return alpha
    }

    private fun negamax(
        game: ChessGame,
        depth: Int,
        ply: Int,
        alphaInit: Int,
        beta: Int,
        ctx: SearchContext,
        pvOut: MutableList<ChessMove>? = null
    ): Int {
        ctx.nodes++
        if (ctx.nodes and 1023L == 0L && System.currentTimeMillis() > ctx.deadlineMs) {
            ctx.aborted = true
            return 0
        }

        if (game.isFiftyMoveRule() || game.isThreefoldRepetition() || game.isInsufficientMaterial()) {
            return 0
        }

        val legal = game.legalMoves()
        if (legal.isEmpty()) {
            return if (game.inCheck(game.turn)) -MATE_SCORE + ply else 0
        }

        if (depth <= 0) {
            return quiesce(game, alphaInit, beta, 2, ctx)
        }

        val ordered = legal.sortedByDescending { scoreOrder(it) }
        var alpha = alphaInit
        var bestScore = -INF
        var bestPv: List<ChessMove> = emptyList()

        for (m in ordered) {
            val childPv = if (pvOut != null && depth <= 3) mutableListOf<ChessMove>() else null
            game.makeMoveInternal(m)
            val score = -negamax(game, depth - 1, ply + 1, -beta, -alpha, ctx, childPv)
            game.unmakeMoveInternal()
            if (ctx.aborted) return 0

            if (score > bestScore) {
                bestScore = score
                if (pvOut != null) {
                    bestPv = buildList {
                        add(m)
                        if (childPv != null) addAll(childPv)
                    }
                }
            }
            if (score > alpha) alpha = score
            if (alpha >= beta) break
        }
        if (pvOut != null) {
            pvOut.clear()
            pvOut.addAll(bestPv)
        }
        return bestScore
    }

    private fun formatPvSan(fen: String, pvMoves: List<ChessMove>): List<String> {
        val g = ChessGame(fen)
        val out = mutableListOf<String>()
        for (m in pvMoves) {
            val applied = g.move(m.fromSq, m.toSq, m.promotion) ?: break
            out.add(applied.san)
        }
        return out
    }

    /**
     * Analyzes a position with bounded depth & watchdog timeout, returning up to `multiPv`
     * ranked principal variations with honest White-perspective scores.
     */
    suspend fun analyzePosition(
        fen: String,
        requestedDepth: Int = 3,
        multiPv: Int = 2,
        timeoutMs: Long = 3500L
    ): AnalysisResult {
        val startMs = System.currentTimeMillis()
        val safeDepth = requestedDepth.coerceIn(1, 4)
        val safeMultiPv = multiPv.coerceIn(1, 3)
        val game = ChessGame(fen)
        val turn = game.turn
        val legal = game.legalMoves()

        if (legal.isEmpty()) {
            val termScore = if (game.inCheck(turn)) {
                EngineScore(cp = null, mate = 0)
            } else {
                EngineScore(cp = 0, mate = null)
            }
            return AnalysisResult(
                fen = fen,
                requestedDepth = safeDepth,
                achievedDepth = 0,
                stoppedEarly = false,
                score = termScore,
                lines = emptyList(),
                durationMs = System.currentTimeMillis() - startMs
            )
        }

        val ctx = SearchContext(deadlineMs = startMs + timeoutMs.coerceAtLeast(300L))
        var completedDepth = 0
        var lastLines: List<EngineLine> = emptyList()

        for (d in 1..safeDepth) {
            currentCoroutineContext().ensureActive()
            val scoredMoves = mutableListOf<Triple<ChessMove, Int, List<ChessMove>>>()
            val ordered = legal.sortedByDescending { scoreOrder(it) }

            for (m in ordered) {
                if (ctx.aborted) break
                val childPv = mutableListOf<ChessMove>()
                game.makeMoveInternal(m)
                val sc = -negamax(game, d - 1, 1, -INF, INF, ctx, childPv)
                game.unmakeMoveInternal()
                if (ctx.aborted) break
                scoredMoves.add(Triple(m, sc, listOf(m) + childPv))
            }

            if (ctx.aborted || scoredMoves.isEmpty()) break

            scoredMoves.sortByDescending { it.second }
            val top = scoredMoves.take(safeMultiPv)
            val elapsed = System.currentTimeMillis() - startMs
            lastLines = top.mapIndexed { idx, (_, sc, pv) ->
                EngineLine(
                    multipv = idx + 1,
                    depth = d,
                    score = rawToEngineScore(sc, turn),
                    nodes = ctx.nodes,
                    timeMs = elapsed,
                    pvUci = pv.map { it.uci },
                    pvSan = formatPvSan(fen, pv)
                )
            }
            completedDepth = d
            // Short-circuit if forced mate found at top
            if (top.first().second > MATE_SCORE - 10) break
        }

        val topLine = lastLines.firstOrNull()
        return AnalysisResult(
            fen = fen,
            requestedDepth = safeDepth,
            achievedDepth = completedDepth,
            stoppedEarly = completedDepth < safeDepth,
            bestMoveUci = topLine?.pvUci?.firstOrNull(),
            bestMoveSan = topLine?.pvSan?.firstOrNull(),
            score = topLine?.score ?: rawToEngineScore(evaluateWhite(game) * if (turn == PieceColor.WHITE) 1 else -1, turn),
            lines = lastLines,
            analyzedAt = System.currentTimeMillis(),
            durationMs = System.currentTimeMillis() - startMs
        )
    }
}
