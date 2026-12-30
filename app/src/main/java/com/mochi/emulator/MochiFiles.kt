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
        val home = directory(base, "Mochi Emulator")
        for (dir in listOf("ROMs", "Saves", "Captures")) directory(home, dir)
        resolver.takePersistableUriPermission(tree, flags)
        val old = root
        prefs.edit().putString("mochiTree", home.toString()).apply()
        if (old != null && (old.authority != tree.authority || Docs.getTreeDocumentId(old) != Docs.getTreeDocumentId(tree))) {
            val oldTree = Docs.buildTreeDocumentUri(old.authority!!, Docs.getTreeDocumentId(old))
            runCatching { resolver.releasePersistableUriPermission(oldTree, flags) }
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
internal fun StorageSettings(t: Labels) {
    val context = LocalContext.current
    val files = remember { MochiFiles(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(files.root != null) }
    var busy by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) scope.launch {
            busy = true
            val ok = withContext(Dispatchers.IO) { runCatching { files.configure(tree) }.isSuccess }
            busy = false
            enabled = files.root != null
            Toast.makeText(context, if (ok) t("Dossier prêt", "Folder ready") else
                t("Impossible de créer les dossiers", "Cannot create folders"), Toast.LENGTH_SHORT).show()
        }
    }
    Text("Mochi Emulator", style = MaterialTheme.typography.titleMedium)
    Text(t("Choisis un dossier parent pour créer ROMs, Saves et Captures dans Mochi Emulator. Lance l’import depuis la bibliothèque après avoir ajouté des ROM.",
        "Select a parent folder for Mochi Emulator/ROMs, Saves and Captures. Scan from the library after adding games."))
    OutlinedButton(enabled = !busy, onClick = { picker.launch(null) }) {
        Text(if (enabled) t("Changer de dossier", "Change folder") else t("Créer les dossiers", "Set up folders"))
    }
}
