package com.callagent.host.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * One encrypted pairing. The default store holds the active pairing that the
 * whole app uses; each inactive mesh node keeps its own store under another
 * preferences name. All stores share one process lock so a node switch moves
 * sessions between them atomically with respect to readers and refreshes.
 */
/** What a store holds: a session, nothing, or a session that cannot be read right now. */
sealed class SessionRead {
    data class Present(override val session: HostSession) : SessionRead()
    object Absent : SessionRead()
    /**
     * The store holds an encrypted session that Keystore could not open just
     * now (busy after boot, key not visible). Nothing was deleted: a later
     * read can still succeed, so callers must not treat this as "not paired"
     * and must not write over it.
     */
    data class Unreadable(val reason: String) : SessionRead()

    open val session: HostSession? get() = null
}

class SessionStore @JvmOverloads constructor(context: Context, private val prefsName: String = ACTIVE_PREFS) {
    private val app = context.applicationContext ?: context
    private val preferences = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    fun read(): HostSession? = readState().session

    fun readState(): SessionRead = synchronized(processLock) { readStateLocked() }

    private fun readLocked(): HostSession? = readStateLocked().session

    private fun readStateLocked(): SessionRead {
        val ivText = preferences.getString(KEY_IV, null)
        val ciphertextText = preferences.getString(KEY_CIPHERTEXT, null)
        if (ivText == null || ciphertextText == null) {
            decryptedSessions.remove(prefsName)
            return SessionRead.Absent
        }
        // UI rendering and authenticated signaling share this store. Repeating
        // a Keystore operation for every read serializes both behind Binder.
        // Compare both persisted values on every read so refresh, clear, node
        // switches and external preference changes immediately invalidate it.
        decryptedSessions[prefsName]?.takeIf {
            it.iv == ivText && it.ciphertext == ciphertextText
        }?.let { return SessionRead.Present(it.session) }
        val alias = preferences.getString(KEY_ALIAS, null) ?: LEGACY_ALIAS
        var failure: ReadFailure? = null
        for (pause in TRANSIENT_RETRY_PAUSES_MS) {
            failure = try {
                val session = decrypt(alias, ivText, ciphertextText)
                remember(ivText, ciphertextText, session)
                unreadableLogged.remove(prefsName)
                return SessionRead.Present(session)
            } catch (error: Exception) {
                classify(error)
            }
            if (failure.corrupt || pause < 0) break
            Thread.sleep(pause)
        }
        val reason = failure!!.reason
        decryptedSessions.remove(prefsName)
        if (failure.corrupt) {
            // The ciphertext itself is damaged: it can never be opened again. It
            // is moved aside, not destroyed, so the cause can still be examined.
            quarantineLocked(ivText, ciphertextText, alias, reason)
            return SessionRead.Absent
        }
        logUnreadable(reason)
        return SessionRead.Unreadable(reason)
    }

    private fun decrypt(alias: String, ivText: String, ciphertextText: String): HostSession {
        val iv = try { Base64.decode(ivText, Base64.NO_WRAP) } catch (error: IllegalArgumentException) { throw CorruptSession("iv", error) }
        val sealed = try { Base64.decode(ciphertextText, Base64.NO_WRAP) } catch (error: IllegalArgumentException) { throw CorruptSession("ciphertext", error) }
        val key = existingKey(alias) ?: throw KeyNotVisible(alias)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        val clear = cipher.doFinal(sealed)
        return try { decode(JSONObject(String(clear, Charsets.UTF_8))) } catch (error: Exception) { throw CorruptSession("json", error) }
    }

    private fun quarantineLocked(iv: String, ciphertext: String, alias: String, reason: String) {
        val moved = preferences.edit()
            .remove(KEY_IV).remove(KEY_CIPHERTEXT).remove(KEY_ALIAS)
            .putString(KEY_QUARANTINE_IV, iv)
            .putString(KEY_QUARANTINE_CIPHERTEXT, ciphertext)
            .putString(KEY_QUARANTINE_ALIAS, alias)
            .putString(KEY_QUARANTINE_REASON, reason)
            .putLong(KEY_QUARANTINE_AT, System.currentTimeMillis())
            .commit()
        HostRunLog.add("SESSION", "store=$prefsName damaged ($reason), moved aside${if (moved) "" else " FAILED"}")
    }

    private fun logUnreadable(reason: String) {
        val now = android.os.SystemClock.elapsedRealtime()
        val last = unreadableLogged[prefsName]
        if (last != null && now - last < UNREADABLE_LOG_INTERVAL_MS) return
        unreadableLogged[prefsName] = now
        HostRunLog.add("SESSION", "store=$prefsName unreadable ($reason), kept for retry")
    }

    /** Why the last damaged session of this store was moved aside, if one was. */
    fun quarantineReason(): String? = synchronized(processLock) { preferences.getString(KEY_QUARANTINE_REASON, null) }

    fun writeIfCurrent(expected: HostSession?, replacement: HostSession): Boolean = synchronized(processLock) {
        val state = readStateLocked()
        // An unreadable session is still there: never pair over it as if empty.
        if (state is SessionRead.Unreadable) return@synchronized false
        val current = state.session
        val stillExpected = if (expected == null) current == null else
            current != null && current.sameSessionInstance(expected) && current.refreshToken == expected.refreshToken
        if (!stillExpected) return@synchronized false
        writeLocked(replacement)
        true
    }

    fun updateTokens(
        expected: HostSession,
        access: String,
        accessExpiry: String,
        refresh: String,
        refreshExpiry: String
    ): HostSession? = synchronized(processLock) {
        val current = readLocked() ?: return@synchronized null
        if (!current.sameSessionInstance(expected)) return@synchronized null
        if (current.refreshToken != expected.refreshToken) return@synchronized current
        val updated = current.copy(
            accessToken = access,
            accessExpiresAt = accessExpiry,
            refreshToken = refresh,
            refreshExpiresAt = refreshExpiry,
            pendingRefreshKey = null
        )
        writeLocked(updated)
        updated
    }

    /** Persist a retry key before refresh so process death and transport loss
     * reuse the same key with the still-current refresh token. */
    fun beginRefresh(expected: HostSession): HostSession? = synchronized(processLock) {
        val current = readLocked() ?: return@synchronized null
        if (!current.sameSessionInstance(expected) || current.refreshToken != expected.refreshToken) {
            return@synchronized null
        }
        if (current.pendingRefreshKey != null) return@synchronized current
        val pending = current.copy(pendingRefreshKey = UUID.randomUUID().toString())
        writeLocked(pending)
        pending
    }

    fun clearIfCurrent(expected: HostSession): Boolean = synchronized(processLock) {
        val current = readLocked() ?: return@synchronized false
        if (!current.sameSessionInstance(expected)) return@synchronized false
        clearLocked()
        true
    }

    /** Unconditional write for a store the caller owns exclusively (inactive mesh nodes). */
    internal fun replace(session: HostSession) = synchronized(processLock) { writeLocked(session) }

    internal fun clear() = synchronized(processLock) { clearLocked() }

    private fun writeLocked(session: HostSession) {
        val json = encode(session)
        val (alias, key) = writeKey(app)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val ciphertext = cipher.doFinal(json.toString().toByteArray(Charsets.UTF_8))
        val ivText = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val ciphertextText = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        val saved = preferences.edit()
            .putString(KEY_IV, ivText)
            .putString(KEY_CIPHERTEXT, ciphertextText)
            .putString(KEY_ALIAS, alias)
            .commit()
        if (!saved) throw java.io.IOException("Could not store the encrypted session")
        remember(ivText, ciphertextText, session)
    }

    private fun clearLocked() {
        decryptedSessions.remove(prefsName)
        if (!preferences.edit().clear().commit()) {
            throw java.io.IOException("Could not clear the encrypted session")
        }
    }

    private fun remember(iv: String, ciphertext: String, session: HostSession) {
        decryptedSessions[prefsName] = CachedSession(iv, ciphertext, session)
        while (decryptedSessions.size > 16) {
            decryptedSessions.remove(decryptedSessions.keys.first())
        }
    }

    companion object {
        const val ACTIVE_PREFS = "host-session"
        /** Inactive mesh nodes keep their sessions under this prefix (see HostNodes). */
        const val NODE_PREFS_PREFIX = "host-node-"

        /** The plaintext form of a session, as stored encrypted and as carried by a full backup. */
        internal fun encode(session: HostSession): JSONObject = JSONObject()
            .put("session_instance_id", session.sessionInstanceId)
            .put("api_base_url", session.apiBaseUrl)
            .put("owner_id", session.ownerId)
            .put("device_id", session.deviceId)
            .put("role", session.role)
            .put("access_token", session.accessToken)
            .put("access_expires_at", session.accessExpiresAt)
            .put("refresh_token", session.refreshToken)
            .put("refresh_expires_at", session.refreshExpiresAt)
            .apply {
                session.pendingRefreshKey?.let { put("pending_refresh_key", it) }
                session.profileId?.let { put("profile_id", it) }
                session.profileDatabase?.let { put("profile_database", it) }
                if (session.nodeScope.isNotEmpty()) put("node_scope", session.nodeScope)
            }

        internal fun decode(json: JSONObject): HostSession = HostSession(
            sessionInstanceId = json.getString("session_instance_id"),
            apiBaseUrl = json.getString("api_base_url"),
            ownerId = json.getString("owner_id"),
            deviceId = json.getString("device_id"),
            role = json.getString("role"),
            accessToken = json.getString("access_token"),
            accessExpiresAt = json.getString("access_expires_at"),
            refreshToken = json.getString("refresh_token"),
            refreshExpiresAt = json.getString("refresh_expires_at"),
            pendingRefreshKey = json.optString("pending_refresh_key").takeIf { it.isNotBlank() && it != "null" },
            profileId = json.optString("profile_id").takeIf { it.isNotBlank() && it != "null" },
            profileDatabase = json.optString("profile_database").takeIf { it.isNotBlank() && it != "null" },
            nodeScope = json.optString("node_scope", "")
        )
        private val processLock = Any()
        private data class CachedSession(val iv: String, val ciphertext: String, val session: HostSession)
        // Process memory only; all access is covered by processLock.
        private val decryptedSessions = linkedMapOf<String, CachedSession>()
        private val unreadableLogged = hashMapOf<String, Long>()

        private const val KEY_IV = "iv"
        private const val KEY_CIPHERTEXT = "ciphertext"
        /** The Keystore alias that sealed this store; absent means [LEGACY_ALIAS]. */
        private const val KEY_ALIAS = "key_alias"
        private const val KEY_QUARANTINE_IV = "quarantine_iv"
        private const val KEY_QUARANTINE_CIPHERTEXT = "quarantine_ciphertext"
        private const val KEY_QUARANTINE_ALIAS = "quarantine_key_alias"
        private const val KEY_QUARANTINE_REASON = "quarantine_reason"
        private const val KEY_QUARANTINE_AT = "quarantine_at"
        internal const val LEGACY_ALIAS = "gsm2sip-host-session-v1"
        /** Not host-*: the alias pointer names a key of this install and is never backed up. */
        private const val KEY_POINTER_PREFS = "session-keystore"
        private const val KEY_POINTER = "write_alias"
        /** Pauses between attempts at a transient Keystore failure; -1 ends. */
        private val TRANSIENT_RETRY_PAUSES_MS = longArrayOf(100L, 300L, -1L)
        private const val UNREADABLE_LOG_INTERVAL_MS = 60_000L

        private class CorruptSession(part: String, cause: Throwable) : Exception("corrupt $part", cause)
        private class KeyNotVisible(alias: String) : Exception("key $alias not visible")
        private data class ReadFailure(val corrupt: Boolean, val reason: String)

        /**
         * Damaged data (tag mismatch, bad encoding, bad JSON, a permanently
         * invalidated key) can never be read; everything else from Keystore
         * (busy, binder, a key not visible right now) may pass on a later read.
         */
        private fun classify(error: Throwable): ReadFailure {
            val chain = generateSequence(error) { it.cause }.take(8).toList()
            val reason = chain.joinToString(" <- ") { it.javaClass.simpleName }.take(160)
            val corrupt = chain.any {
                it is CorruptSession || it is javax.crypto.AEADBadTagException ||
                    it is android.security.keystore.KeyPermanentlyInvalidatedException
            }
            return ReadFailure(corrupt, reason)
        }

        private fun keyStore(): KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

        private fun existingKey(alias: String): SecretKey? = keyStore().getKey(alias, null) as? SecretKey

        /**
         * The key new writes use. A key that is not there is never generated
         * again under the same alias: that would make every session sealed by
         * the old key unreadable for good if the old key was only out of sight.
         * A fresh alias is used instead, and each store remembers its own.
         */
        private fun writeKey(context: Context): Pair<String, SecretKey> {
            val pointer = context.getSharedPreferences(KEY_POINTER_PREFS, Context.MODE_PRIVATE)
            val current = pointer.getString(KEY_POINTER, null) ?: LEGACY_ALIAS
            existingKey(current)?.let { return current to it }
            val alias = if (current == LEGACY_ALIAS && pointer.getString(KEY_POINTER, null) == null && !anySealed(context))
                LEGACY_ALIAS else "gsm2sip-host-session-" + UUID.randomUUID().toString().take(12)
            if (alias != LEGACY_ALIAS) HostRunLog.add("SESSION", "key $current not visible; new writes use $alias")
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            generator.init(
                KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            val key = generator.generateKey()
            if (!pointer.edit().putString(KEY_POINTER, alias).commit()) throw java.io.IOException("Could not store the session key alias")
            return alias to key
        }

        /** Whether any session store on disk holds sealed data. */
        private fun anySealed(context: Context): Boolean =
            java.io.File(context.applicationInfo.dataDir, "shared_prefs").listFiles().orEmpty()
                .map { it.name.removeSuffix(".xml") }
                .filter { it == ACTIVE_PREFS || it.startsWith(NODE_PREFS_PREFIX) }
                .any { context.getSharedPreferences(it, Context.MODE_PRIVATE).getString(KEY_CIPHERTEXT, null) != null }

        /** Drops decrypted sessions, as a new process starts without them. */
        internal fun forgetDecryptedForTest() = synchronized(processLock) { decryptedSessions.clear(); unreadableLogged.clear() }

        /** Run [block] while no store can read or write; used for node switches. */
        internal fun <T> exclusive(block: () -> T): T = synchronized(processLock, block)
    }
}

class ClientPreferences(context: Context) {
    private val preferences = context.getSharedPreferences("host-settings", Context.MODE_PRIVATE)
    var apiBaseUrl: String
        get() = preferences.getString("api_base_url", "") ?: ""
        set(value) { preferences.edit().putString("api_base_url", value.trim().trimEnd('/')).apply() }
}
