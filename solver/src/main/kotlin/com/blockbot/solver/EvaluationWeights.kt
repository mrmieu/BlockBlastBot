package com.blockbot.solver

/**
 * Heuristic evaluation weights for [BoardEvaluator].
 * These weights are optimized offline by the Genetic Algorithm in the `simulator` module.
 */
data class EvaluationWeights(
    val emptyCells: Double = 3.2,
    val isolatedEmpty: Double = -14.0,
    val semiIsolatedEmpty: Double = -3.8,
    val isolatedFilled: Double = -5.5,
    val transitions: Double = -4.2,
    val wallTransitions: Double = -1.6,
    val fit3x3Count: Double = 1.9,
    val has3x3Bonus: Double = 42.0,
    val twoPlus3x3Bonus: Double = 18.0,
    val fit1x5Count: Double = 1.5,
    val has1x5Bonus: Double = 22.0,
    val fit5x1Count: Double = 1.5,
    val has5x1Bonus: Double = 22.0,
    val fit2x2Count: Double = 0.75,
    val fit1x4And4x1Count: Double = 0.55,
    val fit2x3And3x2Count: Double = 0.65,
    val smallPocketCells: Double = -4.8,
    val borderOccupied: Double = 0.4,
    val nearCompleteLines: Double = 1.4,
    val linesCleared: Double = 3.0,
    val multiLineBonus: Double = 5.0,
    val comboBonus: Double = 1.6,
    val cleanBoardBonus: Double = 35.0
) {
    fun toDoubleArray(): DoubleArray = doubleArrayOf(
        emptyCells,
        isolatedEmpty,
        semiIsolatedEmpty,
        isolatedFilled,
        transitions,
        wallTransitions,
        fit3x3Count,
        has3x3Bonus,
        twoPlus3x3Bonus,
        fit1x5Count,
        has1x5Bonus,
        fit5x1Count,
        has5x1Bonus,
        fit2x2Count,
        fit1x4And4x1Count,
        fit2x3And3x2Count,
        smallPocketCells,
        borderOccupied,
        nearCompleteLines,
        linesCleared,
        multiLineBonus,
        comboBonus,
        cleanBoardBonus
    )

    companion object {
        const val PARAM_COUNT = 23

        fun fromDoubleArray(a: DoubleArray): EvaluationWeights {
            require(a.size == PARAM_COUNT) { "Expected $PARAM_COUNT weights, got ${a.size}" }
            return EvaluationWeights(
                emptyCells = a[0],
                isolatedEmpty = a[1],
                semiIsolatedEmpty = a[2],
                isolatedFilled = a[3],
                transitions = a[4],
                wallTransitions = a[5],
                fit3x3Count = a[6],
                has3x3Bonus = a[7],
                twoPlus3x3Bonus = a[8],
                fit1x5Count = a[9],
                has1x5Bonus = a[10],
                fit5x1Count = a[11],
                has5x1Bonus = a[12],
                fit2x2Count = a[13],
                fit1x4And4x1Count = a[14],
                fit2x3And3x2Count = a[15],
                smallPocketCells = a[16],
                borderOccupied = a[17],
                nearCompleteLines = a[18],
                linesCleared = a[19],
                multiLineBonus = a[20],
                comboBonus = a[21],
                cleanBoardBonus = a[22]
            )
        }
    }
}
