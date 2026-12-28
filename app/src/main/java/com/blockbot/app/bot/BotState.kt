package com.blockbot.app.bot

import com.blockbot.solver.Bitboard
import com.blockbot.solver.PieceMove
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class BotStatus(val labelVi: String) {
    IDLE("Đang chờ"),
    THINKING("Đang tính"),
    PLACING("Đang đặt"),
    VERIFYING("Đang kiểm tra"),
    STOPPED_MISMATCH("Dừng (Lệch bàn)"),
    STOPPED_GAME_OVER("Hết nước đi")
}

data class LogEntry(
    val timestampMs: Long,
    val level: Level,
    val tag: String,
    val message: String,
    val screenshotPath: String? = null
) {
    enum class Level { INFO, WARN, ERROR }
}

data class BotSnapshot(
    val serviceConnected: Boolean = false,
    val isRunning: Boolean = false,
    val status: BotStatus = BotStatus.IDLE,
    val currentBoard: ULong = Bitboard.EMPTY,
    val lastMove: PieceMove? = null,
    val turnsPlayed: Int = 0,
    val movesPlaced: Int = 0,
    val linesCleared: Int = 0,
    val currentCombo: Int = 0,
    val lastSolveMs: Long = 0L,
    val mismatchCount: Int = 0,
    val dragOffsetXCells: Float = 0f,
    val dragOffsetYCells: Float = -2.2f,
    val lastError: String? = null
)

/**
 * Shared reactive state bridge between [BotService] and the Jetpack Compose UI.
 */
object BotStateHolder {
    private val _state = MutableStateFlow(BotSnapshot())
    val state: StateFlow<BotSnapshot> = _state.asStateFlow()

    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

    // User preferences (offline)
    private val _maxSolveMs = MutableStateFlow(1000L)
    val maxSolveMs: StateFlow<Long> = _maxSolveMs.asStateFlow()

    private val _rolloutSets = MutableStateFlow(36)
    val rolloutSets: StateFlow<Int> = _rolloutSets.asStateFlow()

    private val _animationDelayMs = MutableStateFlow(420L)
    val animationDelayMs: StateFlow<Long> = _animationDelayMs.asStateFlow()

    private val _dragDurationMs = MutableStateFlow(260L)
    val dragDurationMs: StateFlow<Long> = _dragDurationMs.asStateFlow()

    private val _autoCalibrateOffset = MutableStateFlow(true)
    val autoCalibrateOffset: StateFlow<Boolean> = _autoCalibrateOffset.asStateFlow()

    // Appearance settings (Liquid Glass)
    private val _glassIntensity = MutableStateFlow(0.85f)
    val glassIntensity: StateFlow<Float> = _glassIntensity.asStateFlow()

    private val _chromaticStrength = MutableStateFlow(0.90f)
    val chromaticStrength: StateFlow<Float> = _chromaticStrength.asStateFlow()

    private val _disableEffectsWhenRunning = MutableStateFlow(true)
    val disableEffectsWhenRunning: StateFlow<Boolean> = _disableEffectsWhenRunning.asStateFlow()

    fun update(transform: (BotSnapshot) -> BotSnapshot) {
        _state.value = transform(_state.value)
    }

    fun appendLog(entry: LogEntry) {
        val current = _logs.value
        val next = ArrayList<LogEntry>(minOf(current.size + 1, 200))
        next.add(entry)
        val limit = minOf(current.size, 199)
        for (i in 0 until limit) next.add(current[i])
        _logs.value = next
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun setMaxSolveMs(v: Long) { _maxSolveMs.value = v.coerceIn(200L, 1000L) }
    fun setRolloutSets(v: Int) { _rolloutSets.value = v.coerceIn(0, 80) }
    fun setAnimationDelayMs(v: Long) { _animationDelayMs.value = v.coerceIn(200L, 1200L) }
    fun setDragDurationMs(v: Long) { _dragDurationMs.value = v.coerceIn(140L, 650L) }
    fun setAutoCalibrateOffset(v: Boolean) { _autoCalibrateOffset.value = v }
    fun setGlassIntensity(v: Float) { _glassIntensity.value = v.coerceIn(0f, 1f) }
    fun setChromaticStrength(v: Float) { _chromaticStrength.value = v.coerceIn(0f, 1f) }
    fun setDisableEffectsWhenRunning(v: Boolean) { _disableEffectsWhenRunning.value = v }
}
