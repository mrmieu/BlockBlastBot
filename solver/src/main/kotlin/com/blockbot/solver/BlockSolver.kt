package com.blockbot.solver

import kotlin.random.Random

/**
 * Pure Kotlin Block Blast solver using an 8x8 bitboard.
 *
 * Strategy:
 * 1. Exhaustively enumerate every valid ordering (all permutations of the 1–3 available pieces)
 *    and every valid board position for each piece, applying simultaneous row/column clears.
 * 2. Score each unique resulting board with [BoardEvaluator] and keep the top [topCandidates]
 *    (default: 50) states.
 * 3. Evaluate those top candidates using Common-Random-Numbers Monte Carlo lookahead against
 *    random upcoming 3-piece sets (both survival probability and average post-set heuristic score),
 *    strictly bounded by [maxTimeMs] (default: 1000ms max per turn).
 */
class BlockSolver(
    val evaluator: BoardEvaluator = BoardEvaluator(),
    val pieceGenerator: PieceGenerator = PieceGenerator(Piece.CLASSIC_PIECES),
    val topCandidates: Int = 50,
    val maxTimeMs: Long = 1000L,
    val maxRolloutSets: Int = 40,
    val randomSeed: Long? = null
) {
    private val safeTimeBudgetNs: Long = (maxTimeMs.coerceAtLeast(50L) - 40L) * 1_000_000L

    private class Candidate(
        val finalBoard: ULong,
        val heuristicScore: Double,
        val totalLinesCleared: Int,
        val endingCombo: Int,
        val slotOrder: IntArray,
        val rows: IntArray,
        val cols: IntArray,
        val boardsAfter: LongArray,
        val linesPerStep: IntArray
    )

    /**
     * Solves for the best sequence of moves given [board] and up to 3 [pieces].
     *
     * @param pieces non-empty list of available tray pieces (null entries allowed for already-used slots;
     *               slotIndex in returned moves maps back to the original index in this list).
     * @param currentCombo active combo streak entering this turn.
     * @return the best [MovePlan], or null if no legal complete sequence exists.
     */
    fun solve(
        board: ULong,
        pieces: List<Piece?>,
        currentCombo: Int = 0
    ): MovePlan? {
        val startNs = System.nanoTime()
        val deadlineNs = startNs + safeTimeBudgetNs
        // Reserve 35% of the turn budget for top-50 random piece lookahead rollouts
        val enumDeadlineNs = startNs + if (maxRolloutSets > 0) (safeTimeBudgetNs * 65L) / 100L else safeTimeBudgetNs
        val indexed = ArrayList<Pair<Int, Piece>>(3)
        for (i in pieces.indices) {
            val p = pieces[i] ?: continue
            indexed.add(i to p)
        }
        if (indexed.isEmpty()) return null

        val n = indexed.size
        val slotArr = IntArray(n) { indexed[it].first }
        val pieceArr = Array(n) { indexed[it].second }
        val perms = permutationsOf(n, pieceArr)

        // Map unique finalBoard -> best Candidate by heuristic score
        val bestByState = HashMap<Long, Candidate>(2048)
        var evaluatedCount = 0

        val curOrder = IntArray(n)
        val curRows = IntArray(n)
        val curCols = IntArray(n)
        val curBoards = LongArray(n)
        val curLines = IntArray(n)

        outer@ for (perm in perms) {
            if (bestByState.isNotEmpty() && System.nanoTime() >= enumDeadlineNs) break

            val p0 = pieceArr[perm[0]]
            val m0 = p0.placementMasks
            val r0 = p0.placementRows
            val c0 = p0.placementCols
            val cnt0 = p0.placementCount
            val b0Long = board.toLong()

            for (i0 in 0 until cnt0) {
                if (bestByState.isNotEmpty() && System.nanoTime() >= enumDeadlineNs) break@outer
                if ((b0Long and m0[i0]) != 0L) continue
                val after0Raw = (b0Long or m0[i0]).toULong()
                val l0 = Bitboard.countFullLines(after0Raw)
                val b1 = if (l0 == 0) after0Raw else Bitboard.clearLinesFast(after0Raw)
                val combo0 = if (l0 > 0) currentCombo + 1 else 0
                val multi0 = if (l0 >= 2) 1 else 0

                curOrder[0] = slotArr[perm[0]]
                curRows[0] = r0[i0]
                curCols[0] = c0[i0]
                curBoards[0] = b1.toLong()
                curLines[0] = l0

                if (n == 1) {
                    val h = evaluator.evaluate(b1, l0, multi0, combo0)
                    evaluatedCount++
                    recordCandidate(
                        bestByState, b1, h, l0, combo0,
                        curOrder, curRows, curCols, curBoards, curLines
                    )
                    continue
                }

                val p1 = pieceArr[perm[1]]
                val m1 = p1.placementMasks
                val r1 = p1.placementRows
                val c1 = p1.placementCols
                val cnt1 = p1.placementCount
                val b1Long = b1.toLong()

                for (i1 in 0 until cnt1) {
                    if ((b1Long and m1[i1]) != 0L) continue
                    val after1Raw = (b1Long or m1[i1]).toULong()
                    val l1 = Bitboard.countFullLines(after1Raw)
                    val b2 = if (l1 == 0) after1Raw else Bitboard.clearLinesFast(after1Raw)
                    val combo1 = if (l1 > 0) combo0 + 1 else 0
                    val multi1 = multi0 + if (l1 >= 2) 1 else 0

                    curOrder[1] = slotArr[perm[1]]
                    curRows[1] = r1[i1]
                    curCols[1] = c1[i1]
                    curBoards[1] = b2.toLong()
                    curLines[1] = l1

                    if (n == 2) {
                        val linesTotal = l0 + l1
                        val h = evaluator.evaluate(b2, linesTotal, multi1, combo1)
                        evaluatedCount++
                        recordCandidate(
                            bestByState, b2, h, linesTotal, combo1,
                            curOrder, curRows, curCols, curBoards, curLines
                        )
                        continue
                    }

                    val p2 = pieceArr[perm[2]]
                    val m2 = p2.placementMasks
                    val r2 = p2.placementRows
                    val c2 = p2.placementCols
                    val cnt2 = p2.placementCount
                    val b2Long = b2.toLong()

                    for (i2 in 0 until cnt2) {
                        if ((b2Long and m2[i2]) != 0L) continue
                        val after2Raw = (b2Long or m2[i2]).toULong()
                        val l2 = Bitboard.countFullLines(after2Raw)
                        val b3 = if (l2 == 0) after2Raw else Bitboard.clearLinesFast(after2Raw)
                        val combo2 = if (l2 > 0) combo1 + 1 else 0
                        val multi2 = multi1 + if (l2 >= 2) 1 else 0
                        val linesTotal = l0 + l1 + l2

                        val h = evaluator.evaluate(b3, linesTotal, multi2, combo2)
                        evaluatedCount++

                        val key = b3.toLong()
                        val existing = bestByState[key]
                        if (existing == null || h > existing.heuristicScore) {
                            curOrder[2] = slotArr[perm[2]]
                            curRows[2] = r2[i2]
                            curCols[2] = c2[i2]
                            curBoards[2] = b3.toLong()
                            curLines[2] = l2
                            bestByState[key] = Candidate(
                                finalBoard = b3,
                                heuristicScore = h,
                                totalLinesCleared = linesTotal,
                                endingCombo = combo2,
                                slotOrder = curOrder.copyOf(),
                                rows = curRows.copyOf(),
                                cols = curCols.copyOf(),
                                boardsAfter = curBoards.copyOf(),
                                linesPerStep = curLines.copyOf()
                            )
                        }
                    }
                }
            }
        }

        if (bestByState.isEmpty()) return null

        // Keep top K candidates (default: 50)
        val topList = bestByState.values
            .sortedByDescending { it.heuristicScore }
            .take(topCandidates)

        val rng = if (randomSeed != null) Random(randomSeed) else Random.Default
        val k = topList.size

        // Lookahead with random upcoming 3-piece sets (Common Random Numbers)
        var bestIdx = 0
        var bestCombinedScore = topList[0].heuristicScore
        var bestSurvivalRate = 1.0
        var completedRollouts = 0

        if (maxRolloutSets > 0 && k > 1 && System.nanoTime() - startNs < safeTimeBudgetNs) {
            val survivedCounts = IntArray(k)
            val scoreSums = DoubleArray(k)
            val setBuf = arrayOf(Piece.SINGLE, Piece.SINGLE, Piece.SINGLE)

            // Adaptive cap: test each set cleanly until deadlineNs runs out
            val maxSets = maxRolloutSets

            for (s in 0 until maxSets) {
                if (System.nanoTime() >= deadlineNs) break
                pieceGenerator.fillSet(rng, setBuf)

                var ranFullSet = true
                for (ci in 0 until k) {
                    if (ci > 0 && System.nanoTime() >= deadlineNs) {
                        ranFullSet = false
                        break
                    }
                    val cand = topList[ci]
                    val nextBest = bestQuickPlacementScore(cand.finalBoard, setBuf[0], setBuf[1], setBuf[2], cand.endingCombo)
                    if (nextBest != null) {
                        survivedCounts[ci]++
                        scoreSums[ci] += nextBest
                    } else {
                        // Heavy survival penalty for dead-ending on a random set
                        scoreSums[ci] -= 1000.0
                    }
                }
                if (ranFullSet) {
                    completedRollouts++
                } else {
                    break
                }
            }

            if (completedRollouts > 0) {
                bestCombinedScore = Double.NEGATIVE_INFINITY
                for (ci in 0 until k) {
                    val surv = survivedCounts[ci].toDouble() / completedRollouts.toDouble()
                    val avgLookahead = scoreSums[ci] / completedRollouts.toDouble()
                    // Strongly prioritize survival probability, break ties by lookahead quality + immediate heuristic
                    val combined = surv * 1500.0 + avgLookahead * 0.75 + topList[ci].heuristicScore * 0.25
                    if (combined > bestCombinedScore) {
                        bestCombinedScore = combined
                        bestSurvivalRate = surv
                        bestIdx = ci
                    }
                }
            }
        }

        val winner = topList[bestIdx]
        val moves = ArrayList<PieceMove>(n)
        var prevBoard = board
        for (step in 0 until n) {
            val slot = winner.slotOrder[step]
            val piece = pieces[slot]!!
            val after = winner.boardsAfter[step].toULong()
            moves.add(
                PieceMove(
                    slotIndex = slot,
                    piece = piece,
                    row = winner.rows[step],
                    col = winner.cols[step],
                    boardBefore = prevBoard,
                    boardAfter = after,
                    linesCleared = winner.linesPerStep[step]
                )
            )
            prevBoard = after
        }

        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
        return MovePlan(
            moves = moves,
            finalBoard = winner.finalBoard,
            heuristicScore = winner.heuristicScore,
            lookaheadScore = bestCombinedScore,
            survivalRate = bestSurvivalRate,
            totalLinesCleared = winner.totalLinesCleared,
            endingCombo = winner.endingCombo,
            candidatesEvaluated = evaluatedCount,
            rolloutsPerCandidate = completedRollouts,
            elapsedMs = elapsedMs
        )
    }

    /**
     * Fast check used during Monte Carlo rollouts: determines whether a 3-piece set can be placed
     * on [board] in ANY valid order, and returns the best approximate post-set heuristic score
     * (or null if impossible to place all 3).
     *
     * Uses beam-style pruning per step (top 4 positions per piece) for speed while preserving
     * exact feasibility check when needed!
     */
    private fun bestQuickPlacementScore(
        board: ULong,
        pA: Piece,
        pB: Piece,
        pC: Piece,
        combo: Int
    ): Double? {
        // Quick lower-bound check: if any piece cannot fit even on the empty-ish board AFTER clears?
        // Actually clearing a line with another piece CAN open space for a piece that didn't fit yet!
        // So we only fast-fail if ALL 3 pieces cannot fit individually right now.
        if (!pA.canFitAnywhere(board) && !pB.canFitAnywhere(board) && !pC.canFitAnywhere(board)) {
            return null
        }

        var bestScore = Double.NEGATIVE_INFINITY
        val order = arrayOf(
            Triple(pA, pB, pC),
            Triple(pA, pC, pB),
            Triple(pB, pA, pC),
            Triple(pB, pC, pA),
            Triple(pC, pA, pB),
            Triple(pC, pB, pA)
        )

        val step1Boards = LongArray(3)
        val step1Scores = DoubleArray(3)
        val step1Lines = IntArray(3)
        val step2Boards = LongArray(3)
        val step2Scores = DoubleArray(3)
        val step2Lines = IntArray(3)

        for (o in 0 until 6) {
            val (first, second, third) = order[o]
            // Avoid redundant identical orderings
            if (o > 0 && isDuplicateOrder(order, o)) continue

            // Beam width 3 at step 1
            val c1 = findTopPlacementsFast(board, first, step1Boards, step1Scores, step1Lines, 3)
            if (c1 == 0) continue

            for (i1 in 0 until c1) {
                val b1 = step1Boards[i1].toULong()
                val l1 = step1Lines[i1]
                val c2 = findTopPlacementsFast(b1, second, step2Boards, step2Scores, step2Lines, 3)
                if (c2 == 0) continue

                for (i2 in 0 until c2) {
                    val b2 = step2Boards[i2].toULong()
                    val l2 = step2Lines[i2]
                    val m3 = third.placementMasks
                    val cnt3 = third.placementCount
                    val b2L = b2.toLong()
                    for (i3 in 0 until cnt3) {
                        if ((b2L and m3[i3]) != 0L) continue
                        val raw3 = (b2L or m3[i3]).toULong()
                        val l3 = Bitboard.countFullLines(raw3)
                        val b3 = if (l3 == 0) raw3 else Bitboard.clearLinesFast(raw3)
                        val comboEnd = if (l3 > 0) combo + 1 else 0
                        val s = evaluator.evaluate(b3, l1 + l2 + l3, 0, comboEnd)
                        if (s > bestScore) bestScore = s
                    }
                }
            }
        }

        if (bestScore > Double.NEGATIVE_INFINITY) return bestScore

        // Beam might have missed a narrow surviving line — do exact feasibility fallback
        return if (canPlaceAllThreeExact(board, pA, pB, pC)) {
            evaluator.evaluate(board) - 40.0
        } else {
            null
        }
    }

    /**
     * Exact check (zero pruning) whether [pA], [pB], [pC] can all be placed in some order.
     */
    fun canPlaceAllThreeExact(board: ULong, pA: Piece, pB: Piece, pC: Piece): Boolean {
        return tryOrderExact(board, pA, pB, pC) ||
            tryOrderExact(board, pA, pC, pB) ||
            tryOrderExact(board, pB, pA, pC) ||
            tryOrderExact(board, pB, pC, pA) ||
            tryOrderExact(board, pC, pA, pB) ||
            tryOrderExact(board, pC, pB, pA)
    }

    private fun tryOrderExact(board: ULong, first: Piece, second: Piece, third: Piece): Boolean {
        val b0 = board.toLong()
        val m1 = first.placementMasks
        val m2 = second.placementMasks
        val m3 = third.placementMasks
        for (i1 in 0 until first.placementCount) {
            if ((b0 and m1[i1]) != 0L) continue
            val b1 = Bitboard.clearLinesFast((b0 or m1[i1]).toULong()).toLong()
            if (!second.canFitAnywhere(b1.toULong())) continue
            for (i2 in 0 until second.placementCount) {
                if ((b1 and m2[i2]) != 0L) continue
                val b2 = Bitboard.clearLinesFast((b1 or m2[i2]).toULong()).toLong()
                if (third.canFitAnywhere(b2.toULong())) return true
            }
        }
        return false
    }

    private fun findTopPlacementsFast(
        board: ULong,
        piece: Piece,
        outBoards: LongArray,
        outScores: DoubleArray,
        outLines: IntArray,
        limit: Int
    ): Int {
        var count = 0
        val bLong = board.toLong()
        val masks = piece.placementMasks
        for (i in 0 until piece.placementCount) {
            if ((bLong and masks[i]) != 0L) continue
            val raw = (bLong or masks[i]).toULong()
            val lines = Bitboard.countFullLines(raw)
            val after = if (lines == 0) raw else Bitboard.clearLinesFast(raw)
            // Fast proxy score for rollout beam
            val s = quickBoardScore(after, lines)

            if (count < limit) {
                var pos = count
                while (pos > 0 && outScores[pos - 1] < s) {
                    outScores[pos] = outScores[pos - 1]
                    outBoards[pos] = outBoards[pos - 1]
                    outLines[pos] = outLines[pos - 1]
                    pos--
                }
                outScores[pos] = s
                outBoards[pos] = after.toLong()
                outLines[pos] = lines
                count++
            } else if (s > outScores[limit - 1]) {
                var pos = limit - 1
                while (pos > 0 && outScores[pos - 1] < s) {
                    outScores[pos] = outScores[pos - 1]
                    outBoards[pos] = outBoards[pos - 1]
                    outLines[pos] = outLines[pos - 1]
                    pos--
                }
                outScores[pos] = s
                outBoards[pos] = after.toLong()
                outLines[pos] = lines
            }
        }
        return count
    }

    private fun quickBoardScore(board: ULong, lines: Int): Double {
        val empty = Bitboard.emptyCount(board)
        val trans = Bitboard.countTransitions(board)
        val iso = Bitboard.countIsolatedEmptyCells(board)
        val f3 = Bitboard.count3x3Fits(board)
        return empty * 2.5 - trans * 2.8 - iso * 9.0 + (if (f3 > 0) 20.0 else 0.0) + lines * 4.0
    }

    private fun isDuplicateOrder(orders: Array<Triple<Piece, Piece, Piece>>, idx: Int): Boolean {
        val cur = orders[idx]
        for (j in 0 until idx) {
            val prev = orders[j]
            if (prev.first == cur.first && prev.second == cur.second && prev.third == cur.third) return true
        }
        return false
    }

    private fun recordCandidate(
        map: HashMap<Long, Candidate>,
        board: ULong,
        score: Double,
        linesTotal: Int,
        combo: Int,
        order: IntArray,
        rows: IntArray,
        cols: IntArray,
        boards: LongArray,
        lines: IntArray
    ) {
        val key = board.toLong()
        val existing = map[key]
        if (existing == null || score > existing.heuristicScore) {
            map[key] = Candidate(
                finalBoard = board,
                heuristicScore = score,
                totalLinesCleared = linesTotal,
                endingCombo = combo,
                slotOrder = order.copyOf(),
                rows = rows.copyOf(),
                cols = cols.copyOf(),
                boardsAfter = boards.copyOf(),
                linesPerStep = lines.copyOf()
            )
        }
    }

    /**
     * Generates unique permutations of indices 0..n-1 respecting piece mask equality.
     */
    private fun permutationsOf(n: Int, pieces: Array<Piece>): List<IntArray> {
        val raw = when (n) {
            1 -> listOf(intArrayOf(0))
            2 -> listOf(intArrayOf(0, 1), intArrayOf(1, 0))
            3 -> listOf(
                intArrayOf(0, 1, 2),
                intArrayOf(0, 2, 1),
                intArrayOf(1, 0, 2),
                intArrayOf(1, 2, 0),
                intArrayOf(2, 0, 1),
                intArrayOf(2, 1, 0)
            )
            else -> error("Expected 1..3 pieces, got $n")
        }
        val seen = HashSet<String>(6)
        val result = ArrayList<IntArray>(6)
        for (p in raw) {
            val sig = buildString {
                for (idx in p) {
                    append(pieces[idx].baseMask.toString(16))
                    append(',')
                }
            }
            if (seen.add(sig)) result.add(p)
        }
        return result
    }

    /**
     * Fast heuristic-only solve (no rollouts), used by the Genetic Algorithm to rapidly evaluate
     * candidate weight vectors across thousands of full games!
     */
    fun solveFastHeuristicOnly(
        board: ULong,
        p0: Piece,
        p1: Piece,
        p2: Piece,
        currentCombo: Int = 0
    ): FastMoveResult? {
        val pieces = arrayOf(p0, p1, p2)
        val perms = permutationsOf(3, pieces)
        var bestScore = Double.NEGATIVE_INFINITY
        var bestBoard = 0UL
        var bestLines = 0
        var bestCombo = 0
        val b0Long = board.toLong()

        for (permIdx in perms.indices) {
            val perm = perms[permIdx]
            val a = pieces[perm[0]]
            val ma = a.placementMasks
            val ca = a.placementCount
            val b = pieces[perm[1]]
            val mb = b.placementMasks
            val cb = b.placementCount
            val c = pieces[perm[2]]
            val mc = c.placementMasks
            val cc = c.placementCount

            for (ia in 0 until ca) {
                if ((b0Long and ma[ia]) != 0L) continue
                val raw0 = (b0Long or ma[ia]).toULong()
                val l0 = Bitboard.countFullLines(raw0)
                val b1 = if (l0 == 0) raw0 else Bitboard.clearLinesFast(raw0)
                val b1L = b1.toLong()
                val c0 = if (l0 > 0) currentCombo + 1 else 0
                val m0 = if (l0 >= 2) 1 else 0

                for (ib in 0 until cb) {
                    if ((b1L and mb[ib]) != 0L) continue
                    val raw1 = (b1L or mb[ib]).toULong()
                    val l1 = Bitboard.countFullLines(raw1)
                    val b2 = if (l1 == 0) raw1 else Bitboard.clearLinesFast(raw1)
                    val b2L = b2.toLong()
                    val c1 = if (l1 > 0) c0 + 1 else 0
                    val m1 = m0 + if (l1 >= 2) 1 else 0

                    for (ic in 0 until cc) {
                        if ((b2L and mc[ic]) != 0L) continue
                        val raw2 = (b2L or mc[ic]).toULong()
                        val l2 = Bitboard.countFullLines(raw2)
                        // Exact symmetry skip: if NO lines clear at any step, permIdx=0 already evaluates this exact final board
                        if (permIdx > 0 && l0 == 0 && l1 == 0 && l2 == 0) continue
                        val b3 = if (l2 == 0) raw2 else Bitboard.clearLinesFast(raw2)
                        val c2 = if (l2 > 0) c1 + 1 else 0
                        val m2 = m1 + if (l2 >= 2) 1 else 0
                        val totalL = l0 + l1 + l2
                        val s = evaluator.evaluate(b3, totalL, m2, c2)
                        if (s > bestScore) {
                            bestScore = s
                            bestBoard = b3
                            bestLines = totalL
                            bestCombo = c2
                        }
                    }
                }
            }
        }

        return if (bestScore == Double.NEGATIVE_INFINITY) null
        else FastMoveResult(bestBoard, bestLines, bestCombo, bestScore)
    }
}

data class FastMoveResult(
    val finalBoard: ULong,
    val linesCleared: Int,
    val endingCombo: Int,
    val score: Double
)
