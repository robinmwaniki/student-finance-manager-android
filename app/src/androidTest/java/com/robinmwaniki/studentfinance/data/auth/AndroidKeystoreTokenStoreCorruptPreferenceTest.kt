package com.robinmwaniki.studentfinance.data.auth

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyStore

@RunWith(AndroidJUnit4::class)
class AndroidKeystoreTokenStoreCorruptPreferenceTest {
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
    fun wrongPreferenceValueTypeFailsClosedInsteadOfCrashing() {
        store.saveAccessToken("opaque.access-token_123")
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(CIPHERTEXT_KEY, true)
            .commit()

        assertNull(store.readAccessToken())
        assertFalse(
            KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
                .containsAlias(KEY_ALIAS)
        )
    }

    private companion object {
        const val PREFERENCES_NAME = "secure_auth_state"
        const val CIPHERTEXT_KEY = "encrypted_access_token"
        const val KEY_ALIAS = "student_finance_access_token_v1"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
    }
}
