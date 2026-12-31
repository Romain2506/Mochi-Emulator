package com.mochi.emulator

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.mochi.emulator.designsystem.theme.ThemeMode

internal val mochiAccents = listOf(null, 0xffffb69f.toInt(), 0xffcbb5ff.toInt(), 0xff9fdfc8.toInt(), 0xff9edbff.toInt())
internal val mochiModes = listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.AMOLED)

@Composable
internal fun AppearanceOptions(t: Labels, mode: ThemeMode, accent: Int, onMode: (ThemeMode) -> Unit, onAccent: (Int) -> Unit) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.extraLarge) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.mochi_mascot), null, Modifier.size(66.dp))
            Spacer(Modifier.width(14.dp))
            Text(t("À ton goût", "Make it yours"), style = MaterialTheme.typography.headlineSmall)
        }
    }
    SelectOption(t("Mode", "Mode"), listOf(t("Système", "System"), t("Clair", "Light"), t("Sombre", "Dark"), "OLED"),
        mochiModes.indexOf(mode).coerceAtLeast(0)) { onMode(mochiModes[it]) }
    SelectOption(t("Couleur", "Colour"), listOf(t("Classique", "Classic"), t("Pêche", "Peach"),
        t("Lilas", "Lilac"), t("Menthe", "Mint"), t("Glacier", "Glacier")), accent, onAccent)
}
