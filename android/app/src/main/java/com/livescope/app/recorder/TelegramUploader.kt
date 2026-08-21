package com.livescope.app.recorder

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

sealed interface TelegramUploadResult {
    data class Success(val messageId: Long?) : TelegramUploadResult
    data class RetriableFailure(val message: String) : TelegramUploadResult
    data class PermanentFailure(val message: String) : TelegramUploadResult
}

@Serializable
private data class TelegramResponse(
    val ok: Boolean,
    val result: TelegramMessage? = null,
    val description: String? = null,
    @SerialName("error_code") val errorCode: Int? = null
)

@Serializable
private data class TelegramMessage(
    @SerialName("message_id") val messageId: Long? = null
)

/** Minimal Bot API client: uploads only user-created local recordings to a user-specified chat. */
@Singleton
class TelegramUploader @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .build()
    private val json = Json { ignoreUnknownKeys = true }

    fun upload(
        config: TelegramConfig,
        recordingUri: String,
        displayName: String,
        createdAtEpochMs: Long
    ): TelegramUploadResult {
        val file = resolveFile(recordingUri)
            ?: return TelegramUploadResult.PermanentFailure("The local recording file is no longer available.")
        if (!file.exists() || file.length() == 0L) {
            return TelegramUploadResult.PermanentFailure("The local recording file is empty or unavailable.")
        }

        val requestBody = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("chat_id", config.chatId)
            .addFormDataPart(
                "caption",
                "LiveScope local screen recording · ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(createdAtEpochMs))}"
            )
            .addFormDataPart(
                "document",
                displayName,
                file.asRequestBody("video/mp4".toMediaType())
            )
            .build()
        val escapedToken = URLEncoder.encode(config.botToken, StandardCharsets.UTF_8.name())
        val request = Request.Builder()
            .url("https://api.telegram.org/bot$escapedToken/sendDocument")
            .post(requestBody)
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                val payload = response.body?.string().orEmpty()
                val parsed = runCatching { json.decodeFromString(TelegramResponse.serializer(), payload) }.getOrNull()
                classifyTelegramResponse(
                    httpCode = response.code,
                    apiOk = parsed?.ok == true,
                    messageId = parsed?.result?.messageId,
                    description = parsed?.description
                )
            }
        } catch (_: IOException) {
            TelegramUploadResult.RetriableFailure("Network error while uploading. The app will retry when connected.")
        }
    }

    private fun resolveFile(uriString: String): File? = runCatching {
        val uri = Uri.parse(uriString)
        when (uri.scheme) {
            "file" -> File(requireNotNull(uri.path))
            "content" -> {
                val source = context.contentResolver.openInputStream(uri) ?: return null
                val copy = File(context.cacheDir, "telegram-upload-${System.currentTimeMillis()}.mp4")
                source.use { input -> copy.outputStream().use { input.copyTo(it) } }
                copy
            }
            else -> null
        }
    }.getOrNull()
}

internal fun classifyTelegramResponse(
    httpCode: Int,
    apiOk: Boolean,
    messageId: Long?,
    description: String?
): TelegramUploadResult = when {
    httpCode in 200..299 && apiOk -> TelegramUploadResult.Success(messageId)
    httpCode == 429 || httpCode >= 500 -> TelegramUploadResult.RetriableFailure(
        description ?: "Telegram is temporarily unavailable."
    )
    else -> TelegramUploadResult.PermanentFailure(
        description ?: "Telegram rejected the upload request."
    )
}
