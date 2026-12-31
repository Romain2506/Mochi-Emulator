package com.mochi.emulator

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract as Docs
import android.provider.DocumentsContract.Document
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

internal class MochiFiles(private val context: Context) {
    companion object {
        private val copies = java.util.concurrent.Executors.newSingleThreadExecutor()
    }
    private val resolver = context.contentResolver
    private val prefs = RomLibrary(context).prefs
    val root get() = prefs.getString("mochiTree", null)?.let(Uri::parse)

    private fun directory(parent: Uri, name: String): Uri {
        val children = Docs.buildChildDocumentsUriUsingTree(parent, Docs.getDocumentId(parent))
        val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE)
        requireNotNull(resolver.query(children, columns, null, null, null)).use { cursor ->
            while (cursor.moveToNext()) {
                if (cursor.getString(1) == name && cursor.getString(2) == Document.MIME_TYPE_DIR)
                    return Docs.buildDocumentUriUsingTree(parent, cursor.getString(0))
            }
        }
        return requireNotNull(Docs.createDocument(resolver, parent, Document.MIME_TYPE_DIR, name))
    }

    fun configure(tree: Uri) {
        require(tree.scheme == "content")
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val base = Docs.buildDocumentUriUsingTree(tree, Docs.getTreeDocumentId(tree))
        val selected = resolver.query(base, arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: Docs.getTreeDocumentId(tree).substringAfterLast('/').substringAfterLast(':')
        val home = if (selected.equals("Mochi Emulator", ignoreCase = true)) base else directory(base, "Mochi Emulator")
        for (dir in listOf("ROMs", "Saves", "Captures", "Parametres", "Themes")) directory(home, dir)
        resolver.takePersistableUriPermission(tree, flags)
        val old = root
        prefs.edit().putString("mochiTree", home.toString()).apply()
        if (old != null && (old.authority != tree.authority || Docs.getTreeDocumentId(old) != Docs.getTreeDocumentId(tree))) {
            val oldTree = Docs.buildTreeDocumentUri(old.authority!!, Docs.getTreeDocumentId(old))
            runCatching { resolver.releasePersistableUriPermission(oldTree, flags) }
        }
    }

    // Only mirror files created by Mochi. Never adopt or overwrite an unrelated document by name.
    fun mirror(game: Cartridge, source: java.io.File, remove: Boolean = false) {
        val home = root ?: return
        val suffix = source.name.removePrefix(game.id)
        val key = "mirror/$home/${source.name}"
        copies.execute {
            try {
                if (home != root) return@execute
                val known = prefs.getString(key, null)?.let(Uri::parse)
                if (remove) {
                    if (known != null) {
                        check(Docs.deleteDocument(resolver, known))
                        prefs.edit().remove(key).remove("$key/hash").apply()
                    }
                    return@execute
                }
                if (!source.isFile) return@execute
                source.inputStream().use { input ->
                    val hash = if (suffix.endsWith(".sav")) {
                        val digest = java.security.MessageDigest.getInstance("SHA-256")
                        val buffer = ByteArray(32768)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            digest.update(buffer, 0, count)
                        }
                        input.channel.position(0)
                        android.util.Base64.encodeToString(digest.digest(), android.util.Base64.NO_WRAP)
                    } else null
                    val existing = known?.takeIf {
                        resolver.query(it, arrayOf(Document.COLUMN_DOCUMENT_ID), null, null, null)?.use { c -> c.moveToFirst() } == true
                    }
                    if (existing != null && hash != null && hash == prefs.getString("$key/hash", null)) return@execute
                    val title = game.title.replace(Regex("[^\\p{L}\\p{N} _.-]"), "_").take(60)
                    val target = existing ?: requireNotNull(Docs.createDocument(resolver, directory(home, "Saves"),
                        if (suffix.endsWith(".png")) "image/png" else "application/octet-stream",
                        "$title-${game.id.take(8)}$suffix"))
                    prefs.edit().putString(key, target.toString()).remove("$key/hash").apply()
                    requireNotNull(resolver.openOutputStream(target, "wt")).use { out -> input.copyTo(out, 65536) }
                    if (hash != null) prefs.edit().putString("$key/hash", hash).apply()
                }
            } catch (_: Exception) {
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    val message = if (prefs.getBoolean("fr", true)) "Échec de synchronisation du dossier Saves. Vérifie son accès."
                        else "Saves folder sync failed. Check folder access."
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun exportSkin(id: String, skin: Skin) {
        val home = root ?: return
        val directory = directory(home, "Themes")
        val target = requireNotNull(Docs.createDocument(resolver, directory, "application/octet-stream", "Mochi-$id.mochiskin"))
        skin.export(requireNotNull(resolver.openOutputStream(target)))
    }

    fun writeSettings(data: String) {
        val home = root ?: return
        val folder = directory(home, "Parametres")
        val key = "settingsBackup/$home"
        val known = prefs.getString(key, null)?.let(Uri::parse)
        val existing = known?.takeIf {
            resolver.query(it, arrayOf(Document.COLUMN_DOCUMENT_ID), null, null, null)?.use { c -> c.moveToFirst() } == true
        }
        val target = existing ?: requireNotNull(Docs.createDocument(resolver, folder, "application/json", "mochi-settings.json"))
        prefs.edit().putString(key, target.toString()).apply()
        requireNotNull(resolver.openOutputStream(target, "wt")).use { it.write(data.toByteArray(Charsets.UTF_8)) }
    }

    fun syncExisting() {
        for (game in RomLibrary(context).list()) {
            val state = if (game.linkable) ".mgba.state" else ".state"
            val suffixes = listOf("", ".1", ".2", ".3", ".auto")
            for (suffix in listOf(".sav") + suffixes.flatMap { listOf(state + it, state + it + ".png") }) {
                val file = java.io.File(context.noBackupFilesDir, game.id + suffix)
                if (file.isFile) mirror(game, file)
            }
        }
    }

    fun captures(): List<Pair<Uri, String>> {
        val folder = directory(requireNotNull(root), "Captures")
        val children = Docs.buildChildDocumentsUriUsingTree(folder, Docs.getDocumentId(folder))
        val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_LAST_MODIFIED)
        return requireNotNull(resolver.query(children, columns, null, null, null)).use { cursor ->
            buildList {
                var visited = 0
                while (cursor.moveToNext() && visited++ < 2500) {
                    val name = cursor.getString(1) ?: continue
                    if (!name.endsWith(".png", true)) continue
                    add(Triple(Docs.buildDocumentUriUsingTree(folder, cursor.getString(0)), name, cursor.getLong(2)))
                }
            }.sortedByDescending { it.third }.take(50).map { it.first to it.second }
        }
    }

    fun roms() = directory(requireNotNull(root), "ROMs")

    fun create(game: Cartridge, screenshot: Boolean): Uri {
        val folder = directory(requireNotNull(root), if (screenshot) "Captures" else "Saves")
        val title = game.title.replace(Regex("[^\\p{L}\\p{N} _.-]"), "_").take(60)
        val name = "$title-${game.id.take(8)}-${System.currentTimeMillis()}"
        return requireNotNull(Docs.createDocument(resolver, folder,
            if (screenshot) "image/png" else "application/octet-stream", name + if (screenshot) ".png" else ".sav"))
    }
}

internal fun Context.readDocument(uri: Uri, limit: Int): ByteArray {
    require(uri.scheme == "content")
    val output = ByteArrayOutputStream()
    requireNotNull(contentResolver.openInputStream(uri)).use { stream ->
        val buffer = ByteArray(8192)
        while (true) {
            val n = stream.read(buffer)
            if (n < 0) break
            require(n > 0 && output.size() + n <= limit)
            output.write(buffer, 0, n)
        }
    }
    return output.toByteArray()
}

@Composable
internal fun StorageSettings(t: Labels, introductory: Boolean = false, done: () -> Unit = {}) {
    val context = LocalContext.current
    val files = remember { MochiFiles(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(files.root != null) }
    var busy by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) scope.launch {
            busy = true
            val ok = withContext(Dispatchers.IO) { runCatching { files.configure(tree); files.syncExisting() }.isSuccess }
            busy = false
            enabled = files.root != null
            if (ok) done()
            Toast.makeText(context, if (ok) t("Dossier prêt", "Folder ready") else
                t("Impossible de créer les dossiers", "Cannot create folders"), Toast.LENGTH_SHORT).show()
        }
    }
    if (!introductory) Text("Mochi Emulator", style = MaterialTheme.typography.titleMedium)
    Text(t("À la racine du téléphone, crée « Mochi Emulator » dans Fichiers puis sélectionne ce dossier. Tu peux aussi choisir Documents pour le créer automatiquement.",
        "Create “Mochi Emulator” at the top level of internal storage in Files and select it here. Or choose Documents for automatic setup."),
        style = MaterialTheme.typography.bodySmall)
    if (!introductory) Text(t("Mochi crée ROMs, Saves, Captures et Parametres. Relance l’import après avoir ajouté des jeux.",
        "Mochi creates ROMs, Saves, Captures and Parametres. Scan again after adding games."))
    androidx.compose.foundation.layout.Row {
        OutlinedButton(enabled = !busy, onClick = { picker.launch(null) }) {
            Text(if (enabled) t("Changer de dossier", "Change folder") else t("Choisir le dossier", "Choose folder"))
        }
        if (introductory) TextButton(onClick = done) { Text(t("Plus tard", "Later")) }
    }
}
