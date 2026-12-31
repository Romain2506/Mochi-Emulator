package com.mochi.emulator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.mochi.emulator.designsystem.theme.MochiTheme
import com.mochi.emulator.designsystem.theme.ThemeMode
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private var requested by mutableStateOf<String?>(null)
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        requested = intent.getStringExtra("showRelease")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val library = RomLibrary(applicationContext)
        if (savedInstanceState == null) requested = intent.getStringExtra("showRelease")
        setContent { Mochi(library, requested) { requested = null } }
    }
}

internal class Labels(val french: Boolean) {
    operator fun invoke(fr: String, en: String) = if (french) fr else en
    val settings get() = invoke("Paramètres", "Settings")
    val search get() = invoke("Rechercher", "Search")
    val importRoms get() = invoke("Importer des ROM", "Import ROMs")
    val multiplayer get() = invoke("Deux joueurs", "Two players")
    val close get() = invoke("Fermer", "Close")
    val back get() = invoke("Retour", "Back")
    val sound get() = invoke("Son", "Sound")
}

@Composable
private fun Mochi(library: RomLibrary, requested: String?, handled: () -> Unit) {
    val prefs = library.prefs
    var french by remember { mutableStateOf(prefs.getBoolean("fr", true)) }
    val t = remember(french) { Labels(french) }
    var theme by remember { mutableStateOf(mochiModes.firstOrNull { it.name == prefs.getString("theme", null) }
        ?: if (prefs.getBoolean("dark", false)) ThemeMode.DARK else ThemeMode.LIGHT) }
    var accent by remember { mutableIntStateOf(prefs.getInt("accent", 1).coerceIn(mochiAccents.indices)) }
    var tab by rememberSaveable { mutableStateOf(MochiTab.HOME) }
    var catalogue by rememberSaveable { mutableStateOf(false) }
    var themeTarget by rememberSaveable { mutableStateOf("all") }
    val releases by produceState(emptyList<Release>()) {
        value = withContext(Dispatchers.IO) { library.context.releases() }
    }
    var transferRevision by remember { mutableIntStateOf(0) }
    var details by remember { mutableStateOf<Cartridge?>(null) }
    var volume by remember { mutableFloatStateOf(prefs.getFloat("volume", .7f)) }
    var haptics by remember { mutableStateOf(prefs.getBoolean("vibrate", true)) }
    var multiplayer by remember { mutableStateOf(prefs.getBoolean("multiplayer", true)) }
    var wfc by remember { mutableStateOf(prefs.getBoolean("wfc", false)) }
    var stats by remember { mutableStateOf(prefs.getBoolean("fps", false)) }
    var games by remember { mutableStateOf(emptyList<Cartridge>()) }
    var change by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var active by remember { mutableStateOf<Pair<Cartridge, Cartridge?>?>(null) }
    var cable by remember { mutableStateOf<Cable?>(null) }
    var remote by remember { mutableStateOf(false) }
    var lobby by remember { mutableStateOf<Cartridge?>(null) }
    var disconnected by remember { mutableStateOf(false) }
    var pairing by remember { mutableStateOf(false) }
    var first by remember { mutableStateOf<Cartridge?>(null) }
    LaunchedEffect(requested, games, active) {
        if (requested != null && active == null && games.isNotEmpty()) {
            details = games.find { prefs.getString("release-" + it.id, null) == requested }
            if (details != null) catalogue = false
            handled()
        }
    }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    DisposableEffect(library) {
        val transfers = library.context.downloadPrefs()
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            transferRevision++
            if (key?.startsWith("installed-") == true) change++
        }
        transfers.registerOnSharedPreferenceChangeListener(listener)
        onDispose { transfers.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    LaunchedEffect(change) {
        games = withContext(Dispatchers.IO) { library.list() }
    }

    var autoCovers by remember { mutableStateOf(prefs.getBoolean("autoCovers", true)) }
    val attempted = remember { mutableSetOf<String>() }
    LaunchedEffect(change, autoCovers, active, busy, tab, games.map { it.id }) {
        if (!autoCovers || busy || active != null || tab == MochiTab.SETTINGS) return@LaunchedEffect
        val search = CoverSearch(library.context)
        if (!library.context.canDownload(prefs.getBoolean("catalogWifi",false))) return@LaunchedEffect
        for (game in games) {
            if (game.cover?.extension == "cover" || game.id in attempted) continue
            val found = withContext(Dispatchers.IO) {
                try { search.download(game, game.title) }
                catch (_: java.io.IOException) { false }
                catch (_: IllegalArgumentException) { false }
                catch (_: SecurityException) { false }
            }
            attempted.add(game.id)
            if (found) {
                val file = coverFile(library.context, game.id)
                games = games.map { if (it.id == game.id) it.copy(cover = file, revision = file.lastModified()) else it }
            }
            kotlinx.coroutines.delay(300)
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { files ->
        if (files.isEmpty()) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val imported = try {
                withContext(Dispatchers.IO) {
                    files.count { uri ->
                        try {
                            library.import(uri)
                            true
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) { false }
                    }
                }
            } finally { busy = false }
            change++
            val rejected = files.size - imported
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(if (rejected == 0) t("Import terminé · $imported", "Imported · $imported")
                else t("$imported importée(s), $rejected refusée(s). Vérifie le format et l’espace libre.",
                    "$imported imported, $rejected rejected. Check file formats and free space."))
        }
    }

    var coverGame by remember { mutableStateOf<Cartridge?>(null) }
    var coverId by rememberSaveable { mutableStateOf<String?>(null) }
    fun importTask(block: () -> String) {
        if (busy) return
        busy = true
        scope.launch {
            val result = try {
                withContext(Dispatchers.IO) { block() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                t("Lecture impossible. Vérifie le fichier, le dossier ou la place libre.",
                    "Could not read the file or folder. Check free space and access.")
            } finally { busy = false; change++ }
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(result)
        }
    }
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val id = coverId
        coverId = null
        if (id != null && uri != null) importTask {
            setCover(library.context, id, uri)
            t("Jaquette modifiée", "Cover updated")
        }
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) importTask {
            val result = library.importFolder(tree)
            t("Jeux lus · ${result.accepted}   Refusés · ${result.rejected}   Jaquettes en erreur · ${result.coversFailed}",
                "Games read · ${result.accepted}   Rejected · ${result.rejected}   Cover errors · ${result.coversFailed}")
        }
    }

    fun launch(game: Cartridge, peer: Cartridge?) {
        first = null
        pairing = false
        active = game to peer
    }
    fun leave() { active = null; cable = null; change++ }

    MochiTheme(darkTheme = androidx.compose.foundation.isSystemInDarkTheme(), themeMode = theme, accentColor = mochiAccents[accent]) {
        val appearance: @Composable () -> Unit = {
            AppearanceOptions(t, theme, accent, onMode = {
                theme = it
                prefs.edit().putString("theme", it.name).apply()
            }, onAccent = {
                accent = it
                prefs.edit().putInt("accent", it).apply()
            })
        }
        val showSettings: @Composable (() -> Unit) -> Unit = { leaveSettings ->
                        SettingsPage(t, volume, haptics, stats, wfc, multiplayer, games, appearance,
                            onMultiplayer = { multiplayer = it; prefs.edit().putBoolean("multiplayer", it).apply() },
                            onWifi = { wfc = it; prefs.edit().putBoolean("wfc", it).apply() },
                            onBack = leaveSettings,
                            onLanguage = { french = it; prefs.edit().putBoolean("fr", it).apply() },
                            onVolume = { volume = it; prefs.edit().putFloat("volume", it).apply() },
                            autoCovers = autoCovers, onCovers = {
                                autoCovers = it
                                attempted.clear()
                                prefs.edit().putBoolean("autoCovers", it).apply()
                            },
                            onVibrate = { haptics = it; prefs.edit().putBoolean("vibrate", it).apply() },
                            onStats = { stats = it; prefs.edit().putBoolean("fps", it).apply() })
        }
        val session = active
        Surface(Modifier.fillMaxSize(), color = if (session != null) Color.Black else MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                when {
                    session != null -> key(session) {
                        GamePlayer(session.first, session.second, t, volume, haptics, stats, cable,
                            onDisconnect = { leave(); disconnected = true },
                            onStarted = {
                                prefs.edit().putLong("played-" + session.first.id, System.currentTimeMillis()).apply()
                            },
                            onFailure = { leave(); failed = true },
                            onExit = { leave() }, settings = showSettings)
                    }
                    else -> MochiNavigation(t, tab, { themeTarget = "all"; tab = it }) {
                        when (tab) {
                            MochiTab.HOME -> {
                                var greeting by remember { mutableStateOf(DsProfile.read(prefs).name) }
                                DisposableEffect(prefs) {
                                    val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                                        if (key == "ds-name") greeting = DsProfile.read(prefs).name
                                    }
                                    prefs.registerOnSharedPreferenceChangeListener(listener)
                                    onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
                                }
                                MochiHome(t, games, greeting, { tab = MochiTab.GAMES }, { catalogue = true }) { launch(it, null) }
                                Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.BottomCenter) { SnackbarHost(snackbar) }
                            }
                            MochiTab.THEMES -> SkinGallery(t, prefs, games, appearance, themeTarget)
                            MochiTab.SETTINGS -> showSettings { tab = MochiTab.HOME }
                            MochiTab.GAMES -> LibraryPage(t, games, busy, snackbar,
                        onSettings = { tab = MochiTab.SETTINGS },
                        onCatalogue = { catalogue = true },
                        onFolder = { folderPicker.launch(null) },
                        onScan = if (prefs.contains("mochiTree")) ({ importTask {
                            val result = library.importFolder(MochiFiles(library.context).roms())
                            t("Jeux lus · ${result.accepted}   Refusés · ${result.rejected}",
                                "Games read · ${result.accepted}   Rejected · ${result.rejected}")
                        } }) else null,
                        onCover = { coverGame = it }, onDetails = { details = it },
                        onImport = { picker.launch(arrayOf("*/*")) },
                        onFavorite = { prefs.edit().putBoolean("star-" + it.id, !it.favorite).apply(); change++ },
                        onPlay = { launch(it, null) },
                        onLink = { if (multiplayer) { remote = false; pairing = true } })
                        }
                    }
                }
                if (catalogue && session == null) CatalogueDialog(t, games, releases, transferRevision,
                    close = { catalogue = false },
                    importFiles = {
                        catalogue = false
                        tab = MochiTab.GAMES
                        picker.launch(arrayOf("*/*"))
                    }) {
                    catalogue = false
                    launch(it, null)
                }
                details?.let { game ->
                    GameDetails(t, game, releases, close = { details = null },
                        cover = { details = null; coverGame = game },
                        play = { details = null; launch(game, null) },
                        themes = { details = null; themeTarget = game.id; tab = MochiTab.THEMES })
                }
                coverGame?.let { game ->
                    var query by remember(game.id) { mutableStateOf(game.title) }
                    AlertDialog(onDismissRequest = { coverGame = null },
                        title = { Text(t("Changer la jaquette", "Change cover")) },
                        text = {
                            Column {
                                Text(t("Choisis un fichier ou cherche ce titre dans le catalogue Libretro. Une image trouvée remplacera la jaquette actuelle.",
                                    "Choose a file or search for this title in the Libretro catalogue. A match replaces the current cover."))
                                OutlinedTextField(query, { query = it.take(160) }, singleLine = true,
                                    label = { Text(t("Titre et région", "Title and region")) })
                            }
                        },
                        confirmButton = { TextButton(enabled = query.isNotBlank(), onClick = {
                            val title = query
                            coverGame = null
                            importTask {
                                if (CoverSearch(library.context).download(game, title, replace = true)) t("Jaquette ajoutée", "Cover added")
                                else t("Aucune correspondance. Essaie le titre officiel et la région.", "No match. Try the official title and region.")
                            }
                        }) { Text(t("En ligne", "Online")) } },
                        dismissButton = { TextButton(onClick = {
                            coverGame = null
                            coverId = game.id
                            coverPicker.launch(arrayOf("image/*"))
                        }) { Text(t("Mes images", "My images")) } })
                }
                if (pairing) {
                    PairDialog(t, games.filter { (it.linkable || (remote && it.type == "gba")) && prefs.getBoolean("online-" + it.id, true) }, first,
                        remote = remote, onRemote = { remote = !remote; first = null },
                        onDismiss = { pairing = false; first = null },
                        onPick = { game ->
                            if (remote) { pairing = false; lobby = game }
                            else first?.let { launch(it, game) } ?: run { first = game }
                        })
                }
                lobby?.let { game ->
                    Lobby(t, game, { lobby = null }) {
                        cable = it
                        lobby = null
                        launch(game, null)
                    }
                }
                if (disconnected) {
                    AlertDialog(onDismissRequest = { disconnected = false },
                        title = { Text(t("Partenaire déconnecté", "Partner disconnected")) },
                        text = { Text(t("La liaison a été interrompue. Vérifie la dernière sauvegarde du jeu.",
                            "Link interrupted. Check your last in-game save.")) },
                        confirmButton = { TextButton(onClick = { disconnected = false }) { Text(t.close) } })
                }
                if (failed) {
                    AlertDialog(onDismissRequest = { failed = false },
                        title = { Text(t("Impossible de démarrer le jeu", "Unable to start game")) },
                        text = { Text(t("Vérifie la ROM et sa compatibilité avec cette console. Les sauvegardes sont conservées.",
                            "Check the ROM and its compatibility. Your saves have been kept.")) },
                        confirmButton = { TextButton(onClick = { failed = false }) { Text(t.close) } })
                }
            }
        }
    }
}
