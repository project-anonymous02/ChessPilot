package com.chesspilot.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoMoveDelayBudgetManagerTest {
    @Test fun zeroBudgetSchedulesImmediatelyWithoutBeingExhausted() {
        val manager = AutoMoveDelayBudgetManager(0L)
        repeat(5) {
            assertEquals(0L, manager.nextDelayMs())
            manager.recordMoveAttempted()
        }
        assertEquals(0L, manager.remainingBudgetMs())
    }

    @Test fun phasesProgressFromOpeningToMiddleToEndgame() {
        val manager = AutoMoveDelayBudgetManager(600_000L, expectedAutoMoves = 30) { from, _ -> from }
        assertEquals(AutoMoveDelayBudgetManager.DelayPhase.OPENING, manager.phaseForNextMove())
        repeat(10) { manager.recordMoveAttempted() }
        assertEquals(AutoMoveDelayBudgetManager.DelayPhase.MIDDLEGAME, manager.phaseForNextMove())
        repeat(10) { manager.recordMoveAttempted() }
        assertEquals(AutoMoveDelayBudgetManager.DelayPhase.ENDGAME, manager.phaseForNextMove())
    }

    @Test fun generatedDelayStaysWithinTheCurrentPhaseRange() {
        val manager = AutoMoveDelayBudgetManager(600_000L, randomDelay = { _, until -> until - 1L })
        assertEquals(20_000L, manager.nextDelayMs())
        repeat(10) { manager.recordMoveAttempted() }
        assertEquals(25_000L, manager.nextDelayMs())
        repeat(10) { manager.recordMoveAttempted() }
        assertEquals(30_000L, manager.nextDelayMs())
    }

    @Test fun delayIsCappedByRemainingBudgetThenContinuesImmediately() {
        val manager = AutoMoveDelayBudgetManager(2_500L, randomDelay = { _, until -> until - 1L })
        assertEquals(2_500L, manager.nextDelayMs())
        manager.recordWaitedMs(2_500L)
        assertEquals(0L, manager.remainingBudgetMs())
        assertTrue(manager.isBudgetExhausted())
        assertEquals(0L, manager.nextDelayMs())
    }

    @Test fun onlyActualWaitedTimeConsumesBudget() {
        val manager = AutoMoveDelayBudgetManager(10_000L)
        manager.recordWaitedMs(1_250L)
        assertEquals(8_750L, manager.remainingBudgetMs())
        manager.recordWaitedMs(50_000L)
        assertEquals(0L, manager.remainingBudgetMs())
        assertTrue(manager.completedMoveCount() == 0)
    }
}
