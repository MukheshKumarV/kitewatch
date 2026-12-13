// Keystore-backed encrypted storage for credentials and the Kite session.
// Part of Kitewatch. See ARCHITECTURE.md for how the pieces fit together.
package com.mukheshv.kitewatch.kite

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * SharedPreferences whose values are AES-GCM encrypted with a hardware-backed Android Keystore key.
 * Hand-rolled instead of androidx.security-crypto, which is deprecated.
 */
class SecretStore(context: Context, name: String) {
    private val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    fun get(key: String): String? {
        val stored = prefs.getString(key, null) ?: return null
        return runCatching {
            val bytes = Base64.decode(stored, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, bytes, 0, IV_LEN))
            String(cipher.doFinal(bytes, IV_LEN, bytes.size - IV_LEN))
        }.getOrNull() // Key lost (e.g. restored backup): treat as absent.
    }

    fun put(key: String, value: String?) {
        if (value == null) {
            prefs.edit().remove(key).apply()
            return
        }
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val out = cipher.iv + cipher.doFinal(value.toByteArray())
        prefs.edit().putString(key, Base64.encodeToString(out, Base64.NO_WRAP)).apply()
    }

    private fun secretKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "kitewatch"
        const val TRANSFORM = "AES/GCM/NoPadding"
        const val IV_LEN = 12
    }
}

/** The current Kite login, encrypted at rest. Used on both phone and watch. */
class SessionStore(context: Context) {
    private val store = SecretStore(context, "session")

    fun load(): KiteSession? = store.get(KEY)?.let { runCatching { KiteApi.json.decodeFromString<KiteSession>(it) }.getOrNull() }

    fun save(session: KiteSession?) = store.put(KEY, session?.let { KiteApi.json.encodeToString(KiteSession.serializer(), it) })

    companion object {
        private const val KEY = "session"

        /** Wearable Data Layer path the phone publishes the session on. */
        const val DATA_PATH = "/kite/session"
        const val DATA_KEY = "session"
    }
}
