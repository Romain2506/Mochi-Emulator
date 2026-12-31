package com.mochi.emulator

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

@Composable
internal fun PlayerMenu(
    t: Labels, session: Playback, offline: Boolean, paused: Boolean, level: Float,
    fast: Boolean, pad: PadOptions, close: () -> Unit, pause: () -> Unit,
    quit: () -> Unit, capture: () -> Unit, volume: (Float) -> Unit,
    turbo: (Boolean) -> Unit, customize: (PadOptions) -> Unit, arrange: () -> Unit, dismiss: () -> Unit,
    perGame: Boolean, chooseProfile: (Boolean) -> Unit, publishProfile: () -> Unit,
    settings: @Composable (() -> Unit) -> Unit,
) {
    var saves by remember { mutableStateOf(false) }
    var preferences by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }
    if (confirmExit) AlertDialog(onDismissRequest = { confirmExit = false },
        title = { Text(t("Quitter le jeu ?", "Exit game?")) },
        text = { Text(session.game.displayName) },
        confirmButton = { TextButton(quit) { Text(t("Quitter", "Exit")) } },
        dismissButton = { TextButton({ confirmExit = false }) { Text(t("Annuler", "Cancel")) } })
    if (preferences) {
        Dialog(onDismissRequest = { preferences = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize()) { settings { preferences = false } }
        }
        return
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember(session) { RomLibrary(context.applicationContext).prefs }
    var multiplayer by remember { mutableStateOf(false) }
    var romOnline by remember { mutableStateOf(prefs.getBoolean("online-" + session.game.id, true)) }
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

    @Composable fun QuickSection() {
        if (offline) {
            val file = session.slot(session.activeSlot)
            val stamp = file.lastModified()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t("Sauvegarde rapide", "Quick state"), Modifier.weight(1f),style = MaterialTheme.typography.titleSmall)
                Text(if (stamp == 0L) t("Vide", "Empty")
                    else java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,
                        java.text.DateFormat.SHORT).format(java.util.Date(stamp)),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
            }
            Row(Modifier.padding(vertical = 5.dp),horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                for (i in 0..3) {
                    val chosen = session.activeSlot == i
                    Surface({ session.selectSlot(i) }, modifier = Modifier.weight(if (i == 0) 1.28f else 1f),
                        shape = MaterialTheme.shapes.medium,
                        color = if (chosen) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        border = if (chosen) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null) {
                        Column(Modifier.padding(4.dp),horizontalAlignment = Alignment.CenterHorizontally) {
                            if (prefs.getBoolean("menuPreviews", true)) {
                                val preview = session.preview(session.slot(i))
                                if (preview != null) SlotPreview(preview,Modifier.fillMaxWidth().height(38.dp))
                                else Icon(if (session.slot(i).exists()) Icons.Default.Save else Icons.Default.Add,
                                    null, Modifier.size(38.dp).padding(7.dp))
                            }
                            Text(if (i == 0) t("Rapide","Quick") else "$i",style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ submit(Command.Slot(session.activeSlot, false)) }, Modifier.weight(1f)) {
                    Text(t("Sauver", "Save"))
                }
                FilledTonalButton({ submit(Command.Slot(session.activeSlot, true)) }, Modifier.weight(1f), enabled = stamp > 0) {
                    Text(t("Charger", "Load"))
                }
            }
            TextButton({ saves = true }, Modifier.fillMaxWidth()) {
                Text(t("Gérer les sauvegardes", "Manage saves"))
            }
        } else Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.secondaryContainer) {
            Text(t("En ligne, les sauvegardes rapides, les codes et la vitesse ×2 sont désactivés.",
            "Quick saves, cheats and double speed are for offline solo play."), Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }

    @Composable fun Actions(landscape: Boolean) {
        val compact = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
        @Composable fun RowScope.Tool(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
            selected: Boolean = false, action: () -> Unit) {
            Surface(action, Modifier.weight(1f).heightIn(min = 60.dp), shape = MaterialTheme.shapes.large,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest) {
                Column(Modifier.padding(horizontal = 3.dp,vertical = 5.dp),horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center) {
                    val tint = when (icon) {
                        Icons.Default.FastForward, Icons.Default.PhotoCamera -> Color(0xffffb69f)
                        Icons.Default.Groups, Icons.Default.SportsEsports -> Color(0xff9fdfc8)
                        else -> Color(0xffcbb5ff)
                    }
                    Surface(color = tint, shape = RoundedCornerShape(10.dp)) {
                        Icon(icon, null, Modifier.padding(horizontal = 10.dp, vertical = 3.dp).size(20.dp), tint = Color(0xff30162d))
                    }
                    Text(label,style = MaterialTheme.typography.labelMedium,textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (offline) {
                Tool(t("Vitesse ×2","Double speed"),Icons.Default.FastForward,fast) { turbo(!fast) }
                Tool(t("Codes de triche","Cheat codes"), Icons.Default.Code) { editing = true }
            }
            Tool(t("Modifier les commandes","Edit controls"), Icons.Default.SportsEsports) { controls = true }
            if (!offline) Tool(t("Multijoueur","Multiplayer"), Icons.Default.Groups) { multiplayer = true }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (offline) Tool(t("Multijoueur","Multiplayer"), Icons.Default.Groups) { multiplayer = true }
            Tool(t("Capture","Screenshot"),Icons.Default.PhotoCamera,action = capture)
            Tool(t.settings,Icons.Default.Settings) { preferences = true }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (prefs.getBoolean("menuVolume", true)) {
            Icon(if (level == 0f) Icons.Default.VolumeOff else Icons.Default.VolumeUp, t.sound)
            Slider(level, volume, Modifier.weight(1f))
            Text((level * 100).roundToInt().toString() + " %", style = MaterialTheme.typography.labelMedium)
            } else Spacer(Modifier.weight(1f))
            FilledTonalButton(pause, contentPadding = compact) {
                Icon(if (paused) Icons.Default.PlayArrow else Icons.Default.Pause, null, Modifier.size(18.dp))
                Text(if (paused) t("Reprendre","Resume") else "Pause")
            }
        }
        @Composable fun ExitActions(resumeModifier: Modifier, exitModifier: Modifier) {
            Button({ if (paused) pause() else close() }, resumeModifier, contentPadding = compact) {
                Icon(Icons.Default.PlayArrow,null)
                Text(t("Retour au jeu", "Back to game"))
            }
            TextButton({ if (prefs.getBoolean("askExit", false)) confirmExit = true else quit() }, exitModifier, contentPadding = compact) {
                Text(t("Quitter le jeu", "Exit game"), color = MaterialTheme.colorScheme.error)
            }
        }
        if (landscape) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExitActions(Modifier.weight(1f), Modifier.weight(1f))
        } else ExitActions(Modifier.fillMaxWidth(), Modifier.fillMaxWidth())
    }

    Dialog(onDismissRequest = { if (editing || controls || saves) back() else dismiss() },
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false, usePlatformDefaultWidth = false)) {
        val home = !controls && !editing && !saves
        val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE
        Box(Modifier.fillMaxWidth().safeDrawingPadding().padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
            val split = home && landscape
            Surface(Modifier.widthIn(max = if (split) 900.dp else 440.dp).fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.extraLarge) {
                val scroll = rememberScrollState()
                LaunchedEffect(controls, editing, saves) { scroll.scrollTo(0) }
                @Composable fun Header() {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val game = session.game
                        if (!controls && !editing && !saves) {
                            val fallback = painterResource(R.drawable.mochi_mascot)
                            AsyncImage(game.cover, null, Modifier.size(46.dp, 54.dp),
                                fallback = fallback, error = fallback, placeholder = fallback)
                            Spacer(Modifier.width(12.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(when {
                                saves -> t("Sauvegardes", "Saves")
                                controls -> t("Modifier les commandes", "Edit controls")
                                editing -> t("Codes de triche", "Cheat codes")
                                else -> game.displayName
                            }, style = MaterialTheme.typography.titleMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(game.type.uppercase() + if (offline) "   •   " + t("Solo", "Solo") else "   •   " + t("Connecté", "Linked"),
                                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                        }
                        IconButton(onClick = { back() }) {
                            Icon(Icons.Default.Close, t.close)
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(if (home) 12.dp else 18.dp),
                    verticalArrangement = Arrangement.spacedBy(if (home) 6.dp else 10.dp)) {
                    if (!split) Header()
                    if (saves) {
                        SavePanel(t, session, ::submit)
                    } else if (controls) {
                        ProfileSelector(t, session.game.type, perGame, chooseProfile, publishProfile)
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
                        if (split) {
                            Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Header()
                                    QuickSection()
                                }
                                VerticalDivider(Modifier.height(180.dp))
                                Column(Modifier.weight(1.45f), verticalArrangement = Arrangement.spacedBy(6.dp)) { Actions(landscape = true) }
                            }
                        } else {
                            QuickSection()
                            HorizontalDivider()
                            Actions(landscape = false)
                        }
                    }
                }
            }
        }
    }

    if (multiplayer) AlertDialog(onDismissRequest = { multiplayer = false },
        title = { Text(t("Multijoueur", "Multiplayer")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (session.ds) WiimmfiPlayers(t,session.game)
                if (prefs.getBoolean("multiplayer", true)) {
                    Option(t("Activer pour cette ROM", "Enable for this ROM"), romOnline) {
                        romOnline = it
                        prefs.edit().putBoolean("online-" + session.game.id, it).apply()
                    }
                    Text(if (session.ds) t("Active aussi Wiimmfi dans les paramètres généraux, puis relance le jeu et ouvre son menu WFC.",
                        "Also enable Wiimmfi in general settings, then restart the game and open its WFC menu.")
                        else t("Pour choisir un partenaire, ouvre Multijoueur dans la bibliothèque.",
                            "To choose a partner, open Multiplayer in the library."))
                } else Text(t("Autorise le multijoueur dans les paramètres généraux.", "Allow multiplayer in general settings."))
            }
        },
        confirmButton = { TextButton({ multiplayer = false }) { Text(t.close) } },
        dismissButton = { TextButton({ multiplayer = false; preferences = true }) { Text(t.settings) } })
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
    val load: Boolean = false, val shortcutSize: Float = 48f, val order: List<String> = defaultShortcuts,
    val hidden: Set<String> = emptySet(),
    val bottomRow: Boolean = false, val combo: String = "", val feedback: Int = 1, val layout: Map<String, Placement> = emptyMap(),
) {
    fun shortcuts(offline: Boolean) = order.filter {
        when (it) {
            "fast" -> offline && fast
            "capture" -> capture
            "save" -> offline && save
            "load" -> offline && load
            "pause" -> pause
            else -> it == "menu"
        }
    }

    fun store(prefs: android.content.SharedPreferences, type: String) {
        prefs.edit().putFloat("padSize-$type", size).putFloat("padOpacity-$type", opacity)
            .putFloat("screenY-$type", screenY).putFloat("padY-$type", padY).putFloat("screenScale-$type", screenScale)
            .putBoolean("load-$type", load).putFloat("shortcutSize-$type", shortcutSize)
            .putString("shortcutOrder-$type", order.joinToString(","))
            .putStringSet("hidden-$type", hidden.toSet())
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
            load = prefs.getBoolean("load-$type", false),
            shortcutSize = prefs.getFloat("shortcutSize-$type", 48f).coerceIn(48f, 68f),
            order = shortcutOrder(prefs.getString("shortcutOrder-$type", "").orEmpty()),
            hidden = prefs.getStringSet("hidden-$type", emptySet()).orEmpty().toSet(),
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
private fun ProfileSelector(t: Labels, type: String, perGame: Boolean, choose: (Boolean) -> Unit, publish: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    val console = type.uppercase()
    Text(t("Enregistrer pour", "Save for"), style = MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(!perGame, { choose(false) }, label = { Text(t("Tous · $console", "All · $console")) })
        FilterChip(perGame, { choose(true) }, label = { Text(t("Cette ROM", "This ROM")) })
    }
    Text(if (perGame) t("Réglages enregistrés pour cette ROM uniquement.", "Changes saved for this game only.")
        else t("Les jeux $console sans profil personnel partagent ces réglages.",
            "Shared by $console games without their own profile."), style = MaterialTheme.typography.bodySmall)
    if (perGame) TextButton({ confirm = true }) { Text(t("Copier vers tous les jeux $console", "Copy to all $console games")) }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text(t("Remplacer le profil partagé ?", "Replace shared profile?")) },
        text = { Text(t("Cette orientation sera mise à jour pour les jeux $console. Les profils personnels seront conservés.",
            "This updates the current orientation for $console games. Personal profiles are kept.")) },
        confirmButton = { TextButton({ confirm = false; publish() }) { Text(t("Copier", "Copy")) } },
        dismissButton = { TextButton({ confirm = false }) { Text(t("Annuler", "Cancel")) } })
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
    var visibility by remember { mutableStateOf(false) }
    val controls = controlNames(type)
    val count = controls.count { it !in pad.hidden }
    OutlinedButton(onClick = { visibility = !visibility }, modifier = Modifier.fillMaxWidth()) {
        Icon(if (visibility) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
        Text(t("Touches visibles", "Visible controls") + " · $count/${controls.size}")
    }
    if (visibility) {
        controls.chunked(2).forEach { group ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                group.forEach { id ->
                    val shown = id !in pad.hidden
                    FilterChip(shown, {
                        change(pad.copy(hidden = if (shown) pad.hidden + id else pad.hidden - id))
                    }, label = { Text(if (id == "D") t("Croix", "D-pad") else id) })
                }
            }
        }
        TextButton(onClick = { change(pad.copy(hidden = emptySet())) }, enabled = count < controls.size) {
            Text(t("Tout réafficher", "Show all"))
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(t("Taille des commandes", "Control size"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Text((pad.size * 100).roundToInt().toString() + " %")
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton({ change(pad.copy(size = (pad.size - .05f).coerceAtLeast(.8f))) }, enabled = pad.size > .8f) {
            Icon(Icons.Default.Remove, t("Réduire les commandes", "Shrink controls"))
        }
        Slider(pad.size, { change(pad.copy(size = it)) }, Modifier.weight(1f), valueRange = .8f..1.2f, steps = 7)
        IconButton({ change(pad.copy(size = (pad.size + .05f).coerceAtMost(1.2f))) }, enabled = pad.size < 1.2f) {
            Icon(Icons.Default.Add, t("Agrandir les commandes", "Enlarge controls"))
        }
    }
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
    if (offline) Option(t("Charger la plus récente", "Load latest"), pad.load) { change(pad.copy(load = it)) }
    Option("Pause", pad.pause) { change(pad.copy(pause = it)) }
    val shown = pad.shortcuts(offline)
    if (shown.size > 1) {
        Text(t("Taille des raccourcis", "Shortcut size") + " · " + (pad.shortcutSize / 48f * 100).roundToInt() + " %")
        Slider(pad.shortcutSize, { change(pad.copy(shortcutSize = it)) }, valueRange = 48f..68f, steps = 4)
        Text(t("Ordre de gauche à droite", "Left to right"), style = MaterialTheme.typography.titleSmall)
        shown.forEachIndexed { index, id ->
            val label = when (id) {
                "save" -> t("Sauver", "Save")
                "load" -> t("Charger", "Load")
                "capture" -> t("Capture", "Screenshot")
                "fast" -> "×2"
                "pause" -> "Pause"
                else -> "Menu"
            }
            fun swap(other: Int) {
                val order = pad.order.toMutableList()
                java.util.Collections.swap(order, order.indexOf(id), order.indexOf(shown[other]))
                change(pad.copy(order = order))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.weight(1f))
                IconButton({ swap(index - 1) }, enabled = index > 0) {
                    Icon(Icons.Default.ChevronLeft, t("À gauche", "Move left") + " · $label")
                }
                IconButton({ swap(index + 1) }, enabled = index < shown.lastIndex) {
                    Icon(Icons.Default.ChevronRight, t("À droite", "Move right") + " · $label")
                }
            }
        }
        if (pad.load && offline) Text(t("Charger reprend l’instantané le plus récent, sauvegarde automatique comprise.",
            "Load restores the latest snapshot, including autosaves."), style = MaterialTheme.typography.bodySmall)
    }
    TextButton(onClick = { change(PadOptions()) }, Modifier.fillMaxWidth()) {
        Text(t("Réinitialiser", "Reset"))
    }
    Button(onClick = done, Modifier.fillMaxWidth()) { Text(t("Terminé", "Done")) }
}
