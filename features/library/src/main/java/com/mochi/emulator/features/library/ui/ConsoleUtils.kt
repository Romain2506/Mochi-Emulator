package com.mochi.emulator.features.library.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TabletMac
import androidx.compose.material.icons.filled.VideogameAsset
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size
import com.mochi.emulator.common.model.ConsoleType
import com.mochi.emulator.designsystem.theme.MochiColors

/**
 * Returns the appropriate icon for a console type.
 */
@Composable
fun ConsoleIcon(
    consoleType: String,
    size: Dp = 32.dp,
    color: Color,
) {
    val icon = when (consoleType) {
        ConsoleType.GAME_BOY.id -> Icons.Filled.VideogameAsset
        ConsoleType.GAME_BOY_COLOR.id -> Icons.Filled.ColorLens
        ConsoleType.GAME_BOY_ADVANCE.id -> Icons.Filled.SportsEsports
        ConsoleType.NINTENDO_DS.id -> Icons.Filled.TabletMac
        else -> Icons.Filled.VideogameAsset
    }

    androidx.compose.material3.Icon(
        imageVector = icon,
        contentDescription = getConsoleDisplayName(consoleType),
        tint = color,
        modifier = androidx.compose.ui.Modifier.size(size)
    )
}

/**
 * Returns the color associated with a console type.
 */
fun getConsoleColor(consoleType: String, colors: MochiColors): Color = when (consoleType) {
    ConsoleType.GAME_BOY.id -> colors.gameBoyGreen
    ConsoleType.GAME_BOY_COLOR.id -> colors.gameBoyLightGreen
    ConsoleType.GAME_BOY_ADVANCE.id -> colors.gbaPurple
    ConsoleType.NINTENDO_DS.id -> colors.dsBlue
    else -> colors.primary
}

/**
 * Returns the full display name for a console type.
 */
fun getConsoleDisplayName(consoleType: String): String = when (consoleType) {
    ConsoleType.GAME_BOY.id -> "Game Boy"
    ConsoleType.GAME_BOY_COLOR.id -> "Game Boy Color"
    ConsoleType.GAME_BOY_ADVANCE.id -> "Game Boy Advance"
    ConsoleType.NINTENDO_DS.id -> "Nintendo DS"
    else -> "Unknown"
}

/**
 * Returns the short name for a console type.
 */
fun getConsoleShortName(consoleType: String): String = when (consoleType) {
    ConsoleType.GAME_BOY.id -> "GB"
    ConsoleType.GAME_BOY_COLOR.id -> "GBC"
    ConsoleType.GAME_BOY_ADVANCE.id -> "GBA"
    ConsoleType.NINTENDO_DS.id -> "NDS"
    else -> "??"
}

/**
 * Formats play time in milliseconds to a human-readable string.
 */
fun formatPlayTime(millis: Long): String {
    val hours = millis / (1000 * 60 * 60)
    val minutes = (millis % (1000 * 60 * 60)) / (1000 * 60)
    return if (hours > 0) {
        "${hours}h ${minutes}m"
    } else {
        "${minutes}m"
    }
}

/**
 * Formats a timestamp to a relative time string.
 */
fun formatRelativeTime(timestamp: Long): String {
    val diff = System.currentTimeMillis() - timestamp
    val seconds = diff / 1000
    val minutes = seconds / 60
    val hours = minutes / 60
    val days = hours / 24

    return when {
        seconds < 60 -> "just now"
        minutes < 60 -> "${minutes}m ago"
        hours < 24 -> "${hours}h ago"
        days < 7 -> "${days}d ago"
        else -> "${days / 7}w ago"
    }
}

/**
 * Returns the ImageVector icon for a console type (non-composable).
 */
fun getConsoleIcon(consoleType: String): ImageVector = when (consoleType) {
    ConsoleType.GAME_BOY.id -> Icons.Default.VideogameAsset
    ConsoleType.GAME_BOY_COLOR.id -> Icons.Default.ColorLens
    ConsoleType.GAME_BOY_ADVANCE.id -> Icons.Default.SportsEsports
    ConsoleType.NINTENDO_DS.id -> Icons.Default.TabletMac
    else -> Icons.Default.VideogameAsset
}