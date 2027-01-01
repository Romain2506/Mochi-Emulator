package com.mochi.emulator

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.core.content.FileProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider

import com.mochi.emulator.emulation.mgba.MgbaCore
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer

class CartridgeTest {
    @get:Rule val ui = createEmptyComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private fun snapshot(name: String) {
        ui.waitForIdle()
        val automation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
        // Compose may already have the new bounds while Android still animates rotation or the IME.
        automation.waitForIdle(500, 5000)
        val bitmap = checkNotNull(automation.takeScreenshot())
        try {
            File(context.cacheDir, "$name.png").outputStream().use {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
        } finally {
            bitmap.recycle()
        }
    }
    private val screen = ByteBuffer.allocateDirect(240 * 160 * 4)
    private val audio = ByteBuffer.allocateDirect(4096)

    @Test fun coversAndControllerAssets() {
        val rows = context.assets.open("gba-covers.txt").bufferedReader().use { it.readLines() }
        val paths = rows.associate { it.substringBefore(' ') to it.substringAfter(' ') }
        assertEquals(rows.size, paths.size)
        assertTrue(paths.size > 2000)
        assertTrue(paths.all { (code, path) ->
            code.matches(Regex("[A-Z0-9]{4}")) && path.isNotBlank() && path.none { it in "/?#\\" }
        })
        assertEquals("Pokemon%20-%20Version%20Emeraude%20%28France%29", paths["BPEF"])
        assertTrue(paths.getValue("BPEE").contains("Emerald"))
        assertEquals(40, skins.distinctBy { it.name }.size)
        for (skin in skins) assertEquals(skin, parseSkin(skin.json(),null))
    }

    // Original diagnostic program. Set a test tone and map button A to the background shade.
    private fun cartridge(serial: Int = 0): ByteArray {
        val rom = ByteArray(32768)
        var pc = 0x100
        fun emit(vararg bytes: Int) { bytes.forEach { rom[pc++] = it.toByte() } }
        fun out(port: Int, value: Int) = emit(0x3e, value, 0xe0, port)
        emit(0xc3, 0x50, 1)
        byteArrayOf(0xce.toByte(), 0xed.toByte(), 0x66, 0x66).copyInto(rom, 0x104)
        rom[0x14d] = -25
        pc = 0x150
        emit(0xf3)
        out(0x40, 0x91)
        out(0x47, 0)
        if (serial != 0) {
            val master = serial == 1
            out(1, if (master) 0x36 else 0x42)
            if (master) emit(6, 255, 5, 0x20, 0xfd)
            out(2, if (master) 0x81 else 0x80)
            emit(0xf0, 2, 0xe6, 128, 0x20, 0xfa, 0xf0, 1, 0xfe, if (master) 0x42 else 0x36)
            emit(0x20, 0xfe)
            out(0x47, 255)
            emit(0x18, 0xfe)
        } else {
            out(0x26, 128)
            out(0x24, 0x77)
            out(0x25, 0x11)
            out(0x11, 128)
            out(0x12, 0xf0)
            out(0x13, 0)
            out(0x14, 0x84)
            out(0, 0x10)
            emit(0xf0, 0, 0xe6, 1, 0x28, 3, 0xaf, 0x18, 2, 0x3e, 255, 0xe0, 0x47, 0x18, 0xf1)
        }
        return rom
    }

    @Test fun videoSoundButtonsAndCable() {
        val core = MgbaCore(context)
        fun advance(keys: Int): Short {
            repeat(8) { assertTrue(core.nativeStep(screen, audio, keys) > 0) }
            return screen.getShort(23040)
        }
        var pressed: Short
        try {
            assertTrue(core.nativeInitialize(context.assets))
            assertTrue(core.nativeLoadGameFromBytes(cartridge(), "Probe.gb", MgbaCore.CONSOLE_GB))
            core.nativeStart()
            val idle = advance(0)
            assertTrue((0 until 450).any { audio.getShort(it * 4) != audio.getShort(0) })
            pressed = advance(1)
            assertNotEquals(idle, pressed)
            assertEquals(idle, advance(0))
        } finally { core.nativeRelease() }
        try {
            assertTrue(core.nativeInitialize(context.assets))
            assertTrue(core.nativeLoadGameFromBytes(cartridge(1), "First.gb", MgbaCore.CONSOLE_GB))
            assertTrue(core.nativeLink(cartridge(2), null))
            core.nativeStart()
            val lower = ByteBuffer.allocateDirect(screen.capacity())
            repeat(8) { assertTrue(core.nativePairStep(screen, lower, audio, 0, 0) > 0) }
            assertEquals("master received reply", pressed, screen.getShort(23040))
            assertEquals("peer received reply", pressed, lower.getShort(23040))
        } finally { core.nativeRelease() }
    }

    @Test fun dsWifiLifecycle() {
        val ds = com.mochi.emulator.emulation.melonds.MelondsCore(context)
        for (online in listOf(false, true)) {
            ds.nativeWifi(online, context.noBackupFilesDir.path, 4567)
            try {
                assertTrue(ds.nativeInitialize(context.assets, "", ""))
                val rom = ByteBuffer.allocate(65536).order(java.nio.ByteOrder.LITTLE_ENDIAN)
                for (i in 0..1) {
                    val header = 0x20 + i * 16
                    val offset = 0x200 + i * 0x200
                    val ram = if (i == 0) 0x02000000 else 0x03800000
                    rom.putInt(header, offset)
                    rom.putInt(header + 4, ram)
                    rom.putInt(header + 8, ram)
                    rom.putInt(header + 12, 4)
                    rom.putInt(offset, 0xeafffffe.toInt())
                }
                RomFormat.validate("nds", rom.array(), 65536)
                assertTrue(ds.nativeLoadGameFromBytes(rom.array(), "Probe.nds"))
                ds.nativeStart()
                val upper = ByteBuffer.allocateDirect(256 * 192 * 4)
                val lower = ByteBuffer.allocateDirect(upper.capacity())
                repeat(3) {
                    ds.nativeGetFrames(upper, lower, 256, 192)
                    assertTrue(ds.nativeAudio(audio) in 0..1024)
                }
                if (!online) {
                    val state = requireNotNull(ds.nativeSaveState(0))
                    assertTrue(state.size > 1024)
                    assertTrue(ds.nativeLoadState(0, state))
                    ds.nativeGetFrames(upper, lower, 256, 192)
                }
            } finally { ds.nativeRelease() }
        }
    }

    @Test fun encryptedCableAndGbaSerialPort() {
        val executor = java.util.concurrent.Executors.newSingleThreadExecutor()
        val offer = java.util.concurrent.ArrayBlockingQueue<String>(1)
        val server = Connection()
        val client = Connection()
        val gba = MgbaCore(context)
        try {
            val listener = executor.submit<Cable> { server.direct(true, "", null) { offer.add(it) } }
            val code = requireNotNull(offer.poll(15, java.util.concurrent.TimeUnit.SECONDS))
            val guest = try {
                client.direct(true, "127.0.0.1", code) { error("Unexpected invitation") }
            } catch (e: Exception) {
                if (listener.isDone) listener.get()
                throw e
            }
            val host = listener.get(10, java.util.concurrent.TimeUnit.SECONDS)
            fun respond(value: Int) = executor.submit<Int> {
                var received = -1
                while (received < 0 && guest.connected && !Thread.currentThread().isInterrupted) {
                    received = guest.answer(value)
                    if (received < 0) Thread.sleep(1)
                }
                received
            }
            val reply = respond(0xaa55)
            assertEquals(0xaa55, host.exchange(0x55aa))
            assertEquals(0x55aa, reply.get(3, java.util.concurrent.TimeUnit.SECONDS))

            // ARM code selects SIO multiplayer, writes 0x37 to SIOMLT_SEND and starts a transfer.
            val rom = ByteBuffer.allocate(32768).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            rom.putInt(0, 0xea00002e.toInt())
            rom.put(0xb2, 0x96.toByte())
            rom.put(0xbd, (-0x19 - 0x96).toByte())
            rom.position(0xc0)
            for (op in longArrayOf(
                0xe3a00301, 0xe2800c01, // r0 = 0x04000100
                0xe3a01000, 0xe1c013b4, // RCNT = 0
                0xe3a01a02, 0xe1c012b8, // SIOCNT = 0x2000
                0xe3a01037, 0xe1c012ba, // SIOMLT_SEND = 0x37
                0xe3a01a02, 0xe3811080, 0xe1c012b8, 0xeafffffe
            )) rom.putInt(op.toInt())
            assertTrue(gba.nativeInitialize(context.assets))
            assertTrue(gba.nativeLoadGameFromBytes(rom.array(), "Serial.gba", 0))
            gba.nativeStart()
            val second = respond(0x42)
            repeat(8) { assertTrue(gba.nativeCableStep(screen, audio, 0, host, true) >= 0) }
            assertEquals(0x37, second.get(3, java.util.concurrent.TimeUnit.SECONDS))
            guest.close()
            assertEquals(-1, host.exchange(1))
        } finally {
            client.close()
            server.close()
            gba.nativeRelease()
            executor.shutdownNow()
        }
    }

    @Test fun gbAndColorStateAndBattery() {
        for (type in listOf(MgbaCore.CONSOLE_GB, MgbaCore.CONSOLE_GBC)) {
            val core = MgbaCore(context)
            val rom = cartridge()
            if (type == MgbaCore.CONSOLE_GBC) rom[0x143] = 0x80.toByte()
            rom[0x147] = 3
            rom[0x149] = 2
            rom[0x14d] = (0x134..0x14c).fold(0) { n, i -> n - rom[i] - 1 }.toByte()
            try {
                assertTrue(core.nativeInitialize(context.assets))
                assertTrue(core.nativeLoadGameFromBytes(rom, "Probe.gb", type))
                core.nativeStart()
                repeat(6) { assertTrue(core.nativeStep(screen, audio, 0) >= 0) }
                assertTrue(core.nativeStep(screen, audio, 1) > 0)
                val state = requireNotNull(core.nativeSaveState(0))
                assertTrue(core.nativeLoadState(0, state))
                val battery = requireNotNull(core.nativeSaveRam())
                battery[0] = 37
                assertTrue(core.nativeLoadRam(battery))
                assertArrayEquals(battery, core.nativeSaveRam())
            } finally { core.nativeRelease() }
        }
    }

    @Test fun advanceFrames() {
        val gba = MgbaCore(context)
        val rom = ByteArray(32768)
        rom[0] = 0x2e
        rom[3] = 0xea.toByte()
        rom[0xb2] = 0x96.toByte()
        rom[0xbd] = (-0x19 - 0x96).toByte()
        byteArrayOf(-2, -1, -1, -22).copyInto(rom, 0xc0)
        try {
            assertTrue(gba.nativeInitialize(context.assets))
            assertTrue(gba.nativeLoadGameFromBytes(rom, "Probe.gba", 0))
            gba.nativeStart()
            repeat(6) { assertTrue(gba.nativeStep(screen, audio, 0) >= 0) }
            assertTrue(gba.nativeStep(screen, audio, 0) > 0)
        } finally { gba.nativeRelease() }
    }

    @Test fun browseOfflineAndPickTheme() {
        val prefs = RomLibrary(context).prefs
        val original = prefs.getBoolean("denseGrid", false)
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                ui.onNodeWithText("Catalogue").assertDoesNotExist()
                ui.onNodeWithText("Importer").assertExists()
                ui.onNodeWithText("Paramètres").performClick()
                snapshot("settings")
                ui.onNodeWithText("Bibliothèque").performScrollTo().performClick()
                ui.onNodeWithText("Grille compacte").performScrollTo().performClick()
                ui.waitUntil(5000) { prefs.getBoolean("denseGrid", false) != original }
                ui.onNodeWithContentDescription("Retour").performClick()
                ui.onNodeWithText("Menu en jeu").performScrollTo().performClick()
                ui.onNodeWithText("Aperçus des sauvegardes").assertExists()
                ui.onNodeWithContentDescription("Retour").performClick()
                ui.onNodeWithText("Thèmes").performClick()
                ui.onNodeWithText("Mes thèmes").assertExists()
                ui.onNodeWithContentDescription("Créer une variante").performClick()
                ui.onNodeWithText("Touches carrées").performScrollTo().performClick()
                ui.onNodeWithText("Créer").assertExists()
                ui.onNodeWithText("Fermer").performClick()
            }
        } finally { prefs.edit().putBoolean("denseGrid",original).apply() }
    }

    @Test fun removesOnlyPrivateCopy() {
        val library = RomLibrary(context)
        val file = File(context.cacheDir, "captures/Removal.gb")
        file.parentFile!!.mkdirs()
        file.writeBytes(cartridge().apply { this[0x7000] = 77 })
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        val id = library.import(uri)
        val game = library.list().single { it.id == id }
        val battery = File(context.noBackupFilesDir, "$id.sav")
        val fixture = byteArrayOf(7, 9)
        assertTrue(battery.createNewFile())
        try {
            battery.writeBytes(fixture)
            assertTrue(library.removeCopy(game))
            assertTrue(file.exists())
            assertFalse(game.file.exists())
            assertEquals(id, library.import(uri))
            assertArrayEquals(fixture, battery.readBytes())
            assertTrue(library.removeCopy(game))
        } finally { battery.delete() }
    }

    @Test fun libraryAndControls() {
        val file = File(context.cacheDir, "captures/Probe.gb")
        file.parentFile!!.mkdirs()
        file.writeBytes(cartridge())
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        val library = RomLibrary(context)
        library.prefs.edit().putBoolean("autoCovers", false).apply()
        repeat(2) { library.import(uri) }
        assertEquals(1, library.list().count { it.title == "Probe" })
        fun tap(name: String) = ui.onNodeWithContentDescription(name).performClick()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            ui.onNodeWithText("Mes jeux").performClick()
            ui.onNodeWithContentDescription("Importer un dossier").performClick()
            ui.onNodeWithText("Choisir").assertExists()
            ui.onNodeWithText("Fermer").performClick()
            tap("Paramètres")
            ui.onNodeWithText("Général").performClick()
            ui.onNodeWithText("English").performClick()
            ui.onNodeWithContentDescription("Back").assertExists()
            ui.onNodeWithText("Français").performClick()
            tap("Retour")
            ui.onNodeWithText("Jeux").performClick()
            tap("Rechercher")
            ui.onNode(hasSetTextAction()).performTextInput("absent")
            ui.onNodeWithText("Probe").assertDoesNotExist()
            ui.onNode(hasSetTextAction()).performTextReplacement("pro")
            ui.onNodeWithText("Probe").performClick()
            ui.waitUntil(15000) {
                ui.onAllNodes(hasText("Menu") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
            }
            ui.onNodeWithText("Menu").performClick()
            ui.onNodeWithText("Probe").assertExists()
            ui.onNodeWithText("Sauvegarde rapide").assertExists()
            snapshot("menu-portrait")
            val landscape = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            scenario.onActivity { it.requestedOrientation = landscape }
            ui.waitUntil(10000) {
                val save = ui.onAllNodesWithText("Sauvegarde rapide").fetchSemanticsNodes().singleOrNull()
                val multiplayer = ui.onAllNodesWithText("Multijoueur").fetchSemanticsNodes().singleOrNull()
                save != null && multiplayer != null && save.boundsInRoot.right < multiplayer.boundsInRoot.left
            }
            snapshot("menu-landscape")
            scenario.onActivity { it.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
            ui.onNodeWithText("Multijoueur").performScrollTo().performClick()
            ui.onNodeWithText("Activer pour cette ROM").assertIsOn().performClick()
            ui.onNodeWithText("Activer pour cette ROM").assertIsOff().performClick()
            ui.onNodeWithText("Fermer").performClick()
            ui.onNodeWithText("Modifier les commandes").performScrollTo().performClick()
            ui.onNodeWithText("Taille des commandes", substring = true).assertExists()
            ui.onNodeWithText("Cette ROM").performScrollTo().performClick()
            ui.onNodeWithText("Touches visibles · 5/5").performScrollTo().performClick()
            ui.onNodeWithText("A").performScrollTo().performClick()
            ui.onNodeWithText("Touches visibles · 4/5").assertExists()
            ui.onNodeWithText("Tous · GB").performScrollTo().performClick()
            ui.onNodeWithText("Touches visibles · 5/5").assertExists()
            ui.onNodeWithText("Cette ROM").performScrollTo().performClick()
            ui.onNodeWithText("Touches visibles · 4/5").assertExists()
            ui.onNodeWithText("Tout réafficher").performScrollTo().performClick()
            ui.onNodeWithText("Touches visibles · 5/5").assertExists()
            ui.onNodeWithText("Tous · GB").performScrollTo().performClick()
            ui.onNodeWithText("Réinitialiser").performScrollTo().performClick()
            ui.onNodeWithText("Vitesse ×2").performScrollTo().performClick()
            ui.onNodeWithText("Capture").performScrollTo().performClick()
            ui.onNodeWithText("Sauver").performScrollTo().performClick()
            ui.onNodeWithText("Terminé").performScrollTo().performClick()
            ui.onNodeWithText("Retour au jeu").performScrollTo().performClick()
            ui.onNodeWithContentDescription("Capture").assertExists()
            ui.onNodeWithContentDescription("Sauver").assertExists()
            val options = PadOptions.read(library.prefs, if (context.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) "gb-wide" else "gb-tall")
            assertTrue(options.capture && options.fast && options.save)
            tap("Vitesse ×2")
            ui.onNodeWithText("×2").assertExists()
            tap("Vitesse ×2")
            ui.onNodeWithText("Menu").performClick()
            ui.onNodeWithText("Codes de triche").performScrollTo().performClick()
            ui.onNodeWithText("Ajouter").performClick()
            ui.onAllNodes(hasSetTextAction())[0].performTextInput("Vies")
            ui.onAllNodes(hasSetTextAction())[1].performTextInput("0101FFCA")
            ui.onNodeWithText("Enregistrer").performClick()
            ui.onNodeWithContentDescription("Vies").assertIsOff().performClick().assertIsOn()
            snapshot("cheats")
            ui.onNodeWithContentDescription("Supprimer Vies").performClick()
            ui.onNodeWithText("Supprimer").performClick()
            ui.onNodeWithText("Vies").assertDoesNotExist()
            ui.onNodeWithText("Saisie temporaire").performScrollTo().performClick()
            ui.onNode(hasSetTextAction()).performTextInput("invalid")
            ui.onNodeWithText("Appliquer").assertIsNotEnabled()
            ui.onNodeWithText("Effacer").performScrollTo().performClick()
            ui.onNodeWithText("Appliquer").performClick()
            ui.onNodeWithText("Menu").performClick()
            ui.onNodeWithText("Sauver").performScrollTo().performClick()
            val state = File(context.noBackupFilesDir, library.list().single { it.title == "Probe" }.id + ".mgba.state")
            val preview = File(state.path + ".png")
            ui.waitUntil(5000) { state.length() > 0 && preview.length() > 0 }
            val image = requireNotNull(android.graphics.BitmapFactory.decodeFile(preview.path))
            assertEquals(160, image.width)
            assertEquals(144, image.height)
            image.recycle()
            ui.onNodeWithText("Menu").performClick()
            ui.onNodeWithText("Gérer les sauvegardes").performScrollTo().performClick()
            ui.onNodeWithText("Sauvegarde auto").assertIsOn()
            tap("Fermer")
            ui.onNodeWithText("2").performScrollTo().performClick()
            ui.onNodeWithText("Sauver").performScrollTo().performClick()
            val alternate = File(state.path + ".2")
            ui.waitUntil(5000) { alternate.length() > 0 }
            ui.onNodeWithText("Menu").performClick()
            ui.onNodeWithText("Rapide").performScrollTo().performClick()
            ui.onNodeWithText("Charger").performScrollTo().performClick()
            ui.onNodeWithText("Menu").performClick()
            ui.onNodeWithText("Gérer les sauvegardes").performScrollTo().performClick()
            ui.onNodeWithContentDescription("Supprimer · Partie 2").performScrollTo().performClick()
            ui.onNodeWithText("Annuler").performClick()
            assertTrue(alternate.isFile)
            ui.onNodeWithContentDescription("Supprimer · Partie 2").performScrollTo().performClick()
            ui.onNodeWithText("Supprimer").performClick()
            ui.waitUntil(5000) { !alternate.exists() && !File(alternate.path + ".png").exists() }
            assertTrue(state.isFile && preview.isFile)
            ui.onNodeWithText("Menu").performClick()
            ui.onNodeWithText("Pause").performScrollTo().performClick()
            ui.onNodeWithText("Reprendre").performClick()
            ui.onNodeWithText("Menu").performClick()
            ui.onNodeWithText("Quitter le jeu").performScrollTo().performClick()
            ui.onNodeWithText("Probe").assertExists()
        }
    }
}
