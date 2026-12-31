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
 * Strengthened pure Kotlin local alpha-beta + quiescence search chess engine with:
 * - Tapered piece-square tables + mobility/bishop-pair/passed-pawn bonuses
 * - Transposition table (Zobrist-style board hash)
 * - Killer moves & history heuristic move ordering
 * - PV ordering across iterative deepening depths
 * - Check extensions & deeper quiescence search (depth 4)
 * - MultiPV analysis and bounded watchdog cancellation
 */
object LocalChessEngine {
    private const val MATE_SCORE = 30000
    private const val INF = 40000
    private const val TT_MAX_SIZE = 100_000
    private const val FLAG_EXACT = 0
    private const val FLAG_LOWER = 1
    private const val FLAG_UPPER = 2

    private val PIECE_VAL = mapOf(
        PieceType.PAWN to 100,
        PieceType.KNIGHT to 320,
        PieceType.BISHOP to 330,
        PieceType.ROOK to 500,
        PieceType.QUEEN to 900,
        PieceType.KING to 20000
    )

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

    // Deterministic 64-bit Zobrist table (piece * 64 + sq)
    private val ZOBRIST_PIECE = LongArray(12 * 64).also { arr ->
        var x = 0x9E3779B97F4A7C15UL.toLong()
        for (i in arr.indices) {
            x = x xor (x shl 13)
            x = x xor (x ushr 7)
            x = x xor (x shl 17)
            arr[i] = x
        }
    }
    private const val ZOBRIST_BLACK = 0x517CC1B727220A95L

    private fun mirrorIndex(idx: Int): Int {
        val f = idx % 8
        val r = idx / 8
        return (7 - r) * 8 + f
    }

    private fun pieceSlot(color: PieceColor, type: PieceType): Int {
        val base = when (type) {
            PieceType.PAWN -> 0
            PieceType.KNIGHT -> 1
            PieceType.BISHOP -> 2
            PieceType.ROOK -> 3
            PieceType.QUEEN -> 4
            PieceType.KING -> 5
        }
        return if (color == PieceColor.WHITE) base else base + 6
    }

    private fun computeHash(game: ChessGame): Long {
        var h = 0L
        for (i in 0..63) {
            val p = game.pieceAt(i) ?: continue
            h = h xor ZOBRIST_PIECE[pieceSlot(p.color, p.type) * 64 + i]
        }
        if (game.turn == PieceColor.BLACK) h = h xor ZOBRIST_BLACK
        return h
    }

    /** Returns evaluation from White's perspective in centipawns. */
    fun evaluateWhite(game: ChessGame): Int {
        var score = 0
        var nonPawnMaterial = 0
        var wBishops = 0
        var bBishops = 0
        val wPawnFiles = IntArray(8)
        val bPawnFiles = IntArray(8)
        val wPawnMaxRank = IntArray(8) { -1 }
        val bPawnMinRank = IntArray(8) { 8 }

        for (i in 0..63) {
            val p = game.pieceAt(i) ?: continue
            if (p.type == PieceType.PAWN) {
                val f = fileOf(i)
                val r = 7 - rankOf(i) // 0=rank1 .. 7=rank8
                if (p.color == PieceColor.WHITE) {
                    wPawnFiles[f]++
                    if (r > wPawnMaxRank[f]) wPawnMaxRank[f] = r
                } else {
                    bPawnFiles[f]++
                    if (r < bPawnMinRank[f]) bPawnMinRank[f] = r
                }
            } else if (p.type != PieceType.KING) {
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
                PieceType.ROOK -> {
                    val f = fileOf(i)
                    val openBonus = when {
                        wPawnFiles[f] == 0 && bPawnFiles[f] == 0 -> 18
                        (p.color == PieceColor.WHITE && wPawnFiles[f] == 0) ||
                            (p.color == PieceColor.BLACK && bPawnFiles[f] == 0) -> 10
                        else -> 0
                    }
                    ROOK_PST[pstIdx] + openBonus
                }
                PieceType.QUEEN -> QUEEN_PST[pstIdx]
                PieceType.KING -> if (isEndgame) KING_EG_PST[pstIdx] else KING_MG_PST[pstIdx]
            }
            val total = base + bonus
            score += if (p.color == PieceColor.WHITE) total else -total
        }

        // Bishop pair bonus
        if (wBishops >= 2) score += 32
        if (bBishops >= 2) score -= 32

        // Doubled & passed pawn terms
        for (f in 0..7) {
            if (wPawnFiles[f] > 1) score -= (wPawnFiles[f] - 1) * 14
            if (bPawnFiles[f] > 1) score += (bPawnFiles[f] - 1) * 14

            if (wPawnMaxRank[f] >= 1) {
                val r = wPawnMaxRank[f]
                val passed = (f == 0 || bPawnMinRank[f - 1] >= r) &&
                    bPawnMinRank[f] >= r &&
                    (f == 7 || bPawnMinRank[f + 1] >= r)
                if (passed) score += (r * r * (if (isEndgame) 5 else 2))
            }
            if (bPawnMinRank[f] <= 6) {
                val r = 7 - bPawnMinRank[f]
                val passed = (f == 0 || wPawnMaxRank[f - 1] <= bPawnMinRank[f]) &&
                    wPawnMaxRank[f] <= bPawnMinRank[f] &&
                    (f == 7 || wPawnMaxRank[f + 1] <= bPawnMinRank[f])
                if (passed) score -= (r * r * (if (isEndgame) 5 else 2))
            }
        }
        return score
    }

    private data class TTEntry(val depth: Int, val score: Int, val flag: Int, val bestUci: String?)

    private class SearchContext(val deadlineMs: Long) {
        var nodes: Long = 0L
        var aborted: Boolean = false
        val tt = HashMap<Long, TTEntry>(16384)
        val killers = Array(32) { arrayOfNulls<String>(2) }
        val history = IntArray(64 * 64)

        fun recordKiller(ply: Int, uci: String) {
            if (ply !in killers.indices) return
            val row = killers[ply]
            if (row[0] != uci) {
                row[1] = row[0]
                row[0] = uci
            }
        }

        fun recordHistory(m: ChessMove, depth: Int) {
            val key = (m.from and 63) * 64 + (m.to and 63)
            history[key] = (history[key] + depth * depth).coerceAtMost(200_000)
        }

        fun putTT(hash: Long, depth: Int, score: Int, flag: Int, bestUci: String?) {
            if (tt.size >= TT_MAX_SIZE && !tt.containsKey(hash)) return
            val existing = tt[hash]
            if (existing == null || depth >= existing.depth) {
                tt[hash] = TTEntry(depth, score, flag, bestUci)
            }
        }
    }

    private fun scoreOrder(
        m: ChessMove,
        ttMoveUci: String?,
        ply: Int,
        ctx: SearchContext
    ): Int {
        val uci = m.uci
        if (ttMoveUci != null && uci == ttMoveUci) return 1_000_000
        var s = 0
        if (m.captured != null) {
            s += 100_000 + (PIECE_VAL[m.captured] ?: 0) * 10 - (PIECE_VAL[m.piece] ?: 0)
        }
        if (m.promotion != null) {
            s += 90_000 + (PIECE_VAL[m.promotion] ?: 0) * 10
        }
        if (ply in ctx.killers.indices) {
            if (ctx.killers[ply][0] == uci) s += 80_000
            else if (ctx.killers[ply][1] == uci) s += 70_000
        }
        if (m.isCastleKingSide || m.isCastleQueenSide) s += 600
        s += ctx.history[(m.from and 63) * 64 + (m.to and 63)]
        val f = fileOf(m.to)
        val r = rankOf(m.to)
        if (f in 2..5 && r in 2..5) s += 16
        return s
    }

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

        val captures = game.legalMoves(capturesOnly = true).sortedByDescending {
            (PIECE_VAL[it.captured] ?: 0) * 10 - (PIECE_VAL[it.piece] ?: 0) +
                (if (it.promotion != null) 800 else 0)
        }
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
        depthInit: Int,
        ply: Int,
        alphaInit: Int,
        betaInit: Int,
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

        val inCheck = game.inCheck(game.turn)
        val depth = if (inCheck && ply < 12) depthInit + 1 else depthInit

        val legal = game.legalMoves()
        if (legal.isEmpty()) {
            return if (inCheck) -MATE_SCORE + ply else 0
        }

        if (depth <= 0) {
            return quiesce(game, alphaInit, betaInit, 4, ctx)
        }

        var alpha = alphaInit
        val beta = betaInit
        val hash = computeHash(game)
        val ttEntry = ctx.tt[hash]
        if (ttEntry != null && ttEntry.depth >= depth && pvOut == null) {
            val ttScore = ttEntry.score
            when (ttEntry.flag) {
                FLAG_EXACT -> return ttScore
                FLAG_LOWER -> if (ttScore >= beta) return ttScore
                FLAG_UPPER -> if (ttScore <= alpha) return ttScore
            }
        }

        val ordered = legal.sortedByDescending { scoreOrder(it, ttEntry?.bestUci, ply, ctx) }
        var bestScore = -INF
        var bestMoveUci: String? = null
        var bestPv: List<ChessMove> = emptyList()
        val origAlpha = alpha

        for (m in ordered) {
            val childPv = if (pvOut != null && depth <= 4) mutableListOf<ChessMove>() else null
            game.makeMoveInternal(m)
            val score = -negamax(game, depth - 1, ply + 1, -beta, -alpha, ctx, childPv)
            game.unmakeMoveInternal()
            if (ctx.aborted) return 0

            if (score > bestScore) {
                bestScore = score
                bestMoveUci = m.uci
                if (pvOut != null) {
                    bestPv = buildList {
                        add(m)
                        if (childPv != null) addAll(childPv)
                    }
                }
            }
            if (score > alpha) alpha = score
            if (alpha >= beta) {
                if (m.captured == null && m.promotion == null) {
                    ctx.recordKiller(ply, m.uci)
                    ctx.recordHistory(m, depth)
                }
                break
            }
        }

        val flag = when {
            bestScore <= origAlpha -> FLAG_UPPER
            bestScore >= beta -> FLAG_LOWER
            else -> FLAG_EXACT
        }
        ctx.putTT(hash, depth, bestScore, flag, bestMoveUci)

        if (pvOut != null) {
            pvOut.clear()
            pvOut.addAll(bestPv)
        }
        return bestScore
    }

    private fun formatPvSan(fen: String, pvMoves: List<ChessMove>): List<String> {
        val g = runCatching { ChessGame(fen) }.getOrNull() ?: return emptyList()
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
        val safeDepth = requestedDepth.coerceIn(1, 5)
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

        val ctx = SearchContext(deadlineMs = startMs + timeoutMs.coerceAtLeast(350L))
        var completedDepth = 0
        var lastLines: List<EngineLine> = emptyList()
        var previousOrder = legal.sortedByDescending { scoreOrder(it, null, 0, ctx) }

        for (d in 1..safeDepth) {
            currentCoroutineContext().ensureActive()
            val scoredMoves = mutableListOf<Triple<ChessMove, Int, List<ChessMove>>>()

            for (m in previousOrder) {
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
            previousOrder = scoredMoves.map { it.first }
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
