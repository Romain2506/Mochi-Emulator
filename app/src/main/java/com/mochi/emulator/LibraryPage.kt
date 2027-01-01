package com.mochi.emulator

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
private fun Action(icon: ImageVector, label: String, click: () -> Unit) {
    IconButton(onClick = click) { Icon(icon, contentDescription = label) }
}

@Composable
internal fun LibraryPage(t: Labels, games: List<Cartridge>, busy: Boolean, snackbar: SnackbarHostState,
    onSettings: () -> Unit, onImport: () -> Unit, onFavorite: (Cartridge) -> Unit,
    onFolder: () -> Unit, onScan: (() -> Unit)?, onDetails: (Cartridge) -> Unit,
    onPlay: (Cartridge) -> Unit, onLink: () -> Unit) {
    val prefs = RomLibrary(LocalContext.current.applicationContext).prefs
    var offer by remember { mutableStateOf(!prefs.contains("mochiTree") && !prefs.getBoolean("folderOffered", false)) }
    var folderInfo by remember { mutableStateOf(false) }
    if (folderInfo) AlertDialog(onDismissRequest = { folderInfo = false },
        title = { Text(t("Importer un dossier", "Import a folder")) },
        text = { Text(t("Les ROM de ce dossier et des sous-dossiers seront copiées dans Mochi. Une image JPG, PNG ou WebP du même nom sera utilisée comme jaquette. Sélectionne à nouveau le dossier pour ajouter les nouveaux jeux.",
            "Games in the folder and subfolders will be copied into Mochi. Matching JPG, PNG or WebP images become covers. Select the folder again to add new games.")) },
        confirmButton = {
            Column {
                if (onScan != null) TextButton(onClick = { folderInfo = false; onScan() }) { Text("Mochi Emulator / ROMs") }
                TextButton(onClick = { folderInfo = false; onFolder() }) { Text(t("Choisir", "Choose")) }
            }
        },
        dismissButton = { TextButton(onClick = { folderInfo = false }) { Text(t.close) } })
    var multi by rememberSaveable { mutableStateOf(false) }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    fun openGame(game: Cartridge) {
        focus.clearFocus()
        keyboard?.hide()
        onPlay(game)
    }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var listMode by remember { mutableStateOf(prefs.getBoolean("gamesList", false)) }
    var console by rememberSaveable { mutableStateOf("") }
    var favorites by rememberSaveable { mutableStateOf(false) }
    val alphabetical = prefs.getBoolean("alphabetical", false)
    val visible = remember(games, query, favorites, console, multi, alphabetical) {
        val q = searchKey(query)
        games.filter { (multi || console.isEmpty() || it.type == console) && (!favorites || it.favorite) &&
            (searchKey(it.title).contains(q) || it.type.contains(q, true)) }
            .let { matches -> if (alphabetical) matches.sortedBy { searchKey(it.displayName) } else matches }
    }
    fun closeSearch() { searching = false; query = "" }
    BackHandler(multi && !searching) { multi = false }
    BackHandler(searching) { closeSearch() }
    Scaffold(contentWindowInsets = WindowInsets(0, 0, 0, 0), snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                if (searching) {
                    val focus = remember { FocusRequester() }
                    OutlinedTextField(query, { query = it }, singleLine = true,
                        modifier = Modifier.weight(1f).focusRequester(focus),
                        placeholder = { Text(t("Titre ou console", "Game or console")) },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        trailingIcon = { Action(Icons.Default.Close, t.close) { closeSearch() } })
                    LaunchedEffect(Unit) { focus.requestFocus() }
                } else {
                    Image(painterResource(R.drawable.mochi_mascot), null, Modifier.size(40.dp))
                    Text(t("Mes jeux","My games"), Modifier.weight(1f).padding(start = 8.dp),
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    if (!busy && games.isNotEmpty()) Action(Icons.Default.Add, t.importRoms, onImport)
                    if (!busy) Action(Icons.Default.CreateNewFolder, t("Importer un dossier", "Import a folder")) { folderInfo = true }
                    Action(Icons.Default.Search, t.search) { searching = true }
                    Action(Icons.Default.Settings, t.settings, onSettings)
                }
            }
        }) { content ->
        @Composable fun folderOffer() {
            if (offer && !searching && !multi && !busy && !prefs.contains("mochiTree")) {
                StorageSettings(t, introductory = true) {
                    prefs.edit().putBoolean("folderOffered", true).apply()
                    offer = false
                }
            }
        }
        Column(Modifier.fillMaxSize().padding(content).padding(horizontal = 16.dp)) {
            if (games.isNotEmpty()) folderOffer()
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (games.isEmpty()) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(100.dp).clip(RoundedCornerShape(32.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                        Image(painterResource(R.drawable.mochi_mascot), null, Modifier.size(86.dp))
                    }
                    Spacer(Modifier.height(20.dp))
                    Text(t("Ta bibliothèque", "Your library"), style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold)
                    Text(t("Ajoute tes jeux depuis ton appareil.", "Add games from your device."),
                        Modifier.padding(vertical = 8.dp))
                    Button(enabled = !busy, onClick = onImport) {
                        Icon(Icons.Default.FolderOpen, null)
                        Spacer(Modifier.width(10.dp))
                        Text(t.importRoms)
                    }
                    OutlinedButton(enabled = !busy, onClick = { folderInfo = true }) {
                        Text(t("Importer un dossier", "Import a folder"))
                    }
                    folderOffer()
                    Text("GB  ·  GBC  ·  GBA  ·  NDS", Modifier.padding(top = 16.dp), style = MaterialTheme.typography.labelLarge)
                    Text(t("ZIP accepté si la ROM est le premier fichier.", "ZIP supported with a ROM as its first file."),
                        style = MaterialTheme.typography.bodySmall)
                }
            } else {
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!favorites && !multi, { multi = false; favorites = false }, { Text(t("Tous", "All") + " · " + games.size) })
                    FilterChip(favorites && !multi, { multi = false; favorites = true }, { Text(t("Favoris", "Favorites")) })
                    FilterChip(multi, { multi = true; favorites = false }, { Text(t("Multijoueur", "Multiplayer")) })
                }
                if (!multi) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("gb", "gbc", "gba", "nds").forEach { type ->
                        FilterChip(console == type, { console = if (console == type) "" else type },
                            label = { Text(type.uppercase()) })
                    }
                }
                if (!multi && visible.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t("Tes jeux", "Your games"), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = {
                        listMode = !listMode
                        prefs.edit().putBoolean("gamesList", listMode).apply()
                    }) { Icon(if (listMode) Icons.Default.GridView else Icons.Default.ViewList,
                        if (listMode) t("Afficher en grille", "Show grid") else t("Afficher en liste", "Show list")) }
                }
                if (multi) MultiplayerTab(t, visible, onLink, ::openGame)
                else if (visible.isEmpty()) Text(t("Aucun jeu trouvé", "No games found"), Modifier.padding(vertical = 24.dp))
                else if (listMode) LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 88.dp)) {
                    items(visible, key = { it.id }) { game ->
                        Card(onClick = { openGame(game) }, Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            ListItem(headlineContent = { Text(game.displayName, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                                supportingContent = { Text(game.type.uppercase()) },
                                leadingContent = {
                                    if (game.cover != null) AsyncImage(game.cover, null, Modifier.size(44.dp))
                                    else Icon(Icons.Default.SportsEsports, null)
                                },
                                trailingContent = { Row {
                                    Action(Icons.Default.Info, t("Fiche du jeu", "Game details")) { onDetails(game) }
                                    IconButton({ onFavorite(game) }) {
                                    Icon(if (game.favorite) Icons.Default.Star else Icons.Default.StarBorder, t("Favori", "Favourite"))
                                } } })
                        }
                    }
                }
                else LazyVerticalGrid(GridCells.Adaptive(if (prefs.getBoolean("denseGrid", false)) 104.dp else 148.dp), modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(top = 10.dp, bottom = 40.dp)) {
                    items(visible, key = { it.file.name }) { game ->
                        Card(onClick = { openGame(game) }, shape = RoundedCornerShape(20.dp)) {
                            Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                                GameArt(game,Modifier.matchParentSize())
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(game.displayName, Modifier.weight(1f).padding(start = 10.dp, top = 8.dp, bottom = 8.dp),
                                    fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Action(if (game.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    t("Favori", "Favourite")) { onFavorite(game) }
                            }
                            Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(game.type.uppercase(), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Action(Icons.Default.MoreVert,t("Fiche du jeu", "Game details")) { onDetails(game) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PairDialog(t: Labels, choices: List<Cartridge>, first: Cartridge?,
    remote: Boolean, onRemote: () -> Unit,
    onDismiss: () -> Unit, onPick: (Cartridge) -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(t.multiplayer) }, text = {
        Column {
            TextButton(onClick = onRemote) {
                Text(if (remote) t("Sur ce téléphone", "On one device")
                    else t("Deux téléphones · GB / GBC / GBA", "Two devices · GB / GBC / GBA"))
            }
            if (remote) Text(t("Bluetooth ou réseau direct. Choisis ton jeu.", "Bluetooth or direct network. Choose your game."))
            else Text(t("Câble Link local sur un seul appareil. Choisis deux jeux GB ou GBC compatibles, ou deux fois le même.",
                "Local Link Cable on this device. Choose two compatible GB or GBC games, or the same game twice."))
            Spacer(Modifier.height(12.dp))
            if (remote && choices.isEmpty()) Text(t("Importe un jeu GB, GBC ou GBA.", "Import a GB, GBC or GBA game."))
            else if (choices.isEmpty()) Text(t("Importe d’abord un jeu GB ou GBC.", "Import a GB or GBC game first."))
            else {
                if (!remote) Text(if (first == null) t("Joueur 1", "Player 1")
                    else t("Joueur 2", "Player 2") + " · " + first.title, fontWeight = FontWeight.Bold)
                LazyColumn(Modifier.heightIn(max = 280.dp)) {
                    items(choices) { game ->
                        TextButton(onClick = { onPick(game) }) { Text(game.title + " · " + game.type.uppercase()) }
                    }
                }
            }
        }
    }, confirmButton = { TextButton(onClick = onDismiss) { Text(t.close) } })
}

@Composable
internal fun SettingsPage(t: Labels, volume: Float, haptics: Boolean, stats: Boolean, wfc: Boolean, multiplayer: Boolean,
    games: List<Cartridge>, appearance: @Composable () -> Unit,
    onMultiplayer: (Boolean) -> Unit,
    autoCovers: Boolean, onCovers: (Boolean) -> Unit,
    onWifi: (Boolean) -> Unit,
    onBack: () -> Unit, onLanguage: (Boolean) -> Unit, onVolume: (Float) -> Unit,
    onVibrate: (Boolean) -> Unit, onStats: (Boolean) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { RomLibrary(context.applicationContext).prefs }
    var page by rememberSaveable { mutableIntStateOf(-1) }
    var query by rememberSaveable { mutableStateOf("") }
    val sections = listOf(
        t("Général", "General") to Icons.Default.Tune,
        t("Apparence", "Appearance") to Icons.Default.Palette,
        t("Multijoueur", "Multiplayer") to Icons.Default.Groups,
        t("Profil Nintendo DS", "Nintendo DS profile") to Icons.Default.Badge,
        t("Stockage", "Storage") to Icons.Default.Folder,
        t("Codes de triche", "Cheat codes") to Icons.Default.Code,
        t("À propos", "About") to Icons.Default.Info,
        t("Bibliothèque","Library") to Icons.Default.CollectionsBookmark,
        t("Menu en jeu","Game menu") to Icons.Default.SportsEsports
    )
    BackHandler(page >= 0) { page = -1 }
    val scroll = rememberScrollState()
    LaunchedEffect(page) { scroll.scrollTo(0) }
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(18.dp).padding(bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Action(Icons.AutoMirrored.Filled.ArrowBack, t.back) { if (page >= 0) page = -1 else onBack() }
            Text(sections.getOrNull(page)?.first ?: t.settings, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        if (page >= 0 && page != 1 && page != 3 && page != 6) {
            val tips = listOf(
                t("Son et sensations", "Sound and feel"), "",
                t("Jouer ensemble", "Play together"), "",
                t("Jeux, images et sauvegardes", "Games, artwork and saves"),
                t("Choisis un jeu pour gérer ses codes", "Choose a game to manage codes"), "",
                t("Organise ta collection", "Organise your games"),
                t("Garde tes actions préférées", "Keep your favourite actions")
            )
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp, 24.dp, 24.dp, 6.dp))
                .background(MaterialTheme.colorScheme.primaryContainer).padding(18.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(sections[page].second, null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(tips[page], style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        when (page) {
            -1 -> {
                TextField(query, { query = it.take(80) }, Modifier.fillMaxWidth(), singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent),
                    placeholder = { Text(t.search) }, leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) IconButton({ query = "" }) {
                            Icon(Icons.Default.Clear, t("Effacer","Clear"))
                        }
                    })
                val summaries = listOf(
                    (if (t.french) "Français" else "English") + "   ·   " + t.sound + " " + (volume*100).toInt() + " %",
                    t("Couleurs, mode sombre et OLED","Colours, dark mode and OLED"),
                    if (multiplayer) "Link  •  Wiimmfi" else t("Désactivé","Off"),
                    DsProfile.read(prefs).name,
                    t("Dossiers, jaquettes et sauvegardes","Folders, covers and saves"),
                    t("Gérer les codes par jeu","Manage codes per game"),
                    t("Version et code source","Version and source"),
                    t("Accueil, tri, grille et favoris","Home, sorting, grid and favourites"),
                    t("Aperçus, volume et confirmation de sortie","Previews, volume and exit confirmation")
                )
                val matches = listOf(0, 1, 7, 8, 2, 3, 4, 5, 6).filter {
                    val keywords = when (it) {
                        0 -> "langue vibrations FPS volume sound feedback"
                        4 -> "Wi-Fi images ROM import export"
                        7 -> "récents ordre alphabétique liste"
                        else -> ""
                    }
                    searchKey(sections[it].first + " " + summaries[it] + " " + keywords).contains(searchKey(query))
                }
                if (matches.isEmpty()) Text(t("Aucun réglage trouvé","No matching settings"))
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (index in matches) {
                        val (label,icon) = sections[index]
                        val first = if (index == matches.first()) 24.dp else 6.dp
                        val last = if (index == matches.last()) 24.dp else 6.dp
                        Surface({ page = index },shape = RoundedCornerShape(first,first,last,last),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                            Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(40.dp).clip(RoundedCornerShape(15.dp))
                                    .background(Color(mochiAccents[index%4+1]!!)),contentAlignment = Alignment.Center) {
                                    Icon(icon,null,tint = Color(0xff3e1d40))
                                }
                                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                    Text(label,fontWeight = FontWeight.Bold)
                                    Text(summaries[index],style = MaterialTheme.typography.bodySmall)
                                }
                                Icon(Icons.Default.ChevronRight,null)
                            }
                        }
                    }
                }
            }
            0 -> {
                Text(t("Langue", "Language"), fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FilterChip(t.french, { onLanguage(true) }, { Text("Français") })
                    FilterChip(!t.french, { onLanguage(false) }, { Text("English") })
                }
                Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.VolumeUp, null)
                            Text(t.sound, Modifier.weight(1f).padding(start = 10.dp), style = MaterialTheme.typography.titleMedium)
                            Text((volume * 100).toInt().toString() + " %")
                        }
                        Slider(volume, onVolume)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (level in listOf(0, 25, 50, 75, 100)) {
                                FilledTonalButton({ onVolume(level / 100f) }, Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) {
                                    Text(level.toString())
                                }
                            }
                        }
                    }
                }
                Preference(t("Vibrations des touches", "Touch feedback"), haptics, onVibrate)
                Preference(t("Afficher les FPS", "Show FPS"), stats, onStats)
            }
            1 -> appearance()
            2 -> {
                Preference(t("Autoriser le multijoueur", "Allow multiplayer"), multiplayer, onMultiplayer)
                Text(t("Autorise les réglages par ROM.", "Allows per-ROM multiplayer settings."))
                if (multiplayer) Preference("Nintendo DS · Wiimmfi (Kaeru WFC)", wfc, onWifi)
                Text(t("Expérimental. Active Internet pour les jeux DS au prochain lancement. Le service tiers reçoit ton adresse IP et les données de connexion du jeu. Utilise uniquement des ROM de confiance.",
                    "Experimental. Enables Internet for DS games on next launch. The third party receives your IP address and game connection data. Only use trusted ROMs."))
                if (multiplayer && wfc) Text(t("Dans le jeu, ouvre les paramètres WFC et choisis le point d'accès melonDS avec DNS automatique. Si nécessaire, utilise 178.62.43.212. Puis rejoins tes amis depuis le jeu.",
                    "In the game, choose the melonDS access point in WFC settings with automatic DNS. Use 178.62.43.212 if needed. Then join friends in-game."))
            }
            3 -> ProfileEditor(t, prefs)
            4 -> {
                Preference(t("Jaquettes automatiques", "Automatic covers"), autoCovers, onCovers)
                StoredSwitch(prefs, "catalogWifi", t("Jaquettes en Wi-Fi uniquement", "Wi-Fi only for covers"), false)
                val missing = games.count { it.cover?.extension != "cover" }
                if (autoCovers && missing > 0) {
                    Button({ onCovers(true); onBack() }, Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Refresh, null)
                        Text(t("Chercher les jaquettes manquantes", "Retry missing covers") + " · $missing")
                    }
                }
                Text(t("Mochi cherche les jaquettes manquantes sur Libretro. Les noms sont comparés sur le téléphone. Aucune ROM n’est envoyée.",
                    "Mochi fetches missing covers from Libretro. Titles are matched locally. No ROMs are uploaded."))
                StorageSettings(t)
                Text(t("Les jeux et sauvegardes sont privés et locaux. Désinstaller Mochi efface ces copies.",
                    "Games and saves are private and local. Uninstalling Mochi removes these copies."),
                    style = MaterialTheme.typography.bodySmall)
            }
            7 -> {
                Text(t("Tes jeux", "Your games"), style = MaterialTheme.typography.titleLarge)
                StoredSwitch(prefs, "alphabetical", t("Trier de A à Z", "Sort A to Z"), false)
                StoredSwitch(prefs, "gamesList", t("Afficher en liste", "List view"), false)
                StoredSwitch(prefs, "denseGrid", t("Grille compacte", "Compact grid"), false)
                Text(t("Accueil", "Home"), style = MaterialTheme.typography.titleLarge)
                StoredSwitch(prefs, "showRecent", t("Joués récemment", "Recently played"))
                StoredSwitch(prefs, "showFavorites", t("Favoris", "Favourites"))
                StoredSwitch(prefs, "showUnplayed", t("À essayer", "Try next"))
                StoredSwitch(prefs, "trackTime", t("Mesurer le temps de jeu", "Track playtime"))
            }
            8 -> {
                StoredSwitch(prefs, "menuPreviews", t("Aperçus des sauvegardes", "Save previews"))
                StoredSwitch(prefs, "menuVolume", t("Barre de volume", "Volume slider"))
                StoredSwitch(prefs, "askExit", t("Confirmer avant de quitter par le menu", "Confirm exit from menu"), false)
                Text(t("Pour déplacer ou redimensionner les touches, ouvre Modifier les commandes pendant une partie.",
                    "To move or resize buttons, open Edit controls during a game."), style = MaterialTheme.typography.bodyMedium)
            }
            5 -> CheatSettings(t, games, prefs)
            6 -> {
                val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
                Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primaryContainer) {
                    Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Image(painterResource(R.drawable.mochi_mascot), null, Modifier.size(92.dp))
                        Column(Modifier.padding(start = 16.dp)) {
                            Text("Mochi", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black)
                            Text(version.orEmpty(), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                Text(t("Moteurs intégrés", "Included cores"), style = MaterialTheme.typography.titleMedium)
                val repo = "https://github.com/Romain2506/Mochi-Emulator"
                fun browse(url: String) {
                    try {
                        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)))
                    } catch (_: android.content.ActivityNotFoundException) {
                        android.widget.Toast.makeText(context, t("Navigateur indisponible","No browser"), android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
                for ((name, detail, url) in listOf(
                    Triple("mGBA", "Game Boy, Color, Advance", "https://github.com/mgba-emu/mgba"),
                    Triple("melonDS", "Nintendo DS", "https://github.com/melonDS-emu/melonDS"),
                    Triple(t("Signaler un bug","Report an issue"), "GitHub Issues", "$repo/issues"),
                    Triple(t("Versions et tests","Builds and tests"), "GitHub Actions", "$repo/actions")
                )) {
                    Surface({ browse(url) }, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
                        ListItem(headlineContent = { Text(name) }, supportingContent = { Text(detail) },
                            trailingContent = { Icon(Icons.Default.OpenInNew, null) })
                    }
                }
                Text(t("Émulation GB, GBC, GBA et Nintendo DS.", "GB, GBC, GBA and Nintendo DS emulation."))
                FilledTonalButton({ browse(repo) }, Modifier.fillMaxWidth()) { Text("GitHub") }
            }
        }
    }
}

@Composable
private fun StoredSwitch(prefs: android.content.SharedPreferences, key: String, label: String, default: Boolean = true) {
    var value by remember(key) { mutableStateOf(prefs.getBoolean(key, default)) }
    Preference(label, value) {
        value = it
        prefs.edit().putBoolean(key, it).apply()
    }
}

@Composable
internal fun Preference(label: String, value: Boolean, change: (Boolean) -> Unit) {
    Surface(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).toggleable(value, role = Role.Switch, onValueChange = change),
        color = if (value) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f))
            Switch(value, onCheckedChange = null)
        }
    }
}
