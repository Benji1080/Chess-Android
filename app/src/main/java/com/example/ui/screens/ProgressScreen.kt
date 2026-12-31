package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.learning.TrainingPlanner
import com.example.model.Language
import com.example.model.ProgressSnapshot
import com.example.model.PuzzleAttempt
import com.example.model.StoredGame
import com.example.model.TrainingSession
import com.example.ui.i18n.tr
import com.example.ui.theme.ChessColors
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.max

@Composable
fun ProgressScreen(
    language: Language,
    games: List<StoredGame>,
    attempts: List<PuzzleAttempt>,
    sessions: List<TrainingSession>,
    snapshots: List<ProgressSnapshot>
) {
    val summary = remember(games, attempts, sessions) {
        TrainingPlanner.computeDailyStreakAndSummary(games, attempts, sessions)
    }
    val accuracyPoints = remember(games) {
        games.sortedBy { it.date }
            .mapNotNull { g -> g.summary?.let { ((it.whiteAccuracy + it.blackAccuracy) / 2.0).toFloat() } }
            .takeLast(12)
    }
    val minutesByDay = remember(sessions, snapshots) {
        val grouped = sessions.groupBy { it.date }.mapValues { (_, list) -> list.sumOf { it.minutes } }
        grouped.entries.sortedBy { it.key }.takeLast(7).map { it.key.takeLast(5) to it.value }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ChessColors.Canvas),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Honest KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatTile(
                        label = tr(language, "زنجیره فعلی / بهترین", "Current / Best Streak"),
                        value = "${summary.currentStreak}d / ${summary.bestStreak}d",
                        color = ChessColors.Orange,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = tr(language, "دقت میانگین بازی‌ها", "Avg Game Accuracy"),
                        value = summary.avgGameAccuracy?.let { "%.1f%%".format(it) } ?: "—",
                        color = ChessColors.ChessGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatTile(
                        label = tr(language, "نرخ موفقیت معماها", "Puzzle Success Rate"),
                        value = summary.puzzleSuccessRate?.let { "$it%" } ?: "—",
                        color = ChessColors.Gold,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = tr(language, "مجموع دقایق تمرین", "Total Training Time"),
                        value = "${summary.totalTrainingMinutes}m",
                        color = ChessColors.Blue,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 7-Day activity dots
        item {
            Surface(
                color = ChessColors.Surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(tr(language, "فعالیت ۷ روز اخیر", "Last 7 Days Activity"), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            summary.last7Days.forEach { dot ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (dot.active) ChessColors.ChessGreen else ChessColors.SurfaceInset)
                                            .border(
                                                1.dp,
                                                if (dot.isToday) ChessColors.Ivory else ChessColors.Hairline,
                                                RoundedCornerShape(6.dp)
                                            )
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        dot.date.takeLast(2),
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.sp,
                                        color = if (dot.isToday) ChessColors.Ivory else ChessColors.IvoryDim
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Game Accuracy Trend Line Chart
        item {
            Surface(
                color = ChessColors.Surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(tr(language, "روند دقت بازی‌های تحلیل‌شده", "Analyzed Game Accuracy Trend"), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    if (accuracyPoints.isEmpty()) {
                        Text(
                            tr(language, "برای رسم نمودار، حداقل یک بازی را تحلیل کنید.", "Analyze at least one game to display accuracy trend."),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                    } else {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(130.dp)
                            ) {
                                val w = size.width
                                val h = size.height
                                // Horizontal guide lines
                                listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                                    val y = h * frac
                                    drawLine(Color(0x22FFFFFF), Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                                }
                                val stepX = if (accuracyPoints.size > 1) w / (accuracyPoints.size - 1) else w / 2f
                                val path = Path()
                                accuracyPoints.forEachIndexed { idx, v ->
                                    val x = if (accuracyPoints.size > 1) idx * stepX else w / 2f
                                    val y = h - ((v / 100f).coerceIn(0f, 1f) * h)
                                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                }
                                if (accuracyPoints.size > 1) {
                                    drawPath(path, ChessColors.ChessGreen, style = Stroke(width = 3.5f))
                                }
                                accuracyPoints.forEachIndexed { idx, v ->
                                    val x = if (accuracyPoints.size > 1) idx * stepX else w / 2f
                                    val y = h - ((v / 100f).coerceIn(0f, 1f) * h)
                                    drawCircle(ChessColors.ChessGreen, radius = 6f, center = Offset(x, y))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Training Minutes Bar Chart
        item {
            Surface(
                color = ChessColors.Surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(tr(language, "دقایق تمرین ثبت‌شده", "Logged Training Minutes"), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    if (minutesByDay.isEmpty()) {
                        Text(
                            tr(language, "هنوز جلسه تمرینی ثبت نشده است.", "No training sessions logged yet."),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                    } else {
                        val maxVal = max(1, minutesByDay.maxOf { it.second }).toFloat()
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Column {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(120.dp)
                                ) {
                                    val w = size.width
                                    val h = size.height
                                    val slot = w / minutesByDay.size
                                    val barW = slot * 0.56f
                                    minutesByDay.forEachIndexed { idx, (_, mins) ->
                                        val bh = (mins / maxVal) * (h * 0.9f)
                                        val x = idx * slot + (slot - barW) / 2f
                                        drawRoundRect(
                                            color = ChessColors.Gold,
                                            topLeft = Offset(x, h - bh),
                                            size = Size(barW, bh.coerceAtLeast(4f)),
                                            cornerRadius = CornerRadius(6f, 6f)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceAround
                                ) {
                                    minutesByDay.forEach { (label, mins) ->
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("${mins}m", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = ChessColors.Ivory)
                                            Text(label, fontFamily = JetBrainsMonoFamily, fontSize = 9.sp, color = ChessColors.IvoryDim)
                                        }
                                    }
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
private fun StatTile(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        color = ChessColors.Surface,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            Spacer(Modifier.height(6.dp))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(value, color = color, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        }
    }
}
