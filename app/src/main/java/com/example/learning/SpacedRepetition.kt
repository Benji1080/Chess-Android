package com.example.learning

import com.example.model.PersonalPuzzle
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object SpacedRepetition {
    private val INITIAL_LADDER_DAYS = listOf(1, 2, 4, 7, 14, 30)
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    data class ReviewScheduleUpdate(
        val reps: Int,
        val intervalDays: Int,
        val easeFactor: Double,
        val nextReviewAt: Long,
        val lastReviewedAt: Long,
        val lapses: Int,
        val status: String
    )

    fun computeNextReviewSchedule(
        puzzle: PersonalPuzzle,
        correct: Boolean,
        responseTimeMs: Long,
        usedHint: Boolean,
        now: Long = System.currentTimeMillis()
    ): ReviewScheduleUpdate {
        var reps = puzzle.reps
        var easeFactor = if (puzzle.easeFactor > 0) puzzle.easeFactor else 2.5
        var lapses = puzzle.lapses
        var intervalDays = if (puzzle.intervalDays > 0) puzzle.intervalDays else 1

        if (!correct) {
            lapses += 1
            reps = 0
            intervalDays = 1
            easeFactor = max(1.3, ((easeFactor - 0.2) * 100).roundToInt() / 100.0)
            return ReviewScheduleUpdate(reps, intervalDays, easeFactor, now + intervalDays * DAY_MS, now, lapses, "learning")
        }

        val fastSolve = responseTimeMs < 15000L && !usedHint
        val slowOrHinted = usedHint || responseTimeMs > 60000L

        if (usedHint) {
            reps = max(1, reps)
            intervalDays = if (reps <= 1) 1 else max(1, (intervalDays * 1.1).roundToInt())
            easeFactor = max(1.3, ((easeFactor - 0.08) * 100).roundToInt() / 100.0)
        } else {
            reps += 1
            intervalDays = if (reps - 1 < INITIAL_LADDER_DAYS.size) {
                INITIAL_LADDER_DAYS[reps - 1]
            } else {
                val multiplier = when {
                    fastSolve -> easeFactor * 1.12
                    slowOrHinted -> max(1.2, easeFactor * 0.85)
                    else -> easeFactor
                }
                min(180, (intervalDays * multiplier).roundToInt())
            }
            if (fastSolve) {
                easeFactor = min(3.0, ((easeFactor + 0.08) * 100).roundToInt() / 100.0)
            } else if (slowOrHinted) {
                easeFactor = max(1.3, ((easeFactor - 0.05) * 100).roundToInt() / 100.0)
            }
        }

        val status = when {
            reps >= 4 && intervalDays >= 14 -> "mature"
            reps >= 2 -> "review"
            else -> "learning"
        }

        return ReviewScheduleUpdate(reps, intervalDays, easeFactor, now + intervalDays * DAY_MS, now, lapses, status)
    }

    fun isPuzzleDue(puzzle: PersonalPuzzle, now: Long = System.currentTimeMillis()): Boolean =
        puzzle.nextReviewAt <= now
}
