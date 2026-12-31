package com.example.content

import com.example.chess.createStoredGameFromPgn
import com.example.model.EndgameLesson
import com.example.model.OpeningEntry
import com.example.model.PersonalPuzzle
import com.example.model.PieceColor
import com.example.model.StoredGame
import com.example.model.TacticalTheme

object CurriculumData {
    val ENDGAME_LESSONS: List<EndgameLesson> = listOf(
        EndgameLesson(
            "end_lucena", "Rook Endings",
            "Lucena Position (Building the Bridge)", "پوزیسیون لوسنا (ساختن پل)",
            "intermediate", "1K1k4/1P6/8/8/8/8/r7/4R3 w - - 0 1", PieceColor.WHITE,
            "White to move and win by cutting off the Black king and building a bridge.",
            "نوبت سفید: با بریدن شاه سیاه و ساختن پل، بازی را ببرید.",
            "Play Re4/Rf4 (4th rank bridge) after driving the Black king back to shield checks from behind.",
            "رخ را در عرض چهارم آماده کنید تا پس از خروج شاه از مقابل پیاده، کیش‌های عمودی رخ حریف را مسدود نمایید.",
            listOf("Re4", "Ra1", "Rd4+", "Ke7", "Kc7"), "win"
        ),
        EndgameLesson(
            "end_philidor", "Rook Endings",
            "Philidor Position (Third-Rank Defense)", "پوزیسیون فیلیدور (دفاع در عرض سوم)",
            "foundation", "4k3/8/4K3/4P3/8/r7/8/4R3 b - - 0 1", PieceColor.BLACK,
            "Black to move and draw by holding the third rank against the pawn advance.",
            "نوبت سیاه: با کنترل عرض سوم، جلوی پیشروی پیاده را بگیرید و مساوی کنید.",
            "Keep the rook along the 6th rank (3rd from Black's side). Once White pushes e6, drop to a1 for checks from behind.",
            "رخ را روی عرض ششم نگه دارید؛ به محض پیشروی پیاده به e6، رخ را به عرض اول ببرید و از پشت کیش‌های پیاپی بدهید.",
            listOf("Ra6+", "Kf5", "Rb6", "Ra1", "Rh1"), "draw"
        ),
        EndgameLesson(
            "end_opposition", "King and Pawn",
            "Direct Opposition & Key Squares", "تقابل مستقیم و خانه‌های کلیدی",
            "foundation", "4k3/8/8/4P3/4K3/8/8/8 w - - 0 1", PieceColor.WHITE,
            "White to move and win by seizing key squares ahead of the pawn.",
            "نوبت سفید: با گرفتن خانه‌های کلیدی جلوی پیاده، پیروزی را قطعی کنید.",
            "Always keep your king in front of the pawn. Seize the opposition with Kd5/Kf5 to outflank the defending king.",
            "همواره شاه خود را جلوتر از پیاده نگه دارید و با گرفتن تقابل، شاه حریف را دور بزنید.",
            listOf("Kd5", "Kd7", "e6+", "Ke7", "Ke5"), "win"
        ),
        EndgameLesson(
            "end_passed_pawn", "Passed Pawns",
            "Outside Passed Pawn Decoy", "پیاده رونده دورافتاده",
            "foundation", "8/pp3k2/8/1P6/8/8/5PKP/8 w - - 0 1", PieceColor.WHITE,
            "Activate the king and use the kingside majority to create an outside passed pawn.",
            "شاه را فعال کنید و از اکثریت پیاده‌ای جناح شاه برای ساخت پیاده رونده استفاده کنید.",
            "In king and pawn endings, king activity decides everything. Advance Kf3-e4 while creating a distant passer.",
            "در آخربازی شاه و پیاده، فعالیت شاه تعیین‌کننده است. پیاده رونده دورافتاده شاه حریف را منحرف می‌کند.",
            listOf("Kf3", "Ke6", "Ke4", "Kd6", "Kd4"), "win"
        ),
        EndgameLesson(
            "end_kq_vs_k", "Basic Checkmates",
            "King & Queen vs King", "مات با شاه و وزیر",
            "foundation", "8/8/8/4k3/8/8/5Q2/4K3 w - - 0 1", PieceColor.WHITE,
            "Drive the Black king to the edge of the board without allowing stalemate.",
            "شاه سیاه را بدون پات شدن به لبه صفحه برانید و مات کنید.",
            "Use a knight-move distance with the queen to restrict the king box-by-box, then bring the king closer.",
            "با حفظ فاصله اسبی وزیر از شاه حریف، فضای آن را کوچک کنید و سپس شاه خود را برای مات نزدیک آورید.",
            listOf("Qe3+", "Kd5", "Kd2", "Kd6", "Kd3"), "win"
        ),
        EndgameLesson(
            "end_minor_piece", "Minor Piece Endings",
            "Good Bishop vs Bad Knight", "فیل خوب در برابر اسب ضعیف",
            "intermediate", "8/1p3k2/p2p4/P2P1p2/5P2/4B3/6K1/3n4 b - - 0 1", PieceColor.BLACK,
            "Evaluate and fight for activity when pawns occupy both flanks.",
            "مبارزه برای فعالیت مهره‌ها هنگام حضور پیاده‌ها در هر دو جناح.",
            "Bishops shine in open two-flank positions; knights must keep targeting weak pawns.",
            "فیل در پوزیسیون‌های باز دو جناحه برتری دارد؛ اسب برای جبران باید به نقاط ضعف حمله کند.",
            listOf("Nxe3+", "Kf3", "Nxd5"), "win"
        ),
        EndgameLesson(
            "end_queen_endgame", "Queen Endings",
            "Queen Ending: Centralization & Checks", "آخربازی وزیر: مرکزگرایی و کیش‌ها",
            "advanced", "8/5pk1/6p1/3Q4/8/6P1/4PK2/3q4 w - - 0 1", PieceColor.WHITE,
            "Centralize the queen and protect the king before advancing the passed e-pawn.",
            "وزیر را متمرکز کنید و پیش از پیشروی پیاده e امنیت شاه را تأمین نمایید.",
            "In queen endings, king safety and perpetual check avoidance often outweigh an extra pawn.",
            "در آخربازی وزیر، امنیت شاه و جلوگیری از کیش ابدی اغلب مهم‌تر از یک پیاده اضافی است.",
            listOf("Qe5+", "Kg8", "e4", "Qd2+", "Kf3"), "win"
        ),
        EndgameLesson(
            "end_drawing_tech", "Defensive Techniques",
            "Wrong-Color Rook Pawn Draw", "تساوی پیاده کناری با فیل غیرهمرنگ",
            "foundation", "7k/8/8/8/8/5B2/7P/6K1 b - - 0 1", PieceColor.BLACK,
            "Hold the fortress on h8 to force an automatic theoretical draw.",
            "در گوشه h8 مستقر شوید تا تساوی تئوریک را تضمین کنید.",
            "Because h8 is a dark square while White's bishop is light-squared, Black oscillates between h8 and g8.",
            "چون خانه ترفیع h8 تیره است و فیل سفید روی خانه‌های روشن حرکت می‌کند، سیاه به سادگی مساوی می‌گیرد.",
            listOf("Kg7", "Kf2", "Kh8"), "draw"
        )
    )

    fun starterRepertoire(): List<OpeningEntry> {
        val now = System.currentTimeMillis()
        return listOf(
            OpeningEntry(
                "rep_italian", "C50", "Italian Game", "گشایش ایتالیایی", PieceColor.WHITE,
                "1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5 4. c3 Nf6 5. d3 d6 6. O-O",
                "r1bqk2r/ppp2ppp/2np1n2/2b1p3/2B1P3/2PP1N2/PP3PPP/RNBQ1RK1 b kq - 1 6",
                "Transfer the knight via Nbd2-f1-g3 or break in the center with d4 once the king is safe.",
                "انتقال اسب از مسیر Nbd2-f1-g3 یا اجرای گسست مرکزی d4 پس از قلعه رفتن.",
                "Classical e4/e5 tension supported by c3/d3.",
                "تنش کلاسیک e4/e5 با پشتیبانی c3/d3.",
                listOf("e4", "e5", "Nf3", "Nc6", "Bc4"), "", now
            ),
            OpeningEntry(
                "rep_sicilian_najdorf", "B90", "Sicilian Najdorf", "سیسیلی نجدورف", PieceColor.BLACK,
                "1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 a6",
                "rnbqkb1r/1p2pppp/p2p1n2/8/3NP3/2N5/PPP2PPP/R1BQKB1R w KQkq - 0 6",
                "Counterattack along the c-file, prevent Nb5/Bb5+, and prepare ...e5 or ...b5.",
                "ضدحمله در ستون c، جلوگیری از Nb5 و آماده‌سازی ...e5 یا ...b5.",
                "Dynamic small center vs White space.",
                "مرکز کوچک و پویا در برابر برتری فضایی سفید.",
                listOf("e4", "c5", "Nf3", "d6", "d4", "cxd4", "Nxd4", "Nf6", "Nc3", "a6"), "", now
            ),
            OpeningEntry(
                "rep_london", "D02", "London System", "سیستم لندن", PieceColor.WHITE,
                "1. d4 d5 2. Nf3 Nf6 3. Bf4 e6 4. e3 c5 5. c3 Nc6 6. Nbd2",
                "r1bqkb1r/pp3ppp/2n1pn2/2pp4/3P1B2/2P1PN2/PP1N1PPP/R2QKB1R b KQkq - 2 6",
                "Solid pyramid structure; control e5 with Ne5 and prepare a kingside attack or Bd3 trade.",
                "ساختار هرمی مستحکم؛ کنترل خانه e5 با اسب و برنامه‌ریزی حمله در جناح شاه.",
                "Stable triangle d4-c3-e3.",
                "مثلث پایدار d4-c3-e3.",
                listOf("d4", "d5", "Nf3", "Nf6", "Bf4"), "", now
            )
        )
    }

    fun buildSampleGames(): List<StoredGame> {
        val opera = createStoredGameFromPgn(
            """
            [Event "Paris Opera"]
            [Site "Paris FRA"]
            [Date "1858.11.02"]
            [White "Paul Morphy"]
            [Black "Duke Karl & Count Isouard"]
            [Result "1-0"]
            [ECO "C41"]
            [Opening "Philidor Defense"]

            1. e4 e5 2. Nf3 d6 3. d4 Bg4 4. dxe5 Bxf3 5. Qxf3 dxe5 6. Bc4 Nf6 7. Qb3 Qe7
            8. Nc3 c6 9. Bg5 b5 10. Nxb5 cxb5 11. Bxb5+ Nbd7 12. O-O-O Rd8 13. Rxd7 Rxd7
            14. Rd1 Qe6 15. Bxd7+ Nxd7 16. Qb8+ Nxb8 17. Rd8# 1-0
            """.trimIndent(),
            source = "sample",
            playerColor = PieceColor.WHITE
        )!!.copy(id = "sample_opera_1858")

        val rapid = createStoredGameFromPgn(
            """
            [Event "Sample Rapid Game"]
            [Site "Local Archive"]
            [Date "2026.12.20"]
            [White "Club Player"]
            [Black "Rapid Opponent"]
            [WhiteElo "1412"]
            [BlackElo "1438"]
            [Result "1-0"]
            [ECO "C50"]
            [Opening "Italian Game"]

            1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5 4. c3 Nf6 5. d3 d6 6. O-O O-O 7. Re1 a6 8. Bb3 Ba7
            9. Nbd2 h6 10. Nf1 Re8 11. Ng3 Be6 12. Bxe6 Rxe6 13. d4 exd4 14. cxd4 Re8
            15. h3 d5 16. e5 Ne4 17. Nxe4 dxe4 18. Rxe4 Qd5 19. Rg4 Kh8 20. Be3 Rad8
            21. Qd2 Qe6 22. Rd1 Rd5 23. Qc1 Red8 24. Re1 1-0
            """.trimIndent(),
            source = "sample",
            playerColor = PieceColor.WHITE
        )!!.copy(id = "sample_italian_rapid")

        return listOf(opera, rapid)
    }

    fun buildSamplePuzzles(): List<PersonalPuzzle> {
        val now = System.currentTimeMillis()
        return listOf(
            PersonalPuzzle(
                "sample_puz_fork_1", null, "Starter Drill · Knight Pressure", 12, 23,
                "r1bqk2r/ppp2ppp/2n5/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 0 1",
                PieceColor.WHITE, listOf("f3g5"), listOf("Ng5"), listOf("f3g5"),
                TacticalTheme.KING_SAFETY, 1120,
                "Target the vulnerable f7 square immediately with an active piece.",
                "با یک مهره فعال فوراً نقطه آسیب‌پذیر f7 را هدف بگیرید.",
                null, 160, now, 0, 1, 2.5, now, null, 0, "new", true
            ),
            PersonalPuzzle(
                "sample_puz_backrank_2", null, "Starter Drill · Back Rank Mate", 28, 55,
                "6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1",
                PieceColor.WHITE, listOf("d1d8"), listOf("Rd8#"), listOf("d1d8"),
                TacticalTheme.BACK_RANK_MATE, 950,
                "Find the immediate checkmate exploiting the back rank.",
                "مات فوری را با بهره‌گیری از ضعف عرض آخر پیدا کنید.",
                null, 999, now, 0, 1, 2.5, now, null, 0, "new", true
            ),
            PersonalPuzzle(
                "sample_puz_morphy_3", "sample_opera_1858", "Paul Morphy vs Duke Karl (1858)", 16, 31,
                "1n1Rkb1r/p4ppp/4q3/4p1B1/4P3/1Q6/PPP2PPP/2K5 w k - 0 16",
                PieceColor.WHITE, listOf("b3b8"), listOf("Qxb8+"), listOf("b3b8"),
                TacticalTheme.BACK_RANK_MATE, 1280,
                "White to move: find the forcing mating attack.",
                "نوبت سفید: حمله اجباری منتهی به مات را بیابید.",
                null, 1000, now, 0, 1, 2.5, now, null, 0, "new", true
            ),
            PersonalPuzzle(
                "sample_puz_royal_fork_4", null, "Starter Drill · Hanging Queen", 19, 37,
                "r3k3/ppp2ppp/8/3q4/8/2N5/PPP2PPP/5RK1 w - - 0 1",
                PieceColor.WHITE, listOf("c3d5"), listOf("Nxd5"), listOf("c3d5"),
                TacticalTheme.DOUBLE_ATTACK, 1080,
                "Win material with a clean tactical strike.",
                "با یک ضربه تاکتیکی تمیز، مهره حریف را به دست آورید.",
                null, 900, now, 0, 1, 2.5, now, null, 0, "new", true
            ),
            PersonalPuzzle(
                "sample_puz_promo_5", null, "Starter Drill · Promotion Tactic", 42, 83,
                "8/P5k1/8/8/8/8/6PP/6K1 w - - 0 1",
                PieceColor.WHITE, listOf("a7a8q"), listOf("a8=Q"), listOf("a7a8q"),
                TacticalTheme.PROMOTION, 850,
                "Promote the passed pawn cleanly.",
                "پیاده رونده را با ترفیع به وزیر تبدیل کنید.",
                null, 850, now, 0, 1, 2.5, now, null, 0, "new", true
            )
        )
    }
}
