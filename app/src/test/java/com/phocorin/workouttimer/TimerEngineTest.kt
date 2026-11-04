package com.phocorin.workouttimer

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class TimerEngineTest {
    private var now=0L
    private fun engine()=TimerEngine { now }
    @Test fun defaultsMatchQuickStart() {
        assertEquals(320,TimerConfig().totalSeconds())
        assertEquals(16,TimerConfig().segments().size)
    }
    @Test fun cyclesOmitFinalRoundRestAndFinalCycleRest() {
        val c=TimerConfig(prep=0,work=5,rest=2,rounds=2,cycles=2,cycleRest=7)
        assertEquals(listOf(Phase.WORK,Phase.REST,Phase.WORK,Phase.CYCLE_REST,Phase.WORK,Phase.REST,Phase.WORK),c.segments().map { it.phase })
        assertEquals(31,c.totalSeconds())
        assertEquals(c.totalSeconds(),c.segments().sumOf { it.seconds })
    }
    @Test fun zeroRestAndPreparationAreOmitted() {
        assertEquals(4,TimerConfig(prep=0,rest=0,cycleRest=0,rounds=2,cycles=2).segments().size)
    }
    @Test fun pauseResumeUsesMonotonicDeadlineAndKeepsSubsecondTime() {
        val e=engine(); e.start(TimerConfig(prep=10))
        now=1250; e.pause()
        assertEquals(8750,e.session!!.leftMs)
        now=900000; e.tick()
        assertEquals(8750,e.session!!.leftMs)
        e.pause(); now+=8750; e.tick()
        assertEquals(Phase.WORK,e.session!!.segment.phase)
    }
    @Test fun delayedTickCatchesUpAcrossMultipleSegments() {
        val e=engine(); e.start(TimerConfig(prep=1,work=2,rest=1,rounds=2))
        now=4500; e.tick()
        assertEquals(2,e.session!!.segment.round)
        assertEquals(1500,e.session!!.leftMs)
        now=6000; assertTrue(e.tick()!!.completed)
        assertNull(e.session)
        assertNull(e.tick())
    }
    @Test fun exactBoundaryTransitions() {
        val e=engine(); e.start(TimerConfig(prep=0,work=1,rounds=1))
        now=999; assertNull(e.tick()); assertEquals(1,e.session!!.leftMs)
        now=1000; assertTrue(e.tick()!!.completed)
    }
    @Test fun finalSkipIsNotCompletion() {
        val e=engine(); e.start(TimerConfig(prep=0,rounds=1))
        assertFalse(e.skip()!!.completed)
        assertNull(e.session)
    }
    @Test fun endDoesNotComplete() {
        val e=engine(); e.start(TimerConfig())
        assertFalse(e.end()!!.completed)
        assertNull(e.end())
    }
    @Test fun previousAndSkipPreservePauseState() {
        val e=engine(); e.start(TimerConfig()); e.pause(); e.skip()
        assertTrue(e.session!!.paused)
        assertEquals(Phase.WORK,e.session!!.segment.phase)
        e.previous(); assertEquals(Phase.PREP,e.session!!.segment.phase)
        e.previous(); assertEquals(0,e.session!!.index)
    }
    @Test fun resetCreatesNewSessionAtBeginning() {
        val e=engine(); e.start(TimerConfig())
        val token=e.session!!.token; e.skip(); e.pause(); e.reset()
        assertEquals(0,e.session!!.index)
        assertFalse(e.session!!.paused)
        assertNotEquals(token,e.session!!.token)
    }
    @Test fun restorePreservesDeadlineAndPauseState() {
        val e=engine(); e.start(TimerConfig()); now=500; e.tick()
        val copy=engine(); copy.restore(e.session!!)
        now=1000; copy.tick()
        assertEquals(9000,copy.session!!.leftMs)
    }
    @Test fun totalRemainingTracksTransitionsAndPause() {
        val e=engine()
        val c=TimerConfig(prep=2,work=5,rest=3,rounds=2,cycles=2,cycleRest=7)
        e.start(c)
        assertEquals(c.totalSeconds()*1000L,e.session!!.remainingMs)
        now=1000; e.tick()
        assertEquals(c.totalSeconds()*1000L-1000,e.session!!.remainingMs)
        e.skip()
        assertEquals(c.totalSeconds()*1000L-2000,e.session!!.remainingMs)
        e.pause(); val left=e.session!!.remainingMs
        now+=50000; e.tick()
        assertEquals(left,e.session!!.remainingMs)
    }
    @Test fun invalidRangesRejected() {
        listOf(TimerConfig(prep=301),TimerConfig(work=0),TimerConfig(rest=-1),TimerConfig(cycleRest=1801),
            TimerConfig(rounds=101),TimerConfig(cycles=51)).forEach {
            assertFalse(it.valid())
            assertThrows(IllegalArgumentException::class.java) { it.segments() }
        }
    }
    @Test fun maximumPlanFitsIntegerAndMatchesSegments() {
        val c=TimerConfig(prep=300,work=3600,rest=1800,cycleRest=1800,rounds=100,cycles=50)
        assertEquals(c.totalSeconds(),c.segments().sumOf { it.seconds })
    }
    @Test fun streakCountsDistinctDaysIncludingYesterday() {
        val today=LocalDate.of(2026,11,5)
        assertEquals(2,streak(setOf(today,today.minusDays(1)),today))
        assertEquals(2,streak(setOf(today.minusDays(1),today.minusDays(2)),today))
        assertEquals(0,streak(setOf(today.minusDays(2)),today))
    }
    @Test fun displayRoundsUpAndHandlesLongPlans() {
        assertEquals("00:01",formatTime(1))
        assertEquals("60:00",formatTime(3600000))
        assertEquals("00:00",formatTime(-1))
    }
}
