package com.mochi.emulator

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.util.AtomicFile
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal data class ImportSummary(var accepted: Int = 0, var rejected: Int = 0, var coversFailed: Int = 0)

internal fun RomLibrary.importFolder(tree: Uri): ImportSummary {
    require(tree.scheme == "content")
    val queue = ArrayDeque<String>()
    queue.add(if (DocumentsContract.isDocumentUri(context, tree)) DocumentsContract.getDocumentId(tree)
        else DocumentsContract.getTreeDocumentId(tree))
    val visited = hashSetOf<String>()
    val summary = ImportSummary()
    var entries = 0
    while (queue.isNotEmpty()) {
        val folder = queue.removeFirst()
        if (!visited.add(folder)) continue
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, folder)
        val images = mutableMapOf<String, Uri>()
        val games = mutableListOf<Pair<String, Uri>>()
        val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE)
        context.contentResolver.query(children, columns, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                require(++entries <= 10000) { "Too many entries" }
                val id = cursor.getString(0) ?: continue
                if (cursor.getString(2) == Document.MIME_TYPE_DIR) { queue.add(id); continue }
                val name = cursor.getString(1)?.lowercase() ?: continue
                val uri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
                val stem = name.substringBeforeLast('.')
                val ext = name.substringAfterLast('.', "")
                if (ext in RomFormat.limits || ext == "zip") games.add(stem to uri)
                else if (ext in listOf("png", "jpg", "jpeg", "webp")) images[stem] = uri
            }
        } ?: error("Cannot list directory")
        for ((stem, uri) in games) {
            val id = try { import(uri) } catch (_: Exception) { summary.rejected++; continue }
            summary.accepted++
            val cover = images[stem] ?: continue
            if (!coverFile(context, id).exists()) {
                try { setCover(context, id, cover) } catch (_: Exception) { summary.coversFailed++ }
            }
        }
    }
    return summary
}

internal fun coverFile(context: Context, id: String): File {
    require(id.matches(Regex("[0-9a-f]{64}")))
    return File(context.noBackupFilesDir, "$id.cover")
}

internal fun setCover(context: Context, id: String, uri: Uri) {
    require(uri.scheme == "content")
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    fun decode() = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    decode()
    require(opts.outWidth in 1..16384 && opts.outHeight in 1..16384)
    opts.inJustDecodeBounds = false
    while (maxOf(opts.outWidth, opts.outHeight) / opts.inSampleSize.coerceAtLeast(1) > 768)
        opts.inSampleSize = opts.inSampleSize.coerceAtLeast(1) * 2
    synchronized(CoverSearch::class.java) { saveCover(coverFile(context, id), requireNotNull(decode())) }
}

private fun saveCover(file: File, image: Bitmap) {
    val target = AtomicFile(file)
    val out = target.startWrite()
    try {
        check(image.compress(Bitmap.CompressFormat.PNG, 100, out))
        target.finishWrite(out)
    } catch (e: Exception) {
        target.failWrite(out)
        throw e
    } finally { image.recycle() }
}

// DS banners contain 4x4 tiles with 4-bit palette indices.
internal fun extractBanner(rom: File, dest: File) {
    RandomAccessFile(rom, "r").use { input ->
        input.seek(0x68)
        val offset = Integer.reverseBytes(input.readInt()).toLong()
        if (offset < 512 || offset + 0x240 > input.length()) return
        input.seek(offset + 32)
        val raw = ByteArray(544)
        input.readFully(raw)
        val data = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
        val pixels = IntArray(1024)
        for (i in pixels.indices) {
            val x = i % 32
            val y = i / 32
            val pos = ((y / 8) * 4 + x / 8) * 32 + y % 8 * 4 + x % 8 / 2
            val index = (raw[pos].toInt() ushr (x % 2 * 4)) and 15
            if (index == 0) continue
            val color = data.getShort(512 + index * 2).toInt()
            fun channel(shift: Int) = ((color ushr shift) and 31) * 255 / 31
            pixels[i] = android.graphics.Color.rgb(channel(0), channel(5), channel(10))
        }
        if (pixels.any { it != 0 }) saveCover(dest, Bitmap.createBitmap(pixels, 32, 32, Bitmap.Config.ARGB_8888))
    }
}


// Match locally. Only request catalogue paths, never ROM bytes or arbitrary user filenames.
internal fun fetchPublicData(url: String): ByteArray {
    val request = java.net.URL(url).openConnection() as javax.net.ssl.HttpsURLConnection
    try {
        request.instanceFollowRedirects = false
        request.connectTimeout = 5000
        request.readTimeout = 15000
        if (request.responseCode != 200) throw java.io.IOException("HTTP ${request.responseCode}")
        val bytes = java.io.ByteArrayOutputStream()
        request.inputStream.use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(count > 0 && bytes.size() + count <= 4194304)
                bytes.write(buffer, 0, count)
            }
        }
        return bytes.toByteArray()
    } finally { request.disconnect() }
}

internal class CoverSearch(private val context: Context) {
    private val gbaPaths by lazy {
        context.assets.open("gba-covers.txt").bufferedReader().useLines { lines ->
            lines.associate { it.substringBefore(' ') to it.substringAfter(' ') }
        }
    }

    private fun cartridgeCover(game: Cartridge): String? {
        if (game.type != "gba" || game.file.length() < 0xb0) return null
        val code = RandomAccessFile(game.file, "r").use { input ->
            input.seek(0xac)
            ByteArray(4).also { input.readFully(it) }.toString(Charsets.US_ASCII)
        }
        return gbaPaths[code]
    }

    private val indices = mutableMapOf<String, CoverIndex>()
    private fun catalogue(type: String, base: String): CoverIndex = indices.getOrPut(type) {
        val cache = File(context.cacheDir, "covers-$type.txt")
        if (cache.isFile && System.currentTimeMillis() - cache.lastModified() in 0L..604800000L) {
            CoverIndex(cache.readLines())
        } else {
            val html = fetchPublicData(base).toString(Charsets.UTF_8)
            val names = Regex("""href="([^"/]+)\.png"""").findAll(html)
                .map { it.groupValues[1] }.filter { it.length in 1..512 && it.none { c -> c in "/?#\\\r\n" } }.toList()
            require(names.isNotEmpty())
            runCatching { cache.writeText(names.joinToString("\n")) }
            CoverIndex(names)
        }
    }

    fun download(game: Cartridge, title: String, replace: Boolean = false): Boolean {
        if (!context.canDownload(RomLibrary(context).prefs.getBoolean("catalogWifi",false))) return false
        val system = when (game.type) {
            "gb" -> "Game Boy"
            "gbc" -> "Game Boy Color"
            "gba" -> "Game Boy Advance"
            "nds" -> "Nintendo DS"
            else -> return false
        }
        val base = "https://thumbnails.libretro.com/" + Uri.encode("Nintendo - $system") + "/Named_Boxarts/"
        val library = RomLibrary(context)
        val codeMatch = if (replace) null else cartridgeCover(game)
        fun byTitle(): String? {
            val index = catalogue(game.type, base)
            return index.best(title) ?: if (!replace) index.best(game.displayName) else null
        }
        val name = codeMatch ?: byTitle() ?: return false
        if (!context.canDownload(library.prefs.getBoolean("catalogWifi",false))) return false
        val repo = "Nintendo_-_" + system.replace(' ', '_')
        val raw = try {
            fetchPublicData("https://raw.githubusercontent.com/libretro-thumbnails/$repo/master/Named_Boxarts/$name.png")
        } catch (_: java.io.IOException) {
            if (!context.canDownload(library.prefs.getBoolean("catalogWifi", false))) return false
            fetchPublicData(base + name + ".png")
        }
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(raw, 0, raw.size, opts)
        require(opts.outMimeType == "image/png" && opts.outWidth in 1..4096 && opts.outHeight in 1..4096)
        opts.inJustDecodeBounds = false
        opts.inSampleSize = 1
        while (maxOf(opts.outWidth, opts.outHeight) / opts.inSampleSize > 768) opts.inSampleSize *= 2
        val dest = coverFile(context, game.id)
        val image = requireNotNull(BitmapFactory.decodeByteArray(raw, 0, raw.size, opts))
        synchronized(CoverSearch::class.java) {
            if (!replace && dest.exists()) { image.recycle(); return false }
            saveCover(dest, image)
        }
        return true
    }
}

internal fun Context.canDownload(wifiOnly: Boolean): Boolean {
    val manager = getSystemService(ConnectivityManager::class.java) ?: return false
    val network = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
    return network.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        (!wifiOnly || network.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) && !network.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR))
}
