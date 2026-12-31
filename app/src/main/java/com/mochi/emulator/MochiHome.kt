package com.mochi.emulator

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

internal enum class MochiTab { HOME, GAMES, THEMES, SETTINGS }

@Composable
internal fun MochiNavigation(t: Labels, tab: MochiTab, pick: (MochiTab) -> Unit, content: @Composable () -> Unit) {
    val items = listOf(
        Triple(MochiTab.HOME, t("Accueil", "Home"), Icons.Default.Home),
        Triple(MochiTab.GAMES, t("Jeux", "Games"), Icons.Default.SportsEsports),
        Triple(MochiTab.THEMES, t("Thèmes", "Themes"), Icons.Default.Palette),
        Triple(MochiTab.SETTINGS, t.settings, Icons.Default.Settings)
    )
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val rail = maxWidth >= 640.dp && maxWidth > maxHeight
        if (rail) Row(Modifier.fillMaxSize()) {
            NavigationRail {
                items.forEach { (page, label, icon) ->
                    NavigationRailItem(tab == page, { pick(page) }, { Icon(icon, null) }, label = { Text(label) })
                }
            }
            Box(Modifier.weight(1f)) { content() }
        } else Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) { content() }
            NavigationBar(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp).clip(RoundedCornerShape(28.dp)),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, windowInsets = WindowInsets(0, 0, 0, 0)) {
                items.forEach { (page, label, icon) ->
                    NavigationBarItem(tab == page, { pick(page) }, { Icon(icon, null) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer),
                        label = { Text(label, maxLines = 1) })
                }
            }
        }
    }
}

@Composable
internal fun MochiHome(t: Labels, games: List<Cartridge>, name: String, onGames: () -> Unit,
    onImport: () -> Unit, onSkin: (String) -> Unit, onPlay: (Cartridge) -> Unit) {
    val prefs = RomLibrary(androidx.compose.ui.platform.LocalContext.current.applicationContext).prefs
    val recent = games.filter { it.played > 0 }.take(8)
    val favorite = games.filter { it.favorite }.take(12)
    var captures by remember { mutableStateOf(false) }
    var stats by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.mochi_mascot),null,Modifier.size(62.dp))
            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                Text("Mochi", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                if (name.isNotBlank() && name != "Mochi") Text(t("Salut $name","Hi $name"),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalIconButton({ captures = true }) { Icon(Icons.Default.PhotoLibrary,t("Captures","Screenshots")) }
            FilledTonalIconButton({ stats = true }) { Icon(Icons.Default.QueryStats,t("Statistiques","Statistics")) }
        }
        val last = recent.firstOrNull()
        Surface(shape = RoundedCornerShape(34.dp,18.dp,34.dp,18.dp), color = MaterialTheme.colorScheme.primaryContainer) {
            Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (last != null) GameArt(last,Modifier.size(110.dp))
                else Icon(Icons.Default.SportsEsports, null, Modifier.size(58.dp))
                Column(Modifier.weight(1f),verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (last != null) Text(last.type.uppercase() + "  ·  " +
                        android.text.format.DateUtils.getRelativeTimeSpanString(last.played),
                        style = MaterialTheme.typography.labelMedium)
                    Text(last?.displayName ?: t("Ta bibliothèque","Your library"),
                        style = MaterialTheme.typography.titleLarge,maxLines = 2,overflow = TextOverflow.Ellipsis)
                    if (last == null) Text(if (games.isEmpty()) t("Importe ton premier jeu","Import your first game")
                        else t("${games.size} à découvrir","${games.size} to explore"), style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = { if (last == null) onGames() else onPlay(last) },
                        colors = ButtonDefaults.buttonColors(containerColor = androidx.compose.ui.graphics.Color(0xff371634),
                            contentColor = androidx.compose.ui.graphics.Color.White),
                        contentPadding = PaddingValues(horizontal = 12.dp)) {
                        Icon(Icons.Default.PlayArrow,null)
                        Text(if (last == null) t("Mes jeux","My games") else t("Reprendre","Resume"))
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(onImport,Modifier.weight(1f)) {
                Icon(Icons.Default.FolderOpen,null)
                Spacer(Modifier.width(6.dp))
                Text(t("Importer","Import"))
            }
            if (last != null) OutlinedButton(onGames,Modifier.weight(1f)) { Text(t("Mes jeux","My games")) }
        }
        if (prefs.getBoolean("showRecent", true)) GameShelf(t("Joués récemment","Recently played"),recent.drop(1),onPlay)
        if (prefs.getBoolean("showFavorites", true)) GameShelf(t("Favoris","Favourites"),favorite,onPlay)
        if (prefs.getBoolean("showUnplayed", true)) GameShelf(t("À essayer","Try next"),games.filter { it.played == 0L && !it.favorite }.take(8),onPlay)
        if (games.isEmpty()) {
            Text(t("Choisis tes commandes", "Choose your controls"), style = MaterialTheme.typography.titleLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(listOf(0, 13, 30, 4, 17, 26, 2)) { index ->
                    val skin = skins[index]
                    Card({ onSkin(skin.name) }, Modifier.width(128.dp), shape = RoundedCornerShape(20.dp)) {
                        SkinSample(skin, false, Modifier.fillMaxWidth().aspectRatio(.84f))
                        Text(skin.name, Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
            Text(t("GB, GBC, GBA et DS · Pour ajouter un dossier entier, ouvre Jeux puis touche le dossier +.",
                "GB, GBC, GBA and DS · To import a folder, open Games and tap the folder + icon."),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (captures) CaptureGallery(t) { captures = false }
    if (stats) {
        val ranked = games.map { it to prefs.getLong("time-" + it.id, 0) }.sortedByDescending { it.second }
        AlertDialog(onDismissRequest = { stats = false }, title = { Text(t("Temps de jeu","Playtime")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(duration(ranked.sumOf { it.second }), style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Black)
                    Text(t("Classement des jeux","Most played"), style = MaterialTheme.typography.titleMedium)
                    if (ranked.none { it.second > 0 }) Text(t("Le compteur démarre à ta prochaine partie.", "Tracking starts with your next game."))
                    ranked.filter { it.second > 0 }.forEachIndexed { index, (cart, time) ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text((index + 1).toString(), fontWeight = FontWeight.Bold)
                            GameArt(cart, Modifier.size(42.dp))
                            Column(Modifier.weight(1f)) {
                                Text(cart.displayName, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                LinearProgressIndicator(progress = { time.toFloat() / ranked.first().second }, modifier = Modifier.fillMaxWidth())
                            }
                            Text(duration(time), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }, confirmButton = { TextButton({ stats = false }) { Text(t.close) } })
    }
}

@Composable
private fun GameShelf(title: String, games: List<Cartridge>, play: (Cartridge) -> Unit) {
    if (games.isEmpty()) return
    Text(title, style = MaterialTheme.typography.titleLarge)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(games, key = { it.id }) { game ->
            Card(onClick = { play(game) }, modifier = Modifier.width(116.dp)) {
                GameArt(game,Modifier.fillMaxWidth().aspectRatio(1f))
                Text(game.displayName, Modifier.padding(8.dp), maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
@Composable
internal fun GameArt(game: Cartridge, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainer),
        contentAlignment = Alignment.Center) {
        if (game.cover != null) {
            val context = androidx.compose.ui.platform.LocalContext.current
            val request = remember(game.cover,game.revision) {
                coil.request.ImageRequest.Builder(context).data(game.cover).memoryCacheKey(game.id + "-" + game.revision).build()
            }
            AsyncImage(request,game.displayName,Modifier.fillMaxSize(),contentScale = ContentScale.Fit)
        } else {
            SkinBackground(skins[(game.id.hashCode() and Int.MAX_VALUE) % skins.size], Modifier.matchParentSize())
            Surface(shape = RoundedCornerShape(10.dp),color = androidx.compose.ui.graphics.Color(0xce311730)) {
                Text(game.type.uppercase(),Modifier.padding(8.dp),color = androidx.compose.ui.graphics.Color.White,fontWeight = FontWeight.Bold)
            }
        }
    }
}
