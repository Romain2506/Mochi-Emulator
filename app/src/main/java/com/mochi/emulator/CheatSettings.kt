package com.mochi.emulator

import android.content.SharedPreferences
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp

@Composable
internal fun CheatSettings(t: Labels, games: List<Cartridge>, prefs: SharedPreferences) {
    var game by remember { mutableStateOf<Cartridge?>(null) }
    var query by remember { mutableStateOf("") }
    if (game == null) {
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(t("Rechercher un jeu", "Search games")) })
        var onlySaved by remember { mutableStateOf(false) }
        FilterChip(onlySaved, { onlySaved = !onlySaved }, { Text(t("Avec des codes", "With codes")) })
        val matches = games.filter {
            searchKey(it.title).contains(searchKey(query)) &&
                (!onlySaved || !prefs.getStringSet("codes-" + it.id, null).isNullOrEmpty())
        }
        if (matches.isEmpty()) Text(t("Aucun jeu trouvé.", "No games found."))
        for (item in matches.take(50)) {
            Surface({ game = item }, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
                Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GameArt(item, Modifier.size(56.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.displayName, style = MaterialTheme.typography.titleMedium)
                        val count = prefs.getStringSet("codes-" + item.id, null)?.size ?: 0
                        Text(item.type.uppercase() + "   " + t("$count code(s)", "$count code(s)"),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Default.ChevronRight, null)
                }
            }
        }
        if (matches.size > 50) Text(t("Affiche les 50 premiers jeux. Affine ta recherche.", "Showing the first 50 games. Refine your search."))
    } else {
        TextButton({ game = null }) { Text(t("Choisir un autre jeu", "Choose another game")) }
        key(game!!.id) { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { EditCheatList(t, game!!, prefs) } }
    }
}
