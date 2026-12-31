package com.mochi.emulator

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.net.URL
import javax.net.ssl.HttpsURLConnection

private const val homebrewUrl = "https://sanqui.rustedlogic.net/etc/2048.gb"
private const val homebrewSize = 32768
internal const val homebrewSha256 = "3ea2376b15b34bd26b10e6b31d2753bf8b086098dbdb5ee84d9c0f03d66d3d7f"

internal fun RomLibrary.downloadHomebrew(wifiOnly: Boolean): String {
    val cm = context.getSystemService(ConnectivityManager::class.java)
    val network = cm?.getNetworkCapabilities(cm.activeNetwork)
    require(network?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true)
    require(!wifiOnly || network.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))
    require(context.filesDir.usableSpace > homebrewSize * 12L / 10 + 64L * 1024 * 1024)
    val request = URL(homebrewUrl).openConnection() as HttpsURLConnection
    try {
        request.instanceFollowRedirects = false
        request.connectTimeout = 8000
        request.readTimeout = 8000
        require(request.responseCode == 200 && request.contentLength == homebrewSize)
        require(request.contentType?.substringBefore(';') == "application/octet-stream")
        val data = ByteArray(homebrewSize)
        java.io.DataInputStream(request.inputStream).use {
            it.readFully(data)
            require(it.read() == -1)
        }
        val hash = java.security.MessageDigest.getInstance("SHA-256").digest(data)
            .joinToString("") { "%02x".format(it) }
        require(hash == homebrewSha256)
        // The shared importer checks the cartridge header, deduplicates by SHA-256 and commits via a temporary file.
        return importAuthorRelease("2048.gb", data.inputStream())
    } finally { request.disconnect() }
}

@Composable
internal fun CatalogueDialog(t: Labels, busy: Boolean, installed: Boolean, wifiOnly: Boolean, onWifi: (Boolean) -> Unit, close: () -> Unit, download: () -> Unit) {
    AlertDialog(onDismissRequest = close, title = { Text(t("Catalogue", "Catalogue")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(t("Jeux indépendants distribués par leurs auteurs.", "Independent games distributed by their authors."))
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.large) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text("2048", style = MaterialTheme.typography.titleLarge)
                        Text("Game Boy · Sanqui · 32 Kio")
                        Text(t("Assemble les tuiles pour atteindre 2048.", "Merge tiles to reach 2048."))
                    }
                }
                Option(t("Wi-Fi uniquement", "Wi-Fi only"), wifiOnly, onWifi)
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = { Button(download, enabled = !busy) {
            Text(if (installed) t("Jouer", "Play") else t("Télécharger", "Download"))
        } },
        dismissButton = { TextButton(close) { Text(t.close) } })
}
