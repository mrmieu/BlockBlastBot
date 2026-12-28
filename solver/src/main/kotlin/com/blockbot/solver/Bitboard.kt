package com.blockbot.solver

/**
 * High-speed 8x8 bitboard utilities for Block Blast.
 *
 * Bit mapping: bit index = row * 8 + col, where row 0 is top, col 0 is left.
 * A bit set to 1 represents an occupied cell; 0 represents an empty cell.
 */
object Bitboard {
    const val SIZE = 8
    const val TOTAL_CELLS = 64
    const val EMPTY: ULong = 0UL
    const val FULL: ULong = ULong.MAX_VALUE

    const val ROW_0: ULong = 0x00000000000000FFUL
    const val ROW_7: ULong = 0xFF00000000000000UL
    const val COL_0: ULong = 0x0101010101010101UL
    const val COL_7: ULong = 0x8080808080808080UL
    const val NOT_COL_0: ULong = 0xFEFEFEFEFEFEFEFEUL
    const val NOT_COL_7: ULong = 0x7F7F7F7F7F7F7F7FUL

    // Valid anchor masks for multi-cell fits
    private const val MASK_COLS_0_TO_5: ULong = 0x3F3F3F3F3F3F3F3FUL
    private const val MASK_COLS_0_TO_6: ULong = 0x7F7F7F7F7F7F7F7FUL
    private const val MASK_COLS_0_TO_4: ULong = 0x1F1F1F1F1F1F1F1FUL
    private const val MASK_COLS_0_TO_3: ULong = 0x0F0F0F0F0F0F0F0FUL
    private const val MASK_ROWS_0_TO_5: ULong = 0x0000FFFFFFFFFFFFUL
    private const val MASK_ROWS_0_TO_6: ULong = 0x00FFFFFFFFFFFFFFUL
    private const val MASK_ROWS_0_TO_4: ULong = 0x000000FFFFFFFFFFUL
    private const val MASK_ROWS_0_TO_3: ULong = 0x00000000FFFFFFFFUL
    val BORDER_MASK: ULong = ROW_0 or ROW_7 or COL_0 or COL_7

    // Precomputed row and column masks for fast clearing
    val ROW_MASKS: LongArray = LongArray(8) { r -> (0xFFL shl (r * 8)) }
    val COL_MASKS: LongArray = LongArray(8) { c -> (0x0101010101010101L shl c) }

    fun bitIndex(row: Int, col: Int): Int = (row shl 3) or col

    fun isOccupied(board: ULong, row: Int, col: Int): Boolean {
        return ((board shr bitIndex(row, col)) and 1UL) != 0UL
    }

    fun setCell(board: ULong, row: Int, col: Int): ULong {
        require(row in 0..7 && col in 0..7) { "Cell ($row, $col) out of bounds" }
        return board or (1UL shl bitIndex(row, col))
    }

    fun clearCell(board: ULong, row: Int, col: Int): ULong {
        require(row in 0..7 && col in 0..7) { "Cell ($row, $col) out of bounds" }
        return board and (1UL shl bitIndex(row, col)).inv()
    }

    fun occupiedCount(board: ULong): Int = board.countOneBits()

    fun emptyCount(board: ULong): Int = TOTAL_CELLS - board.countOneBits()

    /**
     * Places a pre-shifted piece mask onto [board] and simultaneously clears all completed rows
     * and columns (Block Blast clears full rows and columns simultaneously after each placement).
     *
     * Returns packed result: see [ClearResult].
     */
    fun placeAndClear(board: ULong, shiftedMask: ULong): ClearResult {
        val placed = board or shiftedMask
        return clearLines(placed)
    }

    /**
     * Clears all full rows and columns simultaneously.
     */
    fun clearLines(board: ULong): ClearResult {
        val b = board.toLong()
        var clearMask = 0L
        var clearedRows = 0
        var clearedCols = 0

        // Unrolled checks are very hot in solver/simulator loops
        if ((b and 0x00000000000000FFL) == 0x00000000000000FFL) { clearMask = clearMask or 0x00000000000000FFL; clearedRows++ }
        if ((b and 0x000000000000FF00L) == 0x000000000000FF00L) { clearMask = clearMask or 0x000000000000FF00L; clearedRows++ }
        if ((b and 0x0000000000FF0000L) == 0x0000000000FF0000L) { clearMask = clearMask or 0x0000000000FF0000L; clearedRows++ }
        if ((b and 0x00000000FF000000L) == 0x00000000FF000000L) { clearMask = clearMask or 0x00000000FF000000L; clearedRows++ }
        if ((b and 0x000000FF00000000L) == 0x000000FF00000000L) { clearMask = clearMask or 0x000000FF00000000L; clearedRows++ }
        if ((b and 0x0000FF0000000000L) == 0x0000FF0000000000L) { clearMask = clearMask or 0x0000FF0000000000L; clearedRows++ }
        if ((b and 0x00FF000000000000L) == 0x00FF000000000000L) { clearMask = clearMask or 0x00FF000000000000L; clearedRows++ }
        if ((b and -72057594037927936L) == -72057594037927936L) { clearMask = clearMask or -72057594037927936L; clearedRows++ }

        if ((b and 0x0101010101010101L) == 0x0101010101010101L) { clearMask = clearMask or 0x0101010101010101L; clearedCols++ }
        if ((b and 0x0202020202020202L) == 0x0202020202020202L) { clearMask = clearMask or 0x0202020202020202L; clearedCols++ }
        if ((b and 0x0404040404040404L) == 0x0404040404040404L) { clearMask = clearMask or 0x0404040404040404L; clearedCols++ }
        if ((b and 0x0808080808080808L) == 0x0808080808080808L) { clearMask = clearMask or 0x0808080808080808L; clearedCols++ }
        if ((b and 0x1010101010101010L) == 0x1010101010101010L) { clearMask = clearMask or 0x1010101010101010L; clearedCols++ }
        if ((b and 0x2020202020202020L) == 0x2020202020202020L) { clearMask = clearMask or 0x2020202020202020L; clearedCols++ }
        if ((b and 0x4040404040404040L) == 0x4040404040404040L) { clearMask = clearMask or 0x4040404040404040L; clearedCols++ }
        if ((b and -9187201950435737472L) == -9187201950435737472L) { clearMask = clearMask or -9187201950435737472L; clearedCols++ }

        val lines = clearedRows + clearedCols
        return if (lines == 0) {
            ClearResult(board, 0, 0, 0)
        } else {
            ClearResult((b and clearMask.inv()).toULong(), lines, clearedRows, clearedCols)
        }
    }

    /**
     * Zero-allocation fast clear for inner search loops.
     * Returns the resulting board only.
     */
    fun clearLinesFast(board: ULong): ULong {
        val b = board.toLong()
        var clearMask = 0L

        if ((b and 0x00000000000000FFL) == 0x00000000000000FFL) clearMask = clearMask or 0x00000000000000FFL
        if ((b and 0x000000000000FF00L) == 0x000000000000FF00L) clearMask = clearMask or 0x000000000000FF00L
        if ((b and 0x0000000000FF0000L) == 0x0000000000FF0000L) clearMask = clearMask or 0x0000000000FF0000L
        if ((b and 0x00000000FF000000L) == 0x00000000FF000000L) clearMask = clearMask or 0x00000000FF000000L
        if ((b and 0x000000FF00000000L) == 0x000000FF00000000L) clearMask = clearMask or 0x000000FF00000000L
        if ((b and 0x0000FF0000000000L) == 0x0000FF0000000000L) clearMask = clearMask or 0x0000FF0000000000L
        if ((b and 0x00FF000000000000L) == 0x00FF000000000000L) clearMask = clearMask or 0x00FF000000000000L
        if ((b and -72057594037927936L) == -72057594037927936L) clearMask = clearMask or -72057594037927936L

        if ((b and 0x0101010101010101L) == 0x0101010101010101L) clearMask = clearMask or 0x0101010101010101L
        if ((b and 0x0202020202020202L) == 0x0202020202020202L) clearMask = clearMask or 0x0202020202020202L
        if ((b and 0x0404040404040404L) == 0x0404040404040404L) clearMask = clearMask or 0x0404040404040404L
        if ((b and 0x0808080808080808L) == 0x0808080808080808L) clearMask = clearMask or 0x0808080808080808L
        if ((b and 0x1010101010101010L) == 0x1010101010101010L) clearMask = clearMask or 0x1010101010101010L
        if ((b and 0x2020202020202020L) == 0x2020202020202020L) clearMask = clearMask or 0x2020202020202020L
        if ((b and 0x4040404040404040L) == 0x4040404040404040L) clearMask = clearMask or 0x4040404040404040L
        if ((b and -9187201950435737472L) == -9187201950435737472L) clearMask = clearMask or -9187201950435737472L

        return if (clearMask == 0L) board else (b and clearMask.inv()).toULong()
    }

    /**
     * Counts lines cleared when clearing [board], without allocating.
     */
    fun countFullLines(board: ULong): Int {
        val b = board.toLong()
        var lines = 0
        if ((b and 0x00000000000000FFL) == 0x00000000000000FFL) lines++
        if ((b and 0x000000000000FF00L) == 0x000000000000FF00L) lines++
        if ((b and 0x0000000000FF0000L) == 0x0000000000FF0000L) lines++
        if ((b and 0x00000000FF000000L) == 0x00000000FF000000L) lines++
        if ((b and 0x000000FF00000000L) == 0x000000FF00000000L) lines++
        if ((b and 0x0000FF0000000000L) == 0x0000FF0000000000L) lines++
        if ((b and 0x00FF000000000000L) == 0x00FF000000000000L) lines++
        if ((b and -72057594037927936L) == -72057594037927936L) lines++
        if ((b and 0x0101010101010101L) == 0x0101010101010101L) lines++
        if ((b and 0x0202020202020202L) == 0x0202020202020202L) lines++
        if ((b and 0x0404040404040404L) == 0x0404040404040404L) lines++
        if ((b and 0x0808080808080808L) == 0x0808080808080808L) lines++
        if ((b and 0x1010101010101010L) == 0x1010101010101010L) lines++
        if ((b and 0x2020202020202020L) == 0x2020202020202020L) lines++
        if ((b and 0x4040404040404040L) == 0x4040404040404040L) lines++
        if ((b and -9187201950435737472L) == -9187201950435737472L) lines++
        return lines
    }

    /**
     * Counts isolated empty cells (empty cells surrounded orthogonally by occupied cells or edges).
     */
    fun countIsolatedEmptyCells(board: ULong): Int {
        val empty = board.inv()
        val upBlocked = (board shl 8) or ROW_0
        val downBlocked = (board shr 8) or ROW_7
        val leftBlocked = ((board and NOT_COL_7) shl 1) or COL_0
        val rightBlocked = ((board and NOT_COL_0) shr 1) or COL_7
        return (empty and upBlocked and downBlocked and leftBlocked and rightBlocked).countOneBits()
    }

    /**
     * Counts isolated single-block "islands" (occupied cells with no occupied orthogonal neighbors).
     */
    fun countIsolatedFilledCells(board: ULong): Int {
        val empty = board.inv()
        val upEmpty = (empty shl 8) or ROW_0
        val downEmpty = (empty shr 8) or ROW_7
        val leftEmpty = ((empty and NOT_COL_7) shl 1) or COL_0
        val rightEmpty = ((empty and NOT_COL_0) shr 1) or COL_7
        return (board and upEmpty and downEmpty and leftEmpty and rightEmpty).countOneBits()
    }

    /**
     * Counts empty cells that have at most 1 empty orthogonal neighbor (tight crevices / dead ends).
     * Pure branchless bitboard implementation (~10x faster than looping empty bits).
     */
    fun countSemiIsolatedEmptyCells(board: ULong): Int {
        val empty = board.inv()
        val u = empty shl 8
        val d = empty shr 8
        val l = (empty and NOT_COL_7) shl 1
        val r = (empty and NOT_COL_0) shr 1
        val atLeast2 = (u and d) or (u and l) or (u and r) or (d and l) or (d and r) or (l and r)
        return (empty and atLeast2.inv()).countOneBits()
    }

    /**
     * Horizontal + vertical state transitions between adjacent cells (measures roughness/bumpiness).
     * Low transitions = clean, compact clusters and big contiguous open regions.
     */
    fun countTransitions(board: ULong): Int {
        val horiz = ((board xor (board shr 1)) and NOT_COL_7).countOneBits()
        val vert = ((board xor (board shr 8)) and MASK_ROWS_0_TO_6).countOneBits()
        return horiz + vert
    }

    /**
     * Wall-aware transitions (Dellacherie-style): treats the 4 outer board walls as occupied cells.
     * Encourages packing blocks cleanly against edges and corners without leaving narrow gaps.
     */
    fun countWallTransitions(board: ULong): Int {
        val internal = countTransitions(board)
        val wallGaps = (ROW_0 and board.inv()).countOneBits() +
            (ROW_7 and board.inv()).countOneBits() +
            (COL_0 and board.inv()).countOneBits() +
            (COL_7 and board.inv()).countOneBits()
        return internal + wallGaps
    }

    /**
     * Number of valid placements for a 3x3 empty square.
     */
    fun count3x3Fits(board: ULong): Int {
        val empty = board.inv()
        val h3 = empty and (empty shr 1) and (empty shr 2) and MASK_COLS_0_TO_5
        val sq3 = h3 and (h3 shr 8) and (h3 shr 16) and MASK_ROWS_0_TO_5
        return sq3.countOneBits()
    }

    /**
     * Number of valid placements for a 2x2 empty square.
     */
    fun count2x2Fits(board: ULong): Int {
        val empty = board.inv()
        val h2 = empty and (empty shr 1) and MASK_COLS_0_TO_6
        val sq2 = h2 and (h2 shr 8) and MASK_ROWS_0_TO_6
        return sq2.countOneBits()
    }

    /**
     * Number of valid placements for a horizontal 1x5 bar.
     */
    fun count1x5Fits(board: ULong): Int {
        val empty = board.inv()
        val h5 = empty and (empty shr 1) and (empty shr 2) and (empty shr 3) and (empty shr 4) and MASK_COLS_0_TO_3
        return h5.countOneBits()
    }

    /**
     * Number of valid placements for a vertical 5x1 bar.
     */
    fun count5x1Fits(board: ULong): Int {
        val empty = board.inv()
        val v5 = empty and (empty shr 8) and (empty shr 16) and (empty shr 24) and (empty shr 32) and MASK_ROWS_0_TO_3
        return v5.countOneBits()
    }

    /**
     * Number of valid placements for a horizontal 1x4 bar.
     */
    fun count1x4Fits(board: ULong): Int {
        val empty = board.inv()
        val h4 = empty and (empty shr 1) and (empty shr 2) and (empty shr 3) and MASK_COLS_0_TO_4
        return h4.countOneBits()
    }

    /**
     * Number of valid placements for a vertical 4x1 bar.
     */
    fun count4x1Fits(board: ULong): Int {
        val empty = board.inv()
        val v4 = empty and (empty shr 8) and (empty shr 16) and (empty shr 24) and MASK_ROWS_0_TO_4
        return v4.countOneBits()
    }

    /**
     * Counts 2x3 and 3x2 empty rectangles combined.
     */
    fun count2x3And3x2Fits(board: ULong): Int {
        val empty = board.inv()
        val h2 = empty and (empty shr 1) and MASK_COLS_0_TO_6
        val r2x3 = h2 and (h2 shr 8) and (h2 shr 16) and MASK_ROWS_0_TO_5
        val h3 = empty and (empty shr 1) and (empty shr 2) and MASK_COLS_0_TO_5
        val r3x2 = h3 and (h3 shr 8) and MASK_ROWS_0_TO_6
        return r2x3.countOneBits() + r3x2.countOneBits()
    }

    /**
     * Counts occupied cells touching the board perimeter (encourages packing against edges).
     */
    fun countBorderOccupied(board: ULong): Int = (board and BORDER_MASK).countOneBits()

    /**
     * Counts how many rows and columns have 6 or 7 occupied cells (ready to clear!).
     */
    fun countNearCompleteLines(board: ULong): Int {
        val b = board.toLong()
        var score = 0
        for (i in 0..7) {
            val rc = ((b ushr (i * 8)) and 0xFFL).countOneBits()
            if (rc == 7) score += 2 else if (rc == 6) score += 1
            val cc = (b and COL_MASKS[i]).countOneBits()
            if (cc == 7) score += 2 else if (cc == 6) score += 1
        }
        return score
    }

    /**
     * Number of empty cells that cannot be covered by any 2x2 empty square.
     */
    fun countSmallPocketCells(board: ULong): Int {
        val empty = board.inv()
        val h2 = empty and (empty shr 1) and MASK_COLS_0_TO_6
        val sq2 = h2 and (h2 shr 8) and MASK_ROWS_0_TO_6
        val coveredH = sq2 or (sq2 shl 1)
        val covered = coveredH or (coveredH shl 8)
        return (empty and covered.inv()).countOneBits()
    }

    /**
     * Parses a bitboard from 8 lines of '#'/'X'/'1' (occupied) and '.'/'0' (empty).
     */
    fun fromString(vararg rows: String): ULong {
        require(rows.size == 8) { "Expected 8 rows, got ${rows.size}" }
        var board = 0UL
        for (r in 0..7) {
            val line = rows[r].replace(" ", "")
            require(line.length == 8) { "Row $r must have 8 chars, got '${rows[r]}'" }
            for (c in 0..7) {
                val ch = line[c]
                if (ch == '#' || ch == 'X' || ch == 'x' || ch == '1') {
                    board = setCell(board, r, c)
                }
            }
        }
        return board
    }

    /**
     * Formats a bitboard as an 8x8 ASCII grid.
     */
    fun toPrettyString(board: ULong): String = buildString {
        for (r in 0..7) {
            for (c in 0..7) {
                append(if (isOccupied(board, r, c)) '#' else '.')
                if (c < 7) append(' ')
            }
            if (r < 7) append('\n')
        }
    }

    /**
     * Helper to avoid Kotlin stdlib ULong.countTrailingZeroBits version friction.
     */
    fun ULong.countTrailingZeroLong(): Int = java.lang.Long.numberOfTrailingZeros(this.toLong())
}

data class ClearResult(
    val board: ULong,
    val linesCleared: Int,
    val clearedRows: Int,
    val clearedCols: Int
)
