package com.blockbot.app.vision

import com.blockbot.solver.Bitboard
import com.blockbot.solver.Piece
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.InputStream

class BoardReaderTest {

    @Test
    fun readsRealAttachedBlockBlastScreenshot() {
        val stream = javaClass.classLoader!!.getResourceAsStream("sample_blockblast.jpg")
        assertNotNull("sample_blockblast.jpg must be present in test resources", stream)
        val pixelImage = loadImageWithJvmImageIo(stream!!)

        val reader = BoardReader(BoardCalibration(autoDetectBoard = true))
        val result = reader.read(pixelImage)

        assertTrue("Board should be auto-detected from dark frame", result.autoDetectedBoard)
        // Board bounds measured from screenshot: left~25, right~436, top~247, bottom~656
        assertEquals(25f, result.boardRect.left, 8f)
        assertEquals(436f, result.boardRect.right, 8f)
        assertEquals(247f, result.boardRect.top, 8f)
        assertEquals(656f, result.boardRect.bottom, 8f)

        // Verify exact cross pattern (note: tutorial hand glove covers (5,5))
        val expected = Bitboard.fromString(
            "...##...",
            "...##...",
            "...##...",
            "########",
            "########",
            "...##...",
            "...##...",
            "...##..."
        )
        for (r in 0..7) {
            for (c in 0..7) {
                if (r == 5 && c == 5) continue // covered by white tutorial hand icon
                assertEquals(
                    "Mismatch at ($r, $c)",
                    Bitboard.isOccupied(expected, r, c),
                    Bitboard.isOccupied(result.board, r, c)
                )
            }
        }

        // Verify tray piece: slot 0 empty, slot 1 is 2x2 blue square, slot 2 empty
        assertNull("Left slot should be empty", result.trayPieces[0])
        assertNotNull("Center slot must detect 2x2 piece", result.trayPieces[1])
        assertEquals(Piece.SQ2, result.trayPieces[1]!!.piece)
        assertNull("Right slot should be empty", result.trayPieces[2])

        // Center of the 2x2 piece in the screenshot is around (230, 775)
        assertEquals(230f, result.trayPieces[1]!!.centerX, 10f)
        assertEquals(775f, result.trayPieces[1]!!.centerY, 10f)
    }

    @Test
    fun autoScalesAcross1080x2400And1440x3200Resolutions() {
        val boardPattern = Bitboard.fromString(
            "##......",
            "##......",
            "........",
            "...###..",
            "....#...",
            "........",
            ".....###",
            ".....###"
        )
        val pieces = listOf(Piece.SQ3, Piece.H5, Piece.L_0)

        for ((w, h) in listOf(1080 to 2400, 1440 to 3200)) {
            val img = renderSyntheticBoard(w, h, boardPattern, pieces)
            val reader = BoardReader(BoardCalibration(autoDetectBoard = true))
            val result = reader.read(img)

            assertTrue("Auto-detect failed at ${w}x$h", result.autoDetectedBoard)
            assertEquals("Board bitboard mismatch at ${w}x$h", boardPattern, result.board)
            assertEquals("Slot 0 mismatch at ${w}x$h", Piece.SQ3, result.pieces[0])
            assertEquals("Slot 1 mismatch at ${w}x$h", Piece.H5, result.pieces[1])
            assertEquals("Slot 2 mismatch at ${w}x$h", Piece.L_0, result.pieces[2])
        }
    }

    @Test
    fun handlesPartialTrayAndEmptyBoard() {
        val img = renderSyntheticBoard(1080, 2400, Bitboard.EMPTY, listOf(null, Piece.V5, Piece.T_0))
        val result = BoardReader().read(img)
        assertEquals(Bitboard.EMPTY, result.board)
        assertNull(result.pieces[0])
        assertEquals(Piece.V5, result.pieces[1])
        assertEquals(Piece.T_0, result.pieces[2])
    }

    private fun renderSyntheticBoard(
        w: Int,
        h: Int,
        board: ULong,
        pieces: List<Piece?>
    ): PixelImage {
        val pixels = IntArray(w * h) { rgb(45, 65, 118) }
        val cal = BoardCalibration()
        val br = cal.boardRectPx(w, h)

        // Draw dark board frame
        fillRect(pixels, w, h, br.left.toInt(), br.top.toInt(), br.right.toInt(), br.bottom.toInt(), rgb(29, 35, 69))

        // Draw occupied board cells with varied Block Blast colors
        val colors = intArrayOf(rgb(205, 58, 52), rgb(224, 178, 42), rgb(64, 152, 240), rgb(90, 200, 96))
        for (r in 0..7) {
            for (c in 0..7) {
                if (Bitboard.isOccupied(board, r, c)) {
                    val x0 = (br.left + c * br.cellWidth + 2).toInt()
                    val y0 = (br.top + r * br.cellHeight + 2).toInt()
                    val x1 = (br.left + (c + 1) * br.cellWidth - 2).toInt()
                    val y1 = (br.top + (r + 1) * br.cellHeight - 2).toInt()
                    fillRect(pixels, w, h, x0, y0, x1, y1, colors[(r + c) % colors.size])
                }
            }
        }

        // Draw tray pieces centered in each of the 3 slots
        val tr = FloatRect(cal.trayLeft * w, br.bottom + 0.05f * h, cal.trayRight * w, br.bottom + 0.23f * h)
        val slotW = tr.width / 3f
        val cellPx = br.cellWidth * cal.trayScaleRatio
        for (slot in 0..2) {
            val piece = pieces.getOrNull(slot) ?: continue
            val pw = piece.width * cellPx
            val ph = piece.height * cellPx
            val ox = tr.left + (slot + 0.5f) * slotW - pw * 0.5f
            val oy = (tr.top + tr.bottom) * 0.5f - ph * 0.5f
            val color = colors[slot % colors.size]
            for ((pr, pc) in piece.cells) {
                val x0 = (ox + pc * cellPx + 1).toInt()
                val y0 = (oy + pr * cellPx + 1).toInt()
                val x1 = (ox + (pc + 1) * cellPx - 1).toInt()
                val y1 = (oy + (pr + 1) * cellPx - 1).toInt()
                fillRect(pixels, w, h, x0, y0, x1, y1, color)
            }
        }
        return PixelImage(w, h, pixels)
    }

    private fun fillRect(pixels: IntArray, w: Int, h: Int, x0: Int, y0: Int, x1: Int, y1: Int, color: Int) {
        val cx0 = x0.coerceIn(0, w)
        val cx1 = x1.coerceIn(0, w)
        val cy0 = y0.coerceIn(0, h)
        val cy1 = y1.coerceIn(0, h)
        for (y in cy0 until cy1) {
            val off = y * w
            for (x in cx0 until cx1) {
                pixels[off + x] = color
            }
        }
    }

    private fun rgb(r: Int, g: Int, b: Int): Int = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    private fun loadImageWithJvmImageIo(stream: InputStream): PixelImage {
        val imageIoClass = Class.forName("javax.imageio.ImageIO")
        val readMethod = imageIoClass.getMethod("read", InputStream::class.java)
        val buffered = readMethod.invoke(null, stream)
            ?: error("ImageIO.read returned null for sample_blockblast.jpg")
        val biClass = buffered.javaClass
        val w = biClass.getMethod("getWidth").invoke(buffered) as Int
        val h = biClass.getMethod("getHeight").invoke(buffered) as Int
        val out = IntArray(w * h)
        val getRgb = biClass.getMethod(
            "getRGB",
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            IntArray::class.java,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType
        )
        getRgb.invoke(buffered, 0, 0, w, h, out, 0, w)
        return PixelImage(w, h, out)
    }
}
