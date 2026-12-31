package com.example.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.todayIsoDate
import com.example.model.DailyTrainingPlan
import com.example.model.Language
import com.example.model.NavRoute
import com.example.model.TrainingCategory
import com.example.model.TrainingSession
import com.example.model.UserPreferences
import com.example.ui.i18n.THEME_LABELS
import com.example.ui.i18n.tr
import com.example.ui.theme.ChessColors
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun DailyTrainingScreen(
    language: Language,
    prefs: UserPreferences,
    dailyPlan: DailyTrainingPlan,
    sessions: List<TrainingSession>,
    onChangeTargetMinutes: (Int) -> Unit,
    onLogSession: (TrainingCategory, Int, String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onNavigate: (NavRoute) -> Unit
) {
    val today = remember { todayIsoDate() }
    val todaySessions = remember(sessions, today) {
        sessions.filter { it.date == today }.sortedByDescending { it.completedAt }
    }
    val totalDone = remember(dailyPlan) { dailyPlan.blocks.sumOf { it.completedMinutes } }
    val pct = (totalDone.toFloat() / dailyPlan.totalTargetMinutes.coerceAtLeast(1)).coerceIn(0f, 1f)

    var customCategory by remember { mutableStateOf<TrainingCategory?>(null) }
    var customMinutes by remember { mutableStateOf("20") }
    var customNotes by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ChessColors.Canvas),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Overview & target selector
        item {
            Surface(
                color = ChessColors.Surface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ChessColors.LineStrong, RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                tr(language, "برنامه تمرین روزانه", "Daily Training Plan"),
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(today, fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            "${totalDone} / ${dailyPlan.totalTargetMinutes}m",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = ChessColors.ChessGreen
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(ChessColors.SurfaceInset)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(pct)
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(ChessColors.ChessGreen)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        tr(language, "هدف روزانه (دقیقه)", "Daily target (minutes)"),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(60, 90, 120, 180).forEach { mins ->
                            FilterChip(
                                selected = prefs.dailyTargetMinutes == mins,
                                onClick = { onChangeTargetMinutes(mins) },
                                label = { Text("${mins}m", fontFamily = JetBrainsMonoFamily) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ChessColors.ChessGreen.copy(alpha = 0.22f),
                                    selectedLabelColor = ChessColors.ChessGreen
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }
        }

        // Weakness adaptation banner
        dailyPlan.adaptedFromWeakness?.let { weak ->
            val label = THEME_LABELS[weak]?.let { tr(language, it.first, it.second) } ?: weak.code
            item {
                Surface(
                    color = ChessColors.Gold.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ChessColors.Gold.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AutoAwesome, null, tint = ChessColors.Gold, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                tr(language, "تطبیق هوشمند برنامه", "Adaptive Shift Active"),
                                color = ChessColors.Gold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text(
                                tr(
                                    language,
                                    "به دلیل ضعف ثبت‌شده در «$label»، زمان بیشتری به تاکتیک اختصاص یافت.",
                                    "Extra time shifted to tactics based on recorded misses in $label."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = ChessColors.Ivory
                            )
                        }
                    }
                }
            }
        }

        // Block cards
        items(dailyPlan.blocks, key = { it.id }) { block ->
            val blockPct = (block.completedMinutes.toFloat() / block.targetMinutes.coerceAtLeast(1)).coerceIn(0f, 1f)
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
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onNavigate(block.route) }
                        ) {
                            Text(
                                tr(language, block.titleFa, block.titleEn),
                                style = MaterialTheme.typography.titleMedium,
                                color = ChessColors.Ivory
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                tr(language, block.focusNoteFa, block.focusNoteEn),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${block.completedMinutes}/${block.targetMinutes}m",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = if (blockPct >= 1f) ChessColors.ChessGreen else ChessColors.Ivory
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(ChessColors.SurfaceInset)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(blockPct)
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (blockPct >= 1f) ChessColors.ChessGreen else ChessColors.Gold)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickLogButton("+15m") { onLogSession(block.category, 15, "") }
                        QuickLogButton("+30m") { onLogSession(block.category, 30, "") }
                        Surface(
                            color = ChessColors.Canvas,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .border(1.dp, ChessColors.LineStrong, RoundedCornerShape(8.dp))
                                .clickable {
                                    customCategory = block.category
                                    customMinutes = "20"
                                    customNotes = ""
                                }
                                .testTag("training_custom_${block.category.code}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Filled.Add, null, tint = ChessColors.IvoryMuted, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(tr(language, "دلخواه", "Custom"), color = ChessColors.IvoryMuted, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        // Today's logged sessions
        item {
            Surface(
                color = ChessColors.Surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                    Text(
                        tr(language, "جلسات ثبت‌شده امروز", "Today's Logged Sessions"),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    if (todaySessions.isEmpty()) {
                        Text(
                            tr(language, "هنوز جلسه‌ای امروز ثبت نشده است.", "No sessions logged today yet."),
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        todaySessions.forEachIndexed { idx, s ->
                            if (idx > 0) HorizontalDivider(color = ChessColors.Hairline)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${s.category.code.replace('_', ' ').replaceFirstChar { it.uppercase() }} · ${s.minutes}m",
                                        color = ChessColors.Ivory,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                    if (s.notes.isNotBlank()) {
                                        Text(s.notes, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                IconButton(onClick = { onDeleteSession(s.id) }) {
                                    Icon(Icons.Filled.Delete, tr(language, "حذف", "Delete"), tint = ChessColors.IvoryDim)
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }

    customCategory?.let { cat ->
        AlertDialog(
            onDismissRequest = { customCategory = null },
            containerColor = ChessColors.Surface,
            title = { Text(tr(language, "ثبت زمان تمرین", "Log Training Time"), color = ChessColors.Ivory) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = customMinutes,
                        onValueChange = { customMinutes = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text(tr(language, "دقیقه", "Minutes")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customNotes,
                        onValueChange = { customNotes = it },
                        label = { Text(tr(language, "یادداشت (اختیاری)", "Notes (optional)")) },
                        singleLine = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val m = customMinutes.toIntOrNull()?.coerceIn(1, 360) ?: 15
                    onLogSession(cat, m, customNotes)
                    customCategory = null
                }) { Text(tr(language, "ثبت", "Save"), color = ChessColors.ChessGreen) }
            },
            dismissButton = {
                TextButton(onClick = { customCategory = null }) {
                    Text(tr(language, "انصراف", "Cancel"), color = ChessColors.IvoryMuted)
                }
            }
        )
    }
}

@Composable
private fun QuickLogButton(label: String, onClick: () -> Unit) {
    Surface(
        color = ChessColors.ChessGreen.copy(alpha = 0.16f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .border(1.dp, ChessColors.ChessGreen.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(label, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = ChessColors.ChessGreen, fontSize = 12.sp)
        }
    }
}
