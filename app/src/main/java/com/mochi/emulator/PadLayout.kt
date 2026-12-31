package com.mochi.emulator

import kotlin.math.abs
import kotlin.math.min

internal val defaultShortcuts = listOf("fast", "capture", "menu", "save", "pause", "load")

internal fun shortcutOrder(raw: String): List<String> =
    (raw.split(',').filter { it in defaultShortcuts } + defaultShortcuts).distinct()

internal fun latestSnapshot(files: List<java.io.File>) =
    files.filter { it.isFile && it.length() > 0L }.maxByOrNull { it.lastModified() }

internal enum class Side { LEFT, RIGHT, BOTH }
internal data class Placement(val x: Float, val y: Float, val size: Float)

internal fun encodeLayout(layout: Map<String, Placement>) =
    layout.entries.joinToString(";") { (id, p) -> "$id,${p.x},${p.y},${p.size}" }

internal fun decodeLayout(raw: String): Map<String, Placement> = buildMap {
    for (record in raw.split(';')) {
        val fields = record.split(',')
        if (fields.size != 4) continue
        val x = fields[1].toFloatOrNull() ?: continue
        val y = fields[2].toFloatOrNull() ?: continue
        val size = fields[3].toFloatOrNull() ?: continue
        if (x in 0f..1f && y in 0f..1f && size in .7f..1.5f) put(fields[0], Placement(x, y, size))
    }
}

internal data class PadKey(val id: String, val mask: Int, val x: Float, val y: Float, val rx: Float, val ry: Float) {
    private val round get() = id != "D" && rx == ry

    fun overlaps(other: PadKey): Boolean {
        val dx = abs(x - other.x)
        val dy = abs(y - other.y)
        if (round && other.round) return dx * dx + dy * dy < (rx + other.rx) * (rx + other.rx)
        return dx < rx + other.rx && dy < ry + other.ry
    }

    fun contains(px: Float, py: Float) = abs(px - x) <= rx && abs(py - y) <= ry

    fun input(px: Float, py: Float): Int {
        if (!contains(px, py)) return 0
        val dx = px - x
        val dy = py - y
        if (id != "D") {
            val end = (abs(dx) - (rx - ry)).coerceAtLeast(0f)
            return if (end * end + dy * dy <= ry * ry) mask else 0
        }
        // Eight sectors with a neutral centre, even when sliding across the gaps.
        if (dx * dx + dy * dy < rx * rx * .025f) return 0
        var bits = 0
        if (abs(dx) > abs(dy) * .414214f) bits = if (dx > 0) 16 else 32
        if (abs(dy) > abs(dx) * .414214f) bits = bits or if (dy > 0) 128 else 64
        return bits
    }
}

internal val padMasks = mapOf("A" to 1, "B" to 2, "SELECT" to 4, "START" to 8, "R" to 256,
    "L" to 512, "X" to 1024, "Y" to 2048, "A+B" to 3, "L+R" to 768, "X+Y" to 3072, "S+S" to 12)

internal fun combos(type: String) = buildList {
    add("A+B")
    if (type == "gba" || type == "nds") add("L+R")
    if (type == "nds") add("X+Y")
    add("S+S")
}

internal fun controlNames(type: String) = buildList {
    add("D")
    addAll(listOf("A", "B"))
    if (type == "nds") addAll(listOf("X", "Y"))
    if (type == "gba" || type == "nds") addAll(listOf("L", "R"))
    addAll(listOf("SELECT", "START"))
}

internal fun padKeys(type: String, side: Side, w: Int, h: Int, scale: Float, swap: Boolean,
    combo: String, layout: Map<String, Placement>, bottomRow: Boolean = false,
    hidden: Set<String> = emptySet()): List<PadKey> = buildList {
    if (w <= 0 || h <= 0) return@buildList
    val span = if (side == Side.BOTH) w / 2f else w.toFloat()
    val shoulder = type == "gba" || type == "nds"
    val unit = min(span / 8.5f, h / 11.6f)
    val r = unit * scale
    val cy = h * (if (combo.isEmpty()) .61f else .65f)
    val middle = if (bottomRow) h - cy else cy
    val rowOffset = h * (if (combo.isEmpty()) .14f else .102f)
    val top = if (bottomRow) h - rowOffset else rowOffset
    fun key(name: String, x: Float, y: Float, rx: Float, ry: Float = rx) {
        val id = when {
            swap && name == "A" -> "B"
            swap && name == "B" -> "A"
            else -> name
        }
        if (id in hidden) return
        val p = layout[id]
        val factor = p?.size ?: 1f
        val halfWidth = min(rx * factor, w * .5f)
        val halfHeight = minOf(ry * factor, h * .5f, halfWidth)
        add(PadKey(id, padMasks[id] ?: 0,
            (p?.let { it.x * w } ?: x).coerceIn(halfWidth, w - halfWidth),
            (p?.let { it.y * h } ?: y).coerceIn(halfHeight, h - halfHeight), halfWidth, halfHeight))
    }
    val topWidth = span * .205f * scale
    if (side != Side.RIGHT) {
        if (shoulder) key("L", span * .25f, top, topWidth, r * .87f)
        key("SELECT", span * (if (shoulder) .75f else .5f), top, topWidth, r * .83f)
        val radius = minOf(r * 3.45f, span * .46f, h * (if (combo.isEmpty()) .35f else .319f))
        key("D", span * .5f, middle, radius)
        if (combo in combos(type)) key(combo, span * .5f, h * (if (bottomRow) .74f else .26f), r * 1.53f, min(r * .7f, h * .061f))
    }
    if (side != Side.LEFT) {
        if (shoulder) key("R", w - span * .25f, top, topWidth, r * .87f)
        key("START", w - span * (if (shoulder) .75f else .5f), top, topWidth, r * .83f)
        val x = w - span * .5f
        if (type == "nds") {
            val gap = unit * 2.66f
            val radius = min(r * 1.34f, unit * 1.53f)
            val edge = gap + radius + unit * .12f
            val center = middle.coerceIn(edge, h - edge)
            key("X", x, center - gap, radius)
            key("Y", x - gap, center, radius)
            key("B", x, center + gap, radius)
            key("A", x + gap, center, radius)
        } else {
            key("B", x - unit * 2.08f, middle + unit, r * 1.68f)
            key("A", x + unit * 2.08f, middle - unit, r * 1.68f)
        }
    }
}

// A restored key's original space may have been used while it was hidden.
// Resolve collisions for display only. Keep the saved placements intact.
internal fun resolveKeys(keys: List<PadKey>, w: Int, h: Int, fallback: () -> List<PadKey>): List<PadKey> {
    if (keys.indices.none { i -> (0 until i).any { keys[i].overlaps(keys[it]) } }) return keys
    val placed = mutableListOf<PadKey>()
    for (key in keys.sortedByDescending { it.rx * it.ry }) {
        if (placed.none { it.overlaps(key) }) {
            placed.add(key)
            continue
        }
        var best: PadKey? = null
        var distance = Float.MAX_VALUE
        for (x in 0..20) for (y in 0..20) {
            val px = key.rx + (w - 2 * key.rx) * (x / 20f)
            val py = key.ry + (h - 2 * key.ry) * (y / 20f)
            val d = (px - key.x) * (px - key.x) + (py - key.y) * (py - key.y)
            if (d >= distance) continue
            val candidate = key.copy(x = px, y = py)
            if (placed.none { it.overlaps(candidate) }) {
                best = candidate
                distance = d
            }
        }
        placed.add(best ?: return fallback())
    }
    return placed
}
