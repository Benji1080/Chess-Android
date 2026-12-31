package com.example.data

import com.example.learning.OpeningMasteryStats
import com.example.learning.OpeningPuzzleProgress
import com.example.model.AnalyzedMove
import com.example.model.AnimationSpeed
import com.example.model.EngineScore
import com.example.model.GameSummaryStats
import com.example.model.Language
import com.example.model.MoveClassification
import com.example.model.OpeningEntry
import com.example.model.PersonalPuzzle
import com.example.model.PieceColor
import com.example.model.ProgressSnapshot
import com.example.model.PuzzleAttempt
import com.example.model.StoredGame
import com.example.model.TacticalTheme
import com.example.model.TrainingCategory
import com.example.model.TrainingSession
import com.example.model.UserPreferences
import org.json.JSONArray
import org.json.JSONObject

object JsonCodec {
    private fun scoreToJson(s: EngineScore): JSONObject = JSONObject().apply {
        if (s.cp != null) put("cp", s.cp) else put("cp", JSONObject.NULL)
        if (s.mate != null) put("mate", s.mate) else put("mate", JSONObject.NULL)
    }

    private fun jsonToScore(o: JSONObject?): EngineScore {
        if (o == null) return EngineScore(0, null)
        return EngineScore(
            cp = if (o.isNull("cp")) null else o.optInt("cp"),
            mate = if (o.isNull("mate")) null else o.optInt("mate")
        )
    }

    fun gameToJson(g: StoredGame): String = JSONObject().apply {
        put("id", g.id)
        put("pgn", g.pgn)
        put("white", g.white)
        put("black", g.black)
        g.whiteElo?.let { put("whiteElo", it) }
        g.blackElo?.let { put("blackElo", it) }
        put("result", g.result)
        put("date", g.date)
        g.event?.let { put("event", it) }
        g.site?.let { put("site", it) }
        g.openingEco?.let { put("openingEco", it) }
        g.openingName?.let { put("openingName", it) }
        g.playerColor?.let { put("playerColor", it.code.toString()) }
        put("source", g.source)
        put("moveCount", g.moveCount)
        put("plyCount", g.plyCount)
        put("createdAt", g.createdAt)
        put("updatedAt", g.updatedAt)
        put("analyzedMoves", JSONArray().apply {
            g.analyzedMoves.forEach { m ->
                put(JSONObject().apply {
                    put("ply", m.ply); put("moveNumber", m.moveNumber)
                    put("color", m.color.code.toString())
                    put("san", m.san); put("uci", m.uci)
                    put("from", m.from); put("to", m.to)
                    put("fenBefore", m.fenBefore); put("fenAfter", m.fenAfter)
                    put("evalBefore", scoreToJson(m.evalBefore))
                    put("evalAfter", scoreToJson(m.evalAfter))
                    put("expectedScoreBefore", m.expectedScoreBefore)
                    put("expectedScoreAfter", m.expectedScoreAfter)
                    put("expectedScoreLoss", m.expectedScoreLoss)
                    put("centipawnLoss", m.centipawnLoss)
                    m.bestMoveUci?.let { put("bestMoveUci", it) }
                    m.bestMoveSan?.let { put("bestMoveSan", it) }
                    put("pvSan", JSONArray(m.pvSan))
                    m.secondBestScore?.let { put("secondBestScore", scoreToJson(it)) }
                    put("classification", m.classification.code)
                    put("achievedDepth", m.achievedDepth)
                    put("isCritical", m.isCritical)
                    put("explanationEn", m.explanationEn)
                    put("explanationFa", m.explanationFa)
                })
            }
        })
        g.summary?.let { s ->
            put("summary", JSONObject().apply {
                put("whiteAccuracy", s.whiteAccuracy)
                put("blackAccuracy", s.blackAccuracy)
                put("whiteCounts", JSONObject().apply { s.whiteCounts.forEach { (k, v) -> put(k.code, v) } })
                put("blackCounts", JSONObject().apply { s.blackCounts.forEach { (k, v) -> put(k.code, v) } })
                put("criticalMoments", JSONArray(s.criticalMoments))
                put("requestedDepth", s.requestedDepth)
                put("avgAchievedDepth", s.avgAchievedDepth)
                put("accuracyModel", s.accuracyModel)
                put("engineName", s.engineName)
                put("completedAt", s.completedAt)
            })
        }
    }.toString()

    fun jsonToGame(raw: String): StoredGame {
        val o = JSONObject(raw)
        val movesArr = o.optJSONArray("analyzedMoves") ?: JSONArray()
        val moves = (0 until movesArr.length()).map { i ->
            val m = movesArr.getJSONObject(i)
            val pvArr = m.optJSONArray("pvSan") ?: JSONArray()
            AnalyzedMove(
                ply = m.optInt("ply"),
                moveNumber = m.optInt("moveNumber"),
                color = PieceColor.fromCode(m.optString("color")),
                san = m.optString("san"),
                uci = m.optString("uci"),
                from = m.optString("from"),
                to = m.optString("to"),
                fenBefore = m.optString("fenBefore"),
                fenAfter = m.optString("fenAfter"),
                evalBefore = jsonToScore(m.optJSONObject("evalBefore")),
                evalAfter = jsonToScore(m.optJSONObject("evalAfter")),
                expectedScoreBefore = m.optDouble("expectedScoreBefore", 0.5),
                expectedScoreAfter = m.optDouble("expectedScoreAfter", 0.5),
                expectedScoreLoss = m.optDouble("expectedScoreLoss", 0.0),
                centipawnLoss = m.optInt("centipawnLoss", 0),
                bestMoveUci = m.optString("bestMoveUci").ifBlank { null },
                bestMoveSan = m.optString("bestMoveSan").ifBlank { null },
                pvSan = (0 until pvArr.length()).map { pvArr.optString(it) },
                secondBestScore = m.optJSONObject("secondBestScore")?.let { jsonToScore(it) },
                classification = MoveClassification.fromCode(m.optString("classification")),
                achievedDepth = m.optInt("achievedDepth", 2),
                isCritical = m.optBoolean("isCritical", false),
                explanationEn = m.optString("explanationEn"),
                explanationFa = m.optString("explanationFa")
            )
        }
        val summary = o.optJSONObject("summary")?.let { s ->
            val wcObj = s.optJSONObject("whiteCounts") ?: JSONObject()
            val bcObj = s.optJSONObject("blackCounts") ?: JSONObject()
            val cmArr = s.optJSONArray("criticalMoments") ?: JSONArray()
            GameSummaryStats(
                whiteAccuracy = s.optDouble("whiteAccuracy", 0.0),
                blackAccuracy = s.optDouble("blackAccuracy", 0.0),
                whiteCounts = MoveClassification.entries.associateWith { wcObj.optInt(it.code, 0) },
                blackCounts = MoveClassification.entries.associateWith { bcObj.optInt(it.code, 0) },
                criticalMoments = (0 until cmArr.length()).map { cmArr.optInt(it) },
                requestedDepth = s.optInt("requestedDepth", 2),
                avgAchievedDepth = s.optDouble("avgAchievedDepth", 2.0),
                accuracyModel = s.optString("accuracyModel", "sigmoid-cp"),
                engineName = s.optString("engineName", "Local Engine"),
                completedAt = s.optLong("completedAt", 0L)
            )
        }
        return StoredGame(
            id = o.optString("id"),
            pgn = o.optString("pgn"),
            white = o.optString("white", "White"),
            black = o.optString("black", "Black"),
            whiteElo = if (o.has("whiteElo")) o.optInt("whiteElo") else null,
            blackElo = if (o.has("blackElo")) o.optInt("blackElo") else null,
            result = o.optString("result", "*"),
            date = o.optString("date"),
            event = o.optString("event").ifBlank { null },
            site = o.optString("site").ifBlank { null },
            openingEco = o.optString("openingEco").ifBlank { null },
            openingName = o.optString("openingName").ifBlank { null },
            playerColor = o.optString("playerColor").ifBlank { null }?.let { PieceColor.fromCode(it) },
            source = o.optString("source", "pgn"),
            moveCount = o.optInt("moveCount", 0),
            plyCount = o.optInt("plyCount", 0),
            createdAt = o.optLong("createdAt", 0L),
            updatedAt = o.optLong("updatedAt", 0L),
            analyzedMoves = moves,
            summary = summary
        )
    }

    fun puzzleToJson(p: PersonalPuzzle): String = JSONObject().apply {
        put("id", p.id)
        p.sourceGameId?.let { put("sourceGameId", it) }
        put("sourceGameTitle", p.sourceGameTitle)
        put("sourceMoveNumber", p.sourceMoveNumber)
        put("sourcePly", p.sourcePly)
        put("fen", p.fen)
        put("sideToMove", p.sideToMove.code.toString())
        put("solutionUci", JSONArray(p.solutionUci))
        put("solutionSan", JSONArray(p.solutionSan))
        put("acceptedFirstMovesUci", JSONArray(p.acceptedFirstMovesUci))
        put("theme", p.theme.code)
        put("difficulty", p.difficulty)
        put("goalEn", p.goalEn)
        put("goalFa", p.goalFa)
        p.mistakeSan?.let { put("mistakeSan", it) }
        put("evalSwingCp", p.evalSwingCp)
        put("createdAt", p.createdAt)
        put("reps", p.reps)
        put("intervalDays", p.intervalDays)
        put("easeFactor", p.easeFactor)
        put("nextReviewAt", p.nextReviewAt)
        p.lastReviewedAt?.let { put("lastReviewedAt", it) }
        put("lapses", p.lapses)
        put("status", p.status)
        put("isSample", p.isSample)
    }.toString()

    fun jsonToPuzzle(raw: String): PersonalPuzzle {
        val o = JSONObject(raw)
        fun strList(key: String): List<String> {
            val a = o.optJSONArray(key) ?: return emptyList()
            return (0 until a.length()).map { a.optString(it) }
        }
        return PersonalPuzzle(
            id = o.optString("id"),
            sourceGameId = o.optString("sourceGameId").ifBlank { null },
            sourceGameTitle = o.optString("sourceGameTitle"),
            sourceMoveNumber = o.optInt("sourceMoveNumber", 1),
            sourcePly = o.optInt("sourcePly", 1),
            fen = o.optString("fen"),
            sideToMove = PieceColor.fromCode(o.optString("sideToMove")),
            solutionUci = strList("solutionUci"),
            solutionSan = strList("solutionSan"),
            acceptedFirstMovesUci = strList("acceptedFirstMovesUci"),
            theme = TacticalTheme.fromCode(o.optString("theme")),
            difficulty = o.optInt("difficulty", 1200),
            goalEn = o.optString("goalEn"),
            goalFa = o.optString("goalFa"),
            mistakeSan = o.optString("mistakeSan").ifBlank { null },
            evalSwingCp = o.optInt("evalSwingCp", 0),
            createdAt = o.optLong("createdAt", 0L),
            reps = o.optInt("reps", 0),
            intervalDays = o.optInt("intervalDays", 1),
            easeFactor = o.optDouble("easeFactor", 2.5),
            nextReviewAt = o.optLong("nextReviewAt", 0L),
            lastReviewedAt = if (o.has("lastReviewedAt")) o.optLong("lastReviewedAt") else null,
            lapses = o.optInt("lapses", 0),
            status = o.optString("status", "new"),
            isSample = o.optBoolean("isSample", false)
        )
    }

    fun attemptToJson(a: PuzzleAttempt): String = JSONObject().apply {
        put("id", a.id); put("puzzleId", a.puzzleId); put("attemptedAt", a.attemptedAt)
        put("correct", a.correct); put("responseTimeMs", a.responseTimeMs)
        put("usedHint", a.usedHint); put("movePlayedUci", a.movePlayedUci)
        put("previousIntervalDays", a.previousIntervalDays); put("newIntervalDays", a.newIntervalDays)
    }.toString()

    fun jsonToAttempt(raw: String): PuzzleAttempt {
        val o = JSONObject(raw)
        return PuzzleAttempt(
            o.optString("id"), o.optString("puzzleId"), o.optLong("attemptedAt"),
            o.optBoolean("correct"), o.optLong("responseTimeMs"), o.optBoolean("usedHint"),
            o.optString("movePlayedUci"), o.optInt("previousIntervalDays", 1), o.optInt("newIntervalDays", 1)
        )
    }

    fun sessionToJson(s: TrainingSession): String = JSONObject().apply {
        put("id", s.id); put("date", s.date); put("category", s.category.code)
        put("minutes", s.minutes); put("notes", s.notes); put("completedAt", s.completedAt)
    }.toString()

    fun jsonToSession(raw: String): TrainingSession {
        val o = JSONObject(raw)
        return TrainingSession(
            o.optString("id"), o.optString("date"), TrainingCategory.fromCode(o.optString("category")),
            o.optInt("minutes", 0), o.optString("notes", ""), o.optLong("completedAt", 0L)
        )
    }

    fun openingToJson(e: OpeningEntry): String = JSONObject().apply {
        put("id", e.id); put("eco", e.eco); put("name", e.name); put("nameFa", e.nameFa)
        put("color", e.color.code.toString()); put("pgn", e.pgn); put("fen", e.fen)
        put("plansEn", e.plansEn); put("plansFa", e.plansFa)
        put("pawnStructureEn", e.pawnStructureEn); put("pawnStructureFa", e.pawnStructureFa)
        put("keyMovesSan", JSONArray(e.keyMovesSan)); put("notes", e.notes); put("createdAt", e.createdAt)
    }.toString()

    fun jsonToOpening(raw: String): OpeningEntry {
        val o = JSONObject(raw)
        val arr = o.optJSONArray("keyMovesSan") ?: JSONArray()
        return OpeningEntry(
            o.optString("id"), o.optString("eco"), o.optString("name"), o.optString("nameFa"),
            PieceColor.fromCode(o.optString("color")), o.optString("pgn"), o.optString("fen"),
            o.optString("plansEn"), o.optString("plansFa"), o.optString("pawnStructureEn"),
            o.optString("pawnStructureFa"), (0 until arr.length()).map { arr.optString(it) },
            o.optString("notes", ""), o.optLong("createdAt", 0L)
        )
    }

    fun snapshotToJson(s: ProgressSnapshot): String = JSONObject().apply {
        put("id", s.id); put("date", s.date); put("gamesAnalyzed", s.gamesAnalyzed)
        put("puzzlesSolved", s.puzzlesSolved); put("puzzleAccuracy", s.puzzleAccuracy)
        if (s.avgAccuracy != null) put("avgAccuracy", s.avgAccuracy) else put("avgAccuracy", JSONObject.NULL)
        s.ratingEstimate?.let { put("ratingEstimate", it) }
        put("trainingMinutes", s.trainingMinutes)
    }.toString()

    fun jsonToSnapshot(raw: String): ProgressSnapshot {
        val o = JSONObject(raw)
        return ProgressSnapshot(
            o.optString("id"), o.optString("date"), o.optInt("gamesAnalyzed"),
            o.optInt("puzzlesSolved"), o.optInt("puzzleAccuracy"),
            if (o.isNull("avgAccuracy")) null else o.optDouble("avgAccuracy"),
            if (o.has("ratingEstimate")) o.optInt("ratingEstimate") else null,
            o.optInt("trainingMinutes")
        )
    }

    fun prefsToJson(p: UserPreferences): String = JSONObject().apply {
        put("language", p.language.code)
        put("defaultDepth", p.defaultDepth)
        put("multiPv", p.multiPv)
        put("animationSpeed", p.animationSpeed.code)
        put("dailyTargetMinutes", p.dailyTargetMinutes)
        put("playerName", p.playerName)
        put("playerElo", p.playerElo)
        put("targetElo", p.targetElo)
        put("boardCoordinates", p.boardCoordinates)
        put("boardTheme", p.boardTheme)
        put("pieceSet", p.pieceSet)
        put("soundEnabled", p.soundEnabled)
        put("soundMoveEnabled", p.soundMoveEnabled)
        put("soundCaptureEnabled", p.soundCaptureEnabled)
        put("soundCheckEnabled", p.soundCheckEnabled)
        put("hapticsEnabled", p.hapticsEnabled)
        put("showArrows", p.showArrows)
        put("engineMode", p.engineMode)
        put("updatedAt", p.updatedAt)
    }.toString()

    fun jsonToPrefs(raw: String): UserPreferences {
        val o = JSONObject(raw)
        return UserPreferences(
            language = if (o.optString("language") == "en") Language.EN else Language.FA,
            defaultDepth = o.optInt("defaultDepth", 3).coerceIn(1, 16),
            multiPv = o.optInt("multiPv", 2).coerceIn(1, 3),
            animationSpeed = AnimationSpeed.fromCode(o.optString("animationSpeed")),
            dailyTargetMinutes = o.optInt("dailyTargetMinutes", 180).coerceIn(30, 480),
            playerName = o.optString("playerName", "Player"),
            playerElo = o.optInt("playerElo", 1400).coerceIn(400, 3000),
            targetElo = o.optInt("targetElo", 1800).coerceIn(400, 3000),
            boardCoordinates = o.optBoolean("boardCoordinates", true),
            boardTheme = o.optString("boardTheme", "9rdwe"),
            pieceSet = o.optString("pieceSet", "ejgfv"),
            soundEnabled = o.optBoolean("soundEnabled", true),
            soundMoveEnabled = o.optBoolean("soundMoveEnabled", true),
            soundCaptureEnabled = o.optBoolean("soundCaptureEnabled", true),
            soundCheckEnabled = o.optBoolean("soundCheckEnabled", true),
            hapticsEnabled = o.optBoolean("hapticsEnabled", true),
            showArrows = o.optBoolean("showArrows", true),
            engineMode = o.optString("engineMode", "auto"),
            updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
        )
    }

    fun openingPuzzleProgressToJson(p: OpeningPuzzleProgress): String = JSONObject().apply {
        put("rating", p.rating); put("peakRating", p.peakRating)
        put("attempts", p.attempts); put("cleanSolves", p.cleanSolves)
        put("currentStreak", p.currentStreak); put("bestStreak", p.bestStreak)
        put("selectedOpenings", JSONArray(p.selectedOpenings.toList()))
        put("stretchMode", p.stretchMode)
        put("recentIds", JSONArray(p.recentIds))
        put("byOpening", JSONObject().apply {
            p.byOpening.forEach { (k, v) ->
                put(k, JSONObject().apply {
                    put("attempts", v.attempts); put("cleanSolves", v.cleanSolves); put("hintsUsed", v.hintsUsed)
                })
            }
        })
    }.toString()

    fun jsonToOpeningPuzzleProgress(raw: String, fallbackElo: Int): OpeningPuzzleProgress {
        val o = JSONObject(raw)
        val sel = o.optJSONArray("selectedOpenings") ?: JSONArray()
        val rec = o.optJSONArray("recentIds") ?: JSONArray()
        val byOpObj = o.optJSONObject("byOpening") ?: JSONObject()
        val byOp = mutableMapOf<String, OpeningMasteryStats>()
        val keys = byOpObj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = byOpObj.optJSONObject(k) ?: continue
            byOp[k] = OpeningMasteryStats(v.optInt("attempts"), v.optInt("cleanSolves"), v.optInt("hintsUsed"))
        }
        return OpeningPuzzleProgress(
            rating = o.optInt("rating", fallbackElo),
            peakRating = o.optInt("peakRating", fallbackElo),
            attempts = o.optInt("attempts", 0),
            cleanSolves = o.optInt("cleanSolves", 0),
            currentStreak = o.optInt("currentStreak", 0),
            bestStreak = o.optInt("bestStreak", 0),
            selectedOpenings = (0 until sel.length()).map { sel.optString(it) }.toSet(),
            stretchMode = o.optBoolean("stretchMode", false),
            byOpening = byOp,
            recentIds = (0 until rec.length()).map { rec.optString(it) }
        )
    }
}
