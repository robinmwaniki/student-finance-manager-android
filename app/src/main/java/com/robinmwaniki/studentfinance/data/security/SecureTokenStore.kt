package com.robinmwaniki.studentfinance.data.security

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
 * Stores an API bearer token encrypted with an AES-256 key held by Android
 * Keystore. Only authenticated ciphertext and its GCM IV are written to app
 * private preferences; the token is never stored as a preference value.
 *
 * The API/session layer must call [clear] on logout or revocation.
 */
class SecureTokenStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    fun save(token: String) = synchronized(lock) {
        require(token.isNotBlank()) { "Token must not be blank." }
        require(token.length <= MAX_TOKEN_LENGTH) { "Token is too long." }

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        val editor = preferences.edit()
            .putString(KEY_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString(KEY_CIPHERTEXT, Base64.encodeToString(encrypted, Base64.NO_WRAP))

        check(editor.commit()) { "Unable to persist encrypted session token." }
    }

    /** Returns null when absent or when stored data fails authentication/decryption. */
    fun read(): String? = synchronized(lock) {
        val ivValue = preferences.getString(KEY_IV, null) ?: return@synchronized null
        val ciphertextValue = preferences.getString(KEY_CIPHERTEXT, null)
            ?: return@synchronized discardInvalidToken()

        try {
            val iv = Base64.decode(ivValue, Base64.NO_WRAP)
            val ciphertext = Base64.decode(ciphertextValue, Base64.NO_WRAP)
            require(iv.size == GCM_IV_LENGTH_BYTES) { "Invalid token IV." }

            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                getExistingKey(),
                GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
            )
            cipher.doFinal(ciphertext).toString(Charsets.UTF_8).takeIf { it.isNotBlank() }
        } catch (_: GeneralSecurityException) {
            discardInvalidToken()
        } catch (_: IllegalArgumentException) {
            discardInvalidToken()
        } catch (_: ClassCastException) {
            discardInvalidToken()
        }
    }

    /** Removes encrypted token material and its Keystore key on logout/revocation. */
    fun clear() = synchronized(lock) {
        check(preferences.edit().remove(KEY_IV).remove(KEY_CIPHERTEXT).commit()) {
            "Unable to clear stored session token."
        }
        val keyStore = loadKeyStore()
        if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS)
    }

    private fun discardInvalidToken(): String? {
        preferences.edit().remove(KEY_IV).remove(KEY_CIPHERTEXT).commit()
        val keyStore = loadKeyStore()
        if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS)
        return null
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = loadKeyStore()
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

    private fun getExistingKey(): SecretKey =
        (loadKeyStore().getKey(KEY_ALIAS, null) as? SecretKey)
            ?: throw GeneralSecurityException("Session encryption key is unavailable.")

    private fun loadKeyStore(): KeyStore =
        KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "student-finance-api-token-v1"
        const val PREFERENCES_NAME = "secure_session"
        const val KEY_IV = "token_iv"
        const val KEY_CIPHERTEXT = "token_ciphertext"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_SIZE_BITS = 256
        const val GCM_TAG_LENGTH_BITS = 128
        const val GCM_IV_LENGTH_BYTES = 12
        const val MAX_TOKEN_LENGTH = 4_096
        val lock = Any()
    }
}
