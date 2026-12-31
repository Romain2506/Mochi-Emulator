package com.mochi.emulator

import android.content.SharedPreferences
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.unit.dp

internal data class DsProfile(val name: String, val message: String, val month: Int, val day: Int, val color: Int, val language: Int) {
    companion object {
        fun read(prefs: SharedPreferences): DsProfile {
            val month = prefs.getInt("ds-month", 1).coerceIn(1, 12)
            return DsProfile(dsText(prefs.getString("ds-name", "Mochi").orEmpty(), 10),
                dsText(prefs.getString("ds-message", "").orEmpty(), 26), month,
                prefs.getInt("ds-day", 1).coerceIn(1, dsDays(month)),
                prefs.getInt("ds-color", 0).coerceIn(0, 15),
                prefs.getInt("ds-language", if (prefs.getBoolean("fr", true)) 2 else 1).coerceIn(0, 5))
        }
    }
}

internal fun dsText(value: String, max: Int) = value.filterNot { it.isISOControl() }.take(max).trimEnd { it.isHighSurrogate() }
internal fun dsDays(month: Int) = when (month) { 2 -> 29; 4, 6, 9, 11 -> 30; else -> 31 }

@Composable
internal fun ProfileEditor(t: Labels, prefs: SharedPreferences) {
    var profile by remember { mutableStateOf(DsProfile.read(prefs)) }
    fun save(next: DsProfile) {
        profile = next
        prefs.edit().putString("ds-name", next.name).putString("ds-message", next.message)
            .putInt("ds-month", next.month).putInt("ds-day", next.day)
            .putInt("ds-color", next.color).putInt("ds-language", next.language).apply()
    }
    val shades = listOf(0xff9296a0,0xffa45a39,0xffe7374d,0xffff91b6,0xffff873c,0xffffd859,0xffc7ea57,0xff50c65c,
        0xff177856,0xff40cebe,0xff76d2fa,0xff3976ef,0xff314683,0xff8056cf,0xff983d81,0xffec50ad)
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(shape = androidx.compose.foundation.shape.CircleShape, color = Color(shades[profile.color])) {
                Icon(Icons.Default.Person, null, Modifier.size(58.dp).padding(10.dp), tint = Color(0xff29182a))
            }
            Column(Modifier.weight(1f)) {
                Text(profile.name.ifBlank { "Mochi" }, style = MaterialTheme.typography.headlineSmall)
                Text(profile.message.ifBlank { t("Profil de la console", "Console profile") })
            }
        }
    }
    Text(t("Les jeux DS liront ce profil au prochain lancement.", "DS games read this profile on launch."),
        style = MaterialTheme.typography.bodyMedium)
    OutlinedTextField(profile.name, { save(profile.copy(name = dsText(it, 10))) }, Modifier.fillMaxWidth(),
        singleLine = true, label = { Text(t("Pseudo", "Nickname")) })
    val months = java.text.DateFormatSymbols(if (t.french) java.util.Locale.FRENCH else java.util.Locale.ENGLISH).months.take(12)
    SelectOption(t("Mois de naissance", "Birth month"), months, profile.month - 1) {
        save(profile.copy(month = it + 1, day = profile.day.coerceAtMost(dsDays(it + 1))))
    }
    SelectOption(t("Jour de naissance", "Birth day"), (1..dsDays(profile.month)).map(Int::toString), profile.day - 1) {
        save(profile.copy(day = it + 1))
    }
    val colors = if (t.french) listOf("Gris", "Marron", "Rouge", "Rose", "Orange", "Jaune", "Citron", "Vert",
        "Vert foncé", "Turquoise", "Bleu ciel", "Bleu", "Bleu marine", "Violet", "Prune", "Fuchsia")
        else listOf("Gray", "Brown", "Red", "Pink", "Orange", "Yellow", "Lime", "Green", "Dark green",
            "Teal", "Sky blue", "Blue", "Navy", "Purple", "Plum", "Fuchsia")
    Text(t("Couleur préférée", "Favourite colour") + " · " + colors[profile.color], style = MaterialTheme.typography.titleMedium)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = (maxWidth / 48.dp).toInt().coerceIn(1, 8)
        Column {
            shades.indices.chunked(columns).forEach { group ->
                Row {
                    for (i in group) IconButton({ save(profile.copy(color = i)) }) {
                        Icon(if (profile.color == i) Icons.Default.CheckCircle else Icons.Default.Circle,
                            colors[i], Modifier.size(34.dp), tint = Color(shades[i]))
                    }
                }
            }
        }
    }
    SelectOption(t("Langue de la console", "Console language"), listOf("日本語", "English", "Français", "Deutsch", "Italiano", "Español"),
        profile.language) { save(profile.copy(language = it)) }
    OutlinedTextField(profile.message, { save(profile.copy(message = dsText(it, 26))) }, Modifier.fillMaxWidth(),
        singleLine = true, label = { Text(t("Message personnel", "Personal message")) },
        supportingText = { Text("${profile.message.length}/26") })
}

@Composable
internal fun SelectOption(title: String, items: List<String>, index: Int, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Surface({ expanded = true }, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(items[index], style = MaterialTheme.typography.titleMedium)
                Icon(Icons.Default.ArrowDropDown, null)
            }
        }
        DropdownMenu(expanded, { expanded = false }) {
            items.forEachIndexed { at, label ->
                DropdownMenuItem(text = { Text(label) }, onClick = { expanded = false; onSelect(at) })
            }
        }
    }
}
