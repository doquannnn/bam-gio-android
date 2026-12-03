package com.doquan.bamgio.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Port của Tests/main.swift (bản iOS): cùng kịch bản, cùng kỳ vọng.
class WorkoutTest {
    private val epoch = 1_000_000_000L
    private fun at(seconds: Double) = epoch + (seconds * 1000).toLong()
    private fun at(seconds: Int) = at(seconds.toDouble())
    private val config = WorkoutConfig()

    @Test fun defaultSchedule() {
        assertEquals("Default schedule includes prep, sets and rests", 24, config.phases.size)
        assertEquals("Default duration matches web schedule", 625.0, config.phases.last().end, 0.0)
        assertEquals(12, config.totalSets)
    }

    @Test fun pauseResumeSkipAndCompletion() {
        var session = WorkoutSession.start(config, epoch)
        assertEquals("Exact boundary enters next phase", WorkoutPhaseKind.Work, session.phase(at(10))?.kind)
        assertEquals("No ticks needed while suspended", 500.0, session.elapsed(at(500)), 0.0)
        session = session.paused(at(42))
        assertEquals("Pause synchronizes phase", WorkoutPhaseKind.RestSet, session.phase(at(100))?.kind)
        assertEquals("Pause freezes time", 42.0, session.elapsed(at(100)), 0.0)
        session = session.resumed(at(100))
        assertEquals("Resume excludes pause duration", 52.0, session.elapsed(at(110)), 0.0)
        session = session.skipped(at(110))
        assertEquals("Skip enters next work phase", 55.0, session.elapsed(at(110)), 0.0)
        session = session.paused(at(111)).skipped(at(120))
        assertTrue("Skip while paused stays paused", session.startedAtMs == null && session.accumulatedMs == 85_000L)
        session = session.resumed(at(200))
        assertNull("Completion after background jump", session.phase(at(1000)))
        assertEquals("Never count below zero", 0.0, session.remaining(at(1000)), 0.0)
        assertEquals("Finish date is when time ran out, not now", at(740), session.finishAtMs)
        assertNull("Paused workout has no finish date", session.paused(at(300)).finishAtMs)
    }

    @Test fun persistenceRoundTripPreservesTimestamps() {
        val session = WorkoutSession.start(config, epoch).paused(at(42)).resumed(at(100))
        val restored = SessionCodec.decodeSession(SessionCodec.encodeSession(session))!!
        assertEquals("Relaunch preserves timestamps", 52.0, restored.elapsed(at(110)), 0.0)
        assertEquals(session, restored)
        val cfg = WorkoutConfig(reps = 2, sets = 5, work = 45, restSet = 0, restRep = 90, prep = 3)
        assertEquals(cfg, SessionCodec.decodeConfig(SessionCodec.encodeConfig(cfg)))
    }

    @Test fun normalization() {
        val short = WorkoutConfig(reps = 1, sets = 1, work = 1, restSet = 0, restRep = 0, prep = 0)
        assertTrue("Zero-length rests omitted", short.phases.size == 1 && short.phases.last().end == 1.0)
        assertEquals("Configuration clamps invalid values", 1, WorkoutConfig(reps = -1, sets = 999, work = 0).normalized.reps)
        assertEquals(99, WorkoutConfig(sets = 999).normalized.sets)
    }

    @Test fun countdownCues() {
        val tracker = CountdownCueTracker()
        val s = WorkoutSession.start(WorkoutConfig(reps = 1, sets = 2, work = 5, restSet = 5, restRep = 0, prep = 0), epoch)
        assertFalse("No cue before final three seconds", tracker.shouldPlay(s, at(1), true))
        assertTrue("Cue at three seconds", tracker.shouldPlay(s, at(2), true))
        assertFalse("No duplicate cue in same second", tracker.shouldPlay(s, at(2.2), true))
        assertTrue("Cue at two seconds", tracker.shouldPlay(s, at(3), true))
        assertTrue("Cue at one second", tracker.shouldPlay(s, at(4), true))
        assertTrue("Rest phase also gets countdown cue", tracker.shouldPlay(s, at(7), true))
        assertFalse("Zero volume disables cue", tracker.shouldPlay(s, at(8), false))
        assertEquals("Audio timeline includes 3-2-1 for every phase",
            listOf(2.0, 3.0, 4.0, 7.0, 8.0, 9.0, 12.0, 13.0, 14.0), s.countdownCueOffsets(epoch))
        val shortSession = WorkoutSession.start(WorkoutConfig(reps = 1, sets = 1, work = 2, restSet = 0, restRep = 0, prep = 0), epoch)
        assertEquals("Short phase starts only the number of ticks that fit", listOf(1.0), shortSession.countdownCueOffsets(epoch))
        assertTrue("Paused workout has no cues", shortSession.paused(epoch).countdownCueOffsets(epoch).isEmpty())
    }

    @Test fun timeFormatting() {
        assertEquals("Hour display", "1:00:01", workoutTime(3601.0))
        assertEquals("9:25", workoutTime(565.0))
        assertEquals("0:01", workoutTime(0.2))
    }

    @Test fun phaseDeadlines() {
        val live = WorkoutSession.start(config, epoch)
        assertEquals("Prep has its own deadline", at(10), live.phaseEndAtMs(at(9)))
        assertEquals(WorkoutPhaseKind.Prep, live.phase(at(9))?.kind)
        val work = live.phase(at(10))!!
        assertTrue("First work phase", work.rep == 1 && work.set == 1)
        assertEquals("First work phase countdown excludes rest", at(40), live.phaseEndAtMs(at(10)))
        assertEquals("Timer deadline is stable across ticks", live.phaseEndAtMs(at(10)), live.phaseEndAtMs(at(15)))
        assertEquals("Rest has its own 15-second countdown", at(55), live.phaseEndAtMs(at(40)))
        assertTrue(live.phase(at(40))!!.kind.isRest)
        val nextSet = live.phase(at(55))!!
        assertTrue("Next set increments on exact boundary", nextSet.rep == 1 && nextSet.set == 2)
        val repRest = live.phase(at(175))!!
        assertTrue("Between-rep rest retains completed rep",
            repRest.kind == WorkoutPhaseKind.RestRep && repRest.rep == 1 && repRest.set == 4)
        val nextRep = live.phase(at(235))!!
        assertTrue("New rep resets set number", nextRep.rep == 2 && nextRep.set == 1)
        assertEquals(at(265), live.phaseEndAtMs(at(235)))

        var frozen = live.paused(at(20))
        assertEquals("Paused phase time excludes paused wall time", 20.0, frozen.phaseSecondsLeft(at(100)), 0.0)
        assertNull("Paused session has no deadline", frozen.phaseEndAtMs(at(100)))
        frozen = frozen.resumed(at(100))
        assertEquals("Resume shifts the phase deadline", at(120), frozen.phaseEndAtMs(at(105)))
        frozen = frozen.skipped(at(105))
        assertEquals("Skip starts a full rest phase immediately", at(120), frozen.phaseEndAtMs(at(105)))
        assertNull("No stale phase after completion", live.phase(at(625)))
    }

    @Test fun descriptionsMatchPwa() {
        val phases = config.phases
        val restSet = phases.first { it.kind == WorkoutPhaseKind.RestSet }
        assertEquals("Rest shows upcoming set", "Rep 1/3 · Set 2/4", config.repSetDescription(restSet, phases))
        assertEquals("Next line after set rest", "Work · Rep 1 · Set 2", phases.nextDescription(restSet))
        val restRep = phases.first { it.kind == WorkoutPhaseKind.RestRep }
        assertEquals("Rep rest shows upcoming rep", "Rep 2/3 · Set 1/4", config.repSetDescription(restRep, phases))
        assertEquals("Prep leads to first set", "Work · Rep 1 · Set 1", phases.nextDescription(phases[0]))
        assertEquals("Last phase ends workout", "End of workout", phases.nextDescription(phases.last()))
        assertEquals("Work leads to rest label", "Rest Between Sets", phases.nextDescription(phases[1]))
        assertEquals("Singular set wording", "Each rep has 1 set × 20s.",
            WorkoutConfig(reps = 1, sets = 1, work = 20).structureDescription)
        assertEquals("Design sample totals 9:25", 565.0, WorkoutConfig(restRep = 30).phases.last().end, 0.0)
        assertEquals("Structure note matches PWA",
            "Each rep has 4 sets × 30s, 15s rest between sets. After each rep, rest 60s before the next one.",
            config.structureDescription)
    }
}
