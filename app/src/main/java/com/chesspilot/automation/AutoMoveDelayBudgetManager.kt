package com.chesspilot.automation

import kotlin.random.Random

/**
 * Tracks cumulative Auto Move wait time. A zero-minute budget means immediate
 * scheduling; positive budgets are consumed only by actual elapsed wait time.
 */
class AutoMoveDelayBudgetManager(
    totalBudgetMs: Long,
    private val expectedAutoMoves: Int = 30,
    private val randomDelay: (fromInclusive: Long, untilExclusive: Long) -> Long = { from, until ->
        Random.Default.nextLong(from, until)
    }
) {
    private val totalMs = totalBudgetMs.coerceAtLeast(0L)
    private var consumedMs = 0L
    private var completedMoves = 0

    init {
        require(expectedAutoMoves >= 3) { "expectedAutoMoves must be at least 3." }
    }

    @Synchronized
    fun remainingBudgetMs(): Long = (totalMs - consumedMs).coerceAtLeast(0L)

    /** Returns 0 for immediate mode and after a positive delay budget is exhausted. */
    @Synchronized
    fun nextDelayMs(): Long {
        if (totalMs == 0L) return 0L
        val remaining = remainingBudgetMs()
        if (remaining <= 0L) return 0L
        val range = when (phaseForNextMove()) {
            DelayPhase.OPENING -> 1_000L..20_000L
            DelayPhase.MIDDLEGAME -> 10_000L..25_000L
            DelayPhase.ENDGAME -> 20_000L..30_000L
        }
        val random = randomDelay(range.first, range.last + 1L)
            .coerceIn(range.first, range.last)
        return random.coerceAtMost(remaining)
    }

    @Synchronized
    fun recordWaitedMs(milliseconds: Long) {
        if (totalMs == 0L || milliseconds <= 0L) return
        val remaining = remainingBudgetMs()
        consumedMs += milliseconds.coerceAtMost(remaining)
    }

    @Synchronized
    fun recordMoveAttempted() {
        completedMoves++
    }

    @Synchronized
    fun completedMoveCount(): Int = completedMoves

    @Synchronized
    fun isImmediateMode(): Boolean = totalMs == 0L

    @Synchronized
    fun isBudgetExhausted(): Boolean = totalMs > 0L && remainingBudgetMs() == 0L

    @Synchronized
    fun phaseForNextMove(): DelayPhase {
        val openingMoves = expectedAutoMoves / 3
        val middleMoves = (expectedAutoMoves * 2) / 3
        return when {
            completedMoves < openingMoves -> DelayPhase.OPENING
            completedMoves < middleMoves -> DelayPhase.MIDDLEGAME
            else -> DelayPhase.ENDGAME
        }
    }

    enum class DelayPhase { OPENING, MIDDLEGAME, ENDGAME }
}
