package com.livescope.app.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import timber.log.Timber

/**
 * Reserved for non-network local maintenance such as pruning expired UI metadata. It intentionally
 * does not poll social platforms. Server-side scheduled checks, backoff, and provider quotas stay
 * on the backend where they can be governed centrally.
 */
class NotificationMaintenanceWorker(appContext: Context, parameters: WorkerParameters) : CoroutineWorker(appContext, parameters) {
    override suspend fun doWork(): Result {
        Timber.d("Notification maintenance completed")
        return Result.success()
    }
}
