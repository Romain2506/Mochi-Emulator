package com.mochi.emulator.themes

import com.mochi.emulator.designsystem.theme.MochiColors
import com.mochi.emulator.designsystem.theme.ThemeMode
import com.mochi.emulator.database.entity.ThemeEntity
import com.mochi.emulator.database.repository.SaveRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class ThemeManager(
    private val repository: SaveRepository
) {
    private val json = Json { ignoreUnknownKeys = true }

    // System themes - use negative IDs to distinguish from database entities
    private val systemThemes = mapOf(
        "default_dark" to ThemeData(
            id = "default_dark",
            name = "Mochi Dark",
            author = "Mochi Team",
            version = "1.0",
            mode = ThemeMode.DARK,
            colors = ThemeColors(
                primary = 0xFF6C8EBF.toInt(),
                primaryContainer = 0xFF1E2D4A.toInt(),
                secondary = 0xFF8FA3BF.toInt(),
                secondaryContainer = 0xFF28384A.toInt(),
                tertiary = 0xFFA8C0D8.toInt(),
                tertiaryContainer = 0xFF1A2A3A.toInt(),
                surface = 0xFF121212.toInt(),
                surfaceContainer = 0xFF1A1A1A.toInt(),
                surfaceContainerHigh = 0xFF222222.toInt(),
                background = 0xFF0A0A0A.toInt(),
                onPrimary = 0xFFFFFFFF.toInt(),
                onPrimaryContainer = 0xFFE8EFF8.toInt(),
                onSecondary = 0xFF1A1A2E.toInt(),
                onSecondaryContainer = 0xFFE8EFF8.toInt(),
                onTertiary = 0xFF1A1A2E.toInt(),
                onTertiaryContainer = 0xFFE8EFF8.toInt(),
                onSurface = 0xFFFFFFFF.toInt(),
                onSurfaceVariant = 0xFFB8C8E0.toInt(),
                onBackground = 0xFFFFFFFF.toInt(),
                outline = 0xFF3A4A5A.toInt(),
                outlineVariant = 0xFF2A3A4A.toInt(),
            ),
            isSystem = true
        ),
        "default_light" to ThemeData(
            id = "default_light",
            name = "Mochi Light",
            author = "Mochi Team",
            version = "1.0",
            mode = ThemeMode.LIGHT,
            colors = ThemeColors(
                primary = 0xFF3A5A8C.toInt(),
                primaryContainer = 0xFFD8E8F8.toInt(),
                secondary = 0xFF5A6A8A.toInt(),
                secondaryContainer = 0xFFE0E8F8.toInt(),
                tertiary = 0xFF4A6A8A.toInt(),
                tertiaryContainer = 0xFFE8F0F8.toInt(),
                surface = 0xFFFFFFFF.toInt(),
                surfaceContainer = 0xFFEFF4F8.toInt(),
                surfaceContainerHigh = 0xFFE0E8F0.toInt(),
                background = 0xFFFAFCFF.toInt(),
                onPrimary = 0xFFFFFFFF.toInt(),
                onPrimaryContainer = 0xFF0A1A2A.toInt(),
                onSecondary = 0xFFFFFFFF.toInt(),
                onSecondaryContainer = 0xFF0A1A2A.toInt(),
                onTertiary = 0xFFFFFFFF.toInt(),
                onTertiaryContainer = 0xFF0A1A2A.toInt(),
                onSurface = 0xFF121212.toInt(),
                onSurfaceVariant = 0xFF3A4A5A.toInt(),
                onBackground = 0xFF121212.toInt(),
                outline = 0xFF6A7A8A.toInt(),
                outlineVariant = 0xFFB8C8D8.toInt(),
            ),
            isSystem = true
        ),
        "amoled" to ThemeData(
            id = "amoled",
            name = "Mochi AMOLED",
            author = "Mochi Team",
            version = "1.0",
            mode = ThemeMode.AMOLED,
            colors = ThemeColors(
                primary = 0xFF6C8EBF.toInt(),
                primaryContainer = 0xFF1A2A42.toInt(),
                secondary = 0xFF8FA3BF.toInt(),
                secondaryContainer = 0xFF1A2A3A.toInt(),
                tertiary = 0xFFA8C0D8.toInt(),
                tertiaryContainer = 0xFF1A2A3A.toInt(),
                surface = 0xFF000000.toInt(),
                surfaceContainer = 0xFF0A0A0A.toInt(),
                surfaceContainerHigh = 0xFF121212.toInt(),
                background = 0xFF000000.toInt(),
                onPrimary = 0xFFFFFFFF.toInt(),
                onPrimaryContainer = 0xFFE8EFF8.toInt(),
                onSecondary = 0xFF1A1A2E.toInt(),
                onSecondaryContainer = 0xFFE8EFF8.toInt(),
                onTertiary = 0xFF1A1A2E.toInt(),
                onTertiaryContainer = 0xFFE8EFF8.toInt(),
                onSurface = 0xFFFFFFFF.toInt(),
                onSurfaceVariant = 0xFFB8C8E0.toInt(),
                onBackground = 0xFFFFFFFF.toInt(),
                outline = 0xFF2A3A4A.toInt(),
                outlineVariant = 0xFF1A2A3A.toInt(),
            ),
            isSystem = true
        ),
        "gameboy" to ThemeData(
            id = "gameboy",
            name = "Game Boy Classic",
            author = "Mochi Team",
            version = "1.0",
            mode = ThemeMode.DARK,
            colors = ThemeColors(
                primary = 0xFF8BAC0F.toInt(),
                primaryContainer = 0xFF0F380F.toInt(),
                secondary = 0xFF9BBC0F.toInt(),
                secondaryContainer = 0xFF1A2A0A.toInt(),
                tertiary = 0xFFD8E8A0.toInt(),
                tertiaryContainer = 0xFF0A1A0A.toInt(),
                surface = 0xFF0F1A0F.toInt(),
                surfaceContainer = 0xFF1A2A1A.toInt(),
                surfaceContainerHigh = 0xFF223222.toInt(),
                background = 0xFF0A140A.toInt(),
                onPrimary = 0xFF0F380F.toInt(),
                onPrimaryContainer = 0xFFD8E8A0.toInt(),
                onSecondary = 0xFF0A1A0A.toInt(),
                onSecondaryContainer = 0xFFD8E8A0.toInt(),
                onTertiary = 0xFF0A1A0A.toInt(),
                onTertiaryContainer = 0xFFD8E8A0.toInt(),
                onSurface = 0xFFD8E8A0.toInt(),
                onSurfaceVariant = 0xFF9BBC0F.toInt(),
                onBackground = 0xFFD8E8A0.toInt(),
                outline = 0xFF2A4A2A.toInt(),
                outlineVariant = 0xFF1A2A1A.toInt(),
            ),
            isSystem = true
        ),
        "gba" to ThemeData(
            id = "gba",
            name = "Game Boy Advance",
            author = "Mochi Team",
            version = "1.0",
            mode = ThemeMode.DARK,
            colors = ThemeColors(
                primary = 0xFF7A5AA3.toInt(),
                primaryContainer = 0xFF2A1A3A.toInt(),
                secondary = 0xFF9B7AD8.toInt(),
                secondaryContainer = 0xFF3A2A4A.toInt(),
                tertiary = 0xFFC8A8F0.toInt(),
                tertiaryContainer = 0xFF1A1A2A.toInt(),
                surface = 0xFF1A0A2A.toInt(),
                surfaceContainer = 0xFF2A1A3A.toInt(),
                surfaceContainerHigh = 0xFF3A2A4A.toInt(),
                background = 0xFF0F0A1A.toInt(),
                onPrimary = 0xFFFFFFFF.toInt(),
                onPrimaryContainer = 0xFFE8D8F8.toInt(),
                onSecondary = 0xFF1A1A2E.toInt(),
                onSecondaryContainer = 0xFFE8D8F8.toInt(),
                onTertiary = 0xFF1A1A2E.toInt(),
                onTertiaryContainer = 0xFFE8D8F8.toInt(),
                onSurface = 0xFFE8D8F8.toInt(),
                onSurfaceVariant = 0xFFC8A8F0.toInt(),
                onBackground = 0xFFE8D8F8.toInt(),
                outline = 0xFF4A3A5A.toInt(),
                outlineVariant = 0xFF3A2A4A.toInt(),
            ),
            isSystem = true
        ),
        "nds" to ThemeData(
            id = "nds",
            name = "Nintendo DS",
            author = "Mochi Team",
            version = "1.0",
            mode = ThemeMode.DARK,
            colors = ThemeColors(
                primary = 0xFF4A7ABC.toInt(),
                primaryContainer = 0xFF1A2A3A.toInt(),
                secondary = 0xFFC84A4A.toInt(),
                secondaryContainer = 0xFF3A1A1A.toInt(),
                tertiary = 0xFF6AA84A.toInt(),
                tertiaryContainer = 0xFF1A3A1A.toInt(),
                surface = 0xFF0A1A2A.toInt(),
                surfaceContainer = 0xFF1A2A3A.toInt(),
                surfaceContainerHigh = 0xFF2A3A4A.toInt(),
                background = 0xFF05101A.toInt(),
                onPrimary = 0xFFFFFFFF.toInt(),
                onPrimaryContainer = 0xFFD8E8F8.toInt(),
                onSecondary = 0xFFFFFFFF.toInt(),
                onSecondaryContainer = 0xFFF8D8D8.toInt(),
                onTertiary = 0xFF1A1A2E.toInt(),
                onTertiaryContainer = 0xFFD8F8D8.toInt(),
                onSurface = 0xFFFFFFFF.toInt(),
                onSurfaceVariant = 0xFFB8D8F8.toInt(),
                onBackground = 0xFFFFFFFF.toInt(),
                outline = 0xFF3A5A7A.toInt(),
                outlineVariant = 0xFF2A3A4A.toInt(),
            ),
            isSystem = true
        ),
    )

    // Current active theme
    private var activeThemeId: String = "default_dark"

    val activeTheme: Flow<ThemeData> = flow {
        val entity = repository.getActiveTheme()
        emit(entity?.let { parseTheme(it) } ?: systemThemes[activeThemeId]!!)
    }.distinctUntilChanged()

    fun getAllThemes(): List<ThemeData> {
        return systemThemes.values.toList()
    }

    fun getSystemThemes(): List<ThemeData> {
        return systemThemes.values.filter { it.isSystem }.toList()
    }

    fun getUserThemes(): Flow<List<ThemeData>> = repository.getUserThemes()
        .map { entities ->
            entities.map { parseTheme(it) }
        }

    suspend fun getThemeById(id: String): ThemeData? {
        return systemThemes[id] ?: id.toLongOrNull()?.let { dbId ->
            repository.getThemeById(dbId)?.let { parseTheme(it) }
        }
    }

    suspend fun setActiveTheme(id: String): Boolean {
        if (systemThemes.containsKey(id)) {
            activeThemeId = id
            repository.deactivateAllThemes()
            return true
        }

        val dbId = id.toLongOrNull() ?: return false
        val theme = repository.getThemeById(dbId)
        if (theme != null) {
            repository.deactivateAllThemes()
            repository.setActiveTheme(theme.id)
            return true
        }
        return false
    }

    suspend fun createUserTheme(data: ThemeData): ThemeEntity {
        val entity = ThemeEntity(
            name = data.name,
            author = data.author,
            version = data.version,
            themeJson = json.encodeToString(ThemeData.serializer(), data),
            isActive = false,
            isSystem = false,
        )
        val id = repository.insertTheme(entity)
        return entity.copy(id = id)
    }

    suspend fun updateUserTheme(entity: ThemeEntity, data: ThemeData): ThemeEntity {
        val updated = entity.copy(
            name = data.name,
            author = data.author,
            version = data.version,
            themeJson = json.encodeToString(ThemeData.serializer(), data),
            dateModified = System.currentTimeMillis(),
        )
        repository.updateTheme(updated)
        return updated
    }

    suspend fun deleteUserTheme(id: Long) {
        repository.deleteUserTheme(id)
    }

    suspend fun exportTheme(data: ThemeData): String {
        return json.encodeToString(ThemeData.serializer(), data)
    }

    suspend fun importTheme(jsonString: String): Result<ThemeData> {
        return try {
            val data = json.decodeFromString(ThemeData.serializer(), jsonString)
            Result.success(data)
        } catch (e: Exception) {
            Result.failure("Failed to import theme: ${e.message}", e)
        }
    }

    private fun parseTheme(entity: ThemeEntity): ThemeData {
        return try {
            json.decodeFromString(ThemeData.serializer(), entity.themeJson).copy(
                isSystem = entity.isSystem
            )
        } catch (e: Exception) {
            systemThemes["default_dark"]!!
        }
    }

    @Serializable
    data class ThemeColors(
        val primary: Int,
        val primaryContainer: Int,
        val secondary: Int,
        val secondaryContainer: Int,
        val tertiary: Int,
        val tertiaryContainer: Int,
        val surface: Int,
        val surfaceContainer: Int,
        val surfaceContainerHigh: Int,
        val background: Int,
        val onPrimary: Int,
        val onPrimaryContainer: Int,
        val onSecondary: Int,
        val onSecondaryContainer: Int,
        val onTertiary: Int,
        val onTertiaryContainer: Int,
        val onSurface: Int,
        val onSurfaceVariant: Int,
        val onBackground: Int,
        val outline: Int,
        val outlineVariant: Int,
    )

    @Serializable
    data class ThemeData(
        val id: String,
        val name: String,
        val author: String?,
        val version: String,
        val mode: ThemeMode,
        val colors: ThemeColors,
        val accentColor: Int? = null,
        val customFont: String? = null,
        val cardStyle: CardStyle = CardStyle.DEFAULT,
        val libraryStyle: LibraryStyle = LibraryStyle.GRID,
        val animationsEnabled: Boolean = true,
        val reduceMotion: Boolean = false,
        val isSystem: Boolean = false,
    )

    enum class CardStyle {
        DEFAULT,
        ROUNDED,
        SHARP,
        OUTLINED,
        ELEVATED,
        FLAT,
    }

    enum class LibraryStyle {
        GRID,
        LIST,
        COMPACT,
        COVER_FLOW,
    }

    sealed interface Result<out T> {
        data class Success<out T>(val value: T) : Result<T>
        data class Failure(val error: String, val cause: Throwable? = null) : Result<Nothing>

        companion object {
            fun <T> success(value: T): Result<T> = Success(value)
            fun <T> failure(error: String, cause: Throwable? = null): Result<T> = Failure(error, cause)
        }
    }
}