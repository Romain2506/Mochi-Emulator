package com.mochi.emulator.emulatormanager

import com.mochi.emulator.common.model.ConsoleType
import com.mochi.emulator.common.model.EmulatorConfig
import com.mochi.emulator.common.model.defaultCoreId
import com.mochi.emulator.database.entity.Game
import com.mochi.emulator.emulatorapi.EmulatorCore
import com.mochi.emulator.emulatorapi.EmulatorFactory
import com.mochi.emulator.emulatorapi.EmulatorState
import com.mochi.emulator.emulatorapi.Result
import java.lang.reflect.Proxy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class EmulatorManagerTest {
    private val calls = mutableListOf<String>()
    private var failAt: String? = null

    // Keep these tests independent of Android and device-specific shared libraries.
    private val factory = object : EmulatorFactory {
        override fun getCoreInfo(consoleType: ConsoleType) = null
        override fun getSupportedConsoles() = ConsoleType.entries.toList()
        override fun createCore(consoleType: ConsoleType): EmulatorCore {
            val api = EmulatorCore::class.java
            return Proxy.newProxyInstance(api.classLoader, arrayOf(api)) { _, method, _ ->
                calls += method.name
                if (method.name == failAt) Result.failure<Unit>("simulated failure")
                else Result.success(Unit)
            } as EmulatorCore
        }
    }
    private val manager = EmulatorManager(listOf(factory))
    private fun game(id: String) = Game(filePath = "/test/demo.$id", fileName = "demo.$id", consoleType = id)
    private fun config(type: ConsoleType) = EmulatorConfig(type, type.defaultCoreId())

    @Test
    fun supportsStoredIdsAndLegacyNames() = runTest {
        for (type in ConsoleType.entries) {
            for (id in listOf(type.id, type.name)) {
                val game = game(id)
                val session = manager.loadGame(game, config(type)).getOrThrow()
                assertEquals(type, session.config.consoleType)
                assertEquals(game, manager.currentGame.first())
                assertEquals(EmulatorState.INITIALIZED, manager.state.first())
                manager.stop().getOrThrow()
                assertNull(manager.currentGame.first())
            }
        }
    }

    @Test
    fun rejectsInvalidInputBeforeCreatingACore() = runTest {
        val gb = config(ConsoleType.GAME_BOY)
        assertTrue(manager.loadGame(game("unknown"), gb).isFailure())
        assertTrue(manager.loadGame(game("gba"), gb).isFailure())
        assertTrue(manager.loadGame(game("gb").copy(filePath = ""), gb).isFailure())
        assertTrue(calls.isEmpty())
    }

    @Test
    fun failedLoadsReleaseNativeResources() = runTest {
        for (stage in listOf("initialize", "loadGame")) {
            failAt = stage
            assertTrue(manager.loadGame(game("gb"), config(ConsoleType.GAME_BOY)).isFailure())
            assertNull(manager.getActiveInstance())
            assertEquals("release", calls.last())
        }
        assertEquals(2, calls.count { it == "release" })
    }

    @Test
    fun sessionStateTracksSuccessfulTransitionsAndReleasesOnce() = runTest {
        val gb = config(ConsoleType.GAME_BOY)
        manager.loadGame(game("gb"), gb).getOrThrow()
        assertTrue(manager.loadGame(game("gb"), gb).isFailure())
        manager.start().getOrThrow()
        assertTrue(manager.isRunning())
        manager.pause().getOrThrow()
        assertTrue(manager.isPaused())
        manager.resume().getOrThrow()
        failAt = "stop"
        assertTrue(manager.stop().isFailure())
        assertTrue(manager.isRunning())
        failAt = null
        manager.stop().getOrThrow()
        assertEquals(EmulatorState.STOPPED, manager.state.first())
        manager.releaseAll()
        assertEquals(1, calls.count { it == "release" })
    }
}
