package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.learning.TrainingPlanner
import com.example.model.Language
import com.example.model.PuzzleAttempt
import com.example.model.StoredGame
import com.example.model.TrainingSession
import com.example.model.UserPreferences
import com.example.ui.i18n.SKILL_LABELS
import com.example.ui.i18n.tr
import com.example.ui.theme.ChessColors
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.roundToInt

@Composable
fun PlayerProfileScreen(
    language: Language,
    prefs: UserPreferences,
    games: List<StoredGame>,
    attempts: List<PuzzleAttempt>,
    sessions: List<TrainingSession>
) {
    val (metrics, isCalibrated, analyzedCount) = remember(games, attempts, sessions) {
        TrainingPlanner.computePlayerSkillProfile(games, attempts, sessions)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ChessColors.Canvas),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Honest Calibration Banner
        item {
            val accent = if (isCalibrated) ChessColors.ChessGreen else ChessColors.Gold
            Surface(
                color = accent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (isCalibrated) Icons.Filled.Verified else Icons.Filled.Info,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (isCalibrated)
                                tr(language, "پروفایل کالیبره‌شده: ${prefs.playerName}", "Calibrated Profile: ${prefs.playerName}")
                            else tr(language, "داده کافی نیست — هیچ امتیاز ساختگی نمایش داده نمی‌شود", "Insufficient data — no fictional scores invented"),
                            color = accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            tr(
                                language,
                                "مبتنی بر $analyzedCount بازی تحلیل‌شده و ${attempts.size} تلاش معما.",
                                "Computed from $analyzedCount analyzed games and ${attempts.size} puzzle attempts."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = ChessColors.Ivory
                        )
                    }
                }
            }
        }

        // 10-Dimension Skill Metrics
        items(metrics, key = { it.key }) { metric ->
            val label = SKILL_LABELS[metric.key]?.let { tr(language, it.first, it.second) } ?: metric.key
            val barColor = when {
                metric.score == null -> ChessColors.SurfaceElevated
                metric.score >= 75 -> ChessColors.ChessGreen
                metric.score >= 55 -> ChessColors.Gold
                else -> ChessColors.Orange
            }
            Surface(
                color = ChessColors.Surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, style = MaterialTheme.typography.titleMedium, color = ChessColors.Ivory)
                        Text(
                            text = metric.score?.let { "$it / 100" }
                                ?: tr(language, "داده ناکافی", "Insufficient data"),
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (metric.score != null) barColor else ChessColors.IvoryDim
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(ChessColors.SurfaceInset)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(((metric.score ?: 0) / 100f).coerceIn(0f, 1f))
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(barColor)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        tr(
                            language,
                            "${metric.sampleCount} نمونه · اطمینان ${(metric.confidence * 100).roundToInt()}%",
                            "${metric.sampleCount} samples · ${(metric.confidence * 100).roundToInt()}% confidence"
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}
