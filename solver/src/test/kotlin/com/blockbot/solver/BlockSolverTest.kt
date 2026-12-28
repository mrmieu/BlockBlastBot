package com.blockbot.solver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockSolverTest {

    @Test
    fun pieceCatalogHasUniqueMasksAndValidPlacementCounts() {
        val masks = Piece.ALL_PIECES.map { it.baseMask }.toSet()
        assertEquals("All canonical pieces must have unique masks", Piece.ALL_PIECES.size, masks.size)
        assertEquals(36, Piece.SQ3.placementCount)
        assertEquals(32, Piece.H5.placementCount)
        assertEquals(32, Piece.V5.placementCount)
        assertEquals(64, Piece.SINGLE.placementCount)
    }

    @Test
    fun solverFindsOrderDependentClearToPlace3x3() {
        // Board has NO room for a 3x3 right now, BUT placing SINGLE at (0,7) clears row 0
        // and placing H2 at (1,6) clears row 1, wait - make row 0 and row 1 and row 2 each missing 1 cell
        // Actually even simpler: only one open slot on row 4; clearing row 4 opens a 3x3 pocket!
        val board = Bitboard.fromString(
            "###..###",
            "###..###",
            "###..###",
            "###..###",
            "###.####", // only (4,3) empty -> clearing row 4 turns cols 3..4? Let's clear col 5 too!
            "###..###",
            "###..###",
            "###..###"
        )
        // Better: rows 0..2 completely full except col 5; cols 0..4 filled in rows 0..2; cols 5..7 empty in rows 3..7
        // Actually make rows 0, 1, 2 full except ONE cell at (0,0), (1,0), (2,0) — H2 can't fit horizontally
        // Make a 3x3 region at rows 0..2, cols 5..7 blocked ONLY by a full row 2!
        val board2 = Bitboard.fromString(
            "#####...",
            "#####...",
            "######.#", // missing (2,6) only -> place SINGLE at (2,6) clears ONLY row 2!
            "#####...",
            "#####...",
            "#.######",
            "#.#.##.#",
            ".#.#.#.#"
        )
        assertFalse("3x3 must not fit before clearing row 2", Piece.SQ3.canFitAnywhere(board2))
        val solver = BlockSolver(maxTimeMs = 500L, maxRolloutSets = 10, randomSeed = 42L)
        val plan = solver.solve(board2, listOf(Piece.SQ3, Piece.SINGLE, Piece.H2))
        assertNotNull("Solver must find order-dependent solution clearing row 2 before placing 3x3", plan)
        val singleIdx = plan!!.moves.indexOfFirst { it.piece == Piece.SINGLE }
        val sq3Idx = plan.moves.indexOfFirst { it.piece == Piece.SQ3 }
        assertTrue("A clearing move must happen before SQ3 can be placed", singleIdx < sq3Idx)
        assertTrue(
            "Total lines cleared before SQ3 must be >= 1",
            plan.moves.take(sq3Idx).sumOf { it.linesCleared } >= 1
        )
        // Verify every move in the plan is legal
        var b = board2
        for (m in plan.moves) {
            assertTrue(m.piece.canPlace(b, m.row, m.col))
            b = Bitboard.placeAndClear(b, m.piece.shiftedMask(m.row, m.col)).board
            assertEquals(m.boardAfter, b)
        }
    }

    @Test
    fun solverRespectsOneSecondBudgetAndReturnsValidMoves() {
        val board = Bitboard.EMPTY
        val solver = BlockSolver(
            topCandidates = 50,
            maxTimeMs = 1000L,
            maxRolloutSets = 30,
            randomSeed = 123L
        )
        val start = System.currentTimeMillis()
        val plan = solver.solve(board, listOf(Piece.SINGLE, Piece.H2, Piece.V2))
        val elapsed = System.currentTimeMillis() - start

        assertNotNull(plan)
        assertEquals(3, plan!!.moves.size)
        assertEquals(setOf(0, 1, 2), plan.moves.map { it.slotIndex }.toSet())
        assertTrue("Solver took ${elapsed}ms (> 1250ms)", elapsed <= 1250L)
        assertTrue("Plan elapsedMs should be <= 1000ms, got ${plan.elapsedMs}", plan.elapsedMs <= 1000L)
    }

    @Test
    fun solverHandlesPartialTrayWithNullSlots() {
        val board = Bitboard.EMPTY
        val solver = BlockSolver(maxTimeMs = 300L, maxRolloutSets = 5, randomSeed = 7L)
        val plan = solver.solve(board, listOf(null, Piece.SQ2, null))
        assertNotNull(plan)
        assertEquals(1, plan!!.moves.size)
        assertEquals(1, plan.moves[0].slotIndex)
        assertEquals(Piece.SQ2, plan.moves[0].piece)
    }

    @Test
    fun solverReturnsNullWhenNoSequenceFits() {
        val nearlyFull = Bitboard.FULL xor 1UL // only (0,0) empty
        val solver = BlockSolver(maxTimeMs = 300L, maxRolloutSets = 5, randomSeed = 1L)
        val plan = solver.solve(nearlyFull, listOf(Piece.SQ3, Piece.H5, Piece.SQ2))
        assertNull(plan)
    }

    @Test
    fun evaluatorPrefersCleanOpenBoardOverFragmentedBoard() {
        val evaluator = BoardEvaluator()
        val clean = Bitboard.fromString(
            "###.....",
            "###.....",
            "###.....",
            "........",
            "........",
            "........",
            "........",
            "........"
        )
        val messy = Bitboard.fromString(
            "#.#.#...",
            ".#.#.#..",
            "#.#.#...",
            "........",
            "........",
            "........",
            "........",
            "........"
        )
        assertTrue(
            "Clean compact board must score higher than fragmented checkerboard",
            evaluator.evaluate(clean) > evaluator.evaluate(messy)
        )
    }
}
