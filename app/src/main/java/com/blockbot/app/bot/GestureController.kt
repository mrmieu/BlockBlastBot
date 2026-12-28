package com.blockbot.app.bot

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import com.blockbot.app.vision.BoardCalibration
import com.blockbot.app.vision.DetectedTrayPiece
import com.blockbot.app.vision.FloatRect
import com.blockbot.solver.Bitboard
import com.blockbot.solver.Piece
import com.blockbot.solver.PieceMove
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.abs

data class OffsetCorrection(
    val deltaRows: Int,
    val deltaCols: Int,
    val newOffsetXCells: Float,
    val newOffsetYCells: Float
)

/**
 * Performs smooth drag-and-drop gestures using AccessibilityService.dispatchGesture
 * and automatically calibrates the finger-to-piece lift offset when a drop lands shifted.
 */
class GestureController(
    private val service: AccessibilityService
) {
    /**
     * Drags [trayPiece] from its detected visual center in the tray to the target board cell
     * position specified by [move], compensating for the Block Blast finger-to-piece lift offset.
     */
    suspend fun dragPiece(
        trayPiece: DetectedTrayPiece,
        move: PieceMove,
        boardRect: FloatRect,
        calibration: BoardCalibration,
        durationMs: Long = 260L
    ): Boolean {
        val startX = trayPiece.centerX
        val startY = trayPiece.centerY

        // Target visual center of the piece on the 8x8 board
        val targetCenterCol = move.col + move.piece.centerCellCol()
        val targetCenterRow = move.row + move.piece.centerCellRow()
        val desiredPieceCenterX = boardRect.left + (targetCenterCol + 0.5f) * boardRect.cellWidth
        val desiredPieceCenterY = boardRect.top + (targetCenterRow + 0.5f) * boardRect.cellHeight

        // Block Blast lifts the dragged piece ABOVE the user's finger:
        //   pieceCenter = finger + offset * cellSize
        // Therefore:
        //   finger = desiredPieceCenter - offset * cellSize
        // (With default dragOffsetYCells = -2.2f, finger ends up 2.2 cells BELOW the target piece center.)
        val endX = desiredPieceCenterX - calibration.dragOffsetXCells * boardRect.cellWidth
        val endY = desiredPieceCenterY - calibration.dragOffsetYCells * boardRect.cellHeight

        val path = Path().apply {
            moveTo(startX, startY)
            // Small initial lift eases Block Blast's touch grab threshold cleanly
            val midX = startX + (endX - startX) * 0.5f
            val midY = startY + (endY - startY) * 0.55f
            quadTo(midX, midY, endX, endY)
        }

        // Hold briefly at the start & end via stroke timing for reliable drop registration
        val totalDuration = durationMs.coerceIn(140L, 650L)
        val stroke = GestureDescription.StrokeDescription(path, 0L, totalDuration, false)
        val gesture = GestureDescription.Builder()
            .addStroke(stroke)
            .build()

        return suspendCancellableCoroutine { cont ->
            val dispatched = service.dispatchGesture(
                gesture,
                object : AccessibilityService.GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        if (cont.isActive) cont.resume(true)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        if (cont.isActive) cont.resume(false)
                    }
                },
                null
            )
            if (!dispatched && cont.isActive) {
                cont.resume(false)
            }
        }
    }

    companion object {
        /**
         * Attempts to explain a board mismatch by checking whether [piece] actually landed shifted
         * by `(dr, dc)` cells relative to `(intendedRow, intendedCol)`.
         *
         * If an exact match is found (after simultaneous row/col clears), returns an updated
         * [OffsetCorrection] using the exact identity:
         *   `pieceLanded = finger + trueOffset`
         *   `if pieceLanded == intended + delta -> trueOffset = currentOffset + delta`
         */
        fun inferOffsetCorrection(
            boardBefore: ULong,
            actualBoardAfter: ULong,
            piece: Piece,
            intendedRow: Int,
            intendedCol: Int,
            currentOffsetXCells: Float,
            currentOffsetYCells: Float
        ): OffsetCorrection? {
            if (actualBoardAfter == boardBefore) return null

            var bestDr = 0
            var bestDc = 0
            var bestDist = Int.MAX_VALUE
            var found = false

            for (dr in -3..3) {
                for (dc in -2..2) {
                    if (dr == 0 && dc == 0) continue
                    val rr = intendedRow + dr
                    val cc = intendedCol + dc
                    if (!piece.canPlace(boardBefore, rr, cc)) continue
                    val simulated = Bitboard.placeAndClear(boardBefore, piece.shiftedMask(rr, cc)).board
                    if (simulated == actualBoardAfter) {
                        val d = abs(dr) + abs(dc)
                        if (d < bestDist) {
                            bestDist = d
                            bestDr = dr
                            bestDc = dc
                            found = true
                        }
                    }
                }
            }

            if (!found) return null
            return OffsetCorrection(
                deltaRows = bestDr,
                deltaCols = bestDc,
                newOffsetXCells = (currentOffsetXCells + bestDc).coerceIn(-2.5f, 2.5f),
                newOffsetYCells = (currentOffsetYCells + bestDr).coerceIn(-5.5f, 2.5f)
            )
        }
    }
}
