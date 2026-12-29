package com.mochi.emulator.features.home.model

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.mochi.emulator.common.model.ConsoleType
import com.mochi.emulator.database.entity.Game

data class QuickAction(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val color: Color,
)

data class ConsoleInfo(
    val consoleType: ConsoleType,
    val name: String,
    val gameCount: String,
    val accentColor: Color,
    val backgroundColor: Color,
)

// Demo data for preview and testing
object HomeDemoData {
    val demoGames = listOf(
        Game(
            id = 1,
            filePath = "/storage/emulated/0/ROMs/GB/Pokemon Red.gb",
            fileName = "Pokemon Red.gb",
            consoleType = ConsoleType.GAME_BOY.id,
            title = "Pokémon Red Version",
            region = "USA",
            developer = "Game Freak",
            publisher = "Nintendo",
            releaseDate = "1998-09-28",
            genre = "RPG",
            players = 1,
            serial = "DMG-APAE-USA",
            coverPath = null,
            isFavorite = true,
            playTime = 45 * 60 * 60 * 1000, // 45 hours
            lastPlayed = System.currentTimeMillis() - 2 * 60 * 60 * 1000, // 2 hours ago
            dateAdded = System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000,
            fileSize = 1024 * 1024, // 1 MB
        ),
        Game(
            id = 2,
            filePath = "/storage/emulated/0/ROMs/GBC/Pokemon Crystal.gbc",
            fileName = "Pokemon Crystal.gbc",
            consoleType = ConsoleType.GAME_BOY_COLOR.id,
            title = "Pokémon Crystal Version",
            region = "USA",
            developer = "Game Freak",
            publisher = "Nintendo",
            releaseDate = "2001-07-29",
            genre = "RPG",
            players = 1,
            serial = "CGB-AXPE-USA",
            coverPath = null,
            isFavorite = true,
            playTime = 62 * 60 * 60 * 1000, // 62 hours
            lastPlayed = System.currentTimeMillis() - 24 * 60 * 60 * 1000, // 1 day ago
            dateAdded = System.currentTimeMillis() - 60L * 24 * 60 * 60 * 1000,
            fileSize = 2 * 1024 * 1024, // 2 MB
        ),
        Game(
            id = 3,
            filePath = "/storage/emulated/0/ROMs/GBA/Metroid Fusion.gba",
            fileName = "Metroid Fusion.gba",
            consoleType = ConsoleType.GAME_BOY_ADVANCE.id,
            title = "Metroid Fusion",
            region = "USA",
            developer = "Nintendo R&D1",
            publisher = "Nintendo",
            releaseDate = "2002-11-15",
            genre = "Action-Adventure",
            players = 1,
            serial = "AGB-AMFE-USA",
            coverPath = null,
            isFavorite = false,
            playTime = 12 * 60 * 60 * 1000, // 12 hours
            lastPlayed = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000, // 1 week ago
            dateAdded = System.currentTimeMillis() - 90L * 24 * 60 * 60 * 1000,
            fileSize = 8 * 1024 * 1024, // 8 MB
        ),
        Game(
            id = 4,
            filePath = "/storage/emulated/0/ROMs/NDS/New Super Mario Bros.nds",
            fileName = "New Super Mario Bros.nds",
            consoleType = ConsoleType.NINTENDO_DS.id,
            title = "New Super Mario Bros.",
            region = "USA",
            developer = "Nintendo EAD",
            publisher = "Nintendo",
            releaseDate = "2006-05-15",
            genre = "Platformer",
            players = 1,
            serial = "NTR-ANMP-USA",
            coverPath = null,
            isFavorite = true,
            playTime = 28 * 60 * 60 * 1000, // 28 hours
            lastPlayed = System.currentTimeMillis() - 3L * 24 * 60 * 60 * 1000, // 3 days ago
            dateAdded = System.currentTimeMillis() - 120L * 24 * 60 * 60 * 1000,
            fileSize = 32 * 1024 * 1024, // 32 MB
        ),
        Game(
            id = 5,
            filePath = "/storage/emulated/0/ROMs/GB/Tetris.gb",
            fileName = "Tetris.gb",
            consoleType = ConsoleType.GAME_BOY.id,
            title = "Tetris",
            region = "World",
            developer = "Nintendo R&D1",
            publisher = "Nintendo",
            releaseDate = "1989-06-14",
            genre = "Puzzle",
            players = 1,
            serial = "DMG-TP-USA",
            coverPath = null,
            isFavorite = false,
            playTime = 8 * 60 * 60 * 1000, // 8 hours
            lastPlayed = System.currentTimeMillis() - 14L * 24 * 60 * 60 * 1000, // 2 weeks ago
            dateAdded = System.currentTimeMillis() - 150L * 24 * 60 * 60 * 1000,
            fileSize = 32 * 1024, // 32 KB
        ),
    )

    val continuePlayingGames = listOf(demoGames[0], demoGames[3])
    val recentlyPlayedGames = listOf(demoGames[0], demoGames[3], demoGames[2], demoGames[1])
    val favoriteGames = listOf(demoGames[0], demoGames[1], demoGames[3])
}