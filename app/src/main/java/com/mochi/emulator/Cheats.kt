package com.mochi.emulator

internal fun cheatLines(type: String, input: String): List<String>? {
    if (type == "nds") {
        if (input.length > 4096) return null
        val lines = input.lineSequence().map { it.trim().uppercase().replace(Regex("\\s+"), " ") }
            .filter { it.isNotEmpty() }.map { if (it == "D2000000 000000") "D2000000 00000000" else it }.toList()
        return lines.takeIf { dsInstructions(lines) != null }
    }
    if (input.length > 1024) return null
    val codes = input.lineSequence().map { it.trim().uppercase() }.filter { it.isNotBlank() }.toList()
    if (codes.size > 32) return null
    for (code in codes) {
        when (type) {
            "gb", "gbc" -> if (!Regex("01[0-9A-F]{6}").matches(code)) return null
            "gba" -> {
                if (!Regex("[38]20[0-3][0-9A-F]{4} [0-9A-F]{4}").matches(code)) return null
                if (code[0] == '8' && code[7].digitToInt(16) % 2 != 0) return null
                if (code[0] == '3' && code.substring(9, 11) != "00") return null
            }
            else -> return null
        }
    }
    return codes
}
// Expand word-aligned E blocks only after validating their entire payload.
internal fun dsInstructions(lines: List<String>): List<String>? {
    if (lines.size > 128) return null
    val pair = Regex("[0-9A-F]{8} [0-9A-F]{8}")
    if (!lines.all(pair::matches)) return null
    val result = mutableListOf<String>()
    var conditional = false
    var i = 0
    while (i < lines.size) {
        val line = lines[i++]
        if (line == "D2000000 00000000") {
            conditional = false
            result.add(line)
            continue
        }
        val address = line.substring(1, 8).toInt(16)
        if (address !in 0x02000000..0x023fffff) return null
        val value = line.substring(9).toLong(16)
        when (line.first()) {
            '0', '1', '2' -> {
                val width = 4 shr line.first().digitToInt()
                if (address % width != 0 || value >= (1L shl (width * 8))) return null
                result.add(line)
            }
            '5' -> {
                if (conditional || address % 4 != 0) return null
                conditional = true
                result.add(line)
            }
            'E' -> {
                if (address % 4 != 0 || value !in 4L..1024L || value % 4 != 0L || address + value > 0x02400000) return null
                val words = value.toInt() / 4
                if (i + (words + 1) / 2 > lines.size) return null
                repeat(words) { n ->
                    val start = n % 2 * 9
                    val data = lines[i + n / 2].substring(start, start + 8)
                    result.add((address + n * 4).toString(16).uppercase().padStart(8, '0') + " " + data)
                }
                i += (words + 1) / 2
            }
            else -> return null
        }
    }
    return result.takeUnless { conditional }
}

internal fun groupIndex(lines: List<String>, group: List<String>): Int {
    if (group.isEmpty()) return -1
    return (0..lines.size - group.size).firstOrNull { start ->
        lines.subList(start, start + group.size) == group
    } ?: -1
}
