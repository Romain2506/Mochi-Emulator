package com.mochi.emulator

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.RandomAccessFile

// Compatibility notes from the supplied Wiimmfi table. Counts change and must not be cached here.
private val notes = mapOf(
    "AMC" to "AMCJ · Mario Kart DS",
    "C24" to "C24J · Phantasy Star Zero",
    "CS3" to "CS3P · Sonic & SEGA All-Stars Racing",
    "BXS" to "BXSJ · Sonic Colors",
    "CFI" to "CFIJ · Final Fantasy Crystal Chronicles",
    "VDE" to "VDEE · Fossil Fighters: Champions",
    "IRA" to "IRAJ · Pokémon Black / White",
    "ADA" to "ADAJ · Pokémon Diamond / Pearl / Platinum / HeartGold / SoulSilver",
)

@Composable
internal fun WiimmfiPlayers(t: Labels, game: Cartridge) {
    val context = LocalContext.current
    val code by produceState("",game.id) {
        value = withContext(Dispatchers.IO) {
            runCatching { RandomAccessFile(game.file,"r").use { file ->
                file.seek(12)
                val bytes = ByteArray(4)
                file.readFully(bytes)
                String(bytes,Charsets.US_ASCII)
            } }.getOrDefault("")
        }
    }
    var count by remember(game.id) { mutableStateOf<Int?>(null) }
    var checked by remember(game.id) { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Text(support(code,t),style = MaterialTheme.typography.bodyMedium)
    if (checked) Text(count?.let { t("$it en ligne au dernier relevé","$it online at last check") }
        ?: t("Nombre indisponible. Consulte la page Wiimmfi.","Count unavailable. Open Wiimmfi."))
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton({
            loading = true
            scope.launch {
                count = withContext(Dispatchers.IO) {
                    runCatching { onlineCount(fetchPublicData("https://wiimmfi.de/stat").toString(Charsets.UTF_8),code) }.getOrNull()
                }
                checked = true
                loading = false
            }
        },enabled = !loading && code.length == 4) {
            if (loading) CircularProgressIndicator(Modifier.size(18.dp))
            else Text(t("Actualiser","Refresh"))
        }
        FilledTonalButton({
            val intent = Intent(Intent.ACTION_VIEW,Uri.parse("https://wiimmfi.de/stat"))
            intent.putExtras(android.os.Bundle().apply { putBinder("android.support.customtabs.extra.SESSION",null) })
            runCatching { context.startActivity(intent) }.onFailure {
                Toast.makeText(context,t("Navigateur indisponible","Browser unavailable"),Toast.LENGTH_SHORT).show()
            }
        }) { Text(t("Joueurs Wiimmfi","Wiimmfi players")) }
    }
}

private fun support(code: String, t: Labels): String {
    val group = when (val prefix = code.take(3)) {
        "IRB" -> "IRA"
        "APA", "CPU", "IPK", "IPG" -> "ADA"
        else -> prefix
    }
    val game = notes[group] ?: return t("Compatibilité à vérifier", "Compatibility unknown")
    val detail = when (group) {
        "IRA" -> t("Partiel · combats aléatoires et classés indisponibles", "Partial · random and ranked battles unavailable")
        "VDE" -> t("Partiel · restrictions régionales", "Partial · region locked")
        "CFI" -> t("Limité · messages entre amis indisponibles", "Limited · friend messages unavailable")
        "C24" -> t("Partiel · jeu libre indisponible", "Partial · free play unavailable")
        "ADA" -> t("Pris en charge · événements fixes", "Supported · fixed events")
        else -> t("Pris en charge", "Supported")
    }
    return "$game\n$detail"
}

@Composable
internal fun MultiplayerTab(t: Labels, games: List<Cartridge>, link: () -> Unit, play: (Cartridge) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { RomLibrary(context.applicationContext).prefs }
    var revision by remember { mutableIntStateOf(0) }
    var catalog by remember { mutableStateOf(false) }
    val multiplayer = prefs.getBoolean("multiplayer", true)
    val wifi = multiplayer && prefs.getBoolean("wfc", false)
    fun browse(path: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wiimmfi.de/$path"))
        // Open a browser-managed Custom Tab when supported.
        intent.putExtras(android.os.Bundle().apply { putBinder("android.support.customtabs.extra.SESSION", null) })
        runCatching { context.startActivity(intent) }.onFailure {
            Toast.makeText(context, t("Navigateur indisponible", "Browser unavailable"), Toast.LENGTH_SHORT).show()
        }
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.SportsEsports, null)
                    Text(t("Jouer ensemble", "Play together"), style = MaterialTheme.typography.headlineSmall)
                    Text(t("GB et GBC sur un téléphone, par Bluetooth ou sur le réseau. GBA sur deux appareils avec les jeux compatibles SIO Multi.",
                        "GB and GBC on one phone, Bluetooth or network. GBA on two devices for SIO Multi games."))
                    Button(onClick = link, enabled = multiplayer && games.any { it.type != "nds" && prefs.getBoolean("online-" + it.id, true) }) {
                        Text(t("Connecter deux joueurs", "Connect two players"))
                    }
                }
            }
        }
        item {
            Text("Nintendo DS · Wiimmfi", style = MaterialTheme.typography.titleLarge)
            Text(if (wifi) t("Choisis un jeu puis ouvre sa connexion WFC. Le serveur tiers reçoit les données de connexion.",
                "Select a game and open WFC. The external service receives connection data.")
                else t("Active Wiimmfi dans les paramètres pour jouer en ligne. Les choix par jeu sont conservés.",
                    "Enable Wiimmfi in settings to play online. Per-game choices are saved."))
            TextButton(onClick = { browse("stat") }) {
                Icon(Icons.Default.OpenInNew, null)
                Spacer(Modifier.width(6.dp))
                Text(t("Joueurs en ligne sur Wiimmfi", "Online players on Wiimmfi"))
            }
            TextButton(onClick = { catalog = !catalog }) { Text(t("Compatibilité indicative", "Compatibility guide")) }
            if (catalog) {
                for (id in notes.keys) Text(support(id, t), Modifier.padding(bottom = 10.dp), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { browse("stats/game/syachi2ds") }) { Text(t("Statistiques du jeu · syachi2ds", "Game stats · syachi2ds")) }
            }
        }
        items(games, key = { it.id }) { game ->
            val option = "online-" + game.id
            val enabled = remember(revision, option) { prefs.getBoolean(option, true) }
            val ds = game.type == "nds"
            val code by produceState("", game.id) {
                if (ds) value = withContext(Dispatchers.IO) {
                    runCatching { RandomAccessFile(game.file, "r").use {
                        it.seek(12)
                        val bytes = ByteArray(4)
                        it.readFully(bytes)
                        String(bytes, Charsets.US_ASCII).filter { c -> c.isLetterOrDigit() }
                    } }.getOrDefault("")
                }
            }
            Card {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (game.cover != null) AsyncImage(game.cover, null, Modifier.size(44.dp, 52.dp))
                        Text(game.title, Modifier.weight(1f).padding(horizontal = 8.dp), style = MaterialTheme.typography.titleMedium)
                        Switch(enabled, { prefs.edit().putBoolean(option, it).apply(); revision++ }, enabled = multiplayer)
                    }
                    if (ds) {
                        Text("DS · $code\n" + support(code, t), style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { play(game) }, enabled = wifi && enabled) { Text(t("Lancer", "Play")) }
                    } else Text(game.type.uppercase(), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
