package com.blockbot.app.bot

import com.blockbot.solver.Bitboard
import com.blockbot.solver.Piece
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GestureControllerTest {

    @Test
    fun infersExactVerticalOffsetWhenPieceLandsOneRowLow() {
        val before = Bitboard.EMPTY
        val piece = Piece.SQ2
        // Intended (row=2, col=3), actually landed (row=3, col=3) -> dr = +1, dc = 0
        val actualAfter = Bitboard.placeAndClear(before, piece.shiftedMask(3, 3)).board

        val corr = GestureController.inferOffsetCorrection(
            boardBefore = before,
            actualBoardAfter = actualAfter,
            piece = piece,
            intendedRow = 2,
            intendedCol = 3,
            currentOffsetXCells = 0f,
            currentOffsetYCells = -2.2f
        )

        assertNotNull(corr)
        assertEquals(1, corr!!.deltaRows)
        assertEquals(0, corr.deltaCols)
        assertEquals(0f, corr.newOffsetXCells, 0.001f)
        // Piece landed 1 row lower than expected -> true offset is -1.2f instead of -2.2f
        assertEquals(-1.2f, corr.newOffsetYCells, 0.001f)
    }

    @Test
    fun infersOffsetEvenWhenLineClears() {
        val before = Bitboard.fromString(
            "........",
            "........",
            "######..", // missing (2,6) and (2,7)
            "........",
            "........",
            "........",
            "........",
            "........"
        )
        // Intended (1,6) (didn't clear), actually landed (2,6) -> cleared row 2!
        val actualAfter = Bitboard.placeAndClear(before, Piece.H2.shiftedMask(2, 6)).board
        assertEquals(Bitboard.EMPTY, actualAfter)

        val corr = GestureController.inferOffsetCorrection(
            boardBefore = before,
            actualBoardAfter = actualAfter,
            piece = Piece.H2,
            intendedRow = 1,
            intendedCol = 6,
            currentOffsetXCells = 0f,
            currentOffsetYCells = -2.2f
        )
        assertNotNull(corr)
        assertEquals(1, corr!!.deltaRows)
        assertEquals(0, corr.deltaCols)
        assertEquals(-1.2f, corr.newOffsetYCells, 0.001f)
    }

    @Test
    fun returnsNullWhenBoardUnchanged() {
        val corr = GestureController.inferOffsetCorrection(
            boardBefore = Bitboard.EMPTY,
            actualBoardAfter = Bitboard.EMPTY,
            piece = Piece.SQ2,
            intendedRow = 2,
            intendedCol = 2,
            currentOffsetXCells = 0f,
            currentOffsetYCells = -2.2f
        )
        assertNull(corr)
    }
}
