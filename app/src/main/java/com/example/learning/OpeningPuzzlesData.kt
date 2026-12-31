package com.example.learning

import com.example.chess.ChessGame
import com.example.model.PieceColor
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

data class OpeningFamilyMeta(
    val id: String,
    val eco: String,
    val nameEn: String,
    val nameFa: String
)

data class OpeningPuzzleTemplate(
    val id: String,
    val opening: String,
    val eco: String,
    val rating: Int,
    val sideToMove: PieceColor,
    val setupPgn: String,
    val solutionSan: List<String>,
    val tagEn: String,
    val tagFa: String,
    val promptEn: String,
    val promptFa: String,
    val lessonEn: String,
    val lessonFa: String
)

data class CompiledOpeningPuzzleStep(
    val ply: Int,
    val color: PieceColor,
    val san: String,
    val uci: String,
    val from: String,
    val to: String,
    val fenBefore: String,
    val fenAfter: String
)

data class CompiledOpeningPuzzle(
    val id: String,
    val opening: String,
    val eco: String,
    val rating: Int,
    val sideToMove: PieceColor,
    val tagEn: String,
    val tagFa: String,
    val promptEn: String,
    val promptFa: String,
    val lessonEn: String,
    val lessonFa: String,
    val fen: String,
    val lastSetupFrom: String?,
    val lastSetupTo: String?,
    val steps: List<CompiledOpeningPuzzleStep>
)

data class OpeningMasteryStats(
    val attempts: Int = 0,
    val cleanSolves: Int = 0,
    val hintsUsed: Int = 0
)

data class OpeningPuzzleProgress(
    val rating: Int = 1400,
    val peakRating: Int = 1400,
    val attempts: Int = 0,
    val cleanSolves: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val selectedOpenings: Set<String> = emptySet(),
    val stretchMode: Boolean = false,
    val byOpening: Map<String, OpeningMasteryStats> = emptyMap(),
    val recentIds: List<String> = emptyList()
)

object OpeningPuzzlesData {
    val FAMILIES: List<OpeningFamilyMeta> = listOf(
        OpeningFamilyMeta("italian", "C50", "Italian Game", "گشایش ایتالیایی"),
        OpeningFamilyMeta("sicilian", "B20", "Sicilian Defense", "دفاع سیسیلی"),
        OpeningFamilyMeta("london", "D02", "London System", "سیستم لندن"),
        OpeningFamilyMeta("queens_gambit", "D06", "Queen's Gambit", "گامبی وزیر"),
        OpeningFamilyMeta("french", "C02", "French Defense", "دفاع فرانسوی"),
        OpeningFamilyMeta("caro_kann", "B12", "Caro-Kann Defense", "دفاع کارو-کان"),
        OpeningFamilyMeta("ruy_lopez", "C65", "Ruy Lopez", "روی لوپز"),
        OpeningFamilyMeta("kings_indian", "E90", "King's Indian", "هندی شاه")
    )

    private val TEMPLATES: List<OpeningPuzzleTemplate> = listOf(
        // Italian
        OpeningPuzzleTemplate("opz_it_legal", "italian", "C50", 1120, PieceColor.WHITE,
            "1. e4 e5 2. Nf3 Nc6 3. Bc4 d6 4. Nc3 Bg4 5. h3 Bh5",
            listOf("Nxe5", "Bxd1", "Bxf7+", "Ke7", "Nd5#"),
            "Légal Trap", "تله لِگال",
            "Black stayed pinned too long. Find the queen sacrifice that forces checkmate.",
            "فیل سیاه در h5 بیش از حد جلو مانده؛ قربانی درخشان وزیر برای مات اجباری را پیدا کنید.",
            "Nxe5 opens the f7 diagonal; if Bxd1, Bxf7+ Ke7 Nd5# is checkmate.",
            "با Nxe5 قطر f7 باز می‌شود؛ اگر سیاه وزیر را بزند، Bxf7+ و Nd5# مات می‌کند."),
        OpeningPuzzleTemplate("opz_it_center_fork", "italian", "C55", 1320, PieceColor.BLACK,
            "1. e4 e5 2. Nf3 Nc6 3. Bc4 Nf6 4. Nc3",
            listOf("Nxe4", "Nxe4", "d5"),
            "Center Fork Trick", "تکنیک چنگال مرکزی",
            "White allowed the classic Italian fork trick. Seize the center.",
            "سفید اجازه ترفند معروف مرکز را داد؛ با حرکت دقیق ابتکار عمل را بگیرید.",
            "Nxe4 followed by d5 forks c4 and e4, regaining the piece with a strong center.",
            "پس از Nxe4 و Nxe4، حرکت d5 همزمان به فیل c4 و اسب e4 حمله می‌کند."),
        OpeningPuzzleTemplate("opz_it_fried_liver", "italian", "C57", 1680, PieceColor.WHITE,
            "1. e4 e5 2. Nf3 Nc6 3. Bc4 Nf6 4. Ng5 d5 5. exd5 Nxd5",
            listOf("Nxf7", "Kxf7", "Qf3+"),
            "Fried Liver Attack", "حمله کبد سرخ‌شده",
            "5... Nxd5 allows a famous piece sacrifice against f7. Launch the attack.",
            "حرکت 5... Nxd5 اجازه قربانی معروف روی f7 را می‌دهد؛ حمله را آغاز کنید.",
            "Nxf7 drags the king out; Qf3+ double-attacks the king and pinned knight on d5.",
            "قربانی Nxf7 شاه سیاه را به مرکز می‌کشد و Qf3+ کیش و حمله دوگانه می‌سازد."),
        // Sicilian
        OpeningPuzzleTemplate("opz_sic_qa5_fork", "sicilian", "B60", 1180, PieceColor.BLACK,
            "1. e4 c5 2. Nf3 Nc6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 d6 6. Bg5 e6 7. Nxc6 bxc6 8. e5",
            listOf("Qa5"),
            "Pin & Double Attack", "آچمز و حمله دوگانه",
            "White pushed e5 too fast. Punish the uncastled king and exposed bishop on g5.",
            "سفید زودهنگام e5 بازی کرد؛ شاه بدون قلعه و فیل بی‌دفاع g5 را تنبیه کنید.",
            "Qa5 pins e5 to the king while attacking g5.",
            "حرکت Qa5 پیاده e5 را آچمز کرده و فیل g5 را هدف می‌گیرد."),
        OpeningPuzzleTemplate("opz_sic_ng4_trap", "sicilian", "B36", 1460, PieceColor.BLACK,
            "1. e4 c5 2. Nf3 Nc6 3. d4 cxd4 4. Nxd4 g6 5. c4 Bg7 6. Be3 Nf6 7. Nc3",
            listOf("Ng4"),
            "Maroczy Trap", "تله ماروتزی",
            "Find the sharp knight jump attacking Be3 and d4.",
            "پرش تاکتیکی اسب را پیدا کنید که فیل e3 و اسب d4 را زیر فشار می‌گذارد.",
            "Ng4 exploits pressure on d4: after Qxg4 Nxd4, Black gains initiative.",
            "با Ng4 پس از Qxg4 Nxd4 سیاه فشار سنگینی روی d4 وارد می‌کند."),
        OpeningPuzzleTemplate("opz_sic_bxe6", "sicilian", "B87", 1820, PieceColor.WHITE,
            "1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 e6 6. Bc4 a6 7. Bb3 Nbd7",
            listOf("Bxe6", "fxe6", "Nxe6"),
            "Sicilian Sacrifice", "قربانی سیسیلی در e6",
            "Spot the classic Sicilian strike on e6.",
            "ضربه کلاسیک روی خانه e6 را پیدا کنید.",
            "Bxe6 fxe6 Nxe6 wrecks the center and hits the queen with Nc7+ threats.",
            "قربانی Bxe6 و Nxe6 مرکز را فرو می‌ریزد و وزیر d8 را تهدید می‌کند."),
        // London
        OpeningPuzzleTemplate("opz_lon_nb5_trap", "london", "D02", 1080, PieceColor.WHITE,
            "1. d4 d5 2. Bf4 c5 3. e3 Qb6 4. Nc3 Qxb2",
            listOf("Nb5"),
            "Poisoned Pawn", "پیاده سمی b2",
            "Black grabbed b2. Threaten Nc7+ immediately.",
            "سیاه با طمع پیاده b2 را زد؛ حرکت کشنده اسب با تهدید Nc7+ را بیابید.",
            "Nb5 threatens the royal fork Nc7+ while preparing Rb1.",
            "با Nb5 تهدید چنگال Nc7+ ایجاد می‌شود و وزیر سیاه به دام می‌افتد."),
        OpeningPuzzleTemplate("opz_lon_ne5_outpost", "london", "D02", 1360, PieceColor.WHITE,
            "1. d4 d5 2. Bf4 Nf6 3. e3 e6 4. Nf3 Bd6 5. Bg3 O-O 6. Nbd2 c5 7. c3 Nc6 8. Bd3 b6",
            listOf("Ne5"),
            "Central Outpost", "پایگاه مرکزی e5",
            "Play the signature London move clamping down on the center.",
            "حرکت امضادار سیستم لندن را برای قفل کردن مرکز بازی کنید.",
            "Ne5 anchors the classic London outpost attacking c6.",
            "اسب e5 قلب ساختار لندن است و مسیر حمله جناح شاه را باز می‌کند."),
        OpeningPuzzleTemplate("opz_lon_bxh7", "london", "D02", 1740, PieceColor.WHITE,
            "1. d4 d5 2. Bf4 Nf6 3. e3 e6 4. Nf3 Bd6 5. Ne5 O-O 6. Bd3 b6 7. Nd2 Bb7 8. Qf3 Nbd7 9. Qh3 c5 10. c3 Rc8",
            listOf("Nxd7"),
            "Tactical Removal", "حذف مدافع کلیدی",
            "Win material by removing a key defender of d6 and h7.",
            "با حذف مدافع کلیدی خانه d6 و h7 برتری بگیرید.",
            "Nxd7 removes the defender guarding both d6 and h7.",
            "با Nxd7 مدافع اصلی خانه d6 و h7 حذف می‌شود."),
        // Queen's Gambit
        OpeningPuzzleTemplate("opz_qg_qf3_trap", "queens_gambit", "D20", 980, PieceColor.WHITE,
            "1. d4 d5 2. c4 dxc4 3. e3 b5 4. a4 c6 5. axb5 cxb5",
            listOf("Qf3"),
            "Opening Trap", "تله گامبی وزیر",
            "Punish the open a8-h1 diagonal immediately.",
            "قطر باز a8-h1 را فوراً تنبیه کنید.",
            "Qf3 attacks the undefended rook on a8, winning a piece.",
            "حرکت Qf3 مستقیم به رخ بی‌دفاع a8 حمله می‌کند."),
        OpeningPuzzleTemplate("opz_qg_elephant", "queens_gambit", "D52", 1380, PieceColor.BLACK,
            "1. d4 d5 2. c4 e6 3. Nc3 Nf6 4. Bg5 Nbd7 5. cxd5 exd5 6. Nxd5",
            listOf("Nxd5", "Bxd8", "Bb4+"),
            "Elephant Trap", "تله فیل",
            "White thought d5 was free due to the pin on f6. Prove them wrong.",
            "سفید تصور کرد پیاده d5 رایگان است؛ اشتباهش را اثبات کنید.",
            "Nxd5! Bxd8 Bb4+ wins a full piece.",
            "با Nxd5! و سپس Bb4+ سیاه یک سوار کامل جلو می‌افتد."),
        OpeningPuzzleTemplate("opz_qg_cambridge", "queens_gambit", "D52", 1710, PieceColor.BLACK,
            "1. d4 d5 2. c4 e6 3. Nc3 Nf6 4. Bg5 Nbd7 5. e3 c6 6. Nf3 Qa5 7. Nd2",
            listOf("Bb4"),
            "Cambridge Springs Pin", "آچمز کمبریج اسپرینگز",
            "Escalate the pin against the c3 knight immediately.",
            "فشار آچمز را روی اسب c3 تشدید کنید.",
            "Bb4 intensifies the pin alongside Qa5.",
            "با Bb4 همراه با وزیر a5، آچمز سنگینی روی c3 ایجاد می‌شود."),
        // French
        OpeningPuzzleTemplate("opz_fr_qb6", "french", "C02", 1040, PieceColor.BLACK,
            "1. e4 e6 2. d4 d5 3. e5 c5 4. c3 Nc6 5. Nf3",
            listOf("Qb6"),
            "French Pressure", "فشار کلاسیک فرانسوی",
            "Play the hallmark Advance French move attacking d4 and b2.",
            "حرکت کلیدی دفاع فرانسوی پیشروی را بازی کنید.",
            "Qb6 pressures d4 while eyeing b2.",
            "وزیر در b6 فشار مستقیم به d4 و b2 وارد می‌کند."),
        OpeningPuzzleTemplate("opz_fr_milner_barry", "french", "C02", 1440, PieceColor.BLACK,
            "1. e4 e6 2. d4 d5 3. e5 c5 4. c3 Nc6 5. Nf3 Qb6 6. Bd3 cxd4 7. cxd4 Bd7 8. O-O",
            listOf("Nxd4", "Nxd4", "Qxd4"),
            "Win the Base Pawn", "گرفتن پیاده مرکزی d4",
            "Double-check the defenders of d4 and grab the pawn.",
            "تعداد مدافعان d4 را بشمارید و پیاده را بزنید.",
            "The bishop on d3 blocks the queen, so Nxd4! wins a pawn.",
            "فیل d3 راه دفاع وزیر را بسته؛ بنابراین Nxd4! پیاده می‌برد."),
        OpeningPuzzleTemplate("opz_fr_greek_gift", "french", "C11", 1790, PieceColor.WHITE,
            "1. e4 e6 2. d4 d5 3. Nc3 Nf6 4. e5 Nfd7 5. Nf3 c5 6. dxc5 Nc6 7. Bf4 Bxc5 8. Bd3 O-O",
            listOf("Bxh7+", "Kxh7", "Ng5+"),
            "Greek Gift Sacrifice", "قربانی هدیه یونانی",
            "Unleash the famous sacrifice on h7.",
            "قربانی معروف هدیه یونانی را روی h7 اجرا کنید.",
            "Bxh7+ Kxh7 Ng5+ rips open Black's king before Qh5.",
            "قربانی Bxh7+ و سپس Ng5+ حمله کوبنده‌ای می‌سازد."),
        // Caro-Kann
        OpeningPuzzleTemplate("opz_ck_smothered", "caro_kann", "B17", 1020, PieceColor.WHITE,
            "1. e4 c6 2. d4 d5 3. Nc3 dxe4 4. Nxe4 Nd7 5. Qe2 Ngf6",
            listOf("Nd6#"),
            "Smothered Mate", "مات خفه‌شده کارو-کان",
            "Spot the instant checkmate in this opening blunder.",
            "مات فوری پنهان در این اشتباه کارو-کان را پیدا کنید.",
            "The e7 pawn is pinned by Qe2, making Nd6# smothered mate!",
            "پیاده e7 توسط وزیر آچمز است و Nd6# فوراً مات می‌کند!"),
        OpeningPuzzleTemplate("opz_ck_bf5", "caro_kann", "B12", 1300, PieceColor.BLACK,
            "1. e4 c6 2. d4 d5 3. e5",
            listOf("Bf5"),
            "Opening Principle", "اصل کلیدی کارو-کان",
            "Develop your light-squared bishop before closing the chain with e6.",
            "فیل روشن سیاه را پیش از بستن زنجیره با e6 خارج کنید.",
            "Bf5 avoids trapping the bishop inside the pawn chain.",
            "خروج فیل به f5 از محصور شدن آن جلوگیری می‌کند."),
        OpeningPuzzleTemplate("opz_ck_c5_break", "caro_kann", "B12", 1690, PieceColor.BLACK,
            "1. e4 c6 2. d4 d5 3. e5 Bf5 4. Nc3 e6 5. g4 Bg6 6. Nge2",
            listOf("c5"),
            "Central Counterpunch", "ضدحمله مرکزی",
            "White overextended with g4. Strike the center immediately.",
            "سفید با g4 جلو آمده است؛ بلافاصله به مرکز ضربه بزنید.",
            "c5 challenges d4 immediately.",
            "حرکت c5 فوراً d4 را زیر سؤال می‌برد."),
        // Ruy Lopez
        OpeningPuzzleTemplate("opz_rl_qd4_fork", "ruy_lopez", "C68", 1090, PieceColor.BLACK,
            "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Bxc6 dxc6 5. Nxe5",
            listOf("Qd4"),
            "Queen Double Attack", "حمله دوگانه وزیر",
            "Punish the greedy capture on e5.",
            "گرفتن عجولانه پیاده e5 را تنبیه کنید.",
            "Qd4 forks the knight on e5 and pawn on e4.",
            "حرکت Qd4 همزمان به اسب e5 و پیاده e4 حمله می‌کند."),
        OpeningPuzzleTemplate("opz_rl_noahs_ark", "ruy_lopez", "C71", 1480, PieceColor.BLACK,
            "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Ba4 d6 5. d4 b5 6. Bb3 Nxd4 7. Nxd4 exd4 8. Qxd4",
            listOf("c5", "Qd5", "Be6", "Qc6+", "Bd7", "Qd5", "c4"),
            "Noah's Ark Trap", "تله کشتی نوح",
            "Trap the White bishop on b3.",
            "تله کشتی نوح را برای به دام انداختن فیل b3 آغاز کنید.",
            "c5..Be6..c4 traps the bishop completely.",
            "با دنباله c5 و سپس c4 فیل سفید محاصره می‌شود."),
        OpeningPuzzleTemplate("opz_rl_re1_pin", "ruy_lopez", "C80", 1760, PieceColor.WHITE,
            "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Ba4 Nf6 5. O-O Nxe4 6. d4 exd4",
            listOf("Re1"),
            "E-File Pin", "آچمز در ستون e",
            "Exploit the open e-file against Black's king.",
            "از ستون باز e علیه شاه سیاه بهره ببرید.",
            "Re1 pins the e4 knight to the Black king.",
            "با Re1 اسب e4 روی شاه سیاه آچمز می‌شود."),
        // King's Indian
        OpeningPuzzleTemplate("opz_kid_e5_strike", "kings_indian", "E91", 1150, PieceColor.BLACK,
            "1. d4 Nf6 2. c4 g6 3. Nc3 Bg7 4. e4 d6 5. Nf3 O-O 6. Be2",
            listOf("e5"),
            "Core Break", "شکست مرکزی هندی شاه",
            "Strike White's center with the signature King's Indian blow.",
            "با ضربه کلاسیک هندی شاه مرکز سفید را به چالش بکشید.",
            "e5 contests the center and prepares kingside play.",
            "حرکت e5 مرکز را درگیر کرده و فیل g7 را فعال می‌کند."),
        OpeningPuzzleTemplate("opz_kid_nxe4_fork", "kings_indian", "E92", 1520, PieceColor.BLACK,
            "1. d4 Nf6 2. c4 g6 3. Nc3 Bg7 4. e4 d6 5. Nf3 O-O 6. Be2 e5 7. dxe5 dxe5 8. Qxd8 Rxd8 9. Nxe5",
            listOf("Nxe4"),
            "Endgame Tactic", "تاکتیک بازپس‌گیری",
            "Exploit the x-ray of the g7 bishop.",
            "از دید باز فیل g7 روی c3 استفاده کنید.",
            "Nxe4 uses the g7 bishop's diagonal to recover cleanly.",
            "با Nxe4 سیاه با برتری پوزیسیونی مهره را پس می‌گیرد."),
        OpeningPuzzleTemplate("opz_kid_f5_storm", "kings_indian", "E97", 1850, PieceColor.BLACK,
            "1. d4 Nf6 2. c4 g6 3. Nc3 Bg7 4. e4 d6 5. Nf3 O-O 6. Be2 e5 7. O-O Nc6 8. d5 Ne7 9. Ne1 Nd7 10. Be3",
            listOf("f5"),
            "Mar del Plata Attack", "حمله مار دل پلاتا",
            "Launch the kingside pawn storm.",
            "طوفان پیاده‌ای جناح شاه را آغاز کنید.",
            "f5 begins the famous Mar del Plata kingside attack.",
            "حرکت f5 آغاز حمله مشهور مار دل پلاتا است.")
    )

    val COMPILED: List<CompiledOpeningPuzzle> by lazy { compileAll() }

    private fun compileAll(): List<CompiledOpeningPuzzle> {
        val result = mutableListOf<CompiledOpeningPuzzle>()
        for (tpl in TEMPLATES) {
            val parsed = ChessGame.parsePgn(tpl.setupPgn) ?: continue
            val setupGame = parsed.finalGame
            val startFen = setupGame.toFen()
            if (setupGame.turn != tpl.sideToMove) continue
            val lastMove = parsed.moves.lastOrNull()
            val replay = ChessGame(startFen)
            val steps = mutableListOf<CompiledOpeningPuzzleStep>()
            var ok = true
            for (i in tpl.solutionSan.indices) {
                val applied = replay.moveSan(tpl.solutionSan[i])
                if (applied == null) {
                    ok = false
                    break
                }
                steps.add(
                    CompiledOpeningPuzzleStep(
                        ply = i,
                        color = applied.move.color,
                        san = applied.san,
                        uci = applied.move.uci,
                        from = applied.move.fromSq,
                        to = applied.move.toSq,
                        fenBefore = applied.fenBefore,
                        fenAfter = applied.fenAfter
                    )
                )
            }
            if (!ok || steps.isEmpty()) continue
            result.add(
                CompiledOpeningPuzzle(
                    id = tpl.id, opening = tpl.opening, eco = tpl.eco, rating = tpl.rating,
                    sideToMove = tpl.sideToMove, tagEn = tpl.tagEn, tagFa = tpl.tagFa,
                    promptEn = tpl.promptEn, promptFa = tpl.promptFa,
                    lessonEn = tpl.lessonEn, lessonFa = tpl.lessonFa,
                    fen = startFen, lastSetupFrom = lastMove?.fromSq, lastSetupTo = lastMove?.toSq,
                    steps = steps
                )
            )
        }
        return result
    }

    fun computeRatingDelta(playerRating: Int, puzzleRating: Int, outcome: String): Int {
        val expected = 1.0 / (1.0 + 10.0.pow((puzzleRating - playerRating) / 400.0))
        val actual = when (outcome) { "clean" -> 1.0; "hint" -> 0.55; else -> 0.0 }
        val k = when (outcome) { "clean" -> 28.0; "hint" -> 16.0; else -> 22.0 }
        val raw = (k * (actual - expected)).roundToInt()
        return when (outcome) {
            "clean" -> max(4, raw)
            "miss" -> min(-4, raw)
            else -> raw
        }
    }

    fun applyOutcome(prev: OpeningPuzzleProgress, puzzle: CompiledOpeningPuzzle, outcome: String): Pair<OpeningPuzzleProgress, Int> {
        val delta = computeRatingDelta(prev.rating, puzzle.rating, outcome)
        val nextRating = (prev.rating + delta).coerceIn(600, 2800)
        val isClean = outcome == "clean"
        val nextStreak = if (isClean) prev.currentStreak + 1 else 0
        val oldOp = prev.byOpening[puzzle.opening] ?: OpeningMasteryStats()
        val newOp = oldOp.copy(
            attempts = oldOp.attempts + 1,
            cleanSolves = oldOp.cleanSolves + (if (isClean) 1 else 0),
            hintsUsed = oldOp.hintsUsed + (if (outcome == "hint") 1 else 0)
        )
        val next = prev.copy(
            rating = nextRating,
            peakRating = max(prev.peakRating, nextRating),
            attempts = prev.attempts + 1,
            cleanSolves = prev.cleanSolves + (if (isClean) 1 else 0),
            currentStreak = nextStreak,
            bestStreak = max(prev.bestStreak, nextStreak),
            byOpening = prev.byOpening + (puzzle.opening to newOp),
            recentIds = (listOf(puzzle.id) + prev.recentIds.filter { it != puzzle.id }).take(6)
        )
        return next to delta
    }

    fun selectNext(pool: List<CompiledOpeningPuzzle>, progress: OpeningPuzzleProgress, excludeId: String? = null): CompiledOpeningPuzzle? {
        if (pool.isEmpty()) return null
        val scoped = if (progress.selectedOpenings.isNotEmpty()) pool.filter { it.opening in progress.selectedOpenings } else pool
        val base = scoped.ifEmpty { pool }
        val candidates = if (base.size > 1) base.filter { it.id != excludeId } else base
        val nonRecent = candidates.filter { it.id !in progress.recentIds.take(3) }
        val finalList = nonRecent.ifEmpty { candidates }
        val streakBoost = min(90, progress.currentStreak * 25)
        val target = progress.rating + (if (progress.stretchMode) 95 else 25) + streakBoost
        return finalList.minByOrNull { p ->
            val diff = p.rating - target
            val dist = if (diff >= 0) diff * 0.9 else abs(diff) * 1.15
            val opAttempts = progress.byOpening[p.opening]?.attempts ?: 0
            dist + opAttempts * 18.0
        } ?: finalList.first()
    }
}
