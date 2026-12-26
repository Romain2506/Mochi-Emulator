package com.mochi.emulator.designsystem.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VideogameAsset
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TabletMac
import com.mochi.emulator.common.model.ConsoleType
import com.mochi.emulator.designsystem.theme.MochiColors

fun getConsoleColor(consoleTypeId: String, colors: MochiColors): Color = when (consoleTypeId) {
    ConsoleType.GAME_BOY.id -> colors.gameBoyGreen
    ConsoleType.GAME_BOY_COLOR.id -> colors.gameBoyLightGreen
    ConsoleType.GAME_BOY_ADVANCE.id -> colors.gbaPurple
    ConsoleType.NINTENDO_DS.id -> colors.dsBlue
    else -> colors.primary
}

fun getConsoleDisplayName(consoleTypeId: String): String = when (consoleTypeId) {
    ConsoleType.GAME_BOY.id -> ConsoleType.GAME_BOY.displayName
    ConsoleType.GAME_BOY_COLOR.id -> ConsoleType.GAME_BOY_COLOR.displayName
    ConsoleType.GAME_BOY_ADVANCE.id -> ConsoleType.GAME_BOY_ADVANCE.displayName
    ConsoleType.NINTENDO_DS.id -> ConsoleType.NINTENDO_DS.displayName
    else -> "Unknown"
}

fun getConsoleIcon(consoleTypeId: String): ImageVector = when (consoleTypeId) {
    ConsoleType.GAME_BOY.id -> Icons.Filled.VideogameAsset
    ConsoleType.GAME_BOY_COLOR.id -> Icons.Filled.ColorLens
    ConsoleType.GAME_BOY_ADVANCE.id -> Icons.Filled.SportsEsports
    ConsoleType.NINTENDO_DS.id -> Icons.Filled.TabletMac
    else -> Icons.Filled.VideogameAsset
}

fun getConsoleShortName(consoleTypeId: String): String = when (consoleTypeId) {
    ConsoleType.GAME_BOY.id -> ConsoleType.GAME_BOY.shortName
    ConsoleType.GAME_BOY_COLOR.id -> ConsoleType.GAME_BOY_COLOR.shortName
    ConsoleType.GAME_BOY_ADVANCE.id -> ConsoleType.GAME_BOY_ADVANCE.shortName
    ConsoleType.NINTENDO_DS.id -> ConsoleType.NINTENDO_DS.shortName
    else -> "??"
}