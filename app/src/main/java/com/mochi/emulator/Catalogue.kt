package com.mochi.emulator

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.*

import android.content.SharedPreferences
import android.app.job.JobScheduler
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.lazy.LazyRow

internal const val homebrewSha256 = "3ea2376b15b34bd26b10e6b31d2753bf8b086098dbdb5ee84d9c0f03d66d3d7f"

internal val Cartridge.displayName: String get() = title
    .replace(Regex("""^\d{3,5}\s*[-_.]\s*"""), "")
    .replace(Regex("""\s*[\[(](France|USA|Japan|Europe|World|NDSi[^)]*|Rev [^)]*|!|En,.*?)[\])]""",RegexOption.IGNORE_CASE),"")
    .replace(" - ", " ").trim().ifEmpty { title }

@Composable
internal fun TransferSettings(t: Labels, prefs: SharedPreferences) {
    var wifi by remember { mutableStateOf(prefs.getBoolean("catalogWifi",false)) }
    var ask by remember { mutableStateOf(prefs.getBoolean("mobileAsk",true)) }
    var pictures by remember { mutableStateOf(prefs.getBoolean("screenshots",true)) }
    val context = LocalContext.current
    var notify by remember { mutableStateOf(prefs.getBoolean("notifyDownloads",false)) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        notify = allowed
        prefs.edit().putBoolean("notifyDownloads",allowed).apply()
    }
    Text(t("Réseau", "Network"), style = MaterialTheme.typography.titleLarge)
    for (only in listOf(false,true)) {
        Row(Modifier.fillMaxWidth().clickable {
            wifi = only
            prefs.edit().putBoolean("catalogWifi",only).apply()
        },verticalAlignment = Alignment.CenterVertically) {
            RadioButton(only == wifi, null,Modifier.size(48.dp))
            Text(if (only) t("Wi-Fi uniquement","Wi-Fi only") else t("Wi-Fi et données mobiles","Wi-Fi and mobile data"))
        }
    }
    if (!wifi) Option(t("Confirmer hors Wi-Fi","Confirm off Wi-Fi"),ask) {
        ask = it
        prefs.edit().putBoolean("mobileAsk",it).apply()
    }
    Option(t("Notification à la fin","Notify on completion"),notify) { enabled ->
        if (enabled && android.os.Build.VERSION.SDK_INT >= 33)
            permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        else {
            notify = enabled
            prefs.edit().putBoolean("notifyDownloads",enabled).apply()
        }
    }
    Option(t("Illustrations du catalogue","Catalogue artwork"),pictures) {
        pictures = it
        prefs.edit().putBoolean("screenshots",it).apply()
    }
    Text(t("Les transferts interrompus restent disponibles sept jours. La reprise dépend du serveur.",
        "Interrupted files are kept for seven days. Resume support depends on the server."), style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun Rating(t: Labels, prefs: SharedPreferences, key: String) {
    var rating by remember(key) { mutableIntStateOf(prefs.getInt("rating-$key",0)) }
    Text(t("Ma note","My rating") + "   " + if (rating > 0) "$rating / 10" else "—",fontWeight = FontWeight.Bold)
    Slider(rating.toFloat(),{ rating = it.toInt() }, valueRange = 0f..10f, steps = 9,
        onValueChangeFinished = { prefs.edit().putInt("rating-$key",rating).apply() })
}

@Composable
private fun DownloadAction(t: Labels, release: Release, status: String?, installed: Cartridge?, play: (Cartridge) -> Unit) {
    val context = LocalContext.current
    val prefs = RomLibrary(context).prefs
    var confirm by remember { mutableStateOf(false) }
    val scheduled = status in listOf("queued","network") || status?.toIntOrNull() != null
    val running = scheduled && context.getSystemService(JobScheduler::class.java)?.getPendingJob(release.job) != null
    if (installed != null) {
        Button({ play(installed) },Modifier.fillMaxWidth()) { Text(t("Jouer","Play")) }
        return
    }
    val message = when {
        status == "space" -> t("Espace insuffisant","Not enough space")
        status == "integrity" -> t("Fichier incomplet ou modifié","Incomplete or modified file")
        status == "error" -> t("Échec du transfert. Vérifie le réseau et le fichier.","Transfer failed. Check network and file.")
        !running && (scheduled || status == "paused") -> t("En pause","Paused")
        status == "network" -> t("En attente du réseau autorisé","Waiting for allowed network")
        status == "queued" -> t("En attente","Queued")
        running -> "$status %"
        else -> ""
    }
    if (message.isNotBlank()) Text(message)
    status?.toIntOrNull()?.let { LinearProgressIndicator(progress = { it/100f },modifier = Modifier.fillMaxWidth()) }
    Button({
        if (running) context.queue(release,true)
        else if (!prefs.getBoolean("catalogWifi",false) && prefs.getBoolean("mobileAsk",true) && !context.canDownload(true))
            confirm = true
        else context.queue(release)
    },Modifier.fillMaxWidth()) {
        Icon(if (running) Icons.Default.Pause else Icons.Default.Download,null)
        Text(when {
            running -> "Pause"
            message.isNotEmpty() -> t("Reprendre","Resume")
            else -> t("Télécharger","Download")
        })
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text(t("Utiliser les données mobiles ?","Use mobile data?")) },
        text = { Text(android.text.format.Formatter.formatFileSize(context,release.size)) },
        confirmButton = { TextButton({ confirm = false; context.queue(release) }) { Text(t("Autoriser","Allow")) } },
        dismissButton = { TextButton({ confirm = false }) { Text(t("Annuler","Cancel")) } })
}

@Composable
internal fun CatalogueDialog(t: Labels, games: List<Cartridge>, releases: List<Release>, revision: Int,
    close: () -> Unit, importFiles: () -> Unit, play: (Cartridge) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { RomLibrary(context).prefs }
    val transfers = remember(revision) { context.downloadPrefs().all }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var filter by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var settings by rememberSaveable { mutableStateOf(false) }
    var changes by remember { mutableIntStateOf(0) }
    val wifi = prefs.getBoolean("catalogWifi",false)
    val images = !settings && prefs.getBoolean("screenshots",true) && context.canDownload(wifi)
    val game = releases.find { it.id == selected }
    val genres = releases.map { it.genre }.distinct()
    val localMatches = remember(games, query, filter) {
        if (query.isBlank() || filter !in listOf("", "GB", "GBC", "GBA")) emptyList()
        else {
            val search = searchKey(query)
            games.filter {
                (filter.isEmpty() || it.type.equals(filter, true)) && searchKey(it.displayName).contains(search)
            }
        }
    }
    val shown = remember(query,filter,changes,revision,releases) {
        releases.filter {
            val match = when (filter) {
                "" -> true
                "♥" -> prefs.getBoolean("wish-"+it.slug,false)
                "↓" -> it.id in transfers
                else -> filter == it.genre || filter == it.platform
            }
            match && ("${it.title} ${it.author} ${it.genre} ${it.year} ${it.platform}").contains(query.trim(),true)
        }.distinctBy { if (filter == "↓") it.id else it.slug }
    }
    fun back() {
        when {
            settings -> settings = false
            selected != null -> selected = null
            else -> close()
        }
    }
    Dialog(onDismissRequest = ::back,properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack,t.back) }
                    Text(if (settings) t("Téléchargements","Downloads") else "Catalogue",Modifier.weight(1f),
                        style = MaterialTheme.typography.headlineSmall,fontWeight = FontWeight.Black)
                    if (!settings) IconButton({ settings = true }) { Icon(Icons.Default.Tune,t.settings) }
                }
                if (settings) Column(Modifier.verticalScroll(rememberScrollState())) { TransferSettings(t,prefs) }
                else if (game != null) key(game.id) {
                    val installedId = transfers["installed-"+game.id] ?: if (game.slug == "2048gb") homebrewSha256 else null
                    val installed = games.find { it.id == installedId }
                    val wish = remember(changes) { prefs.getBoolean("wish-"+game.slug,false) }
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (images) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(game.pictures) { url ->
                                AsyncImage(url,game.title,Modifier.width(256.dp).height(178.dp).clip(RoundedCornerShape(24.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer),contentScale = ContentScale.Fit)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(game.title,Modifier.weight(1f),style = MaterialTheme.typography.headlineMedium,fontWeight = FontWeight.Black)
                            IconButton({ prefs.edit().putBoolean("wish-"+game.slug,!wish).apply(); changes++ }) {
                                Icon(if (wish) Icons.Default.Favorite else Icons.Default.FavoriteBorder,t("Liste de souhaits","Wishlist"))
                            }
                        }
                        Text(listOf(game.platform,game.genre,game.year.ifEmpty { t("Année inconnue","Year unknown") },
                            android.text.format.Formatter.formatFileSize(context,game.size)).joinToString("  •  "))
                        Text(game.description)
                        Text(game.author + "  ·  " + game.license,style = MaterialTheme.typography.labelLarge)
                        val versions = releases.filter { it.slug == game.slug }
                        if (versions.size > 1) Row(Modifier.horizontalScroll(rememberScrollState())) {
                            versions.forEach { variant ->
                                FilterChip(variant.id == selected,{ selected = variant.id },{ Text(variant.version) })
                            }
                        }
                        DownloadAction(t,game,transfers[game.id] as? String,installed,play)
                        Rating(t,prefs,game.slug)
                        TextButton({ runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(game.source))) } }) {
                            Text(t("Source et licence","Source and licence"))
                        }
                        Text(t("Dans le même genre","Similar games"),style = MaterialTheme.typography.titleMedium)
                        releases.filter { it.genre == game.genre && it.slug != game.slug }.take(3).forEach {
                            TextButton({ selected = it.id }) { Text(it.title) }
                        }
                    }
                } else {
                    OutlinedTextField(query,{ query = it.take(100) },Modifier.fillMaxWidth(),singleLine = true,
                        shape = RoundedCornerShape(28.dp),leadingIcon = { Icon(Icons.Default.Search,null) },
                        placeholder = { Text(t("Jeu, genre, année, auteur","Game, genre, year, creator")) })
                    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(onClick = importFiles) {
                            Icon(Icons.Default.FolderOpen, null)
                            Spacer(Modifier.width(6.dp))
                            Text(t("Importer", "Import"))
                        }
                        OutlinedButton(onClick = {
                            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse("https://romsfun.com/"))
                                .addCategory(android.content.Intent.CATEGORY_BROWSABLE)
                            try {
                                context.startActivity(intent)
                            } catch (_: android.content.ActivityNotFoundException) {
                                android.widget.Toast.makeText(context, t("Navigateur indisponible", "Browser unavailable"),
                                    android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }) {
                            Text("RomsFun")
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Default.OpenInNew, t("Ouvrir dans le navigateur", "Open in browser"), Modifier.size(18.dp))
                        }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (choice in listOf("","♥","↓","GB","GBC","GBA")+genres) {
                            FilterChip(filter == choice,{ filter = choice },{ Text(when (choice) {
                                "" -> t("Tous","All")
                                "♥" -> t("Souhaits","Wishlist")
                                "↓" -> t("Transferts","Transfers")
                                else -> choice
                            }) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (localMatches.isEmpty()) "Homebrew Hub  ·  ${shown.size}" else
                            t("Résultats", "Results") + "  ·  " + (shown.size + localMatches.size),
                            Modifier.weight(1f),style = MaterialTheme.typography.titleMedium)
                        IconButton({ selected = shown.randomOrNull()?.id },enabled = shown.isNotEmpty()) { Icon(Icons.Default.Casino,t("Au hasard","Shuffle")) }
                    }
                    if (shown.isEmpty() && localMatches.isEmpty()) Text(t("Aucun résultat. Tu peux importer un jeu depuis tes fichiers.",
                        "No results. You can import a game from your files."))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp),contentPadding = PaddingValues(bottom = 22.dp)) {
                        if (localMatches.isNotEmpty()) {
                            item { Text(t("Dans ta bibliothèque", "In your library"),fontWeight = FontWeight.Bold) }
                            items(localMatches, key = { "local-" + it.id }) { rom ->
                                Surface(onClick = { play(rom) }, shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer) {
                                    Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        GameArt(rom, Modifier.size(56.dp))
                                        Text(rom.displayName, Modifier.weight(1f).padding(horizontal = 12.dp))
                                        Icon(Icons.Default.PlayArrow, t("Jouer", "Play"))
                                    }
                                }
                            }
                            if (shown.isNotEmpty()) item { Text("Homebrew Hub",fontWeight = FontWeight.Bold) }
                        }
                        items(shown,key = { it.id }) { entry ->
                            Surface({ selected = entry.id },shape = RoundedCornerShape(18.dp),color = MaterialTheme.colorScheme.surfaceContainer) {
                                Row(Modifier.fillMaxWidth().padding(10.dp),verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(70.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.SportsEsports,null,tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                        if (images) AsyncImage(entry.pictures.firstOrNull(),null,Modifier.fillMaxSize(),contentScale = ContentScale.Crop)
                                    }
                                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                        Text(entry.title,fontWeight = FontWeight.Bold)
                                        Text(listOf(entry.platform,entry.genre,entry.year).filter { it.isNotBlank() }.joinToString(" · "),style = MaterialTheme.typography.bodyMedium)
                                        if (filter == "↓") Text(entry.filename,style = MaterialTheme.typography.bodySmall)
                                    }
                                    val percent = (transfers[entry.id] as? String)?.toIntOrNull()
                                    if (percent != null) Text("$percent %")
                                    else Icon(if (transfers[entry.id] == "done") Icons.Default.CheckCircle else Icons.Default.ChevronRight,null)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val accentMarks = Regex("\\p{M}+")
private fun searchKey(value: String) = java.text.Normalizer.normalize(value.trim(), java.text.Normalizer.Form.NFD)
    .replace(accentMarks, "").lowercase()

@Composable
internal fun GameDetails(t: Labels, game: Cartridge, releases: List<Release>, close: () -> Unit,
    cover: () -> Unit, play: () -> Unit, themes: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { RomLibrary(context).prefs }
    val release = releases.find { it.id == prefs.getString("release-"+game.id,null) }
    var edit by remember { mutableStateOf(false) }
    var year by rememberSaveable { mutableStateOf(prefs.getString("year-"+game.id,null) ?: release?.year.orEmpty()) }
    var genre by rememberSaveable { mutableStateOf(prefs.getString("genre-"+game.id,null) ?: release?.genre.orEmpty()) }
    var description by rememberSaveable { mutableStateOf(prefs.getString("about-"+game.id,null) ?: release?.description.orEmpty()) }
    AlertDialog(onDismissRequest = close, title = { Text(game.displayName) },text = {
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(8.dp)) {
            game.cover?.let { AsyncImage(it,null,Modifier.fillMaxWidth().height(132.dp)) }
            Text(game.type.uppercase()+"  ·  "+android.text.format.Formatter.formatFileSize(context,game.file.length()))
            if (edit) {
                OutlinedTextField(year,{ year = it.filter(Char::isDigit).take(4) },label = { Text(t("Année","Year")) })
                OutlinedTextField(genre,{ genre = it.take(40) },label = { Text("Genre") })
                OutlinedTextField(description,{ description = it.take(1000) },label = { Text("Description") })
            } else {
                Text(listOf(year,genre,description).filter { it.isNotBlank() }.joinToString("\n").ifEmpty { t("Fiche à compléter","Add game information") })
                TextButton({ edit = true }) { Text(t("Modifier la fiche","Edit details")) }
                Rating(t,prefs,release?.slug ?: game.id)
                TextButton(cover) { Text(t("Modifier la jaquette","Change artwork")) }
                TextButton(themes) { Text(t("Thème des commandes","Controller skin")) }
                if (game.type == "nds") WiimmfiPlayers(t,game)
            }
        }
    },confirmButton = {
        Button({
            if (edit) {
                prefs.edit().putString("year-"+game.id,year).putString("genre-"+game.id,genre)
                    .putString("about-"+game.id,description).apply()
                edit = false
            } else play()
        },enabled = !edit || year.isEmpty() || year.length == 4) { Text(if (edit) t("Enregistrer","Save") else t("Jouer","Play")) }
    },dismissButton = { TextButton(close) { Text(t.close) } })
}
