package com.mochi.emulator

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.*

import android.content.SharedPreferences
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size

@Composable
internal fun SkinSample(skin: Skin, wide: Boolean, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(20.dp))) {
        SkinBackground(skin, Modifier.matchParentSize())
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val r = minOf(w, h) * .092f
            val y = if (wide) h*.53f else h*.69f
            val x = if (wide) w*.15f else w*.23f
            val color = Color(skin.keys)
            drawRect(color, Offset(x-r*1.6f,y-r*.56f), Size(3.2f*r,1.12f*r))
            drawRect(color, Offset(x-r*.56f,y-r*1.6f), Size(1.12f*r,3.2f*r))
            for (i in 0..1) {
                val center = Offset(w-x+(i-.5f)*r*2.15f,y+(.5f-i)*r)
                if (skin.square) drawRect(Color(skin.action), center-Offset(r,r), Size(2*r,2*r))
                else drawCircle(Color(skin.action),r,center)
            }
            if (wide) drawRect(Color(0xff191327), Offset(w*.28f,h*.12f), Size(w*.44f,h*.76f))
            else drawRect(Color(0xff191327), Offset(w*.19f,h*.07f), Size(w*.62f,h*.34f))
        }
    }
}

@Composable
internal fun SkinGallery(t: Labels, prefs: SharedPreferences, games: List<Cartridge>, appearance: @Composable () -> Unit,
    initialTarget: String, preview: String? = null) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var revision by remember { mutableIntStateOf(0) }
    fun effective(key: String): String = games.find { it.id == key }?.let { prefs.skinKey(it) }
        ?: prefs.getString("skin-$key", null) ?: prefs.getString("skin-all", null) ?: skins.first().name
    var selected by rememberSaveable(preview, initialTarget) { mutableStateOf(preview ?: effective(initialTarget)) }
    val designs = remember(revision) {
        prefs.all.keys.filter { it.startsWith("design-") }.sorted().map {
            val id = it.removePrefix("design-")
            id to context.skin(prefs, id)
        } + skins.map { it.name to it }
    }
    val current = designs.find { it.first == selected }?.second ?: skins.first()
    var filter by rememberSaveable { mutableIntStateOf(-1) }
    var query by rememberSaveable { mutableStateOf("") }
    var target by rememberSaveable(initialTarget) { mutableStateOf(initialTarget) }
    var picking by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var wide by rememberSaveable { mutableStateOf(false) }
    var info by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val starKey = "skin-star-$selected"
    val starred = remember(revision, selected) { prefs.getBoolean(starKey, false) }
    val active = prefs.getString("skin-$target", null)
    val platforms = listOf("all","gb","gbc","gba","nds")
    fun task(block: () -> String?) {
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { block() }?.let {
                    selected = it
                    filter = -2
                    query = ""
                }
                revision++
                info = t("Terminé", "Done")
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { info = t("Fichier inaccessible ou incompatible. Essaie un PNG ou un thème Mochi.", "Unable to open file. Try a PNG or Mochi skin.") }
            finally { busy = false }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) task { context.importSkin(uri, prefs, current) }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) task {
            current.export(requireNotNull(context.contentResolver.openOutputStream(uri)))
            null
        }
    }
    val visible = remember(filter, query, revision) {
        designs.filter { (id, skin) ->
            val fits = when (filter) {
                -3 -> prefs.getBoolean("skin-star-$id", false)
                -2 -> id != skin.name
                -1 -> true
                else -> skin.scene == filter
            }
            fits && skin.name.contains(query.trim(), true)
        }
    }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 52.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t("Mes thèmes", "My themes"), Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                IconButton({ picker.launch(arrayOf("*/*")) }, enabled = !busy) { Icon(Icons.Default.FileOpen,t("Importer","Import")) }
                IconButton({ exporter.launch("Mochi.mochiskin") }, enabled = !busy) { Icon(Icons.Default.IosShare,t("Exporter","Export")) }
            }
            Text(t("Image, .mochiskin ou fond PNG d’un .deltaskin", "Image, .mochiskin or PNG background from .deltaskin"), style = MaterialTheme.typography.bodySmall)
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (info.isNotBlank()) Text(info)
        }
        item {
            SkinSample(current, wide, Modifier.fillMaxWidth().height(if (wide) 155.dp else 218.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(current.name, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                IconButton({ wide = !wide }) { Icon(Icons.Default.ScreenRotation,t("Pivoter","Rotate")) }
                IconButton({ editing = true }) { Icon(Icons.Default.Edit,t("Créer une variante","Create variant")) }
                IconButton({ prefs.edit().putBoolean(starKey,!starred).apply(); revision++ }) {
                    Icon(if (starred) Icons.Default.Favorite else Icons.Default.FavoriteBorder,t("Favori","Favourite"))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton({ picking = true }, Modifier.weight(1f)) {
                    Text(if (target == "all") t("Tous les jeux","All games") else games.find { it.id == target }?.title ?: target.uppercase(),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Icon(Icons.Default.ArrowDropDown,null)
                }
                Spacer(Modifier.width(6.dp))
                Button({
                    prefs.edit().putString("skin-$target",selected).apply()
                    info = t("Thème appliqué","Skin applied")
                    revision++
                }, enabled = !busy && selected != active) { Text(if (selected == active) t("Activé","Active") else t("Appliquer","Apply")) }
            }
            if (active != null) TextButton({
                prefs.edit().remove("skin-$target").apply()
                selected = effective(target)
                info = t("Réglage par défaut rétabli","Default restored")
                revision++
            }) { Text(t("Rétablir par défaut","Restore default")) }
        }
        item {
            OutlinedTextField(query,{ query = it.take(50) },Modifier.fillMaxWidth(),singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search,null) }, placeholder = { Text(t("Chercher un thème","Find a theme")) })
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (listOf(t("Tous","All"),t("Importés","Custom"),t("Favoris","Favourites")) + collections).forEachIndexed { index, name ->
                    val code = if (index < 3) -1-index else index-3
                    FilterChip(filter == code, { filter = code }, { Text(name) })
                }
            }
            if (visible.isEmpty()) Text(t("Aucun thème ici. Importe une image ou change le filtre.", "No skins here. Import an image or change the filter."))
        }
        items(visible.chunked(2)) { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { (id, skin) ->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).clickable {
                        selected = id
                        info = ""
                        scope.launch { listState.animateScrollToItem(1) }
                    }) {
                        SkinSample(skin, false, Modifier.fillMaxWidth().height(115.dp))
                        Text((if (id == selected) "✓ " else "") + skin.name, Modifier.padding(6.dp),fontWeight = FontWeight.Bold)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        item { Column { appearance() } }
    }
    if (picking) AlertDialog(onDismissRequest = { picking = false },title = { Text(t("Appliquer à","Apply to")) },
        text = { LazyColumn(Modifier.heightIn(max = 400.dp)) {
            items(platforms + games.map { it.id }) { key ->
                TextButton({ target = key; picking = false; info = t("Actuel","Current") + " · " + context.skin(prefs, effective(key)).name }) {
                    Text(if (key == "all") t("Tous les jeux","All games") else games.find { it.id == key }?.title ?: key.uppercase())
                }
            }
        } }, confirmButton = { TextButton({ picking = false }) { Text(t.close) } })
    if (editing) {
        var draft by remember(selected) { mutableStateOf(current) }
        AlertDialog(onDismissRequest = { editing = false },title = { Text(t("Atelier","Studio")) },text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SkinSample(draft,wide,Modifier.fillMaxWidth().height(150.dp))
                OutlinedTextField(draft.name,{ draft = draft.copy(name = it.take(32)) },singleLine = true,label = { Text(t("Nom","Name")) })
                Option(t("Touches carrées","Square buttons"),draft.square) { draft = draft.copy(square = it) }
                for (buttons in listOf(false,true)) {
                    Text(if (buttons) "A / B" else t("Croix et touches","D-pad and keys"))
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        skins.filterIndexed { i,_ -> i%4 == 0 }.forEach { palette ->
                            val color = if (buttons) palette.action else palette.keys
                            IconButton({ draft = if (buttons) draft.copy(action = color) else draft.copy(keys = color) }) {
                                Icon(Icons.Default.Circle, palette.name, tint = Color(color))
                            }
                        }
                    }
                }
            }
        },confirmButton = { Button({
            if (draft != current) task { context.saveSkin(prefs,draft) }
            editing = false
            scope.launch { listState.animateScrollToItem(1) }
        },enabled = draft.name.isNotBlank() && !busy) { Text(if (draft == current) t("Sélectionner","Select") else t("Créer","Create")) } },
            dismissButton = { TextButton({ editing = false }) { Text(t.close) } })
    }
}
