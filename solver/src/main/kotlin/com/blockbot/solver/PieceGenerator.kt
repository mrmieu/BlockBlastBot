package com.blockbot.solver

import kotlin.random.Random

/**
 * Generates realistic 3-piece sets for both simulation and lookahead rollouts.
 */
class PieceGenerator(
    val pool: List<Piece> = Piece.CLASSIC_PIECES
) {
    private val cumulativeWeights: IntArray
    private val totalWeight: Int

    init {
        require(pool.isNotEmpty()) { "Piece pool must not be empty" }
        cumulativeWeights = IntArray(pool.size)
        var sum = 0
        for (i in pool.indices) {
            sum += pool[i].spawnWeight.coerceAtLeast(1)
            cumulativeWeights[i] = sum
        }
        totalWeight = sum
    }

    fun nextPiece(random: Random): Piece {
        val r = random.nextInt(totalWeight)
        var lo = 0
        var hi = cumulativeWeights.size - 1
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (cumulativeWeights[mid] <= r) lo = mid + 1 else hi = mid
        }
        return pool[lo]
    }

    fun nextSet(random: Random): List<Piece> = listOf(
        nextPiece(random),
        nextPiece(random),
        nextPiece(random)
    )

    /**
     * Generates a fair random set into a pre-allocated array to reduce GC pressure.
     */
    fun fillSet(random: Random, out: Array<Piece>) {
        out[0] = nextPiece(random)
        out[1] = nextPiece(random)
        out[2] = nextPiece(random)
    }

    /**
     * Generates a set without repeating the exact same piece 3 times in a row (matches typical
     * game anti-frustration feel). Note: still strictly random and NOT guaranteed solvable!
     */
    fun nextVariedSet(random: Random): List<Piece> {
        val p0 = nextPiece(random)
        val p1 = nextPiece(random)
        var p2 = nextPiece(random)
        if (p0 == p1 && p1 == p2 && pool.size > 1) {
            p2 = nextPiece(random)
        }
        return listOf(p0, p1, p2)
    }
}
