package com.blockbot.simulator

import com.blockbot.solver.EvaluationWeights
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random

/**
 * Genetic Algorithm optimizer for [EvaluationWeights].
 * Evolves a population of weight vectors using strict Block Blast simulation fitness.
 */
class GeneticOptimizer(
    val simulator: GameSimulator = GameSimulator(maxTurns = 1000),
    val populationSize: Int = 24,
    val generations: Int = 10,
    val gamesPerEval: Int = 40,
    val eliteCount: Int = 4,
    val mutationRate: Double = 0.25,
    val mutationScale: Double = 0.22,
    val seed: Long = 42L,
    val threads: Int = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
) {
    private data class Individual(val weights: DoubleArray, val fitness: Double, val rate500: Double, val meanTurns: Double)

    fun optimize(initial: EvaluationWeights = EvaluationWeights()): EvaluationWeights {
        val rng = Random(seed)
        val base = initial.toDoubleArray()
        var population = MutableList(populationSize) { idx ->
            if (idx == 0) base.copyOf()
            else mutate(base, rng, rate = 0.55, scale = 0.40)
        }

        val executor = Executors.newFixedThreadPool(threads)
        var bestOverall: Individual? = null

        try {
            for (gen in 0 until generations) {
                val genSeed = seed + gen * 104729L
                val evaluated = arrayOfNulls<Individual>(populationSize)
                val nextIdx = AtomicInteger(0)

                val futures = (0 until threads).map {
                    executor.submit {
                        while (true) {
                            val i = nextIdx.getAndIncrement()
                            if (i >= populationSize) break
                            val w = EvaluationWeights.fromDoubleArray(population[i])
                            var sumTurns = 0.0
                            var s500 = 0
                            var s1000 = 0
                            for (g in 0 until gamesPerEval) {
                                // Use shared seeds within a generation for fair comparison (CRN)
                                val res = simulator.playFastHeuristic(w, genSeed + g * 3571L, limitTurns = 650)
                                sumTurns += res.turnsSurvived
                                if (res.turnsSurvived >= 500) s500++
                                if (res.turnsSurvived >= 650) s1000++
                            }
                            val meanT = sumTurns / gamesPerEval
                            val r500 = s500.toDouble() / gamesPerEval
                            // Fitness strongly rewards surviving past 500 turns, with meanTurns as smooth gradient
                            val fitness = r500 * 600.0 + meanT + (s1000.toDouble() / gamesPerEval) * 80.0
                            evaluated[i] = Individual(population[i].copyOf(), fitness, r500, meanT)
                        }
                    }
                }
                futures.forEach { it.get() }

                val ranked = evaluated.filterNotNull().sortedByDescending { it.fitness }
                val genBest = ranked[0]
                if (bestOverall == null || genBest.fitness > bestOverall!!.fitness) {
                    bestOverall = genBest
                }
                println(
                    "Gen ${gen + 1}/$generations | best mean=%.1f turns, >=500: %.1f%%, fitness=%.1f | median mean=%.1f".format(
                        genBest.meanTurns,
                        genBest.rate500 * 100.0,
                        genBest.fitness,
                        ranked[ranked.size / 2].meanTurns
                    )
                )

                // Build next generation
                val nextPop = ArrayList<DoubleArray>(populationSize)
                for (e in 0 until eliteCount.coerceAtMost(ranked.size)) {
                    nextPop.add(ranked[e].weights.copyOf())
                }
                while (nextPop.size < populationSize) {
                    val p1 = tournamentSelect(ranked, rng)
                    val p2 = tournamentSelect(ranked, rng)
                    val child = crossover(p1.weights, p2.weights, rng)
                    nextPop.add(mutate(child, rng, mutationRate, mutationScale))
                }
                population = nextPop
            }
        } finally {
            executor.shutdown()
        }

        val winner = bestOverall ?: Individual(base, 0.0, 0.0, 0.0)
        return EvaluationWeights.fromDoubleArray(winner.weights)
    }

    private fun tournamentSelect(ranked: List<Individual>, rng: Random): Individual {
        var best = ranked[rng.nextInt(ranked.size)]
        for (i in 0 until 2) {
            val cand = ranked[rng.nextInt(ranked.size)]
            if (cand.fitness > best.fitness) best = cand
        }
        return best
    }

    private fun crossover(a: DoubleArray, b: DoubleArray, rng: Random): DoubleArray {
        return DoubleArray(a.size) { i ->
            val alpha = rng.nextDouble()
            when (rng.nextInt(3)) {
                0 -> a[i]
                1 -> b[i]
                else -> a[i] * alpha + b[i] * (1.0 - alpha)
            }
        }
    }

    private fun mutate(src: DoubleArray, rng: Random, rate: Double, scale: Double): DoubleArray {
        val out = src.copyOf()
        // Keep sign conventions sane while allowing weights to scale freely
        val isPositive = booleanArrayOf(
            true, false, false, false, false,
            false, true, true, true, true,
            true, true, true, true, true,
            true, false, true, true, true,
            true, true, true
        )
        for (i in out.indices) {
            if (rng.nextDouble() < rate) {
                val factor = 1.0 + (rng.nextDouble() * 2.0 - 1.0) * scale
                val additive = (rng.nextDouble() * 2.0 - 1.0) * scale
                var v = out[i] * factor + (if (isPositive[i]) additive else -additive)
                v = if (isPositive[i]) v.coerceIn(0.0, 80.0) else v.coerceIn(-40.0, 0.0)
                out[i] = v
            }
        }
        return out
    }
}
