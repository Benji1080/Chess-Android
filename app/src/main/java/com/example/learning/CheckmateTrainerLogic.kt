package com.example.learning

import com.example.chess.ChessGame
import com.example.chess.ChessMove
import com.example.chess.fileOf
import com.example.chess.indexOf
import com.example.chess.indexToSquare
import com.example.chess.rankOf
import com.example.model.PieceColor
import com.example.model.PieceType
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class CheckmateStage(
    val id: String,
    val patternId: String,
    val titleEn: String,
    val titleFa: String,
    val goalEn: String,
    val goalFa: String,
    val tipEn: String,
    val tipFa: String,
    val fen: String,
    val playerColor: PieceColor = PieceColor.WHITE,
    val parMoves: Int = 8
)

data class CheckmatePatternDef(
    val id: String,
    val titleEn: String,
    val titleFa: String,
    val badge: String,
    val difficulty: String,
    val stages: List<CheckmateStage>
)

data class ConfinementBox(
    val squares: Set<String>,
    val area: Int
)

data class CheckmateHint(
    val from: String,
    val to: String,
    val san: String,
    val reasonEn: String,
    val reasonFa: String
)

object CheckmateTrainerLogic {
    val PATTERNS: List<CheckmatePatternDef> = listOf(
        CheckmatePatternDef(
            "kr_vs_k", "King & Rook vs King", "شاه و رخ در برابر شاه", "K+R vs K", "foundation",
            listOf(
                CheckmateStage("kr_final", "kr_vs_k", "Opposition Mate", "مات با تقابل",
                    "Deliver checkmate using direct king opposition and the rook.",
                    "با تقابل مستقیم شاه‌ها و رخ در عرض هشتم کیش و مات کنید.",
                    "Your king closes d7-e7-f7 — slide the rook to the 8th rank!",
                    "شاه شما خانه‌های d7-e7-f7 را بسته؛ رخ را به عرض هشتم ببرید!",
                    "4k3/8/4K3/8/8/8/8/R7 w - - 0 1", parMoves = 1),
                CheckmateStage("kr_cutoff", "kr_vs_k", "6th Rank Cutoff", "برش عرض ششم",
                    "Trap Black's king on the back two ranks and mate.",
                    "شاه سیاه را در دو عرض انتهایی محصور کنید و مات کنید.",
                    "Cut off the 6th rank or step into opposition.",
                    "عرض ششم را ببندید یا با شاه تقابل بگیرید.",
                    "4k3/8/8/4K3/8/8/R7/8 w - - 0 1", parMoves = 8),
                CheckmateStage("kr_open", "kr_vs_k", "Open Board Conversion", "تبدیل از مرکز",
                    "Checkmate from the center against active defense.",
                    "شاه مدافع را از مرکز صفحه تا مات کامل ببرید.",
                    "Box the king in with your rook, then walk your king closer.",
                    "ابتدا با رخ فضا را ببندید و سپس شاه خودتان را نزدیک بیاورید.",
                    "8/8/3k4/8/8/3K4/8/R7 w - - 0 1", parMoves = 16)
            )
        ),
        CheckmatePatternDef(
            "kq_vs_k", "King & Queen vs King", "شاه و وزیر در برابر شاه", "K+Q vs K", "foundation",
            listOf(
                CheckmateStage("kq_final", "kq_vs_k", "Avoid Stalemate Finish", "ضربه نهایی بدون پات",
                    "Checkmate immediately without stalemating.",
                    "بلافاصله مات کنید و از پات شدن بپرهیزید.",
                    "Support the queen with your king — Qg7#, Qf8#, or Qh7#.",
                    "وزیر با شاه حمایت می‌شود؛ Qg7# یا Qf8# مات می‌کند.",
                    "7k/5Q2/6K1/8/8/8/8/8 w - - 0 1", parMoves = 1),
                CheckmateStage("kq_corner", "kq_vs_k", "Edge Squeeze", "فشار روی لبه",
                    "Pin the enemy king to the back rank and bring your king.",
                    "شاه حریف را روی عرض آخر نگه دارید و شاه خود را بیاورید.",
                    "Leave at least two escape squares on the 8th rank while marching your king.",
                    "تا رسیدن شاهتان، حداقل دو خانه فرار برای حریف بگذارید.",
                    "4k3/8/8/8/8/8/5Q2/4K3 w - - 0 1", parMoves = 8)
            )
        ),
        CheckmatePatternDef(
            "krr_vs_k", "Two Rooks Ladder", "مات نردبانی با دو رخ", "K+2R vs K", "foundation",
            listOf(
                CheckmateStage("krr_final", "krr_vs_k", "Top Rung Check", "پله آخر نردبان",
                    "Deliver ladder checkmate on the 8th rank.",
                    "آخرین کیش نردبان را روی عرض هشتم بزنید.",
                    "One rook holds the 7th; slide the other to the 8th.",
                    "یک رخ عرض هفتم را بسته؛ دیگری را به عرض هشتم ببرید.",
                    "6k1/R7/8/8/8/8/1R6/4K3 w - - 0 1", parMoves = 1),
                CheckmateStage("krr_mid", "krr_vs_k", "Rolling Staircase", "پیشروی پلکانی",
                    "Walk both rooks up rank by rank.",
                    "دو رخ را پله‌پله بالا ببرید.",
                    "Swing the rook to the 7th rank first, then mate on the 8th.",
                    "ابتدا رخ را به عرض هفتم ببرید، سپس روی عرض هشتم مات کنید.",
                    "6k1/8/R7/1R6/8/8/8/4K3 w - - 0 1", parMoves = 4)
            )
        ),
        CheckmatePatternDef(
            "kbb_vs_k", "Two Bishops Mate", "مات با دو فیل", "K+2B vs K", "intermediate",
            listOf(
                CheckmateStage("kbb_corner", "kbb_vs_k", "Corner Mating Net", "تور مات در گوشه",
                    "Force Black's king into the a8 corner and mate.",
                    "شاه سیاه را به گوشه a8 فشار دهید و مات کنید.",
                    "Keep bishops side-by-side on parallel diagonals.",
                    "فیل‌ها را کنار هم روی قطرهای موازی نگه دارید.",
                    "1k6/8/2K5/8/3BB3/8/8/8 w - - 0 1", parMoves = 10)
            )
        ),
        CheckmatePatternDef(
            "kbn_vs_k", "Bishop & Knight Mate", "مات با فیل و اسب", "K+B+N vs K", "master",
            listOf(
                CheckmateStage("kbn_net", "kbn_vs_k", "Winning Corner (a8)", "گوشه هدف (a8)",
                    "Finish checkmate in the light-squared a8 corner.",
                    "مات فیل و اسب را در گوشه روشن a8 کامل کنید.",
                    "Target corners matching your light-squared bishop: a8 & h1.",
                    "گوشه‌های هدف همرنگ فیل روشن: a8 و h1.",
                    "k7/8/1K1N4/8/2B5/8/8/8 w - - 0 1", parMoves = 4)
            )
        ),
        CheckmatePatternDef(
            "classic_mates", "Classic Endgame Mates", "مات‌های کلاسیک آخربازی", "Patterns", "intermediate",
            listOf(
                CheckmateStage("classic_backrank", "classic_mates", "Back-Rank Mate", "مات عرض آخر",
                    "Exploit Black's king trapped behind its own pawns.",
                    "از حبس شاه پشت پیاده‌ها استفاده کنید.",
                    "Strike on the 8th rank!",
                    "روی عرض هشتم ضربه بزنید!",
                    "6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1", parMoves = 1),
                CheckmateStage("classic_arabian", "classic_mates", "Arabian Mate (R+N)", "مات عربی (رخ و اسب)",
                    "Coordinate the knight and rook for Arabian Mate.",
                    "با هماهنگی اسب و رخ مات عربی را اجرا کنید.",
                    "Slide the rook to g8 while Nf6 guards g8 and h7!",
                    "رخ را به g8 ببرید در حالی که اسب f6 مراقب g8 و h7 است!",
                    "7k/8/5N2/8/8/8/8/6RK w - - 0 1", parMoves = 1),
                CheckmateStage("classic_anastasia", "classic_mates", "Anastasia's Mate", "مات آناستازیا",
                    "Deliver Anastasia's Mate on the h-file.",
                    "مات آناستازیا را در ستون h کامل کنید.",
                    "Slide the rook to h4# while Ne7 covers g8 and g6!",
                    "رخ را به h4# ببرید در حالی که اسب e7 خانه‌های فرار را می‌بندد!",
                    "8/4N1pk/8/8/3R4/8/8/6K1 w - - 0 1", parMoves = 1)
            )
        )
    )

    private fun chebyshev(a: Int, b: Int): Int =
        max(abs(fileOf(a) - fileOf(b)), abs(rankOf(a) - rankOf(b)))

    private fun edgeDist(idx: Int): Int {
        val f = fileOf(idx)
        val r = rankOf(idx)
        return min(min(f, 7 - f), min(r, 7 - r))
    }

    fun computeConfinementBox(fen: String, attacker: PieceColor = PieceColor.WHITE): ConfinementBox? {
        val g = try { ChessGame(fen) } catch (_: Exception) { return null }
        val defKing = g.findKing(attacker.opposite())
        if (defKing < 0) return null
        val defF = fileOf(defKing)
        val defR = rankOf(defKing)
        var minF = 0; var maxF = 7; var minR = 0; var maxR = 7
        var hasSlider = false
        for (i in 0..63) {
            val p = g.pieceAt(i) ?: continue
            if (p.color != attacker || (p.type != PieceType.ROOK && p.type != PieceType.QUEEN)) continue
            hasSlider = true
            val pf = fileOf(i); val pr = rankOf(i)
            if (pf < defF) minF = max(minF, pf + 1) else if (pf > defF) maxF = min(maxF, pf - 1)
            if (pr < defR) minR = max(minR, pr + 1) else if (pr > defR) maxR = min(maxR, pr - 1)
        }
        if (!hasSlider || minF > maxF || minR > maxR) return null
        val set = mutableSetOf<String>()
        for (r in minR..maxR) for (f in minF..maxF) set.add(indexToSquare(indexOf(f, r)))
        return ConfinementBox(set, set.size)
    }

    fun computeHint(fen: String, attacker: PieceColor = PieceColor.WHITE): CheckmateHint? {
        val g = try { ChessGame(fen) } catch (_: Exception) { return null }
        if (g.turn != attacker || g.isGameOver()) return null
        val legal = g.legalMoves()
        val curBox = computeConfinementBox(fen, attacker)
        var bestMove: ChessMove? = null
        var bestSan = ""
        var bestScore = Int.MIN_VALUE
        var reasonEn = "Coordinate your pieces to restrict the enemy king."
        var reasonFa = "مهره‌ها را هماهنگ کنید و فضای شاه حریف را تنگ‌تر کنید."

        for (m in legal) {
            val san = g.formatSan(m, legal)
            g.makeMoveInternal(m)
            val isMate = g.isCheckmate()
            val isDraw = g.isDraw()
            val nextDefKing = g.findKing(attacker.opposite())
            val nextAtkKing = g.findKing(attacker)
            val defMob = g.legalMoves().size
            val nextBox = computeConfinementBox(g.toFen(), attacker)
            val inCheck = g.inCheck(g.turn)
            g.unmakeMoveInternal()

            if (isMate) {
                return CheckmateHint(m.fromSq, m.toSq, san, "Deliver immediate checkmate!", "کیش و مات فوری در یک حرکت!")
            }
            if (isDraw) continue

            var sc = 0
            var rEn = "Restrict the enemy king and advance your king."
            var rFa = "فضای شاه حریف را محدود کرده و شاه خودتان را پیش ببرید."

            if (curBox != null && nextBox != null && nextBox.area < curBox.area) {
                sc += (curBox.area - nextBox.area) * 140
                rEn = "Shrinks the king's box from ${curBox.area} to ${nextBox.area} squares."
                rFa = "جعبه شاه حریف را از ${curBox.area} به ${nextBox.area} خانه کوچک می‌کند."
            }
            if (nextDefKing >= 0 && nextAtkKing >= 0) {
                sc += (7 - chebyshev(nextAtkKing, nextDefKing)) * 110
                sc += (3 - edgeDist(nextDefKing)) * 120
            }
            sc += max(0, 12 - defMob) * 25
            if (inCheck && nextDefKing >= 0 && edgeDist(nextDefKing) == 0) sc += 80
            if (sc > bestScore) {
                bestScore = sc
                bestMove = m
                bestSan = san
                reasonEn = rEn
                reasonFa = rFa
            }
        }
        return bestMove?.let { CheckmateHint(it.fromSq, it.toSq, bestSan, reasonEn, reasonFa) }
    }

    fun pickDefenderMove(fen: String): ChessMove? {
        val g = try { ChessGame(fen) } catch (_: Exception) { return null }
        val legal = g.legalMoves()
        if (legal.isEmpty()) return null
        val defColor = g.turn
        var best = legal.first()
        var bestScore = Int.MIN_VALUE
        for (m in legal) {
            g.makeMoveInternal(m)
            if (g.isStalemate() || g.isDraw()) {
                g.unmakeMoveInternal()
                return m
            }
            var sc = 0
            if (m.captured != null) sc += 5000 + m.captured.value * 100
            val allowsMate1 = g.legalMoves().any { reply ->
                g.makeMoveInternal(reply)
                val mate = g.isCheckmate()
                g.unmakeMoveInternal()
                mate
            }
            if (allowsMate1) sc -= 2000
            val defK = g.findKing(defColor)
            if (defK >= 0) sc += edgeDist(defK) * 140
            g.unmakeMoveInternal()
            if (sc > bestScore) {
                bestScore = sc
                best = m
            }
        }
        return best
    }
}
