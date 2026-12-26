@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.mochi.emulator.features.gamedetails

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TabletMac
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideogameAsset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.mochi.emulator.common.model.ConsoleType
import com.mochi.emulator.database.entity.Game
import com.mochi.emulator.designsystem.theme.MochiColors
import com.mochi.emulator.designsystem.theme.mochiColors
import com.mochi.emulator.designsystem.util.getConsoleColor
import com.mochi.emulator.designsystem.util.getConsoleDisplayName
import com.mochi.emulator.designsystem.util.getConsoleIcon
import com.mochi.emulator.features.gamedetails.ui.InfoRow
import com.mochi.emulator.features.gamedetails.ui.MetadataSection
import com.mochi.emulator.features.gamedetails.ui.SaveStatesSection

@Composable
fun GameDetailsScreen(
    game: Game,
    modifier: Modifier = Modifier,
    onPlayClick: () -> Unit = {},
    onSaveStatesClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onFavoriteClick: () -> Unit = {},
    onDeleteClick: () -> Unit = {},
) {
    val colors = mochiColors()
    val consoleColor = getConsoleColor(game.consoleType, colors)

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
                        text = game.title ?: game.fileName,
                        fontWeight = FontWeight.W700,
                        fontSize = 22.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    androidx.compose.material3.IconButton(onClick = { /* Navigate back */ }) {
                        Icon(
                            imageVector = Icons.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            tint = colors.onSurface
                        )
                    }
                },
                actions = {
                    // Favorite
                    IconButton(onClick = onFavoriteClick) {
                        Icon(
                            imageVector = if (game.isFavorite)
                                Icons.Filled.Favorite
                            else
                                Icons.Filled.FavoriteBorder,
                            contentDescription = if (game.isFavorite) stringResource(R.string.game_details_unfavorite) else stringResource(R.string.game_details_favorite),
                            tint = if (game.isFavorite) colors.error else colors.onSurfaceVariant
                        )
                    }

                    // More options
                    androidx.compose.material3.IconButton(onClick = { /* Show menu */ }) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "More options",
                            tint = colors.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.surfaceContainer.copy(alpha = 0.9f),
                    titleContentColor = colors.onSurface,
                )
            )

            // Content
            androidx.compose.foundation.lazy.LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            ) {
                // Cover and play button
                item {
                    GameHeader(
                        game = game,
                        consoleColor = consoleColor,
                        onPlayClick = onPlayClick,
                        colors = colors
                    )
                }

                // Console badge and favorite
                item {
                    GameBadges(
                        game = game,
                        consoleColor = consoleColor,
                        onFavoriteClick = onFavoriteClick,
                        colors = colors
                    )
                }

                // Description
                if (game.description != null && game.description!!.isNotBlank()) {
                    item {
                        DescriptionSection(
                            description = game.description!!,
                            colors = colors
                        )
                    }
                }

                // Metadata
                item {
                    MetadataSection(
                        game = game,
                        consoleColor = consoleColor,
                        colors = colors
                    )
                }

                // Save states
                item {
                    SaveStatesSection(
                        game = game,
                        onClick = onSaveStatesClick,
                        colors = colors
                    )
                }

                // Actions
                item {
                    ActionsSection(
                        game = game,
                        onSettingsClick = onSettingsClick,
                        onDeleteClick = onDeleteClick,
                        colors = colors
                    )
                }
            }
        }
    }
}

@Composable
fun GameHeader(
    game: Game,
    consoleColor: Color,
    onPlayClick: () -> Unit,
    colors: MochiColors,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.Top,
    ) {
        // Cover image
        Box(
            modifier = Modifier
                .width(140.dp)
                .height(180.dp)
                .clip(RoundedCornerShape(12.dp))
        ) {
            if (game.coverPath != null && game.coverPath!!.isNotBlank()) {
                val painter = coil.compose.rememberAsyncImagePainter(
                    game.coverPath!!,
                )
                androidx.compose.foundation.Image(
                    painter = painter,
                    contentDescription = game.title ?: game.fileName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(consoleColor.copy(alpha = 0.2f))
                        .clip(RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = getConsoleIcon(game.consoleType),
                        contentDescription = getConsoleDisplayName(game.consoleType),
                        tint = consoleColor,
                        modifier = Modifier.size(64.dp)
                    )
                }
            }
        }

        // Play button and info
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Play/Resume button
            Button(
                onClick = onPlayClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = consoleColor,
                    contentColor = colors.onPrimary,
                ),
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = stringResource(R.string.play),
                        tint = colors.onPrimary,
                        modifier = Modifier.size(24.dp).padding(end = 8.dp)
                    )
                    Text(
                        text = if (game.lastPlayed > 0) stringResource(R.string.game_details_resume) else stringResource(R.string.game_details_play),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.W600,
                    )
                }
            }

            // Quick stats
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                InfoRow(
                    icon = Icons.Filled.Timer,
                    label = "Play Time",
                    value = formatPlayTime(game.playTime),
                    color = colors.primary,
                    colors = colors
                )
                InfoRow(
                    icon = Icons.Filled.CalendarToday,
                    label = "Last Played",
                    value = if (game.lastPlayed > 0) formatRelativeTime(game.lastPlayed) else "Never",
                    color = colors.secondary,
                    colors = colors
                )
                InfoRow(
                    icon = Icons.Filled.Star,
                    label = "Rating",
                    value = "★★★★☆",
                    color = colors.tertiary,
                    colors = colors
                )
            }
        }
    }
}

@Composable
fun GameBadges(
    game: Game,
    consoleColor: Color,
    onFavoriteClick: () -> Unit,
    colors: MochiColors,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Console badge
        BadgeChip(
            onClick = { /* Filter by console */ },
            label = getConsoleDisplayName(game.consoleType),
            leadingIcon = getConsoleIcon(game.consoleType),
            iconTint = consoleColor,
            containerColor = consoleColor.copy(alpha = 0.15f),
            labelColor = consoleColor,
            colors = colors,
        )

        // Region
        if (game.region != null) {
            BadgeChip(
                onClick = { /* Filter by region */ },
                label = game.region!!,
                containerColor = colors.surfaceContainerHigh,
                labelColor = colors.onSurfaceVariant,
                colors = colors,
            )
        }

        // Genre
        if (game.genre != null) {
            BadgeChip(
                onClick = { /* Filter by genre */ },
                label = game.genre!!,
                containerColor = colors.surfaceContainerHigh,
                labelColor = colors.onSurfaceVariant,
                colors = colors,
            )
        }

        // Favorite
        BadgeChip(
            onClick = onFavoriteClick,
            label = if (game.isFavorite) "Favorite" else "Not Favorite",
            leadingIcon = if (game.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            iconTint = if (game.isFavorite) colors.error else colors.onSurfaceVariant,
            containerColor = if (game.isFavorite) colors.error.copy(alpha = 0.15f) else colors.surfaceContainerHigh,
            labelColor = if (game.isFavorite) colors.error else colors.onSurfaceVariant,
            colors = colors,
        )
    }
}

@Composable
fun BadgeChip(
    onClick: () -> Unit,
    label: String,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    iconTint: Color? = null,
    containerColor: Color,
    labelColor: Color,
    colors: MochiColors,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .background(containerColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leadingIcon?.let { icon ->
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint ?: labelColor,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.W500,
            color = labelColor,
        )
    }
}

@Composable
fun DescriptionSection(
    description: String,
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Description",
                fontSize = 16.sp,
                fontWeight = FontWeight.W600,
                color = colors.onSurface,
            )

            Text(
                text = description,
                fontSize = 14.sp,
                color = colors.onSurfaceVariant,
                maxLines = 5,
            )
        }
    }
}

@Composable
fun ActionsSection(
    game: Game,
    onSettingsClick: () -> Unit,
    onDeleteClick: () -> Unit,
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
            ActionRow(
                icon = Icons.Filled.Save,
                title = stringResource(R.string.game_details_save_states),
                subtitle = "Manage save states",
                onClick = { /* Save states */ },
                colors = colors
            )

            Divider(
                color = colors.outlineVariant,
                modifier = Modifier.padding(start = 72.dp, end = 16.dp)
            )

            ActionRow(
                icon = Icons.Filled.Storage,
                title = stringResource(R.string.game_details_saves),
                subtitle = "Manage battery saves",
                onClick = { /* Saves */ },
                colors = colors
            )

            Divider(
                color = colors.outlineVariant,
                modifier = Modifier.padding(start = 72.dp, end = 16.dp)
            )

            ActionRow(
                icon = Icons.Filled.Tune,
                title = stringResource(R.string.game_details_settings),
                subtitle = "Game-specific settings",
                onClick = onSettingsClick,
                colors = colors
            )

            Divider(
                color = colors.outlineVariant,
                modifier = Modifier.padding(start = 72.dp, end = 16.dp)
            )

            ActionRow(
                icon = Icons.Filled.Image,
                title = stringResource(R.string.game_details_change_cover),
                subtitle = "Change cover art",
                onClick = { /* Change cover */ },
                colors = colors
            )

            Divider(
                color = colors.outlineVariant,
                modifier = Modifier.padding(start = 72.dp, end = 16.dp)
            )

            ActionRow(
                icon = Icons.Filled.Delete,
                title = stringResource(R.string.game_details_delete),
                subtitle = "Remove from library",
                isDestructive = true,
                onClick = onDeleteClick,
                colors = colors
            )
        }
    }
}

@Composable
fun ActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    isDestructive: Boolean = false,
    modifier: Modifier = Modifier,
    colors: MochiColors,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .fillMaxSize()
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(
                    if (isDestructive) colors.error.copy(alpha = 0.15f) else colors.surfaceContainerHigh,
                    RoundedCornerShape(20.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (isDestructive) colors.error else colors.onSurfaceVariant,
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
                color = if (isDestructive) colors.error else colors.onSurface,
                maxLines = 1,
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = colors.onSurfaceVariant,
                maxLines = 1,
            )
        }

        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = "Navigate",
            tint = colors.outline,
            modifier = Modifier.size(20.dp)
        )
    }
}

fun formatPlayTime(millis: Long): String {
    val hours = millis / (1000 * 60 * 60)
    val minutes = (millis % (1000 * 60 * 60)) / (1000 * 60)
    if (hours > 0) {
        return "${hours}h ${minutes}m"
    } else {
        return "${minutes}m"
    }
}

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