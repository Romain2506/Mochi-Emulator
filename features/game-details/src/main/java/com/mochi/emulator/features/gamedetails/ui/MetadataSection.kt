package com.mochi.emulator.features.gamedetails.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Info
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mochi.emulator.features.gamedetails.R
import com.mochi.emulator.database.entity.Game
import com.mochi.emulator.designsystem.theme.MochiColors

@Composable
fun MetadataSection(
    game: Game,
    consoleColor: Color,
    colors: MochiColors,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = colors.surfaceContainer,
            contentColor = colors.onSurface,
        ),
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(consoleColor.copy(alpha = 0.15f), RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = stringResource(R.string.game_details_info),
                        tint = consoleColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Text(
                    text = stringResource(R.string.game_details_info),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.W700,
                    color = colors.onSurface,
                )
            }

            // Metadata rows
            MetadataRow(
                icon = Icons.Filled.Tag,
                label = stringResource(R.string.game_details_region),
                value = game.region ?: "Unknown",
                colors = colors
            )

            if (game.developer != null) {
                Divider(color = colors.outlineVariant, modifier = Modifier.padding(start = 72.dp, end = 16.dp))
                MetadataRow(
                    icon = Icons.Filled.Code,
                    label = stringResource(R.string.game_details_developer),
                    value = game.developer!!,
                    colors = colors
                )
            }

            if (game.publisher != null) {
                Divider(color = colors.outlineVariant, modifier = Modifier.padding(start = 72.dp, end = 16.dp))
                MetadataRow(
                    icon = Icons.Filled.Business,
                    label = stringResource(R.string.game_details_publisher),
                    value = game.publisher!!,
                    colors = colors
                )
            }

            if (game.releaseDate != null) {
                Divider(color = colors.outlineVariant, modifier = Modifier.padding(start = 72.dp, end = 16.dp))
                MetadataRow(
                    icon = Icons.Filled.CalendarMonth,
                    label = stringResource(R.string.game_details_release_date),
                    value = game.releaseDate!!,
                    colors = colors
                )
            }

            if (game.genre != null) {
                Divider(color = colors.outlineVariant, modifier = Modifier.padding(start = 72.dp, end = 16.dp))
                MetadataRow(
                    icon = Icons.Filled.Category,
                    label = stringResource(R.string.game_details_genre),
                    value = game.genre!!,
                    colors = colors
                )
            }

            if (game.players > 1) {
                Divider(color = colors.outlineVariant, modifier = Modifier.padding(start = 72.dp, end = 16.dp))
                MetadataRow(
                    icon = Icons.Filled.Group,
                    label = stringResource(R.string.game_details_players),
                    value = "${game.players} players",
                    colors = colors
                )
            }

            if (game.serial != null) {
                Divider(color = colors.outlineVariant, modifier = Modifier.padding(start = 72.dp, end = 16.dp))
                MetadataRow(
                    icon = Icons.Filled.Numbers,
                    label = stringResource(R.string.game_details_serial),
                    value = game.serial!!,
                    colors = colors
                )
            }

            Divider(color = colors.outlineVariant, modifier = Modifier.padding(start = 72.dp, end = 16.dp))
            MetadataRow(
                icon = Icons.Filled.Storage,
                label = stringResource(R.string.game_details_file_size),
                value = formatFileSize(game.fileSize),
                colors = colors
            )

            Divider(color = colors.outlineVariant, modifier = Modifier.padding(start = 72.dp, end = 16.dp))
            MetadataRow(
                icon = Icons.Filled.Fingerprint,
                label = "CRC32",
                value = game.crc32 ?: "N/A",
                colors = colors
            )

            if (game.md5 != null) {
                Divider(color = colors.outlineVariant, modifier = Modifier.padding(start = 72.dp, end = 16.dp))
                MetadataRow(
                    icon = Icons.Filled.Fingerprint,
                    label = "MD5",
                    value = game.md5!!,
                    colors = colors
                )
            }

            if (game.sha1 != null) {
                Divider(color = colors.outlineVariant, modifier = Modifier.padding(start = 72.dp, end = 16.dp))
                MetadataRow(
                    icon = Icons.Filled.Fingerprint,
                    label = "SHA-1",
                    value = game.sha1!!,
                    colors = colors
                )
            }
        }
    }
}

@Composable
fun MetadataRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    colors: MochiColors,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(colors.surfaceContainerHigh, RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = FontWeight.W500,
                color = colors.onSurface,
                maxLines = 1,
            )
            Text(
                text = value,
                fontSize = 14.sp,
                color = colors.onSurfaceVariant,
                maxLines = 1,
            )
        }

        // Copy button
        androidx.compose.material3.IconButton(onClick = { /* Copy to clipboard */ }) {
            Icon(
                imageVector = Icons.Filled.ContentCopy,
                contentDescription = "Copy $label",
                tint = colors.outline,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

fun formatFileSize(bytes: Long): String {
    return when {
        bytes >= 1024 * 1024 * 1024 -> String.format("%.2f GB", bytes / (1024.0 * 1024 * 1024))
        bytes >= 1024 * 1024 -> String.format("%.2f MB", bytes / (1024.0 * 1024))
        bytes >= 1024 -> String.format("%.2f KB", bytes / 1024.0)
        else -> "$bytes B"
    }
}