package com.robinmwaniki.studentfinance.data.auth

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyStore

@RunWith(AndroidJUnit4::class)
class AndroidKeystoreTokenStoreTest {
    private lateinit var context: Context
    private lateinit var store: AndroidKeystoreTokenStore

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        store = AndroidKeystoreTokenStore(context)
        store.clear()
    }

    @After
    fun tearDown() {
        store.clear()
    }

    @Test
    fun tokenRoundTripsWithoutPersistingPlaintext() {
        val token = "opaque.access-token_123"

        store.saveAccessToken(token)

        assertEquals(token, store.readAccessToken())
        val persisted = preferences().getString(CIPHERTEXT_KEY, null)
        assertNotEquals(token, persisted)
        assertFalse(persisted.isNullOrBlank())
    }

    @Test
    fun clearRemovesCiphertextAndKeystoreKey() {
        store.saveAccessToken("opaque.access-token_123")

        store.clear()

        assertNull(store.readAccessToken())
        assertNull(preferences().getString(CIPHERTEXT_KEY, null))
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        assertFalse(keyStore.containsAlias(KEY_ALIAS))
    }

    @Test
    fun malformedCiphertextFailsClosedAndIsRemoved() {
        preferences().edit().putString(CIPHERTEXT_KEY, "not-valid-base64!").commit()

        assertNull(store.readAccessToken())

        assertNull(preferences().getString(CIPHERTEXT_KEY, null))
    }

    @Test
    fun rejectsBlankWhitespaceAndOversizedTokens() {
        assertThrows(IllegalArgumentException::class.java) { store.saveAccessToken("  ") }
        assertThrows(IllegalArgumentException::class.java) { store.saveAccessToken("token with spaces") }
        assertThrows(IllegalArgumentException::class.java) {
            store.saveAccessToken("x".repeat(MAX_TOKEN_LENGTH + 1))
        }
    }

    private fun preferences() =
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    private companion object {
        const val PREFERENCES_NAME = "secure_auth_state"
        const val CIPHERTEXT_KEY = "encrypted_access_token"
        const val KEY_ALIAS = "student_finance_access_token_v1"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val MAX_TOKEN_LENGTH = 4_096
    }
}
