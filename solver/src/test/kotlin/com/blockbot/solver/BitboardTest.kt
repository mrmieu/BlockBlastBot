package com.blockbot.solver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BitboardTest {

    @Test
    fun setAndClearCellWorkAccurately() {
        var b = Bitboard.EMPTY
        assertEquals(64, Bitboard.emptyCount(b))
        b = Bitboard.setCell(b, 0, 0)
        b = Bitboard.setCell(b, 7, 7)
        b = Bitboard.setCell(b, 3, 5)
        assertTrue(Bitboard.isOccupied(b, 0, 0))
        assertTrue(Bitboard.isOccupied(b, 7, 7))
        assertTrue(Bitboard.isOccupied(b, 3, 5))
        assertFalse(Bitboard.isOccupied(b, 3, 4))
        assertEquals(3, Bitboard.occupiedCount(b))
        assertEquals(61, Bitboard.emptyCount(b))

        b = Bitboard.clearCell(b, 3, 5)
        assertFalse(Bitboard.isOccupied(b, 3, 5))
        assertEquals(2, Bitboard.occupiedCount(b))
    }

    @Test
    fun clearsSingleRow() {
        val b = Bitboard.fromString(
            "........",
            "........",
            "########",
            "#.......",
            "........",
            "........",
            "........",
            "........"
        )
        val res = Bitboard.clearLines(b)
        assertEquals(1, res.linesCleared)
        assertEquals(1, res.clearedRows)
        assertEquals(0, res.clearedCols)
        assertEquals(1, Bitboard.occupiedCount(res.board))
        assertTrue(Bitboard.isOccupied(res.board, 3, 0))
        assertEquals(res.board, Bitboard.clearLinesFast(b))
    }

    @Test
    fun clearsSingleColumn() {
        val b = Bitboard.fromString(
            "...#....",
            "...#....",
            "...#....",
            "...#....",
            "...#...#",
            "...#....",
            "...#....",
            "...#...."
        )
        val res = Bitboard.clearLines(b)
        assertEquals(1, res.linesCleared)
        assertEquals(0, res.clearedRows)
        assertEquals(1, res.clearedCols)
        assertEquals(1, Bitboard.occupiedCount(res.board))
        assertTrue(Bitboard.isOccupied(res.board, 4, 7))
    }

    @Test
    fun clearsRowAndColumnSimultaneously() {
        // Intersection at (2, 3) must clear BOTH row 2 and col 3 at once
        val b = Bitboard.fromString(
            "...#....",
            "...#....",
            "########",
            "...#....",
            "...#....",
            "...#....",
            "...#....",
            "...#...#"
        )
        val res = Bitboard.clearLines(b)
        assertEquals(2, res.linesCleared)
        assertEquals(1, res.clearedRows)
        assertEquals(1, res.clearedCols)
        assertEquals(1, Bitboard.occupiedCount(res.board))
        assertTrue(Bitboard.isOccupied(res.board, 7, 7))
        assertEquals(res.board, Bitboard.clearLinesFast(b))
    }

    @Test
    fun countsIsolatedEmptyCells() {
        val b = Bitboard.fromString(
            ".#......",
            "#.......",
            "........",
            "..#.....",
            ".#.#....",
            "..#.....",
            "........",
            "........"
        )
        // (0,0) and (4,2) are completely surrounded orthogonally by # or board border
        assertEquals(2, Bitboard.countIsolatedEmptyCells(b))
    }

    @Test
    fun counts3x3And1x5And5x1Fits() {
        // Completely empty 8x8 board:
        // 3x3 fits = 6 * 6 = 36
        // 1x5 fits = 8 * 4 = 32
        // 5x1 fits = 4 * 8 = 32
        assertEquals(36, Bitboard.count3x3Fits(Bitboard.EMPTY))
        assertEquals(32, Bitboard.count1x5Fits(Bitboard.EMPTY))
        assertEquals(32, Bitboard.count5x1Fits(Bitboard.EMPTY))
        assertEquals(49, Bitboard.count2x2Fits(Bitboard.EMPTY))

        // Full board has 0 fits
        assertEquals(0, Bitboard.count3x3Fits(Bitboard.FULL))
        assertEquals(0, Bitboard.count1x5Fits(Bitboard.FULL))
        assertEquals(0, Bitboard.count5x1Fits(Bitboard.FULL))
    }

    @Test
    fun transitionsAreZeroForEmptyAndFullAndPositiveForCheckerboard() {
        assertEquals(0, Bitboard.countTransitions(Bitboard.EMPTY))
        assertEquals(0, Bitboard.countTransitions(Bitboard.FULL))

        var checker = 0UL
        for (r in 0..7) {
            for (c in 0..7) {
                if ((r + c) % 2 == 0) checker = Bitboard.setCell(checker, r, c)
            }
        }
        // 7 horizontal transitions per row * 8 + 7 vertical transitions per col * 8 = 112
        assertEquals(112, Bitboard.countTransitions(checker))
    }
}
