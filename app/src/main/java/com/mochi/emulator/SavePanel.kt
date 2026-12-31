package com.mochi.emulator

import android.net.Uri
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.io.File
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.text.DateFormat

@Composable
internal fun SavePanel(t: Labels, session: Playback, submit: (Command) -> Unit) {
    val context = LocalContext.current
    val files = remember { MochiFiles(context.applicationContext) }
    var pending by remember { mutableStateOf<Uri?>(null) }
    var deleting by remember { mutableIntStateOf(-1) }
    var replace by remember { mutableIntStateOf(-1) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { pending = it }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) {
        if (it != null) submit(Command.Export(it))
    }
    var auto by remember { mutableStateOf(session.autosave) }
    Option(t("Sauvegarde auto", "Autosave"), auto) {
        auto = it
        session.enableAutosave(it)
    }
    Text(t("Après la première commande, toutes les 2 min, en arrière-plan et en quittant.",
        "After the first input, every 2 min, on background and on exit."), style = MaterialTheme.typography.bodySmall)
    val autoTime = session.autoFile.lastModified()
    if (autoTime > 0) SlotCard(session.preview(session.autoFile), t("Automatique", "Automatic"),
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(java.util.Date(autoTime))) {
        IconButton(onClick = { submit(Command.ResumeAuto) }) {
            Icon(Icons.Default.Restore, t("Reprendre la sauvegarde auto", "Load autosave"))
        }
    }
    for (number in 0..3) {
        val time = session.slot(number).lastModified()
        val name = if (number == 0) t("Rapide", "Quick") else t("Partie $number", "Slot $number")
        SlotCard(session.preview(session.slot(number)), name, if (time == 0L) t("Vide", "Empty")
            else DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(java.util.Date(time))) {
            if (time > 0) IconButton(onClick = { deleting = number }) {
                Icon(Icons.Default.Delete, t("Supprimer", "Delete") + " · $name", tint = MaterialTheme.colorScheme.error)
            }
            IconButton(onClick = { if (time > 0) replace = number else submit(Command.Slot(number, false)) }) {
                Icon(Icons.Default.Save, t("Sauver", "Save") + " · $name")
            }
            IconButton(enabled = time > 0, onClick = { submit(Command.Slot(number, true)) }) {
                Icon(Icons.Default.Restore, t("Charger", "Load") + " · $name")
            }
        }
    }
    HorizontalDivider()
    Text(t("Sauvegarde du jeu · .sav", "Game save · .sav"), style = MaterialTheme.typography.titleMedium)
    Text(t("Sauvegarde d’abord dans le jeu. Les instantanés ci-dessus restent sur ce téléphone.",
        "Save in the game first. Snapshots above stay on this phone."), style = MaterialTheme.typography.bodySmall)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({ picker.launch(arrayOf("*/*")) }, Modifier.weight(1f)) { Text(t("Importer", "Import")) }
        FilledTonalButton({
            if (files.root == null) export.launch(session.game.title.take(48) + ".sav")
            else submit(Command.Export(null))
        }, Modifier.weight(1f)) { Text(t("Exporter", "Export")) }
    }
    if (deleting >= 0) {
        val label = if (deleting == 0) t("Rapide", "Quick") else t("Partie $deleting", "Slot $deleting")
        AlertDialog(onDismissRequest = { deleting = -1 },
            title = { Text(t("Supprimer « $label » ?", "Delete $label?")) },
            text = { Text(t("L’instantané, sa miniature et leurs copies synchronisées seront supprimés. La sauvegarde du jeu et la sauvegarde auto restent intactes.",
                "Delete this snapshot, its preview and synced copies. The game save and autosave stay intact.")) },
            confirmButton = { TextButton({ submit(Command.DeleteSlot(deleting)) }) {
                Text(t("Supprimer", "Delete"), color = MaterialTheme.colorScheme.error)
            } },
            dismissButton = { TextButton({ deleting = -1 }) { Text(t("Annuler", "Cancel")) } })
    }
    if (pending != null || replace >= 0) {
        fun cancel() { pending = null; replace = -1 }
        AlertDialog(onDismissRequest = { cancel() }, title = { Text(t("Confirmer", "Confirm")) },
            text = { Text(if (pending == null) t("Remplacer cette partie ?", "Overwrite this snapshot?")
                else t("Vérifie que ce .sav correspond à ce jeu. Mochi conservera une copie de la sauvegarde actuelle et fermera le jeu.",
                    "Check that the .sav matches your game. Mochi will back up the current save and close the game.") +
                    if (session.ds) t(" Une sauvegarde importée désactive Wiimmfi pour ce jeu.", " Importing disables Wiimmfi for this game.") else "") },
            confirmButton = { TextButton({ submit(pending?.let { Command.Import(it) } ?: Command.Slot(replace, false)) }) { Text("OK") } },
            dismissButton = { TextButton({ cancel() }) { Text(t("Annuler", "Cancel")) } })
    }
}

@Composable
internal fun SlotPreview(file: File?, modifier: Modifier) {
    val context = LocalContext.current
    if (file != null) {
        val request = remember(file, file.lastModified()) {
            ImageRequest.Builder(context).data(file).memoryCacheKey(file.name + "-" + file.lastModified()).build()
        }
        AsyncImage(request, null, modifier.clip(RoundedCornerShape(8.dp)))
    } else Icon(Icons.Default.Image, null, modifier.padding(12.dp))
}

@Composable
private fun SlotCard(file: File?, name: String, date: String, buttons: @Composable RowScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SlotPreview(file, Modifier.size(56.dp, 50.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleSmall)
                    Text(date, style = MaterialTheme.typography.bodySmall)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, content = buttons)
        }
    }
}
