package com.livescope.app.recorder

import org.junit.Assert.assertEquals
import org.junit.Test

class TelegramUploadDestinationPolicyTest {
    @Test
    fun `uses the pinned destination even after the current setting changes`() {
        assertEquals(
            "-100111",
            resolveTelegramDestination(pinnedChatId = "-100111", currentChatId = "-100222")
        )
    }

    @Test
    fun `uses the current destination for a legacy record without a stored destination`() {
        assertEquals(
            "@new_destination",
            resolveTelegramDestination(pinnedChatId = null, currentChatId = "@new_destination")
        )
    }

    @Test
    fun `trims a pinned destination before it is used`() {
        assertEquals(
            "@fixed_destination",
            resolveTelegramDestination(pinnedChatId = "  @fixed_destination  ", currentChatId = "@other_destination")
        )
    }
}
