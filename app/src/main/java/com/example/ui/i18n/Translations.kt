package com.example.ui.i18n

import androidx.compose.ui.graphics.Color
import com.example.model.Language
import com.example.model.MoveClassification
import com.example.model.NavRoute
import com.example.model.TacticalTheme

fun tr(lang: Language, fa: String, en: String): String = if (lang == Language.FA) fa else en

data class ClassificationMeta(
    val fa: String,
    val en: String,
    val symbol: String,
    val color: Color
)

val CLASSIFICATION_META: Map<MoveClassification, ClassificationMeta> = mapOf(
    MoveClassification.BRILLIANT to ClassificationMeta("درخشان", "Brilliant", "!!", Color(0xFF26C2A3)),
    MoveClassification.GREAT to ClassificationMeta("عالی‌ترین", "Great", "!", Color(0xFF5C8BB0)),
    MoveClassification.BEST to ClassificationMeta("بهترین", "Best", "★", Color(0xFF7FA650)),
    MoveClassification.EXCELLENT to ClassificationMeta("عالی", "Excellent", "✓", Color(0xFF8AB15C)),
    MoveClassification.GOOD to ClassificationMeta("خوب", "Good", "○", Color(0xFF9EB38C)),
    MoveClassification.BOOK to ClassificationMeta("تئوری", "Book", "B", Color(0xFFC9A24B)),
    MoveClassification.INACCURACY to ClassificationMeta("غیردقیق", "Inaccuracy", "?!", Color(0xFFD9A441)),
    MoveClassification.MISTAKE to ClassificationMeta("اشتباه", "Mistake", "?", Color(0xFFE07B39)),
    MoveClassification.BLUNDER to ClassificationMeta("فاحش", "Blunder", "??", Color(0xFFD14B4B)),
    MoveClassification.MISSED_WIN to ClassificationMeta("فرصت از دست رفته", "Missed Win", "×", Color(0xFFC26A8A))
)

val THEME_LABELS: Map<TacticalTheme, Pair<String, String>> = mapOf(
    TacticalTheme.KNIGHT_FORK to ("چنگال اسب" to "Knight Fork"),
    TacticalTheme.PIN to ("آچمز" to "Pin"),
    TacticalTheme.SKEWER to ("سیخ" to "Skewer"),
    TacticalTheme.DOUBLE_ATTACK to ("حمله دوگانه" to "Double Attack"),
    TacticalTheme.DISCOVERED_ATTACK to ("حمله برملاشده" to "Discovered Attack"),
    TacticalTheme.BACK_RANK_MATE to ("مات عرض آخر" to "Back Rank Mate"),
    TacticalTheme.DEFLECTION to ("منحرف کردن" to "Deflection"),
    TacticalTheme.DECOY to ("تله کشاندن" to "Decoy"),
    TacticalTheme.ZWISCHENZUG to ("حرکت بینابینی" to "Zwischenzug"),
    TacticalTheme.DEFENSIVE_TACTICS to ("تاکتیک دفاعی" to "Defensive Tactics"),
    TacticalTheme.INTERFERENCE to ("ایجاد مانع" to "Interference"),
    TacticalTheme.PROMOTION to ("ترفیع پیاده" to "Promotion"),
    TacticalTheme.SACRIFICE to ("قربانی" to "Sacrifice"),
    TacticalTheme.KING_SAFETY to ("امنیت شاه" to "King Safety"),
    TacticalTheme.ENDGAME_TACTICS to ("تاکتیک آخربازی" to "Endgame Tactics")
)

val SKILL_LABELS: Map<String, Pair<String, String>> = mapOf(
    "tactical_vision" to ("دید تاکتیکی" to "Tactical Vision"),
    "calculation" to ("محاسبه" to "Calculation"),
    "positional" to ("درک پوزیسیونی" to "Positional Understanding"),
    "opening_knowledge" to ("دانش گشایش" to "Opening Knowledge"),
    "middlegame" to ("وسط‌بازی" to "Middlegame"),
    "endgame" to ("آخربازی" to "Endgame"),
    "defensive_skills" to ("مهارت دفاعی" to "Defensive Skills"),
    "blunder_prevention" to ("پیشگیری از اشتباه فاحش" to "Blunder Prevention"),
    "time_management" to ("مدیریت زمان" to "Time Management"),
    "decision_quality" to ("کیفیت تصمیم‌گیری" to "Decision Quality")
)

data class NavItemMeta(val route: NavRoute, val fa: String, val en: String, val group: String)

val ALL_NAV_ITEMS: List<NavItemMeta> = listOf(
    NavItemMeta(NavRoute.DASHBOARD, "داشبورد", "Dashboard", "play_analyze"),
    NavItemMeta(NavRoute.PLAY, "بازی با موتور", "Play vs Bot", "play_analyze"),
    NavItemMeta(NavRoute.ANALYSIS, "تحلیل بازی", "Game Analysis", "play_analyze"),
    NavItemMeta(NavRoute.LIBRARY, "کتابخانه بازی‌ها", "Game Library", "play_analyze"),
    NavItemMeta(NavRoute.PUZZLES, "معماهای شخصی", "Personal Puzzles", "train"),
    NavItemMeta(NavRoute.OPENING_PUZZLES, "پازل گشایش", "Opening Puzzles", "train"),
    NavItemMeta(NavRoute.TRAINING, "تمرین روزانه", "Daily Training", "train"),
    NavItemMeta(NavRoute.OPENINGS, "هوش گشایش", "Openings", "study"),
    NavItemMeta(NavRoute.ENDGAMES, "آکادمی آخربازی", "Endgames", "study"),
    NavItemMeta(NavRoute.INTELLIGENCE, "پروفایل بازیکن", "Player Profile", "insights"),
    NavItemMeta(NavRoute.PROGRESS, "پیشرفت", "Progress", "insights"),
    NavItemMeta(NavRoute.SETTINGS, "تنظیمات", "Settings", "insights")
)

val NAV_GROUP_LABELS: Map<String, Pair<String, String>> = mapOf(
    "play_analyze" to ("بازی و تحلیل" to "Play & Analyze"),
    "train" to ("تمرین" to "Training"),
    "study" to ("مطالعه" to "Study"),
    "insights" to ("آمار و تنظیمات" to "Insights & System")
)

fun navTitle(route: NavRoute, lang: Language): String {
    val item = ALL_NAV_ITEMS.find { it.route == route } ?: return route.name
    return tr(lang, item.fa, item.en)
}
