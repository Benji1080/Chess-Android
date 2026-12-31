package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.learning.TrainingPlanner
import com.example.model.DailyTrainingPlan
import com.example.model.Language
import com.example.model.NavRoute
import com.example.model.PersonalPuzzle
import com.example.model.PuzzleAttempt
import com.example.model.StoredGame
import com.example.model.TrainingSession
import com.example.model.UserPreferences
import com.example.ui.components.ChessPrimaryButton
import com.example.ui.i18n.tr
import com.example.ui.theme.ChessColors
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun DashboardScreen(
    language: Language,
    prefs: UserPreferences,
    games: List<StoredGame>,
    puzzles: List<PersonalPuzzle>,
    attempts: List<PuzzleAttempt>,
    sessions: List<TrainingSession>,
    duePuzzlesCount: Int,
    dailyPlan: DailyTrainingPlan,
    onNavigate: (NavRoute) -> Unit,
    onOpenGame: (String) -> Unit
) {
    val analyzedCount = remember(games) { games.count { it.analyzedMoves.isNotEmpty() } }
    val completedMinutes = remember(dailyPlan) { dailyPlan.blocks.sumOf { it.completedMinutes } }
    val personalCount = remember(puzzles) { puzzles.count { !it.isSample } }
    val streak = remember(games, attempts, sessions) {
        TrainingPlanner.computeDailyStreakAndSummary(games, attempts, sessions)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(ChessColors.Canvas),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Editorial Hero Card
        item {
            Surface(
                color = ChessColors.Surface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ChessColors.LineStrong, RoundedCornerShape(14.dp))
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(164.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.chess_hero),
                            contentDescription = tr(language, "مهره‌های شطرنج روی صفحه سبز", "Carved chess pieces on a green felt board"),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0x22262421), Color(0xCC262421), ChessColors.Surface)
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(horizontal = 18.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = tr(language, "کاملاً محلی · بدون API پولی · موتور آفلاین", "Local-first · Zero paid APIs · Offline Engine"),
                                color = ChessColors.ChessGreen,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = tr(language, "هر اشتباه واقعی، یک فرصت یادگیری شخصی.", "Every real mistake becomes a lesson."),
                                style = MaterialTheme.typography.headlineMedium,
                                color = ChessColors.Ivory
                            )
                        }
                    }

                    Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Text(
                            text = tr(
                                language,
                                "بازی‌های خود را بدون ارسال به سرور خارجی تحلیل کنید، ضعف‌های تاکتیکی را بشناسید و معماهای تکرار فاصله‌دار بسازید.",
                                "Analyze games privately on your device, uncover recurring weaknesses, and turn blunders into spaced-repetition puzzles."
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChessColors.IvoryMuted
                        )
                        Spacer(Modifier.height(14.dp))
                        ChessPrimaryButton(
                            text = if (games.isNotEmpty()) tr(language, "ادامه تحلیل آخرین بازی", "Continue Latest Game")
                            else tr(language, "شروع تحلیل", "Start Analysis"),
                            testTag = "dashboard_continue_btn",
                            onClick = {
                                if (games.isNotEmpty()) onOpenGame(games.first().id) else onNavigate(NavRoute.ANALYSIS)
                            },
                            leading = {
                                Icon(Icons.Filled.PlayArrow, null, tint = ChessColors.ChessGreenInk, modifier = Modifier.size(18.dp))
                            }
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                color = ChessColors.SurfaceElevated,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .border(1.dp, ChessColors.LineStrong, RoundedCornerShape(10.dp))
                                    .clickable { onNavigate(NavRoute.PLAY) }
                                    .testTag("dashboard_play_bot_btn")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)
                                ) {
                                    Icon(Icons.Filled.SportsEsports, null, tint = ChessColors.ChessGreen, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(tr(language, "بازی با موتور", "Play vs Bot"), color = ChessColors.Ivory, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                                }
                            }
                            Surface(
                                color = ChessColors.Canvas,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .border(1.dp, ChessColors.LineStrong, RoundedCornerShape(10.dp))
                                    .clickable { onNavigate(NavRoute.LIBRARY) }
                                    .testTag("dashboard_import_pgn_btn")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)
                                ) {
                                    Icon(Icons.Filled.Upload, null, tint = ChessColors.IvoryMuted, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(tr(language, "دریافت PGN", "Import PGN"), color = ChessColors.IvoryMuted, fontWeight = FontWeight.Medium, fontSize = 13.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2x2 KPI Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiCard(
                        label = tr(language, "ریتینگ فعلی / هدف", "Current / Target Elo"),
                        value = "${prefs.playerElo} / ${prefs.targetElo}",
                        sub = tr(language, "تنظیم در پروفایل", "Configured in Settings"),
                        valueColor = ChessColors.Ivory,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        label = tr(language, "بازی‌های تحلیل‌شده", "Games Analyzed"),
                        value = "$analyzedCount / ${games.size}",
                        sub = tr(language, "ذخیره‌سازی محلی Room", "Stored in local DB"),
                        valueColor = ChessColors.Ivory,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiCard(
                        label = tr(language, "معماهای سررسیدشده", "Due Puzzles"),
                        value = "$duePuzzlesCount",
                        sub = tr(language, "$personalCount معما از اشتباهات", "$personalCount from mistakes"),
                        valueColor = ChessColors.ChessGreen,
                        modifier = Modifier.weight(1f).clickable { onNavigate(NavRoute.PUZZLES) }
                    )
                    KpiCard(
                        label = tr(language, "تمرین امروز", "Today's Training"),
                        value = "${completedMinutes} / ${dailyPlan.totalTargetMinutes}m",
                        sub = "${((completedMinutes * 100) / dailyPlan.totalTargetMinutes.coerceAtLeast(1)).coerceIn(0, 100)}%",
                        valueColor = ChessColors.Gold,
                        progress = (completedMinutes.toFloat() / dailyPlan.totalTargetMinutes.coerceAtLeast(1)).coerceIn(0f, 1f),
                        modifier = Modifier.weight(1f).clickable { onNavigate(NavRoute.TRAINING) }
                    )
                }
            }
        }

        // Daily Streak & 7-Day Activity Strip
        item {
            Surface(
                color = ChessColors.Surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp))
                    .clickable { onNavigate(NavRoute.PROGRESS) }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (streak.currentStreak > 0) ChessColors.Orange.copy(alpha = 0.2f)
                                    else ChessColors.SurfaceElevated
                                )
                        ) {
                            Icon(
                                Icons.Filled.LocalFireDepartment,
                                contentDescription = null,
                                tint = if (streak.currentStreak > 0) ChessColors.Orange else ChessColors.IvoryDim,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = tr(language, "${streak.currentStreak} روز فعالیت پیوسته", "${streak.currentStreak}-day streak"),
                                color = ChessColors.Ivory,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = if (streak.totalActiveDays == 0)
                                    tr(language, "اولین تمرین یا بازی زنجیره را آغاز می‌کند", "Complete a game, puzzle, or session to start")
                                else
                                    tr(language, "بهترین: ${streak.bestStreak} روز · کل: ${streak.totalActiveDays} روز", "Best: ${streak.bestStreak}d · ${streak.totalActiveDays} active days"),
                                color = ChessColors.IvoryDim,
                                fontSize = 11.sp
                            )
                        }
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            streak.last7Days.forEach { dot ->
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(
                                            when {
                                                dot.active -> ChessColors.ChessGreen
                                                else -> ChessColors.SurfaceInset
                                            }
                                        )
                                        .border(
                                            1.dp,
                                            if (dot.isToday) ChessColors.IvoryMuted else ChessColors.Hairline,
                                            RoundedCornerShape(3.dp)
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }

        // Today's Adaptive Plan
        item {
            Surface(
                color = ChessColors.Surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                tr(language, "برنامه تمرین تطبیقی امروز", "Today's Adaptive Plan"),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                tr(language, "هدف: ${dailyPlan.totalTargetMinutes} دقیقه", "Target: ${dailyPlan.totalTargetMinutes} min"),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onNavigate(NavRoute.TRAINING) }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text(
                                tr(language, "مدیریت", "Manage"),
                                color = ChessColors.ChessGreen,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = ChessColors.ChessGreen, modifier = Modifier.size(14.dp))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    dailyPlan.blocks.forEachIndexed { idx, block ->
                        if (idx > 0) HorizontalDivider(color = ChessColors.Hairline)
                        val pct = (block.completedMinutes.toFloat() / block.targetMinutes.coerceAtLeast(1)).coerceIn(0f, 1f)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigate(block.route) }
                                .padding(vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    tr(language, block.titleFa, block.titleEn),
                                    color = ChessColors.Ivory,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "${block.completedMinutes}/${block.targetMinutes}m",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 12.sp,
                                    color = ChessColors.IvoryMuted
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(ChessColors.SurfaceInset)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(pct)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(ChessColors.ChessGreen)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Games
        item {
            Surface(
                color = ChessColors.Surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(tr(language, "بازی‌های اخیر", "Recent Games"), style = MaterialTheme.typography.titleMedium)
                        Text(
                            tr(language, "همه بازی‌ها", "View All"),
                            color = ChessColors.ChessGreen,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onNavigate(NavRoute.LIBRARY) }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    if (games.isEmpty()) {
                        Text(
                            tr(language, "هنوز بازی وارد نشده است.", "No games imported yet."),
                            color = ChessColors.IvoryDim,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        games.take(5).forEachIndexed { idx, g ->
                            if (idx > 0) HorizontalDivider(color = ChessColors.Hairline)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenGame(g.id) }
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text(
                                            "${g.white} — ${g.black}",
                                            color = ChessColors.Ivory,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        "${g.date} · ${g.openingName ?: g.openingEco ?: tr(language, "باز", "Open")} · ${g.moveCount} ${tr(language, "حرکت", "moves")}",
                                        color = ChessColors.IvoryDim,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(g.result, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ChessColors.Ivory)
                                    Text(
                                        g.summary?.let { "%.0f%% / %.0f%%".format(it.whiteAccuracy, it.blackAccuracy) }
                                            ?: tr(language, "تحلیل نشده", "Pending"),
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 11.sp,
                                        color = if (g.summary != null) ChessColors.ChessGreen else ChessColors.IvoryDim
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun KpiCard(
    label: String,
    value: String,
    sub: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
    progress: Float? = null
) {
    Surface(
        color = ChessColors.Surface,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, color = ChessColors.IvoryDim, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(value, color = valueColor, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, maxLines = 1)
            }
            Spacer(Modifier.height(4.dp))
            if (progress != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(ChessColors.SurfaceInset)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(ChessColors.ChessGreen)
                    )
                }
            } else {
                Text(sub, color = ChessColors.IvoryDim, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
