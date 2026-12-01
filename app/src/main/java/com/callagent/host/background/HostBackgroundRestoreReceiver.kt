package com.callagent.host.background

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.callagent.host.data.SessionRead
import com.callagent.host.data.SessionStore

class HostBackgroundRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val app = context.applicationContext
        if (!HostBackgroundRuntime.restoreAllowed(app)) return
        val pending = goAsync()
        Thread({
            try { restore(app) } finally { pending.finish() }
        }, "HostRestore").start()
    }

    private fun restore(app: Context) {
        // Right after boot Keystore can be busy for a while; a pairing it cannot
        // open yet is still there, so wait a bounded time instead of giving up.
        var state = runCatching { SessionStore(app).readState() }.getOrElse { SessionRead.Unreadable(it.javaClass.simpleName) }
        var waited = 0L
        while (state is SessionRead.Unreadable && waited < BOOT_KEYSTORE_WAIT_MS) {
            Thread.sleep(BOOT_KEYSTORE_PAUSE_MS)
            waited += BOOT_KEYSTORE_PAUSE_MS
            state = runCatching { SessionStore(app).readState() }.getOrElse { SessionRead.Unreadable(it.javaClass.simpleName) }
        }
        val session = state.session
        if (session == null || session.role != "client") return
        try {
            val start = Intent(app, HostBackgroundService::class.java).setAction(HostBackgroundService.ACTION_START)
            if (Build.VERSION.SDK_INT >= 26) app.startForegroundService(start) else app.startService(start)
        } catch (_: RuntimeException) {
            RuntimeState.update(app, connection = "Stopped", issue = "Android blocked background restart. Open the app to resume; battery exemption may help.")
        }
    }

    private companion object {
        /** A broadcast's goAsync() allows about 10 s; stay well inside it. */
        const val BOOT_KEYSTORE_WAIT_MS = 6_000L
        const val BOOT_KEYSTORE_PAUSE_MS = 1_000L
    }
}
