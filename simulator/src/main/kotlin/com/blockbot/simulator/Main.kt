package com.blockbot.simulator

import com.blockbot.solver.EvaluationWeights
import com.blockbot.solver.Piece
import com.blockbot.solver.PieceGenerator

fun main(args: Array<String>) {
    val mode = args.firstOrNull() ?: "simulate"
    val useAllPieces = args.contains("--all-pieces")
    val pool = if (useAllPieces) Piece.ALL_PIECES else Piece.CLASSIC_PIECES
    val sim = GameSimulator(pieceGenerator = PieceGenerator(pool), maxTurns = 1000)

    when (mode) {
        "simulate" -> {
            val games = args.argInt("--games", 1000)
            val lookahead = args.contains("--lookahead")
            val rollouts = args.argInt("--rollouts", 12)
            println("Pool: ${pool.size} pieces (${if (useAllPieces) "ALL incl. diagonals" else "CLASSIC"})")
            val report = sim.benchmarkParallel(
                label = if (lookahead) "Top-50 + Lookahead($rollouts)" else "Heuristic-only",
                weights = EvaluationWeights(),
                games = games,
                useLookahead = lookahead,
                rolloutSets = rollouts
            )
            println(report.format())
        }
        "optimize" -> {
            val gens = args.argInt("--gens", 8)
            val pop = args.argInt("--pop", 20)
            val evalGames = args.argInt("--eval-games", 30)
            val benchGames = args.argInt("--bench-games", 1000)
            println("Optimizing weights: pop=$pop, gens=$gens, evalGames=$evalGames, pool=${pool.size} pieces")
            val ga = GeneticOptimizer(
                simulator = sim,
                populationSize = pop,
                generations = gens,
                gamesPerEval = evalGames
            )
            val best = ga.optimize(EvaluationWeights())
            println("\nBest EvaluationWeights:")
            println(formatWeightsKotlin(best))
            val report = sim.benchmarkParallel(
                label = "GA-Optimized Heuristic-only",
                weights = best,
                games = benchGames,
                useLookahead = false
            )
            println("\n" + report.format())
        }
        else -> {
            println("Usage: simulate [--games N] [--lookahead] [--rollouts K] [--all-pieces] | optimize [--gens G] [--pop P] [--eval-games E] [--bench-games B] [--all-pieces]")
        }
    }
}

private fun Array<String>.argInt(flag: String, default: Int): Int {
    val idx = indexOf(flag)
    return if (idx >= 0 && idx + 1 < size) this[idx + 1].toIntOrNull() ?: default else default
}

private fun formatWeightsKotlin(w: EvaluationWeights): String = buildString {
    appendLine("EvaluationWeights(")
    appendLine("    emptyCells = %.4f,".format(w.emptyCells))
    appendLine("    isolatedEmpty = %.4f,".format(w.isolatedEmpty))
    appendLine("    semiIsolatedEmpty = %.4f,".format(w.semiIsolatedEmpty))
    appendLine("    isolatedFilled = %.4f,".format(w.isolatedFilled))
    appendLine("    transitions = %.4f,".format(w.transitions))
    appendLine("    wallTransitions = %.4f,".format(w.wallTransitions))
    appendLine("    fit3x3Count = %.4f,".format(w.fit3x3Count))
    appendLine("    has3x3Bonus = %.4f,".format(w.has3x3Bonus))
    appendLine("    twoPlus3x3Bonus = %.4f,".format(w.twoPlus3x3Bonus))
    appendLine("    fit1x5Count = %.4f,".format(w.fit1x5Count))
    appendLine("    has1x5Bonus = %.4f,".format(w.has1x5Bonus))
    appendLine("    fit5x1Count = %.4f,".format(w.fit5x1Count))
    appendLine("    has5x1Bonus = %.4f,".format(w.has5x1Bonus))
    appendLine("    fit2x2Count = %.4f,".format(w.fit2x2Count))
    appendLine("    fit1x4And4x1Count = %.4f,".format(w.fit1x4And4x1Count))
    appendLine("    fit2x3And3x2Count = %.4f,".format(w.fit2x3And3x2Count))
    appendLine("    smallPocketCells = %.4f,".format(w.smallPocketCells))
    appendLine("    borderOccupied = %.4f,".format(w.borderOccupied))
    appendLine("    nearCompleteLines = %.4f,".format(w.nearCompleteLines))
    appendLine("    linesCleared = %.4f,".format(w.linesCleared))
    appendLine("    multiLineBonus = %.4f,".format(w.multiLineBonus))
    appendLine("    comboBonus = %.4f,".format(w.comboBonus))
    appendLine("    cleanBoardBonus = %.4f".format(w.cleanBoardBonus))
    append(")")
}
