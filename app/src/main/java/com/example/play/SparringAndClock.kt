package com.example.play

import com.example.chess.ChessGame
import com.example.chess.todayIsoDate
import com.example.engine.scoreToMoverCp
import com.example.model.EngineLine
import com.example.model.PieceColor
import com.example.model.StoredGame
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.random.Random

data class SparringTier(
    val id: String,
    val approxElo: Int,
    val nameFa: String,
    val nameEn: String,
    val labelFa: String,
    val labelEn: String,
    val depth: Int,
    val multiPv: Int,
    val timeoutMs: Long,
    val maxCpDrop: Double,
    val varietyChance: Double,
    val slipChance: Double
)

data class TimeControlPreset(
    val id: String,
    val category: String,
    val labelFa: String,
    val labelEn: String,
    val baseSeconds: Int,
    val incrementSeconds: Int
)

object SparringAndClock {
    val SPARRING_TIERS: List<SparringTier> = listOf(
        SparringTier("beginner", 600, "مبتدی", "Beginner", "مناسب شروع و یادگیری اصول اولیه", "Relaxed sparring for fundamentals", 1, 3, 800L, 380.0, 0.65, 0.35),
        SparringTier("novice", 950, "تازه‌کار", "Novice", "اشتباهات انسانی برای تمرین تاکتیک", "Human-like slips to spot tactics", 2, 3, 1200L, 240.0, 0.50, 0.14),
        SparringTier("club", 1300, "باشگاهی", "Club", "بازی متعادل برای تمرین جدی", "Solid everyday club challenge", 2, 3, 1800L, 130.0, 0.35, 0.0),
        SparringTier("intermediate", 1650, "متوسط", "Intermediate", "محاسبه دقیق‌تر و تنبیه اشتباهات", "Sharper play that punishes blunders", 3, 2, 2400L, 65.0, 0.20, 0.0),
        SparringTier("advanced", 2000, "پیشرفته", "Advanced", "بازی قوی و منظم", "Strong positional and tactical play", 3, 1, 3200L, 0.0, 0.0, 0.0),
        SparringTier("master", 2400, "استاد", "Master", "قوی‌ترین انتخاب موتور محلی", "Maximum local engine strength", 4, 1, 4500L, 0.0, 0.0, 0.0)
    )

    val TIME_CONTROLS: List<TimeControlPreset> = listOf(
        TimeControlPreset("untimed", "untimed", "بدون زمان", "Untimed", 0, 0),
        TimeControlPreset("blitz_3_2", "blitz", "بلیتز 3+2", "Blitz 3+2", 180, 2),
        TimeControlPreset("blitz_5_0", "blitz", "بلیتز 5+0", "Blitz 5+0", 300, 0),
        TimeControlPreset("rapid_10_0", "rapid", "رپید 10+0", "Rapid 10+0", 600, 0),
        TimeControlPreset("rapid_15_10", "rapid", "رپید 15+10", "Rapid 15+10", 900, 10),
        TimeControlPreset("classical_30_0", "classical", "کلاسیک 30+0", "Classical 30+0", 1800, 0)
    )

    fun getTier(id: String): SparringTier = SPARRING_TIERS.find { it.id == id } ?: SPARRING_TIERS[2]
    fun getTimeControl(id: String): TimeControlPreset = TIME_CONTROLS.find { it.id == id } ?: TIME_CONTROLS[0]

    fun chooseBotMove(
        fen: String,
        lines: List<EngineLine>,
        fallbackBestUci: String?,
        tier: SparringTier,
        rng: Random = Random.Default
    ): String? {
        val g = try { ChessGame(fen) } catch (_: Exception) { return fallbackBestUci }
        val legal = g.legalMoves()
        if (legal.isEmpty()) return null
        val legalSet = legal.map { it.uci }.toSet()

        if (tier.slipChance > 0 && rng.nextDouble() < tier.slipChance && legal.size > 2) {
            val safe = legal.filter { m ->
                g.makeMoveInternal(m)
                val mateNow = g.isCheckmate()
                val allowsMate1 = !mateNow && g.legalMoves().any { r ->
                    g.makeMoveInternal(r)
                    val mm = g.isCheckmate()
                    g.unmakeMoveInternal()
                    mm
                }
                g.unmakeMoveInternal()
                mateNow || !allowsMate1
            }
            val pool = safe.ifEmpty { legal }
            return pool.random(rng).uci
        }

        val validLines = lines.filter { it.pvUci.firstOrNull() in legalSet }.sortedBy { it.multipv }
        if (validLines.isEmpty()) {
            return if (fallbackBestUci in legalSet) fallbackBestUci else legal.random(rng).uci
        }
        if (tier.varietyChance <= 0 || validLines.size == 1 || rng.nextDouble() >= tier.varietyChance) {
            return validLines.first().pvUci.first()
        }
        val bestCp = scoreToMoverCp(validLines.first().score, g.turn)
        val alts = validLines.drop(1).filter { bestCp - scoreToMoverCp(it.score, g.turn) <= tier.maxCpDrop }
        return if (alts.isEmpty()) validLines.first().pvUci.first() else alts.random(rng).pvUci.first()
    }

    fun formatClockMs(ms: Long): String {
        val clamped = max(0L, ms)
        if (clamped < 10_000L) {
            val secs = clamped / 1000.0
            return "0:%04.1f".format(secs)
        }
        val totalSecs = ceil(clamped / 1000.0).toLong()
        val mins = floor(totalSecs / 60.0).toLong()
        val secs = totalSecs % 60L
        return "%02d:%02d".format(mins, secs)
    }

    fun buildSparringStoredGame(
        game: ChessGame,
        playerColor: PieceColor,
        playerName: String,
        playerElo: Int,
        tier: SparringTier,
        result: String
    ): StoredGame {
        val now = System.currentTimeMillis()
        val dateStr = todayIsoDate()
        val botLabel = "Engine ~${tier.approxElo} (${tier.nameEn})"
        val safePlayer = playerName.trim().ifBlank { "Player" }
        val white = if (playerColor == PieceColor.WHITE) safePlayer else botLabel
        val black = if (playerColor == PieceColor.BLACK) safePlayer else botLabel
        val headers = linkedMapOf(
            "Event" to "Sparring vs $botLabel",
            "Site" to "Chess Evolution AI (Local)",
            "Date" to dateStr.replace("-", "."),
            "White" to white,
            "Black" to black,
            "Result" to result
        )
        val plyCount = game.getSanHistory().size
        return StoredGame(
            id = "spar_${UUID.randomUUID().toString().take(8)}",
            pgn = game.toPgn(headers, result),
            white = white,
            black = black,
            whiteElo = if (playerColor == PieceColor.WHITE) playerElo else tier.approxElo,
            blackElo = if (playerColor == PieceColor.BLACK) playerElo else tier.approxElo,
            result = result,
            date = dateStr,
            event = "Sparring vs $botLabel",
            site = "Local Engine",
            playerColor = playerColor,
            source = "sparring",
            moveCount = (plyCount + 1) / 2,
            plyCount = plyCount,
            createdAt = now,
            updatedAt = now
        )
    }
}
