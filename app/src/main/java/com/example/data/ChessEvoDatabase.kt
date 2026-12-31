package com.example.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "games")
data class GameEntity(
    @PrimaryKey val id: String,
    val createdAt: Long,
    val json: String
)

@Entity(tableName = "puzzles")
data class PuzzleEntity(
    @PrimaryKey val id: String,
    val createdAt: Long,
    val json: String
)

@Entity(tableName = "puzzle_attempts")
data class PuzzleAttemptEntity(
    @PrimaryKey val id: String,
    val puzzleId: String,
    val attemptedAt: Long,
    val json: String
)

@Entity(tableName = "training_sessions")
data class TrainingSessionEntity(
    @PrimaryKey val id: String,
    val date: String,
    val completedAt: Long,
    val json: String
)

@Entity(tableName = "openings")
data class OpeningEntity(
    @PrimaryKey val id: String,
    val eco: String,
    val json: String
)

@Entity(tableName = "progress_snapshots")
data class ProgressSnapshotEntity(
    @PrimaryKey val id: String,
    val date: String,
    val json: String
)

@Entity(tableName = "kv_store")
data class KvEntity(
    @PrimaryKey val key: String,
    val value: String
)

@Dao
interface ChessEvoDao {
    @Query("SELECT * FROM games ORDER BY createdAt DESC")
    fun observeGames(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games ORDER BY createdAt DESC")
    suspend fun getGames(): List<GameEntity>

    @Query("SELECT COUNT(*) FROM games")
    suspend fun countGames(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGame(entity: GameEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGames(entities: List<GameEntity>)

    @Query("DELETE FROM games WHERE id = :id")
    suspend fun deleteGame(id: String)

    @Query("DELETE FROM games")
    suspend fun clearGames()

    @Query("SELECT * FROM puzzles ORDER BY createdAt DESC")
    fun observePuzzles(): Flow<List<PuzzleEntity>>

    @Query("SELECT * FROM puzzles ORDER BY createdAt DESC")
    suspend fun getPuzzles(): List<PuzzleEntity>

    @Query("SELECT COUNT(*) FROM puzzles")
    suspend fun countPuzzles(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPuzzle(entity: PuzzleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPuzzles(entities: List<PuzzleEntity>)

    @Query("DELETE FROM puzzles WHERE id = :id")
    suspend fun deletePuzzle(id: String)

    @Query("DELETE FROM puzzles")
    suspend fun clearPuzzles()

    @Query("SELECT * FROM puzzle_attempts ORDER BY attemptedAt DESC")
    fun observeAttempts(): Flow<List<PuzzleAttemptEntity>>

    @Query("SELECT * FROM puzzle_attempts ORDER BY attemptedAt DESC")
    suspend fun getAttempts(): List<PuzzleAttemptEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttempt(entity: PuzzleAttemptEntity)

    @Query("DELETE FROM puzzle_attempts WHERE puzzleId = :puzzleId")
    suspend fun deleteAttemptsForPuzzle(puzzleId: String)

    @Query("DELETE FROM puzzle_attempts")
    suspend fun clearAttempts()

    @Query("SELECT * FROM training_sessions ORDER BY completedAt DESC")
    fun observeSessions(): Flow<List<TrainingSessionEntity>>

    @Query("SELECT * FROM training_sessions ORDER BY completedAt DESC")
    suspend fun getSessions(): List<TrainingSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(entity: TrainingSessionEntity)

    @Query("DELETE FROM training_sessions WHERE id = :id")
    suspend fun deleteSession(id: String)

    @Query("DELETE FROM training_sessions")
    suspend fun clearSessions()

    @Query("SELECT * FROM openings ORDER BY eco ASC")
    fun observeOpenings(): Flow<List<OpeningEntity>>

    @Query("SELECT * FROM openings ORDER BY eco ASC")
    suspend fun getOpenings(): List<OpeningEntity>

    @Query("SELECT COUNT(*) FROM openings")
    suspend fun countOpenings(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOpening(entity: OpeningEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOpenings(entities: List<OpeningEntity>)

    @Query("DELETE FROM openings WHERE id = :id")
    suspend fun deleteOpening(id: String)

    @Query("DELETE FROM openings")
    suspend fun clearOpenings()

    @Query("SELECT * FROM progress_snapshots ORDER BY date ASC")
    fun observeSnapshots(): Flow<List<ProgressSnapshotEntity>>

    @Query("SELECT * FROM progress_snapshots ORDER BY date ASC")
    suspend fun getSnapshots(): List<ProgressSnapshotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSnapshot(entity: ProgressSnapshotEntity)

    @Query("DELETE FROM progress_snapshots")
    suspend fun clearSnapshots()

    @Query("SELECT value FROM kv_store WHERE `key` = :key LIMIT 1")
    suspend fun getKv(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putKv(entity: KvEntity)

    @Query("DELETE FROM kv_store")
    suspend fun clearKv()
}

@Database(
    entities = [
        GameEntity::class,
        PuzzleEntity::class,
        PuzzleAttemptEntity::class,
        TrainingSessionEntity::class,
        OpeningEntity::class,
        ProgressSnapshotEntity::class,
        KvEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ChessEvoDatabase : RoomDatabase() {
    abstract fun dao(): ChessEvoDao
}
