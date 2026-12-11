package com.callagent.rtcmedia

/**
 * The latest send (hold) and mute intent for one peer, and how it reaches the native peer.
 *
 * One lock covers both recording an intent with applying it, and installing the peer with
 * replaying the latest intent. Before this, the signaling worker could install the peer, read
 * a stale intent, lose the CPU to a hold or mute setter that applied the newer value to the
 * just-installed peer, and then replay the stale value over it: a held call kept sending, or a
 * muted microphone was reopened.
 *
 * Constructing and closing the native peer stay outside this lock (see [CloseableSlot]).
 */
internal class MediaIntent<T : AutoCloseable>(
    private val slot: CloseableSlot<T>,
    private val applyMute: (T, Boolean) -> Unit,
    private val applyAudio: (T, Boolean) -> Unit,
) {
    private val lock = Any()
    private var audio = false
    private var muted = false

    fun enableAudio(enabled: Boolean) = synchronized(lock) {
        audio = enabled
        current()?.let { applyAudio(it, enabled) }
        Unit
    }

    fun mute(value: Boolean) = synchronized(lock) {
        muted = value
        current()?.let { applyMute(it, value) }
        Unit
    }

    /** Publishes [resource] with the latest intent applied. A closed slot rejects it, and it is
     * then closed after this lock is released, as [CloseableSlot.install] would. */
    fun install(resource: T): Boolean {
        val accepted = synchronized(lock) {
            slot.tryInstall(resource).also { installed ->
                if (installed) {
                    applyMute(resource, muted)
                    applyAudio(resource, audio)
                }
            }
        }
        if (!accepted) resource.close()
        return accepted
    }

    private fun current(): T? = if (slot.isClosed) null else slot.get()
}
