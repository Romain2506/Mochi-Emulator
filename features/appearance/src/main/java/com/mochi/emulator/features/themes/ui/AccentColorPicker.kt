package com.mochi.emulator.features.themes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mochi.emulator.designsystem.theme.MochiColors

@Composable
fun AccentColorPicker(
    currentColor: Int?,
    onColorChange: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    colors: MochiColors,
) {
    val accentColors = listOf<Pair<Int?, String>>(
        null to "Default",
        0xFF6C8EBF.toInt() to "Mochi Blue",
        0xFF8BAC0F.toInt() to "Game Boy Green",
        0xFF7A5AA3.toInt() to "GBA Purple",
        0xFF4A7ABC.toInt() to "NDS Blue",
        0xFFC84A4A.toInt() to "NDS Red",
        0xFF6AA84A.toInt() to "NDS Green",
        0xFFF5D58A.toInt() to "Warning Yellow",
        0xFF8FD9A8.toInt() to "Success Green",
        0xFFA8D0E6.toInt() to "Info Blue",
        0xFFCF6679.toInt() to "Error Red",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        // Color grid
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(accentColors) { colorName ->
                val (colorInt, name) = colorName
                val isSelected = currentColor == colorInt
                val color = colorInt?.let { Color(it) } ?: colors.primary

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(color, RoundedCornerShape(24.dp))
                        .border(if (isSelected) 3.dp else 1.dp, if (isSelected) color else colors.outlineVariant, RoundedCornerShape(24.dp))
                        .padding(4.dp)
                        .clickable { onColorChange(colorInt) },
                    contentAlignment = Alignment.Center
                ) {
                    if (colorInt == null) {
                        // Default indicator
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Default",
                            tint = if (isSelected) colors.onPrimary else colors.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }

        // Selected color name
        if (currentColor != null) {
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Selected: ${accentColors.first { it.first == currentColor }.second}",
                fontSize = 12.sp,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Reset button
        if (currentColor != null) {
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(8.dp))
            TextButton(
                onClick = { onColorChange(null) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Reset to default",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.W500,
                    color = colors.primary,
                )
            }
        }
    }
}