package com.mochi.emulator

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

@Composable
internal fun PlayerMenu(
    t: Labels, session: Playback, offline: Boolean, paused: Boolean, level: Float,
    muted: Boolean, fast: Boolean, scale: Float, close: () -> Unit, pause: () -> Unit,
    quit: () -> Unit, capture: () -> Unit, volume: (Float, Boolean) -> Unit,
    turbo: (Boolean) -> Unit, resize: (Float) -> Unit,
) {
    var editing by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf(session.cheatText) }
    val lines = remember(text) { cheatLines(session.game.type, text) }
    fun submit(cmd: Command) { session.submit(cmd); close() }

    Dialog(onDismissRequest = { if (editing) editing = false else close() }) {
        Surface(shape = MaterialTheme.shapes.extraLarge) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (editing) t("Codes de triche", "Cheat codes") else "Menu",
                        Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = { if (editing) editing = false else close() }) {
                        Icon(Icons.Default.Close, t.close)
                    }
                }
                if (editing) {
                    val format = when (session.game.type) {
                        "nds" -> "Action Replay DS · 02 / 12 / 22\n02XXXXXX XXXXXXXX"
                        "gba" -> "CodeBreaker · 32 / 82\n820XXXXX XXXX"
                        else -> "GameShark · 01XXXXXX"
                    }
                    Text(format)
                    Text(t("Une ligne par code. Utilise des codes compatibles et sauvegarde avant de les activer.",
                        "One code per line. Use compatible codes and save first."))
                    OutlinedTextField(text, { if (it.length <= 1024) text = it }, Modifier.fillMaxWidth(),
                        minLines = 3, maxLines = 7, isError = lines == null,
                        label = { Text(t("Codes de cette session", "Session codes")) })
                    if (lines == null) Text(t("Format ou adresse non pris en charge.", "Unsupported code or address."),
                        color = MaterialTheme.colorScheme.error)
                    Row {
                        TextButton(onClick = { text = "" }) { Text(t("Effacer", "Clear")) }
                        Spacer(Modifier.weight(1f))
                        Button(enabled = lines != null, onClick = {
                            if (lines != null) {
                                session.cheatText = lines.joinToString("\n")
                                submit(Command.SetCheats(lines))
                            }
                        }) { Text(t("Appliquer", "Apply")) }
                    }
                } else {
                    Button(onClick = close, modifier = Modifier.fillMaxWidth()) {
                        Text(t("Retour au jeu", "Back to game"))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = pause, modifier = Modifier.weight(1f)) {
                            Text(if (paused) t("Reprendre", "Resume") else "Pause")
                        }
                        FilledTonalButton(onClick = capture, modifier = Modifier.weight(1f)) {
                            Text(t("Capture", "Screenshot"))
                        }
                    }
                    if (offline) {
                        Text(t("Sauvegarde rapide", "Quick state"), style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton({ submit(Command.SAVE) }, Modifier.weight(1f)) {
                                Text(t("Sauver", "Save"))
                            }
                            FilledTonalButton({ submit(Command.RESTORE) }, Modifier.weight(1f)) {
                                Text(t("Charger", "Load"))
                            }
                        }
                        OutlinedButton({ editing = true }, Modifier.fillMaxWidth()) {
                            Text(t("Codes de triche", "Cheat codes"))
                        }
                        Option(t("Vitesse ×2", "Double speed"), fast, turbo)
                    } else {
                        Text(t("Sauvegarde rapide, codes et vitesse ×2 disponibles en solo hors ligne.",
                            "Quick saves, cheats and double speed are for offline solo play."))
                    }
                    HorizontalDivider()
                    Option(t("Muet", "Mute"), muted) { volume(if (!it && level == 0f) .7f else level, it) }
                    Text(t.sound + " · " + (level * 100).toInt() + " %")
                    Slider(level, { volume(it, it == 0f) })
                    Text(t("Taille des commandes", "Control size") + " · " + (scale * 100).toInt() + " %")
                    Slider(scale, resize, valueRange = .8f..1.2f, steps = 7)
                    TextButton(onClick = quit, modifier = Modifier.fillMaxWidth()) {
                        Text(t("Quitter le jeu", "Exit game"))
                    }
                }
            }
        }
    }
}

@Composable
private fun Option(label: String, current: Boolean, update: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = current, onCheckedChange = update)
    }
}
