package com.mochi.emulator

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun CheatShelf(t: Labels, session: Playback, text: String, edit: (String) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { RomLibrary(context.applicationContext).prefs }
    val key = "codes-" + session.game.id
    var names by remember { mutableStateOf(prefs.getStringSet(key, emptySet()).orEmpty().sorted()) }
    var naming by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val lines = cheatLines(session.game.type, text)
    var expanded by remember { mutableStateOf<String?>(null) }
    var imported by remember { mutableStateOf<List<String>?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val value = withContext(Dispatchers.IO) {
                runCatching { context.readDocument(uri, 4096).toString(Charsets.UTF_8).removePrefix("\uFEFF") }.getOrNull()
            }
            val codes = value?.let { cheatLines(session.game.type, it) }
            error = codes.isNullOrEmpty()
            if (!codes.isNullOrEmpty()) {
                imported = codes
                naming = true
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton({ picker.launch(arrayOf("text/plain", "application/octet-stream")) }) {
            Text(t("Importer", "Import"))
        }
        FilledTonalButton({ naming = true }, enabled = !lines.isNullOrEmpty() && names.size < 64) {
            Text(t("Nommer", "Name"))
        }
    }
    if (error) Text(t("Fichier incompatible", "Invalid file"), color = MaterialTheme.colorScheme.error)
    if (naming) AlertDialog(onDismissRequest = { naming = false; imported = null },
        title = { Text(t("Nom du code", "Cheat name")) },
        text = { OutlinedTextField(name, { name = it.take(50) }, singleLine = true,
            isError = name.trim() in names, label = { Text(t("Nom unique", "Unique name")) }) },
        confirmButton = { TextButton(enabled = name.isNotBlank() && name.trim() !in names && names.size < 64,
            onClick = {
                val label = name.trim()
                names = (names + label).sorted()
                prefs.edit().putStringSet(key, names.toSet()).putString("$key/$label", requireNotNull(imported ?: lines).joinToString("\n")).apply()
                imported = null
                naming = false
                name = ""
            }) { Text("OK") } },
        dismissButton = { TextButton({ naming = false; imported = null }) { Text(t("Annuler", "Cancel")) } })
    if (names.isNotEmpty()) {
        Text(t("Mes codes · valide avec Appliquer", "My cheats · confirm with Apply"),
            style = MaterialTheme.typography.titleSmall)
        for (label in names) {
            val group = cheatLines(session.game.type, prefs.getString("$key/$label", "").orEmpty()).orEmpty()
            if (group.isEmpty()) continue
            val current = lines.orEmpty()
            val index = groupIndex(current, group)
            Option(label, index >= 0) { active ->
                val updated = if (active) current + group else current.take(index) + current.drop(index + group.size)
                val raw = updated.joinToString("\n")
                error = lines == null || cheatLines(session.game.type, raw) == null
                if (!error) edit(raw)
            }
            TextButton({ expanded = if (expanded == label) null else label }) {
                Text(if (expanded == label) t("Masquer", "Hide") else t("Voir le code", "Show code"))
            }
            if (expanded == label) Text(group.joinToString("\n"), fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
        }
    }
}
