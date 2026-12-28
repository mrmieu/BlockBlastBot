package com.blockbot.solver

/**
 * Represents a polyomino piece in Block Blast, normalized so its top-left occupied
 * bounding-box cell aligns with (0, 0).
 */
class Piece(
    val id: String,
    val displayName: String,
    /** Cell coordinates relative to top-left of bounding box: Pair(row, col) */
    val cells: List<Pair<Int, Int>>,
    /** Spawn weight used by the realistic Block Blast simulator */
    val spawnWeight: Int = 10
) {
    val height: Int
    val width: Int
    val cellCount: Int = cells.size
    val baseMask: ULong

    /** Precomputed placement masks indexed in row-major order */
    val placementMasks: LongArray
    val placementRows: IntArray
    val placementCols: IntArray
    val placementCount: Int

    init {
        require(cells.isNotEmpty()) { "Piece must have at least one cell" }
        val minR = cells.minOf { it.first }
        val minC = cells.minOf { it.second }
        val normalized = cells.map { (r, c) -> (r - minR) to (c - minC) }.distinct()
        require(normalized.size == cells.size) { "Piece $id has duplicate cells" }

        height = normalized.maxOf { it.first } + 1
        width = normalized.maxOf { it.second } + 1
        require(height <= 8 && width <= 8) { "Piece $id exceeds 8x8 board" }

        var mask = 0UL
        for ((r, c) in normalized) {
            mask = mask or (1UL shl (r * 8 + c))
        }
        baseMask = mask

        val maxRow = 8 - height
        val maxCol = 8 - width
        val count = (maxRow + 1) * (maxCol + 1)
        placementMasks = LongArray(count)
        placementRows = IntArray(count)
        placementCols = IntArray(count)
        var idx = 0
        for (r in 0..maxRow) {
            for (c in 0..maxCol) {
                placementMasks[idx] = (baseMask shl (r * 8 + c)).toLong()
                placementRows[idx] = r
                placementCols[idx] = c
                idx++
            }
        }
        placementCount = idx
    }

    /**
     * Checks if this piece can be placed at ([row], [col]) on [board].
     */
    fun canPlace(board: ULong, row: Int, col: Int): Boolean {
        if (row < 0 || col < 0 || row + height > 8 || col + width > 8) return false
        val shifted = baseMask shl (row * 8 + col)
        return (board and shifted) == 0UL
    }

    /**
     * Returns true if at least one legal placement exists on [board].
     */
    fun canFitAnywhere(board: ULong): Boolean {
        val b = board.toLong()
        for (i in 0 until placementCount) {
            if ((b and placementMasks[i]) == 0L) return true
        }
        return false
    }

    /**
     * Returns the shifted bitboard mask for placing at ([row], [col]).
     */
    fun shiftedMask(row: Int, col: Int): ULong {
        require(row >= 0 && col >= 0 && row + height <= 8 && col + width <= 8) {
            "Placement ($row, $col) out of bounds for piece $id (${height}x$width)"
        }
        return baseMask shl (row * 8 + col)
    }

    /**
     * Computes center coordinates (in cell units) relative to top-left of the bounding box.
     */
    fun centerCellRow(): Float = (height - 1) / 2f
    fun centerCellCol(): Float = (width - 1) / 2f

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Piece) return false
        return baseMask == other.baseMask
    }

    override fun hashCode(): Int = baseMask.hashCode()

    override fun toString(): String = "Piece($id, ${width}x$height)"

    companion object {
        fun fromPattern(id: String, displayName: String, vararg rows: String, spawnWeight: Int = 10): Piece {
            val pts = mutableListOf<Pair<Int, Int>>()
            for (r in rows.indices) {
                for (c in rows[r].indices) {
                    val ch = rows[r][c]
                    if (ch == '#' || ch == 'X' || ch == 'x' || ch == '1') {
                        pts += r to c
                    }
                }
            }
            return Piece(id, displayName, pts, spawnWeight)
        }

        fun fromNormalizedCells(cells: List<Pair<Int, Int>>): Piece? {
            if (cells.isEmpty()) return null
            val minR = cells.minOf { it.first }
            val minC = cells.minOf { it.second }
            val norm = cells.map { (r, c) -> (r - minR) to (c - minC) }.distinct()
            val h = norm.maxOf { it.first } + 1
            val w = norm.maxOf { it.second } + 1
            if (h > 5 || w > 5) return null
            var mask = 0UL
            for ((r, c) in norm) mask = mask or (1UL shl (r * 8 + c))
            return byMask[mask] ?: Piece(
                id = "custom_${mask.toString(16)}",
                displayName = "Custom ${w}x$h",
                cells = norm
            )
        }

        // Complete canonical catalog of Block Blast (com.block.juggle) pieces
        val SINGLE = fromPattern("1x1", "1x1", "#", spawnWeight = 6)

        // Straight bars
        val H2 = fromPattern("1x2", "2 Ngang", "##", spawnWeight = 12)
        val V2 = fromPattern("2x1", "2 Dọc", "#", "#", spawnWeight = 12)
        val H3 = fromPattern("1x3", "3 Ngang", "###", spawnWeight = 14)
        val V3 = fromPattern("3x1", "3 Dọc", "#", "#", "#", spawnWeight = 14)
        val H4 = fromPattern("1x4", "4 Ngang", "####", spawnWeight = 10)
        val V4 = fromPattern("4x1", "4 Dọc", "#", "#", "#", "#", spawnWeight = 10)
        val H5 = fromPattern("1x5", "5 Ngang", "#####", spawnWeight = 7)
        val V5 = fromPattern("5x1", "5 Dọc", "#", "#", "#", "#", "#", spawnWeight = 7)

        // Squares & Rectangles
        val SQ2 = fromPattern("2x2", "Vuông 2x2", "##", "##", spawnWeight = 16)
        val SQ3 = fromPattern("3x3", "Vuông 3x3", "###", "###", "###", spawnWeight = 8)
        val R2x3 = fromPattern("2x3", "CN 3x2", "###", "###", spawnWeight = 8)
        val R3x2 = fromPattern("3x2", "CN 2x3", "##", "##", "##", spawnWeight = 8)

        // Small corners (3 cells, 4 rotations)
        val C2_TL = fromPattern("c2_tl", "Góc nhỏ TL", "##", "#.", spawnWeight = 11)
        val C2_TR = fromPattern("c2_tr", "Góc nhỏ TR", "##", ".#", spawnWeight = 11)
        val C2_BL = fromPattern("c2_bl", "Góc nhỏ BL", "#.", "##", spawnWeight = 11)
        val C2_BR = fromPattern("c2_br", "Góc nhỏ BR", ".#", "##", spawnWeight = 11)

        // Large corners (5 cells, 3x3 bounding box, 4 rotations)
        val C3_TL = fromPattern("c3_tl", "Góc lớn TL", "###", "#..", "#..", spawnWeight = 7)
        val C3_TR = fromPattern("c3_tr", "Góc lớn TR", "###", "..#", "..#", spawnWeight = 7)
        val C3_BL = fromPattern("c3_bl", "Góc lớn BL", "#..", "#..", "###", spawnWeight = 7)
        val C3_BR = fromPattern("c3_br", "Góc lớn BR", "..#", "..#", "###", spawnWeight = 7)

        // L and J tetrominoes (4 cells, 8 orientations)
        val L_0 = fromPattern("l_0", "L", "#.", "#.", "##", spawnWeight = 9)
        val L_90 = fromPattern("l_90", "L 90", "###", "#..", spawnWeight = 9)
        val L_180 = fromPattern("l_180", "L 180", "##", ".#", ".#", spawnWeight = 9)
        val L_270 = fromPattern("l_270", "L 270", "..#", "###", spawnWeight = 9)
        val J_0 = fromPattern("j_0", "J", ".#", ".#", "##", spawnWeight = 9)
        val J_90 = fromPattern("j_90", "J 90", "#..", "###", spawnWeight = 9)
        val J_180 = fromPattern("j_180", "J 180", "##", "#.", "#.", spawnWeight = 9)
        val J_270 = fromPattern("j_270", "J 270", "###", "..#", spawnWeight = 9)

        // T tetrominoes (4 orientations)
        val T_0 = fromPattern("t_0", "T", "###", ".#.", spawnWeight = 9)
        val T_90 = fromPattern("t_90", "T 90", ".#", "##", ".#", spawnWeight = 9)
        val T_180 = fromPattern("t_180", "T 180", ".#.", "###", spawnWeight = 9)
        val T_270 = fromPattern("t_270", "T 270", "#.", "##", "#.", spawnWeight = 9)

        // S and Z tetrominoes (4 orientations)
        val S_H = fromPattern("s_h", "S ngang", ".##", "##.", spawnWeight = 8)
        val S_V = fromPattern("s_v", "S dọc", "#.", "##", ".#", spawnWeight = 8)
        val Z_H = fromPattern("z_h", "Z ngang", "##.", ".##", spawnWeight = 8)
        val Z_V = fromPattern("z_v", "Z dọc", ".#", "##", "#.", spawnWeight = 8)

        // Diagonals (appear in modern Block Blast)
        val D2_A = fromPattern("d2_a", "Chéo 2 \\", "#.", ".#", spawnWeight = 3)
        val D2_B = fromPattern("d2_b", "Chéo 2 /", ".#", "#.", spawnWeight = 3)
        val D3_A = fromPattern("d3_a", "Chéo 3 \\", "#..", ".#.", "..#", spawnWeight = 2)
        val D3_B = fromPattern("d3_b", "Chéo 3 /", "..#", ".#.", "#..", spawnWeight = 2)

        val ALL_PIECES: List<Piece> = listOf(
            SINGLE,
            H2, V2, H3, V3, H4, V4, H5, V5,
            SQ2, SQ3, R2x3, R3x2,
            C2_TL, C2_TR, C2_BL, C2_BR,
            C3_TL, C3_TR, C3_BL, C3_BR,
            L_0, L_90, L_180, L_270,
            J_0, J_90, J_180, J_270,
            T_0, T_90, T_180, T_270,
            S_H, S_V, Z_H, Z_V,
            D2_A, D2_B, D3_A, D3_B
        )

        /**
         * Core pool without diagonal pieces (used as default in standard Block Blast simulator
         * if comparing classic sets; diagonals have low weight in ALL_PIECES).
         */
        val CLASSIC_PIECES: List<Piece> = ALL_PIECES.filterNot { it.id.startsWith("d") }

        private val byMask: Map<ULong, Piece> = ALL_PIECES.associateBy { it.baseMask }
    }
}
