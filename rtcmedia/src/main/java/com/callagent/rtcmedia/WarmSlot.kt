package com.callagent.rtcmedia

/**
 * Holds at most one object built ahead of use, such as a call's native audio
 * stack built while the phone rings. [take] hands it over at most once and
 * only while fresh; anything stale or displaced is disposed, never reused.
 */
class WarmSlot<T : Any>(private val ttlNs: Long, private val dispose: (T) -> Unit, private val clock: () -> Long = System::nanoTime) {
    private var item: T? = null
    private var builtAt = 0L

    /** True when nothing fresh is held, so building one is worth it. */
    @Synchronized fun wanted(): Boolean { expire(); return item == null }

    /** Keeps [value] for a later [take]. Disposes it instead if one is already held. */
    fun offer(value: T) {
        val extra = synchronized(this) {
            expire()
            if (item == null) { item = value; builtAt = clock(); null } else value
        }
        extra?.let { runCatching { dispose(it) } }
    }

    /** The held object if still fresh; the caller then owns it. */
    @Synchronized fun take(): T? { expire(); return item.also { item = null } }

    /** Disposes the held object once it is older than the time to live. */
    fun expire() {
        val stale = synchronized(this) {
            item?.takeIf { clock() - builtAt >= ttlNs }?.also { item = null }
        }
        stale?.let { runCatching { dispose(it) } }
    }
}
