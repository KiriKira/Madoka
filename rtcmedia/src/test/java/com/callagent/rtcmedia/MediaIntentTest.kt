package com.callagent.rtcmedia

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class MediaIntentTest {
    private class Peer : AutoCloseable {
        @Volatile var audio: Boolean? = null
        @Volatile var muted: Boolean? = null
        val closes = AtomicInteger()
        override fun close() { closes.incrementAndGet() }
    }

    @Test fun intentSetBeforeInstallIsReplayedOnInstall() {
        val slot = CloseableSlot<Peer>()
        val intent = MediaIntent(slot, { p: Peer, v -> p.muted = v }, { p: Peer, v -> p.audio = v })
        intent.mute(true)
        intent.enableAudio(true)
        val peer = Peer()
        assertTrue(intent.install(peer))
        assertEquals(true, peer.muted)
        assertEquals(true, peer.audio)
    }

    /** The race GPT's call-quality review found: hold arrives while the worker replays the
     * intent it read at install. The hold must win, not the stale replay. */
    @Test fun holdRacingTheInstallReplayIsNeverOverwritten() {
        val slot = CloseableSlot<Peer>()
        val replaying = CountDownLatch(1)
        val resume = CountDownLatch(1)
        val intent = MediaIntent(slot, { p: Peer, v -> p.muted = v }) { p: Peer, v ->
            if (p.audio == null) { replaying.countDown(); check(resume.await(5, TimeUnit.SECONDS)) }
            p.audio = v
        }
        intent.enableAudio(true)
        val peer = Peer()
        val installer = Thread { intent.install(peer) }.apply { start() }
        assertTrue(replaying.await(5, TimeUnit.SECONDS))
        // The peer is already published; the replay of "send" is paused mid-flight.
        assertSame(peer, slot.get())
        val hold = Thread { intent.enableAudio(false) }.apply { start() }
        assertTrue("hold must wait for the replay instead of interleaving with it", waitBlocked(hold))
        resume.countDown()
        installer.join(5000); hold.join(5000)
        assertFalse(installer.isAlive || hold.isAlive)
        assertEquals(false, peer.audio)
    }

    @Test fun muteRacingTheInstallReplayIsNeverOverwritten() {
        val slot = CloseableSlot<Peer>()
        val replaying = CountDownLatch(1)
        val resume = CountDownLatch(1)
        val intent = MediaIntent(slot, { p: Peer, v ->
            if (p.muted == null) { replaying.countDown(); check(resume.await(5, TimeUnit.SECONDS)) }
            p.muted = v
        }, { p: Peer, v -> p.audio = v })
        val peer = Peer()
        val installer = Thread { intent.install(peer) }.apply { start() }
        assertTrue(replaying.await(5, TimeUnit.SECONDS))
        val mute = Thread { intent.mute(true) }.apply { start() }
        assertTrue(waitBlocked(mute))
        resume.countDown()
        installer.join(5000); mute.join(5000)
        assertEquals(true, peer.muted)
    }

    @Test fun closedSlotRejectsAndClosesThePeerWithoutApplyingIntent() {
        val slot = CloseableSlot<Peer>()
        val intent = MediaIntent(slot, { p: Peer, v -> p.muted = v }, { p: Peer, v -> p.audio = v })
        intent.enableAudio(true)
        assertTrue(slot.close())
        val peer = Peer()
        assertFalse(intent.install(peer))
        assertEquals(1, peer.closes.get())
        assertNull(peer.audio)
        intent.enableAudio(false)
        assertNull("a closed session must not touch any peer", peer.audio)
    }

    private fun waitBlocked(thread: Thread): Boolean {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (System.nanoTime() < deadline) {
            if (thread.state == Thread.State.BLOCKED) return true
            if (!thread.isAlive) return false
            Thread.sleep(5)
        }
        return false
    }
}
