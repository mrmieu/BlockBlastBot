package com.blockbot.simulator

import com.blockbot.solver.Bitboard
import com.blockbot.solver.BlockSolver
import com.blockbot.solver.BoardEvaluator
import com.blockbot.solver.EvaluationWeights
import com.blockbot.solver.Piece
import com.blockbot.solver.PieceGenerator
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.sqrt
import kotlin.random.Random

data class GameResult(
    val turnsSurvived: Int,
    val linesCleared: Int,
    val score: Long,
    val maxCombo: Int,
    val reachedTarget: Boolean
)

data class BenchmarkReport(
    val label: String,
    val games: Int,
    val survived100: Int,
    val survived500: Int,
    val survived1000: Int,
    val meanTurns: Double,
    val stdTurns: Double,
    val medianTurns: Int,
    val p10Turns: Int,
    val p90Turns: Int,
    val minTurns: Int,
    val maxTurns: Int,
    val meanLines: Double,
    val elapsedMs: Long
) {
    val rate100: Double get() = survived100 * 100.0 / games
    val rate500: Double get() = survived500 * 100.0 / games
    val rate1000: Double get() = survived1000 * 100.0 / games

    fun format(): String = buildString {
        appendLine("=== $label ($games games, ${elapsedMs}ms) ===")
        appendLine("  Sống qua 100 lượt : $survived100 / $games (%.2f%%)".format(rate100))
        appendLine("  Sống qua 500 lượt : $survived500 / $games (%.2f%%)".format(rate500))
        appendLine("  Sống qua 1000 lượt: $survived1000 / $games (%.2f%%)".format(rate1000))
        appendLine("  Trung bình lượt   : %.1f ± %.1f (min=$minTurns, p10=$p10Turns, med=$medianTurns, p90=$p90Turns, max=$maxTurns)".format(meanTurns, stdTurns))
        appendLine("  Trung bình dòng xoá: %.1f".format(meanLines))
    }
}

/**
 * Strict offline Block Blast game simulator.
 * Rules are NEVER relaxed:
 * - Starts on an empty 8x8 board (strict standard).
 * - Each turn draws 3 random pieces from the weighted pool (independent, NOT guaranteed solvable).
 * - A turn is counted as survived ONLY when ALL 3 pieces can be legally placed in some order.
 * - Simultaneous row + column clears apply after each placement.
 */
class GameSimulator(
    val pieceGenerator: PieceGenerator = PieceGenerator(Piece.CLASSIC_PIECES),
    val maxTurns: Int = 1000
) {
    fun playFastHeuristic(weights: EvaluationWeights, seed: Long, limitTurns: Int = maxTurns): GameResult {
        val solver = BlockSolver(
            evaluator = BoardEvaluator(weights),
            pieceGenerator = pieceGenerator,
            topCandidates = 50,
            maxTimeMs = 1000L,
            maxRolloutSets = 0
        )
        val rng = Random(seed)
        var board = Bitboard.EMPTY
        var turns = 0
        var combo = 0
        var maxCombo = 0
        var totalLines = 0
        var score = 0L

        while (turns < limitTurns) {
            val p0 = pieceGenerator.nextPiece(rng)
            val p1 = pieceGenerator.nextPiece(rng)
            val p2 = pieceGenerator.nextPiece(rng)
            val res = solver.solveFastHeuristicOnly(board, p0, p1, p2, combo) ?: break
            board = res.finalBoard
            combo = res.endingCombo
            if (combo > maxCombo) maxCombo = combo
            totalLines += res.linesCleared
            score += (p0.cellCount + p1.cellCount + p2.cellCount).toLong() + res.linesCleared * 10L * (combo.coerceAtLeast(1))
            turns++
        }
        return GameResult(turns, totalLines, score, maxCombo, turns >= limitTurns)
    }

    fun playWithLookahead(
        weights: EvaluationWeights,
        seed: Long,
        rolloutSets: Int = 16,
        maxTimeMsPerTurn: Long = 1000L,
        limitTurns: Int = maxTurns
    ): GameResult {
        val solver = BlockSolver(
            evaluator = BoardEvaluator(weights),
            pieceGenerator = pieceGenerator,
            topCandidates = 50,
            maxTimeMs = maxTimeMsPerTurn,
            maxRolloutSets = rolloutSets,
            randomSeed = seed xor 0x5A5A5A5AL
        )
        val rng = Random(seed)
        var board = Bitboard.EMPTY
        var turns = 0
        var combo = 0
        var maxCombo = 0
        var totalLines = 0
        var score = 0L

        while (turns < limitTurns) {
            val set = pieceGenerator.nextSet(rng)
            val plan = solver.solve(board, set, combo) ?: break
            board = plan.finalBoard
            combo = plan.endingCombo
            if (combo > maxCombo) maxCombo = combo
            totalLines += plan.totalLinesCleared
            score += set.sumOf { it.cellCount }.toLong() + plan.totalLinesCleared * 10L * (combo.coerceAtLeast(1))
            turns++
        }
        return GameResult(turns, totalLines, score, maxCombo, turns >= limitTurns)
    }

    fun benchmarkParallel(
        label: String,
        weights: EvaluationWeights,
        games: Int = 1000,
        baseSeed: Long = 20261228L,
        useLookahead: Boolean = false,
        rolloutSets: Int = 16,
        threads: Int = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
    ): BenchmarkReport {
        val startMs = System.currentTimeMillis()
        val results = arrayOfNulls<GameResult>(games)
        val nextIdx = AtomicInteger(0)
        val executor = Executors.newFixedThreadPool(threads)
        val futures = (0 until threads).map {
            executor.submit {
                while (true) {
                    val i = nextIdx.getAndIncrement()
                    if (i >= games) break
                    val seed = baseSeed + i * 7919L
                    results[i] = if (useLookahead) {
                        playWithLookahead(weights, seed, rolloutSets = rolloutSets)
                    } else {
                        playFastHeuristic(weights, seed)
                    }
                }
            }
        }
        futures.forEach { it.get() }
        executor.shutdown()
        val elapsedMs = System.currentTimeMillis() - startMs

        val turnList = IntArray(games) { results[it]!!.turnsSurvived }
        val sorted = turnList.sortedArray()
        var s100 = 0
        var s500 = 0
        var s1000 = 0
        var sumTurns = 0.0
        var sumLines = 0.0
        for (i in 0 until games) {
            val r = results[i]!!
            if (r.turnsSurvived >= 100) s100++
            if (r.turnsSurvived >= 500) s500++
            if (r.turnsSurvived >= 1000) s1000++
            sumTurns += r.turnsSurvived
            sumLines += r.linesCleared
        }
        val mean = sumTurns / games
        var variance = 0.0
        for (t in turnList) {
            val d = t - mean
            variance += d * d
        }
        val std = sqrt(variance / games)

        return BenchmarkReport(
            label = label,
            games = games,
            survived100 = s100,
            survived500 = s500,
            survived1000 = s1000,
            meanTurns = mean,
            stdTurns = std,
            medianTurns = sorted[games / 2],
            p10Turns = sorted[(games * 0.10).toInt().coerceIn(0, games - 1)],
            p90Turns = sorted[(games * 0.90).toInt().coerceIn(0, games - 1)],
            minTurns = sorted[0],
            maxTurns = sorted[games - 1],
            meanLines = sumLines / games,
            elapsedMs = elapsedMs
        )
    }
}
