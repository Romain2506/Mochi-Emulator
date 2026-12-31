package com.mochi.emulator

import androidx.compose.ui.platform.LocalConfiguration
import android.annotation.SuppressLint
import android.view.MotionEvent
import kotlin.math.min
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
internal fun GamePlayer(game: Cartridge, peer: Cartridge?, t: Labels, volume: Float, vibrate: Boolean,
    showFps: Boolean, cable: Cable?, onDisconnect: () -> Unit, onStarted: () -> Unit, onFailure: () -> Unit, onExit: () -> Unit, settings: @Composable (() -> Unit) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var paused by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    var fps by remember { mutableIntStateOf(0) }
    val session = remember {
        Playback(context.applicationContext, game, peer, cable) { event ->
            val message = when (event) {
                Event.PREVIEW_ERROR -> t("Sauvegarde créée sans aperçu", "Saved without preview")
                Event.IMPORTED -> { onExit(); t("Sauvegarde importée. Relance le jeu.", "Save imported. Restart the game.") }
                Event.EXPORTED -> t("Sauvegarde exportée", "Save exported")
                Event.CAPTURED -> t("Capture enregistrée", "Screenshot saved")
                Event.CHEATS -> t("Codes mis à jour", "Cheats updated")
                Event.CHEATS_BLOCKED -> t("Codes de triche refusés : mode en ligne ou code invalide.", "Cheats blocked: online session or invalid code.")
                Event.WFC_BLOCKED -> t("Wiimmfi désactivé pour cette sauvegarde : historique de triche détecté ou inaccessible. Jeu hors ligne.", "Wiimmfi disabled for this save: cheat history detected or unavailable. Playing offline.")
                Event.STARTED -> { ready = true; onStarted(); null }
                Event.DISCONNECTED -> { onDisconnect(); null }
                Event.ERROR -> { onFailure(); null }
                Event.DELETED -> t("Sauvegarde rapide supprimée", "Snapshot deleted")
                Event.SAVED -> t("Partie sauvegardée", "State saved")
                Event.RESTORED -> t("Partie restaurée", "State loaded")
                Event.NO_STATE -> t("Aucune sauvegarde compatible", "No compatible save")
                Event.SAVE_ERROR -> t("Échec de la sauvegarde", "Save failed")
                Event.AUDIO_ERROR -> t("Sortie audio indisponible", "Audio output unavailable")
            }
            if (message != null) Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }
    DisposableEffect(session, owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) { session.background = true; session.clearInput() }
            if (event == Lifecycle.Event.ON_RESUME) session.background = false
        }
        session.volume = volume
        session.background = !owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        owner.lifecycle.addObserver(observer)
        session.launch()
        onDispose { owner.lifecycle.removeObserver(observer); session.close() }
    }
    LaunchedEffect(session, showFps) {
        if (showFps) while (true) { delay(1000); fps = session.fps }
    }
    var menu by remember { mutableStateOf(false) }
    var speed by remember { mutableStateOf(false) }
    var level by remember { mutableFloatStateOf(volume) }
    LaunchedEffect(volume) {
        level = volume
        session.volume = volume
    }
    val prefs = remember { RomLibrary(context.applicationContext).prefs }
    val landscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val sharedProfile = game.type + (if (landscape) "-wide" else "-tall") + if (peer == null) "" else "-pair"
    val privateProfile = "$sharedProfile-rom-${game.id}"
    var perGame by remember(privateProfile) { mutableStateOf(prefs.getBoolean("use-$privateProfile", false)) }
    val profile = if (perGame) privateProfile else sharedProfile
    var savedPad by remember(profile) { mutableStateOf(PadOptions.read(prefs, profile)) }
    var editor by remember(profile) { mutableStateOf<PadEditor?>(null) }
    val pad = editor?.draft ?: savedPad
    val padScale = pad.size
    fun saveOptions(options: PadOptions) {
        savedPad = options
        options.store(prefs, profile)
    }
    val offline = session.offline
    val screenshot = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null) session.submit(Command.Screenshot(uri))
    }
    fun showMenu(open: Boolean) {
        menu = open
        session.clearInput()
        session.paused = paused || (open && cable == null)
    }
    fun togglePause() {
        paused = !paused
        showMenu(false)
    }
    var backAt by remember { mutableLongStateOf(0L) }
    BackHandler {
        when {
            editor != null -> editor = null
            !ready -> onExit()
            else -> {
                backAt = android.os.SystemClock.elapsedRealtime()
                showMenu(true)
            }
        }
    }

    fun capture() {
        if (prefs.contains("mochiTree")) session.submit(Command.Screenshot())
        else screenshot.launch("Mochi-" + System.currentTimeMillis() + ".png")
    }
    fun turbo(active: Boolean) { speed = active; session.turbo = active }

    val skin = remember(game.id) { context.skin(prefs, prefs.skinKey(game)) }
    CompositionLocalProvider(LocalPad provides pad, LocalEditor provides editor, LocalSkin provides skin) {
        Box(Modifier.fillMaxSize().background(Color(skin.base))) {
            if (landscape || peer != null || skin.image != null) {
                SkinBackground(skin, Modifier.matchParentSize())
            } else {
                // Keep the illustration below the game surface in portrait.
                SkinBackground(skin, Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(.53f))
            }
        }
        Column(Modifier.fillMaxSize()) {
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val wide = maxWidth > maxHeight
                val controlsHeight = minOf(maxHeight * (.39f * padScale), 300.dp * padScale)
                val space = .24f * padScale
                when {
                    peer != null && wide -> Row(Modifier.fillMaxSize()) {
                        repeat(2) { PlayerHalf(session, it, vibrate, t, Modifier.weight(1f)) }
                    }
                    peer != null -> Column(Modifier.fillMaxSize()) {
                        repeat(2) { PlayerHalf(session, it, vibrate, t, Modifier.weight(1f)) }
                    }
                    wide -> Row(Modifier.fillMaxSize()) {
                        Pad(session, 0, Side.LEFT, vibrate, Modifier.fillMaxHeight().weight(space))
                        Screens(session, Modifier.fillMaxHeight().weight(1f - 2f * space))
                        Pad(session, 0, Side.RIGHT, vibrate, Modifier.fillMaxHeight().weight(space))
                    }
                    else -> {
                        val natural = maxWidth * (session.height.toFloat() / session.width) * (if (session.ds) 2f else 1f)
                        val available = maxHeight - controlsHeight
                        val display = minOf(natural, available) * pad.screenScale
                        val free = available - display
                        val top = free * pad.screenY
                        Column(Modifier.fillMaxSize()) {
                            Spacer(Modifier.height(top))
                            Screens(session, Modifier.fillMaxWidth().height(display), stacked = true)
                            Spacer(Modifier.height((free - top) * pad.padY))
                            Pad(session, 0, Side.BOTH, vibrate, Modifier.fillMaxWidth().height(controlsHeight))
                        }
                    }
                }
                if (!ready || (paused && editor == null)) {
                    Box(Modifier.fillMaxSize().background(Color(0xb010121b)), contentAlignment = Alignment.Center) {
                        if (!ready) CircularProgressIndicator()
                        else Button(onClick = { togglePause() }) { Text(t("Reprendre", "Resume")) }
                    }
                }
            }
            val editing = editor
            if (editing != null) EditBar(editing, t, { editor = null }) {
                saveOptions(editing.draft)
                editor = null
            } else BoxWithConstraints(Modifier.fillMaxWidth()) {
                val size = pad.shortcutSize.dp
                val shown = pad.shortcuts(offline)
                val menuWidth = 116.dp
                val lines = mutableListOf(mutableListOf<String>())
                var used = 0.dp
                for (id in shown) {
                    val required = if (id == "menu") menuWidth else size
                    if (used > 0.dp && used + required > maxWidth) {
                        lines.add(mutableListOf())
                        used = 0.dp
                    }
                    lines.last().add(id)
                    used += required
                }
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    for (line in lines) Row(Modifier.height(maxOf(size, 56.dp)), verticalAlignment = Alignment.CenterVertically) {
                        for (id in line) when (id) {
                            "menu" -> FilledTonalButton(
                                enabled = ready, onClick = { backAt = 0L; showMenu(true) },
                                colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(skin.keys), contentColor = Color.White),
                                modifier = Modifier.width(menuWidth), contentPadding = PaddingValues(horizontal = 6.dp)
                            ) {
                                Icon(Icons.Default.Menu, null)
                                Spacer(Modifier.width(4.dp))
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Menu", maxLines = 1)
                                    if (showFps) Text("$fps FPS", style = MaterialTheme.typography.labelSmall)
                                }
                                if (speed) Text("×2", Modifier.padding(start = 4.dp), color = Color.White)
                            }
                            "fast" -> Shortcut(size, Icons.Default.FastForward, t("Vitesse ×2", "Double speed"), ready, speed) { turbo(!speed) }
                            "capture" -> Shortcut(size, Icons.Default.PhotoCamera, t("Capture", "Screenshot"), ready) { capture() }
                            "save" -> Shortcut(size, Icons.Default.Save, t("Sauver", "Save"), ready) {
                                session.submit(Command.Slot(session.activeSlot, false))
                            }
                            "load" -> Shortcut(size, Icons.Default.Restore, t("Charger la plus récente", "Load latest"), ready) {
                                session.submit(Command.Latest)
                            }
                            "pause" -> Shortcut(size, if (paused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                if (paused) t("Reprendre", "Resume") else "Pause", ready) { togglePause() }
                        }
                    }
                }
            }
        }
    }

    if (menu && editor == null) PlayerMenu(t, session, offline, paused, level, speed, pad,
        close = { showMenu(false) }, pause = { togglePause() }, quit = onExit,
        capture = ::capture,
        volume = { value ->
            level = value
            session.volume = value
        },
        turbo = ::turbo,
        perGame = perGame,
        chooseProfile = { specific ->
            if (specific && !prefs.contains("padSize-$privateProfile")) savedPad.store(prefs, privateProfile)
            prefs.edit().putBoolean("use-$privateProfile", specific).apply()
            perGame = specific
        },
        publishProfile = {
            savedPad.store(prefs, sharedProfile)
            prefs.edit().putBoolean("use-$privateProfile", false).apply()
            perGame = false
        },
        settings = settings, customize = ::saveOptions, arrange = { backAt = 0L; editor = PadEditor(savedPad) },
        dismiss = {
            if (backAt > 0 && android.os.SystemClock.elapsedRealtime() - backAt < 1600L) onExit()
            else showMenu(false)
        })
}

@Composable
private fun Shortcut(size: androidx.compose.ui.unit.Dp, icon: ImageVector, label: String, ready: Boolean, active: Boolean = false, action: () -> Unit) {
    FilledTonalIconButton(onClick = action, enabled = ready, modifier = Modifier.size(size).padding(2.dp),
        colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor =
            if (active) Color(0xff563e93) else Color(0xff24293c))) {
        Icon(icon, label, Modifier.size(size * .5f), tint = if (!ready) Color.Gray else if (active) Color(0xffcbb7ff) else Color.White)
    }
}

private val LocalPad = compositionLocalOf { PadOptions() }

internal class PadEditor(initial: PadOptions) {
    var draft by mutableStateOf(initial)
    var selected by mutableStateOf("")
    var resize: ((Float) -> Boolean)? = null
    fun place(id: String, x: Float, y: Float, size: Float = draft.layout[id]?.size ?: 1f) {
        draft = draft.copy(layout = draft.layout + (id to Placement(x, y, size)))
    }
}

private val LocalEditor = compositionLocalOf<PadEditor?> { null }

@Composable
private fun EditBar(editor: PadEditor, t: Labels, cancel: () -> Unit, save: () -> Unit) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth().height(56.dp).background(Color(0xff202535)),
        verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = cancel) { Icon(Icons.Default.Close, t.close, tint = Color.White) }
        val id = editor.selected
        if (id.isEmpty()) {
            Text(t("Fais glisser une touche", "Drag a control"), Modifier.weight(1f), color = Color.White)
        } else {
            val size = editor.draft.layout[id]?.size ?: 1f
            fun resize(step: Float) {
                if (editor.resize?.invoke((size + step).coerceIn(.7f, 1.5f)) == false) {
                    Toast.makeText(context, t("Espace insuffisant", "Not enough space"), Toast.LENGTH_SHORT).show()
                }
            }
            IconButton(onClick = { resize(-.1f) }) { Icon(Icons.Default.Remove, t("Réduire", "Shrink"), tint = Color.White) }
            val name = if (id == "D") t("Croix", "D-pad") else id
            Text("$name · ${(size * 100).roundToInt()} %", Modifier.weight(1f), color = Color(0xffffb49c),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1)
            IconButton(onClick = { resize(.1f) }) { Icon(Icons.Default.Add, t("Agrandir", "Enlarge"), tint = Color.White) }
            IconButton(onClick = {
                editor.draft = if (id == editor.draft.combo) editor.draft.copy(combo = "")
                    else editor.draft.copy(hidden = editor.draft.hidden + id)
                editor.selected = ""
                editor.resize = null
            }) { Icon(Icons.Default.VisibilityOff, t("Masquer la touche", "Hide control"), tint = Color.White) }
        }
        IconButton(onClick = save) { Icon(Icons.Default.Check, t("Valider", "Confirm"), tint = Color(0xff8be1c9)) }
    }
}

@Composable
private fun PlayerHalf(session: Playback, player: Int, vibrate: Boolean, t: Labels, modifier: Modifier) {
    Column(modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(t("Joueur", "Player") + " " + (player + 1), color = Color.White)
        Display(session, player, Modifier.weight(1f).fillMaxWidth())
        Pad(session, player, Side.BOTH, vibrate, Modifier.weight(.85f).fillMaxWidth())
    }
}

@Composable
private fun Screens(session: Playback, modifier: Modifier, stacked: Boolean = false) {
    BoxWithConstraints(modifier) {
        if (!session.ds) Display(session, 0, Modifier.fillMaxSize())
        else if (!stacked && maxWidth > maxHeight) Row(Modifier.fillMaxSize()) {
            repeat(2) { Display(session, it, Modifier.weight(1f).fillMaxHeight()) }
        } else Column(Modifier.fillMaxSize()) {
            repeat(2) { Display(session, it, Modifier.weight(1f).fillMaxWidth()) }
        }
    }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun Display(session: Playback, player: Int, modifier: Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val aspect = session.width.toFloat() / session.height
        val fit = if (maxWidth > maxHeight * aspect) Modifier.fillMaxHeight().aspectRatio(aspect, true)
            else Modifier.fillMaxWidth().aspectRatio(aspect)
        AndroidView(modifier = fit, factory = { context ->
        SurfaceView(context).apply {
            holder.setFixedSize(session.width, session.height)
            keepScreenOn = true
            holder.addCallback(object : SurfaceHolder.Callback {
                override fun surfaceCreated(holder: SurfaceHolder) { session.displays.set(player, holder) }
                override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit
                override fun surfaceDestroyed(holder: SurfaceHolder) {
                    session.displays.compareAndSet(player, holder, null)
                    if (player == 1) session.stylus = -1
                }
            })
            if (session.ds && player == 1) setOnTouchListener { view, event ->
                val scale = min(view.width / 256f, view.height / 192f)
                val x = ((event.x - (view.width - 256 * scale) / 2) / scale).toInt()
                val y = ((event.y - (view.height - 192 * scale) / 2) / scale).toInt()
                session.stylus = if (event.actionMasked == MotionEvent.ACTION_UP ||
                    event.actionMasked == MotionEvent.ACTION_CANCEL || x !in 0..255 || y !in 0..191) -1
                    else y * 256 + x
                true
            }
        }
        })
    }
}

@Composable
private fun Pad(session: Playback, player: Int, side: Side, vibrate: Boolean, modifier: Modifier) {
    val pad = LocalPad.current
    val edit = LocalEditor.current
    val skin = LocalSkin.current
    AndroidView(modifier = modifier.alpha(if (edit != null) 1f else pad.opacity), factory = { context ->
        TouchPad(context, session, player, side, vibrate)
    }, update = {
        it.vibrate = vibrate
        it.skin = skin
        it.options = pad
        it.editor = edit
    })
}
