package com.mochi.emulator

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.content.SharedPreferences
import coil.compose.AsyncImage

internal val Cartridge.displayName: String get() = title
    .replace(Regex("""^\d{3,5}\s*[-_.]\s*"""), "")
    .replace(Regex("""\s*[\[(](France|USA, Europe|USA|SGB Enhanced|Japan|Europe|World|NDSi[^)]*|Rev [^)]*|!|En,.*?)[\])]""",RegexOption.IGNORE_CASE),"")
    .replace(" - ", " ").trim().ifEmpty { title }

private val accentMarks = Regex("\\p{M}+")
internal fun searchKey(value: String) = java.text.Normalizer.normalize(value.trim(), java.text.Normalizer.Form.NFD)
    .replace(accentMarks, "").lowercase()

@Composable
internal fun GameDetails(t: Labels, game: Cartridge, close: () -> Unit,
    cover: () -> Unit, play: () -> Unit, themes: () -> Unit, remove: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { RomLibrary(context).prefs }
    var confirm by remember { mutableStateOf(false) }
    if (confirm) {
        AlertDialog(onDismissRequest = { confirm = false },
            title = { Text(t("Retirer ce jeu ?", "Remove this game?")) },
            text = { Text(game.displayName + "\n\n" + t("Seule la copie dans Mochi sera supprimée. Le fichier d’origine, les sauvegardes et les captures restent en place.",
                "Only the copy in Mochi will be deleted. Your original file, saves and screenshots stay in place.")) },
            confirmButton = { TextButton(remove) { Text(t("Supprimer", "Delete"), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton({ confirm = false }) { Text(t("Annuler", "Cancel")) } })
        return
    }
    AlertDialog(onDismissRequest = close, title = { Text(game.displayName) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GameArt(game, Modifier.fillMaxWidth().height(152.dp))
            Text(game.type.uppercase() + "   " + android.text.format.Formatter.formatFileSize(context,game.file.length()) +
                "   " + duration(prefs.getLong("time-" + game.id, 0)), style = MaterialTheme.typography.titleSmall)
            FilledTonalButton(cover, Modifier.fillMaxWidth()) { Text(t("Modifier la jaquette","Change artwork")) }
            FilledTonalButton(themes, Modifier.fillMaxWidth()) { Text(t("Thème des commandes","Controller skin")) }
            if (game.type == "nds") WiimmfiPlayers(t, game)
            TextButton({ confirm = true }) { Text(t("Retirer le jeu","Remove game"), color = MaterialTheme.colorScheme.error) }
        }
    }, confirmButton = { Button(play) { Text(t("Jouer","Play")) } },
        dismissButton = { TextButton(close) { Text(t.close) } })
}

internal fun duration(ms: Long): String = when {
    ms < 60_000 -> "${ms / 1000} s"
    ms < 3_600_000 -> "${ms / 60000} min"
    else -> "${ms / 3600000} h ${ms / 60000 % 60} min"
}
