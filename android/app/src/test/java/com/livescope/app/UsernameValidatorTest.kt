package com.livescope.app

import com.livescope.app.util.UsernameValidation
import com.livescope.app.util.normalizeUsername
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UsernameValidatorTest {
    @Test fun `normalizes leading at sign and case`() {
        val result = normalizeUsername(" @Creator.Name ")
        assertEquals("@creator.name", (result as UsernameValidation.Valid).normalized)
    }

    @Test fun `rejects unsafe characters`() {
        assertTrue(normalizeUsername("bad/name") is UsernameValidation.Invalid)
    }

    @Test fun `rejects usernames over platform-safe length`() {
        assertTrue(normalizeUsername("a".repeat(25)) is UsernameValidation.Invalid)
    }
}
