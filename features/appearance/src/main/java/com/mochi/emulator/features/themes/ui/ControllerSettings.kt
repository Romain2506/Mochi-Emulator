package com.mochi.emulator.features.themes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mochi.emulator.common.model.ConsoleType
import com.mochi.emulator.designsystem.theme.MochiColors

@Composable
fun ControllerSettings(
    consoleType: ConsoleType,
    modifier: Modifier = Modifier,
    colors: MochiColors,
) {
    var buttonSize by remember { mutableStateOf(1.0f) }
    var buttonTransparency by remember { mutableStateOf(1.0f) }
    var hapticFeedback by remember { mutableStateOf(true) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Button size
        SettingRow(
            title = "Button Size",
            subtitle = "Adjust on-screen button size",
            icon = Icons.Filled.CropFree,
            content = {
                Slider(
                    modifier = Modifier.fillMaxWidth(),
                    value = buttonSize,
                    onValueChange = { buttonSize = it },
                    valueRange = 0.5f..2.0f,
                    steps = 15,
                    colors = androidx.compose.material3.SliderDefaults.colors(
                        thumbColor = colors.primary,
                        activeTrackColor = colors.primary,
                        inactiveTrackColor = colors.outlineVariant,
                    ),
                )
            },
            colors = colors
        )

        // Button transparency
        SettingRow(
            title = "Button Transparency",
            subtitle = "Adjust button opacity",
            icon = Icons.Filled.Opacity,
            content = {
                Slider(
                    modifier = Modifier.fillMaxWidth(),
                    value = buttonTransparency,
                    onValueChange = { buttonTransparency = it },
                    valueRange = 0.3f..1.0f,
                    steps = 7,
                    colors = androidx.compose.material3.SliderDefaults.colors(
                        thumbColor = colors.primary,
                        activeTrackColor = colors.primary,
                        inactiveTrackColor = colors.outlineVariant,
                    ),
                )
            },
            colors = colors
        )

        // Haptic feedback
        SettingRow(
            title = "Haptic Feedback",
            subtitle = "Vibrate on button press",
            icon = Icons.Filled.Vibration,
            content = {
                Switch(
                    checked = hapticFeedback,
                    onCheckedChange = { hapticFeedback = it },
                    colors = androidx.compose.material3.SwitchDefaults.colors(
                        checkedThumbColor = colors.primary,
                        checkedTrackColor = colors.primaryContainer,
                        uncheckedTrackColor = colors.outlineVariant,
                    ),
                )
            },
            colors = colors
        )

        // Layout options
        SettingRow(
            title = "Button Layout",
            subtitle = "Choose button layout preset",
            icon = Icons.Filled.GridView,
            content = {
                LayoutPresetSelector(colors = colors)
            },
            colors = colors
        )

        // Reset to defaults
        TextButton(
            onClick = {
                buttonSize = 1.0f
                buttonTransparency = 1.0f
                hapticFeedback = true
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Reset to defaults",
                fontSize = 13.sp,
                fontWeight = FontWeight.W500,
                color = colors.primary,
            )
        }
    }
}

@Composable
fun SettingRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    colors: MochiColors,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(colors.primaryContainer, RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = colors.primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.W500,
                    color = colors.onSurface,
                )
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant,
                )
            }
        }

        content()
    }
}

@Composable
fun LayoutPresetSelector(
    modifier: Modifier = Modifier,
    colors: MochiColors,
) {
    val presets = listOf(
        "Classic" to "Original layout",
        "Modern" to "Optimized for large screens",
        "Compact" to "For small screens",
        "Left-handed" to "Mirrored layout",
        "Custom" to "Custom positions",
    )

    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(presets) { preset ->
            val (name, description) = preset
            val isSelected = false // TODO: track selection

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .background(
                        if (isSelected) colors.primaryContainer else colors.surfaceContainerHigh,
                        RoundedCornerShape(16.dp)
                    )
                    .border(if (isSelected) 1.dp else 0.dp, if (isSelected) colors.primary else Color.Transparent, RoundedCornerShape(16.dp))
                    .clickable { /* Select preset */ },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = name,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.W500,
                    color = if (isSelected) colors.primary else colors.onSurfaceVariant,
                )
            }
        }
    }
}