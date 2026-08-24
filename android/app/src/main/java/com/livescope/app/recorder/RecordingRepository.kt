package com.livescope.app.recorder

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.livescope.app.data.local.RecordingDao
import com.livescope.app.data.local.RecordingEntity
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

object UploadState {
    const val LOCAL = "LOCAL"
    const val QUEUED = "QUEUED"
    const val UPLOADING = "UPLOADING"
    const val UPLOADED = "UPLOADED"
    const val FAILED = "FAILED"
}

@Singleton
class RecordingRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val recordingDao: RecordingDao,
    private val telegramUploader: TelegramUploader,
    private val telegramConfigStore: SecureTelegramConfigStore
) {
    fun observeRecordings(): Flow<List<RecordingEntity>> = recordingDao.observeAll()
    fun isTelegramConfigured(): Boolean = telegramConfigStore.isConfigured()

    fun saveTelegramConfig(botToken: String, chatId: String) = telegramConfigStore.save(botToken, chatId)
    fun clearTelegramConfig() = telegramConfigStore.clear()

    suspend fun addCompletedRecording(
        fileUri: String,
        displayName: String,
        createdAtEpochMs: Long,
        durationMs: Long,
        sizeBytes: Long,
        includeMicrophone: Boolean
    ) {
        val id = UUID.randomUUID().toString()
        val config = telegramConfigStore.getConfig()
        val initialState = if (config != null) UploadState.QUEUED else UploadState.LOCAL
        val error = if (initialState == UploadState.LOCAL) "Configure Telegram backup to upload automatically." else null
        recordingDao.upsert(
            RecordingEntity(
                id = id,
                fileUri = fileUri,
                displayName = displayName,
                createdAtEpochMs = createdAtEpochMs,
                durationMs = durationMs,
                sizeBytes = sizeBytes,
                includeMicrophone = includeMicrophone,
                uploadState = initialState,
                telegramChatId = config?.chatId,
                errorMessage = error
            )
        )
        if (initialState == UploadState.QUEUED) enqueueUpload(id)
    }

    fun enqueueUpload(recordingId: String) {
        val request = androidx.work.OneTimeWorkRequestBuilder<TelegramUploadWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .setInputData(workDataOf(TelegramUploadWorker.KEY_RECORDING_ID to recordingId))
            .addTag(UPLOAD_TAG)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "$UPLOAD_WORK_PREFIX$recordingId",
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    suspend fun uploadFromWorker(recordingId: String): UploadWorkerResult {
        val recording = recordingDao.get(recordingId)
            ?: return UploadWorkerResult.PermanentFailure
        val currentConfig = telegramConfigStore.getConfig()
        if (currentConfig == null) {
            recordingDao.updateUploadState(recordingId, UploadState.FAILED, errorMessage = "Telegram backup is not configured.")
            return UploadWorkerResult.PermanentFailure
        }
        val destinationChatId = resolveTelegramDestination(recording.telegramChatId, currentConfig.chatId)
        if (recording.telegramChatId != destinationChatId) {
            recordingDao.updateTelegramChatId(recordingId, destinationChatId)
        }
        val uploadConfig = currentConfig.copy(chatId = destinationChatId)

        recordingDao.updateUploadState(recordingId, UploadState.UPLOADING, errorMessage = null)
        return when (val result = telegramUploader.upload(uploadConfig, recording.fileUri, recording.displayName, recording.createdAtEpochMs)) {
            is TelegramUploadResult.Success -> {
                recordingDao.updateUploadState(recordingId, UploadState.UPLOADED, result.messageId, null)
                UploadWorkerResult.Success
            }
            is TelegramUploadResult.RetriableFailure -> {
                recordingDao.updateUploadState(recordingId, UploadState.QUEUED, errorMessage = result.message)
                UploadWorkerResult.Retry
            }
            is TelegramUploadResult.PermanentFailure -> {
                recordingDao.updateUploadState(recordingId, UploadState.FAILED, errorMessage = result.message)
                UploadWorkerResult.PermanentFailure
            }
        }
    }

    suspend fun deleteRecording(id: String) = recordingDao.delete(id)

    companion object {
        const val UPLOAD_TAG = "telegram_recording_upload"
        const val UPLOAD_WORK_PREFIX = "telegram-upload-"
    }
}

internal fun resolveTelegramDestination(pinnedChatId: String?, currentChatId: String): String =
    pinnedChatId?.trim()?.takeIf { it.isNotEmpty() } ?: currentChatId.trim()

sealed interface UploadWorkerResult {
    data object Success : UploadWorkerResult
    data object Retry : UploadWorkerResult
    data object PermanentFailure : UploadWorkerResult
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface RecordingWorkerEntryPoint {
    fun recordingRepository(): RecordingRepository
}

class TelegramUploadWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val recordingId = inputData.getString(KEY_RECORDING_ID) ?: return Result.failure()
        val repository = EntryPointAccessors.fromApplication(
            applicationContext,
            RecordingWorkerEntryPoint::class.java
        ).recordingRepository()
        return when (repository.uploadFromWorker(recordingId)) {
            UploadWorkerResult.Success -> Result.success()
            UploadWorkerResult.Retry -> Result.retry()
            UploadWorkerResult.PermanentFailure -> Result.failure()
        }
    }

    companion object {
        const val KEY_RECORDING_ID = "recording_id"
    }
}
