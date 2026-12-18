package com.robinmwaniki.studentfinance.data.auth

/**
 * Minimal storage boundary for opaque API credentials.
 *
 * Implementations must protect tokens at rest and must never log or expose them
 * through UI state, analytics, crash reports, or local finance records.
 */
interface AuthTokenStore {
    fun readAccessToken(): String?
    fun saveAccessToken(token: String)
    fun clear()
}
