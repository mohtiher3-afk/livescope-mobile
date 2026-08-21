package com.livescope.app.recorder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TelegramUploadClassifierTest {
    @Test
    fun `successful bot response exposes telegram message id`() {
        val result = classifyTelegramResponse(
            httpCode = 200,
            apiOk = true,
            messageId = 314L,
            description = null
        )

        assertEquals(TelegramUploadResult.Success(314L), result)
    }

    @Test
    fun `rate limit is retriable`() {
        val result = classifyTelegramResponse(
            httpCode = 429,
            apiOk = false,
            messageId = null,
            description = "Too Many Requests"
        )

        assertEquals(TelegramUploadResult.RetriableFailure("Too Many Requests"), result)
    }

    @Test
    fun `server error is retriable`() {
        val result = classifyTelegramResponse(
            httpCode = 502,
            apiOk = false,
            messageId = null,
            description = null
        )

        assertTrue(result is TelegramUploadResult.RetriableFailure)
    }

    @Test
    fun `invalid chat is a permanent failure`() {
        val result = classifyTelegramResponse(
            httpCode = 400,
            apiOk = false,
            messageId = null,
            description = "Bad Request: chat not found"
        )

        assertEquals(
            TelegramUploadResult.PermanentFailure("Bad Request: chat not found"),
            result
        )
    }
}
