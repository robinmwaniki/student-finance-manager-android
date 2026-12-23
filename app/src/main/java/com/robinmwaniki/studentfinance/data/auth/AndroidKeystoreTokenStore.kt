package com.robinmwaniki.studentfinance.data.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores only the opaque access token returned by the authenticated API.
 *
 * Call from an IO dispatcher: SharedPreferences.commit() is intentionally used
 * so callers never report a successful save or logout before disk persistence.
 * The token is encrypted with an AES-256-GCM key that never leaves Android
 * Keystore. Raw tokens and ciphertext are never logged.
 */
class AndroidKeystoreTokenStore(context: Context) : AuthTokenStore {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    override fun readAccessToken(): String? = synchronized(lock) {
        val encoded = try {
            preferences.getString(CIPHERTEXT_KEY, null)
        } catch (_: ClassCastException) {
            // A corrupted preference with the wrong stored type must not crash startup.
            clearStoredCiphertextAndKey()
            return null
        } ?: return null
        try {
            val payload = Base64.decode(encoded, Base64.NO_WRAP)
            require(payload.size > GCM_IV_LENGTH_BYTES) { "Invalid encrypted token payload" }
            val iv = payload.copyOfRange(0, GCM_IV_LENGTH_BYTES)
            val ciphertext = payload.copyOfRange(GCM_IV_LENGTH_BYTES, payload.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                getExistingKey(),
                GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
            )
            cipher.doFinal(ciphertext).toString(Charsets.UTF_8).also(::validateToken)
        } catch (_: GeneralSecurityException) {
            // Missing/invalidated keys or modified ciphertext must fail closed.
            clearStoredCiphertextAndKey()
            null
        } catch (_: IllegalArgumentException) {
            clearStoredCiphertextAndKey()
            null
        }
    }

    override fun saveAccessToken(token: String) = synchronized(lock) {
        validateToken(token)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.iv + cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        val persisted = preferences.edit()
            .putString(CIPHERTEXT_KEY, Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .commit()
        check(persisted) { "Unable to persist authentication token securely" }
    }

    override fun clear() = synchronized(lock) {
        clearStoredCiphertextAndKey()
    }

    private fun clearStoredCiphertextAndKey() {
        val persisted = preferences.edit().remove(CIPHERTEXT_KEY).commit()
        check(persisted) { "Unable to clear authentication token from storage" }

        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS)
    }

    private fun getExistingKey(): SecretKey =
        (KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            .getKey(KEY_ALIAS, null) as? SecretKey)
            ?: throw GeneralSecurityException("Authentication encryption key is unavailable.")

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setKeySize(KEY_SIZE_BITS)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private fun validateToken(token: String) {
        require(token.isNotBlank() && token.length <= MAX_TOKEN_LENGTH) {
            "Authentication token is empty or exceeds the supported length"
        }
        require(token == token.trim() && token.none { it.isWhitespace() || it.isISOControl() }) {
            "Authentication token contains invalid characters"
        }
    }

    private companion object {
        const val PREFERENCES_NAME = "secure_auth_state"
        const val CIPHERTEXT_KEY = "encrypted_access_token"
        const val KEY_ALIAS = "student_finance_access_token_v1"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_SIZE_BITS = 256
        const val GCM_IV_LENGTH_BYTES = 12
        const val GCM_TAG_LENGTH_BITS = 128
        const val MAX_TOKEN_LENGTH = 4_096
        val lock = Any()
    }
}
