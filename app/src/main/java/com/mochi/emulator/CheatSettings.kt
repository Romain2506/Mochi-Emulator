package com.mochi.emulator

import android.content.SharedPreferences
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
        key(game!!.id) { EditCheatList(t, game!!, prefs) }
    }
}

@Composable
private fun EditCheatList(t: Labels, game: Cartridge, prefs: SharedPreferences) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val key = "codes-${game.id}"
    var names by remember { mutableStateOf(prefs.getStringSet(key, emptySet()).orEmpty().toSet()) }
    var editing by remember { mutableStateOf(false) }
    var oldName by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var raw by remember { mutableStateOf("") }
    var remove by remember { mutableStateOf<String?>(null) }
    var invalid by remember { mutableStateOf(false) }
    fun open(label: String?, value: String) {
        oldName = label
        name = label.orEmpty()
        raw = value.take(4096)
        invalid = false
        editing = true
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val value = withContext(Dispatchers.IO) {
                runCatching { context.readDocument(uri, 4096).toString(Charsets.UTF_8).removePrefix("\uFEFF") }.getOrNull()
            }
            if (value == null) invalid = true else open(null, value)
        }
    }
    Text(game.title, style = MaterialTheme.typography.titleLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button({ open(null, "") }, enabled = names.size < 64) { Text(t("Ajouter", "Add")) }
        OutlinedButton({ picker.launch(arrayOf("text/plain", "application/octet-stream")) }, enabled = names.size < 64) {
            Text(t("Importer", "Import"))
        }
    }
    if (invalid) Text(t("Impossible de lire ce fichier.", "Unable to read this file."), color = MaterialTheme.colorScheme.error)
    if (names.isEmpty()) Text(t("Aucun code enregistré.", "No saved cheats."))
    names.sorted().forEach { label ->
        ListItem(headlineContent = { Text(label) }, trailingContent = {
            Row {
                IconButton({ open(label, prefs.getString("$key/$label", "").orEmpty()) }) {
                    Icon(Icons.Default.Edit, t("Modifier", "Edit") + " $label")
                }
                IconButton({ remove = label }) { Icon(Icons.Default.Delete, t("Supprimer", "Delete") + " $label") }
            }
        })
    }
    if (editing) {
        val lines = remember(raw) { cheatLines(game.type, raw) }
        val clean = name.trim()
        AlertDialog(onDismissRequest = { editing = false }, title = { Text(t("Code de triche", "Cheat code")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it.take(50) }, label = { Text(t("Nom", "Name")) }, singleLine = true)
                    OutlinedTextField(raw, { raw = it.take(4096) }, label = { Text(t("Code", "Code")) }, maxLines = 6,
                        isError = lines == null)
                    if (lines == null) Text(t("Format incompatible avec cette console.", "Unsupported code format."),
                        color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = { TextButton(enabled = !lines.isNullOrEmpty() && clean.isNotBlank() && (clean == oldName || clean !in names),
                onClick = {
                    val previous = oldName
                    names = (names - setOfNotNull(previous)) + clean
                    prefs.edit().apply {
                        if (previous != null && previous != clean) remove("$key/$previous")
                        putStringSet(key, names)
                        putString("$key/$clean", requireNotNull(lines).joinToString("\n"))
                    }.apply()
                    editing = false
                }) { Text(t("Enregistrer", "Save")) } },
            dismissButton = { TextButton({ editing = false }) { Text(t("Annuler", "Cancel")) } })
    }
    remove?.let { label ->
        AlertDialog(onDismissRequest = { remove = null }, title = { Text(t("Supprimer « $label » ?", "Delete $label?")) },
            confirmButton = { TextButton({
                names = names - label
                prefs.edit().putStringSet(key, names).remove("$key/$label").apply()
                remove = null
            }) { Text(t("Supprimer", "Delete")) } },
            dismissButton = { TextButton({ remove = null }) { Text(t("Annuler", "Cancel")) } })
    }
}
