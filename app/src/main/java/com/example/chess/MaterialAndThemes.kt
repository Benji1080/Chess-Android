package com.example.chess

import com.example.model.PieceColor
import com.example.model.PieceType
import com.example.model.StoredGame
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class BoardThemeDef(
    val id: String,
    val nameEn: String,
    val nameFa: String,
    val lightHex: Long,
    val darkHex: Long,
    val coordOnLightHex: Long,
    val coordOnDarkHex: Long
) {
    val assetPath: String get() = "file:///android_asset/chess-assets/boards/$id.webp"
}

data class PieceSetDef(
    val id: String,
    val nameEn: String,
    val nameFa: String
) {
    fun pieceAssetPath(color: PieceColor, type: PieceType): String =
        "file:///android_asset/chess-assets/pieces/$id/${color.code}${type.code}.png"
}

object ChessThemes {
    const val DEFAULT_BOARD_THEME = "9rdwe"
    const val DEFAULT_PIECE_SET = "ejgfv"

    val BOARD_THEMES: List<BoardThemeDef> = listOf(
        BoardThemeDef("9rdwe", "Green", "سبز کلاسیک", 0xFFEBECD0, 0xFF739552, 0xFF769656, 0xFFEEEED2),
        BoardThemeDef("walnut", "Walnut", "چوب گردو", 0xFFB99C77, 0xFF74543B, 0xFF74543B, 0xFFB99C77),
        BoardThemeDef("dark_wood", "Wood", "چوب تیره", 0xFFC6A876, 0xFF7E5836, 0xFF7E5836, 0xFFC6A876),
        BoardThemeDef("brown", "Brown", "قهوه‌ای", 0xFFEDD6B0, 0xFFB88762, 0xFFB88762, 0xFFEDD6B0),
        BoardThemeDef("tournament", "Tournament", "مسابقات", 0xFFEAEAE7, 0xFF32674B, 0xFF32674B, 0xFFEAEAE7),
        BoardThemeDef("icy_sea", "Icy Sea", "دریای یخی", 0xFFD1DEE3, 0xFF7FA0B5, 0xFF1F1E1B, 0xFF1F1E1B),
        BoardThemeDef("marble", "Marble", "مرمر", 0xFFC2BBA4, 0xFF706B66, 0xFF706B66, 0xFFC2BBA4),
        BoardThemeDef("blue", "Dark Blue", "آبی تیره", 0xFFEAE9D2, 0xFF4B7399, 0xFF4B7399, 0xFFEAE9D2),
        BoardThemeDef("stone", "Stone", "سنگی", 0xFFB3AFA8, 0xFF514F4E, 0xFF514F4E, 0xFFB3AFA8),
        BoardThemeDef("glass", "Glass", "شیشه‌ای", 0xFF717B8E, 0xFF29303D, 0xFF29303D, 0xFF717B8E),
        BoardThemeDef("purple", "Purple", "بنفش", 0xFFF0F1F0, 0xFF8476BA, 0xFF8476BA, 0xFFF0F1F0),
        BoardThemeDef("red", "Red", "قرمز", 0xFFF5DBC3, 0xFFBB5746, 0xFFBB5746, 0xFFF5DBC3)
    )

    val PIECE_SETS: List<PieceSetDef> = listOf(
        PieceSetDef("ejgfv", "Neo", "نئو"),
        PieceSetDef("alpha", "Alpha", "آلفا"),
        PieceSetDef("classic", "Classic", "کلاسیک"),
        PieceSetDef("wood", "Wood", "چوبی"),
        PieceSetDef("neo_wood", "Neo-Wood", "نئو چوبی"),
        PieceSetDef("bases", "Bases", "پایه‌ای"),
        PieceSetDef("club", "Club", "باشگاهی"),
        PieceSetDef("modern", "Modern", "مدرن"),
        PieceSetDef("icy_sea", "Icy Sea", "دریای یخی"),
        PieceSetDef("vintage", "Vintage", "وینتیج"),
        PieceSetDef("book", "Book", "کتابی")
    )

    fun getBoardTheme(id: String?): BoardThemeDef =
        BOARD_THEMES.find { it.id == id } ?: BOARD_THEMES.first()

    fun getPieceSet(id: String?): PieceSetDef =
        PIECE_SETS.find { it.id == id } ?: PIECE_SETS.first()
}

data class MaterialDiff(
    val capturedByWhite: List<PieceType> = emptyList(),
    val capturedByBlack: List<PieceType> = emptyList(),
    val whiteAdvantage: Int = 0,
    val whiteAhead: Int = 0,
    val blackAhead: Int = 0
)

private val PIECE_ORDER = listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT, PieceType.PAWN)
private val STARTING_COUNTS = mapOf(
    PieceType.QUEEN to 1,
    PieceType.ROOK to 2,
    PieceType.BISHOP to 2,
    PieceType.KNIGHT to 2,
    PieceType.PAWN to 8
)

fun computeMaterialDiff(fen: String): MaterialDiff {
    val game = try {
        ChessGame(fen)
    } catch (_: Exception) {
        return MaterialDiff()
    }
    val wCount = mutableMapOf<PieceType, Int>()
    val bCount = mutableMapOf<PieceType, Int>()
    for (i in 0..63) {
        val p = game.pieceAt(i) ?: continue
        if (p.type == PieceType.KING) continue
        if (p.color == PieceColor.WHITE) wCount[p.type] = (wCount[p.type] ?: 0) + 1
        else bCount[p.type] = (bCount[p.type] ?: 0) + 1
    }
    var wMat = 0
    var bMat = 0
    val capW = mutableListOf<PieceType>()
    val capB = mutableListOf<PieceType>()
    for (pt in PIECE_ORDER) {
        val wc = wCount[pt] ?: 0
        val bc = bCount[pt] ?: 0
        wMat += wc * pt.value
        bMat += bc * pt.value
        val start = STARTING_COUNTS[pt] ?: 0
        val missingB = (start - bc).coerceAtLeast(0)
        val missingW = (start - wc).coerceAtLeast(0)
        if (missingB > missingW) repeat(missingB - missingW) { capW.add(pt) }
        else if (missingW > missingB) repeat(missingW - missingB) { capB.add(pt) }
    }
    val adv = wMat - bMat
    return MaterialDiff(
        capturedByWhite = capW,
        capturedByBlack = capB,
        whiteAdvantage = adv,
        whiteAhead = if (adv > 0) adv else 0,
        blackAhead = if (adv < 0) -adv else 0
    )
}

fun materialForSide(fen: String, color: PieceColor): Int {
    val placement = fen.substringBefore(' ')
    var sum = 0
    for (ch in placement) {
        val pt = PieceType.fromCode(ch) ?: continue
        val isWhite = ch.isUpperCase()
        if ((color == PieceColor.WHITE && isWhite) || (color == PieceColor.BLACK && !isWhite)) {
            sum += pt.value
        }
    }
    return sum
}

fun todayIsoDate(): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return sdf.format(Date())
}

fun createStoredGameFromPgn(
    pgn: String,
    source: String = "pgn",
    playerColor: PieceColor? = null
): StoredGame? {
    val parsed = ChessGame.parsePgn(pgn) ?: return null
    val h = parsed.headers
    val idMatch = identifyOpening(parsed.sanMoves)
    val now = System.currentTimeMillis()
    val rawDate = h["Date"]?.replace('.', '-')?.take(10)
    val safeDate = if (rawDate != null && rawDate.matches(Regex("""\d{4}-\d{2}-\d{2}"""))) rawDate else todayIsoDate()
    val plyCount = parsed.sanMoves.size
    return StoredGame(
        id = "game_${UUID.randomUUID().toString().take(8)}",
        pgn = pgn.trim(),
        white = h["White"]?.ifBlank { "White" } ?: "White",
        black = h["Black"]?.ifBlank { "Black" } ?: "Black",
        whiteElo = h["WhiteElo"]?.toIntOrNull(),
        blackElo = h["BlackElo"]?.toIntOrNull(),
        result = parsed.result,
        date = safeDate,
        event = h["Event"],
        site = h["Site"],
        openingEco = h["ECO"] ?: idMatch.opening?.eco,
        openingName = h["Opening"] ?: idMatch.opening?.name,
        playerColor = playerColor,
        source = source,
        moveCount = (plyCount + 1) / 2,
        plyCount = plyCount,
        createdAt = now,
        updatedAt = now
    )
}
