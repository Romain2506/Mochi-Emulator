package com.mochi.emulator

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import org.json.JSONObject
import java.io.*
import java.util.zip.*

internal data class Skin(val name: String, val scene: Int, val sky: Int, val base: Int, val keys: Int,
    val action: Int, val image: File? = null, val square: Boolean = false) {
    fun json() = JSONObject().put("name", name).put("scene", scene).put("sky", sky)
        .put("base", base).put("keys", keys).put("action", action).put("square", square)
}

internal val collections = listOf("Mochi", "Console", "Crystal", "Japon", "Cosmos", "Nature", "Arcade", "Pixel", "Minimal", "Rétro")
internal val skins = buildList {
    val names = listOf("Pêche|Fraise|Matcha|Myrtille", "Indigo|Titane|Framboise|Azur",
        "Améthyste|Lagune|Quartz|Opale", "Sakura|Fuji|Kyoto|Tokyo",
        "Orion|Vénus|Andromède|Éclipse", "Océan|Forêt|Dune|Corail",
        "Éclair|Lave|Laser|Néon", "Prairie|Port|Crépuscule|Alpage",
        "OLED|Brume|Encre|Neige", "Synthwave|Cassette|VHS|Disco")
    val palettes = listOf(
        "ffe9f4 ffa8a0 57234e b73262|fff0f8 fa799c 612048 a3264c|e2f5cf 98d9b2 245446 98602a|eee0ff c6aaff 392653 7941ac",
        "897cf5 47408d 232048 922854|e1e4ef 939bab 263045 9e294c|ffbacc c85583 471934 742054|9ccffa 4784df 1b285b 752250",
        "dac5ff 6a48ad 332254 672692|affff3 2395af 143658 9b3864|ffe3ef d283aa 492948 983771|ddfffe 9494db 2b3368 6c3994",
        "ffd1df ef92b9 512543 99355d|b6e4ff 507cc1 192951 a4334e|ffd298 d55868 452343 782956|291744 864094 29183e b02661",
        "101933 513893 302852 8e3f81|632768 f88674 401937 9b264c|112950 2588ac 1b2342 6d359a|04060d 35384d 262941 903c64",
        "7edbe7 15548f 123657 86467c|cceab2 277760 173f39 954333|ffdfa2 d98654 592f34 982e36|ffe9c6 f58977 583345 993956",
        "fff495 f5ac34 393146 972947|ff9a43 6f151d 341824 99232a|47e6de 214d8f 132949 853e98|f588ff 59257a 2a1541 9f2367",
        "adf6d2 55a277 224939 96402c|a6dcff 4584c8 253765 853552|ffb17a 734380 392655 a32751|d3eaff 7bbbc9 203c55 843052",
        "000000 000000 292936 70418b|dee4ed dee4ed 404657 465e96|161927 161927 303755 703d81|fffafb fffafb 4e4553 913647",
        "301967 e356bc 261647 86295e|ffd6ad 7775bb 292649 a63446|092942 10828d 092237 993965|9332bb f09b73 3b175b 8d2259")
    for ((scene, group) in names.withIndex()) {
        val colors = palettes[scene].split('|')
        group.split('|').forEachIndexed { index, name ->
            val c = colors[index].split(' ').map { it.toInt(16) or 0xff000000.toInt() }
            add(Skin(name, scene, c[0], c[1], c[2], c[3], square = scene in listOf(1,7,9)))
        }
    }
}

internal fun Context.skinDir() = File(noBackupFilesDir, "skins")
internal fun parseSkin(json: JSONObject, image: File?): Skin {
    fun color(key: String) = json.getInt(key) or 0xff000000.toInt()
    return Skin(json.getString("name").filterNot { it.isISOControl() }.take(32),
        json.getInt("scene").coerceIn(collections.indices), color("sky"), color("base"),
        color("keys"), color("action"), image, json.optBoolean("square"))
}

internal fun Context.skin(prefs: SharedPreferences, id: String): Skin {
    val stored = prefs.getString("design-$id", null)
    if (stored != null && id.matches(Regex("[a-f0-9-]{36}"))) {
        val file = File(skinDir(), "$id.png")
        runCatching { return parseSkin(JSONObject(stored), file.takeIf { it.isFile }) }
    }
    return skins.find { it.name == id } ?: skins.first()
}

internal fun SharedPreferences.skinKey(game: Cartridge): String =
    getString("skin-" + game.id, null) ?: getString("skin-" + game.type, null)
        ?: getString("skin-all", null) ?: skins.first().name

internal fun Context.saveSkin(prefs: SharedPreferences, skin: Skin, bytes: ByteArray? = null): String {
    val id = java.util.UUID.randomUUID().toString()
    val file = File(skinDir(), "$id.png")
    if (bytes != null || skin.image != null) {
        check(file.parentFile!!.isDirectory || file.parentFile!!.mkdirs())
        try {
            if (bytes != null) {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                require(options.outMimeType in listOf("image/png","image/jpeg","image/webp"))
                require(options.outWidth in 1..8192 && options.outHeight in 1..8192)
                options.inSampleSize = 1
                while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > 1600) options.inSampleSize *= 2
                options.inJustDecodeBounds = false
                val bitmap = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options))
                try {
                    file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                } finally { bitmap.recycle() }
            } else requireNotNull(skin.image).copyTo(file)
        } catch (e: Exception) { file.delete(); throw e }
    }
    prefs.edit().putString("design-$id", skin.json().toString()).apply()
    runCatching { MochiFiles(this).exportSkin(id,skin.copy(image = file.takeIf { it.isFile })) }
        .onFailure { android.util.Log.w("Mochi", "Theme mirror unavailable") }
    return id
}

internal fun Context.importSkin(uri: Uri, prefs: SharedPreferences, base: Skin): String {
    val bytes = readDocument(uri, 16 * 1024 * 1024)
    if (bytes.size < 2 || bytes[0].toInt() != 80 || bytes[1].toInt() != 75)
        return saveSkin(prefs, base.copy(name = "Photo", image = null), bytes)
    var manifest: JSONObject? = null
    var image: ByteArray? = null
    var delta = false
    ZipInputStream(bytes.inputStream()).use { zip ->
        var budget = 16 * 1024 * 1024
        var entries = 0
        while (true) {
            val entry = zip.nextEntry ?: break
            require(++entries <= 40)
            val name = entry.name
            require(!name.startsWith("/") && ".." !in name && '\\' !in name)
            val png = name.endsWith(".png", true) && !name.startsWith("__MACOSX")
            val data = ByteArrayOutputStream()
            val buffer = ByteArray(16384)
            while (true) {
                val n = zip.read(buffer)
                if (n < 0) break
                budget -= n
                require(budget >= 0)
                if (png || name == "skin.json") data.write(buffer, 0, n)
            }
            if (name == "info.json") delta = true
            if (name == "skin.json") {
                require(data.size() < 4096)
                manifest = JSONObject(data.toString("UTF-8"))
            }
            if (png && (image == null || name == "background.png" || "portrait" in name.lowercase()))
                image = data.toByteArray()
        }
    }
    val skin = manifest?.let { parseSkin(it, null) } ?: run {
        require(delta && image != null)
        base.copy(name = "Delta · PNG", image = null)
    }
    return saveSkin(prefs, skin, image)
}

internal fun Skin.export(output: OutputStream) {
    ZipOutputStream(output).use { zip ->
        zip.putNextEntry(ZipEntry("skin.json"))
        zip.write(json().toString().toByteArray())
        zip.closeEntry()
        image?.let {
            zip.putNextEntry(ZipEntry("background.png"))
            it.inputStream().use { input -> input.copyTo(zip) }
            zip.closeEntry()
        }
    }
}

internal val LocalSkin = staticCompositionLocalOf { skins.first() }

@Composable
internal fun SkinBackground(skin: Skin, modifier: Modifier) {
    if (skin.image != null) {
        AsyncImage(skin.image, null, modifier, contentScale = ContentScale.Crop)
        return
    }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val ink = Color(skin.keys).copy(alpha = .22f)
        val light = Color.White.copy(alpha = .55f)
        drawRect(Brush.verticalGradient(listOf(Color(skin.sky), Color(skin.base))))
        when (skin.scene) {
            0 -> repeat(9) { drawCircle(light.copy(alpha = .23f), w * (.12f + it % 3 * .06f),
                Offset(w * (it * .39f % 1f), h * (it * .68f % 1f))) }
            1 -> repeat(6) { drawRoundRect(ink, Offset(w*.7f + it*w*.04f, h*.86f), Size(w*.018f,h*.1f), CornerRadius(w*.009f)) }
            2 -> repeat(18) {
                val x = w * (it * .63f % 1f)
                val y = h * (it * .27f % 1f)
                drawPath(Path().apply { moveTo(x,y); lineTo(x+w*.38f,y-h*.17f); lineTo(x+w*.12f,y+h*.32f); close() },
                    light.copy(alpha = .12f))
            }
            3, 5 -> {
                drawCircle(light, minOf(w,h)*.15f, Offset(w*.68f,h*.53f))
                repeat(4) { i ->
                    val y = h * (.72f + i*.08f)
                    drawPath(Path().apply {
                        moveTo(0f,y)
                        quadraticBezierTo(w*.23f,y-h*.32f,w*.46f,y-h*.09f)
                        quadraticBezierTo(w*.76f,y+h*.12f,w,y-h*.15f)
                        lineTo(w,h); lineTo(0f,h); close()
                    }, ink)
                }
                if (skin.scene == 3) repeat(28) {
                    drawOval(light, Offset(w*(it*.39f%1f),h*(it*.618f%1f)), Size(w*.025f,w*.012f))
                }
            }
            4 -> {
                repeat(72) { drawCircle(light, w*(.001f+it%3*.0015f), Offset(w*(it*.6331f%1f),h*(it*.271f%1f))) }
                drawCircle(light, minOf(w,h)*.18f, Offset(w*.65f,h*.63f))
                drawOval(ink, Offset(w*.38f,h*.63f), Size(w*.54f,h*.045f))
            }
            6 -> repeat(12) { drawLine(ink, Offset(0f,h*it/10),Offset(w,h*(it-3)/10),h*.028f) }
            7 -> repeat(24) {
                val y = h*(.68f+(it*7%11)*.024f)
                drawRect(ink,Offset(w*it/24,y),Size(w/24+1,h-y))
                drawRect(light,Offset(w*it/24,y),Size(w/24+1,h*.012f))
            }
            9 -> {
                drawCircle(light, minOf(w,h)*.19f, Offset(w*.5f,h*.58f))
                repeat(12) {
                    drawLine(ink,Offset(0f,h*(.64f+it*it*.003f)),Offset(w,h*(.64f+it*it*.003f)),2f)
                    drawLine(ink,Offset(w*it/11,h*.64f),Offset(w*(it/5.5f-.5f),h),2f)
                }
            }
        }
    }
}
