package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import com.example.audio.ChessSoundPlayer
import com.example.chess.createStoredGameFromPgn
import com.example.chess.todayIsoDate
import com.example.data.ChessEvoDatabase
import com.example.data.ChessEvoRepository
import com.example.engine.EvolutionPuzzleEngine
import com.example.engine.analyzeStoredGame
import com.example.learning.OpeningPuzzleProgress
import com.example.learning.OpeningPuzzlesData
import com.example.learning.SpacedRepetition
import com.example.learning.TrainingPlanner
import com.example.model.AnalyzedMove
import com.example.model.NavRoute
import com.example.model.OpeningEntry
import com.example.model.PersonalPuzzle
import com.example.model.ProgressSnapshot
import com.example.model.PuzzleAttempt
import com.example.model.StoredGame
import com.example.model.TrainingCategory
import com.example.model.TrainingSession
import com.example.model.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class AnalysisProgressState(
    val running: Boolean = false,
    val gameId: String? = null,
    val done: Int = 0,
    val total: Int = 0,
    val latestMove: AnalyzedMove? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = Room.databaseBuilder(
        application,
        ChessEvoDatabase::class.java,
        "chess_evolution_ai.db"
    ).build()
    val repository = ChessEvoRepository(db.dao())

    private val _prefs = MutableStateFlow(UserPreferences())
    val prefs: StateFlow<UserPreferences> = _prefs.asStateFlow()

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private val _currentRoute = MutableStateFlow(NavRoute.DASHBOARD)
    val currentRoute: StateFlow<NavRoute> = _currentRoute.asStateFlow()

    private val _routeStack = MutableStateFlow<List<NavRoute>>(emptyList())

    private val _activeGameId = MutableStateFlow<String?>(null)
    val activeGameId: StateFlow<String?> = _activeGameId.asStateFlow()

    private val _openingPuzzleProgress = MutableStateFlow(OpeningPuzzleProgress())
    val openingPuzzleProgress: StateFlow<OpeningPuzzleProgress> = _openingPuzzleProgress.asStateFlow()

    private val _masteredCheckmates = MutableStateFlow<Set<String>>(emptySet())
    val masteredCheckmates: StateFlow<Set<String>> = _masteredCheckmates.asStateFlow()

    private val _analysisProgress = MutableStateFlow(AnalysisProgressState())
    val analysisProgress: StateFlow<AnalysisProgressState> = _analysisProgress.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private var analysisJob: Job? = null

    val games: StateFlow<List<StoredGame>> = repository.gamesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val puzzles: StateFlow<List<PersonalPuzzle>> = repository.puzzlesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val attempts: StateFlow<List<PuzzleAttempt>> = repository.attemptsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sessions: StateFlow<List<TrainingSession>> = repository.sessionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val openings: StateFlow<List<OpeningEntry>> = repository.openingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val snapshots: StateFlow<List<ProgressSnapshot>> = repository.snapshotsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val duePuzzlesCount: StateFlow<Int> = puzzles
        .combine(_ready) { list, _ -> list.count { SpacedRepetition.isPuzzleDue(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureSeeded()
            val loadedPrefs = repository.loadPreferences()
            _prefs.value = loadedPrefs
            syncSoundPrefs(loadedPrefs)
            _openingPuzzleProgress.value = repository.loadOpeningPuzzleProgress(loadedPrefs.playerElo)
            _masteredCheckmates.value = repository.loadMasteredCheckmates()
            _ready.value = true
        }
    }

    private fun syncSoundPrefs(p: UserPreferences) {
        ChessSoundPlayer.soundEnabled = p.soundEnabled
        ChessSoundPlayer.moveEnabled = p.soundMoveEnabled
        ChessSoundPlayer.captureEnabled = p.soundCaptureEnabled
        ChessSoundPlayer.checkEnabled = p.soundCheckEnabled
        ChessSoundPlayer.hapticsEnabled = p.hapticsEnabled
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun navigate(route: NavRoute) {
        if (_currentRoute.value == route) return
        _routeStack.value = (_routeStack.value + _currentRoute.value).takeLast(12)
        _currentRoute.value = route
    }

    fun navigateBack(): Boolean {
        val stack = _routeStack.value
        if (stack.isNotEmpty()) {
            _currentRoute.value = stack.last()
            _routeStack.value = stack.dropLast(1)
            return true
        }
        if (_currentRoute.value != NavRoute.DASHBOARD) {
            _currentRoute.value = NavRoute.DASHBOARD
            return true
        }
        return false
    }

    fun openGameForAnalysis(gameId: String) {
        _activeGameId.value = gameId
        navigate(NavRoute.ANALYSIS)
    }

    fun selectActiveGame(gameId: String) {
        _activeGameId.value = gameId
    }

    fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
        val next = transform(_prefs.value).copy(updatedAt = System.currentTimeMillis())
        _prefs.value = next
        syncSoundPrefs(next)
        viewModelScope.launch(Dispatchers.IO) {
            repository.savePreferences(next)
        }
    }

    fun saveGame(game: StoredGame, openAnalysis: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveGame(game)
            repository.syncTodaySnapshot(_prefs.value.playerElo)
            _activeGameId.value = game.id
            if (openAnalysis) {
                navigate(NavRoute.ANALYSIS)
            }
        }
    }

    fun importPgns(rawPgn: String): Int {
        val blocks = com.example.chess.ChessGame.splitMultiPgn(rawPgn)
        val parsed = blocks.mapNotNull { createStoredGameFromPgn(it, source = "pgn") }
        if (parsed.isEmpty()) return 0
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveGames(parsed)
            _activeGameId.value = parsed.first().id
            repository.syncTodaySnapshot(_prefs.value.playerElo)
        }
        return parsed.size
    }

    fun deleteGame(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteGame(id)
            if (_activeGameId.value == id) _activeGameId.value = null
            repository.syncTodaySnapshot(_prefs.value.playerElo)
        }
    }

    fun runFullAnalysis(game: StoredGame, depth: Int = _prefs.value.defaultDepth) {
        analysisJob?.cancel()
        analysisJob = viewModelScope.launch {
            _analysisProgress.value = AnalysisProgressState(running = true, gameId = game.id, done = 0, total = game.plyCount)
            try {
                val analyzed = withContext(Dispatchers.Default) {
                    analyzeStoredGame(game, depth = depth.coerceIn(1, 3)) { done, total, latest ->
                        _analysisProgress.value = AnalysisProgressState(true, game.id, done, total, latest)
                    }
                }
                withContext(Dispatchers.IO) {
                    repository.saveGame(analyzed)
                    repository.syncTodaySnapshot(_prefs.value.playerElo)
                }
                _analysisProgress.value = AnalysisProgressState(running = false)
            } catch (_: Exception) {
                _analysisProgress.value = AnalysisProgressState(running = false)
            }
        }
    }

    fun cancelAnalysis() {
        analysisJob?.cancel()
        _analysisProgress.value = AnalysisProgressState(running = false)
    }

    fun extractPuzzlesFromGame(game: StoredGame): Int {
        val existing = puzzles.value
        val newPuzzles = EvolutionPuzzleEngine.extractPuzzlesFromGame(game, existing, _prefs.value.playerElo)
        if (newPuzzles.isNotEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.savePuzzles(newPuzzles)
            }
        }
        return newPuzzles.size
    }

    fun recordPuzzleAttempt(
        puzzle: PersonalPuzzle,
        correct: Boolean,
        responseTimeMs: Long,
        usedHint: Boolean,
        movePlayedUci: String
    ) {
        val sched = SpacedRepetition.computeNextReviewSchedule(puzzle, correct, responseTimeMs, usedHint)
        val updatedPuzzle = puzzle.copy(
            reps = sched.reps,
            intervalDays = sched.intervalDays,
            easeFactor = sched.easeFactor,
            nextReviewAt = sched.nextReviewAt,
            lastReviewedAt = sched.lastReviewedAt,
            lapses = sched.lapses,
            status = sched.status
        )
        val attempt = PuzzleAttempt(
            id = "att_${UUID.randomUUID().toString().take(8)}",
            puzzleId = puzzle.id,
            attemptedAt = System.currentTimeMillis(),
            correct = correct,
            responseTimeMs = responseTimeMs,
            usedHint = usedHint,
            movePlayedUci = movePlayedUci,
            previousIntervalDays = puzzle.intervalDays,
            newIntervalDays = sched.intervalDays
        )
        viewModelScope.launch(Dispatchers.IO) {
            repository.savePuzzle(updatedPuzzle)
            repository.saveAttempt(attempt)
            repository.syncTodaySnapshot(_prefs.value.playerElo)
        }
    }

    fun deletePuzzle(id: String) {
        viewModelScope.launch(Dispatchers.IO) { repository.deletePuzzle(id) }
    }

    fun clearAllPuzzles() {
        viewModelScope.launch(Dispatchers.IO) { repository.clearAllPuzzles() }
    }

    fun updateOpeningPuzzleProgress(next: OpeningPuzzleProgress) {
        _openingPuzzleProgress.value = next
        viewModelScope.launch(Dispatchers.IO) { repository.saveOpeningPuzzleProgress(next) }
    }

    fun markCheckmateMastered(stageId: String) {
        val next = _masteredCheckmates.value + stageId
        _masteredCheckmates.value = next
        viewModelScope.launch(Dispatchers.IO) { repository.saveMasteredCheckmates(next) }
    }

    fun logTrainingSession(category: TrainingCategory, minutes: Int, notes: String = "") {
        val session = TrainingSession(
            id = "ses_${UUID.randomUUID().toString().take(8)}",
            date = todayIsoDate(),
            category = category,
            minutes = minutes.coerceAtLeast(1),
            notes = notes.trim(),
            completedAt = System.currentTimeMillis()
        )
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveSession(session)
            repository.syncTodaySnapshot(_prefs.value.playerElo)
        }
    }

    fun deleteTrainingSession(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteSession(id)
            repository.syncTodaySnapshot(_prefs.value.playerElo)
        }
    }

    fun saveOpening(entry: OpeningEntry) {
        viewModelScope.launch(Dispatchers.IO) { repository.saveOpening(entry) }
    }

    fun deleteOpening(id: String) {
        viewModelScope.launch(Dispatchers.IO) { repository.deleteOpening(id) }
    }

    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) { repository.exportBackupJson() }

    suspend fun restoreBackupJson(raw: String): Result<Triple<Int, Int, Int>> = withContext(Dispatchers.IO) {
        runCatching {
            val res = repository.restoreBackupJson(raw)
            val p = repository.loadPreferences()
            _prefs.value = p
            syncSoundPrefs(p)
            res
        }
    }

    fun wipeAllData() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.wipeAllData()
            val p = repository.loadPreferences()
            _prefs.value = p
            _openingPuzzleProgress.value = OpeningPuzzleProgress(rating = p.playerElo, peakRating = p.playerElo)
            _masteredCheckmates.value = emptySet()
            _activeGameId.value = null
            syncSoundPrefs(p)
        }
    }

    fun currentDailyPlan(
        sessionList: List<TrainingSession>,
        puzzleList: List<PersonalPuzzle>,
        attemptList: List<PuzzleAttempt>,
        targetMinutes: Int
    ) = TrainingPlanner.generateDailyTrainingPlan(
        date = todayIsoDate(),
        totalTargetMinutes = targetMinutes,
        sessionsToday = sessionList.filter { it.date == todayIsoDate() },
        puzzles = puzzleList,
        attempts = attemptList,
        dueCount = puzzleList.count { SpacedRepetition.isPuzzleDue(it) }
    )
}
