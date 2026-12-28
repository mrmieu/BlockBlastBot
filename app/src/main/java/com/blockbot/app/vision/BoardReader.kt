package com.blockbot.app.vision

import com.blockbot.solver.Bitboard
import com.blockbot.solver.Piece
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class DetectedTrayPiece(
    val slotIndex: Int,
    val piece: Piece,
    /** Center X of the piece bounding box in screen pixels */
    val centerX: Float,
    /** Center Y of the piece bounding box in screen pixels */
    val centerY: Float,
    /** Tight pixel bounds of the piece in the tray */
    val bounds: FloatRect,
    /** Estimated tray block cell width in pixels */
    val trayCellWidth: Float,
    /** Estimated tray block cell height in pixels */
    val trayCellHeight: Float
)

data class BoardReadResult(
    val board: ULong,
    /** Exactly 3 entries corresponding to left/center/right tray slots; null = empty slot */
    val trayPieces: List<DetectedTrayPiece?>,
    /** Resolved board pixel rectangle (auto-detected or calibrated) */
    val boardRect: FloatRect,
    /** Reference RGB color of empty board cells */
    val emptyCellRgb: Triple<Int, Int, Int>,
    /** Estimated outer tray background RGB color */
    val trayBgRgb: Triple<Int, Int, Int>,
    val autoDetectedBoard: Boolean,
    val imageWidth: Int,
    val imageHeight: Int
) {
    val pieces: List<Piece?> get() = trayPieces.map { it?.piece }
    val occupiedCells: Int get() = Bitboard.occupiedCount(board)
}

/**
 * Reads the 8x8 Block Blast board and the 3 tray pieces from a screenshot.
 * Works identically on any resolution using normalized coordinates + optional dark-frame auto-detection.
 */
class BoardReader(
    val calibration: BoardCalibration = BoardCalibration()
) {
    fun read(image: PixelImage): BoardReadResult {
        val detectedRect = if (calibration.autoDetectBoard) autoDetectBoardRect(image) else null
        val boardRect = detectedRect ?: calibration.boardRectPx(image.width, image.height)

        // 1. Sample average RGB of inner 40% of each of the 64 cells
        val cellColors = Array(64) { FloatArray(3) }
        val cellLum = FloatArray(64)
        for (r in 0..7) {
            for (c in 0..7) {
                val x0 = (boardRect.left + (c + 0.30f) * boardRect.cellWidth).toInt().coerceIn(0, image.width - 1)
                val x1 = (boardRect.left + (c + 0.70f) * boardRect.cellWidth).toInt().coerceIn(x0 + 1, image.width)
                val y0 = (boardRect.top + (r + 0.30f) * boardRect.cellHeight).toInt().coerceIn(0, image.height - 1)
                val y1 = (boardRect.top + (r + 0.70f) * boardRect.cellHeight).toInt().coerceIn(y0 + 1, image.height)
                var sr = 0f
                var sg = 0f
                var sb = 0f
                var count = 0
                for (y in y0 until y1) {
                    val rowOff = y * image.width
                    for (x in x0 until x1) {
                        val p = image.pixels[rowOff + x]
                        sr += (p ushr 16) and 0xFF
                        sg += (p ushr 8) and 0xFF
                        sb += p and 0xFF
                        count++
                    }
                }
                val idx = r * 8 + c
                if (count > 0) {
                    cellColors[idx][0] = sr / count
                    cellColors[idx][1] = sg / count
                    cellColors[idx][2] = sb / count
                    cellLum[idx] = 0.299f * cellColors[idx][0] + 0.587f * cellColors[idx][1] + 0.114f * cellColors[idx][2]
                }
            }
        }

        // 2. Adaptive empty-cell reference color from the darkest quartile of cells
        val emptyRgb = estimateEmptyCellColor(cellColors, cellLum)

        // 3. Classify each of the 64 board cells as occupied / empty
        var board = Bitboard.EMPTY
        val thresholdSq = calibration.cellFillThreshold * calibration.cellFillThreshold
        for (r in 0..7) {
            for (c in 0..7) {
                val col = cellColors[r * 8 + c]
                val dr = col[0] - emptyRgb[0]
                val dg = col[1] - emptyRgb[1]
                val db = col[2] - emptyRgb[2]
                val distSq = dr * dr + dg * dg + db * db
                if (distSq > thresholdSq) {
                    board = Bitboard.setCell(board, r, c)
                }
            }
        }

        // 4. Read the 3 tray pieces below the board
        val trayTopPx = if (detectedRect != null) {
            (boardRect.bottom + 0.045f * image.height).coerceAtMost(image.height * 0.85f)
        } else {
            calibration.trayTop * image.height
        }
        val trayBottomPx = if (detectedRect != null) {
            (boardRect.bottom + 0.245f * image.height).coerceAtMost(image.height * 0.94f)
        } else {
            calibration.trayBottom * image.height
        }
        val trayRect = FloatRect(
            left = calibration.trayLeft * image.width,
            top = trayTopPx,
            right = calibration.trayRight * image.width,
            bottom = trayBottomPx
        )
        val trayBg = estimateTrayBackground(image, trayRect)
        val trayPieces = readTrayPieces(image, boardRect, trayRect, trayBg)

        return BoardReadResult(
            board = board,
            trayPieces = trayPieces,
            boardRect = boardRect,
            emptyCellRgb = Triple(emptyRgb[0].roundToInt(), emptyRgb[1].roundToInt(), emptyRgb[2].roundToInt()),
            trayBgRgb = Triple(trayBg[0].roundToInt(), trayBg[1].roundToInt(), trayBg[2].roundToInt()),
            autoDetectedBoard = detectedRect != null,
            imageWidth = image.width,
            imageHeight = image.height
        )
    }

    /**
     * Automatically detects the dark rectangular 8x8 board frame.
     * Validates that the detected region is nearly square (aspect ratio 0.88..1.14) and spans
     * 65%..98% of the screen width.
     */
    fun autoDetectBoardRect(image: PixelImage): FloatRect? {
        val w = image.width
        val h = image.height

        // Estimate background luminance from top-left and bottom-left corners
        val cornerLum = (
            image.luminance(w / 20, h / 30) +
                image.luminance(w - w / 20, h / 30) +
                image.luminance(w / 20, h - h / 20) +
                image.luminance(w - w / 20, h - h / 20)
            ) / 4f
        val darkCut = (cornerLum * 0.78f).coerceIn(32f, 80f)

        // Probe rows between 15% and 78% of image height for a wide dark span
        val yStart = (h * 0.15f).toInt()
        val yEnd = (h * 0.78f).toInt()
        val stepY = (h / 200).coerceAtLeast(1)

        val rowDarkCounts = IntArray((yEnd - yStart) / stepY + 1)
        var bestRowIdx = -1
        var maxDark = 0
        for (idx in rowDarkCounts.indices) {
            val y = yStart + idx * stepY
            val rowOff = y * w
            var dark = 0
            // Sample every 4th pixel for speed
            var x = 0
            while (x < w) {
                val p = image.pixels[rowOff + x]
                val lum = 0.299f * ((p ushr 16) and 0xFF) + 0.587f * ((p ushr 8) and 0xFF) + 0.114f * (p and 0xFF)
                if (lum < darkCut) dark++
                x += 4
            }
            rowDarkCounts[idx] = dark
            if (dark > maxDark) {
                maxDark = dark
                bestRowIdx = idx
            }
        }

        val minDarkSamples = (w / 4) * 0.45f
        if (bestRowIdx < 0 || maxDark < minDarkSamples) return null

        // Find horizontal edges on a few candidate rows (prefer rows with many dark border pixels)
        val probeRows = mutableListOf<Int>()
        for (idx in rowDarkCounts.indices) {
            if (rowDarkCounts[idx] >= minDarkSamples) {
                probeRows.add(yStart + idx * stepY)
            }
        }
        if (probeRows.size < 10) return null

        val topY = probeRows.first()
        val bottomY = probeRows.last()
        val boardH = bottomY - topY

        // Measure left/right edges across 5 interior rows
        val lefts = IntArray(5)
        val rights = IntArray(5)
        for (k in 0..4) {
            val y = topY + ((k + 1) * boardH) / 6
            val rowOff = y * w
            var l = 0
            while (l < w / 2) {
                val p = image.pixels[rowOff + l]
                val lum = 0.299f * ((p ushr 16) and 0xFF) + 0.587f * ((p ushr 8) and 0xFF) + 0.114f * (p and 0xFF)
                if (lum < darkCut) break
                l++
            }
            var r = w - 1
            while (r > w / 2) {
                val p = image.pixels[rowOff + r]
                val lum = 0.299f * ((p ushr 16) and 0xFF) + 0.587f * ((p ushr 8) and 0xFF) + 0.114f * (p and 0xFF)
                if (lum < darkCut) break
                r--
            }
            lefts[k] = l
            rights[k] = r
        }
        lefts.sort()
        rights.sort()
        val leftX = lefts[2]
        val rightX = rights[2]
        val boardW = rightX - leftX

        if (boardW < w * 0.65f || boardW > w * 0.99f) return null
        val aspect = boardH.toFloat() / boardW.toFloat()
        if (aspect < 0.85f || aspect > 1.15f) return null

        // Refine top/bottom edge exactly using 3 vertical columns near left, mid-left, right
        val probeXs = intArrayOf(
            leftX + (boardW * 0.15f).toInt(),
            leftX + (boardW * 0.50f).toInt(),
            leftX + (boardW * 0.85f).toInt()
        )
        val tops = IntArray(3)
        val bottoms = IntArray(3)
        for (i in 0..2) {
            val px = probeXs[i].coerceIn(0, w - 1)
            var ty = (topY - stepY * 3).coerceAtLeast(0)
            while (ty < bottomY && image.luminance(px, ty) >= darkCut) ty++
            var by = (bottomY + stepY * 3).coerceAtMost(h - 1)
            while (by > topY && image.luminance(px, by) >= darkCut) by--
            tops[i] = ty
            bottoms[i] = by
        }
        tops.sort()
        bottoms.sort()
        val exactTop = tops[1].toFloat()
        val exactBottom = bottoms[1].toFloat()
        val exactAspect = (exactBottom - exactTop) / boardW.toFloat()
        if (exactAspect < 0.88f || exactAspect > 1.12f) return null

        return FloatRect(leftX.toFloat(), exactTop, rightX.toFloat(), exactBottom)
    }

    private fun estimateEmptyCellColor(cellColors: Array<FloatArray>, cellLum: FloatArray): FloatArray {
        val sortedIdx = cellLum.indices.sortedBy { cellLum[it] }
        // Take median of the darkest 25% of cells (or at least 6 cells)
        val sampleCount = (sortedIdx.size / 4).coerceIn(6, 20)
        val rs = FloatArray(sampleCount) { cellColors[sortedIdx[it]][0] }.also { it.sort() }
        val gs = FloatArray(sampleCount) { cellColors[sortedIdx[it]][1] }.also { it.sort() }
        val bs = FloatArray(sampleCount) { cellColors[sortedIdx[it]][2] }.also { it.sort() }
        val mid = sampleCount / 2
        return floatArrayOf(rs[mid], gs[mid], bs[mid])
    }

    private fun estimateTrayBackground(image: PixelImage, trayRect: FloatRect): FloatArray {
        val samplesR = ArrayList<Int>(64)
        val samplesG = ArrayList<Int>(64)
        val samplesB = ArrayList<Int>(64)
        val y0 = trayRect.top.toInt().coerceIn(0, image.height - 1)
        val y1 = trayRect.bottom.toInt().coerceIn(y0 + 1, image.height)
        val stepY = ((y1 - y0) / 8).coerceAtLeast(1)
        val probeXs = intArrayOf(
            (image.width * 0.02f).toInt(),
            (image.width * 0.04f).toInt(),
            (image.width * 0.96f).toInt(),
            (image.width * 0.98f).toInt()
        )
        var y = y0
        while (y < y1) {
            for (x in probeXs) {
                val p = image.getPixel(x, y)
                samplesR.add((p ushr 16) and 0xFF)
                samplesG.add((p ushr 8) and 0xFF)
                samplesB.add(p and 0xFF)
            }
            y += stepY
        }
        if (samplesR.isEmpty()) return floatArrayOf(45f, 65f, 118f)
        samplesR.sort()
        samplesG.sort()
        samplesB.sort()
        val m = samplesR.size / 2
        return floatArrayOf(samplesR[m].toFloat(), samplesG[m].toFloat(), samplesB[m].toFloat())
    }

    private fun readTrayPieces(
        image: PixelImage,
        boardRect: FloatRect,
        trayRect: FloatRect,
        trayBg: FloatArray
    ): List<DetectedTrayPiece?> {
        val result = ArrayList<DetectedTrayPiece?>(3)
        val slotW = trayRect.width / 3f
        val thresholdSq = calibration.trayForegroundThreshold * calibration.trayForegroundThreshold
        val bgLum = 0.299f * trayBg[0] + 0.587f * trayBg[1] + 0.114f * trayBg[2]
        val expectedCellW = boardRect.cellWidth * calibration.trayScaleRatio
        val expectedCellH = boardRect.cellHeight * calibration.trayScaleRatio

        for (slot in 0..2) {
            val sx0 = (trayRect.left + slot * slotW).toInt().coerceIn(0, image.width - 1)
            val sx1 = (trayRect.left + (slot + 1) * slotW).toInt().coerceIn(sx0 + 1, image.width)
            val sy0 = trayRect.top.toInt().coerceIn(0, image.height - 1)
            val sy1 = trayRect.bottom.toInt().coerceIn(sy0 + 1, image.height)

            val subW = sx1 - sx0
            val subH = sy1 - sy0
            val mask = BooleanArray(subW * subH)

            var fgCount = 0
            var minX = subW
            var maxX = -1
            var minY = subH
            var maxY = -1

            for (y in 0 until subH) {
                val imgRowOff = (sy0 + y) * image.width + sx0
                val mRowOff = y * subW
                for (x in 0 until subW) {
                    val p = image.pixels[imgRowOff + x]
                    val r = (p ushr 16) and 0xFF
                    val g = (p ushr 8) and 0xFF
                    val b = p and 0xFF
                    val dr = r - trayBg[0]
                    val dg = g - trayBg[1]
                    val db = b - trayBg[2]
                    val distSq = dr * dr + dg * dg + db * db
                    // Filter faint dark drop shadows right below tray blocks
                    val lum = 0.299f * r + 0.587f * g + 0.114f * b
                    val isShadow = lum < bgLum - 8f && sqrt(distSq) < calibration.trayForegroundThreshold * 1.45f
                    if (distSq > thresholdSq && !isShadow) {
                        mask[mRowOff + x] = true
                        fgCount++
                        if (x < minX) minX = x
                        if (x > maxX) maxX = x
                        if (y < minY) minY = y
                        if (y > maxY) maxY = y
                    }
                }
            }

            // Require at least ~35% of one tray cell area to ignore stray dust/particles
            val minArea = (expectedCellW * expectedCellH * 0.35f).toInt().coerceAtLeast(25)
            if (fgCount < minArea || maxX < minX || maxY < minY) {
                result.add(null)
                continue
            }

            val boxW = (maxX - minX + 1).toFloat()
            val boxH = (maxY - minY + 1).toFloat()

            // Infer integer grid dimensions (1..5) from bounding box size relative to expected tray cell size
            val gridCols = (boxW / expectedCellW).roundToInt().coerceIn(1, 5)
            val gridRows = (boxH / expectedCellH).roundToInt().coerceIn(1, 5)

            // Guard against mis-sizing due to slight scale difference between device versions
            val refinedCols = refineGridDim(boxW, expectedCellW, gridCols)
            val refinedRows = refineGridDim(boxH, expectedCellH, gridRows)

            val cellW = boxW / refinedCols
            val cellH = boxH / refinedRows

            val cells = mutableListOf<Pair<Int, Int>>()
            for (gr in 0 until refinedRows) {
                for (gc in 0 until refinedCols) {
                    val cx0 = (minX + (gc + 0.25f) * cellW).toInt().coerceIn(minX, maxX)
                    val cx1 = (minX + (gc + 0.75f) * cellW).toInt().coerceIn(cx0 + 1, maxX + 1)
                    val cy0 = (minY + (gr + 0.25f) * cellH).toInt().coerceIn(minY, maxY)
                    val cy1 = (minY + (gr + 0.75f) * cellH).toInt().coerceIn(cy0 + 1, maxY + 1)
                    var hits = 0
                    var total = 0
                    for (yy in cy0 until cy1) {
                        val ro = yy * subW
                        for (xx in cx0 until cx1) {
                            if (mask[ro + xx]) hits++
                            total++
                        }
                    }
                    if (total > 0 && hits.toFloat() / total >= 0.42f) {
                        cells.add(gr to gc)
                    }
                }
            }

            val piece = Piece.fromNormalizedCells(cells)
            if (piece == null) {
                result.add(null)
            } else {
                val absLeft = (sx0 + minX).toFloat()
                val absTop = (sy0 + minY).toFloat()
                val absRight = (sx0 + maxX + 1).toFloat()
                val absBottom = (sy0 + maxY + 1).toFloat()
                result.add(
                    DetectedTrayPiece(
                        slotIndex = slot,
                        piece = piece,
                        centerX = (absLeft + absRight) * 0.5f,
                        centerY = (absTop + absBottom) * 0.5f,
                        bounds = FloatRect(absLeft, absTop, absRight, absBottom),
                        trayCellWidth = cellW,
                        trayCellHeight = cellH
                    )
                )
            }
        }

        return result
    }

    private fun refineGridDim(boxSize: Float, expectedCell: Float, initial: Int): Int {
        val ratio = boxSize / expectedCell
        if (abs(ratio - initial) <= 0.35f) return initial
        return ratio.roundToInt().coerceIn(1, 5)
    }
}
