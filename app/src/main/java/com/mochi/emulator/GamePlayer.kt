package com.mochi.emulator

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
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
import kotlin.math.min

@Composable
internal fun GamePlayer(game: Cartridge, peer: Cartridge?, t: Labels, volume: Float, vibrate: Boolean,
    showFps: Boolean, cable: Cable?, onDisconnect: () -> Unit, onStarted: () -> Unit, onFailure: () -> Unit, onExit: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var paused by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(volume == 0f) }
    var ready by remember { mutableStateOf(false) }
    var fps by remember { mutableIntStateOf(0) }
    val session = remember {
        Playback(context.applicationContext, game, peer, cable) { event ->
            val message = when (event) {
                Event.CAPTURED -> t("Capture enregistrée", "Screenshot saved")
                Event.CHEATS -> t("Codes mis à jour", "Cheats updated")
                Event.CHEATS_BLOCKED -> t("Codes de triche refusés : mode en ligne ou code invalide.", "Cheats blocked: online session or invalid code.")
                Event.WFC_BLOCKED -> t("Wiimmfi désactivé pour cette sauvegarde : historique de triche détecté ou inaccessible. Jeu hors ligne.", "Wiimmfi disabled for this save: cheat history detected or unavailable. Playing offline.")
                Event.STARTED -> { ready = true; onStarted(); null }
                Event.DISCONNECTED -> { onDisconnect(); null }
                Event.ERROR -> { onFailure(); null }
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
    val prefs = remember { RomLibrary(context.applicationContext).prefs }
    var pad by remember { mutableStateOf(PadOptions.read(prefs, game.type)) }
    val padScale = pad.size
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
    BackHandler { if (ready) showMenu(!menu) else onExit() }

    fun capture() { screenshot.launch("Mochi-" + System.currentTimeMillis() + ".png") }
    fun turbo(active: Boolean) { speed = active; session.turbo = active }

    CompositionLocalProvider(LocalPad provides pad) {
        Column(Modifier.fillMaxSize().background(Color(0xff10121b))) {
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
                    else -> Column(Modifier.fillMaxSize()) {
                        Screens(session, Modifier.weight(1f).fillMaxWidth())
                        Pad(session, 0, Side.BOTH, vibrate, Modifier.fillMaxWidth().height(controlsHeight))
                    }
                }
                if (showFps || speed) {
                    Row(Modifier.align(Alignment.TopCenter).background(Color(0xaa10121b)).padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (showFps) Text("$fps FPS", color = Color.White)
                        if (speed) Text("×2", color = Color(0xffd0bcff))
                    }
                }
                if (!ready || paused) {
                    Box(Modifier.fillMaxSize().background(Color(0xb010121b)), contentAlignment = Alignment.Center) {
                        if (!ready) CircularProgressIndicator()
                        else Button(onClick = { togglePause() }) { Text(t("Reprendre", "Resume")) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
                    if (offline && pad.fast) Shortcut(Icons.Default.FastForward, t("Vitesse ×2", "Double speed"), ready, speed) { turbo(!speed) }
                    if (pad.capture) Shortcut(Icons.Default.PhotoCamera, t("Capture", "Screenshot"), ready) { capture() }
                }
                FilledTonalButton(enabled = ready, onClick = { showMenu(true) }) {
                    Icon(Icons.Default.Menu, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Menu")
                }
                Row(Modifier.weight(1f)) {
                    if (offline && pad.save) Shortcut(Icons.Default.Save, t("Sauver", "Save"), ready) { session.submit(Command.SAVE) }
                    if (pad.pause) Shortcut(if (paused) Icons.Default.PlayArrow else Icons.Default.Pause,
                        if (paused) t("Reprendre", "Resume") else "Pause", ready) { togglePause() }
                }
            }
        }
    }

    if (menu) PlayerMenu(t, session, offline, paused, level, muted, speed, pad,
        close = { showMenu(false) }, pause = { togglePause() }, quit = onExit,
        capture = ::capture,
        volume = { value, mute ->
            level = value
            muted = mute
            session.volume = if (mute) 0f else value
        },
        turbo = ::turbo,
        customize = { pad = it; it.store(prefs, game.type) })
}

@Composable
private fun Shortcut(icon: ImageVector, label: String, ready: Boolean, active: Boolean = false, action: () -> Unit) {
    IconButton(onClick = action, enabled = ready) {
        Icon(icon, label, tint = if (!ready) Color.Gray else if (active) Color(0xffcbb7ff) else Color.White)
    }
}

private val LocalPad = compositionLocalOf { PadOptions() }

@Composable
private fun PlayerHalf(session: Playback, player: Int, vibrate: Boolean, t: Labels, modifier: Modifier) {
    Column(modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(t("Joueur", "Player") + " " + (player + 1), color = Color.White)
        Display(session, player, Modifier.weight(1f).fillMaxWidth())
        Pad(session, player, Side.BOTH, vibrate, Modifier.weight(.85f).fillMaxWidth())
    }
}

@Composable
private fun Screens(session: Playback, modifier: Modifier) {
    BoxWithConstraints(modifier) {
        if (!session.ds) Display(session, 0, Modifier.fillMaxSize())
        else if (maxWidth > maxHeight) Row(Modifier.fillMaxSize()) {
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
    AndroidView(modifier = modifier.alpha(pad.opacity), factory = { context ->
        TouchPad(context, session, player, side, vibrate)
    }, update = { it.options = pad })
}

private class TouchPad(context: Context, val session: Playback, val player: Int, val side: Side,
    val vibrate: Boolean) : View(context) {
    private data class Key(val label: String, val mask: Int, val x: Float, val y: Float, val r: Float)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true }
    private val keys = ArrayList<Key>()
    private var held = 0

    var options = PadOptions()
        set(value) {
            if (value == field) return
            field = value
            layoutKeys(width, height)
            invalidate()
        }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = layoutKeys(w, h)

    private fun layoutKeys(w: Int, h: Int) {
        keys.clear()
        if (w == 0 || h == 0) return
        val span = if (side == Side.BOTH) w / 2f else w.toFloat()
        val spread = min(span / 8.3f, h / 10.1f)
        val r = spread * options.size
        val cy = h * .61f
        val gap = spread * 2.65f
        val top = h * .15f
        fun add(text: String, mask: Int, x: Float, y: Float, radius: Float = r) {
            val swap = options.swap && (mask == 1 || mask == 2)
            val label = if (!swap) text else if (mask == 1) "B" else "A"
            keys.add(Key(label, if (swap) 3 - mask else mask, x, y, radius))
        }
        if (side != Side.RIGHT) {
            val x = span * .49f
            add("▲", 64, x, cy - gap)
            add("▼", 128, x, cy + gap)
            add("◀", 32, x - gap, cy)
            add("▶", 16, x + gap, cy)
            if (!session.game.linkable) add("L", 512, span * .18f, top)
            add("SELECT", 4, span * .68f, top, r * .88f)
        }
        if (side != Side.LEFT) {
            val x = w - span * .49f
            if (session.ds) {
                add("X", 1024, x, cy - gap)
                add("Y", 2048, x - gap, cy)
                add("B", 2, x, cy + gap)
                add("A", 1, x + gap, cy)
            } else {
                add("B", 2, x - 1.65f * spread, cy + .85f * spread, 1.44f * r)
                add("A", 1, x + 1.65f * spread, cy - .85f * spread, 1.44f * r)
            }
            if (!session.game.linkable) add("R", 256, w - span * .18f, top)
            add("START", 8, w - span * .68f, top, r * .88f)
        }
    }

    override fun onDraw(canvas: Canvas) {
        for (k in keys) {
            val small = k.label.length > 1
            paint.color = when {
                held and k.mask != 0 -> 0xffcbb7ff.toInt()
                k.mask <= 2 -> if (options.peach) 0xffb84a40.toInt() else 0xff7453c8.toInt()
                else -> 0xff30364b.toInt()
            }
            val rx = if (small) k.r * 2.2f else k.r
            canvas.drawRoundRect(k.x-rx, k.y-k.r, k.x+rx, k.y+k.r, k.r, k.r, paint)
            paint.color = if (held and k.mask != 0) 0xff161327.toInt() else android.graphics.Color.WHITE
            paint.textSize = k.r * if (small) .64f else .93f
            canvas.drawText(k.label, k.x, k.y - (paint.ascent() + paint.descent()) / 2, paint)
        }
    }

    private fun update(mask: Int) {
        if (held == mask) return
        if (mask and held.inv() != 0 && vibrate) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        val old = held
        held = mask
        val pads = session.pads
        while (true) {
            val current = pads.get(player)
            if (pads.compareAndSet(player, current, (current and old.inv()) or mask)) break
        }
        invalidate()
    }

    override fun onDetachedFromWindow() { update(0); super.onDetachedFromWindow() }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        var mask = 0
        if (event.actionMasked != MotionEvent.ACTION_CANCEL && event.actionMasked != MotionEvent.ACTION_UP) {
            for (i in 0 until event.pointerCount) {
                if (event.actionMasked == MotionEvent.ACTION_POINTER_UP && event.actionIndex == i) continue
                for (k in keys) {
                    val dx = (event.getX(i) - k.x) / if (k.label.length > 1) 2.2f else 1f
                    val dy = event.getY(i) - k.y
                    val range = if (k.mask in 16..128) 3.8f else 1.18f
                    if (dx * dx + dy * dy <= k.r * k.r * range) mask = mask or k.mask
                }
            }
        }
        update(mask)
        return true
    }
}
