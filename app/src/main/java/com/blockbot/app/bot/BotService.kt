package com.blockbot.app.bot

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import com.blockbot.app.vision.BoardReader
import com.blockbot.app.vision.CalibrationStore
import com.blockbot.app.vision.PixelImage
import com.blockbot.solver.Bitboard
import com.blockbot.solver.BlockSolver
import com.blockbot.solver.BoardEvaluator
import com.blockbot.solver.PieceMove
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import kotlin.coroutines.resume

/**
 * AccessibilityService that plays Block Blast (com.block.juggle) automatically offline.
 *
 * Exact loop:
 *   capture screenshot → read 8x8 board + 3 tray pieces → solve (<= 1s)
 *   → place 1 piece via dispatchGesture → wait for line-clear animation
 *   → capture again & verify against expected bitboard.
 * On mismatch:
 *   - Attempts finger-to-piece offset auto-calibration if enabled and piece landed shifted.
 *   - Otherwise STOPS immediately, saves screenshot + board diff log offline.
 */
class BotService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val screenshotExecutor: Executor = Executors.newSingleThreadExecutor()
    private var overlay: FloatingOverlayController? = null
    private lateinit var gestureController: GestureController
    private var loopJob: Job? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        CalibrationStore.init(this)
        gestureController = GestureController(this)
        overlay = FloatingOverlayController(this) { toggleBot() }.also { it.show() }
        val cal = CalibrationStore.calibration.value
        BotStateHolder.update {
            it.copy(
                serviceConnected = true,
                status = BotStatus.IDLE,
                dragOffsetXCells = cal.dragOffsetXCells,
                dragOffsetYCells = cal.dragOffsetYCells
            )
        }
        BotLogger.info("Service", "BotService đã kết nối (offline, sẵn sàng cho com.block.juggle)")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Keep minimal; bot loop is user-triggered via floating button or app UI
    }

    override fun onInterrupt() {
        stopBot(BotStatus.IDLE, "Hệ thống tạm ngắt AccessibilityService")
    }

    override fun onDestroy() {
        stopBot(BotStatus.IDLE, "BotService đã đóng")
        overlay?.remove()
        overlay = null
        BotStateHolder.update { it.copy(serviceConnected = false, isRunning = false) }
        instance = null
        scope.cancel()
        super.onDestroy()
    }

    fun toggleBot() {
        if (loopJob?.isActive == true) {
            stopBot(BotStatus.IDLE, "Người dùng đã dừng bot")
        } else {
            startBot()
        }
    }

    fun startBot() {
        if (loopJob?.isActive == true) return
        BotLogger.info("Bot", "Bắt đầu vòng lặp tự chơi Block Blast")
        BotStateHolder.update {
            it.copy(isRunning = true, status = BotStatus.THINKING, lastError = null)
        }
        overlay?.updateState(true, BotStatus.THINKING)

        loopJob = scope.launch {
            runBotLoop()
        }
    }

    fun stopBot(finalStatus: BotStatus = BotStatus.IDLE, reason: String? = null) {
        loopJob?.cancel()
        loopJob = null
        BotStateHolder.update {
            it.copy(isRunning = false, status = finalStatus, lastError = if (finalStatus == BotStatus.STOPPED_MISMATCH) reason else it.lastError)
        }
        overlay?.updateState(false, finalStatus)
        if (reason != null) {
            if (finalStatus == BotStatus.STOPPED_MISMATCH) BotLogger.error("Bot", reason)
            else BotLogger.info("Bot", reason)
        }
    }

    private suspend fun runBotLoop() {
        var combo = BotStateHolder.state.value.currentCombo
        var pendingPlan = ArrayDeque<PieceMove>()
        var lastBoard = Bitboard.EMPTY

        try {
            while (scope.isActive && BotStateHolder.state.value.isRunning) {
                // 1. CAPTURE
                updateStatus(BotStatus.VERIFYING)
                val screenshot = takeScreenshotBitmap()
                if (screenshot == null) {
                    BotLogger.warn("Capture", "Chưa chụp được màn hình, thử lại sau 600ms...")
                    delay(600L)
                    continue
                }

                val cal = CalibrationStore.calibration.value
                val reader = BoardReader(cal)
                val readResult = try {
                    val img = PixelImage.fromBitmap(screenshot)
                    reader.read(img)
                } catch (t: Throwable) {
                    screenshot.recycle()
                    stopBot(BotStatus.STOPPED_MISMATCH, "Lỗi đọc ảnh: ${t.message}")
                    break
                }

                lastBoard = readResult.board
                BotStateHolder.update { it.copy(currentBoard = readResult.board) }

                val availableCount = readResult.pieces.count { it != null }
                if (availableCount == 0) {
                    screenshot.recycle()
                    // Possibly waiting for the next 3-piece spawn animation
                    BotLogger.info("Tray", "Khay khối trống, chờ bộ mới xuất hiện...")
                    delay(450L)
                    continue
                }

                // 2. SOLVE (fresh solve if no remaining step in pendingPlan, or if board drifted)
                val nextMove: PieceMove = if (
                    pendingPlan.isNotEmpty() &&
                    pendingPlan.first().boardBefore == readResult.board &&
                    readResult.trayPieces[pendingPlan.first().slotIndex]?.piece == pendingPlan.first().piece
                ) {
                    pendingPlan.removeFirst()
                } else {
                    pendingPlan.clear()
                    updateStatus(BotStatus.THINKING)
                    val solver = BlockSolver(
                        evaluator = BoardEvaluator(),
                        topCandidates = 50,
                        maxTimeMs = BotStateHolder.maxSolveMs.value,
                        maxRolloutSets = BotStateHolder.rolloutSets.value
                    )
                    val plan = withContext(Dispatchers.Default) {
                        solver.solve(readResult.board, readResult.pieces, combo)
                    }
                    if (plan == null || plan.moves.isEmpty()) {
                        val dump = BotLogger.saveMismatchDump(
                            this@BotService, screenshot, readResult.board, readResult.board, "Hết nước đi hợp lệ"
                        )
                        screenshot.recycle()
                        BotLogger.error("Solver", "Không tìm được nước đi hợp lệ cho khay hiện tại", dump)
                        stopBot(BotStatus.STOPPED_GAME_OVER, "Không còn nước đi hợp lệ")
                        break
                    }
                    BotStateHolder.update { it.copy(lastSolveMs = plan.elapsedMs) }
                    BotLogger.info(
                        "Solver",
                        "Đã giải (${plan.elapsedMs}ms, ${plan.rolloutsPerCandidate} rollouts, sống=%.0f%%): ${plan.moves.size} khối".format(
                            plan.survivalRate * 100.0
                        )
                    )
                    pendingPlan.addAll(plan.moves)
                    pendingPlan.removeFirst()
                }

                val trayPiece = readResult.trayPieces[nextMove.slotIndex]
                if (trayPiece == null) {
                    screenshot.recycle()
                    stopBot(BotStatus.STOPPED_MISMATCH, "Không thấy khối ở ô ${nextMove.slotIndex}")
                    break
                }

                // We're done with the pre-move screenshot once we place
                screenshot.recycle()

                // 3. PLACE 1 PIECE
                updateStatus(BotStatus.PLACING)
                BotStateHolder.update { it.copy(lastMove = nextMove) }
                val dispatched = gestureController.dragPiece(
                    trayPiece = trayPiece,
                    move = nextMove,
                    boardRect = readResult.boardRect,
                    calibration = cal,
                    durationMs = BotStateHolder.dragDurationMs.value
                )
                if (!dispatched) {
                    stopBot(BotStatus.STOPPED_MISMATCH, "dispatchGesture bị huỷ hoặc từ chối")
                    break
                }

                // 4. WAIT FOR LINE-CLEAR & SNAP ANIMATION
                val extraDelay = if (nextMove.linesCleared > 0) 320L else 0L
                delay(BotStateHolder.animationDelayMs.value + extraDelay)

                // 5. CAPTURE AGAIN & VERIFY
                updateStatus(BotStatus.VERIFYING)
                val verifyBitmap = takeScreenshotBitmap()
                if (verifyBitmap == null) {
                    stopBot(BotStatus.STOPPED_MISMATCH, "Không chụp được ảnh kiểm tra sau khi đặt khối")
                    break
                }

                val verifyRead = reader.read(PixelImage.fromBitmap(verifyBitmap))
                if (verifyRead.board != nextMove.boardAfter) {
                    val correction = if (BotStateHolder.autoCalibrateOffset.value) {
                        GestureController.inferOffsetCorrection(
                            boardBefore = lastBoard,
                            actualBoardAfter = verifyRead.board,
                            piece = nextMove.piece,
                            intendedRow = nextMove.row,
                            intendedCol = nextMove.col,
                            currentOffsetXCells = cal.dragOffsetXCells,
                            currentOffsetYCells = cal.dragOffsetYCells
                        )
                    } else null

                    val dumpPath = BotLogger.saveMismatchDump(
                        this@BotService,
                        verifyBitmap,
                        nextMove.boardAfter,
                        verifyRead.board,
                        if (correction != null) {
                            "Lệch (${correction.deltaRows}, ${correction.deltaCols}) — đã tự hiệu chỉnh offset"
                        } else {
                            "Bàn thực tế khác bàn dự đoán sau khi đặt ${nextMove.piece.id} tại (${nextMove.row},${nextMove.col})"
                        }
                    )
                    verifyBitmap.recycle()

                    if (correction != null) {
                        CalibrationStore.updateDragOffset(
                            this@BotService,
                            correction.newOffsetXCells,
                            correction.newOffsetYCells
                        )
                        BotStateHolder.update {
                            it.copy(
                                mismatchCount = it.mismatchCount + 1,
                                dragOffsetXCells = correction.newOffsetXCells,
                                dragOffsetYCells = correction.newOffsetYCells,
                                currentBoard = verifyRead.board
                            )
                        }
                        BotLogger.warn(
                            "Calibrate",
                            "Khối lệch (${correction.deltaRows},${correction.deltaCols}) ô → cập nhật offset (${correction.newOffsetXCells}, ${correction.newOffsetYCells}). Tạm dừng để kiểm tra."
                        )
                    } else {
                        BotStateHolder.update {
                            it.copy(
                                mismatchCount = it.mismatchCount + 1,
                                currentBoard = verifyRead.board
                            )
                        }
                        BotLogger.error(
                            "Verify",
                            "Phát hiện lệch bàn cờ! Đã dừng và lưu ảnh + log tại: $dumpPath",
                            dumpPath
                        )
                    }

                    stopBot(BotStatus.STOPPED_MISMATCH, "Lệch bàn cờ — đã lưu ảnh và log")
                    break
                }

                verifyBitmap.recycle()
                combo = if (nextMove.linesCleared > 0) combo + 1 else 0
                val turnDone = pendingPlan.isEmpty()
                BotStateHolder.update {
                    it.copy(
                        currentBoard = verifyRead.board,
                        movesPlaced = it.movesPlaced + 1,
                        turnsPlayed = it.turnsPlayed + if (turnDone) 1 else 0,
                        linesCleared = it.linesCleared + nextMove.linesCleared,
                        currentCombo = combo
                    )
                }
            }
        } catch (_: CancellationException) {
            // Clean user stop
        } catch (t: Throwable) {
            stopBot(BotStatus.STOPPED_MISMATCH, "Lỗi không mong muốn: ${t.message}")
        }
    }

    private fun updateStatus(status: BotStatus) {
        BotStateHolder.update { it.copy(status = status) }
        overlay?.updateState(BotStateHolder.state.value.isRunning, status)
    }

    private suspend fun takeScreenshotBitmap(): Bitmap? = suspendCancellableCoroutine { cont ->
        takeScreenshot(
            Display.DEFAULT_DISPLAY,
            screenshotExecutor,
            object : TakeScreenshotCallback {
                override fun onSuccess(screenshot: ScreenshotResult) {
                    val hw = screenshot.hardwareBuffer
                    val bmp = try {
                        Bitmap.wrapHardwareBuffer(hw, screenshot.colorSpace)
                    } finally {
                        hw.close()
                    }
                    if (cont.isActive) cont.resume(bmp) else bmp?.recycle()
                }

                override fun onFailure(errorCode: Int) {
                    BotLogger.warn("Capture", "takeScreenshot thất bại (mã $errorCode)")
                    if (cont.isActive) cont.resume(null)
                }
            }
        )
    }

    companion object {
        @Volatile
        var instance: BotService? = null
            private set
    }
}
