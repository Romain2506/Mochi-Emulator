package com.mochi.emulator

internal fun cheatLines(type: String, input: String): List<String>? {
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
            "nds" -> {
                if (!Regex("[012]2[0-3][0-9A-F]{5} [0-9A-F]{8}").matches(code)) return null
                val width = 4 shr code[0].digitToInt()
                if (code[7].digitToInt(16) % width != 0 || code.substring(9).toLong(16) >= (1L shl (width * 8))) return null
            }
            else -> return null
        }
    }
    return codes
}
