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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
@Composable
internal fun ColumnScope.EditCheatList(t: Labels, game: Cartridge, prefs: SharedPreferences,
    session: Playback? = null, submit: (Command) -> Unit = {}) {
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
    val initial = remember { session?.activeCheats }
    var selected by remember { mutableStateOf(initial?.groups.orEmpty().filterKeys { it in names }) }
    var manual by remember { mutableStateOf(initial?.manual.orEmpty()) }
    var advanced by remember { mutableStateOf(manual.isNotBlank()) }
    val command = remember(selected, manual) { Command.SetCheats(selected, manual) }
    val valid = remember(command) { command.lines(game.type) != null }
    val format = when (game.type) {
        "nds" -> "Action Replay DS   02XXXXXX XXXXXXXX"
        "gba" -> "CodeBreaker   820XXXXX XXXX"
        else -> "GameShark   01XXXXXX"
    }
    val body = if (session == null) Modifier else Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
    Column(body.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (session == null) Text(game.displayName, style = MaterialTheme.typography.titleLarge)
        else Row(verticalAlignment = Alignment.CenterVertically) {
            Text(game.displayName, Modifier.weight(1f), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium)
            Text(t("${selected.size} sur ${names.size}", "${selected.size} of ${names.size}"),
                style = MaterialTheme.typography.labelLarge)
        }
        if (invalid) Text(t("Fichier illisible ou trop volumineux.", "Unreadable or oversized file."), color = MaterialTheme.colorScheme.error)
        if (names.isEmpty()) Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Code, null, tint = MaterialTheme.colorScheme.primary)
                Text(t("Ton premier code", "Your first code"), style = MaterialTheme.typography.titleMedium)
                Text(t("Ajoute un code ou importe un fichier texte, puis donne-lui un nom.",
                    "Add a code or import a text file and give it a name."), style = MaterialTheme.typography.bodyMedium)
                Text(format, style = MaterialTheme.typography.labelMedium)
            }
        }
        names.sortedBy { searchKey(it) }.forEach { label ->
            val saved = prefs.getString("$key/$label", "").orEmpty()
            val active = label in selected
            Surface(shape = RoundedCornerShape(24.dp),
                color = if (active) Color(0xffdfbafa) else MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = if (active) Color(0xff301339) else MaterialTheme.colorScheme.onSurface) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable { open(label, saved) }.padding(9.dp)) {
                        Text(label, fontWeight = FontWeight.Bold)
                        Text(t("Modifier", "Edit"), style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton({ remove = label }) { Icon(Icons.Default.DeleteOutline, t("Supprimer", "Delete") + " $label") }
                    if (session != null) Switch(active, { checked ->
                        selected = if (checked) selected + (label to saved) else selected - label
                    }, modifier = Modifier.semantics { contentDescription = label },
                        colors = SwitchDefaults.colors(checkedTrackColor = Color(0xff386339), checkedThumbColor = Color(0xffd5ffa8)))
                }
            }
        }
        if (session != null) {
            TextButton({ advanced = !advanced }) {
                Icon(Icons.Default.Terminal, null)
                Text(t("Saisie temporaire", "Temporary codes"))
            }
            if (advanced) {
                OutlinedTextField(manual, { if (it.length <= 4096) manual = it }, Modifier.fillMaxWidth(),
                    label = { Text(format) }, minLines = 2, maxLines = 4, isError = !valid)
                TextButton({ manual = "" }) { Text(t("Effacer","Clear")) }
            }
            if (!valid) Text(t("Format incorrect ou trop de codes sélectionnés.", "Invalid format or too many codes."),
                color = MaterialTheme.colorScheme.error)
            if (session.ds) Text(t("Activer un code désactive définitivement Wiimmfi pour cette sauvegarde.",
                "Activating a cheat permanently disables Wiimmfi for this save."), color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton({ picker.launch(arrayOf("text/plain", "application/octet-stream")) },
            Modifier.weight(1f), enabled = names.size < 64, contentPadding = PaddingValues(6.dp)) {
            Icon(Icons.Default.FileOpen, null, Modifier.size(18.dp))
            Text(t("Importer", "Import"))
        }
        FilledTonalButton({ open(null, "") }, Modifier.weight(1f), enabled = names.size < 64, contentPadding = PaddingValues(6.dp)) {
            Icon(Icons.Default.Add, null)
            Text(t("Ajouter", "Add"))
        }
    }
    var confirmDs by remember { mutableStateOf(false) }
    if (confirmDs) AlertDialog(
        onDismissRequest = { confirmDs = false },
        title = { Text(t("Activer les codes ?", "Enable cheats?")) },
        text = { Text(t("Cette sauvegarde ne pourra plus se connecter à Wiimmfi.", "This save will no longer be able to connect to Wiimmfi.")) },
        confirmButton = { TextButton({ confirmDs = false; submit(command) }) { Text(t("Activer", "Enable")) } },
        dismissButton = { TextButton({ confirmDs = false }) { Text(t("Annuler", "Cancel")) } }
    )
    if (session != null) Button({
        if (session.ds && !command.lines(game.type).isNullOrEmpty()) confirmDs = true else submit(command)
    }, Modifier.fillMaxWidth(), enabled = valid) {
        Text(t("Appliquer", "Apply"))
    }
    if (editing) {
        val lines = remember(raw) { cheatLines(game.type, raw) }
        val clean = name.trim()
        AlertDialog(onDismissRequest = { editing = false }, title = { Text(t("Code de triche", "Cheat code")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(format, style = MaterialTheme.typography.labelMedium)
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
                    if (previous != null && previous in selected) {
                        selected = (selected - previous) + (clean to requireNotNull(lines).joinToString("\n"))
                    }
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
                selected = selected - label
                if (session != null && label in session.activeCheats.groups) {
                    val current = session.activeCheats
                    session.submit(current.copy(groups = current.groups - label))
                }
                names = names - label
                prefs.edit().putStringSet(key, names).remove("$key/$label").apply()
                remove = null
            }) { Text(t("Supprimer", "Delete")) } },
            dismissButton = { TextButton({ remove = null }) { Text(t("Annuler", "Cancel")) } })
    }
}
