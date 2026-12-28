package com.blockbot.solver

/**
 * A single placement action for one piece from the tray.
 */
data class PieceMove(
    /** Original tray slot index (0, 1, or 2) */
    val slotIndex: Int,
    val piece: Piece,
    /** Target top-left board row (0..7) */
    val row: Int,
    /** Target top-left board column (0..7) */
    val col: Int,
    /** Expected board immediately BEFORE this placement */
    val boardBefore: ULong,
    /** Expected board immediately AFTER this placement and line clears */
    val boardAfter: ULong,
    /** Number of rows + columns cleared by this placement */
    val linesCleared: Int
)

/**
 * A complete plan for placing all currently available pieces (1, 2, or 3).
 */
data class MovePlan(
    val moves: List<PieceMove>,
    val finalBoard: ULong,
    val heuristicScore: Double,
    val lookaheadScore: Double,
    val survivalRate: Double,
    val totalLinesCleared: Int,
    val endingCombo: Int,
    val candidatesEvaluated: Int,
    val rolloutsPerCandidate: Int,
    val elapsedMs: Long
) {
    val finalScore: Double get() = lookaheadScore
}
