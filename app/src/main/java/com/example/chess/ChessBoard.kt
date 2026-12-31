package com.example.chess

import com.example.model.PieceColor
import com.example.model.PieceType
import kotlin.math.abs

data class ChessPiece(
    val color: PieceColor,
    val type: PieceType
) {
    fun fenChar(): Char = if (color == PieceColor.WHITE) type.code.uppercaseChar() else type.code

    companion object {
        fun fromFenChar(ch: Char): ChessPiece? {
            val type = PieceType.fromCode(ch) ?: return null
            val color = if (ch.isUpperCase()) PieceColor.WHITE else PieceColor.BLACK
            return ChessPiece(color, type)
        }
    }
}

data class ChessMove(
    val from: Int, // 0..63 where 0 = a8, 7 = h8, 56 = a1, 63 = h1
    val to: Int,
    val piece: PieceType,
    val color: PieceColor,
    val captured: PieceType? = null,
    val promotion: PieceType? = null,
    val isCastleKingSide: Boolean = false,
    val isCastleQueenSide: Boolean = false,
    val isEnPassant: Boolean = false
) {
    val fromSq: String get() = indexToSquare(from)
    val toSq: String get() = indexToSquare(to)
    val uci: String
        get() = buildString {
            append(indexToSquare(from))
            append(indexToSquare(to))
            if (promotion != null) append(promotion.code)
        }
}

data class UndoEntry(
    val move: ChessMove,
    val capturedPiece: ChessPiece?,
    val castlingRights: Int,
    val enPassantSquare: Int,
    val halfmoveClock: Int,
    val fullmoveNumber: Int,
    val epCapturedIndex: Int,
    val posKey: String
)

data class AppliedMove(
    val move: ChessMove,
    val san: String,
    val fenBefore: String,
    val fenAfter: String
)

fun squareToIndex(sq: String): Int {
    if (sq.length != 2) return -1
    val file = sq[0].lowercaseChar() - 'a'
    val rank = sq[1] - '1'
    if (file !in 0..7 || rank !in 0..7) return -1
    return (7 - rank) * 8 + file
}

fun indexToSquare(idx: Int): String {
    if (idx !in 0..63) return ""
    val file = idx % 8
    val rank = 7 - (idx / 8)
    return "${('a' + file)}${rank + 1}"
}

fun fileOf(idx: Int): Int = idx % 8
fun rankOf(idx: Int): Int = 7 - (idx / 8) // 0 for rank 1, 7 for rank 8
fun indexOf(file: Int, rank: Int): Int = (7 - rank) * 8 + file

const val START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

/**
 * Pure Kotlin chess rules engine — single source of truth for legality, castling,
 * en passant, promotions, SAN/UCI parsing & formatting, PGN parsing, and terminal states.
 * Index layout: 0 = a8, 7 = h8, 56 = a1, 63 = h1.
 */
class ChessGame(fen: String = START_FEN) {
    private val squares = arrayOfNulls<ChessPiece>(64)
    var turn: PieceColor = PieceColor.WHITE
        private set
    // Bits: 1 = WK, 2 = WQ, 4 = BK, 8 = BQ
    var castlingRights: Int = 0b1111
        private set
    var enPassantSquare: Int = -1
        private set
    var halfmoveClock: Int = 0
        private set
    var fullmoveNumber: Int = 1
        private set

    private val undoStack = mutableListOf<UndoEntry>()
    private val positionCounts = mutableMapOf<String, Int>()
    private val sanHistory = mutableListOf<String>()
    private val moveHistory = mutableListOf<ChessMove>()

    init {
        loadFen(fen)
    }

    fun copy(): ChessGame {
        val g = ChessGame(toFen())
        g.positionCounts.clear()
        g.positionCounts.putAll(positionCounts)
        return g
    }

    fun loadFen(fen: String): Boolean {
        val parts = fen.trim().split(Regex("\\s+"))
        if (parts.isEmpty()) return false
        squares.fill(null)
        undoStack.clear()
        positionCounts.clear()
        sanHistory.clear()
        moveHistory.clear()

        val rows = parts[0].split('/')
        if (rows.size != 8) return false
        for (r in 0..7) {
            var f = 0
            for (ch in rows[r]) {
                if (ch.isDigit()) {
                    f += ch - '0'
                } else {
                    val piece = ChessPiece.fromFenChar(ch) ?: return false
                    if (f !in 0..7) return false
                    squares[r * 8 + f] = piece
                    f++
                }
            }
            if (f != 8) return false
        }

        turn = if (parts.getOrNull(1) == "b") PieceColor.BLACK else PieceColor.WHITE
        castlingRights = 0
        val castleStr = parts.getOrNull(2) ?: "-"
        if ('K' in castleStr) castlingRights = castlingRights or 1
        if ('Q' in castleStr) castlingRights = castlingRights or 2
        if ('k' in castleStr) castlingRights = castlingRights or 4
        if ('q' in castleStr) castlingRights = castlingRights or 8

        val epStr = parts.getOrNull(3) ?: "-"
        enPassantSquare = if (epStr == "-") -1 else squareToIndex(epStr)
        halfmoveClock = parts.getOrNull(4)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        fullmoveNumber = parts.getOrNull(5)?.toIntOrNull()?.coerceAtLeast(1) ?: 1

        val key = positionKey()
        positionCounts[key] = 1
        return true
    }

    fun pieceAt(idx: Int): ChessPiece? = if (idx in 0..63) squares[idx] else null
    fun pieceAt(sq: String): ChessPiece? = pieceAt(squareToIndex(sq))

    fun getBoardMap(): Map<String, ChessPiece> {
        val map = HashMap<String, ChessPiece>(32)
        for (i in 0..63) {
            val p = squares[i]
            if (p != null) map[indexToSquare(i)] = p
        }
        return map
    }

    fun getSanHistory(): List<String> = sanHistory.toList()
    fun getMoveHistory(): List<ChessMove> = moveHistory.toList()

    fun toFen(): String = buildString {
        for (r in 0..7) {
            var empty = 0
            for (f in 0..7) {
                val p = squares[r * 8 + f]
                if (p == null) {
                    empty++
                } else {
                    if (empty > 0) {
                        append(empty)
                        empty = 0
                    }
                    append(p.fenChar())
                }
            }
            if (empty > 0) append(empty)
            if (r < 7) append('/')
        }
        append(' ')
        append(turn.code)
        append(' ')
        if (castlingRights == 0) {
            append('-')
        } else {
            if ((castlingRights and 1) != 0) append('K')
            if ((castlingRights and 2) != 0) append('Q')
            if ((castlingRights and 4) != 0) append('k')
            if ((castlingRights and 8) != 0) append('q')
        }
        append(' ')
        append(if (enPassantSquare >= 0) indexToSquare(enPassantSquare) else "-")
        append(' ')
        append(halfmoveClock)
        append(' ')
        append(fullmoveNumber)
    }

    fun positionKey(): String {
        val sb = StringBuilder(80)
        for (i in 0..63) {
            sb.append(squares[i]?.fenChar() ?: '.')
        }
        sb.append(turn.code)
        sb.append(castlingRights)
        sb.append(enPassantSquare)
        return sb.toString()
    }

    fun findKing(color: PieceColor): Int {
        for (i in 0..63) {
            val p = squares[i]
            if (p != null && p.color == color && p.type == PieceType.KING) return i
        }
        return -1
    }

    fun isAttacked(targetIdx: Int, byColor: PieceColor): Boolean {
        val tf = fileOf(targetIdx)
        val tr = rankOf(targetIdx)

        // Pawn attacks
        val pawnSourceRank = if (byColor == PieceColor.WHITE) tr - 1 else tr + 1
        if (pawnSourceRank in 0..7) {
            for (df in intArrayOf(-1, 1)) {
                val pf = tf + df
                if (pf in 0..7) {
                    val p = squares[indexOf(pf, pawnSourceRank)]
                    if (p != null && p.color == byColor && p.type == PieceType.PAWN) return true
                }
            }
        }

        // Knight attacks
        for (d in KNIGHT_DELTAS) {
            val nf = tf + d[0]
            val nr = tr + d[1]
            if (nf in 0..7 && nr in 0..7) {
                val p = squares[indexOf(nf, nr)]
                if (p != null && p.color == byColor && p.type == PieceType.KNIGHT) return true
            }
        }

        // King attacks
        for (df in -1..1) {
            for (dr in -1..1) {
                if (df == 0 && dr == 0) continue
                val kf = tf + df
                val kr = tr + dr
                if (kf in 0..7 && kr in 0..7) {
                    val p = squares[indexOf(kf, kr)]
                    if (p != null && p.color == byColor && p.type == PieceType.KING) return true
                }
            }
        }

        // Orthogonal rays (rook/queen)
        for (d in ROOK_DIRS) {
            var f = tf + d[0]
            var r = tr + d[1]
            while (f in 0..7 && r in 0..7) {
                val p = squares[indexOf(f, r)]
                if (p != null) {
                    if (p.color == byColor && (p.type == PieceType.ROOK || p.type == PieceType.QUEEN)) return true
                    break
                }
                f += d[0]
                r += d[1]
            }
        }

        // Diagonal rays (bishop/queen)
        for (d in BISHOP_DIRS) {
            var f = tf + d[0]
            var r = tr + d[1]
            while (f in 0..7 && r in 0..7) {
                val p = squares[indexOf(f, r)]
                if (p != null) {
                    if (p.color == byColor && (p.type == PieceType.BISHOP || p.type == PieceType.QUEEN)) return true
                    break
                }
                f += d[0]
                r += d[1]
            }
        }

        return false
    }

    fun inCheck(color: PieceColor = turn): Boolean {
        val k = findKing(color)
        if (k < 0) return false
        return isAttacked(k, color.opposite())
    }

    fun generatePseudoLegalMoves(capturesOnly: Boolean = false): List<ChessMove> {
        val moves = ArrayList<ChessMove>(40)
        val us = turn
        val them = us.opposite()

        for (idx in 0..63) {
            val p = squares[idx] ?: continue
            if (p.color != us) continue
            val f = fileOf(idx)
            val r = rankOf(idx)

            when (p.type) {
                PieceType.PAWN -> {
                    val dir = if (us == PieceColor.WHITE) 1 else -1
                    val startRank = if (us == PieceColor.WHITE) 1 else 6
                    val promoRank = if (us == PieceColor.WHITE) 7 else 0
                    val r1 = r + dir
                    if (r1 in 0..7) {
                        val fwd1 = indexOf(f, r1)
                        if (squares[fwd1] == null) {
                            if (r1 == promoRank) {
                                for (promo in PROMO_TYPES) {
                                    moves.add(ChessMove(idx, fwd1, PieceType.PAWN, us, promotion = promo))
                                }
                            } else if (!capturesOnly) {
                                moves.add(ChessMove(idx, fwd1, PieceType.PAWN, us))
                                if (r == startRank) {
                                    val r2 = r + 2 * dir
                                    val fwd2 = indexOf(f, r2)
                                    if (squares[fwd2] == null) {
                                        moves.add(ChessMove(idx, fwd2, PieceType.PAWN, us))
                                    }
                                }
                            }
                        }
                        for (df in intArrayOf(-1, 1)) {
                            val cf = f + df
                            if (cf !in 0..7) continue
                            val capIdx = indexOf(cf, r1)
                            val target = squares[capIdx]
                            if (target != null && target.color == them) {
                                if (r1 == promoRank) {
                                    for (promo in PROMO_TYPES) {
                                        moves.add(ChessMove(idx, capIdx, PieceType.PAWN, us, captured = target.type, promotion = promo))
                                    }
                                } else {
                                    moves.add(ChessMove(idx, capIdx, PieceType.PAWN, us, captured = target.type))
                                }
                            } else if (capIdx == enPassantSquare && target == null) {
                                moves.add(ChessMove(idx, capIdx, PieceType.PAWN, us, captured = PieceType.PAWN, isEnPassant = true))
                            }
                        }
                    }
                }

                PieceType.KNIGHT -> {
                    for (d in KNIGHT_DELTAS) {
                        val nf = f + d[0]
                        val nr = r + d[1]
                        if (nf !in 0..7 || nr !in 0..7) continue
                        val to = indexOf(nf, nr)
                        val target = squares[to]
                        if (target == null) {
                            if (!capturesOnly) moves.add(ChessMove(idx, to, PieceType.KNIGHT, us))
                        } else if (target.color == them) {
                            moves.add(ChessMove(idx, to, PieceType.KNIGHT, us, captured = target.type))
                        }
                    }
                }

                PieceType.BISHOP -> addSlidingMoves(idx, f, r, us, them, PieceType.BISHOP, BISHOP_DIRS, capturesOnly, moves)
                PieceType.ROOK -> addSlidingMoves(idx, f, r, us, them, PieceType.ROOK, ROOK_DIRS, capturesOnly, moves)
                PieceType.QUEEN -> {
                    addSlidingMoves(idx, f, r, us, them, PieceType.QUEEN, BISHOP_DIRS, capturesOnly, moves)
                    addSlidingMoves(idx, f, r, us, them, PieceType.QUEEN, ROOK_DIRS, capturesOnly, moves)
                }

                PieceType.KING -> {
                    for (df in -1..1) {
                        for (dr in -1..1) {
                            if (df == 0 && dr == 0) continue
                            val nf = f + df
                            val nr = r + dr
                            if (nf !in 0..7 || nr !in 0..7) continue
                            val to = indexOf(nf, nr)
                            val target = squares[to]
                            if (target == null) {
                                if (!capturesOnly) moves.add(ChessMove(idx, to, PieceType.KING, us))
                            } else if (target.color == them) {
                                moves.add(ChessMove(idx, to, PieceType.KING, us, captured = target.type))
                            }
                        }
                    }
                    if (!capturesOnly) {
                        if (us == PieceColor.WHITE && idx == 60) {
                            if ((castlingRights and 1) != 0 && squares[61] == null && squares[62] == null &&
                                squares[63]?.color == PieceColor.WHITE && squares[63]?.type == PieceType.ROOK &&
                                !isAttacked(60, them) && !isAttacked(61, them) && !isAttacked(62, them)
                            ) {
                                moves.add(ChessMove(60, 62, PieceType.KING, us, isCastleKingSide = true))
                            }
                            if ((castlingRights and 2) != 0 && squares[59] == null && squares[58] == null && squares[57] == null &&
                                squares[56]?.color == PieceColor.WHITE && squares[56]?.type == PieceType.ROOK &&
                                !isAttacked(60, them) && !isAttacked(59, them) && !isAttacked(58, them)
                            ) {
                                moves.add(ChessMove(60, 58, PieceType.KING, us, isCastleQueenSide = true))
                            }
                        } else if (us == PieceColor.BLACK && idx == 4) {
                            if ((castlingRights and 4) != 0 && squares[5] == null && squares[6] == null &&
                                squares[7]?.color == PieceColor.BLACK && squares[7]?.type == PieceType.ROOK &&
                                !isAttacked(4, them) && !isAttacked(5, them) && !isAttacked(6, them)
                            ) {
                                moves.add(ChessMove(4, 6, PieceType.KING, us, isCastleKingSide = true))
                            }
                            if ((castlingRights and 8) != 0 && squares[3] == null && squares[2] == null && squares[1] == null &&
                                squares[0]?.color == PieceColor.BLACK && squares[0]?.type == PieceType.ROOK &&
                                !isAttacked(4, them) && !isAttacked(3, them) && !isAttacked(2, them)
                            ) {
                                moves.add(ChessMove(4, 2, PieceType.KING, us, isCastleQueenSide = true))
                            }
                        }
                    }
                }
            }
        }
        return moves
    }

    private fun addSlidingMoves(
        idx: Int,
        f0: Int,
        r0: Int,
        us: PieceColor,
        them: PieceColor,
        type: PieceType,
        dirs: Array<IntArray>,
        capturesOnly: Boolean,
        out: MutableList<ChessMove>
    ) {
        for (d in dirs) {
            var f = f0 + d[0]
            var r = r0 + d[1]
            while (f in 0..7 && r in 0..7) {
                val to = indexOf(f, r)
                val target = squares[to]
                if (target == null) {
                    if (!capturesOnly) out.add(ChessMove(idx, to, type, us))
                } else {
                    if (target.color == them) {
                        out.add(ChessMove(idx, to, type, us, captured = target.type))
                    }
                    break
                }
                f += d[0]
                r += d[1]
            }
        }
    }

    fun legalMoves(capturesOnly: Boolean = false): List<ChessMove> {
        val us = turn
        val pseudo = generatePseudoLegalMoves(capturesOnly)
        val legal = ArrayList<ChessMove>(pseudo.size)
        for (m in pseudo) {
            makeMoveInternal(m, recordHistory = false)
            if (!inCheck(us)) {
                legal.add(m)
            }
            unmakeMoveInternal(recordHistory = false)
        }
        return legal
    }

    fun legalMovesFrom(square: String): List<ChessMove> {
        val idx = squareToIndex(square)
        if (idx < 0) return emptyList()
        return legalMoves().filter { it.from == idx }
    }

    fun makeMoveInternal(m: ChessMove, recordHistory: Boolean = false) {
        val capturedPiece = if (m.isEnPassant) {
            val epIdx = if (m.color == PieceColor.WHITE) m.to + 8 else m.to - 8
            squares[epIdx]
        } else {
            squares[m.to]
        }
        val epCapturedIndex = if (m.isEnPassant) {
            if (m.color == PieceColor.WHITE) m.to + 8 else m.to - 8
        } else -1

        val prevCastle = castlingRights
        val prevEp = enPassantSquare
        val prevHalf = halfmoveClock
        val prevFull = fullmoveNumber

        val movingPiece = squares[m.from]!!
        squares[m.from] = null
        if (m.isEnPassant && epCapturedIndex >= 0) {
            squares[epCapturedIndex] = null
        }
        squares[m.to] = if (m.promotion != null) ChessPiece(m.color, m.promotion) else movingPiece

        if (m.isCastleKingSide) {
            if (m.color == PieceColor.WHITE) {
                squares[61] = squares[63]
                squares[63] = null
            } else {
                squares[5] = squares[7]
                squares[7] = null
            }
        } else if (m.isCastleQueenSide) {
            if (m.color == PieceColor.WHITE) {
                squares[59] = squares[56]
                squares[56] = null
            } else {
                squares[3] = squares[0]
                squares[0] = null
            }
        }

        // Update castling rights
        if (m.from == 60 || m.to == 60) castlingRights = castlingRights and 0b1100
        if (m.from == 4 || m.to == 4) castlingRights = castlingRights and 0b0011
        if (m.from == 63 || m.to == 63) castlingRights = castlingRights and 0b1110
        if (m.from == 56 || m.to == 56) castlingRights = castlingRights and 0b1101
        if (m.from == 7 || m.to == 7) castlingRights = castlingRights and 0b1011
        if (m.from == 0 || m.to == 0) castlingRights = castlingRights and 0b0111

        // Update en passant square
        enPassantSquare = -1
        if (m.piece == PieceType.PAWN && abs(m.to - m.from) == 16) {
            enPassantSquare = (m.from + m.to) / 2
        }

        halfmoveClock = if (m.piece == PieceType.PAWN || capturedPiece != null) 0 else halfmoveClock + 1
        if (turn == PieceColor.BLACK) fullmoveNumber++
        turn = turn.opposite()

        val key = positionKey()
        if (recordHistory) {
            positionCounts[key] = (positionCounts[key] ?: 0) + 1
        }
        undoStack.add(
            UndoEntry(
                move = m,
                capturedPiece = capturedPiece,
                castlingRights = prevCastle,
                enPassantSquare = prevEp,
                halfmoveClock = prevHalf,
                fullmoveNumber = prevFull,
                epCapturedIndex = epCapturedIndex,
                posKey = key
            )
        )
    }

    fun unmakeMoveInternal(recordHistory: Boolean = false) {
        if (undoStack.isEmpty()) return
        val entry = undoStack.removeAt(undoStack.lastIndex)
        val m = entry.move

        if (recordHistory) {
            val c = (positionCounts[entry.posKey] ?: 1) - 1
            if (c <= 0) positionCounts.remove(entry.posKey) else positionCounts[entry.posKey] = c
        }

        turn = m.color
        castlingRights = entry.castlingRights
        enPassantSquare = entry.enPassantSquare
        halfmoveClock = entry.halfmoveClock
        fullmoveNumber = entry.fullmoveNumber

        squares[m.from] = ChessPiece(m.color, m.piece)
        if (m.isEnPassant && entry.epCapturedIndex >= 0) {
            squares[m.to] = null
            squares[entry.epCapturedIndex] = entry.capturedPiece
        } else {
            squares[m.to] = entry.capturedPiece
        }

        if (m.isCastleKingSide) {
            if (m.color == PieceColor.WHITE) {
                squares[63] = squares[61]
                squares[61] = null
            } else {
                squares[7] = squares[5]
                squares[5] = null
            }
        } else if (m.isCastleQueenSide) {
            if (m.color == PieceColor.WHITE) {
                squares[56] = squares[59]
                squares[59] = null
            } else {
                squares[0] = squares[3]
                squares[3] = null
            }
        }
    }

    fun formatSan(m: ChessMove, allLegal: List<ChessMove> = legalMoves()): String {
        val sb = StringBuilder()
        if (m.isCastleKingSide) {
            sb.append("O-O")
        } else if (m.isCastleQueenSide) {
            sb.append("O-O-O")
        } else if (m.piece == PieceType.PAWN) {
            if (m.captured != null) {
                sb.append(('a' + fileOf(m.from)))
                sb.append('x')
            }
            sb.append(m.toSq)
            if (m.promotion != null) {
                sb.append('=')
                sb.append(m.promotion.code.uppercaseChar())
            }
        } else {
            sb.append(m.piece.code.uppercaseChar())
            val ambiguous = allLegal.filter {
                it.piece == m.piece && it.to == m.to && it.from != m.from
            }
            if (ambiguous.isNotEmpty()) {
                val sameFile = ambiguous.any { fileOf(it.from) == fileOf(m.from) }
                val sameRank = ambiguous.any { rankOf(it.from) == rankOf(m.from) }
                if (!sameFile) {
                    sb.append('a' + fileOf(m.from))
                } else if (!sameRank) {
                    sb.append(rankOf(m.from) + 1)
                } else {
                    sb.append(m.fromSq)
                }
            }
            if (m.captured != null) sb.append('x')
            sb.append(m.toSq)
        }

        makeMoveInternal(m, recordHistory = false)
        val oppCheck = inCheck(turn)
        val oppHasMove = legalMoves().isNotEmpty()
        unmakeMoveInternal(recordHistory = false)

        if (oppCheck) {
            sb.append(if (!oppHasMove) '#' else '+')
        }
        return sb.toString()
    }

    fun move(from: String, to: String, promotion: PieceType? = null): AppliedMove? {
        val fromIdx = squareToIndex(from)
        val toIdx = squareToIndex(to)
        if (fromIdx < 0 || toIdx < 0) return null
        val allLegal = legalMoves()
        val chosen = allLegal.find {
            it.from == fromIdx && it.to == toIdx && (it.promotion == null || it.promotion == (promotion ?: PieceType.QUEEN))
        } ?: return null
        return applyLegalMove(chosen, allLegal)
    }

    fun moveUci(uci: String): AppliedMove? {
        val clean = uci.trim().lowercase()
        if (clean.length < 4) return null
        val from = clean.substring(0, 2)
        val to = clean.substring(2, 4)
        val promo = if (clean.length >= 5) PieceType.fromCode(clean[4]) else null
        return move(from, to, promo)
    }

    fun moveSan(rawSan: String): AppliedMove? {
        val clean = rawSan.trim()
            .replace("0-0-0", "O-O-O")
            .replace("0-0", "O-O")
            .replace(Regex("[+#!?]+$"), "")
        if (clean.isEmpty()) return null

        val allLegal = legalMoves()
        // Direct match against formatted SAN without check symbols
        for (m in allLegal) {
            val formatted = formatSan(m, allLegal).replace(Regex("[+#]+$"), "")
            if (formatted == clean) return applyLegalMove(m, allLegal)
        }
        // Fallback: UCI match
        if (clean.length in 4..5 && clean[0] in 'a'..'h' && clean[1] in '1'..'8') {
            return moveUci(clean)
        }
        return null
    }

    fun applyLegalMove(m: ChessMove, allLegal: List<ChessMove> = legalMoves()): AppliedMove {
        val fenBefore = toFen()
        val san = formatSan(m, allLegal)
        makeMoveInternal(m, recordHistory = true)
        sanHistory.add(san)
        moveHistory.add(m)
        return AppliedMove(
            move = m,
            san = san,
            fenBefore = fenBefore,
            fenAfter = toFen()
        )
    }

    fun undo(): ChessMove? {
        if (undoStack.isEmpty()) return null
        val entry = undoStack.last()
        unmakeMoveInternal(recordHistory = true)
        if (sanHistory.isNotEmpty()) sanHistory.removeAt(sanHistory.lastIndex)
        if (moveHistory.isNotEmpty()) moveHistory.removeAt(moveHistory.lastIndex)
        return entry.move
    }

    fun isCheckmate(): Boolean = inCheck(turn) && legalMoves().isEmpty()
    fun isStalemate(): Boolean = !inCheck(turn) && legalMoves().isEmpty()
    fun isThreefoldRepetition(): Boolean = (positionCounts[positionKey()] ?: 0) >= 3
    fun isFiftyMoveRule(): Boolean = halfmoveClock >= 100

    fun isInsufficientMaterial(): Boolean {
        val whitePieces = mutableListOf<Pair<Int, PieceType>>()
        val blackPieces = mutableListOf<Pair<Int, PieceType>>()
        for (i in 0..63) {
            val p = squares[i] ?: continue
            if (p.type == PieceType.KING) continue
            if (p.color == PieceColor.WHITE) whitePieces.add(i to p.type)
            else blackPieces.add(i to p.type)
        }
        if (whitePieces.isEmpty() && blackPieces.isEmpty()) return true
        if (whitePieces.size == 1 && blackPieces.isEmpty()) {
            val t = whitePieces[0].second
            return t == PieceType.BISHOP || t == PieceType.KNIGHT
        }
        if (blackPieces.size == 1 && whitePieces.isEmpty()) {
            val t = blackPieces[0].second
            return t == PieceType.BISHOP || t == PieceType.KNIGHT
        }
        if (whitePieces.size == 1 && blackPieces.size == 1 &&
            whitePieces[0].second == PieceType.BISHOP && blackPieces[0].second == PieceType.BISHOP
        ) {
            val wLight = (fileOf(whitePieces[0].first) + rankOf(whitePieces[0].first)) % 2 != 0
            val bLight = (fileOf(blackPieces[0].first) + rankOf(blackPieces[0].first)) % 2 != 0
            return wLight == bLight
        }
        return false
    }

    fun isDraw(): Boolean = isStalemate() || isFiftyMoveRule() || isThreefoldRepetition() || isInsufficientMaterial()
    fun isGameOver(): Boolean = isCheckmate() || isDraw()

    fun isPromotionMove(from: String, to: String): Boolean {
        val fi = squareToIndex(from)
        val ti = squareToIndex(to)
        if (fi < 0 || ti < 0) return false
        val p = squares[fi] ?: return false
        if (p.type != PieceType.PAWN) return false
        val tr = rankOf(ti)
        return (p.color == PieceColor.WHITE && tr == 7) || (p.color == PieceColor.BLACK && tr == 0)
    }

    fun toPgn(headers: Map<String, String> = emptyMap(), result: String = "*"): String = buildString {
        if (headers.isNotEmpty()) {
            headers.forEach { (k, v) ->
                appendLine("[$k \"$v\"]")
            }
            appendLine()
        }
        sanHistory.forEachIndexed { idx, san ->
            if (idx % 2 == 0) {
                append("${idx / 2 + 1}. ")
            }
            append(san)
            append(' ')
        }
        append(result)
    }.trim()

    companion object {
        private val PROMO_TYPES = arrayOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)
        private val KNIGHT_DELTAS = arrayOf(
            intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
            intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2)
        )
        private val BISHOP_DIRS = arrayOf(
            intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1)
        )
        private val ROOK_DIRS = arrayOf(
            intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1)
        )

        fun parsePgn(pgn: String): ParsedPgn? {
            val headers = linkedMapOf<String, String>()
            val headerRegex = Regex("""\[([A-Za-z0-9_]+)\s+"([^"]*)"\]""")
            for (match in headerRegex.findAll(pgn)) {
                headers[match.groupValues[1]] = match.groupValues[2]
            }
            var body = pgn.replace(headerRegex, " ")
            // Strip brace comments
            body = body.replace(Regex("""\{[^}]*\}"""), " ")
            // Strip semicolon comments
            body = body.replace(Regex(""";[^\n]*"""), " ")
            // Strip nested parenthesized variations cleanly
            var prev: String
            var guard = 0
            do {
                prev = body
                body = body.replace(Regex("""\([^()]*\)"""), " ")
                guard++
            } while (body != prev && guard < 12)
            // Strip NAGs ($1, $2, etc.)
            body = body.replace(Regex("""\$\d+"""), " ")
            // Strip move numbers like 1. or 12...
            body = body.replace(Regex("""\d+\.+"""), " ")

            val tokens = body.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            val startFen = headers["FEN"] ?: START_FEN
            val game = runCatching { ChessGame(startFen) }.getOrNull() ?: return null
            val resultTokens = setOf("1-0", "0-1", "1/2-1/2", "*")
            var parsedResult = headers["Result"] ?: "*"

            for (tok in tokens) {
                if (tok in resultTokens) {
                    parsedResult = tok
                    break
                }
                val applied = game.moveSan(tok) ?: break
                // keep playing
                applied.san
            }

            if (game.getSanHistory().isEmpty() && headers.isEmpty()) return null
            return ParsedPgn(
                headers = headers,
                result = if (parsedResult in resultTokens) parsedResult else "*",
                startFen = startFen,
                sanMoves = game.getSanHistory(),
                moves = game.getMoveHistory(),
                finalGame = game
            )
        }

        fun splitMultiPgn(raw: String): List<String> {
            val cleaned = raw.replace("\r\n", "\n").trim()
            if (cleaned.isEmpty()) return emptyList()
            val blocks = cleaned.split(Regex("""\n(?=\[Event\s+")""")).map { it.trim() }.filter { it.isNotEmpty() }
            return if (blocks.isEmpty()) listOf(cleaned) else blocks
        }
    }
}

data class ParsedPgn(
    val headers: Map<String, String>,
    val result: String,
    val startFen: String,
    val sanMoves: List<String>,
    val moves: List<ChessMove>,
    val finalGame: ChessGame
)
