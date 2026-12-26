package com.mochi.emulator.features.themes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import com.mochi.emulator.designsystem.theme.MochiColors

@Composable
fun AnimationsSettings(
    animationsEnabled: Boolean,
    onAnimationsEnabledChange: (Boolean) -> Unit,
    reduceMotion: Boolean,
    onReduceMotionChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    colors: MochiColors,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Animations enabled toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "Animations",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.W500,
                    color = colors.onSurface,
                )
                Text(
                    text = "Enable UI transitions and animations",
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant,
                )
            }

            Switch(
                checked = animationsEnabled,
                onCheckedChange = onAnimationsEnabledChange,
                colors = androidx.compose.material3.SwitchDefaults.colors(
                    checkedThumbColor = colors.primary,
                    checkedTrackColor = colors.primaryContainer,
                    uncheckedThumbColor = colors.outline,
                    uncheckedTrackColor = colors.outlineVariant,
                ),
            )
        }

        Divider(
            color = colors.outlineVariant,
            modifier = Modifier.fillMaxWidth()
        )

        // Reduce motion toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "Reduce Motion",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.W500,
                    color = colors.onSurface,
                )
                Text(
                    text = "Minimize animations for accessibility",
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant,
                )
            }

            Switch(
                checked = reduceMotion,
                onCheckedChange = onReduceMotionChange,
                enabled = animationsEnabled,
                colors = androidx.compose.material3.SwitchDefaults.colors(
                    checkedThumbColor = colors.primary,
                    checkedTrackColor = colors.primaryContainer,
                    uncheckedThumbColor = colors.outline,
                    uncheckedTrackColor = colors.outlineVariant,
                    disabledCheckedThumbColor = colors.outline.copy(alpha = 0.5f),
                    disabledCheckedTrackColor = colors.outlineVariant.copy(alpha = 0.5f),
                    disabledUncheckedThumbColor = colors.outline.copy(alpha = 0.5f),
                    disabledUncheckedTrackColor = colors.outlineVariant.copy(alpha = 0.5f),
                ),
            )
        }

        // Animation speed (if enabled)
        if (animationsEnabled) {
            Divider(
                color = colors.outlineVariant,
                modifier = Modifier.fillMaxWidth()
            )

            AnimationSpeedSelector(colors = colors)
        }
    }
}

@Composable
fun AnimationSpeedSelector(
    modifier: Modifier = Modifier,
    colors: MochiColors,
) {
    val speeds = listOf(
        Triple(0.5f, "Slow", "Slower animations"),
        Triple(1.0f, "Normal", "Standard speed"),
        Triple(1.5f, "Fast", "Faster animations"),
        Triple(2.0f, "Instant", "No delay"),
    )

    var selectedSpeed by remember { mutableStateOf(1.0f) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "Animation Speed",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.W500,
                    color = colors.onSurface,
                )
                Text(
                    text = "Adjust the speed of UI animations",
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant,
                )
            }
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(speeds) { speedLabel ->
                val (speed, label, description) = speedLabel
                val isSelected = selectedSpeed == speed

                Box(
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .background(
                            if (isSelected) colors.primaryContainer else colors.surfaceContainerHigh,
                            RoundedCornerShape(16.dp)
                        )
                        .border(if (isSelected) 1.dp else 0.dp, if (isSelected) colors.primary else Color.Transparent, RoundedCornerShape(16.dp))
                        .clickable { selectedSpeed = speed },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.W500,
                            color = if (isSelected) colors.primary else colors.onSurfaceVariant,
                        )
                        Text(
                            text = description,
                            fontSize = 9.sp,
                            color = if (isSelected) colors.primary.copy(alpha = 0.7f) else colors.onSurfaceVariant.copy(alpha = 0.7f),
                        )
                    }
                }
            }
        }
    }
}