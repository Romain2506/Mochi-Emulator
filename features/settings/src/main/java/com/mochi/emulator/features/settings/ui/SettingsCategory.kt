package com.mochi.emulator.features.settings.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Info
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

data class SettingsCategory(
    val id: String,
    val title: String,
    val icon: ImageVector,
    val color: Color,
    val itemCount: Int = 0,
)

object SettingsCategories {
    val ALL = listOf(
        SettingsCategory("general", "General", Icons.Filled.Settings, Color(0xFF6C8EBF), 9),
        SettingsCategory("emulation", "Emulation", Icons.Filled.Speed, Color(0xFF8FA3BF), 8),
        SettingsCategory("graphics", "Graphics", Icons.Filled.DisplaySettings, Color(0xFFA8C0D8), 9),
        SettingsCategory("audio", "Audio", Icons.Filled.VolumeUp, Color(0xFFF5D58A), 4),
        SettingsCategory("controls", "Controls", Icons.Filled.Gamepad, Color(0xFF8BAC0F), 7),
        SettingsCategory("saves", "Saves", Icons.Filled.Save, Color(0xFF7A5AA3), 8),
        SettingsCategory("multiplayer", "Multiplayer", Icons.Filled.Group, Color(0xFF4A7ABC), 7),
        SettingsCategory("storage", "Storage", Icons.Filled.Storage, Color(0xFFC84A4A), 6),
        SettingsCategory("about", "About", Icons.Filled.Info, Color(0xFF3A4A5A), 7),
    )
}