package com.mochi.emulator

import org.junit.Assert.assertThrows
import org.junit.Test

class RomFormatTest {
    @Test fun checkSizesAndChecksums() {
        val header = ByteArray(512)
        header[0x14d] = -25
        RomFormat.validate("gb", header, 32768)
        assertThrows(IllegalArgumentException::class.java) { RomFormat.validate("gb", header, 32767) }
        header[0x140] = 1
        assertThrows(IllegalArgumentException::class.java) { RomFormat.validate("gbc", header, 32768) }
        header[0xb2] = 0x96.toByte()
        header[0xbd] = (-0x19 - 0x96).toByte()
        RomFormat.validate("gba", header, 32768)
        assertThrows(IllegalArgumentException::class.java) { RomFormat.validate("gba", header, 33554433) }
        for (i in listOf(0x20, 0x30)) {
            header[i + 1] = 2
            header[i + 12] = 4
        }
        RomFormat.validate("nds", header, 16384)
        header[0x12] = 2
        header[0x1cf] = -1
        assertThrows(IllegalArgumentException::class.java) { RomFormat.validate("nds", header, 16384) }
        header[0x12] = 0
        header[0x33] = -1
        assertThrows(IllegalArgumentException::class.java) { RomFormat.validate("nds", header, 16384) }
    }
}
