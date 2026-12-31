package com.mochi.emulator

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors

internal class SettingsBackup(private val context: Context) : SharedPreferences.OnSharedPreferenceChangeListener {
    private val prefs = RomLibrary(context).prefs
    private val handler = Handler(Looper.getMainLooper())
    private val writer = Executors.newSingleThreadExecutor()

    private val export = Runnable {
        writer.execute {
            runCatching {
                val settings = JSONObject()
                for ((key, value) in prefs.all.toSortedMap()) {
                    if (isSetting(key) && value != null) {
                        settings.put(key, if (value is Set<*>) JSONArray(value.sortedBy { it.toString() }) else value)
                    }
                }
                val data = JSONObject().put("version", 1).put("settings", settings)
                MochiFiles(context).writeSettings(data.toString(2))
            }.onFailure { android.util.Log.w("MochiBackup", "Settings backup could not be written") }
        }
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(this)
        schedule()
    }

    private fun schedule() {
        handler.removeCallbacks(export)
        handler.postDelayed(export, 500)
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences, key: String?) {
        if (key == null || key == "mochiTree" || isSetting(key)) schedule()
    }

    private fun isSetting(key: String) = key in globals || prefixes.any(key::startsWith)

    private companion object {
        val globals = setOf("fr", "dark", "volume", "vibrate", "fps", "wfc", "multiplayer", "autoCovers", "theme", "accent", "catalogWifi", "denseGrid", "alphabetical", "showRecent", "showFavorites", "showUnplayed", "trackTime", "systemPalette", "askExit", "menuPreviews", "menuVolume", "gamesList")
        val prefixes = listOf("time-", "padSize-", "padOpacity-", "screenY-", "padY-", "screenScale-", "load-",
            "shortcutSize-", "shortcutOrder-", "hidden-", "bottomRow-", "swap-", "peach-", "fast-",
            "capture-", "save-", "pause-", "combo-", "feedback-", "layout-", "use-", "online-",
            "year-", "genre-", "about-", "skin-", "design-", "rating-", "wish-", "autosave-", "slot-", "codes-", "ds-")
    }
}
