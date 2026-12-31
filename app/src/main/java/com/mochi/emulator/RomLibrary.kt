package com.mochi.emulator

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

internal data class Cartridge(val file: File, val title: String, val favorite: Boolean, val played: Long, val cover: File? = null, val revision: Long = 0) {
    val type = file.extension
    val linkable = type == "gb" || type == "gbc"
    val id = file.nameWithoutExtension
}

internal object RomFormat {
    val limits = mapOf("gb" to 8, "gbc" to 8, "gba" to 32, "nds" to 512)

    fun validate(type: String, header: ByteArray, length: Long) {
        require(length in 192L..(limits.getValue(type) * 1048576L))
        fun byte(i: Int) = header[i].toInt() and 255
        fun word(i: Int) = (0..3).sumOf { byte(i + it).toLong() shl (8 * it) }
        when (type) {
            "gb", "gbc" -> {
                require(length >= 32768 && length % 16384 == 0L)
                val sum = (0x134..0x14c).fold(0) { n, i -> n - byte(i) - 1 }
                require((sum and 255) == byte(0x14d))
            }
            "gba" -> {
                val sum = (0xa0..0xbc).fold(-0x19) { n, i -> n - byte(i) }
                require(byte(0xb2) == 0x96 && (sum and 255) == byte(0xbd))
            }
            "nds" -> {
                require(length >= 0x4000 && header.size >= 512 && byte(0x14) <= 12)
                if (byte(0x12) and 2 != 0) {
                    for (offset in listOf(0x1c0, 0x1d0)) {
                        require(word(offset) + word(offset + 12) <= length)
                    }
                }
                if (word(0x20) in 0x4000L..0x7fffL) require(word(0x20) + 2048 <= length)
                for (offset in listOf(0x20, 0x30)) {
                    val start = word(offset)
                    val size = word(offset + 12)
                    require(start >= 512 && size in 1..33554432L && start + ((size + 3) and -4L) <= length)
                }
            }
        }
    }
}

internal class RomLibrary(internal val context: Context) {
    private val dir = File(context.noBackupFilesDir, "cartridges")
    val prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE)

    fun removeCopy(game: Cartridge): Boolean {
        require(game.id.matches(Regex("[a-f0-9]{64}")) && game.type in RomFormat.limits)
        val file = File(dir, game.id + "." + game.type)
        require(file == game.file && file.canonicalFile.parentFile == dir.canonicalFile)
        return file.isFile && file.delete()
    }

    fun list(): List<Cartridge> = dir.listFiles().orEmpty().filter {
        it.isFile && it.extension in RomFormat.limits && it.nameWithoutExtension.matches(Regex("[a-f0-9]{64}"))
    }.map {
        val id = it.nameWithoutExtension
        val cover = coverFile(context, id).takeIf { file -> file.isFile }
            ?: File(dir, "$id.banner").takeIf { file -> file.isFile }
        Cartridge(it, prefs.getString("title-$id", null) ?: it.name,
            prefs.getBoolean("star-$id", false), prefs.getLong("played-$id", 0), cover, cover?.lastModified() ?: 0L)
    }.sortedWith(compareByDescending<Cartridge> { it.played }.thenBy { it.title.lowercase() })

    fun import(uri: Uri): String {
        require(uri.scheme == "content")
        val resolver = context.contentResolver
        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: error("No filename")
        val input = resolver.openInputStream(uri) ?: error("Unreadable document")
        return input.buffered().use { source ->
            if (name.substringAfterLast('.').equals("zip", true)) {
                ZipInputStream(source).use { zip ->
                    // Do not extract paths or decompress arbitrary extra entries.
                    var entry = zip.nextEntry
                    var count = 0
                    while (entry != null && entry.isDirectory && count++ < 16) entry = zip.nextEntry
                    copy(requireNotNull(entry).name, zip)
                }
            } else copy(name, source)
        }
    }


    private fun copy(name: String, input: InputStream): String {
        val type = name.substringAfterLast('.', "").lowercase()
        val limit = RomFormat.limits.getValue(type) * 1048576L
        val title = name.substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.')
            .replace(Regex("[\\p{Cc}\\p{Cf}]"), "").trim().take(100).ifEmpty { type.uppercase() }
        check(dir.isDirectory || dir.mkdirs())
        val temp = File.createTempFile("import-", ".part", dir)
        try {
            val hash = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(65536)
            val header = ByteArray(512)
            val budget = minOf(limit, dir.usableSpace - 64L * 1048576)
            var length = 0L
            temp.outputStream().use { output ->
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    require(length + n <= budget)
                    if (length < header.size) buffer.copyInto(header, length.toInt(), 0, minOf(n, header.size - length.toInt()))
                    output.write(buffer, 0, n)
                    hash.update(buffer, 0, n)
                    length += n
                }
            }
            RomFormat.validate(type, header, length)
            val id = hash.digest().joinToString("") { "%02x".format(it) }
            val dest = File(dir, "$id.$type")
            if (!dest.exists()) {
                check(temp.renameTo(dest))
                prefs.edit().putString("title-$id", title).apply()
            }
            if (type == "nds") {
                val banner = File(dir, "$id.banner")
                if (!banner.exists()) runCatching { extractBanner(dest, banner) }
            }
            return id
        } finally {
            if (temp.exists()) temp.delete()
        }
    }
}
