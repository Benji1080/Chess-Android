package com.example.engine

import com.example.chess.ChessGame
import com.example.model.AnalyzedMove
import com.example.model.MoveClassification
import com.example.model.PersonalPuzzle
import com.example.model.StoredGame
import com.example.model.TacticalTheme
import java.util.UUID

/**
 * Evolution Puzzle Engine: extracts validated, deduplicated tactical puzzles
 * directly from real blunders, mistakes, and missed wins in analyzed games.
 */
object EvolutionPuzzleEngine {
    private fun detectTheme(m: AnalyzedMove): TacticalTheme {
        val g = try {
            ChessGame(m.fenBefore)
        } catch (_: Exception) {
            return TacticalTheme.DOUBLE_ATTACK
        }
        val bestUci = m.bestMoveUci ?: return TacticalTheme.DOUBLE_ATTACK
        val bestApplied = g.moveUci(bestUci) ?: return TacticalTheme.DOUBLE_ATTACK
        if (g.isCheckmate()) return TacticalTheme.BACK_RANK_MATE
        if (bestApplied.move.promotion != null) return TacticalTheme.PROMOTION
        if (m.moveNumber > 30) return TacticalTheme.ENDGAME_TACTICS
        if (bestApplied.move.piece.code == 'n' && g.inCheck()) return TacticalTheme.KNIGHT_FORK
        if (bestApplied.move.captured != null && bestApplied.move.captured.value < bestApplied.move.piece.value) {
            return TacticalTheme.SACRIFICE
        }
        if (g.inCheck()) return TacticalTheme.KING_SAFETY
        return TacticalTheme.DOUBLE_ATTACK
    }

    fun extractPuzzlesFromGame(
        game: StoredGame,
        existingPuzzles: List<PersonalPuzzle>,
        playerElo: Int = 1400
    ): List<PersonalPuzzle> {
        val moves = game.analyzedMoves
        if (moves.isEmpty()) return emptyList()
        val existingKeys = existingPuzzles.map { "${it.fen}::${it.solutionUci.firstOrNull()}" }.toMutableSet()
        val created = mutableListOf<PersonalPuzzle>()
        val now = System.currentTimeMillis()

        for (m in moves) {
            if (m.classification != MoveClassification.BLUNDER &&
                m.classification != MoveClassification.MISTAKE &&
                m.classification != MoveClassification.MISSED_WIN
            ) continue
            if (game.playerColor != null && m.color != game.playerColor) continue
            val bestUci = m.bestMoveUci ?: continue
            val bestSan = m.bestMoveSan ?: continue
            if (bestUci == m.uci) continue

            val key = "${m.fenBefore}::$bestUci"
            if (key in existingKeys) continue

            // Verify move legality
            val verify = ChessGame(m.fenBefore)
            if (verify.moveUci(bestUci) == null) continue

            val theme = detectTheme(m)
            val difficulty = (playerElo + when (m.classification) {
                MoveClassification.BLUNDER -> -80
                MoveClassification.MISTAKE -> 40
                else -> 120
            }).coerceIn(800, 2600)

            existingKeys.add(key)
            created.add(
                PersonalPuzzle(
                    id = "puz_${UUID.randomUUID().toString().take(8)}",
                    sourceGameId = game.id,
                    sourceGameTitle = "${game.white} vs ${game.black}",
                    sourceMoveNumber = m.moveNumber,
                    sourcePly = m.ply,
                    fen = m.fenBefore,
                    sideToMove = m.color,
                    solutionUci = listOf(bestUci),
                    solutionSan = listOf(bestSan),
                    acceptedFirstMovesUci = listOf(bestUci),
                    theme = theme,
                    difficulty = difficulty,
                    goalEn = "In your game you played ${m.san}. Find the stronger tactical move.",
                    goalFa = "در بازی خود ${m.san} بازی کردید. حرکت تاکتیکی قوی‌تر را پیدا کنید.",
                    mistakeSan = m.san,
                    evalSwingCp = m.centipawnLoss.coerceAtLeast(100),
                    createdAt = now,
                    reps = 0,
                    intervalDays = 1,
                    easeFactor = 2.5,
                    nextReviewAt = now,
                    lapses = 0,
                    status = "new",
                    isSample = false
                )
            )
        }
        return created
    }
}
