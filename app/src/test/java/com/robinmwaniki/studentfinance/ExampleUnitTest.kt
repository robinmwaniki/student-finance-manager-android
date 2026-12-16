package com.robinmwaniki.studentfinance

import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun debugApplicationIdIncludesExpectedSuffix() {
        // The debug build type deliberately appends ".debug" in app/build.gradle.kts.
        assertEquals("com.robinmwaniki.studentfinance.debug", BuildConfig.APPLICATION_ID)
    }
}
