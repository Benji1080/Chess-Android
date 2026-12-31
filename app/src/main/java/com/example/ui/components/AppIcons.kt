package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.model.NavRoute

fun routeIcon(route: NavRoute): ImageVector = when (route) {
    NavRoute.DASHBOARD -> Icons.Filled.Dashboard
    NavRoute.PLAY -> Icons.Filled.SportsEsports
    NavRoute.ANALYSIS -> Icons.Filled.Science
    NavRoute.LIBRARY -> Icons.Filled.FolderOpen
    NavRoute.PUZZLES -> Icons.Filled.Lightbulb
    NavRoute.OPENING_PUZZLES -> Icons.Filled.TrackChanges
    NavRoute.TRAINING -> Icons.Filled.CalendarMonth
    NavRoute.OPENINGS -> Icons.Filled.Book
    NavRoute.ENDGAMES -> Icons.Filled.EmojiEvents
    NavRoute.INTELLIGENCE -> Icons.Filled.Psychology
    NavRoute.PROGRESS -> Icons.Filled.BarChart
    NavRoute.SETTINGS -> Icons.Filled.Settings
}
