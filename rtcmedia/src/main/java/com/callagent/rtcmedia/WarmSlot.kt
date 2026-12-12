package com.callagent.rtcmedia

import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * Holds at most one object built ahead of use, such as a call's native audio
 * stack built while the phone rings. [take] hands it over at most once and
 * only while fresh; anything stale or displaced is disposed, never reused.
 *
 * A build still running when [take] is called is waited for (briefly) rather
 * than duplicated: answering in the middle of a prewarm must not leave two
 * stacks alive. If the wait gives up, the late object is disposed when done.
 */
class WarmSlot<T : Any>(private val ttlNs: Long, private val dispose: (T) -> Unit, private val clock: () -> Long = System::nanoTime) {
    private var item: T? = null
    private var builtAt = 0L
    /** The build in progress, if any; completes with its result (null if it failed). */
    private var building: CompletableFuture<T?>? = null
    /** A [take] stopped waiting for [building]: its result is not wanted. */
    private var abandoned = false

    /** True when nothing fresh is held or being built, so building one is worth it. */
    fun wanted(): Boolean { expire(); return synchronized(this) { item == null && building == null } }

    /**
     * Runs [build] on the calling thread unless a fresh object is held or one
     * is already being built, and keeps the result for a later [take]. True if
     * it built one and kept it.
     */
    fun prepare(build: () -> T?): Boolean {
        expire()
        val future = synchronized(this) {
            if (item != null || building != null) return false
            abandoned = false
            CompletableFuture<T?>().also { building = it }
        }
        val value = runCatching(build).getOrNull()
        val (kept, extra) = synchronized(this) {
            building = null
            when {
                value == null -> false to null
                abandoned || item != null -> false to value
                else -> { item = value; builtAt = clock(); true to null }
            }
        }
        future.complete(if (kept) value else null)
        extra?.let { runCatching { dispose(it) } }
        return kept
    }

    /**
     * The held object if still fresh; the caller then owns it. While one is
     * being built, waits up to [waitNs] for it.
     */
    fun take(waitNs: Long = 0): T? {
        expire()
        val pending = synchronized(this) {
            item?.let { item = null; return it }
            building
        } ?: return null
        val value = try {
            pending.get(waitNs, TimeUnit.NANOSECONDS)
        } catch (_: TimeoutException) {
            synchronized(this) {
                if (building === pending) { abandoned = true; return null }
            }
            pending.getNow(null)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            synchronized(this) { if (building === pending) abandoned = true }
            return null
        } catch (_: Exception) {
            return null
        } ?: return null
        // Another caller may have claimed it first.
        return synchronized(this) { if (item === value) { item = null; value } else null }
    }

    /** Disposes the held object once it is older than the time to live. */
    fun expire() {
        val stale = synchronized(this) {
            item?.takeIf { clock() - builtAt >= ttlNs }?.also { item = null }
        }
        stale?.let { runCatching { dispose(it) } }
    }
}
