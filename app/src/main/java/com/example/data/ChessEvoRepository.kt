package com.example.data

import com.example.chess.todayIsoDate
import com.example.content.CurriculumData
import com.example.learning.OpeningPuzzleProgress
import com.example.model.OpeningEntry
import com.example.model.PersonalPuzzle
import com.example.model.ProgressSnapshot
import com.example.model.PuzzleAttempt
import com.example.model.StoredGame
import com.example.model.TrainingSession
import com.example.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

class ChessEvoRepository(private val dao: ChessEvoDao) {
    val gamesFlow: Flow<List<StoredGame>> =
        dao.observeGames().map { list -> list.mapNotNull { runCatching { JsonCodec.jsonToGame(it.json) }.getOrNull() } }

    val puzzlesFlow: Flow<List<PersonalPuzzle>> =
        dao.observePuzzles().map { list -> list.mapNotNull { runCatching { JsonCodec.jsonToPuzzle(it.json) }.getOrNull() } }

    val attemptsFlow: Flow<List<PuzzleAttempt>> =
        dao.observeAttempts().map { list -> list.mapNotNull { runCatching { JsonCodec.jsonToAttempt(it.json) }.getOrNull() } }

    val sessionsFlow: Flow<List<TrainingSession>> =
        dao.observeSessions().map { list -> list.mapNotNull { runCatching { JsonCodec.jsonToSession(it.json) }.getOrNull() } }

    val openingsFlow: Flow<List<OpeningEntry>> =
        dao.observeOpenings().map { list -> list.mapNotNull { runCatching { JsonCodec.jsonToOpening(it.json) }.getOrNull() } }

    val snapshotsFlow: Flow<List<ProgressSnapshot>> =
        dao.observeSnapshots().map { list -> list.mapNotNull { runCatching { JsonCodec.jsonToSnapshot(it.json) }.getOrNull() } }

    suspend fun ensureSeeded() {
        if (dao.getKv(KEY_PREFS) == null) {
            savePreferences(UserPreferences())
        }
        if (dao.countGames() == 0) {
            val games = CurriculumData.buildSampleGames()
            dao.upsertGames(games.map { GameEntity(it.id, it.createdAt, JsonCodec.gameToJson(it)) })
        }
        val puzzlesSeeded = dao.getKv(KEY_PUZZLES_SEEDED) == "1"
        if (dao.countPuzzles() > 0) {
            if (!puzzlesSeeded) dao.putKv(KvEntity(KEY_PUZZLES_SEEDED, "1"))
        } else if (!puzzlesSeeded) {
            val puzzles = CurriculumData.buildSamplePuzzles()
            dao.upsertPuzzles(puzzles.map { PuzzleEntity(it.id, it.createdAt, JsonCodec.puzzleToJson(it)) })
            dao.putKv(KvEntity(KEY_PUZZLES_SEEDED, "1"))
        }
        if (dao.countOpenings() == 0) {
            val ops = CurriculumData.starterRepertoire()
            dao.upsertOpenings(ops.map { OpeningEntity(it.id, it.eco, JsonCodec.openingToJson(it)) })
        }
    }

    suspend fun loadPreferences(): UserPreferences {
        val raw = dao.getKv(KEY_PREFS) ?: return UserPreferences()
        return runCatching { JsonCodec.jsonToPrefs(raw) }.getOrDefault(UserPreferences())
    }

    suspend fun savePreferences(prefs: UserPreferences) {
        val updated = prefs.copy(updatedAt = System.currentTimeMillis())
        dao.putKv(KvEntity(KEY_PREFS, JsonCodec.prefsToJson(updated)))
    }

    suspend fun loadOpeningPuzzleProgress(defaultElo: Int): OpeningPuzzleProgress {
        val raw = dao.getKv(KEY_OPENING_PUZZLES) ?: return OpeningPuzzleProgress(rating = defaultElo, peakRating = defaultElo)
        return runCatching { JsonCodec.jsonToOpeningPuzzleProgress(raw, defaultElo) }
            .getOrDefault(OpeningPuzzleProgress(rating = defaultElo, peakRating = defaultElo))
    }

    suspend fun saveOpeningPuzzleProgress(progress: OpeningPuzzleProgress) {
        dao.putKv(KvEntity(KEY_OPENING_PUZZLES, JsonCodec.openingPuzzleProgressToJson(progress)))
    }

    suspend fun loadMasteredCheckmates(): Set<String> {
        val raw = dao.getKv(KEY_CHECKMATES) ?: return emptySet()
        return raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }

    suspend fun saveMasteredCheckmates(ids: Set<String>) {
        dao.putKv(KvEntity(KEY_CHECKMATES, ids.joinToString(",")))
    }

    suspend fun saveGame(game: StoredGame) {
        dao.upsertGame(GameEntity(game.id, game.createdAt, JsonCodec.gameToJson(game)))
    }

    suspend fun saveGames(games: List<StoredGame>) {
        dao.upsertGames(games.map { GameEntity(it.id, it.createdAt, JsonCodec.gameToJson(it)) })
    }

    suspend fun deleteGame(id: String) = dao.deleteGame(id)

    suspend fun savePuzzle(puzzle: PersonalPuzzle) {
        dao.upsertPuzzle(PuzzleEntity(puzzle.id, puzzle.createdAt, JsonCodec.puzzleToJson(puzzle)))
    }

    suspend fun savePuzzles(puzzles: List<PersonalPuzzle>) {
        dao.upsertPuzzles(puzzles.map { PuzzleEntity(it.id, it.createdAt, JsonCodec.puzzleToJson(it)) })
    }

    suspend fun deletePuzzle(id: String) {
        dao.putKv(KvEntity(KEY_PUZZLES_SEEDED, "1"))
        dao.deletePuzzle(id)
        dao.deleteAttemptsForPuzzle(id)
    }

    suspend fun clearAllPuzzles() {
        dao.putKv(KvEntity(KEY_PUZZLES_SEEDED, "1"))
        dao.clearPuzzles()
        dao.clearAttempts()
    }

    suspend fun saveAttempt(attempt: PuzzleAttempt) {
        dao.upsertAttempt(PuzzleAttemptEntity(attempt.id, attempt.puzzleId, attempt.attemptedAt, JsonCodec.attemptToJson(attempt)))
    }

    suspend fun saveSession(session: TrainingSession) {
        dao.upsertSession(TrainingSessionEntity(session.id, session.date, session.completedAt, JsonCodec.sessionToJson(session)))
    }

    suspend fun deleteSession(id: String) = dao.deleteSession(id)

    suspend fun saveOpening(entry: OpeningEntry) {
        dao.upsertOpening(OpeningEntity(entry.id, entry.eco, JsonCodec.openingToJson(entry)))
    }

    suspend fun deleteOpening(id: String) = dao.deleteOpening(id)

    suspend fun syncTodaySnapshot(elo: Int) {
        val date = todayIsoDate()
        val games = dao.getGames().mapNotNull { runCatching { JsonCodec.jsonToGame(it.json) }.getOrNull() }
        val attempts = dao.getAttempts().mapNotNull { runCatching { JsonCodec.jsonToAttempt(it.json) }.getOrNull() }
        val sessions = dao.getSessions().mapNotNull { runCatching { JsonCodec.jsonToSession(it.json) }.getOrNull() }
        val analyzed = games.filter { it.summary != null }
        val avgAcc = if (analyzed.isNotEmpty()) {
            analyzed.sumOf { (it.summary!!.whiteAccuracy + it.summary!!.blackAccuracy) / 2.0 } / analyzed.size
        } else null
        val correct = attempts.count { it.correct }
        val pAcc = if (attempts.isNotEmpty()) ((correct.toDouble() / attempts.size) * 100).toInt() else 0
        val todayMin = sessions.filter { it.date == date }.sumOf { it.minutes }
        val snap = ProgressSnapshot("snap_$date", date, analyzed.size, correct, pAcc, avgAcc, elo, todayMin)
        dao.upsertSnapshot(ProgressSnapshotEntity(snap.id, snap.date, JsonCodec.snapshotToJson(snap)))
    }

    suspend fun exportBackupJson(): String {
        val games = dao.getGames().map { JSONObject(it.json) }
        val puzzles = dao.getPuzzles().map { JSONObject(it.json) }
        val attempts = dao.getAttempts().map { JSONObject(it.json) }
        val sessions = dao.getSessions().map { JSONObject(it.json) }
        val openings = dao.getOpenings().map { JSONObject(it.json) }
        val snaps = dao.getSnapshots().map { JSONObject(it.json) }
        return JSONObject().apply {
            put("app", "chess-evolution-ai")
            put("schemaVersion", 1)
            put("exportedAt", System.currentTimeMillis())
            put("games", JSONArray(games))
            put("puzzles", JSONArray(puzzles))
            put("puzzleAttempts", JSONArray(attempts))
            put("trainingSessions", JSONArray(sessions))
            put("openings", JSONArray(openings))
            put("progressSnapshots", JSONArray(snaps))
            put("preferences", JSONObject(JsonCodec.prefsToJson(loadPreferences())))
            dao.getKv(KEY_OPENING_PUZZLES)?.let { put("openingPuzzles", JSONObject(it)) }
            dao.getKv(KEY_CHECKMATES)?.let { put("checkmatesMastered", it) }
        }.toString(2)
    }

    suspend fun restoreBackupJson(raw: String): Triple<Int, Int, Int> {
        val o = JSONObject(raw)
        require(o.optString("app") == "chess-evolution-ai") { "Backup does not belong to Chess Evolution AI." }
        val gamesArr = o.optJSONArray("games") ?: JSONArray()
        val puzzlesArr = o.optJSONArray("puzzles") ?: JSONArray()
        val attemptsArr = o.optJSONArray("puzzleAttempts") ?: JSONArray()
        val sessionsArr = o.optJSONArray("trainingSessions") ?: JSONArray()
        val openingsArr = o.optJSONArray("openings") ?: JSONArray()
        val snapsArr = o.optJSONArray("progressSnapshots") ?: JSONArray()

        val gEntities = (0 until gamesArr.length()).mapNotNull { i ->
            val obj = gamesArr.optJSONObject(i) ?: return@mapNotNull null
            val j = obj.toString()
            runCatching { val g = JsonCodec.jsonToGame(j); GameEntity(g.id, g.createdAt, j) }.getOrNull()
        }
        val pEntities = (0 until puzzlesArr.length()).mapNotNull { i ->
            val obj = puzzlesArr.optJSONObject(i) ?: return@mapNotNull null
            val j = obj.toString()
            runCatching { val p = JsonCodec.jsonToPuzzle(j); PuzzleEntity(p.id, p.createdAt, j) }.getOrNull()
        }
        val aEntities = (0 until attemptsArr.length()).mapNotNull { i ->
            val obj = attemptsArr.optJSONObject(i) ?: return@mapNotNull null
            val j = obj.toString()
            runCatching { val a = JsonCodec.jsonToAttempt(j); PuzzleAttemptEntity(a.id, a.puzzleId, a.attemptedAt, j) }.getOrNull()
        }
        val sEntities = (0 until sessionsArr.length()).mapNotNull { i ->
            val obj = sessionsArr.optJSONObject(i) ?: return@mapNotNull null
            val j = obj.toString()
            runCatching { val s = JsonCodec.jsonToSession(j); TrainingSessionEntity(s.id, s.date, s.completedAt, j) }.getOrNull()
        }
        val oEntities = (0 until openingsArr.length()).mapNotNull { i ->
            val obj = openingsArr.optJSONObject(i) ?: return@mapNotNull null
            val j = obj.toString()
            runCatching { val e = JsonCodec.jsonToOpening(j); OpeningEntity(e.id, e.eco, j) }.getOrNull()
        }
        val snapEntities = (0 until snapsArr.length()).mapNotNull { i ->
            val obj = snapsArr.optJSONObject(i) ?: return@mapNotNull null
            val j = obj.toString()
            runCatching { val s = JsonCodec.jsonToSnapshot(j); ProgressSnapshotEntity(s.id, s.date, j) }.getOrNull()
        }
        if (gEntities.isNotEmpty()) dao.upsertGames(gEntities)
        if (pEntities.isNotEmpty()) dao.upsertPuzzles(pEntities)
        aEntities.forEach { dao.upsertAttempt(it) }
        sEntities.forEach { dao.upsertSession(it) }
        if (oEntities.isNotEmpty()) dao.upsertOpenings(oEntities)
        snapEntities.forEach { dao.upsertSnapshot(it) }
        o.optJSONObject("preferences")?.let { p ->
            savePreferences(JsonCodec.jsonToPrefs(p.toString()))
        }
        o.optJSONObject("openingPuzzles")?.let { op ->
            dao.putKv(KvEntity(KEY_OPENING_PUZZLES, op.toString()))
        }
        if (o.has("checkmatesMastered")) {
            dao.putKv(KvEntity(KEY_CHECKMATES, o.optString("checkmatesMastered", "")))
        }
        return Triple(gEntities.size, pEntities.size, sEntities.size)
    }

    suspend fun wipeAllData() {
        dao.clearGames()
        dao.clearPuzzles()
        dao.clearAttempts()
        dao.clearSessions()
        dao.clearOpenings()
        dao.clearSnapshots()
        dao.clearKv()
        ensureSeeded()
    }

    companion object {
        private const val KEY_PREFS = "prefs_v1"
        private const val KEY_PUZZLES_SEEDED = "puzzles_seeded_v1"
        private const val KEY_OPENING_PUZZLES = "opening_puzzles_v1"
        private const val KEY_CHECKMATES = "checkmates_mastered_v1"
    }
}
