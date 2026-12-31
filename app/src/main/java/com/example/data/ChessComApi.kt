package com.example.data

import com.example.chess.createStoredGameFromPgn
import com.example.model.PieceColor
import com.example.model.StoredGame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class ChessComProfile(
    val username: String,
    val displayName: String,
    val title: String? = null,
    val avatarUrl: String? = null,
    val followers: Int = 0
)

data class ChessComFetchResult(
    val profile: ChessComProfile,
    val games: List<StoredGame>
)

sealed class ChessComError(val messageFa: String, val messageEn: String) : Exception(messageEn) {
    data object InvalidUsername : ChessComError(
        "نام کاربری نامعتبر است (۲ تا ۳۲ حرف انگلیسی، عدد، - یا _).",
        "Invalid username (2–32 letters, numbers, '-' or '_')."
    )
    data class NotFound(val username: String) : ChessComError(
        "کاربر «$username» در Chess.com پیدا نشد.",
        "Player '$username' was not found on Chess.com."
    )
    data object RateLimited : ChessComError(
        "درخواست‌های زیاد به Chess.com ارسال شده؛ لطفاً چند ثانیه بعد دوباره تلاش کنید.",
        "Chess.com rate limit reached. Please retry in a few seconds."
    )
    data class NoGamesFound(val username: String) : ChessComError(
        "هیچ بازی استاندارد با PGN برای «$username» یافت نشد.",
        "No standard chess games with PGN were found for '$username'."
    )
    data class Network(val detail: String) : ChessComError(
        "خطا در اتصال به Chess.com: $detail",
        "Could not connect to Chess.com: $detail"
    )
}

/**
 * Zero-dependency client for the official Chess.com Public Data API (no API key required).
 */
object ChessComApi {
    private const val BASE_URL = "https://api.chess.com/pub"
    private const val USER_AGENT = "ChessEvolutionAI/1.0 (Android; local-chess-trainer)"
    private val USERNAME_REGEX = Regex("^[A-Za-z0-9_-]{2,32}$")

    fun normalizeUsername(raw: String): String =
        raw.trim().removePrefix("@").trim()

    fun isLikelyUsername(raw: String): Boolean =
        USERNAME_REGEX.matches(normalizeUsername(raw))

    private fun httpGetJson(urlString: String): Pair<Int, String> {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = if (stream != null) {
                BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { it.readText() }
            } else {
                ""
            }
            code to body
        } finally {
            conn.disconnect()
        }
    }

    suspend fun fetchProfile(rawUsername: String): Result<ChessComProfile> = withContext(Dispatchers.IO) {
        val username = normalizeUsername(rawUsername)
        if (!USERNAME_REGEX.matches(username)) {
            return@withContext Result.failure(ChessComError.InvalidUsername)
        }
        val encoded = URLEncoder.encode(username.lowercase(), StandardCharsets.UTF_8.name())
        try {
            val (code, body) = httpGetJson("$BASE_URL/player/$encoded")
            when (code) {
                404 -> Result.failure(ChessComError.NotFound(username))
                429 -> Result.failure(ChessComError.RateLimited)
                in 200..299 -> {
                    val obj = JSONObject(body)
                    val uname = obj.optString("username", username)
                    val display = obj.optString("name", "").ifBlank { uname }
                    val title = obj.optString("title", "").ifBlank { null }
                    val avatar = obj.optString("avatar", "").ifBlank { null }
                    val followers = obj.optInt("followers", 0)
                    Result.success(ChessComProfile(uname, display, title, avatar, followers))
                }
                else -> Result.failure(ChessComError.Network("HTTP $code"))
            }
        } catch (e: Exception) {
            Result.failure(ChessComError.Network(e.localizedMessage ?: "Connection failed"))
        }
    }

    suspend fun fetchRecentGames(rawUsername: String, limit: Int = 20): Result<ChessComFetchResult> =
        withContext(Dispatchers.IO) {
            val username = normalizeUsername(rawUsername)
            if (!USERNAME_REGEX.matches(username)) {
                return@withContext Result.failure(ChessComError.InvalidUsername)
            }
            val safeLimit = limit.coerceIn(1, 60)
            val profile = fetchProfile(username).getOrElse { return@withContext Result.failure(it) }
            val encoded = URLEncoder.encode(username.lowercase(), StandardCharsets.UTF_8.name())

            try {
                val (archCode, archBody) = httpGetJson("$BASE_URL/player/$encoded/games/archives")
                if (archCode == 404) return@withContext Result.failure(ChessComError.NotFound(username))
                if (archCode == 429) return@withContext Result.failure(ChessComError.RateLimited)
                if (archCode !in 200..299) {
                    return@withContext Result.failure(ChessComError.Network("HTTP $archCode"))
                }

                val archivesArr = JSONObject(archBody).optJSONArray("archives")
                    ?: return@withContext Result.failure(ChessComError.NoGamesFound(profile.username))
                if (archivesArr.length() == 0) {
                    return@withContext Result.failure(ChessComError.NoGamesFound(profile.username))
                }

                val collected = mutableListOf<StoredGame>()
                val seenUrls = mutableSetOf<String>()
                var monthsScanned = 0
                val maxMonths = 6

                for (i in archivesArr.length() - 1 downTo 0) {
                    if (collected.size >= safeLimit || monthsScanned >= maxMonths) break
                    val monthUrl = archivesArr.optString(i, "")
                    if (!monthUrl.startsWith("https://api.chess.com/pub/")) continue
                    monthsScanned++

                    val (gCode, gBody) = httpGetJson(monthUrl)
                    if (gCode == 429) return@withContext Result.failure(ChessComError.RateLimited)
                    if (gCode !in 200..299) continue

                    val gamesArr = JSONObject(gBody).optJSONArray("games") ?: continue
                    for (j in gamesArr.length() - 1 downTo 0) {
                        if (collected.size >= safeLimit) break
                        val gObj = gamesArr.optJSONObject(j) ?: continue
                        val rules = gObj.optString("rules", "chess")
                        if (rules != "chess") continue
                        val pgn = gObj.optString("pgn", "").trim()
                        if (pgn.isEmpty()) continue

                        val gameUrl = gObj.optString("url", "")
                        if (gameUrl.isNotEmpty() && !seenUrls.add(gameUrl)) continue

                        val whiteObj = gObj.optJSONObject("white")
                        val blackObj = gObj.optJSONObject("black")
                        val whiteName = whiteObj?.optString("username", "") ?: ""
                        val blackName = blackObj?.optString("username", "") ?: ""
                        val playerColor = when {
                            whiteName.equals(profile.username, ignoreCase = true) -> PieceColor.WHITE
                            blackName.equals(profile.username, ignoreCase = true) -> PieceColor.BLACK
                            else -> null
                        }

                        val stored = runCatching {
                            createStoredGameFromPgn(pgn, source = "chess.com", playerColor = playerColor)
                        }.getOrNull() ?: continue

                        val fallbackOpening = stored.openingName ?: extractOpeningFromEcoUrl(
                            pgn,
                            gObj.optString("eco", "")
                        )
                        val endTimeSec = gObj.optLong("end_time", 0L)
                        val enriched = stored.copy(
                            openingName = fallbackOpening,
                            site = stored.site ?: "Chess.com",
                            whiteElo = stored.whiteElo ?: whiteObj?.optInt("rating", 0)?.takeIf { it > 0 },
                            blackElo = stored.blackElo ?: blackObj?.optInt("rating", 0)?.takeIf { it > 0 },
                            createdAt = if (endTimeSec > 0L) endTimeSec * 1000L else stored.createdAt
                        )
                        if (enriched.plyCount > 0) {
                            collected.add(enriched)
                        }
                    }
                }

                if (collected.isEmpty()) {
                    return@withContext Result.failure(ChessComError.NoGamesFound(profile.username))
                }
                Result.success(ChessComFetchResult(profile = profile, games = collected))
            } catch (e: Exception) {
                Result.failure(ChessComError.Network(e.localizedMessage ?: "Connection failed"))
            }
        }

    private fun extractOpeningFromEcoUrl(pgn: String, jsonEcoUrl: String): String? {
        val headerMatch = Regex("""\[ECOUrl\s+"([^"]+)"\]""").find(pgn)?.groupValues?.getOrNull(1)
        val rawUrl = headerMatch ?: jsonEcoUrl
        if (!rawUrl.contains("/openings/")) return null
        val slug = rawUrl.substringAfter("/openings/").substringBefore('?')
        if (slug.isBlank()) return null
        return slug.replace('-', ' ').split(' ').take(4).joinToString(" ").trim().ifBlank { null }
    }
}
