package com.mochi.emulator.common.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConsoleTest {
    @Test
    fun eachConsoleUsesItsNativeCore() {
        val expected = mapOf(
            ConsoleType.GAME_BOY to "gambatte",
            ConsoleType.GAME_BOY_COLOR to "gambatte",
            ConsoleType.GAME_BOY_ADVANCE to "mgba",
            ConsoleType.NINTENDO_DS to "melonds",
        )
        assertEquals(expected, ConsoleType.entries.associateWith { Console.createDefault(it).coreId })
    }

    @Test
    fun defaultExtensionsIncludeNativeFormatAndCompatibleGameBoyRoms() {
        for (type in ConsoleType.entries) {
            assertTrue(type.id in Console.createDefault(type).supportedExtensions)
        }
        assertTrue("gb" in Console.createDefault(ConsoleType.GAME_BOY_COLOR).supportedExtensions)
    }
}
