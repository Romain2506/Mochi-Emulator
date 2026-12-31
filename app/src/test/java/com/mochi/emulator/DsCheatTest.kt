package com.mochi.emulator

import org.junit.Test

class DsCheatTest {
    @Test fun guardedBlockIsOrderedAndPadded() {
        val raw = listOf("52004EA4 E12FFF1E", "02004EA4 EAFFFDED", "E2004660 0000005C") +
            List(11) { "00000000 00000001" } + listOf("28AAFF1F 00000000", "D2000000 000000")
        val group = requireNotNull(cheatLines("nds", raw.joinToString("\n")))
        val instructions = requireNotNull(dsInstructions(group))
        check(instructions.size == 26)
        check(instructions[24] == "020046B8 28AAFF1F")
        check(instructions.last() == "D2000000 00000000")
        check(groupIndex(group + group, group) == 0)
        check(groupIndex(group.reversed(), group) == -1)
        check(dsInstructions(group.dropLast(1)) == null)
        check(dsInstructions(group.dropLast(3)) == null)
    }

    @Test fun refusesUnsafeBlocks() {
        for (op in listOf("E23FFFFC 00000008", "E2000001 00000004", "E2000000 FFFFFFFF",
            "E2000000 00000000", "E2000000 00000003", "E2400000 00000004")) {
            check(cheatLines("nds", op + "\n00000000 00000000") == null)
        }
        check(cheatLines("nds", "52000000 00000000\nD2000000 000001") == null)
    }
}
