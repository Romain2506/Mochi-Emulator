package com.mochi.emulator

import androidx.compose.foundation.Image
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
            NavigationBar(windowInsets = WindowInsets(0, 0, 0, 0)) {
                items.forEach { (page, label, icon) ->
                    NavigationBarItem(tab == page, { pick(page) }, { Icon(icon, null) }, label = { Text(label, maxLines = 1) })
                }
            }
        }
    }
}

@Composable
internal fun MochiHome(t: Labels, games: List<Cartridge>, name: String, onGames: () -> Unit,
    onCatalogue: () -> Unit, onPlay: (Cartridge) -> Unit) {
    val recent = games.filter { it.played > 0 }.take(8)
    val favorite = games.filter { it.favorite }.take(12)
    var captures by remember { mutableStateOf(false) }
    var stats by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(if (name.isBlank() || name == "Mochi") "Mochi" else t("Salut, $name", "Hi, $name"),
            style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black)
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primaryContainer) {
            Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                val last = recent.firstOrNull()
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(last?.title ?: t("Ta bibliothèque", "Your library"),
                        style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Button(onClick = { if (last == null) onGames() else onPlay(last) }) {
                        Icon(Icons.Default.PlayArrow, null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (last == null) t("Mes jeux", "My games") else t("Reprendre", "Resume"))
                    }
                }
                Image(painterResource(R.drawable.mochi_mascot), null, Modifier.size(82.dp))
            }
        }
        GameShelf(t("Joués récemment", "Recently played"), recent, onPlay)
        GameShelf(t("Favoris", "Favourites"), favorite, onPlay)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onCatalogue, Modifier.weight(1f)) { Text(t("Catalogue", "Catalogue")) }
            OutlinedButton({ stats = true }, Modifier.weight(1f)) { Text(t("Statistiques", "Statistics")) }
        }
        OutlinedButton({ captures = true }, Modifier.fillMaxWidth()) {
            Icon(Icons.Default.PhotoLibrary, null)
            Spacer(Modifier.width(6.dp))
            Text(t("Captures d’écran", "Screenshots"))
        }
    }
    if (captures) CaptureGallery(t) { captures = false }
    if (stats) AlertDialog(onDismissRequest = { stats = false }, title = { Text(t("Bibliothèque", "Library")) },
        text = { Text(t("${games.size} jeux • ${games.count { it.played > 0 }} joués • ${games.count { it.favorite }} favoris",
            "${games.size} games • ${games.count { it.played > 0 }} played • ${games.count { it.favorite }} favourites")) },
        confirmButton = { TextButton({ stats = false }) { Text(t.close) } })
}

@Composable
private fun GameShelf(title: String, games: List<Cartridge>, play: (Cartridge) -> Unit) {
    if (games.isEmpty()) return
    Text(title, style = MaterialTheme.typography.titleLarge)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(games, key = { it.id }) { game ->
            Card(onClick = { play(game) }, modifier = Modifier.width(116.dp)) {
                Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                    if (game.cover != null) AsyncImage(game.cover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    else Icon(Icons.Default.SportsEsports, null)
                }
                Text(game.title, Modifier.padding(8.dp), maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
