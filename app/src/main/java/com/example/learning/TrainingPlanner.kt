package com.example.learning

import com.example.chess.todayIsoDate
import com.example.model.DailyTrainingPlan
import com.example.model.MoveClassification
import com.example.model.NavRoute
import com.example.model.PersonalPuzzle
import com.example.model.PuzzleAttempt
import com.example.model.SkillMetric
import com.example.model.StoredGame
import com.example.model.TacticalTheme
import com.example.model.TrainingBlock
import com.example.model.TrainingCategory
import com.example.model.TrainingSession
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class WeaknessInfo(val theme: TacticalTheme, val failureRate: Double, val attempts: Int)

data class ActiveDayDot(val date: String, val active: Boolean, val isToday: Boolean)

data class HonestProgressSummary(
    val currentStreak: Int,
    val bestStreak: Int,
    val activeToday: Boolean,
    val totalActiveDays: Int,
    val last7Days: List<ActiveDayDot>,
    val realGamesCount: Int,
    val sparringGamesCount: Int,
    val analyzedGamesCount: Int,
    val avgGameAccuracy: Double?,
    val puzzleAttemptsCount: Int,
    val puzzleSuccessRate: Int?,
    val totalTrainingMinutes: Int
)

object TrainingPlanner {
    fun detectTopWeakness(puzzles: List<PersonalPuzzle>, attempts: List<PuzzleAttempt>): WeaknessInfo? {
        val puzzleMap = puzzles.associateBy { it.id }
        val stats = mutableMapOf<TacticalTheme, Pair<Int, Int>>()
        for (att in attempts) {
            val p = puzzleMap[att.puzzleId] ?: continue
            val (t, f) = stats[p.theme] ?: (0 to 0)
            stats[p.theme] = (t + 1) to (f + if (!att.correct || att.usedHint) 1 else 0)
        }
        if (stats.isEmpty()) {
            for (p in puzzles) {
                if (p.isSample) continue
                val (t, f) = stats[p.theme] ?: (0 to 0)
                stats[p.theme] = (t + 1) to (f + 1)
            }
        }
        return stats.entries.map { (theme, tf) ->
            WeaknessInfo(theme, if (tf.first > 0) tf.second.toDouble() / tf.first else 0.0, tf.first)
        }.maxWithOrNull(compareBy<WeaknessInfo> { it.failureRate }.thenBy { it.attempts })
    }

    fun generateDailyTrainingPlan(
        date: String,
        totalTargetMinutes: Int,
        sessionsToday: List<TrainingSession>,
        puzzles: List<PersonalPuzzle>,
        attempts: List<PuzzleAttempt>,
        dueCount: Int
    ): DailyTrainingPlan {
        val safeTarget = totalTargetMinutes.coerceAtLeast(30)
        val scale = safeTarget / 180.0
        val weakness = detectTopWeakness(puzzles, attempts)

        var tactics = (45 * scale).roundToInt()
        val calculation = (30 * scale).roundToInt()
        var positional = (25 * scale).roundToInt()
        val rapidGames = (40 * scale).roundToInt()
        val gameAnalysis = (25 * scale).roundToInt()
        val endgames = max(5, safeTarget - (tactics + calculation + positional + rapidGames + gameAnalysis))

        if (weakness != null && weakness.failureRate >= 0.4 && dueCount > 0) {
            val shift = min(10, (positional * 0.25).roundToInt())
            tactics += shift
            positional = max(10, positional - shift)
        }

        val doneByCat = sessionsToday.groupBy { it.category }.mapValues { (_, list) -> list.sumOf { it.minutes } }

        val blocks = listOf(
            TrainingBlock(
                "${date}_tactics", TrainingCategory.TACTICS, tactics, doneByCat[TrainingCategory.TACTICS] ?: 0,
                "Tactics & Personal Puzzles", "تاکتیک و معماهای شخصی",
                if (dueCount > 0) "$dueCount spaced-repetition puzzles due today." else "Import & analyze a game to unlock personalized puzzles.",
                if (dueCount > 0) "$dueCount معمای تکرار فاصله‌دار آماده مرور است." else "برای تولید معماهای شخصی، یک بازی را تحلیل کنید.",
                NavRoute.PUZZLES
            ),
            TrainingBlock(
                "${date}_calculation", TrainingCategory.CALCULATION, calculation, doneByCat[TrainingCategory.CALCULATION] ?: 0,
                "Calculation & Visualization", "محاسبه و تجسم ذهنی",
                "Calculate candidate moves, checks, captures, and threats before moving.",
                "پیش از حرکت، نامزدهای اصلی، کیش‌ها و تهدیدها را محاسبه کنید.",
                NavRoute.ANALYSIS
            ),
            TrainingBlock(
                "${date}_positional", TrainingCategory.POSITIONAL, positional, doneByCat[TrainingCategory.POSITIONAL] ?: 0,
                "Positional & Opening Plans", "درک پوزیسیونی و طرح گشایش",
                "Study pawn structures and typical middlegame plans over memorization.",
                "به جای حفظ کورکورانه، ساختار پیاده‌ای و طرح‌های وسط‌بازی را مرور کنید.",
                NavRoute.OPENINGS
            ),
            TrainingBlock(
                "${date}_rapid_games", TrainingCategory.RAPID_GAMES, rapidGames, doneByCat[TrainingCategory.RAPID_GAMES] ?: 0,
                "Serious Rapid Games", "بازی‌های رپید جدی",
                "Play focused 15+10 or 10+5 games and avoid playing on autopilot.",
                "بازی‌های متمرکز ۱۵+۱۰ یا ۱۰+۵ انجام دهید و بدون عجله تصمیم بگیرید.",
                NavRoute.PLAY
            ),
            TrainingBlock(
                "${date}_game_analysis", TrainingCategory.GAME_ANALYSIS, gameAnalysis, doneByCat[TrainingCategory.GAME_ANALYSIS] ?: 0,
                "Deep Game Analysis", "تحلیل عمیق بازی‌ها",
                "Review every mistake and blunder locally with the engine.",
                "تمام اشتباهات و بلاندرها را به صورت محلی بررسی کنید.",
                NavRoute.ANALYSIS
            ),
            TrainingBlock(
                "${date}_endgames", TrainingCategory.ENDGAMES, endgames, doneByCat[TrainingCategory.ENDGAMES] ?: 0,
                "Endgames & Review", "آخربازی و جمع‌بندی",
                "Practice opposition, Lucena, Philidor, and rook activity essentials.",
                "تقابل، لوسنا، فیلیدور و اصول فعالیت رخ را تمرین کنید.",
                NavRoute.ENDGAMES
            )
        )

        return DailyTrainingPlan(date, safeTarget, blocks, weakness?.theme)
    }

    fun computePlayerSkillProfile(
        games: List<StoredGame>,
        attempts: List<PuzzleAttempt>,
        sessions: List<TrainingSession>
    ): Triple<List<SkillMetric>, Boolean, Int> {
        val analyzedGames = games.filter { it.analyzedMoves.isNotEmpty() }
        val allMoves = analyzedGames.flatMap { g ->
            g.analyzedMoves.filter { g.playerColor == null || it.color == g.playerColor }
        }
        val openingMoves = allMoves.filter { it.moveNumber <= 10 }
        val middlegameMoves = allMoves.filter { it.moveNumber in 11..30 }
        val endgameMoves = allMoves.filter { it.moveNumber > 30 }
        val defensiveMoves = allMoves.filter { it.expectedScoreBefore <= 0.4 }

        fun scoreFromLosses(moves: List<com.example.model.AnalyzedMove>, minSamples: Int): Pair<Int?, Double> {
            if (moves.size < minSamples) return null to min(0.45, moves.size.toDouble() / (minSamples * 2))
            val avg = moves.sumOf { it.expectedScoreLoss } / moves.size
            val sc = (100.0 * exp(-3.2 * avg)).roundToInt().coerceIn(15, 99)
            val conf = ((min(0.95, moves.size / 80.0) * 100).roundToInt() / 100.0)
            return sc to conf
        }

        val puzzleCorrect = attempts.count { it.correct }
        val pScore = if (attempts.size >= 3) {
            ((puzzleCorrect.toDouble() / attempts.size) * 100).roundToInt() to min(0.92, attempts.size / 30.0)
        } else null to min(0.4, attempts.size / 10.0)

        val blunderPrevention = if (allMoves.size >= 10) {
            val rate = allMoves.count { it.classification == MoveClassification.BLUNDER }.toDouble() / allMoves.size
            ((1.0 - rate * 5.5) * 100).roundToInt().coerceIn(10, 99) to min(0.95, allMoves.size / 100.0)
        } else null to 0.0

        val op = scoreFromLosses(openingMoves, 6)
        val mg = scoreFromLosses(middlegameMoves, 8)
        val eg = scoreFromLosses(endgameMoves, 5)
        val def = scoreFromLosses(defensiveMoves, 5)
        val dec = scoreFromLosses(allMoves, 10)

        val calc = if (attempts.size >= 3) {
            val avgResp = attempts.sumOf { it.responseTimeMs }.toDouble() / attempts.size
            val raw = (puzzleCorrect.toDouble() / attempts.size) * 80.0 + if (avgResp < 25000.0) 18.0 else 8.0
            raw.roundToInt().coerceIn(20, 98) to min(0.9, attempts.size / 25.0)
        } else null to 0.0

        val totalMin = sessions.sumOf { it.minutes }
        val timeMgmt = if (analyzedGames.size >= 2 || totalMin >= 30) {
            (dec.first?.let { min(95, (it * 0.65 + min(35, totalMin / 5)).roundToInt()) }) to
                (if (dec.first != null) min(0.65, analyzedGames.size / 8.0) else 0.15)
        } else null to 0.0

        val metrics = listOf(
            SkillMetric("tactical_vision", pScore.first, pScore.second, attempts.size, if (pScore.first != null) "flat" else "unknown"),
            SkillMetric("calculation", calc.first, calc.second, attempts.size, if (calc.first != null) "flat" else "unknown"),
            SkillMetric("positional", mg.first, mg.second, middlegameMoves.size, if (mg.first != null) "flat" else "unknown"),
            SkillMetric("opening_knowledge", op.first, op.second, openingMoves.size, if (op.first != null) "flat" else "unknown"),
            SkillMetric("middlegame", mg.first, mg.second, middlegameMoves.size, if (mg.first != null) "flat" else "unknown"),
            SkillMetric("endgame", eg.first, eg.second, endgameMoves.size, if (eg.first != null) "flat" else "unknown"),
            SkillMetric("defensive_skills", def.first, def.second, defensiveMoves.size, if (def.first != null) "flat" else "unknown"),
            SkillMetric("blunder_prevention", blunderPrevention.first, blunderPrevention.second, allMoves.size, if (blunderPrevention.first != null) "flat" else "unknown"),
            SkillMetric("time_management", timeMgmt.first, timeMgmt.second, sessions.size, if (timeMgmt.first != null) "flat" else "unknown"),
            SkillMetric("decision_quality", dec.first, dec.second, allMoves.size, if (dec.first != null) "flat" else "unknown")
        )
        return Triple(metrics, analyzedGames.size >= 2 || attempts.size >= 5, analyzedGames.size)
    }

    private fun shiftIsoDate(iso: String, deltaDays: Int): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.time = sdf.parse(iso) ?: return iso
        cal.add(Calendar.DAY_OF_MONTH, deltaDays)
        return sdf.format(cal.time)
    }

    private fun tsToIso(ts: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(java.util.Date(ts))
    }

    fun computeDailyStreakAndSummary(
        games: List<StoredGame>,
        attempts: List<PuzzleAttempt>,
        sessions: List<TrainingSession>,
        today: String = todayIsoDate()
    ): HonestProgressSummary {
        val activeDates = mutableSetOf<String>()
        sessions.forEach { if (it.minutes > 0) activeDates.add(it.date) }
        attempts.forEach { activeDates.add(tsToIso(it.attemptedAt)) }
        games.forEach { g ->
            if (g.source != "sample") activeDates.add(tsToIso(g.createdAt))
            g.summary?.let { activeDates.add(tsToIso(it.completedAt)) }
        }

        val sorted = activeDates.sorted()
        var bestStreak = 0
        var run = 0
        var prev: String? = null
        for (d in sorted) {
            run = if (prev != null && shiftIsoDate(prev, 1) == d) run + 1 else 1
            if (run > bestStreak) bestStreak = run
            prev = d
        }

        val activeToday = today in activeDates
        val yesterday = shiftIsoDate(today, -1)
        var currentStreak = 0
        var cursor: String? = if (activeToday) today else if (yesterday in activeDates) yesterday else null
        while (cursor != null && cursor in activeDates) {
            currentStreak++
            cursor = shiftIsoDate(cursor, -1)
        }

        val last7 = (-6..0).map { offset ->
            val d = shiftIsoDate(today, offset)
            ActiveDayDot(d, d in activeDates, offset == 0)
        }

        val analyzed = games.filter { it.summary != null }
        val summaries = analyzed.mapNotNull { it.summary }
        val avgAcc = if (summaries.isNotEmpty()) {
            summaries.sumOf { (it.whiteAccuracy + it.blackAccuracy) / 2.0 } / summaries.size
        } else null
        val correctAttempts = attempts.count { it.correct }
        val puzzleRate = if (attempts.isNotEmpty()) ((correctAttempts.toDouble() / attempts.size) * 100).roundToInt() else null

        return HonestProgressSummary(
            currentStreak = currentStreak,
            bestStreak = bestStreak,
            activeToday = activeToday,
            totalActiveDays = activeDates.size,
            last7Days = last7,
            realGamesCount = games.count { it.source != "sample" },
            sparringGamesCount = games.count { it.source == "sparring" },
            analyzedGamesCount = analyzed.size,
            avgGameAccuracy = avgAcc,
            puzzleAttemptsCount = attempts.size,
            puzzleSuccessRate = puzzleRate,
            totalTrainingMinutes = sessions.sumOf { max(0, it.minutes) }
        )
    }
}
