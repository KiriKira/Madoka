package com.callagent.rtcmedia

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class WarmSlotTest {
    private class Stack(val name: String) { @Volatile var disposed = false }
    @Volatile private var time = 0L
    private fun slot() = WarmSlot<Stack>(45_000L, { it.disposed = true }) { time }

    @Test fun aFreshStackIsHandedOverOnce() {
        val slot = slot(); val stack = Stack("ring")
        assertTrue(slot.wanted())
        assertTrue(slot.prepare { stack })
        assertFalse("one prepared stack is enough", slot.wanted())
        assertFalse(slot.prepare { error("not built twice") })
        time += 20_000L
        assertSame(stack, slot.take())
        assertNull(slot.take())
        assertFalse("the caller owns it now", stack.disposed)
    }

    @Test fun aStackNobodyTookIsReleasedNotReused() {
        val slot = slot(); val stack = Stack("missed call")
        slot.prepare { stack }
        time += 45_000L
        slot.expire()
        assertTrue(stack.disposed)
        assertNull(slot.take())
        assertTrue(slot.wanted())
    }

    @Test fun takingAStaleStackReleasesItInstead() {
        val slot = slot(); val stack = Stack("late answer")
        slot.prepare { stack }; time += 50_000L
        assertNull(slot.take()); assertTrue(stack.disposed)
    }

    @Test fun aFailedBuildLeavesNothingAndCanBeTriedAgain() {
        val slot = slot()
        assertFalse(slot.prepare { error("adm") })
        assertNull(slot.take(1_000_000L)); assertTrue(slot.wanted())
    }

    private fun building(slot: WarmSlot<Stack>, stack: Stack): Pair<CountDownLatch, Thread> {
        val release = CountDownLatch(1); val started = CountDownLatch(1)
        val builder = Thread { slot.prepare { started.countDown(); release.await(); stack } }.apply { start() }
        assertTrue(started.await(2, TimeUnit.SECONDS))
        return release to builder
    }

    @Test fun answeringMidBuildWaitsForThatStackInsteadOfASecond() {
        val slot = slot(); val stack = Stack("ringing")
        val (release, builder) = building(slot, stack)
        assertFalse("a build is already running", slot.wanted())
        assertFalse(slot.prepare { error("no second build") })
        Thread { Thread.sleep(150); release.countDown() }.start()
        assertSame(stack, slot.take(2_000_000_000L))
        builder.join(2000)
        assertFalse(stack.disposed); assertNull(slot.take())
    }

    @Test fun aBuildTheAnswerStoppedWaitingForIsReleasedWhenDone() {
        val slot = slot(); val stack = Stack("slow device")
        val (release, builder) = building(slot, stack)
        assertNull(slot.take(50_000_000L))
        release.countDown(); builder.join(2000)
        assertTrue("the call built its own; this one is not kept for 45 s", stack.disposed)
        assertNull(slot.take()); assertTrue(slot.wanted())
    }
}
