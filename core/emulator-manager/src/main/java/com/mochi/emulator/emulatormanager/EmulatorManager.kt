package com.mochi.emulator.emulatormanager

import com.mochi.emulator.common.model.ConsoleType
import com.mochi.emulator.common.model.ControllerInput
import com.mochi.emulator.common.model.CoreInfo
import com.mochi.emulator.common.model.EmulatorConfig
import com.mochi.emulator.database.entity.Game
import com.mochi.emulator.emulatorapi.EmulatorCore
import com.mochi.emulator.emulatorapi.EmulatorFactory
import com.mochi.emulator.emulatorapi.EmulatorInstanceConfig
import com.mochi.emulator.emulatorapi.EmulatorState
import com.mochi.emulator.emulatorapi.FrameData
import com.mochi.emulator.emulatorapi.Result
import com.mochi.emulator.emulatorapi.SaveStateData
import com.mochi.emulator.emulatorapi.SaveStateInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EmulatorManager @Inject constructor(
    private val factories: List<EmulatorFactory>
) {
    private val lifecycle = Mutex()

    private val _state = MutableStateFlow<EmulatorState>(EmulatorState.UNINITIALIZED)
    val state: Flow<EmulatorState> = _state.asStateFlow()

    private val _currentGame = MutableStateFlow<Game?>(null)
    val currentGame: Flow<Game?> = _currentGame.asStateFlow()

    private val _currentFrame = MutableStateFlow<FrameData?>(null)
    val currentFrame: Flow<FrameData?> = _currentFrame.asStateFlow()

    private val _currentFrames = MutableStateFlow<Pair<FrameData, FrameData?>?>(null)
    val currentFrames: Flow<Pair<FrameData, FrameData?>?> = _currentFrames.asStateFlow()

    private val _currentFps = MutableStateFlow<Int>(0)
    val currentFps: Flow<Int> = _currentFps.asStateFlow()

    private val _emulationSpeed = MutableStateFlow<Float>(1.0f)
    val emulationSpeed: Flow<Float> = _emulationSpeed.asStateFlow()

    @Volatile
    private var currentInstance: EmulatorInstance? = null
    private var frameCallback: ((FrameData?) -> Unit)? = null
    private var dualFrameCallback: ((Pair<FrameData, FrameData?>?) -> Unit)? = null

    fun getSupportedConsoles(): List<ConsoleType> {
        return factories.flatMap { it.getSupportedConsoles() }.distinct()
    }

    fun getCoreInfo(consoleType: ConsoleType): CoreInfo? {
        return factories.firstNotNullOfOrNull { it.getCoreInfo(consoleType) }
    }

    fun getAvailableCores(consoleType: ConsoleType): List<CoreInfo> {
        return factories.mapNotNull { it.getCoreInfo(consoleType) }
    }

    suspend fun createInstance(config: EmulatorInstanceConfig): Result<EmulatorInstance> =
        openSession(config, null)

    suspend fun loadGame(game: Game, config: EmulatorConfig): Result<EmulatorInstance> {
        val console = ConsoleType.entries.firstOrNull {
            it.id.equals(game.consoleType, ignoreCase = true) ||
                it.name.equals(game.consoleType, ignoreCase = true)
        } ?: return Result.failure("Unsupported console: ${game.consoleType}")
        if (console != config.consoleType) return Result.failure("Game and configuration consoles differ")
        return openSession(
            EmulatorInstanceConfig(console, config.coreId, game.filePath, saveDirectory = "", config = config),
            game,
        )
    }

    private suspend fun openSession(
        config: EmulatorInstanceConfig,
        game: Game?,
    ): Result<EmulatorInstance> = lifecycle.withLock {
        // Each JNI bridge owns a global native core. Never overwrite a live session.
        if (currentInstance != null) return Result.failure("Stop the active game before opening another")
        if (config.romPath.isBlank()) return Result.failure("Missing ROM path")
        try {
            val factory = factories.find { it.getCoreInfo(config.consoleType)?.id == config.coreId }
                ?: factories.find { config.consoleType in it.getSupportedConsoles() }
            val core = factory?.createCore(config.consoleType)
                ?: return Result.failure("No factory found for console: ${config.consoleType}")
            try {
                val init = core.initialize(config.config)
                if (init is Result.Failure) return init
                val loaded = core.loadGame(config.romPath, config.consoleType)
                if (loaded is Result.Failure) return loaded

                val instance = EmulatorInstance(core, config)
                currentInstance = instance
                _currentGame.value = game
                _state.value = EmulatorState.INITIALIZED
                Result.success(instance)
            } finally {
                if (currentInstance == null) withContext(NonCancellable) { core.release() }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: UnsatisfiedLinkError) {
            Result.failure("Native emulator library unavailable", e)
        } catch (e: Exception) {
            Result.failure("Failed to create emulator instance: ${e.message}", e)
        }
    }

    suspend fun start(): Result<Unit> = transition(EmulatorState.RUNNING) { start() }

    suspend fun pause(): Result<Unit> = transition(EmulatorState.PAUSED) { pause() }

    suspend fun resume(): Result<Unit> = transition(EmulatorState.RUNNING) { resume() }

    private suspend fun transition(
        target: EmulatorState,
        action: suspend EmulatorCore.() -> Result<Unit>,
    ): Result<Unit> = lifecycle.withLock {
        val core = currentInstance?.core ?: return Result.failure("No active emulator instance")
        core.action().onSuccess { _state.value = target }
    }

    suspend fun stop(): Result<Unit> = lifecycle.withLock {
        val core = currentInstance?.core ?: return Result.failure("No active emulator instance")
        val stopped = core.stop()
        if (stopped is Result.Failure) return stopped
        withContext(NonCancellable) {
            core.release().onSuccess { clearSession(EmulatorState.STOPPED) }
                .onFailure { _, _ -> _state.value = EmulatorState.ERROR }
        }
    }

    private fun clearSession(state: EmulatorState) {
        currentInstance = null
        _currentGame.value = null
        _currentFrame.value = null
        _currentFrames.value = null
        _currentFps.value = 0
        _emulationSpeed.value = 1f
        _state.value = state
    }


    suspend fun saveState(slot: Int, name: String? = null): Result<SaveStateData> {
        return currentInstance?.core?.saveState(slot, name) ?: Result.failure("No active emulator instance")
    }

    suspend fun loadState(slot: Int): Result<Unit> {
        return currentInstance?.core?.loadState(slot) ?: Result.failure("No active emulator instance")
    }

    suspend fun listSaveStates(): Result<List<SaveStateInfo>> {
        return currentInstance?.core?.listSaveStates() ?: Result.failure("No active emulator instance")
    }

    suspend fun saveRam(): Result<ByteArray> {
        return currentInstance?.core?.saveRam() ?: Result.failure("No active emulator instance")
    }

    suspend fun setControllerInput(player: Int, input: ControllerInput) {
        currentInstance?.core?.setControllerInput(player, input)
    }

    suspend fun setCoreOption(key: String, value: String): Result<Unit> {
        return currentInstance?.core?.setCoreOption(key, value) ?: Result.failure("No active emulator instance")
    }

    suspend fun getCoreOption(key: String): Result<String?> {
        return currentInstance?.core?.getCoreOption(key) ?: Result.failure("No active emulator instance")
    }

    suspend fun getCoreOptions(): Result<List<com.mochi.emulator.emulatorapi.CoreOption>> {
        return currentInstance?.core?.getCoreOptions() ?: Result.failure("No active emulator instance")
    }

    suspend fun reset(): Result<Unit> {
        return currentInstance?.core?.reset() ?: Result.failure("No active emulator instance")
    }

    suspend fun hardReset(): Result<Unit> {
        return currentInstance?.core?.hardReset() ?: Result.failure("No active emulator instance")
    }

    suspend fun takeScreenshot(): Result<ByteArray> {
        return currentInstance?.core?.takeScreenshot() ?: Result.failure("No active emulator instance")
    }

    suspend fun setFastForward(enabled: Boolean, speed: Float): Result<Unit> {
        _emulationSpeed.value = if (enabled) speed else 1.0f
        return currentInstance?.core?.setFastForward(enabled, speed) ?: Result.failure("No active emulator instance")
    }

    suspend fun setRewind(enabled: Boolean): Result<Unit> {
        return currentInstance?.core?.setRewind(enabled) ?: Result.failure("No active emulator instance")
    }

    suspend fun rewindStep(): Result<Unit> {
        return currentInstance?.core?.rewindStep() ?: Result.failure("No active emulator instance")
    }

    suspend fun setScreenLayout(layout: com.mochi.emulator.common.model.ScreenLayout): Result<Unit> {
        return currentInstance?.core?.setScreenLayout(layout) ?: Result.failure("No active emulator instance")
    }

    suspend fun swapScreens(swap: Boolean): Result<Unit> {
        return currentInstance?.core?.swapScreens(swap) ?: Result.failure("No active emulator instance")
    }

    suspend fun setMicrophoneInput(enabled: Boolean, data: ByteArray?): Result<Unit> {
        return currentInstance?.core?.setMicrophoneInput(enabled, data) ?: Result.failure("No active emulator instance")
    }

    suspend fun setMotionData(x: Float, y: Float, z: Float): Result<Unit> {
        return currentInstance?.core?.setMotionData(x, y, z) ?: Result.failure("No active emulator instance")
    }

    suspend fun setCheats(cheats: List<com.mochi.emulator.emulatorapi.CheatCode>): Result<Unit> {
        return currentInstance?.core?.setCheats(cheats) ?: Result.failure("No active emulator instance")
    }

    fun setFrameCallback(callback: (FrameData?) -> Unit) {
        frameCallback = callback
    }

    fun setDualFrameCallback(callback: (Pair<FrameData, FrameData?>?) -> Unit) {
        dualFrameCallback = callback
    }

    fun updateFrame(frame: FrameData?) {
        _currentFrame.value = frame
        frameCallback?.invoke(frame)
    }

    fun updateDualFrames(frames: Pair<FrameData, FrameData?>?) {
        _currentFrames.value = frames
        dualFrameCallback?.invoke(frames)
    }

    fun updateFps(fps: Int) {
        _currentFps.value = fps
    }

    fun updateEmulationSpeed(speed: Float) {
        _emulationSpeed.value = speed
    }

    fun getActiveInstance(): EmulatorInstance? = currentInstance

    fun isRunning(): Boolean = _state.value == EmulatorState.RUNNING

    fun isPaused(): Boolean = _state.value == EmulatorState.PAUSED

    suspend fun releaseAll() = lifecycle.withLock {
        withContext(NonCancellable) {
            currentInstance?.core?.release()?.getOrThrow()
            clearSession(EmulatorState.UNINITIALIZED)
            frameCallback = null
            dualFrameCallback = null
        }
    }

    data class EmulatorInstance(
        val core: EmulatorCore,
        val config: EmulatorInstanceConfig
    )
}

interface EmulatorManagerCallback {
    fun onGameLoaded(game: Game)
    fun onGameUnloaded()
    fun onStateChanged(state: EmulatorState)
    fun onError(error: String)
    fun onSaveStateReady(slot: Int)
    fun onScreenshotReady(data: ByteArray)
}