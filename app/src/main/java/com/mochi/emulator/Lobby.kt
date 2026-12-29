package com.mochi.emulator

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*

@Composable
internal fun Lobby(t: Labels, game: Cartridge, dismiss: () -> Unit, play: (Cable) -> Unit) {
    val context = LocalContext.current
    val adapter = remember { context.getSystemService(BluetoothManager::class.java)?.adapter }
    val scope = rememberCoroutineScope()
    var bluetooth by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<BluetoothDevice?>(null) }
    var devices by remember { mutableStateOf(emptyList<Pair<BluetoothDevice, String>>()) }
    var address by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var localAddresses by remember { mutableStateOf("") }
    var invite by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<Connection?>(null) }
    var error by remember { mutableStateOf(false) }
    val permission = Manifest.permission.BLUETOOTH_CONNECT

    fun refresh() {
        devices = emptyList()
        selected = null
        if (Build.VERSION.SDK_INT >= 31 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            error = true
            return
        }
        try {
            devices = adapter?.bondedDevices.orEmpty().map { it to ((it.name ?: "Bluetooth") + " · " + it.address.takeLast(5)) }
            error = devices.isEmpty()
        } catch (_: SecurityException) { error = true }
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }
    DisposableEffect(Unit) { onDispose { pending?.close() } }
    LaunchedEffect(pending) {
        val attempt = pending ?: return@LaunchedEffect
        delay(100000)
        if (pending === attempt) { attempt.close(); pending = null; invite = ""; error = true }
    }
    fun connect(host: Boolean) {
        val attempt = Connection()
        pending = attempt
        error = false
        val gba = game.type == "gba"
        scope.launch {
            try {
                val cable = withContext(Dispatchers.IO) {
                    if (bluetooth) {
                        if (Build.VERSION.SDK_INT >= 31 &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED)
                            throw SecurityException()
                        attempt.bluetooth(requireNotNull(adapter), requireNotNull(selected), host, gba)
                    } else attempt.direct(gba, address.trim(), if (host) null else code.trim()) { value ->
                        val addresses = runCatching {
                            java.net.NetworkInterface.getNetworkInterfaces().toList()
                                .flatMap { it.inetAddresses.toList() }
                                .filterIsInstance<java.net.Inet4Address>()
                                .filterNot { it.isLoopbackAddress || it.isLinkLocalAddress }
                                .mapNotNull { it.hostAddress }.joinToString(" · ")
                        }.getOrDefault("")
                        scope.launch {
                            if (pending === attempt) { invite = value; localAddresses = addresses }
                        }
                    }
                }
                if (pending === attempt) {
                    attempt.handOver()
                    pending = null
                    play(cable)
                } else cable.close()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (pending === attempt) { pending = null; invite = ""; error = true }
            } finally { attempt.close() }
        }
    }

    AlertDialog(onDismissRequest = dismiss, title = { Text(game.title, maxLines = 1) },
        confirmButton = { TextButton(onClick = dismiss) { Text(t.close) } },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(t("Câble Link expérimental. Choisissez des jeux compatibles sur les deux appareils. Le joueur 1 héberge.",
                    "Experimental Link Cable. Choose compatible games on each device. Player 1 hosts."))
                if (pending != null) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(t("En attente du partenaire…", "Waiting for partner…"))
                    if (invite.isNotEmpty()) {
                        Text(t("Envoie ton adresse et ce code en privé. Appui long pour copier.",
                            "Share your address and this code privately. Hold to copy."))
                        if (localAddresses.isNotBlank()) SelectionContainer { Text(localAddresses) }
                        SelectionContainer { Text(invite) }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(!bluetooth, { bluetooth = false; error = false }, { Text(t("Réseau", "Network")) })
                        FilterChip(bluetooth, {
                            bluetooth = true
                            if (Build.VERSION.SDK_INT >= 31 &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED)
                                request.launch(permission)
                            else refresh()
                        }, { Text("Bluetooth") })
                    }
                    if (bluetooth) {
                        Text(t("Associe les téléphones dans Android puis choisis celui de ton ami.",
                            "Pair both phones in Android, then select your friend's phone."))
                        devices.forEach { (device, title) ->
                            FilterChip(device == selected, { selected = device }, { Text(title) })
                        }
                    } else {
                        Text(t("Adresse IP ou nom de l’hôte accessible sur le port TCP 41762. Un réseau privé commun convient aussi à distance.",
                            "Host IP or hostname reachable on TCP port 41762. A shared private network also works remotely."))
                        OutlinedTextField(address, { address = it.take(253) }, singleLine = true,
                            label = { Text(t("Adresse pour rejoindre", "Host address")) })
                        OutlinedTextField(code, { code = it.take(80) }, singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            label = { Text(t("Code privé", "Private code")) })
                    }
                    if (error) Text(t("Connexion impossible. Vérifie le réseau, le code ou les appareils associés.",
                        "Connection failed. Check the network, code or paired devices."), color = MaterialTheme.colorScheme.error)
                    Button(onClick = { connect(true) }, enabled = !bluetooth || selected != null) {
                        Text(t("Héberger", "Host"))
                    }
                    OutlinedButton(onClick = { connect(false) },
                        enabled = if (bluetooth) selected != null else address.isNotBlank() && code.isNotBlank()) {
                        Text(t("Rejoindre", "Join"))
                    }
                }
            }
        })
}
