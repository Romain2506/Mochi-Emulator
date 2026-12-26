package com.mochi.emulator.features.themes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.mochi.emulator.common.model.ConsoleType
import com.mochi.emulator.designsystem.theme.MochiColors
import com.mochi.emulator.designsystem.theme.ThemeMode
import com.mochi.emulator.designsystem.theme.mochiColors
import com.mochi.emulator.features.themes.ui.AccentColorPicker
import com.mochi.emulator.features.themes.ui.AnimationsSettings
import com.mochi.emulator.features.themes.ui.BackgroundSettings
import com.mochi.emulator.features.themes.ui.CardStyleSelector
import com.mochi.emulator.features.themes.ui.ConsoleSkinSelector
import com.mochi.emulator.features.themes.ui.ControllerPreview
import com.mochi.emulator.features.themes.ui.ControllerSettings
import com.mochi.emulator.features.themes.ui.ControllerSkinEditorBottomSheet
import com.mochi.emulator.features.themes.ui.DensitySlider
import com.mochi.emulator.features.themes.ui.InterfaceThemeCard
import com.mochi.emulator.features.themes.ui.LibraryStyleSelector

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemesScreen(
    modifier: Modifier = Modifier,
) {
    val colors = mochiColors()

    // State
    val selectedCategory = remember { mutableStateOf(ThemeCategory.INTERFACE) }
    val expandedDropdown = remember { mutableStateOf(false) }
    val showControllerEditor = remember { mutableStateOf(false) }
    val selectedConsoleSkin = remember { mutableStateOf(ConsoleType.GAME_BOY) }
    val accentColor = remember { mutableStateOf<Int?>(null) }
    val animationsEnabled = remember { mutableStateOf(true) }
    val reduceMotion = remember { mutableStateOf(false) }
    val cardStyle = remember { mutableStateOf(0) } // 0=Default, 1=Rounded, 2=Sharp, 3=Outlined, 4=Elevated, 5=Flat
    val libraryStyle = remember { mutableStateOf(0) } // 0=Grid, 1=List, 2=Compact, 3=Cover Flow
    val backgroundOpacity = remember { mutableStateOf(1.0f) }
    val density = remember { mutableStateOf(1.0f) }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = colors.background,
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Top App Bar
            TopAppBar(
                title = {
                    Text(
                        text = "Themes",
                        fontWeight = FontWeight.W700,
                        fontSize = 22.sp,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { /* Navigate back */ }) {
                        Icon(
                            imageVector = Icons.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.onSurface
                        )
                    }
                },
                actions = {
                    // Category dropdown
                    ExposedDropdownMenuBox(
                        expanded = expandedDropdown.value,
                        onExpandedChange = { expandedDropdown.value = it },
                        modifier = Modifier.width(180.dp),
                    ) {
                        val categoryText = selectedCategory.value.displayName
                        Text(
                            text = categoryText,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            fontSize = 14.sp,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            imageVector = Icons.Filled.ExpandMore,
                            contentDescription = "Filter",
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.padding(end = 16.dp)
                        )
                        DropdownMenu(
                            expanded = expandedDropdown.value,
                            onDismissRequest = { expandedDropdown.value = false },
                        ) {
                            ThemeCategory.values().forEach { category ->
                                DropdownMenuItem(
                                    text = { Text(text = category.displayName) },
                                    onClick = {
                                        selectedCategory.value = category
                                        expandedDropdown.value = false
                                    },
                                )
                            }
                        }
                    }

                    // Import/Export actions
                    IconButton(onClick = { /* Import theme */ }) {
                        Icon(
                            imageVector = Icons.Filled.FileDownload,
                            contentDescription = "Import Theme",
                            tint = colors.onSurface
                        )
                    }
                    IconButton(onClick = { /* Export theme */ }) {
                        Icon(
                            imageVector = Icons.Filled.FileUpload,
                            contentDescription = "Export Theme",
                            tint = colors.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.surfaceContainer.copy(alpha = 0.9f),
                    titleContentColor = colors.onSurface,
                )
            )

            // Category tabs
            CategoryTabs(
                selectedCategory = selectedCategory.value,
                onCategoryClick = { selectedCategory.value = it },
                colors = colors
            )

            // Content based on category
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
            ) {
                when (selectedCategory.value) {
                    ThemeCategory.INTERFACE -> InterfaceThemesContent(
                        accentColor = accentColor.value,
                        onAccentColorChange = { accentColor.value = it },
                        animationsEnabled = animationsEnabled.value,
                        onAnimationsEnabledChange = { animationsEnabled.value = it },
                        reduceMotion = reduceMotion.value,
                        onReduceMotionChange = { reduceMotion.value = it },
                        cardStyle = cardStyle.value,
                        onCardStyleChange = { cardStyle.value = it },
                        libraryStyle = libraryStyle.value,
                        onLibraryStyleChange = { libraryStyle.value = it },
                        backgroundOpacity = backgroundOpacity.value,
                        onBackgroundOpacityChange = { backgroundOpacity.value = it },
                        density = density.value,
                        onDensityChange = { density.value = it },
                        colors = colors
                    )
                    ThemeCategory.CONTROLLER -> ControllerSkinsContent(
                        selectedConsole = selectedConsoleSkin.value,
                        onConsoleChange = { selectedConsoleSkin.value = it },
                        onEditClick = { showControllerEditor.value = true },
                        colors = colors
                    )
                    ThemeCategory.CUSTOM -> CustomThemesContent(
                        onCreateNew = { /* TODO: Navigate to theme creator */ },
                        colors = colors
                    )
                }
            }

            // Bottom padding for navigation bar
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(80.dp))
        }
    }

    // Controller skin editor bottom sheet
    if (showControllerEditor.value) {
        ControllerSkinEditorBottomSheet(
            consoleType = selectedConsoleSkin.value,
            onDismiss = { showControllerEditor.value = false }
        )
    }
}

@Composable
fun CategoryTabs(
    selectedCategory: ThemeCategory,
    onCategoryClick: (ThemeCategory) -> Unit,
    colors: MochiColors,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ThemeCategory.values().forEach { category ->
            val isSelected = selectedCategory == category
            Box(
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .background(
                        if (isSelected) colors.primaryContainer else colors.surfaceContainerHigh,
                        RoundedCornerShape(16.dp)
                    )
                    .height(IntrinsicSize.Min)
                    .clickable { onCategoryClick(category) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = category.displayName,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.W500,
                    color = if (isSelected) colors.primary else colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun InterfaceThemesContent(
    accentColor: Int?,
    onAccentColorChange: (Int?) -> Unit,
    animationsEnabled: Boolean,
    onAnimationsEnabledChange: (Boolean) -> Unit,
    reduceMotion: Boolean,
    onReduceMotionChange: (Boolean) -> Unit,
    cardStyle: Int,
    onCardStyleChange: (Int) -> Unit,
    libraryStyle: Int,
    onLibraryStyleChange: (Int) -> Unit,
    backgroundOpacity: Float,
    onBackgroundOpacityChange: (Float) -> Unit,
    density: Float,
    onDensityChange: (Float) -> Unit,
    colors: MochiColors,
) {
    androidx.compose.foundation.lazy.LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        contentPadding = PaddingValues(vertical = 0.dp),
    ) {
        // System themes section
        item {
            SectionHeader(
                title = "Interface Themes",
                colors = colors
            )
        }

        item {
            SystemThemesGrid(
                colors = colors
            )
        }

        // Accent color section
        item {
            SectionHeader(
                title = "Accent Color",
                colors = colors
            )
        }

        item {
            AccentColorPicker(
                currentColor = accentColor,
                onColorChange = onAccentColorChange,
                colors = colors
            )
        }

        // Background section
        item {
            SectionHeader(
                title = "Background",
                colors = colors
            )
        }

        item {
            BackgroundSettings(
                opacity = backgroundOpacity,
                onOpacityChange = onBackgroundOpacityChange,
                colors = colors
            )
        }

        // Card style section
        item {
            SectionHeader(
                title = "Card Style",
                colors = colors
            )
        }

        item {
            CardStyleSelector(
                currentStyle = cardStyle,
                onStyleChange = onCardStyleChange,
                colors = colors
            )
        }

        // Library style section
        item {
            SectionHeader(
                title = "Library Style",
                colors = colors
            )
        }

        item {
            LibraryStyleSelector(
                currentStyle = libraryStyle,
                onStyleChange = onLibraryStyleChange,
                colors = colors
            )
        }

        // Animations section
        item {
            SectionHeader(
                title = "Animations",
                colors = colors
            )
        }

        item {
            AnimationsSettings(
                animationsEnabled = animationsEnabled,
                onAnimationsEnabledChange = onAnimationsEnabledChange,
                reduceMotion = reduceMotion,
                onReduceMotionChange = onReduceMotionChange,
                colors = colors
            )
        }

        // Density section
        item {
            SectionHeader(
                title = "Display Density",
                colors = colors
            )
        }

        item {
            DensitySlider(
                density = density,
                onDensityChange = onDensityChange,
                colors = colors
            )
        }
    }
}

@Composable
fun SystemThemesGrid(
    colors: MochiColors,
) {
    val themes = listOf(
        SystemTheme("default_dark", "Mochi Dark", ThemeMode.DARK, colors.primary, colors.primaryContainer),
        SystemTheme("default_light", "Mochi Light", ThemeMode.LIGHT, colors.primary, colors.primaryContainer),
        SystemTheme("amoled", "Mochi AMOLED", ThemeMode.AMOLED, colors.primary, colors.primaryContainer),
        SystemTheme("gameboy", "Game Boy Classic", ThemeMode.DARK, colors.gameBoyGreen, colors.gameBoyDarkGreen),
        SystemTheme("gba", "Game Boy Advance", ThemeMode.DARK, colors.gbaPurple, Color(0xFF2A1A3A)),
        SystemTheme("nds", "Nintendo DS", ThemeMode.DARK, colors.dsBlue, colors.ndsRed),
    )

    LazyHorizontalGrid(
        rows = GridCells.Fixed(2),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 0.dp),
        contentPadding = PaddingValues(horizontal = 0.dp),
    ) {
        items(themes) { theme ->
            InterfaceThemeCard(
                theme = theme,
                isSelected = false, // TODO: track selected theme
                onClick = { /* Apply theme */ },
                colors = colors
            )
        }
    }
}

@Composable
fun ControllerSkinsContent(
    selectedConsole: ConsoleType,
    onConsoleChange: (ConsoleType) -> Unit,
    onEditClick: () -> Unit,
    colors: MochiColors,
) {
    androidx.compose.foundation.lazy.LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        contentPadding = PaddingValues(vertical = 0.dp),
    ) {
        // Console selector
        item {
            SectionHeader(
                title = "Controller Skins",
                colors = colors
            )
        }

        item {
            ConsoleSkinSelector(
                consoles = ConsoleType.values().toList(),
                selectedConsole = selectedConsole,
                onConsoleChange = onConsoleChange,
                colors = colors
            )
        }

        // Preview
        item {
            SectionHeader(
                title = "Preview",
                colors = colors
            )
        }

        item {
            ControllerPreview(
                consoleType = selectedConsole,
                colors = colors
            )
        }

        // Customize button
        item {
            Button(
                onClick = onEditClick,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                )
            ) {
                Text(text = "Customize")
            }
        }

        // Controller settings
        item {
            SectionHeader(
                title = "Button Settings",
                colors = colors
            )
        }

        item {
            ControllerSettings(
                consoleType = selectedConsole,
                colors = colors
            )
        }
    }
}

@Composable
fun CustomThemesContent(
    onCreateNew: () -> Unit,
    colors: MochiColors,
) {
    androidx.compose.foundation.lazy.LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        contentPadding = PaddingValues(vertical = 0.dp),
    ) {
        item {
            SectionHeader(
                title = "Custom Themes",
                colors = colors
            )
        }

        item {
            Button(
                onClick = onCreateNew,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                )
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Add",
                        tint = colors.onPrimary,
                        modifier = Modifier.size(20.dp).padding(end = 8.dp)
                    )
                    Text(text = "Create New Theme")
                }
            }
        }

        item {
            Text(
                text = "No custom themes yet. Create your own theme to get started!",
                fontSize = 14.sp,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp)
            )
        }
    }
}

data class SystemTheme(
    val id: String,
    val name: String,
    val mode: ThemeMode,
    val accentColor: Color,
    val backgroundColor: Color,
)

enum class ThemeCategory(val displayName: String) {
    INTERFACE("Interface"),
    CONTROLLER("Controller"),
    CUSTOM("Custom"),
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    colors: MochiColors,
) {
    Text(
        text = title,
        modifier = modifier.fillMaxWidth(),
        fontSize = 18.sp,
        fontWeight = FontWeight.W700,
        color = colors.onSurface,
        maxLines = 1,
    )
}