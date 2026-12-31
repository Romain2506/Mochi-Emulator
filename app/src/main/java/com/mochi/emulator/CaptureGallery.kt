package com.mochi.emulator

import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun CaptureGallery(t: Labels, close: () -> Unit) {
    val context = LocalContext.current
    val captures by produceState<Result<List<Pair<Uri, String>>>?>(null) {
        value = withContext(Dispatchers.IO) { runCatching { MochiFiles(context.applicationContext).captures() } }
    }
    AlertDialog(onDismissRequest = close, title = { Text(t("Captures d’écran", "Screenshots")) },
        text = {
            val result = captures
            val files = result?.getOrNull()
            when {
                result == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                files == null -> Text(t("Vérifie l’accès au dossier Mochi dans Paramètres → Stockage.",
                    "Check access to the Mochi folder in Settings → Storage."))
                files.isEmpty() -> Text(t("Les captures réalisées en jeu apparaîtront ici après la configuration du dossier Mochi.",
                    "In-game screenshots appear here after the Mochi folder is set up."))
                else -> LazyColumn(Modifier.heightIn(max = 350.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(files, key = { it.first }) { (uri, name) ->
                        AsyncImage(uri, name, Modifier.fillMaxWidth().height(160.dp), contentScale = ContentScale.Fit)
                    }
                }
            }
        },
        confirmButton = { TextButton(close) { Text(t.close) } })
}
