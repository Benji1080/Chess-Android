package com.example.chess

import com.example.model.PieceColor

data class BookOpening(
    val eco: String,
    val name: String,
    val nameFa: String,
    val moves: List<String>,
    val plansEn: String,
    val plansFa: String,
    val pawnStructureEn: String,
    val pawnStructureFa: String,
    val preferredColor: PieceColor
)

val OPENING_BOOK: List<BookOpening> = listOf(
    BookOpening(
        "C50", "Italian Game", "گشایش ایتالیایی",
        listOf("e4", "e5", "Nf3", "Nc6", "Bc4"),
        "Fight for the center with c3-d4, develop quickly, castle kingside, and target f7.",
        "مبارزه برای مرکز با c3-d4، گسترش سریع مهره‌ها، قلعه شاه و فشار بر خانه f7.",
        "Classical e4/e5 tension transitioning to d4 center break.",
        "تنش کلاسیک e4/e5 با گسست مرکزی d4.",
        PieceColor.WHITE
    ),
    BookOpening(
        "C54", "Giuoco Piano", "جیوکو پیانو (بازی آرام)",
        listOf("e4", "e5", "Nf3", "Nc6", "Bc4", "Bc5", "c3", "Nf6", "d3"),
        "Slow strategic maneuvering: Re1, Nbd2-f1-g3, preparing d4 or kingside expansion.",
        "مانور استراتژیک آرام: Re1 و Nbd2-f1-g3 برای آماده‌سازی d4 یا حمله در جناح شاه.",
        "Balanced e4/e5 with flexible d3/c3 support.",
        "ساختار متعادل e4/e5 با پشتیبانی انعطاف‌پذیر d3/c3.",
        PieceColor.WHITE
    ),
    BookOpening(
        "C60", "Ruy Lopez", "روی لوپز (اسپانیایی)",
        listOf("e4", "e5", "Nf3", "Nc6", "Bb5"),
        "Apply indirect pressure on the e5 pawn via the c6 knight while building a strong d4 center.",
        "فشار غیرمستقیم روی پیاده e5 از طریق اسب c6 و ساخت مرکز قدرتمند با d4.",
        "Long-term central tension; closed structures favor maneuvering.",
        "تنش طولانی‌مدت در مرکز؛ ساختارهای بسته مناسب مانوردهی هستند.",
        PieceColor.WHITE
    ),
    BookOpening(
        "C42", "Petrov's Defense", "دفاع پتروف",
        listOf("e4", "e5", "Nf3", "Nf6"),
        "Solid symmetrical counterplay targeting e4 immediately; simplify carefully.",
        "ضدحمله متقارن و مستحکم با حمله فوری به پیاده e4.",
        "Symmetrical open e-file.",
        "ستون باز و متقارن e.",
        PieceColor.BLACK
    ),
    BookOpening(
        "B20", "Sicilian Defense", "دفاع سیسیلی",
        listOf("e4", "c5"),
        "Imbalanced counterattacking defense aiming for queenside play along the c-file.",
        "دفاع نامتعادل و تهاجمی با برنامه بازی در جناح وزیر و ستون c.",
        "Asymmetrical c5 vs e4 yielding winning chances for both sides.",
        "ساختار نامتقارن c5 در برابر e4 با شانس برد برای هر دو طرف.",
        PieceColor.BLACK
    ),
    BookOpening(
        "B90", "Sicilian Najdorf", "سیسیلی نجدورف",
        listOf("e4", "c5", "Nf3", "d6", "d4", "cxd4", "Nxd4", "Nf6", "Nc3", "a6"),
        "Flexible dynamic structure controlling b5 and preparing e5 or b5 counterplay.",
        "ساختار منعطف و پویا برای کنترل b5 و آماده‌سازی ضدحمله با e5 یا b5.",
        "Small center (d6/e6 or d6/e5) vs White space advantage.",
        "مرکز کوچک در برابر برتری فضایی سفید.",
        PieceColor.BLACK
    ),
    BookOpening(
        "B33", "Sicilian Sveshnikov", "سیسیلی سوشنیکوف",
        listOf("e4", "c5", "Nf3", "Nc6", "d4", "cxd4", "Nxd4", "Nf6", "Nc3", "e5"),
        "Fight actively with bishop pair and f5 break while tolerating the weak d5 square.",
        "مبارزه فعال با جفت فیل و گسست f5 در ازای پذیرش ضعف خانه d5.",
        "Fixed outpost d5 vs dynamic kingside/central play.",
        "پایگاه d5 در برابر بازی پویا در مرکز و جناح شاه.",
        PieceColor.BLACK
    ),
    BookOpening(
        "C00", "French Defense", "دفاع فرانسوی",
        listOf("e4", "e6"),
        "Challenge White's d4 center with c5 and sometimes f6; solve the light-squared bishop.",
        "چالش علیه پیاده d4 سفید با c5 و f6؛ حل مشکل فیل خانه‌های روشن.",
        "Locked d4/e5 vs d5/e6 pawn chains.",
        "زنجیره پیاده‌ای قفل‌شده d4/e5 در برابر d5/e6.",
        PieceColor.BLACK
    ),
    BookOpening(
        "C02", "French Advance", "فرانسوی پیشروی",
        listOf("e4", "e6", "d4", "d5", "e5"),
        "White gains space on the kingside; Black immediately pressures d4 via c5, Nc6, Qb6.",
        "سفید فضا در جناح شاه می‌گیرد و سیاه فوراً با c5 و Qb6 به d4 فشار می‌آورد.",
        "Classic locked chain where base attacks (d4 vs f7) dominate.",
        "زنجیره کلاسیک قفل‌شده با حمله به پایه پیاده‌ها.",
        PieceColor.WHITE
    ),
    BookOpening(
        "B10", "Caro-Kann Defense", "دفاع کارو-کان",
        listOf("e4", "c6"),
        "Solid center fight keeping the light-squared bishop outside the pawn chain.",
        "مبارزه مستحکم برای مرکز با بیرون نگه داشتن فیل خانه‌های روشن.",
        "Compact structure leading to favorable endgames.",
        "ساختار فشرده و مناسب برای آخربازی.",
        PieceColor.BLACK
    ),
    BookOpening(
        "D02", "London System", "سیستم لندن",
        listOf("d4", "d5", "Nf3", "Nf6", "Bf4"),
        "Reliable pyramid setup (c3-d4-e3) securing the dark-squared bishop outside the chain.",
        "چیدمان هرمی مطمئن (c3-d4-e3) با فیل تیره بیرون از زنجیره پیاده‌ای.",
        "Solid d4/e3/c3 Slav-like triangle.",
        "مثلث مستحکم d4/e3/c3.",
        PieceColor.WHITE
    ),
    BookOpening(
        "D06", "Queen's Gambit", "گامبی وزیر",
        listOf("d4", "d5", "c4"),
        "Deflect Black's d5 pawn to dominate the center with e4 and open lines.",
        "منحرف کردن پیاده d5 سیاه برای کنترل مرکز و باز کردن ستون‌ها.",
        "Classical d4/c4 pressure vs d5.",
        "فشار کلاسیک d4/c4 در برابر d5.",
        PieceColor.WHITE
    ),
    BookOpening(
        "D30", "Queen's Gambit Declined", "گامبی وزیر ردمحور",
        listOf("d4", "d5", "c4", "e6"),
        "Hold the d5 anchor firmly; prepare c5 or e5 breaks after safe development.",
        "حفظ محکم پیاده d5 و آماده‌سازی گسست‌های c5 یا e5 پس از گسترش.",
        "Carlsbad-style minority attack themes.",
        "طرح‌های حمله اقلیت در ساختار کارلسباد.",
        PieceColor.BLACK
    ),
    BookOpening(
        "D10", "Slav Defense", "دفاع اسلاو",
        listOf("d4", "d5", "c4", "c6"),
        "Support d5 solidly with c6 while keeping the c8 bishop free.",
        "پشتیبانی محکم از d5 با c6 و آزاد نگه داشتن فیل c8.",
        "Compact solid center.",
        "مرکز فشرده و مستحکم.",
        PieceColor.BLACK
    ),
    BookOpening(
        "E60", "King's Indian Defense", "دفاع هندی شاه",
        listOf("d4", "Nf6", "c4", "g6"),
        "Allow White a broad center and counterattack sharply with e5/f5 or c5.",
        "اجازه ساخت مرکز وسیع به سفید و ضدحمله تیز با e5/f5 یا c5.",
        "Opposite-side attacking races when center closes.",
        "رقابت حمله‌ای در جناحین مخالف پس از بسته شدن مرکز.",
        PieceColor.BLACK
    ),
    BookOpening(
        "E20", "Nimzo-Indian Defense", "دفاع نیمزوهندی",
        listOf("d4", "Nf6", "c4", "e6", "Nc3", "Bb4"),
        "Control e4 immediately by pinning the c3 knight; flexible pawn structure.",
        "کنترل فوری e4 با آچمز کردن اسب c3.",
        "Often doubled c-pawns traded for bishop pair.",
        "پیاده دوبله ستون c در برابر جفت فیل.",
        PieceColor.BLACK
    ),
    BookOpening(
        "A10", "English Opening", "گشایش انگلیسی",
        listOf("c4"),
        "Flexible flank control over d5, often transposing to favorable d4 systems.",
        "کنترل منعطف جناحی روی خانه d5 با امکان تبدیل به سیستم‌های d4.",
        "Reversed Sicilian or symmetrical structures.",
        "ساختار سیسیلی معکوس یا متقارن.",
        PieceColor.WHITE
    ),
    BookOpening(
        "B01", "Scandinavian Defense", "دفاع اسکاندیناوی",
        listOf("e4", "d5"),
        "Immediate central challenge opening the d-file; avoid losing tempos with the queen.",
        "چالش فوری مرکزی؛ از دست دادن تمپو با وزیر را به حداقل برسانید.",
        "Open d- and e-files; solid Caro-like e6/c6 shell.",
        "ستون‌های نیمه‌باز و پوسته مستحکم e6/c6.",
        PieceColor.BLACK
    ),
    BookOpening(
        "C45", "Scotch Game", "گشایش اسکاتلندی",
        listOf("e4", "e5", "Nf3", "Nc6", "d4"),
        "Open the center early to seize active piece play and space.",
        "باز کردن زودهنگام مرکز برای کسب فضای بیشتر و بازی فعال مهره‌ها.",
        "Open central diagonals with fast piece contact.",
        "قطرهای مرکزی باز با درگیری سریع مهره‌ها.",
        PieceColor.WHITE
    ),
    BookOpening(
        "D00", "Queen's Pawn Opening", "گشایش پیاده وزیر",
        listOf("d4", "d5"),
        "Solid classical center contest with smooth piece development.",
        "رقابت کلاسیک و متعادل در مرکز با گسترش روان مهره‌ها.",
        "Central d4/d5 anchor.",
        "تکیه‌گاه مرکزی d4/d5.",
        PieceColor.WHITE
    ),
    BookOpening(
        "C20", "King's Pawn Opening", "گشایش پیاده شاه",
        listOf("e4", "e5"),
        "Classical fight for center control, piece activity, and rapid castling.",
        "نبرد کلاسیک برای کنترل مرکز، فعالیت مهره‌ها و قلعه سریع.",
        "Open e4/e5 tension.",
        "تنش باز e4/e5.",
        PieceColor.WHITE
    )
)

data class OpeningMatch(val opening: BookOpening?, val bookDepthPly: Int)

fun identifyOpening(sanMoves: List<String>): OpeningMatch {
    var bestMatch: BookOpening? = null
    var bestLen = 0
    for (entry in OPENING_BOOK) {
        if (entry.moves.size > sanMoves.size) continue
        var match = true
        for (i in entry.moves.indices) {
            if (sanMoves[i] != entry.moves[i]) {
                match = false
                break
            }
        }
        if (match && entry.moves.size > bestLen) {
            bestLen = entry.moves.size
            bestMatch = entry
        }
    }
    return OpeningMatch(bestMatch, bestLen)
}

fun isBookMove(sanMovesUpToPly: List<String>): Boolean {
    if (sanMovesUpToPly.isEmpty() || sanMovesUpToPly.size > 14) return false
    for (entry in OPENING_BOOK) {
        if (entry.moves.size < sanMovesUpToPly.size) continue
        var ok = true
        for (i in sanMovesUpToPly.indices) {
            if (entry.moves[i] != sanMovesUpToPly[i]) {
                ok = false
                break
            }
        }
        if (ok) return true
    }
    return false
}
