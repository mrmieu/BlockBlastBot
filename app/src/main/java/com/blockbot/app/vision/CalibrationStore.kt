package com.blockbot.app.vision

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persists user coordinate calibrations and gesture auto-calibration offsets offline.
 */
object CalibrationStore {
    private const val PREFS = "blockbot_calibration"

    private val _calibration = MutableStateFlow(BoardCalibration())
    val calibration: StateFlow<BoardCalibration> = _calibration.asStateFlow()

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val def = BoardCalibration()
        _calibration.value = BoardCalibration(
            boardLeft = prefs.getFloat("boardLeft", def.boardLeft),
            boardTop = prefs.getFloat("boardTop", def.boardTop),
            boardRight = prefs.getFloat("boardRight", def.boardRight),
            boardBottom = prefs.getFloat("boardBottom", def.boardBottom),
            trayTop = prefs.getFloat("trayTop", def.trayTop),
            trayBottom = prefs.getFloat("trayBottom", def.trayBottom),
            trayLeft = prefs.getFloat("trayLeft", def.trayLeft),
            trayRight = prefs.getFloat("trayRight", def.trayRight),
            trayScaleRatio = prefs.getFloat("trayScaleRatio", def.trayScaleRatio),
            cellFillThreshold = prefs.getFloat("cellFillThreshold", def.cellFillThreshold),
            trayForegroundThreshold = prefs.getFloat("trayForegroundThreshold", def.trayForegroundThreshold),
            autoDetectBoard = prefs.getBoolean("autoDetectBoard", def.autoDetectBoard),
            dragOffsetYCells = prefs.getFloat("dragOffsetYCells", def.dragOffsetYCells),
            dragOffsetXCells = prefs.getFloat("dragOffsetXCells", def.dragOffsetXCells)
        )
        initialized = true
    }

    fun update(context: Context, value: BoardCalibration) {
        _calibration.value = value
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putFloat("boardLeft", value.boardLeft)
            .putFloat("boardTop", value.boardTop)
            .putFloat("boardRight", value.boardRight)
            .putFloat("boardBottom", value.boardBottom)
            .putFloat("trayTop", value.trayTop)
            .putFloat("trayBottom", value.trayBottom)
            .putFloat("trayLeft", value.trayLeft)
            .putFloat("trayRight", value.trayRight)
            .putFloat("trayScaleRatio", value.trayScaleRatio)
            .putFloat("cellFillThreshold", value.cellFillThreshold)
            .putFloat("trayForegroundThreshold", value.trayForegroundThreshold)
            .putBoolean("autoDetectBoard", value.autoDetectBoard)
            .putFloat("dragOffsetYCells", value.dragOffsetYCells)
            .putFloat("dragOffsetXCells", value.dragOffsetXCells)
            .apply()
    }

    fun updateDragOffset(context: Context, offsetXCells: Float, offsetYCells: Float) {
        val next = _calibration.value.copy(
            dragOffsetXCells = offsetXCells.coerceIn(-2.5f, 2.5f),
            dragOffsetYCells = offsetYCells.coerceIn(-5.5f, 2.5f)
        )
        update(context, next)
    }

    fun reset(context: Context) {
        update(context, BoardCalibration())
    }
}
