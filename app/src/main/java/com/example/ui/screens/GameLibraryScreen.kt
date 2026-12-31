package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Language
import com.example.model.StoredGame
import com.example.ui.components.ChessPrimaryButton
import com.example.ui.i18n.tr
import com.example.ui.theme.ChessColors
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun GameLibraryScreen(
    language: Language,
    games: List<StoredGame>,
    onOpenGame: (String) -> Unit,
    onDeleteGame: (String) -> Unit,
    onImportPgn: (String) -> Int,
    onMessage: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") } // all | analyzed | sparring | sample
    var showImportDialog by remember { mutableStateOf(false) }
    var pgnText by remember { mutableStateOf("") }

    val filtered = remember(games, query, filter) {
        games.filter { g ->
            val matchFilter = when (filter) {
                "analyzed" -> g.summary != null
                "sparring" -> g.source == "sparring"
                "sample" -> g.source == "sample"
                else -> true
            }
            val q = query.trim().lowercase()
            val matchQuery = q.isEmpty() ||
                g.white.lowercase().contains(q) ||
                g.black.lowercase().contains(q) ||
                (g.openingName?.lowercase()?.contains(q) == true) ||
                (g.openingEco?.lowercase()?.contains(q) == true)
            matchFilter && matchQuery
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(ChessColors.Canvas),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(tr(language, "کتابخانه بازی‌ها", "Game Library"), style = MaterialTheme.typography.headlineMedium)
                    Text(tr(language, "${games.size} بازی ذخیره شده محلی", "${games.size} games stored locally"), style = MaterialTheme.typography.bodySmall)
                }
                ChessPrimaryButton(
                    text = tr(language, "افزودن PGN", "Import"),
                    testTag = "open_import_pgn_btn",
                    onClick = { showImportDialog = true },
                    modifier = Modifier.width(136.dp),
                    leading = { Icon(Icons.Filled.Add, null, tint = ChessColors.ChessGreenInk, modifier = Modifier.size(16.dp)) }
                )
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(tr(language, "جستجوی بازیکن یا گشایش...", "Search player or opening..."), color = ChessColors.IvoryDim) },
                leadingIcon = { Icon(Icons.Filled.Search, null, tint = ChessColors.IvoryDim) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ChessColors.ChessGreen,
                    unfocusedBorderColor = ChessColors.LineStrong,
                    focusedTextColor = ChessColors.Ivory,
                    unfocusedTextColor = ChessColors.Ivory,
                    focusedContainerColor = ChessColors.Surface,
                    unfocusedContainerColor = ChessColors.Surface
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "all" to tr(language, "همه", "All"),
                    "analyzed" to tr(language, "تحلیل‌شده", "Analyzed"),
                    "sparring" to tr(language, "با موتور", "Sparring"),
                    "sample" to tr(language, "نمونه", "Samples")
                ).forEach { (id, lbl) ->
                    FilterChip(
                        selected = filter == id,
                        onClick = { filter = id },
                        label = { Text(lbl) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChessColors.ChessGreen,
                            selectedLabelColor = ChessColors.ChessGreenInk
                        )
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Surface(
                    color = ChessColors.Surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp)).padding(28.dp)
                ) {
                    Text(
                        tr(language, "بازی‌ای با این فیلتر پیدا نشد.", "No matching games found."),
                        color = ChessColors.IvoryDim,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { g ->
                Surface(
                    color = ChessColors.Surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ChessColors.Hairline, RoundedCornerShape(12.dp))
                        .clickable { onOpenGame(g.id) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    "${g.white} — ${g.black}",
                                    color = ChessColors.Ivory,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "${g.date} · ${g.openingName ?: g.openingEco ?: "Open"} · ${g.moveCount} ${tr(language, "حرکت", "moves")} · ${g.result}",
                                color = ChessColors.IvoryDim,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(color = ChessColors.SurfaceElevated, shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        g.source.uppercase(),
                                        color = ChessColors.IvoryMuted,
                                        fontSize = 10.sp,
                                        fontFamily = JetBrainsMonoFamily,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                if (g.summary != null) {
                                    Surface(color = ChessColors.ChessGreen.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            "%.0f%% / %.0f%%".format(g.summary.whiteAccuracy, g.summary.blackAccuracy),
                                            color = ChessColors.ChessGreen,
                                            fontSize = 10.sp,
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Row {
                            IconButton(onClick = { onOpenGame(g.id) }) {
                                Icon(Icons.Filled.Science, tr(language, "تحلیل", "Analyze"), tint = ChessColors.ChessGreen)
                            }
                            IconButton(onClick = { onDeleteGame(g.id) }) {
                                Icon(Icons.Filled.DeleteOutline, tr(language, "حذف", "Delete"), tint = ChessColors.IvoryDim)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = ChessColors.Surface,
            title = { Text(tr(language, "وارد کردن PGN", "Import PGN Games"), color = ChessColors.Ivory) },
            text = {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = pgnText,
                        onValueChange = { pgnText = it },
                        placeholder = { Text("1. e4 e5 2. Nf3 Nc6 3. Bc4 ...", color = ChessColors.IvoryDim) },
                        minLines = 6,
                        maxLines = 12,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ChessColors.ChessGreen,
                            unfocusedBorderColor = ChessColors.LineStrong,
                            focusedTextColor = ChessColors.Ivory,
                            unfocusedTextColor = ChessColors.Ivory
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val count = onImportPgn(pgnText)
                    if (count > 0) {
                        onMessage(tr(language, "$count بازی اضافه شد", "Imported $count game(s)"))
                        pgnText = ""
                        showImportDialog = false
                    } else {
                        onMessage(tr(language, "متن PGN معتبر نیست", "Invalid PGN text"))
                    }
                }) {
                    Text(tr(language, "وارد کردن", "Import"), color = ChessColors.ChessGreen, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text(tr(language, "انصراف", "Cancel"), color = ChessColors.IvoryMuted)
                }
            }
        )
    }
}
