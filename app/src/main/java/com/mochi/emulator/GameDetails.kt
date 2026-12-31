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
    .replace(Regex("""\s*[\[(](France|USA|Japan|Europe|World|NDSi[^)]*|Rev [^)]*|!|En,.*?)[\])]""",RegexOption.IGNORE_CASE),"")
    .replace(" - ", " ").trim().ifEmpty { title }

@Composable
private fun Rating(t: Labels, prefs: SharedPreferences, key: String) {
    var rating by remember(key) { mutableIntStateOf(prefs.getInt("rating-$key",0)) }
    Text(t("Ma note","My rating") + "   " + if (rating > 0) "$rating / 10" else "—",fontWeight = FontWeight.Bold)
    Slider(rating.toFloat(),{ rating = it.toInt() }, valueRange = 0f..10f, steps = 9,
        onValueChangeFinished = { prefs.edit().putInt("rating-$key",rating).apply() })
}

private val accentMarks = Regex("\\p{M}+")
internal fun searchKey(value: String) = java.text.Normalizer.normalize(value.trim(), java.text.Normalizer.Form.NFD)
    .replace(accentMarks, "").lowercase()

@Composable
internal fun GameDetails(t: Labels, game: Cartridge, close: () -> Unit,
    cover: () -> Unit, play: () -> Unit, themes: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { RomLibrary(context).prefs }
    var edit by remember { mutableStateOf(false) }
    var year by rememberSaveable { mutableStateOf(prefs.getString("year-"+game.id,null) ?: "") }
    var genre by rememberSaveable { mutableStateOf(prefs.getString("genre-"+game.id,null) ?: "") }
    var description by rememberSaveable { mutableStateOf(prefs.getString("about-"+game.id,null) ?: "") }
    AlertDialog(onDismissRequest = close, title = { Text(game.displayName) },text = {
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(8.dp)) {
            game.cover?.let { AsyncImage(it,null,Modifier.fillMaxWidth().height(132.dp)) }
            Text(game.type.uppercase()+"  ·  "+android.text.format.Formatter.formatFileSize(context,game.file.length()))
            if (edit) {
                OutlinedTextField(year,{ year = it.filter(Char::isDigit).take(4) },label = { Text(t("Année","Year")) })
                OutlinedTextField(genre,{ genre = it.take(40) },label = { Text("Genre") })
                OutlinedTextField(description,{ description = it.take(1000) },label = { Text("Description") })
            } else {
                Text(listOf(year,genre,description).filter { it.isNotBlank() }.joinToString("\n").ifEmpty { t("Fiche à compléter","Add game information") })
                TextButton({ edit = true }) { Text(t("Modifier la fiche","Edit details")) }
                Rating(t,prefs,game.id)
                TextButton(cover) { Text(t("Modifier la jaquette","Change artwork")) }
                TextButton(themes) { Text(t("Thème des commandes","Controller skin")) }
                if (game.type == "nds") WiimmfiPlayers(t,game)
            }
        }
    },confirmButton = {
        Button({
            if (edit) {
                prefs.edit().putString("year-"+game.id,year).putString("genre-"+game.id,genre)
                    .putString("about-"+game.id,description).apply()
                edit = false
            } else play()
        },enabled = !edit || year.isEmpty() || year.length == 4) { Text(if (edit) t("Enregistrer","Save") else t("Jouer","Play")) }
    },dismissButton = { TextButton(close) { Text(t.close) } })
}
