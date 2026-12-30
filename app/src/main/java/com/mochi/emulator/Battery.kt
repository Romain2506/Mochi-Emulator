package com.mochi.emulator

internal fun validBattery(type: String, size: Int, previous: Int?): Boolean {
    if (previous != null && previous != size) return false
    return when (type) {
        "gb", "gbc" -> previous != null && size in 1..131072
        "gba" -> size in listOf(512, 8192, 32768, 65536, 131072)
        "nds" -> size in 512..16777216 && size.countOneBits() == 1
        else -> false
    }
}
