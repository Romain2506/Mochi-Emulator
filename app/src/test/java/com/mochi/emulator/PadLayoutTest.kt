package com.mochi.emulator

import org.junit.Test

class PadLayoutTest {
    @Test fun continuousDirectionsAndDeadZone() {
        val cross = PadKey("D", 0, 100f, 100f, 80f, 80f)
        check(cross.input(103f, 104f) == 0)
        check(cross.input(98f, 55f) == 64)
        check(cross.input(55f, 145f) == 160)
        check(cross.input(160f, 40f) == 80)
        check(cross.input(170f, 100f) == 16)
        check(cross.input(220f, 100f) == 0)
    }

    @Test fun largerActionButtonsHaveRoomForThumbs() {
        for (type in listOf("gb", "gbc", "gba", "nds")) {
            for (combo in listOf("", "A+B")) for (scale in listOf(.8f, 1f, 1.2f)) {
                val keys = padKeys(type, Side.BOTH, 360, 248, scale, false, combo, emptyMap())
                for (key in keys.filter { it.id in setOf("A", "B", "X", "Y") }) {
                    val minimum = if (type == "nds") 56 else 70
                    check(key.rx * 2 >= minimum * scale.coerceAtMost(1f)) { "$type $key" }
                    check(key.input(key.x + key.rx * .97f, key.y) == key.mask)
                    check(keys.none { it != key && it.overlaps(key) })
                }
            }
        }
    }

    @Test fun layoutsFitAndInputsAgree() {
        for (type in listOf("gb", "gbc", "gba", "nds")) {
            for ((width, height) in listOf(320 to 225, 412 to 300, 180 to 260, 192 to 140, 600 to 300)) {
                for (bottom in listOf(false, true)) for (side in Side.entries) for (scale in listOf(.8f, 1f, 1.2f)) {
                    val keys = padKeys(type, side, width, height, scale, true, "A+B", emptyMap(), bottom)
                    check(keys.filter { it.id == "START" || it.id == "L" }.all { (it.y > height / 2f) == bottom })
                    for (k in keys) {
                        check(k.x >= k.rx && k.x + k.rx <= width + .01f)
                        check(k.y >= k.ry && k.y + k.ry <= height + .01f)
                        check(k.input(k.x, k.y) == k.mask)
                        for (other in keys) if (k != other) check(!k.overlaps(other)) { "$type $side $width $height $scale $k $other" }
                    }
                    if (side == Side.BOTH) {
                        check(keys.single { it.id == "A+B" }.mask == 3)
                        check(keys.single { it.id == "A" }.mask == 1)
                        check(keys.single { it.id == "A" }.x < keys.single { it.id == "B" }.x)
                        check(keys.any { it.id == "L" } == (type == "gba" || type == "nds"))
                        check(keys.any { it.id == "X" } == (type == "nds"))
                    }
                }
            }
        }
    }

    @Test fun dragIsBoundedAndLayoutsRoundTrip() {
        val layout = mapOf("A" to Placement(1f, 0f, 1.4f))
        check(decodeLayout(encodeLayout(layout)) == layout)
        check(decodeLayout("A,NaN,0,1;B,0,0,99;broken").isEmpty())
        val key = padKeys("gba", Side.BOTH, 400, 300, 1f, false, "", layout).single { it.id == "A" }
        check(key.x + key.rx <= 400f && key.y >= key.ry)
    }
}
