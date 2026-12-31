package com.mochi.emulator

import android.app.job.*
import android.app.NotificationManager
import android.app.NotificationChannel
import android.app.PendingIntent
import androidx.core.app.NotificationCompat
import android.content.*
import android.net.NetworkCapabilities
import android.net.ConnectivityManager
import android.os.PersistableBundle
import android.os.Handler
import android.os.Looper
import java.io.*
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.ConcurrentHashMap
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject

internal class Release(private val data: JSONObject) {
    val title = data.getString("title")
    val slug = data.getString("slug")
    val platform = data.getString("platform")
    val genre = data.getString("genre")
    val author = data.getString("developer")
    val year = data.getString("year")
    val description = data.getString("description")
    val license = data.getString("license")
    val source = data.getString("source")
    val filename = data.getString("filename")
    val size = data.getLong("size")
    val id = data.getString("blob")
    val job = id.take(7).toInt(16)
    val version = filename.substringBeforeLast('.')
    private val repo = if (platform == "GBA") "gbadev-org/games/5959586dbc2faf0e4e60351bc5761242ebccae2d"
        else "gbdev/database/85f81ef3ab6f5a66ccf4ec2c6457b48026363ef0"
    private val root = "https://raw.githubusercontent.com/$repo/entries/$slug/"
    val url = root + android.net.Uri.encode(filename)
    val pictures = data.getJSONArray("pictures").let { list ->
        List(list.length()) { root + android.net.Uri.encode(list.getString(it)) }
    }
}

internal fun Context.releases() = assets.open("homebrew.json").bufferedReader().useLines { lines ->
    lines.filter { it.isNotBlank() }.map { Release(JSONObject(it)) }.toList()
}

internal fun Context.canDownload(wifiOnly: Boolean): Boolean {
    val manager = getSystemService(ConnectivityManager::class.java) ?: return false
    val network = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
    return network.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        (!wifiOnly || network.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) && !network.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR))
}

internal fun Context.downloadPrefs() = getSharedPreferences("transfers", Context.MODE_PRIVATE)

internal fun Context.queue(game: Release, pause: Boolean = false) {
    val scheduler = requireNotNull(getSystemService(JobScheduler::class.java))
    val prefs = downloadPrefs()
    if (pause) {
        prefs.edit().putString(game.id, "paused").apply()
        scheduler.cancel(game.job)
        return
    }
    if (scheduler.getPendingJob(game.job) != null) return
    val options = PersistableBundle().apply { putString("blob",game.id) }
    val job = JobInfo.Builder(game.job, ComponentName(this,GameTransfer::class.java))
        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
        .setExtras(options).setBackoffCriteria(30000,JobInfo.BACKOFF_POLICY_EXPONENTIAL).build()
    prefs.edit().putString(game.id, "queued").remove("retry-" + game.id).apply()
    if (scheduler.schedule(job) != JobScheduler.RESULT_SUCCESS) prefs.edit().putString(game.id,"error").apply()
}

// One origin for all releases. Serialize writes even when a stopped job is still unwinding.
class GameTransfer : JobService() {
    private val running = ConcurrentHashMap<Int, JobParameters>()
    private val main = Handler(Looper.getMainLooper())
    private companion object {
        val executor = Executors.newSingleThreadExecutor()
        var lastRequest = 0L
    }

    override fun onStartJob(params: JobParameters): Boolean {
        running[params.jobId] = params
        executor.execute {
            val prefs = downloadPrefs()
            val id = params.extras.getString("blob") ?: ""
            var retry = false
            try {
                val game = releases().first { it.id == id && it.job == params.jobId }
                if (running[params.jobId] !== params) return@execute
                fetch(game,params)
            } catch (_: InterruptedIOException) {
                retry = true
            } catch (_: Exception) {
                if (running[params.jobId] === params && prefs.getString(id,null) != "paused")
                    prefs.edit().putString(id,"error").apply()
            } finally {
                main.post {
                    if (running.remove(params.jobId,params)) jobFinished(params,retry)
                }
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running.remove(params.jobId,params)
        return downloadPrefs().getString(params.extras.getString("blob"),null) != "paused"
    }

    private fun notifyReady(game: Release, prefs: SharedPreferences) {
        if (!prefs.getBoolean("notifyDownloads",false)) return
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = "downloads"
        if (android.os.Build.VERSION.SDK_INT >= 26)
            manager.createNotificationChannel(NotificationChannel(channel,"Mochi",NotificationManager.IMPORTANCE_DEFAULT))
        val intent = Intent(this, MainActivity::class.java).putExtra("showRelease",game.id)
        val pending = PendingIntent.getActivity(this, game.job,intent,PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = NotificationCompat.Builder(this,channel)
            .setSmallIcon(android.R.drawable.stat_sys_download_done).setContentTitle(game.title)
            .setContentText(if (prefs.getBoolean("fr",true)) "Prêt à jouer" else "Ready to play")
            .setContentIntent(pending).setAutoCancel(true).build()
        manager.notify(game.job,notification)
    }

    private fun fetch(game: Release, params: JobParameters) {
        val prefs = downloadPrefs()
        val library = RomLibrary(applicationContext)
        val id = game.id
        fun checkNetwork() {
            if (running[params.jobId] !== params || prefs.getString(id,null) == "paused")
                throw InterruptedIOException()
            if (!canDownload(library.prefs.getBoolean("catalogWifi",false))) {
                prefs.edit().putString(id,"network").apply()
                throw InterruptedIOException()
            }
        }
        checkNetwork()
        val folder = File(noBackupFilesDir,"transfers")
        check(folder.isDirectory || folder.mkdirs())
        folder.listFiles()?.filter { it.extension == "part" && System.currentTimeMillis()-it.lastModified() > 604800000L }
            ?.forEach { it.delete() }
        val part = File(folder,"$id.part")
        if (folder.usableSpace <= game.size * 22 / 10 + 64L*1024*1024) {
            prefs.edit().putString(id,"space").apply()
            return
        }
        val etag = prefs.getString("etag-$id",null)?.takeIf { it.startsWith('"') && it.endsWith('"') }
        var offset = if (etag != null && part.length() in 1 until game.size) part.length() else 0L
        val wait = maxOf(lastRequest + 1000, prefs.getLong("next",0)) - System.currentTimeMillis()
        if (wait > 1000) throw InterruptedIOException()
        if (wait > 0) Thread.sleep(wait)
        checkNetwork()
        lastRequest = System.currentTimeMillis()
        val connection = URL(game.url).openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 10000
            connection.readTimeout = 15000
            connection.setRequestProperty("Accept-Encoding","identity")
            if (offset > 0) {
                connection.setRequestProperty("Range","bytes=$offset-")
                connection.setRequestProperty("If-Range",etag)
            }
            when (connection.responseCode) {
                200 -> offset = 0L
                206 -> check(offset > 0 && connection.getHeaderField("ETag") == etag &&
                    connection.getHeaderField("Content-Range") == "bytes $offset-${game.size-1}/${game.size}")
                429 -> {
                    val attempts = prefs.getInt("retry-$id",0)
                    check(attempts < 3)
                    val seconds = connection.getHeaderField("Retry-After")?.toLongOrNull() ?: (30L shl attempts)
                    prefs.edit().putLong("next",System.currentTimeMillis()+seconds.coerceIn(1,86400)*1000)
                        .putInt("retry-$id",attempts+1).apply()
                    throw InterruptedIOException()
                }
                else -> error("HTTP")
            }
            check(connection.contentType?.startsWith("text/", true) != true)
            check(connection.contentLengthLong == -1L || connection.contentLengthLong == game.size - offset)
            val blob = MessageDigest.getInstance("SHA-1")
            // Compare against the pinned Git object ID before the importer computes the library SHA-256.
            blob.update("blob ${game.size}\u0000".toByteArray())
            val buffer = ByteArray(32768)
            if (offset > 0) part.inputStream().use { input ->
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    blob.update(buffer,0,n)
                }
            }
            FileOutputStream(part,offset > 0).use { output ->
                prefs.edit().putString("etag-$id",connection.getHeaderField("ETag")).apply()
                connection.inputStream.use { input ->
                    var last = -1
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        checkNetwork()
                        offset += n
                        check(offset <= game.size)
                        output.write(buffer,0,n)
                        blob.update(buffer,0,n)
                        val percent = (100*offset/game.size).toInt()
                        if (last != percent) prefs.edit().putString(id,percent.toString()).apply()
                        last = percent
                    }
                }
            }
            if (offset != game.size || blob.digest().joinToString("") { "%02x".format(it) } != id) {
                part.delete()
                prefs.edit().putString(id,"integrity").apply()
                return
            }
            checkNetwork()
            val hash = part.inputStream().use { library.importAuthorRelease(game.title + "." + game.platform.lowercase(),it) }
            library.prefs.edit().putString("release-$hash",id).apply()
            prefs.edit().putString(id,"done").putString("installed-$id",hash)
                .remove("etag-$id").remove("retry-$id").apply()
            part.delete()
            runCatching { notifyReady(game,library.prefs) }
        } finally { connection.disconnect() }
    }
}
