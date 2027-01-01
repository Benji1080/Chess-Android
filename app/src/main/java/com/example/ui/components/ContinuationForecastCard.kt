package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.ContinuationForecast
import com.example.engine.formatEvalLabel
import com.example.model.Language
import com.example.model.PieceColor
import com.example.ui.i18n.tr
import com.example.ui.theme.ChessColors
import com.example.ui.theme.JetBrainsMonoFamily

/**
 * Interactive 5-move continuation forecast card shown in Puzzles after the user
 * guesses Moves 1 and 2 correctly. Supports tap-to-preview, Prev/Next stepping,
 * Reset, and animated Auto-Play directly on the chessboard.
 */
@Composable
fun ContinuationForecastCard(
    language: Language,
    loading: Boolean,
    forecast: ContinuationForecast?,
    previewPlyIndex: Int, // 0 = base position right after Move 2, 1..steps.size = predicted plies
    autoPlaying: Boolean,
    onSelectPly: (Int) -> Unit,
    onToggleAutoPlay: () -> Unit,
    onResetToBase: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = loading || forecast != null,
        enter = fadeIn() + slideInVertically { it / 4 }
    ) {
        Surface(
            color = ChessColors.Surface,
            shape = RoundedCornerShape(14.dp),
            modifier = modifier
                .fillMaxWidth()
                .border(1.dp, ChessColors.Gold.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                .testTag("puzzle_forecast_card")
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = ChessColors.Gold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            tr(language, "پیش‌بینی تا ۵ حرکت بعد", "Next 5-Move Forecast"),
                            color = ChessColors.Gold,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                    forecast?.let { fc ->
                        val topScore = fc.steps.firstOrNull()?.score
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (topScore != null) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Surface(
                                        color = ChessColors.ChessGreen.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            formatEvalLabel(topScore),
                                            color = ChessColors.ChessGreen,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                if (loading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        CircularProgressIndicator(
                            color = ChessColors.Gold,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            tr(language, "در حال محاسبه بهترین ادامه ۵ حرکتی...", "Calculating strongest 5-move continuation..."),
                            color = ChessColors.IvoryMuted,
                            fontSize = 12.sp
                        )
                    }
                } else if (forecast != null) {
                    Text(
                        tr(language, "موتور: ${forecast.engineName}", "Engine: ${forecast.engineName}"),
                        color = ChessColors.IvoryDim,
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.height(8.dp))

                    if (forecast.steps.isNotEmpty()) {
                        // Scrollable LTR move continuation pills
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                forecast.steps.forEachIndexed { idx, step ->
                                    val ply = idx + 1
                                    val isCurrent = previewPlyIndex == ply
                                    val prefix = if (step.color == PieceColor.WHITE) "${step.moveNumber}." else "${step.moveNumber}..."
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .heightIn(min = 36.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (isCurrent) ChessColors.Gold
                                                else if (ply < previewPlyIndex) ChessColors.ChessGreen.copy(alpha = 0.16f)
                                                else ChessColors.SurfaceElevated
                                            )
                                            .border(
                                                1.dp,
                                                if (isCurrent) ChessColors.Gold else ChessColors.LineStrong,
                                                RoundedCornerShape(8.dp)
                                            )
                                            .clickable { onSelectPly(ply) }
                                            .padding(horizontal = 9.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = "$prefix ${step.san}",
                                            color = if (isCurrent) ChessColors.ChessGreenInk else ChessColors.Ivory,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        // Interactive playback controls (48dp touch targets)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onResetToBase,
                                    enabled = previewPlyIndex > 0,
                                    modifier = Modifier.testTag("forecast_reset_btn")
                                ) {
                                    Icon(
                                        Icons.Filled.Replay,
                                        contentDescription = tr(language, "بازگشت به حرکت ۲", "Back to move 2"),
                                        tint = if (previewPlyIndex > 0) ChessColors.Ivory else ChessColors.IvoryDim,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onSelectPly((previewPlyIndex - 1).coerceAtLeast(0)) },
                                    enabled = previewPlyIndex > 0,
                                    modifier = Modifier.testTag("forecast_prev_btn")
                                ) {
                                    Icon(
                                        Icons.Filled.SkipPrevious,
                                        contentDescription = tr(language, "حرکت قبلی", "Previous"),
                                        tint = if (previewPlyIndex > 0) ChessColors.Ivory else ChessColors.IvoryDim,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onToggleAutoPlay,
                                    modifier = Modifier.testTag("forecast_play_btn")
                                ) {
                                    Icon(
                                        if (autoPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = tr(language, "پخش خودکار", "Auto-play"),
                                        tint = ChessColors.Gold,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onSelectPly((previewPlyIndex + 1).coerceAtMost(forecast.steps.size)) },
                                    enabled = previewPlyIndex < forecast.steps.size,
                                    modifier = Modifier.testTag("forecast_next_btn")
                                ) {
                                    Icon(
                                        Icons.Filled.SkipNext,
                                        contentDescription = tr(language, "حرکت بعدی", "Next"),
                                        tint = if (previewPlyIndex < forecast.steps.size) ChessColors.Ivory else ChessColors.IvoryDim,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Text(
                                text = tr(
                                    language,
                                    "نیم‌حرکت $previewPlyIndex از ${forecast.steps.size}",
                                    "Ply $previewPlyIndex / ${forecast.steps.size}"
                                ),
                                color = ChessColors.IvoryMuted,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp
                            )
                        }
                    }

                    val note = tr(language, forecast.terminalNoteFa ?: "", forecast.terminalNoteEn ?: "")
                    if (note.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = note,
                            color = ChessColors.ChessGreen,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
