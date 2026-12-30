package com.mochi.emulator

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import kotlin.math.roundToInt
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
    muted: Boolean, fast: Boolean, pad: PadOptions, close: () -> Unit, pause: () -> Unit,
    quit: () -> Unit, capture: () -> Unit, volume: (Float, Boolean) -> Unit,
    turbo: (Boolean) -> Unit, customize: (PadOptions) -> Unit,
) {
    var editing by remember { mutableStateOf(false) }
    var controls by remember { mutableStateOf(false) }
    fun back() {
        when {
            controls -> controls = false
            editing -> editing = false
            else -> close()
        }
    }
    var text by remember { mutableStateOf(session.cheatText) }
    val lines = remember(text) { cheatLines(session.game.type, text) }
    fun submit(cmd: Command) { session.submit(cmd); close() }

    Dialog(onDismissRequest = { back() }) {
        Surface(shape = MaterialTheme.shapes.extraLarge) {
            val scroll = rememberScrollState()
            LaunchedEffect(controls, editing) { scroll.scrollTo(0) }
            Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val game = session.game
                    if (!controls && !editing) {
                        val fallback = painterResource(R.drawable.mochi_mascot)
                        AsyncImage(game.cover, null, Modifier.size(56.dp, 72.dp),
                            fallback = fallback, error = fallback, placeholder = fallback)
                        Spacer(Modifier.width(12.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(when {
                            controls -> t("Modifier les commandes", "Edit controls")
                            editing -> t("Codes de triche", "Cheat codes")
                            else -> game.title
                        }, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(game.type.uppercase(), style = MaterialTheme.typography.labelMedium)
                    }
                    IconButton(onClick = { back() }) {
                        Icon(Icons.Default.Close, t.close)
                    }
                }
                if (controls) {
                    ControlEditor(t, pad, offline, customize) { controls = false }
                } else if (editing) {
                    val format = when (session.game.type) {
                        "nds" -> "Action Replay DS · 02 / 12 / 22\n02XXXXXX XXXXXXXX"
                        "gba" -> "CodeBreaker · 32 / 82\n820XXXXX XXXX"
                        else -> "GameShark · 01XXXXXX"
                    }
                    Text(format)
                    Text(t("Une ligne par code. Utilise des codes compatibles et sauvegarde avant de les activer.",
                        "One code per line. Use compatible codes and save first."))
                    if (session.ds) Text(t("Activer un code de triche rendra cette sauvegarde définitivement incompatible avec Wiimmfi dans Mochi. Effacer les codes ne retire pas ce verrou.",
                        "Applying a cheat permanently disables Wiimmfi for this save in Mochi. Clearing codes does not remove this lock."),
                        color = MaterialTheme.colorScheme.error)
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
                                submit(Command.SetCheats(lines))
                            }
                        }) { Text(t("Appliquer", "Apply")) }
                    }
                } else {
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
                    OutlinedButton(onClick = { controls = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(t("Modifier les commandes", "Edit controls"))
                    }
                    Button(onClick = { if (paused) pause() else close() }, modifier = Modifier.fillMaxWidth()) {
                        Text(t("Retour au jeu", "Back to game"))
                    }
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
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(current, role = Role.Switch, onValueChange = update),
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = current, onCheckedChange = null)
    }
}

internal data class PadOptions(
    val size: Float = 1f, val opacity: Float = 1f, val swap: Boolean = false, val peach: Boolean = false,
    val fast: Boolean = false, val capture: Boolean = false, val save: Boolean = false, val pause: Boolean = false,
) {
    fun store(prefs: android.content.SharedPreferences, type: String) {
        prefs.edit().putFloat("padSize-$type", size).putFloat("padOpacity-$type", opacity)
            .putBoolean("swap-$type", swap).putBoolean("peach-$type", peach)
            .putBoolean("fast-$type", fast).putBoolean("capture-$type", capture)
            .putBoolean("save-$type", save).putBoolean("pause-$type", pause).apply()
    }

    companion object {
        fun read(prefs: android.content.SharedPreferences, type: String) = PadOptions(
            size = prefs.getFloat("padSize-$type", 1f).coerceIn(.8f, 1.2f),
            opacity = prefs.getFloat("padOpacity-$type", 1f).coerceIn(.3f, 1f),
            swap = prefs.getBoolean("swap-$type", false), peach = prefs.getBoolean("peach-$type", false),
            fast = prefs.getBoolean("fast-$type", false), capture = prefs.getBoolean("capture-$type", false),
            save = prefs.getBoolean("save-$type", false), pause = prefs.getBoolean("pause-$type", false),
        )
    }
}

@Composable
private fun ControlEditor(t: Labels, pad: PadOptions, offline: Boolean, change: (PadOptions) -> Unit, done: () -> Unit) {
    Text(t("Taille des commandes", "Control size") + " · " + (pad.size * 100).roundToInt() + " %")
    Slider(pad.size, { change(pad.copy(size = it)) }, valueRange = .8f..1.2f, steps = 7)
    Text(t("Opacité", "Opacity") + " · " + (pad.opacity * 100).roundToInt() + " %")
    Slider(pad.opacity, { change(pad.copy(opacity = it)) }, valueRange = .3f..1f, steps = 6)
    Option(t("Inverser A et B", "Swap A and B"), pad.swap) { change(pad.copy(swap = it)) }
    Option(t("Boutons A/B corail", "Coral A/B buttons"), pad.peach) { change(pad.copy(peach = it)) }
    HorizontalDivider()
    Text(t("Raccourcis en bas de l’écran", "Bottom shortcuts"), style = MaterialTheme.typography.titleMedium)
    if (offline) Option(t("Vitesse ×2", "Double speed"), pad.fast) { change(pad.copy(fast = it)) }
    Option(t("Capture", "Screenshot"), pad.capture) { change(pad.copy(capture = it)) }
    if (offline) Option(t("Sauver", "Save"), pad.save) { change(pad.copy(save = it)) }
    Option("Pause", pad.pause) { change(pad.copy(pause = it)) }
    TextButton(onClick = { change(PadOptions()) }, Modifier.fillMaxWidth()) {
        Text(t("Réinitialiser", "Reset"))
    }
    Button(onClick = done, Modifier.fillMaxWidth()) { Text(t("Terminé", "Done")) }
}
