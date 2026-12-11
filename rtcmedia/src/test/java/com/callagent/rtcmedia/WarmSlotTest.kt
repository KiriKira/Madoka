package com.callagent.rtcmedia

import org.junit.Assert.*
import org.junit.Test

class WarmSlotTest {
    private class Stack(val name: String) { var disposed = false }
    private var time = 0L
    private fun slot() = WarmSlot<Stack>(45_000L, { it.disposed = true }) { time }

    @Test fun aFreshStackIsHandedOverOnce() {
        val slot = slot(); val stack = Stack("ring")
        assertTrue(slot.wanted())
        slot.offer(stack)
        assertFalse("one prepared stack is enough", slot.wanted())
        time += 20_000L
        assertSame(stack, slot.take())
        assertNull(slot.take())
        assertFalse("the caller owns it now", stack.disposed)
    }

    @Test fun aStackNobodyTookIsReleasedNotReused() {
        val slot = slot(); val stack = Stack("missed call")
        slot.offer(stack)
        time += 45_000L
        slot.expire()
        assertTrue(stack.disposed)
        assertNull(slot.take())
        assertTrue(slot.wanted())
    }

    @Test fun aSecondStackBuiltConcurrentlyIsReleased() {
        val slot = slot(); val first = Stack("a"); val second = Stack("b")
        slot.offer(first); slot.offer(second)
        assertTrue(second.disposed); assertFalse(first.disposed)
        assertSame(first, slot.take())
    }

    @Test fun takingAStaleStackReleasesItInstead() {
        val slot = slot(); val stack = Stack("late answer")
        slot.offer(stack); time += 50_000L
        assertNull(slot.take()); assertTrue(stack.disposed)
    }
}
