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
    turbo: (Boolean) -> Unit, customize: (PadOptions) -> Unit, arrange: () -> Unit, dismiss: () -> Unit,
    settings: @Composable (() -> Unit) -> Unit,
) {
    var saves by remember { mutableStateOf(false) }
    var preferences by remember { mutableStateOf(false) }
    if (preferences) {
        Dialog(onDismissRequest = { preferences = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize()) { settings { preferences = false } }
        }
        return
    }
    var editing by remember { mutableStateOf(false) }
    var controls by remember { mutableStateOf(false) }
    fun back() {
        when {
            saves -> saves = false
            controls -> controls = false
            editing -> editing = false
            else -> close()
        }
    }
    var text by remember { mutableStateOf(session.cheatText) }
    val lines = remember(text) { cheatLines(session.game.type, text) }
    fun submit(cmd: Command) { session.submit(cmd); close() }

    Dialog(onDismissRequest = { if (editing || controls || saves) back() else dismiss() },
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false)) {
        Surface(shape = MaterialTheme.shapes.extraLarge) {
            val scroll = rememberScrollState()
            LaunchedEffect(controls, editing, saves) { scroll.scrollTo(0) }
            Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val game = session.game
                    if (!controls && !editing && !saves) {
                        val fallback = painterResource(R.drawable.mochi_mascot)
                        AsyncImage(game.cover, null, Modifier.size(56.dp, 72.dp),
                            fallback = fallback, error = fallback, placeholder = fallback)
                        Spacer(Modifier.width(12.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(when {
                            saves -> t("Sauvegardes", "Saves")
                            controls -> t("Modifier les commandes", "Edit controls")
                            editing -> t("Codes de triche", "Cheat codes")
                            else -> game.title
                        }, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(game.type.uppercase() + if (offline) "   •   " + t("Solo", "Solo") else "   •   " + t("Connecté", "Linked"),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                    }
                    IconButton(onClick = { back() }) {
                        Icon(Icons.Default.Close, t.close)
                    }
                }
                if (saves) {
                    SavePanel(t, session, ::submit)
                } else if (controls) {
                    ControlEditor(t, pad, offline, session.peer == null, session.game.type, customize, arrange) { controls = false }
                } else if (editing) {
                    val format = when (session.game.type) {
                        "nds" -> "Action Replay DS · 02 / 12 / 22 / 52 / E2 / D2\n02XXXXXX XXXXXXXX"
                        "gba" -> "CodeBreaker · 32 / 82\n820XXXXX XXXX"
                        else -> "GameShark · 01XXXXXX"
                    }
                    Text(format)
                    Text(t("Une ligne par code. Utilise des codes compatibles et sauvegarde avant de les activer.",
                        "One code per line. Use compatible codes and save first."))
                    if (session.ds) Text(t("Activer un code de triche rendra cette sauvegarde définitivement incompatible avec Wiimmfi dans Mochi. Effacer les codes ne retire pas ce verrou.",
                        "Applying a cheat permanently disables Wiimmfi for this save in Mochi. Clearing codes does not remove this lock."),
                        color = MaterialTheme.colorScheme.error)
                    OutlinedTextField(text, { if (it.length <= (if (session.ds) 4096 else 1024)) text = it }, Modifier.fillMaxWidth(),
                        minLines = 3, maxLines = 7, isError = lines == null,
                        label = { Text(t("Codes de cette session", "Session codes")) })
                    CheatShelf(t, session, text) { text = it }
                    if (lines == null) Text(t("Vérifie le format, les adresses et la longueur des blocs.", "Unsupported code or address."),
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
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (i in 0..3) {
                                FilterChip(selected = session.activeSlot == i, onClick = { session.selectSlot(i) },
                                    label = { Text(if (i == 0) t("Rapide", "Quick") else "$i") })
                            }
                        }
                        val stamp = session.slot(session.activeSlot).lastModified()
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SlotPreview(session.preview(session.slot(session.activeSlot)), Modifier.size(88.dp, 68.dp))
                            Text(if (stamp == 0L) t("Emplacement vide", "Empty slot")
                                else java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,
                                    java.text.DateFormat.SHORT).format(java.util.Date(stamp)),
                                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton({ submit(Command.Slot(session.activeSlot, false)) }, Modifier.weight(1f)) {
                                Text(t("Sauver", "Save"))
                            }
                            FilledTonalButton({ submit(Command.Slot(session.activeSlot, true)) }, Modifier.weight(1f), enabled = stamp > 0) {
                                Text(t("Charger", "Load"))
                            }
                        }
                        FilledTonalButton({ saves = true }, Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.FolderOpen, null)
                            Spacer(Modifier.width(8.dp))
                            Text(t("Gérer les sauvegardes", "Manage saves"))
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
                    TextButton(onClick = { preferences = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Settings, null)
                        Spacer(Modifier.width(8.dp))
                        Text(t.settings)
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
internal fun Option(label: String, current: Boolean, update: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(current, role = Role.Switch, onValueChange = update),
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = current, onCheckedChange = null)
    }
}

internal data class PadOptions(
    val size: Float = 1f, val opacity: Float = 1f, val swap: Boolean = false, val peach: Boolean = false,
    val fast: Boolean = false, val capture: Boolean = false, val save: Boolean = false, val pause: Boolean = false,
    val screenY: Float = .5f, val padY: Float = 1f, val screenScale: Float = 1f,
    val bottomRow: Boolean = false, val combo: String = "", val feedback: Int = 1, val layout: Map<String, Placement> = emptyMap(),
) {
    fun store(prefs: android.content.SharedPreferences, type: String) {
        prefs.edit().putFloat("padSize-$type", size).putFloat("padOpacity-$type", opacity)
            .putFloat("screenY-$type", screenY).putFloat("padY-$type", padY).putFloat("screenScale-$type", screenScale)
            .putBoolean("bottomRow-$type", bottomRow)
            .putBoolean("swap-$type", swap).putBoolean("peach-$type", peach)
            .putBoolean("fast-$type", fast).putBoolean("capture-$type", capture)
            .putBoolean("save-$type", save).putBoolean("pause-$type", pause)
            .putString("combo-$type", combo).putInt("feedback-$type", feedback)
            .putString("layout-$type", encodeLayout(layout)).apply()
    }

    companion object {
        fun read(prefs: android.content.SharedPreferences, profile: String): PadOptions {
            val type = if (prefs.contains("padSize-$profile")) profile else profile.substringBefore('-')
            return PadOptions(
            screenY = prefs.getFloat("screenY-$type", .5f).coerceIn(0f, 1f),
            padY = prefs.getFloat("padY-$type", 1f).coerceIn(0f, 1f),
            screenScale = prefs.getFloat("screenScale-$type", 1f).coerceIn(.75f, 1f),
            bottomRow = prefs.getBoolean("bottomRow-$type", false),
            layout = decodeLayout(prefs.getString("layout-$type", "").orEmpty()),
            combo = prefs.getString("combo-$type", "").orEmpty(),
            feedback = prefs.getInt("feedback-$type", 1),
            size = prefs.getFloat("padSize-$type", 1f).coerceIn(.8f, 1.2f),
            opacity = prefs.getFloat("padOpacity-$type", 1f).coerceIn(.3f, 1f),
            swap = prefs.getBoolean("swap-$type", false), peach = prefs.getBoolean("peach-$type", false),
            fast = prefs.getBoolean("fast-$type", false), capture = prefs.getBoolean("capture-$type", false),
            save = prefs.getBoolean("save-$type", false), pause = prefs.getBoolean("pause-$type", false),
            )
        }
    }
}

@Composable
private fun ControlEditor(t: Labels, pad: PadOptions, offline: Boolean, single: Boolean, type: String, change: (PadOptions) -> Unit,
    arrange: () -> Unit, done: () -> Unit) {
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    Text(if (wide) t("Profil paysage", "Landscape profile") else t("Profil portrait", "Portrait profile"),
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
    Button(onClick = arrange, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Default.OpenWith, null)
        Spacer(Modifier.width(8.dp))
        Text(t("Placer les touches", "Arrange controls"))
    }
    Text(t("Taille des commandes", "Control size") + " · " + (pad.size * 100).roundToInt() + " %")
    Slider(pad.size, { change(pad.copy(size = it)) }, valueRange = .8f..1.2f, steps = 7)
    if (!wide && single) {
        Text(t("Taille de l’écran", "Screen size") + " · " + (pad.screenScale * 100).roundToInt() + " %")
        Slider(pad.screenScale, { change(pad.copy(screenScale = it)) }, valueRange = .75f..1f, steps = 4)
        Text(t("Hauteur de l’écran", "Screen position") + " · " + (pad.screenY * 100).roundToInt() + " %")
        Slider(pad.screenY, { change(pad.copy(screenY = it)) }, steps = 19)
        Text(t("Hauteur des touches", "Control position") + " · " + (pad.padY * 100).roundToInt() + " %")
        Slider(pad.padY, { change(pad.copy(padY = it)) }, steps = 19)
        Text(t("Gauche = haut, droite = bas. Réduis l’écran pour libérer plus de place.",
            "Left is up, right is down. Reduce screen size for more room."), style = MaterialTheme.typography.bodySmall)
    }
    Text(t("Opacité", "Opacity") + " · " + (pad.opacity * 100).roundToInt() + " %")
    Slider(pad.opacity, { change(pad.copy(opacity = it)) }, valueRange = .3f..1f, steps = 6)
    Option(t("Start et Select en bas", "Start and Select at bottom"), pad.bottomRow) { bottom ->
        val shift = if (bottom) 1f else -1f
        val delta = if (pad.combo.isEmpty()) .22f else .30f
        change(pad.copy(bottomRow = bottom, layout = pad.layout.mapValues { (id, p) ->
            if (id in setOf("L", "R", "START", "SELECT") || '+' in id) p.copy(y = 1f - p.y)
            else p.copy(y = (p.y - shift * delta).coerceIn(0f, 1f))
        }))
    }
    Option(t("Inverser A et B", "Swap A and B"), pad.swap) { change(pad.copy(swap = it, layout = buildMap {
        putAll(pad.layout - "A" - "B")
        pad.layout["A"]?.let { put("B", it) }
        pad.layout["B"]?.let { put("A", it) }
    })) }
    Option(t("Boutons A/B corail", "Coral A/B buttons"), pad.peach) { change(pad.copy(peach = it)) }
    HorizontalDivider()
    Text(t("Vibrations", "Haptics"), style = MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(t("Non", "Off"), t("Légères", "Light"), t("Normales", "Normal")).forEachIndexed { index, name ->
            FilterChip(selected = pad.feedback == index, onClick = { change(pad.copy(feedback = index)) },
                label = { Text(name) })
        }
    }
    Text(t("Touche combinée", "Combo button"), style = MaterialTheme.typography.titleMedium)
    Column {
        combos(type).chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { code ->
                    FilterChip(selected = pad.combo == code,
                        onClick = { change(pad.copy(combo = if (pad.combo == code) "" else code)) },
                        label = { Text(if (code == "S+S") "Start + Select" else code) })
                }
            }
        }
    }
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
