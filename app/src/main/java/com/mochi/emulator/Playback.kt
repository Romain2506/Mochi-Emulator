package com.mochi.emulator

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.AtomicFile
import android.view.SurfaceHolder
import com.mochi.emulator.emulation.melonds.MelondsCore
import com.mochi.emulator.emulation.mgba.MgbaCore
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicIntegerArray
import java.util.concurrent.atomic.AtomicReferenceArray
import java.util.concurrent.locks.LockSupport

internal enum class Event { DELETED, PREVIEW_ERROR, EXPORTED, IMPORTED, CAPTURED, CHEATS, CHEATS_BLOCKED, WFC_BLOCKED, DISCONNECTED, STARTED, ERROR, AUDIO_ERROR, SAVED, RESTORED, SAVE_ERROR, NO_STATE }
internal sealed interface Command {
    data class Screenshot(val uri: Uri? = null) : Command
    data class Export(val uri: Uri?) : Command
    data class Import(val uri: Uri) : Command
    data class DeleteSlot(val number: Int) : Command
    data object Latest : Command
    data object ResumeAuto : Command
    data class Slot(val number: Int, val restore: Boolean) : Command
    data class SetCheats(val groups: Map<String, String>, val manual: String) : Command {
        fun lines(type: String) = cheatLines(type, (groups.values + manual).joinToString("\n").trim())
    }
}

internal class Playback(
    private val context: Context,
    val game: Cartridge,
    val peer: Cartridge?,
    private val cable: Cable?,
    private val notify: (Event) -> Unit,
) {
    companion object {
        // JNI cores have process-wide state. A subsequent launch waits for the previous release.
        private val worker = Executors.newSingleThreadExecutor()
        private const val RATE = 32768
    }

    val ds = game.type == "nds"
    val width = if (ds) 256 else if (game.linkable) 160 else 240
    val height = if (ds) 192 else if (game.linkable) 144 else 160
    val displays = AtomicReferenceArray<SurfaceHolder?>(2)
    val pads = AtomicIntegerArray(2)
    private val padParts = IntArray(6)
    fun setPad(player: Int, side: Side, mask: Int) {
        val base = player * 3
        padParts[base + side.ordinal] = mask
        pads.set(player, padParts[base] or padParts[base + 1] or padParts[base + 2])
    }
    @Volatile var stylus = -1
    @Volatile var paused = false
    @Volatile var background = false
    @Volatile var volume = 0.8f
    @Volatile var fps = 0
    @Volatile var activeCheats = Command.SetCheats(emptyMap(), "")
        private set
    @Volatile var turbo = false
    private val commands = java.util.concurrent.ArrayBlockingQueue<Command>(4)
    fun submit(cmd: Command) {
        if (cmd is Command.Slot && offline) selectSlot(cmd.number)
        if (!commands.offer(cmd)) signal(Event.SAVE_ERROR)
    }
    @Volatile private var closed = false

    private val main = Handler(Looper.getMainLooper())
    private fun signal(event: Event) { main.post { if (!closed) notify(event) } }
    private var gba: MgbaCore? = null
    private var nds: MelondsCore? = null
    private val ram = File(context.noBackupFilesDir, game.id + ".sav")
    private val ram2 = peer?.let { File(context.noBackupFilesDir, it.id + if (it.id == game.id) "-2.sav" else ".sav") }
    private val state = File(context.noBackupFilesDir, game.id + if (game.linkable) ".mgba.state" else ".state")
    private val files = MochiFiles(context)
    private val prefs = RomLibrary(context).prefs
    var activeSlot by androidx.compose.runtime.mutableIntStateOf(prefs.getInt("slot-" + game.id, 0).coerceIn(0, 3))
        private set

    fun selectSlot(number: Int) {
        require(number in 0..3)
        activeSlot = number
        prefs.edit().putInt("slot-" + game.id, number).apply()
    }
    private var imported = false
    val autoFile = File(state.parentFile, state.name + ".auto")
    @Volatile var autosave = prefs.getBoolean("autosave-" + game.id, true)
        private set
    fun enableAutosave(enabled: Boolean) {
        autosave = enabled
        prefs.edit().putBoolean("autosave-" + game.id, enabled).apply()
    }
    fun slot(number: Int): File {
        require(number in 0..3)
        return if (number == 0) state else File(state.parentFile, state.name + ".$number")
    }
    fun preview(target: File): File? {
        val file = File(target.path + ".png")
        return file.takeIf { target.isFile && it.isFile && it.lastModified() >= target.lastModified() }
    }
    private val cheatPolicy = SaveCheatPolicy(ram)
    private val wfcRequested = ds && RomLibrary(context).prefs.run { getBoolean("multiplayer", true) && getBoolean("wfc", false) && getBoolean("online-" + game.id, true) }
    val offline = peer == null && cable == null && !wfcRequested
    private val paint = Paint().apply { isFilterBitmap = false }
    private val rect = Rect()

    private fun open() {
        val assets = context.assets
        when {
            ds -> {
                val core = MelondsCore(context)
                nds = core
                val prefs = RomLibrary(context).prefs
                var identity = prefs.getInt("wifiId", 0)
                if (identity == 0) {
                    identity = java.security.SecureRandom().nextInt(0xffffff) + 1
                    prefs.edit().putInt("wifiId", identity).apply()
                }
                val online = cheatPolicy.allowsWfc(wfcRequested)
                if (wfcRequested && !online) signal(Event.WFC_BLOCKED)
                core.nativeWifi(online, context.noBackupFilesDir.path, identity)
                val profile = DsProfile.read(prefs)
                core.nativeProfile(profile.name.toByteArray(Charsets.UTF_8), profile.message.toByteArray(Charsets.UTF_8),
                    profile.month, profile.day, profile.color, profile.language)
                check(core.nativeInitialize(assets, "", ""))
                check(core.nativeLoadGame(game.file.absolutePath))
                read(ram)?.let { check(core.nativeLoadRam(it)) }
                core.nativeStart()
            }
            else -> {
                val core = MgbaCore(context)
                gba = core
                check(core.nativeInitialize(assets))
                val console = when (game.type) {
                    "gb" -> MgbaCore.CONSOLE_GB
                    "gbc" -> MgbaCore.CONSOLE_GBC
                    else -> MgbaCore.CONSOLE_GBA
                }
                check(core.nativeLoadGameFromBytes(game.file.readBytes(), game.file.name, console))
                if (peer != null) {
                    check(game.linkable && peer.linkable)
                    check(core.nativeLink(peer.file.readBytes(), read(requireNotNull(ram2))))
                }
                read(ram)?.let { existing ->
                    if (game.linkable) {
                        val original = File(ram.parentFile, ram.name + ".before-mgba")
                        if (!original.exists()) write(original, existing)
                    }
                    check(core.nativeLoadRam(existing))
                }
                core.nativeStart()
            }
        }
    }

    private fun read(file: File): ByteArray? = try {
        AtomicFile(file).readFully()
    } catch (_: java.io.FileNotFoundException) { null }

    private fun write(file: File, bytes: ByteArray?) {
        if (bytes == null || bytes.isEmpty()) return
        val target = AtomicFile(file)
        val out = target.startWrite()
        try {
            out.write(bytes)
            target.finishWrite(out)
        } catch (e: IOException) {
            target.failWrite(out)
            throw e
        }
    }

    private fun battery() = gba?.nativeSaveRam() ?: nds?.nativeSaveRam()

    private fun flushRam() {
        if (imported) return
        try {
            write(ram, battery())
            files.mirror(game, ram)
            if (ram2 != null && peer != null) {
                write(ram2, gba?.nativePeerSave())
                files.mirror(peer, ram2)
            }
        } catch (_: IOException) { signal(Event.SAVE_ERROR) }
    }

    private fun processCommand(first: Bitmap, other: Bitmap?) {
        val next = commands.poll() ?: return
        try {
            when (next) {
                is Command.Export -> {
                    check(offline)
                    val data = requireNotNull(battery() ?: read(ram))
                    require(data.isNotEmpty())
                    val dest = next.uri ?: files.create(game, false)
                    requireNotNull(context.contentResolver.openOutputStream(dest)).use { it.write(data) }
                    signal(Event.EXPORTED)
                }
                is Command.Import -> {
                    check(offline)
                    val data = context.readDocument(next.uri, 16 * 1024 * 1024)
                    val previous = battery() ?: read(ram)
                    require(validBattery(game.type, data.size, previous?.size))
                    if (previous != null) write(File(ram.parentFile, ram.name + ".bak-" + System.currentTimeMillis()), previous)
                    // An external save has no verifiable cheat history.
                    if (ds) cheatPolicy.authorizeCheats(true, true)
                    write(ram, data)
                    files.mirror(game, ram)
                    imported = true
                    signal(Event.IMPORTED)
                }
                is Command.Screenshot -> {
                    val picture = if (other == null) first else {
                        val combined = Bitmap.createBitmap(width, height * 2, Bitmap.Config.ARGB_8888)
                        android.graphics.Canvas(combined).apply {
                            drawBitmap(first, 0f, 0f, null)
                            drawBitmap(other, 0f, height.toFloat() / 2f, null)
                        }
                        combined
                    }
                    val result = context.contentResolver.openOutputStream(next.uri ?: files.create(game, true))?.use {
                        picture.compress(Bitmap.CompressFormat.PNG, 100, it)
                    }
                    signal(if (result == true) Event.CAPTURED else Event.SAVE_ERROR)
                }
                is Command.SetCheats -> {
                    val validated = next.lines(game.type)
                    if (validated == null || !cheatPolicy.authorizeCheats(offline, validated.isNotEmpty())) {
                        signal(Event.CHEATS_BLOCKED)
                        return
                    }
                    val codes = (if (ds) requireNotNull(dsInstructions(validated)) else validated).toTypedArray()
                    val descriptions = Array(codes.size) { "" }
                    val enabled = BooleanArray(codes.size) { true }
                    gba?.nativeSetCheats(codes, descriptions, IntArray(codes.size), enabled)
                    nds?.nativeSetCheats(codes, descriptions, enabled)
                    activeCheats = next
                    signal(Event.CHEATS)
                }
                is Command.DeleteSlot -> {
                    check(offline)
                    val target = slot(next.number)
                    val png = File(target.path + ".png")
                    check(target.isFile && target.delete())
                    files.mirror(game, target, remove = true)
                    files.mirror(game, png, remove = true)
                    check(!png.exists() || png.delete())
                    signal(Event.DELETED)
                }
                Command.Latest -> {
                    check(offline)
                    val target = latestSnapshot((0..3).map(::slot) + autoFile)
                    if (target == null) signal(Event.NO_STATE) else restoreState(target)
                }
                Command.ResumeAuto -> if (offline) restoreState(autoFile) else signal(Event.SAVE_ERROR)
                is Command.Slot -> {
                    if (!offline) { signal(Event.SAVE_ERROR); return }
                    val target = slot(next.number)
                    if (next.restore) restoreState(target) else saveState(target, first)
                }
            }
        } catch (_: IOException) { signal(Event.SAVE_ERROR) }
        catch (_: RuntimeException) { signal(Event.SAVE_ERROR) }
    }

    private fun saveState(target: File, upper: Bitmap, silent: Boolean = false) {
        val bytes = gba?.nativeSaveState(0) ?: nds?.nativeSaveState(0)
        if (bytes == null || bytes.isEmpty()) signal(Event.SAVE_ERROR)
        else {
            write(target, bytes)
            files.mirror(game, target)
            // The first framebuffer is the upper DS screen. Keep the two screens separate.
            try {
                val png = java.io.ByteArrayOutputStream()
                if (upper.compress(Bitmap.CompressFormat.PNG, 100, png)) {
                    val image = File(target.path + ".png")
                    write(image, png.toByteArray())
                    files.mirror(game, image)
                }
            } catch (_: IOException) {
                signal(Event.PREVIEW_ERROR)
                return
            }
            if (!silent) signal(Event.SAVED)
        }
    }

    private fun restoreState(target: File) {
        val bytes = read(target)
        val ok = bytes != null && (gba?.nativeLoadState(0, bytes)
            ?: nds?.nativeLoadState(0, bytes)) == true
        signal(if (ok) Event.RESTORED else Event.NO_STATE)
    }

    private fun audioTrack(): AudioTrack? {
        return try {
            val size = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
            check(size > 0)
            AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                .setBufferSizeInBytes(maxOf(size, 8192)).build()
        } catch (_: RuntimeException) { signal(Event.AUDIO_ERROR); null }
    }

    private fun draw(index: Int, bitmap: Bitmap): Boolean {
        val holder = displays.get(index) ?: return false
        if (!holder.surface.isValid) return false
        val canvas = holder.lockCanvas() ?: return false
        try {
            canvas.drawColor(Color.BLACK)
            val scale = minOf(canvas.width.toFloat() / width, canvas.height.toFloat() / height)
            val x = (canvas.width - (width * scale).toInt()) / 2
            val y = (canvas.height - (height * scale).toInt()) / 2
            rect.set(x, y, canvas.width - x, canvas.height - y)
            canvas.drawBitmap(bitmap, null, rect, paint)
        } finally { holder.unlockCanvasAndPost(canvas) }
        return true
    }

    private fun play() {
        val format = Bitmap.Config.ARGB_8888
        val first = Bitmap.createBitmap(width, height, format)
        val other = if (peer != null || ds) Bitmap.createBitmap(width, height, format) else null
        val pixels = ByteBuffer.allocateDirect(width * height * 4)
        val lower = if (other != null) ByteBuffer.allocateDirect(width * height * 4) else pixels
        val sound = ByteBuffer.allocateDirect(4096).order(ByteOrder.nativeOrder())
        var track = audioTrack()
        var lastVolume = -1f
        var waiting = false
        var started = false
        var frames = 0
        var skipNext = false
        var last = System.nanoTime()
        var deadline = last
        var savedAt = last
        val prefs = RomLibrary(context).prefs
        var startedAt = 0L
        fun recordTime(now: Long) {
            if (startedAt == 0L) return
            val elapsed = (now - startedAt) / 1_000_000L
            val key = "time-" + game.id
            if (elapsed > 0 && prefs.getBoolean("trackTime", true)) prefs.edit().putLong(key, prefs.getLong(key, 0) + elapsed).apply()
            startedAt = 0L
        }
        var played = 0L
        var interacted = false
        var dirty = false
        fun checkpoint() {
            if (!offline || !autosave || imported || !dirty || !interacted) return
            try {
                saveState(autoFile, first, silent = true)
            } catch (_: IOException) { signal(Event.SAVE_ERROR) }
            dirty = false
            played = 0
        }
        try {
            while (!closed) {
                if (cable != null && !cable.connected) { signal(Event.DISCONNECTED); break }
                processCommand(first, other)
                if (imported) break
                if (background) checkpoint()
                if (paused || background || displays.get(0) == null) {
                    recordTime(System.nanoTime())
                    if (!waiting) {
                        track?.pause()
                        track?.flush()
                        flushRam()
                        waiting = true
                    }
                    LockSupport.parkNanos(20_000_000L)
                    deadline = System.nanoTime()
                    last = deadline
                    frames = 0
                    skipNext = false
                    continue
                }
                if (waiting || lastVolume < 0f) track?.play()
                waiting = false
                if (lastVolume != volume) { lastVolume = volume; track?.setVolume(lastVolume) }

                pixels.clear()
                lower.clear()
                sound.clear()
                val keys = pads.get(0)
                if (keys != 0 || stylus >= 0) interacted = true
                val count = if (cable != null) {
                    requireNotNull(gba).nativeCableStep(pixels, sound, keys, cable, cable.host)
                } else if (peer != null) {
                    requireNotNull(gba).nativePairStep(pixels, lower, sound, keys, pads.get(1))
                } else gba?.nativeStep(pixels, sound, keys)
                    ?: requireNotNull(nds).run {
                        val pen = stylus
                        nativeSetInput(0, keys, pen and 255, pen shr 8, if (pen < 0) 0 else 255)
                        nativeGetFrames(pixels, lower, width, height)
                        nativeAudio(sound)
                    }
                check(count in 0..1024)
                val fast = turbo
                if (!fast || !skipNext) {
                    first.copyPixelsFromBuffer(pixels)
                    if (draw(0, first)) frames++
                    if (other != null) {
                        other.copyPixelsFromBuffer(lower)
                        draw(1, other)
                    }
                }
                if (count > 0 && track != null) {
                    val samples = if (fast) count / 2 else count
                    if (fast) for (i in 0 until samples) sound.putInt(i * 4, sound.getInt(i * 8))
                    val written = track.write(sound, samples * 4, AudioTrack.WRITE_BLOCKING)
                    if (written < 0) { track.release(); track = null; signal(Event.AUDIO_ERROR) }
                }
                if (!started) {
                    started = true
                    signal(Event.STARTED)
                }
                val now = System.nanoTime()
                if (startedAt == 0L) startedAt = now
                if (now - startedAt >= 15_000_000_000L) {
                    recordTime(now)
                    startedAt = now
                }
                skipNext = fast && !skipNext
                if (now - last >= 1_000_000_000L) {
                    fps = (frames * 1_000_000_000L / (now - last)).toInt()
                    frames = 0
                    last = now
                }
                if (now - savedAt >= 15_000_000_000L) { flushRam(); savedAt = now }
                val period = if (ds) 16_715_000L else 16_742_706L
                dirty = true
                played += if (fast) period / 2 else period
                if (played >= 120_000_000_000L) checkpoint()
                deadline = maxOf(now - period, deadline + if (fast) period / 2 else period)
                LockSupport.parkNanos(deadline - System.nanoTime())
            }
        } finally {
            recordTime(System.nanoTime())
            track?.release()
            flushRam()
            if (closed) checkpoint()
        }
    }

    fun launch() = worker.execute {
        if (closed) return@execute
        try {
            open()
            play()
        } catch (_: Exception) {
            signal(Event.ERROR)
        } catch (_: LinkageError) {
            signal(Event.ERROR)
        } finally {
            cable?.close()
            try {
                gba?.nativeRelease()
                nds?.nativeRelease()
            } catch (_: LinkageError) { signal(Event.ERROR) }
        }
    }

    fun clearInput() { padParts.fill(0); pads.set(0, 0); pads.set(1, 0); stylus = -1 }
    fun close() { closed = true; cable?.close(); clearInput() }
}
