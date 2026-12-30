package com.mochi.emulator

import android.content.Context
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
    saveCover(coverFile(context, id), requireNotNull(decode()))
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

// A title is sent only after the user chooses the online cover action.
internal fun downloadCover(context: Context, game: Cartridge, title: String): Boolean {
    val system = when (game.type) {
        "gb" -> "Game_Boy"
        "gbc" -> "Game_Boy_Color"
        "gba" -> "Game_Boy_Advance"
        "nds" -> "Nintendo_DS"
        else -> return false
    }
    val stem = title.trim().replace(Regex("[^\\p{L}\\p{N} ()+.,!'_-]"), "_")
    require(stem.length in 1..160)
    val names = if ('(' in stem) listOf(stem) else listOf(stem, "$stem (France)", "$stem (Europe)", "$stem (USA)")
    for (name in names) {
        val url = java.net.URL("https://raw.githubusercontent.com/libretro-thumbnails/Nintendo_-_$system/master/Named_Boxarts/${Uri.encode(name)}.png")
        val request = url.openConnection() as javax.net.ssl.HttpsURLConnection
        try {
            request.instanceFollowRedirects = false
            request.connectTimeout = 5000
            request.readTimeout = 6000
            if (request.responseCode == 404) continue
            require(request.responseCode == 200)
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
            val raw = bytes.toByteArray()
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(raw, 0, raw.size, opts)
            require(opts.outMimeType == "image/png" && opts.outWidth in 1..4096 && opts.outHeight in 1..4096)
            opts.inJustDecodeBounds = false
            opts.inSampleSize = 1
            while (maxOf(opts.outWidth, opts.outHeight) / opts.inSampleSize > 768) opts.inSampleSize *= 2
            val bitmap = requireNotNull(BitmapFactory.decodeByteArray(raw, 0, raw.size, opts))
            saveCover(coverFile(context, game.id), bitmap)
            return true
        } finally { request.disconnect() }
    }
    return false
}
