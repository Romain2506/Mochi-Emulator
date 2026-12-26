package com.mochi.emulator.features.home.ui

import androidx.compose.foundation.background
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mochi.emulator.common.model.ConsoleType
import com.mochi.emulator.database.entity.Game
import com.mochi.emulator.designsystem.theme.MochiColors
import com.mochi.emulator.designsystem.theme.mochiColors
import com.mochi.emulator.designsystem.util.getConsoleColor
import com.mochi.emulator.designsystem.util.getConsoleDisplayName
import com.mochi.emulator.designsystem.util.getConsoleIcon
import com.mochi.emulator.designsystem.util.getConsoleShortName
import com.mochi.emulator.features.home.model.HomeDemoData
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideogameAsset
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TabletMac
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.transform.RoundedCornersTransformation
import androidx.compose.ui.platform.LocalContext

@Composable
fun GameCard(
    game: Game,
    onClick: () -> Unit,
    showPlayButton: Boolean = false,
    modifier: Modifier = Modifier,
    colors: MochiColors = mochiColors(),
) {
    val consoleColor = getConsoleColor(game.consoleType, colors)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .width(160.dp)
            .height(200.dp)
            .clip(RoundedCornerShape(12.dp)),
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = colors.surfaceContainer,
            contentColor = colors.onSurface,
        ),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Cover image
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(8.dp))
            ) {
                if (game.coverPath != null && game.coverPath!!.isNotBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(game.coverPath!!)
                            .crossfade(true)
                            .build(),
                        contentDescription = game.title ?: game.fileName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(consoleColor.copy(alpha = 0.2f))
                            .clip(RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        ConsoleIcon(
                            consoleType = game.consoleType,
                            size = 48.dp,
                            color = consoleColor
                        )
                    }
                }

                // Console badge
                Box(
                    modifier = Modifier
                        .padding(8.dp)
                        .align(Alignment.TopEnd),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = getConsoleShortName(game.consoleType),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.W700,
                        color = colors.onPrimary,
                        modifier = Modifier
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .background(consoleColor, RoundedCornerShape(4.dp))
                    )
                }

                // Favorite indicator
                if (game.isFavorite) {
                    Box(
                        modifier = Modifier
                            .padding(8.dp)
                            .align(Alignment.TopStart),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = stringResource(com.mochi.emulator.features.home.R.string.favorite),
                            tint = colors.error,
                            modifier = Modifier
                                .size(16.dp)
                                .background(colors.surfaceContainer.copy(alpha = 0.9f), RoundedCornerShape(8.dp))
                                .padding(4.dp)
                        )
                    }
                }

                // Play button overlay
                if (showPlayButton) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.4f))
                            .clip(RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .background(colors.primary, RoundedCornerShape(28.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = stringResource(com.mochi.emulator.features.home.R.string.play),
                                tint = colors.onPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }

            // Game info
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = game.title ?: game.fileName,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.W600,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Start,
                )

                Text(
                    text = getConsoleDisplayName(game.consoleType),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.W400,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (game.playTime > 0) {
                    Text(
                        text = formatPlayTime(game.playTime),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.W400,
                        color = colors.outline,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun ConsoleIcon(
    consoleType: String,
    size: androidx.compose.ui.unit.Dp = 32.dp,
    color: Color,
) {
    val icon = when (consoleType) {
        ConsoleType.GAME_BOY.id -> Icons.Filled.VideogameAsset
        ConsoleType.GAME_BOY_COLOR.id -> Icons.Filled.ColorLens
        ConsoleType.GAME_BOY_ADVANCE.id -> Icons.Filled.SportsEsports
        ConsoleType.NINTENDO_DS.id -> Icons.Filled.TabletMac
        else -> Icons.Filled.VideogameAsset
    }

    Icon(
        imageVector = icon,
        contentDescription = getConsoleDisplayName(consoleType),
        tint = color,
        modifier = Modifier.size(size)
    )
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

// Need LocalContext import