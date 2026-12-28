package com.blockbot.app.vision

/**
 * Normalized screen coordinates [0..1] for Block Blast so calibration automatically scales
 * across every screen resolution and aspect ratio.
 */
data class BoardCalibration(
    val boardLeft: Float = 0.0542f,
    val boardTop: Float = 0.2412f,
    val boardRight: Float = 0.9458f,
    val boardBottom: Float = 0.6406f,
    val trayTop: Float = 0.695f,
    val trayBottom: Float = 0.875f,
    val trayLeft: Float = 0.04f,
    val trayRight: Float = 0.96f,
    /** Approximate tray piece block size relative to board cell size (measured ~0.44 in Block Blast) */
    val trayScaleRatio: Float = 0.44f,
    /** Color distance threshold above adaptive empty-cell color to consider a board cell filled */
    val cellFillThreshold: Float = 36f,
    /** Color distance threshold above tray background to detect a piece block */
    val trayForegroundThreshold: Float = 44f,
    /** When true, BoardReader refines board rectangle automatically by locating the dark 8x8 frame */
    val autoDetectBoard: Boolean = true,
    /**
     * Vertical lift offset (in board cell units, negative = piece floats ABOVE the finger).
     * Block Blast lifts dragged pieces above your finger so you can see where they land.
     * GestureController auto-calibrates this value if a drop lands off by 1+ cells.
     */
    val dragOffsetYCells: Float = -2.2f,
    val dragOffsetXCells: Float = 0f
) {
    fun boardRectPx(width: Int, height: Int): FloatRect = FloatRect(
        left = boardLeft * width,
        top = boardTop * height,
        right = boardRight * width,
        bottom = boardBottom * height
    )

    fun trayRectPx(width: Int, height: Int): FloatRect = FloatRect(
        left = trayLeft * width,
        top = trayTop * height,
        right = trayRight * width,
        bottom = trayBottom * height
    )
}

data class FloatRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val cellWidth: Float get() = width / 8f
    val cellHeight: Float get() = height / 8f

    fun cellCenterX(col: Int): Float = left + (col + 0.5f) * cellWidth
    fun cellCenterY(row: Int): Float = top + (row + 0.5f) * cellHeight
}
