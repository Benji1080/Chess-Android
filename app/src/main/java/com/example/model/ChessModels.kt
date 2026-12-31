package com.example.model

enum class Language(val code: String) {
    FA("fa"),
    EN("en")
}

enum class NavRoute(val route: String) {
    DASHBOARD("dashboard"),
    PLAY("play"),
    ANALYSIS("analysis"),
    LIBRARY("library"),
    PUZZLES("puzzles"),
    OPENING_PUZZLES("opening_puzzles"),
    TRAINING("training"),
    OPENINGS("openings"),
    ENDGAMES("endgames"),
    INTELLIGENCE("intelligence"),
    PROGRESS("progress"),
    SETTINGS("settings")
}

enum class PieceColor(val code: Char) {
    WHITE('w'),
    BLACK('b');

    fun opposite(): PieceColor = if (this == WHITE) BLACK else WHITE

    companion object {
        fun fromCode(c: Char): PieceColor = if (c == 'b') BLACK else WHITE
        fun fromCode(s: String?): PieceColor = if (s == "b") BLACK else WHITE
    }
}

enum class PieceType(val code: Char, val value: Int) {
    PAWN('p', 1),
    KNIGHT('n', 3),
    BISHOP('b', 3),
    ROOK('r', 5),
    QUEEN('q', 9),
    KING('k', 0);

    companion object {
        fun fromCode(c: Char): PieceType? = when (c.lowercaseChar()) {
            'p' -> PAWN
            'n' -> KNIGHT
            'b' -> BISHOP
            'r' -> ROOK
            'q' -> QUEEN
            'k' -> KING
            else -> null
        }
    }
}

enum class AnimationSpeed(val code: String, val durationMs: Int) {
    OFF("off", 0),
    SLOW("slow", 320),
    MEDIUM("medium", 180),
    FAST("fast", 90);

    companion object {
        fun fromCode(code: String?): AnimationSpeed =
            entries.find { it.code == code } ?: MEDIUM
    }
}

enum class MoveClassification(val code: String) {
    BRILLIANT("brilliant"),
    GREAT("great"),
    BEST("best"),
    EXCELLENT("excellent"),
    GOOD("good"),
    BOOK("book"),
    INACCURACY("inaccuracy"),
    MISTAKE("mistake"),
    BLUNDER("blunder"),
    MISSED_WIN("missed_win");

    companion object {
        fun fromCode(code: String?): MoveClassification =
            entries.find { it.code == code } ?: GOOD
    }
}

enum class TacticalTheme(val code: String) {
    KNIGHT_FORK("knight_fork"),
    PIN("pin"),
    SKEWER("skewer"),
    DOUBLE_ATTACK("double_attack"),
    DISCOVERED_ATTACK("discovered_attack"),
    BACK_RANK_MATE("back_rank_mate"),
    DEFLECTION("deflection"),
    DECOY("decoy"),
    ZWISCHENZUG("zwischenzug"),
    DEFENSIVE_TACTICS("defensive_tactics"),
    INTERFERENCE("interference"),
    PROMOTION("promotion"),
    SACRIFICE("sacrifice"),
    KING_SAFETY("king_safety"),
    ENDGAME_TACTICS("endgame_tactics");

    companion object {
        fun fromCode(code: String?): TacticalTheme =
            entries.find { it.code == code } ?: DOUBLE_ATTACK
    }
}

enum class TrainingCategory(val code: String) {
    TACTICS("tactics"),
    CALCULATION("calculation"),
    POSITIONAL("positional"),
    RAPID_GAMES("rapid_games"),
    GAME_ANALYSIS("game_analysis"),
    ENDGAMES("endgames");

    companion object {
        fun fromCode(code: String?): TrainingCategory =
            entries.find { it.code == code } ?: TACTICS
    }
}

data class EngineScore(
    val cp: Int? = 0,
    val mate: Int? = null
)

data class EngineLine(
    val multipv: Int,
    val depth: Int,
    val score: EngineScore,
    val nodes: Long = 0L,
    val timeMs: Long = 0L,
    val pvUci: List<String> = emptyList(),
    val pvSan: List<String> = emptyList()
)

data class AnalysisResult(
    val fen: String,
    val requestedDepth: Int,
    val achievedDepth: Int,
    val stoppedEarly: Boolean = false,
    val bestMoveUci: String? = null,
    val bestMoveSan: String? = null,
    val score: EngineScore = EngineScore(),
    val lines: List<EngineLine> = emptyList(),
    val analyzedAt: Long = System.currentTimeMillis(),
    val durationMs: Long = 0L
)

data class AnalyzedMove(
    val ply: Int,
    val moveNumber: Int,
    val color: PieceColor,
    val san: String,
    val uci: String,
    val from: String,
    val to: String,
    val fenBefore: String,
    val fenAfter: String,
    val evalBefore: EngineScore,
    val evalAfter: EngineScore,
    val expectedScoreBefore: Double,
    val expectedScoreAfter: Double,
    val expectedScoreLoss: Double,
    val centipawnLoss: Int,
    val bestMoveUci: String?,
    val bestMoveSan: String?,
    val pvSan: List<String>,
    val secondBestScore: EngineScore? = null,
    val classification: MoveClassification,
    val achievedDepth: Int,
    val isCritical: Boolean,
    val explanationEn: String,
    val explanationFa: String
)

data class GameSummaryStats(
    val whiteAccuracy: Double,
    val blackAccuracy: Double,
    val whiteCounts: Map<MoveClassification, Int>,
    val blackCounts: Map<MoveClassification, Int>,
    val criticalMoments: List<Int>,
    val requestedDepth: Int,
    val avgAchievedDepth: Double,
    val accuracyModel: String = "sigmoid-cp",
    val engineName: String = "Local Engine",
    val completedAt: Long = System.currentTimeMillis()
)

data class StoredGame(
    val id: String,
    val pgn: String,
    val white: String,
    val black: String,
    val whiteElo: Int? = null,
    val blackElo: Int? = null,
    val result: String = "*",
    val date: String,
    val event: String? = null,
    val site: String? = null,
    val openingEco: String? = null,
    val openingName: String? = null,
    val playerColor: PieceColor? = null,
    val source: String = "pgn", // pgn | sample | sparring
    val moveCount: Int = 0,
    val plyCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val analyzedMoves: List<AnalyzedMove> = emptyList(),
    val summary: GameSummaryStats? = null
)

data class PersonalPuzzle(
    val id: String,
    val sourceGameId: String? = null,
    val sourceGameTitle: String,
    val sourceMoveNumber: Int,
    val sourcePly: Int,
    val fen: String,
    val sideToMove: PieceColor,
    val solutionUci: List<String>,
    val solutionSan: List<String>,
    val acceptedFirstMovesUci: List<String>,
    val theme: TacticalTheme,
    val difficulty: Int,
    val goalEn: String,
    val goalFa: String,
    val mistakeSan: String? = null,
    val evalSwingCp: Int,
    val createdAt: Long = System.currentTimeMillis(),
    val reps: Int = 0,
    val intervalDays: Int = 1,
    val easeFactor: Double = 2.5,
    val nextReviewAt: Long = System.currentTimeMillis(),
    val lastReviewedAt: Long? = null,
    val lapses: Int = 0,
    val status: String = "new", // new | learning | review | mature
    val isSample: Boolean = false
)

data class PuzzleAttempt(
    val id: String,
    val puzzleId: String,
    val attemptedAt: Long,
    val correct: Boolean,
    val responseTimeMs: Long,
    val usedHint: Boolean,
    val movePlayedUci: String,
    val previousIntervalDays: Int,
    val newIntervalDays: Int
)

data class TrainingBlock(
    val id: String,
    val category: TrainingCategory,
    val targetMinutes: Int,
    val completedMinutes: Int,
    val titleEn: String,
    val titleFa: String,
    val focusNoteEn: String,
    val focusNoteFa: String,
    val route: NavRoute
)

data class DailyTrainingPlan(
    val date: String,
    val totalTargetMinutes: Int,
    val blocks: List<TrainingBlock>,
    val adaptedFromWeakness: TacticalTheme? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

data class TrainingSession(
    val id: String,
    val date: String,
    val category: TrainingCategory,
    val minutes: Int,
    val notes: String = "",
    val completedAt: Long = System.currentTimeMillis()
)

data class SkillMetric(
    val key: String,
    val score: Int?,
    val confidence: Double,
    val sampleCount: Int,
    val trend: String
)

data class ProgressSnapshot(
    val id: String,
    val date: String,
    val gamesAnalyzed: Int,
    val puzzlesSolved: Int,
    val puzzleAccuracy: Int,
    val avgAccuracy: Double?,
    val ratingEstimate: Int? = null,
    val trainingMinutes: Int
)

data class OpeningEntry(
    val id: String,
    val eco: String,
    val name: String,
    val nameFa: String,
    val color: PieceColor,
    val pgn: String,
    val fen: String,
    val plansEn: String,
    val plansFa: String,
    val pawnStructureEn: String,
    val pawnStructureFa: String,
    val keyMovesSan: List<String>,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class EndgameLesson(
    val id: String,
    val topic: String,
    val titleEn: String,
    val titleFa: String,
    val difficulty: String,
    val fen: String,
    val sideToMove: PieceColor,
    val goalEn: String,
    val goalFa: String,
    val ideaEn: String,
    val ideaFa: String,
    val keyLineSan: List<String>,
    val targetResult: String
)

data class UserPreferences(
    val language: Language = Language.FA,
    val defaultDepth: Int = 3,
    val multiPv: Int = 2,
    val animationSpeed: AnimationSpeed = AnimationSpeed.MEDIUM,
    val dailyTargetMinutes: Int = 180,
    val playerName: String = "Player",
    val playerElo: Int = 1400,
    val targetElo: Int = 1800,
    val boardCoordinates: Boolean = true,
    val boardTheme: String = "9rdwe",
    val pieceSet: String = "ejgfv",
    val soundEnabled: Boolean = true,
    val soundMoveEnabled: Boolean = true,
    val soundCaptureEnabled: Boolean = true,
    val soundCheckEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val showArrows: Boolean = true,
    val engineMode: String = "auto", // auto | stockfish_full | stockfish_lite | local
    val updatedAt: Long = System.currentTimeMillis()
)
