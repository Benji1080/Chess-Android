package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.chess.ChessThemes
import com.example.model.Language
import com.example.model.PieceColor
import com.example.model.PieceType
import com.example.model.UserPreferences
import com.example.ui.i18n.tr
import com.example.ui.theme.ChessColors
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    language: Language,
    prefs: UserPreferences,
    onUpdatePrefs: ((UserPreferences) -> UserPreferences) -> Unit,
    onExportBackup: suspend () -> String,
    onRestoreBackup: suspend (String) -> Result<Triple<Int, Int, Int>>,
    onWipeAll: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var nameInput by remember(prefs.playerName) { mutableStateOf(prefs.playerName) }
    var eloInput by remember(prefs.playerElo) { mutableStateOf(prefs.playerElo.toString()) }
    var targetEloInput by remember(prefs.targetElo) { mutableStateOf(prefs.targetElo.toString()) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var restoreJsonText by remember { mutableStateOf("") }
    var showWipeDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ChessColors.Canvas),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Language & RTL/LTR
        item {
            SettingsCard(title = tr(language, "زبان و جهت نمایش", "Language & Direction")) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = prefs.language == Language.FA,
                        onClick = { onUpdatePrefs { it.copy(language = Language.FA) } },
                        label = { Text("فارسی (RTL)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChessColors.ChessGreen.copy(alpha = 0.22f),
                            selectedLabelColor = ChessColors.ChessGreen
                        ),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_lang_fa")
                    )
                    FilterChip(
                        selected = prefs.language == Language.EN,
                        onClick = { onUpdatePrefs { it.copy(language = Language.EN) } },
                        label = { Text("English (LTR)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChessColors.ChessGreen.copy(alpha = 0.22f),
                            selectedLabelColor = ChessColors.ChessGreen
                        ),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_lang_en")
                    )
                }
            }
        }

        // Profile
        item {
            SettingsCard(title = tr(language, "مشخصات بازیکن", "Player Profile")) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = {
                        nameInput = it
                        onUpdatePrefs { p -> p.copy(playerName = it.ifBlank { "Player" }) }
                    },
                    label = { Text(tr(language, "نام نمایشی", "Display name")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = eloInput,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() }.take(4)
                            eloInput = clean
                            clean.toIntOrNull()?.let { v ->
                                if (v in 400..3200) onUpdatePrefs { p -> p.copy(playerElo = v) }
                            }
                        },
                        label = { Text(tr(language, "ریتینگ فعلی", "Current Elo")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = targetEloInput,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() }.take(4)
                            targetEloInput = clean
                            clean.toIntOrNull()?.let { v ->
                                if (v in 600..3500) onUpdatePrefs { p -> p.copy(targetElo = v) }
                            }
                        },
                        label = { Text(tr(language, "ریتینگ هدف", "Target Elo")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Engine depth
        item {
            SettingsCard(title = tr(language, "موتور تحلیل آفلاین", "Local Analysis Engine")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(tr(language, "عمق تحلیل پیش‌فرض", "Default analysis depth"), color = ChessColors.IvoryMuted, fontSize = 13.sp)
                    Text("${prefs.defaultDepth}", fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = ChessColors.ChessGreen)
                }
                Slider(
                    value = prefs.defaultDepth.toFloat(),
                    onValueChange = { onUpdatePrefs { p -> p.copy(defaultDepth = it.toInt().coerceIn(1, 3)) } },
                    valueRange = 1f..3f,
                    steps = 1,
                    colors = SliderDefaults.colors(thumbColor = ChessColors.ChessGreen, activeTrackColor = ChessColors.ChessGreen)
                )
                Text(
                    tr(
                        language,
                        "عمق ۱ سریع، عمق ۲ متعادل، عمق ۳ دقیق‌تر روی دستگاه.",
                        "Depth 1 is instant, Depth 2 is balanced, Depth 3 searches deeper on device."
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        // Board Themes Visual Grid
        item {
            SettingsCard(title = tr(language, "طرح صفحه شطرنج", "Board Theme")) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChessThemes.BOARD_THEMES.forEach { theme ->
                        val selected = prefs.boardTheme == theme.id
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(72.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    if (selected) 2.dp else 1.dp,
                                    if (selected) ChessColors.ChessGreen else ChessColors.Hairline,
                                    RoundedCornerShape(10.dp)
                                )
                                .background(if (selected) ChessColors.ChessGreen.copy(alpha = 0.12f) else ChessColors.SurfaceInset)
                                .clickable { onUpdatePrefs { it.copy(boardTheme = theme.id) } }
                                .padding(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            ) {
                                AsyncImage(
                                    model = theme.assetPath,
                                    contentDescription = theme.nameEn,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                tr(language, theme.nameFa, theme.nameEn),
                                fontSize = 10.sp,
                                color = if (selected) ChessColors.ChessGreen else ChessColors.IvoryMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Piece Sets Visual Grid
        item {
            SettingsCard(title = tr(language, "مجموعه مهره‌ها", "Piece Set")) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChessThemes.PIECE_SETS.forEach { ps ->
                        val selected = prefs.pieceSet == ps.id
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(72.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    if (selected) 2.dp else 1.dp,
                                    if (selected) ChessColors.ChessGreen else ChessColors.Hairline,
                                    RoundedCornerShape(10.dp)
                                )
                                .background(if (selected) ChessColors.ChessGreen.copy(alpha = 0.12f) else ChessColors.SurfaceInset)
                                .clickable { onUpdatePrefs { it.copy(pieceSet = ps.id) } }
                                .padding(6.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.height(34.dp)
                            ) {
                                AsyncImage(
                                    model = ps.pieceAssetPath(PieceColor.WHITE, PieceType.KNIGHT),
                                    contentDescription = ps.nameEn,
                                    modifier = Modifier.size(28.dp)
                                )
                                AsyncImage(
                                    model = ps.pieceAssetPath(PieceColor.BLACK, PieceType.QUEEN),
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                tr(language, ps.nameFa, ps.nameEn),
                                fontSize = 10.sp,
                                color = if (selected) ChessColors.ChessGreen else ChessColors.IvoryMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Display, Sound & Haptics Toggles
        item {
            SettingsCard(title = tr(language, "نمایش، صدا و لرزش", "Display, Sound & Haptics")) {
                ToggleRow(tr(language, "مختصات صفحه", "Board coordinates"), prefs.boardCoordinates) {
                    onUpdatePrefs { p -> p.copy(boardCoordinates = it) }
                }
                HorizontalDivider(color = ChessColors.Hairline)
                ToggleRow(tr(language, "پیکان‌های راهنما و تحلیل", "Guide & analysis arrows"), prefs.showArrows) {
                    onUpdatePrefs { p -> p.copy(showArrows = it) }
                }
                HorizontalDivider(color = ChessColors.Hairline)
                ToggleRow(tr(language, "صدای اصلی", "Master sound"), prefs.soundEnabled) {
                    onUpdatePrefs { p -> p.copy(soundEnabled = it) }
                }
                HorizontalDivider(color = ChessColors.Hairline)
                ToggleRow(tr(language, "صدای حرکت", "Move sound"), prefs.soundMoveEnabled) {
                    onUpdatePrefs { p -> p.copy(soundMoveEnabled = it) }
                }
                HorizontalDivider(color = ChessColors.Hairline)
                ToggleRow(tr(language, "صدای زدن مهره", "Capture sound"), prefs.soundCaptureEnabled) {
                    onUpdatePrefs { p -> p.copy(soundCaptureEnabled = it) }
                }
                HorizontalDivider(color = ChessColors.Hairline)
                ToggleRow(tr(language, "صدای کیش", "Check sound"), prefs.soundCheckEnabled) {
                    onUpdatePrefs { p -> p.copy(soundCheckEnabled = it) }
                }
                HorizontalDivider(color = ChessColors.Hairline)
                ToggleRow(tr(language, "بازخورد لمسی (لرزش)", "Haptic feedback"), prefs.hapticsEnabled) {
                    onUpdatePrefs { p -> p.copy(hapticsEnabled = it) }
                }
            }
        }

        // Backup / Restore / Wipe
        item {
            SettingsCard(title = tr(language, "پشتیبان‌گیری و داده‌ها", "Backup & Data")) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        color = ChessColors.SurfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .border(1.dp, ChessColors.LineStrong, RoundedCornerShape(10.dp))
                            .clickable {
                                scope.launch {
                                    val json = onExportBackup()
                                    clipboard.setText(AnnotatedString(json))
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/json"
                                        putExtra(Intent.EXTRA_TEXT, json)
                                    }
                                    runCatching {
                                        context.startActivity(Intent.createChooser(shareIntent, tr(language, "اشتراک پشتیبان", "Share Backup")))
                                    }
                                    onShowToast(tr(language, "پشتیبان JSON در کلیپ‌بورد کپی شد.", "Backup JSON copied to clipboard."))
                                }
                            }
                            .testTag("settings_export_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(Icons.Filled.Backup, null, tint = ChessColors.ChessGreen, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr(language, "خروجی JSON", "Export JSON"), color = ChessColors.Ivory, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Surface(
                        color = ChessColors.SurfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .border(1.dp, ChessColors.LineStrong, RoundedCornerShape(10.dp))
                            .clickable { showRestoreDialog = true }
                            .testTag("settings_restore_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(Icons.Filled.Restore, null, tint = ChessColors.Blue, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr(language, "بازیابی JSON", "Restore JSON"), color = ChessColors.Ivory, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Surface(
                    color = ChessColors.Danger.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .border(1.dp, ChessColors.Danger.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .clickable { showWipeDialog = true }
                        .testTag("settings_wipe_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(Icons.Filled.DeleteForever, null, tint = ChessColors.Danger, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr(language, "پاک کردن تمام داده‌های محلی", "Wipe All Local Data"), color = ChessColors.Danger, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showRestoreDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            containerColor = ChessColors.Surface,
            title = { Text(tr(language, "بازیابی پشتیبان JSON", "Restore Backup JSON"), color = ChessColors.Ivory) },
            text = {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = restoreJsonText,
                        onValueChange = { restoreJsonText = it },
                        label = { Text("JSON") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        val res = onRestoreBackup(restoreJsonText)
                        res.onSuccess { (g, p, s) ->
                            showRestoreDialog = false
                            restoreJsonText = ""
                            onShowToast(tr(language, "بازیابی شد: $g بازی، $p معما، $s جلسه", "Restored $g games, $p puzzles, $s sessions"))
                        }.onFailure {
                            onShowToast(tr(language, "فرمت JSON نامعتبر است.", "Invalid backup JSON."))
                        }
                    }
                }) { Text(tr(language, "بازیابی", "Restore"), color = ChessColors.ChessGreen) }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreDialog = false }) {
                    Text(tr(language, "انصراف", "Cancel"), color = ChessColors.IvoryMuted)
                }
            }
        )
    }

    if (showWipeDialog) {
        AlertDialog(
            onDismissRequest = { showWipeDialog = false },
            containerColor = ChessColors.Surface,
            title = { Text(tr(language, "پاک کردن تمام داده‌ها؟", "Wipe all data?"), color = ChessColors.Ivory) },
            text = {
                Text(
                    tr(language, "تمام بازی‌ها، معماها، تنظیمات و آمارها حذف و به حالت اولیه بازگردانده می‌شوند.", "All games, puzzles, stats, and preferences will be reset."),
                    color = ChessColors.IvoryMuted
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showWipeDialog = false
                    onWipeAll()
                    onShowToast(tr(language, "داده‌ها پاک شدند.", "Local data cleared."))
                }) { Text(tr(language, "حذف کامل", "Wipe"), color = ChessColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { showWipeDialog = false }) {
                    Text(tr(language, "انصراف", "Cancel"), color = ChessColors.IvoryMuted)
                }
            }
        )
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Surface(
        color = ChessColors.Surface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium, color = ChessColors.Ivory)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = ChessColors.Ivory, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = ChessColors.ChessGreen)
        )
    }
}
