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

import android.content.Intent
import android.provider.DocumentsContract
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch

@Composable
internal fun CaptureGallery(t: Labels, close: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var revision by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<Pair<Uri, String>?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var newest by remember { mutableStateOf(true) }
    val captures by produceState<Result<List<Pair<Uri, String>>>?>(null, revision) {
        value = null
        value = withContext(Dispatchers.IO) { runCatching { MochiFiles(context.applicationContext).captures() } }
    }
    fun back() {
        if (selected == null) close() else selected = null
    }
    Dialog(::back, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val photo = selected
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(::back) { Icon(Icons.Default.Close, t.close) }
                    Text(t("Captures", "Screenshots"), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                    if (photo == null) {
                        IconButton({ newest = !newest }) {
                            Icon(if (newest) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward, t("Inverser le tri","Reverse order"))
                        }
                        IconButton({ revision++ }) { Icon(Icons.Default.Refresh, t("Actualiser","Refresh")) }
                    } else {
                        IconButton({
                            runCatching {
                                val share = Intent(Intent.ACTION_SEND).setType("image/png")
                                    .putExtra(Intent.EXTRA_STREAM, photo.first).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                context.startActivity(Intent.createChooser(share, null))
                            }.onFailure { error = true }
                        }) { Icon(Icons.Default.Share, t("Partager","Share")) }
                        IconButton({ deleting = true }) { Icon(Icons.Default.Delete, t("Supprimer","Delete")) }
                    }
                }
                if (error) Text(t("Action impossible. Vérifie les autorisations du dossier.", "Check folder access and try again."),
                    color = MaterialTheme.colorScheme.error)
                val result = captures
                val files = result?.getOrNull()
                when {
                    photo != null -> {
                        AsyncImage(photo.first, photo.second, Modifier.fillMaxWidth().weight(1f), contentScale = ContentScale.Fit)
                        Text(photo.second, Modifier.padding(bottom = 16.dp), maxLines = 2)
                    }
                    result == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    files == null -> Text(t("Choisis un dossier dans Paramètres → Stockage.", "Choose a folder in Settings → Storage."))
                    files.isEmpty() -> Text(t("Utilise Capture dans le menu en jeu.", "Use Screenshot in the game menu."))
                    else -> {
                        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                            shape = MaterialTheme.shapes.extraLarge, placeholder = { Text(t.search) })
                        val list = files.filter { searchKey(it.second).contains(searchKey(query)) }
                        if (list.isEmpty()) Text(t("Aucun résultat","No results"))
                        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(if (newest) list else list.asReversed(), key = { it.first }) { entry ->
                                Card({ selected = entry; error = false }, Modifier.fillMaxWidth()) {
                                    AsyncImage(entry.first, null, Modifier.fillMaxWidth().height(188.dp), contentScale = ContentScale.Fit)
                                    Text(entry.second, Modifier.padding(12.dp), style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (deleting) selected?.let { photo ->
            AlertDialog(onDismissRequest = { deleting = false },
                title = { Text(t("Supprimer cette capture ?", "Delete screenshot?")) },
                text = { Text(photo.second) },
                confirmButton = { TextButton({
                    deleting = false
                    selected = null
                    scope.launch {
                        error = !withContext(Dispatchers.IO) {
                            runCatching { DocumentsContract.deleteDocument(context.contentResolver, photo.first) }.getOrDefault(false)
                        }
                        revision++
                    }
                }) { Text(t("Supprimer","Delete")) } },
                dismissButton = { TextButton({ deleting = false }) { Text(t("Annuler","Cancel")) } })
        }
    }
}
