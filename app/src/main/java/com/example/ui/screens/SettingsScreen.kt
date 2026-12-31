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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.audio.ChessSoundPlayer
import com.example.chess.ChessThemes
import com.example.engine.StockfishDownloadState
import com.example.engine.StockfishManager
import com.example.engine.StockfishVariant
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
    stockfishState: StockfishDownloadState,
    onUpdatePrefs: ((UserPreferences) -> UserPreferences) -> Unit,
    onDownloadStockfish: (StockfishVariant) -> Unit,
    onCancelStockfishDownload: () -> Unit,
    onDeleteStockfish: (StockfishVariant) -> Unit,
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

    val activeVariant = StockfishManager.resolveActiveVariant(context, prefs.engineMode)
    val usingStockfish = activeVariant != null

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
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(
                        selected = prefs.language == Language.FA,
                        onClick = { onUpdatePrefs { it.copy(language = Language.FA) } },
                        label = { Text("فارسی (RTL)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChessColors.ChessGreen.copy(alpha = 0.22f),
                            selectedLabelColor = ChessColors.ChessGreen
                        ),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_lang_fa")
                    )
                    FilterChip(
                        selected = prefs.language == Language.EN,
                        onClick = { onUpdatePrefs { it.copy(language = Language.EN) } },
                        label = { Text("English (LTR)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChessColors.ChessGreen.copy(alpha = 0.22f),
                            selectedLabelColor = ChessColors.ChessGreen
                        ),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_lang_en")
                    )
                }
            }
        }

        // Engine Management & Stockfish 19.0.2 Downloader
        item {
            SettingsCard(title = tr(language, "موتور تحلیل (Stockfish 19 و داخلی)", "Analysis Engine (Stockfish 19 & Local)")) {
                val activeLabel = StockfishManager.activeEngineLabel(context, prefs.engineMode, language == Language.FA)
                Surface(
                    color = ChessColors.SurfaceInset,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ChessColors.ChessGreen.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.Memory, null, tint = ChessColors.ChessGreen, modifier = Modifier.size(20.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tr(language, "موتور فعال:", "Active Engine:"), color = ChessColors.IvoryDim, fontSize = 11.sp)
                            Text(activeLabel, color = ChessColors.Ivory, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    tr(
                        language,
                        "برای تحلیل دقیق‌تر مثل نسخه اصلی وب، می‌توانید نسخه رسمی تک‌نخی Stockfish 19.0.2 (Lite یا Full NNUE) را یک‌بار دانلود کنید تا روی دستگاه آفلاین اجرا شود.",
                        "Download official single-threaded Stockfish 19.0.2 WASM (Lite or Full NNUE) once to run powerful offline analysis on device."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = ChessColors.IvoryMuted
                )
                Spacer(Modifier.height(10.dp))

                StockfishVariantRow(
                    language = language,
                    variant = StockfishVariant.LITE,
                    installed = stockfishState.liteInstalled,
                    selected = prefs.engineMode == StockfishVariant.LITE.id || (prefs.engineMode == "auto" && activeVariant == StockfishVariant.LITE),
                    downloading = stockfishState.downloadingVariant == StockfishVariant.LITE,
                    anyDownloading = stockfishState.downloadingVariant != null,
                    downloadState = stockfishState,
                    onSelect = { onUpdatePrefs { p -> p.copy(engineMode = StockfishVariant.LITE.id, defaultDepth = p.defaultDepth.coerceIn(8, 14)) } },
                    onDownload = { onDownloadStockfish(StockfishVariant.LITE) },
                    onCancel = onCancelStockfishDownload,
                    onDelete = { onDeleteStockfish(StockfishVariant.LITE) }
                )
                Spacer(Modifier.height(8.dp))
                StockfishVariantRow(
                    language = language,
                    variant = StockfishVariant.FULL,
                    installed = stockfishState.fullInstalled,
                    selected = prefs.engineMode == StockfishVariant.FULL.id || (prefs.engineMode == "auto" && activeVariant == StockfishVariant.FULL),
                    downloading = stockfishState.downloadingVariant == StockfishVariant.FULL,
                    anyDownloading = stockfishState.downloadingVariant != null,
                    downloadState = stockfishState,
                    onSelect = { onUpdatePrefs { p -> p.copy(engineMode = StockfishVariant.FULL.id, defaultDepth = p.defaultDepth.coerceIn(10, 16)) } },
                    onDownload = { onDownloadStockfish(StockfishVariant.FULL) },
                    onCancel = onCancelStockfishDownload,
                    onDelete = { onDeleteStockfish(StockfishVariant.FULL) }
                )
                Spacer(Modifier.height(8.dp))

                // Local Kotlin Engine option
                val localSelected = prefs.engineMode == "local" || activeVariant == null
                Surface(
                    color = if (localSelected) ChessColors.ChessGreen.copy(alpha = 0.14f) else ChessColors.SurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (localSelected) ChessColors.ChessGreen else ChessColors.Hairline,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onUpdatePrefs { p -> p.copy(engineMode = "local", defaultDepth = p.defaultDepth.coerceIn(1, 5)) } }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                tr(language, "موتور آفلاین داخلی (بدون دانلود)", "Built-in Local Engine (No Download)"),
                                color = ChessColors.Ivory,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                            Text(
                                tr(language, "ارتقایافته با جدول انتقال، جستجوی آرامش عمق ۴ و مرتب‌سازی PV", "Upgraded with TT, killer moves, history & quiescence depth 4"),
                                color = ChessColors.IvoryDim,
                                fontSize = 11.sp
                            )
                        }
                        if (localSelected) {
                            Icon(Icons.Filled.CheckCircle, null, tint = ChessColors.ChessGreen, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                stockfishState.errorEn?.let { err ->
                    Spacer(Modifier.height(8.dp))
                    Text(tr(language, stockfishState.errorFa ?: err, err), color = ChessColors.Danger, fontSize = 12.sp)
                }

                Spacer(Modifier.height(12.dp))
                val minD = if (usingStockfish) 6 else 1
                val maxD = if (usingStockfish) 16 else 5
                val shownDepth = prefs.defaultDepth.coerceIn(minD, maxD)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(tr(language, "عمق تحلیل پیش‌فرض", "Default analysis depth"), color = ChessColors.IvoryMuted, fontSize = 13.sp)
                    Text("$shownDepth", fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = ChessColors.ChessGreen)
                }
                Slider(
                    value = shownDepth.toFloat(),
                    onValueChange = { onUpdatePrefs { p -> p.copy(defaultDepth = it.toInt().coerceIn(minD, maxD)) } },
                    valueRange = minD.toFloat()..maxD.toFloat(),
                    steps = (maxD - minD - 1).coerceAtLeast(0),
                    colors = SliderDefaults.colors(thumbColor = ChessColors.ChessGreen, activeTrackColor = ChessColors.ChessGreen)
                )
                Text(
                    if (usingStockfish) {
                        tr(language, "برای Stockfish عمق ۱۰ تا ۱۴ تعادل عالی بین دقت و سرعت است.", "For Stockfish, depth 10–14 balances speed and strength.")
                    } else {
                        tr(language, "برای موتور داخلی عمق ۳ سریع و عمق ۴ تا ۵ دقیق‌تر است.", "For Local Engine, depth 3 is fast; depth 4–5 is deeper.")
                    },
                    style = MaterialTheme.typography.bodySmall
                )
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
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Display, Sound & Haptics Toggles + Test Sound button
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
                Spacer(Modifier.height(10.dp))
                Surface(
                    color = ChessColors.ChessGreen.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .border(1.dp, ChessColors.ChessGreen.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .clickable { ChessSoundPlayer.playTest(context) }
                        .testTag("settings_test_sound_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(Icons.Filled.VolumeUp, null, tint = ChessColors.ChessGreen, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr(language, "تست صدای حرکت و زدن مهره", "Test Move & Capture Sound"), color = ChessColors.ChessGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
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
                            Text(tr(language, "خروجی JSON", "Export JSON"), color = ChessColors.Ivory, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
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
                            Text(tr(language, "بازیابی JSON", "Restore JSON"), color = ChessColors.Ivory, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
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
private fun StockfishVariantRow(
    language: Language,
    variant: StockfishVariant,
    installed: Boolean,
    selected: Boolean,
    downloading: Boolean,
    anyDownloading: Boolean,
    downloadState: StockfishDownloadState,
    onSelect: () -> Unit,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit
) {
    val borderColor = when {
        selected -> ChessColors.ChessGreen
        downloading -> ChessColors.Gold
        else -> ChessColors.Hairline
    }
    Surface(
        color = if (selected) ChessColors.ChessGreen.copy(alpha = 0.14f) else ChessColors.SurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(enabled = installed) { onSelect() }
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        tr(language, variant.displayNameFa, variant.displayName),
                        color = ChessColors.Ivory,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        if (installed) tr(language, "نصب شده · ${variant.approxSizeMb}", "Installed · ${variant.approxSizeMb}")
                        else tr(language, "حجم دانلود: ${variant.approxSizeMb} (v19.0.2)", "Download size: ${variant.approxSizeMb} (v19.0.2)"),
                        color = if (installed) ChessColors.ChessGreen else ChessColors.IvoryDim,
                        fontSize = 11.sp
                    )
                }
                Spacer(Modifier.width(8.dp))
                when {
                    downloading -> {
                        IconButton(onClick = onCancel) {
                            Icon(Icons.Filled.Close, tr(language, "لغو دانلود", "Cancel download"), tint = ChessColors.Danger)
                        }
                    }
                    installed -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (selected) {
                                Icon(Icons.Filled.CheckCircle, null, tint = ChessColors.ChessGreen, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(4.dp))
                            }
                            IconButton(onClick = onDelete) {
                                Icon(Icons.Filled.Delete, tr(language, "حذف مدل", "Delete model"), tint = ChessColors.IvoryDim)
                            }
                        }
                    }
                    else -> {
                        Surface(
                            color = if (anyDownloading) ChessColors.SurfaceInset else ChessColors.ChessGreen,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable(enabled = !anyDownloading) { onDownload() }
                                .testTag("download_${variant.id}_btn")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    Icons.Filled.CloudDownload,
                                    null,
                                    tint = if (anyDownloading) ChessColors.IvoryDim else ChessColors.ChessGreenInk,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    tr(language, "دانلود", "Download"),
                                    color = if (anyDownloading) ChessColors.IvoryDim else ChessColors.ChessGreenInk,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
            if (downloading) {
                LinearProgressIndicator(
                    progress = { downloadState.progress },
                    modifier = Modifier.fillMaxWidth(),
                    color = ChessColors.Gold,
                    trackColor = ChessColors.SurfaceInset
                )
                val mbDone = downloadState.downloadedBytes / (1024.0 * 1024.0)
                val mbTotal = downloadState.totalBytes / (1024.0 * 1024.0)
                Text(
                    tr(language, downloadState.statusFa, downloadState.statusEn) +
                        "  (%.1f / %.1f MB)".format(mbDone, mbTotal),
                    fontFamily = JetBrainsMonoFamily,
                    color = ChessColors.Gold,
                    fontSize = 10.5.sp
                )
            }
        }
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
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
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
