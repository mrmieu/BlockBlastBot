package com.blockbot.solver

/**
 * Evaluates a Block Blast board state using fast bitboard features.
 */
class BoardEvaluator(val weights: EvaluationWeights = EvaluationWeights()) {

    /**
     * Evaluates [board] after placing a 3-piece set (or intermediate state).
     *
     * @param linesClearedTotal total rows+cols cleared during the placement sequence
     * @param multiLineClears number of individual placements that cleared 2+ lines simultaneously
     * @param comboStreak current active combo count after the sequence
     */
    fun evaluate(
        board: ULong,
        linesClearedTotal: Int = 0,
        multiLineClears: Int = 0,
        comboStreak: Int = 0
    ): Double {
        val empty = Bitboard.emptyCount(board)
        val isolatedEmpty = Bitboard.countIsolatedEmptyCells(board)
        val semiIsolated = Bitboard.countSemiIsolatedEmptyCells(board)
        val isolatedFilled = Bitboard.countIsolatedFilledCells(board)
        val transitions = Bitboard.countTransitions(board)
        val wallTransitions = Bitboard.countWallTransitions(board)
        val fit3x3 = Bitboard.count3x3Fits(board)
        val fit1x5 = Bitboard.count1x5Fits(board)
        val fit5x1 = Bitboard.count5x1Fits(board)
        val fit2x2 = Bitboard.count2x2Fits(board)
        val fit1x4 = Bitboard.count1x4Fits(board) + Bitboard.count4x1Fits(board)
        val fitRect = Bitboard.count2x3And3x2Fits(board)
        val smallPockets = Bitboard.countSmallPocketCells(board)
        val border = Bitboard.countBorderOccupied(board)
        val nearComplete = Bitboard.countNearCompleteLines(board)

        val w = weights
        var score = 0.0
        score += empty * w.emptyCells
        score += isolatedEmpty * w.isolatedEmpty
        score += semiIsolated * w.semiIsolatedEmpty
        score += isolatedFilled * w.isolatedFilled
        score += transitions * w.transitions
        score += wallTransitions * w.wallTransitions
        score += fit3x3 * w.fit3x3Count
        if (fit3x3 > 0) score += w.has3x3Bonus
        if (fit3x3 >= 2) score += w.twoPlus3x3Bonus
        score += fit1x5 * w.fit1x5Count
        if (fit1x5 > 0) score += w.has1x5Bonus
        score += fit5x1 * w.fit5x1Count
        if (fit5x1 > 0) score += w.has5x1Bonus
        score += fit2x2 * w.fit2x2Count
        score += fit1x4 * w.fit1x4And4x1Count
        score += fitRect * w.fit2x3And3x2Count
        score += smallPockets * w.smallPocketCells
        score += border * w.borderOccupied
        score += nearComplete * w.nearCompleteLines
        score += linesClearedTotal * w.linesCleared
        score += multiLineClears * w.multiLineBonus
        score += comboStreak.coerceAtMost(10) * w.comboBonus
        if (board == Bitboard.EMPTY) score += w.cleanBoardBonus

        return score
    }
}
