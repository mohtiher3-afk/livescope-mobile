package com.livescope.app.recorder

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.livescope.app.MainActivity
import com.livescope.app.R
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import javax.inject.Inject
import kotlin.math.max

/**
 * Foreground-only local screen recording service. It is started only after the user has approved
 * Android's MediaProjection consent dialog for this exact session.
 */
@AndroidEntryPoint
class ScreenRecordingService : Service() {
    @Inject lateinit var recordingRepository: RecordingRepository
    @Inject lateinit var recordingSessionState: RecordingSessionState

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var projection: MediaProjection? = null
    private var virtualDisplay: android.hardware.display.VirtualDisplay? = null
    private var mediaRecorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtEpochMs: Long = 0L
    private var microphoneEnabled: Boolean = false
    private var stopping = false

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            completeRecording(systemStopped = true)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_RECORDING -> completeRecording(systemStopped = false)
            ACTION_START_RECORDING -> startRecording(intent)
        }
        return START_NOT_STICKY
    }

    private fun startRecording(intent: Intent) {
        if (projection != null || stopping) return
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
        val resultData = intent.parcelableIntent(EXTRA_RESULT_DATA) ?: run {
            stopSelf()
            return
        }
        microphoneEnabled = intent.getBooleanExtra(EXTRA_INCLUDE_MICROPHONE, false)
        startForegroundCompat(microphoneEnabled)

        val manager = getSystemService(MediaProjectionManager::class.java)
        val newProjection = runCatching { manager.getMediaProjection(resultCode, resultData) }.getOrNull()
            ?: run {
                stopForegroundCompat()
                stopSelf()
                return
            }
        projection = newProjection
        newProjection.registerCallback(projectionCallback, Handler(Looper.getMainLooper()))

        runCatching {
            val (width, height, density) = recordingDimensions()
            val file = createOutputFile()
            val recorder = createRecorder(file, width, height, microphoneEnabled)
            mediaRecorder = recorder
            outputFile = file
            virtualDisplay = newProjection.createVirtualDisplay(
                "LiveScopeScreenRecording",
                width,
                height,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                recorder.surface,
                null,
                null
            )
            startedAtEpochMs = System.currentTimeMillis()
            recorder.start()
            recordingSessionState.setRecording(true)
        }.onFailure {
            completeRecording(systemStopped = false, saveResult = false)
        }
    }

    private fun completeRecording(systemStopped: Boolean, saveResult: Boolean = true) {
        if (stopping) return
        stopping = true
        val recorder = mediaRecorder
        val file = outputFile
        val startedAt = startedAtEpochMs
        mediaRecorder = null
        outputFile = null
        virtualDisplay?.release()
        virtualDisplay = null
        runCatching { recorder?.stop() }
        runCatching { recorder?.reset() }
        runCatching { recorder?.release() }

        val activeProjection = projection
        projection = null
        if (!systemStopped) runCatching { activeProjection?.stop() }

        if (saveResult && file != null && file.exists() && file.length() > 0L && startedAt > 0L) {
            val endAt = System.currentTimeMillis()
            serviceScope.launch {
                recordingRepository.addCompletedRecording(
                    fileUri = file.toURI().toString(),
                    displayName = file.name,
                    createdAtEpochMs = startedAt,
                    durationMs = max(0L, endAt - startedAt),
                    sizeBytes = file.length(),
                    includeMicrophone = microphoneEnabled
                )
            }
        } else if (file != null && file.exists() && file.length() == 0L) {
            file.delete()
        }

        recordingSessionState.setRecording(false)
        stopForegroundCompat()
        stopSelf()
    }

    private fun recordingDimensions(): Triple<Int, Int, Int> {
        val density = resources.configuration.densityDpi
        val metrics = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
        } else {
            val displayMetrics = resources.displayMetrics
            android.graphics.Rect(0, 0, displayMetrics.widthPixels, displayMetrics.heightPixels)
        }
        val width = if (metrics.width() % 2 == 0) metrics.width() else metrics.width() - 1
        val height = if (metrics.height() % 2 == 0) metrics.height() else metrics.height() - 1
        return Triple(max(2, width), max(2, height), density)
    }

    private fun createOutputFile(): File {
        val root = File(getExternalFilesDir(Environment.DIRECTORY_MOVIES), "LiveScope")
        if (!root.exists()) root.mkdirs()
        return File(root, "livescope-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(8)}.mp4")
    }

    @Suppress("DEPRECATION")
    private fun createRecorder(file: File, width: Int, height: Int, withMicrophone: Boolean): MediaRecorder {
        return MediaRecorder().apply {
            if (withMicrophone) setAudioSource(MediaRecorder.AudioSource.MIC)
            setVideoSource(MediaRecorder.VideoSource.SURFACE)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            if (withMicrophone) setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            setVideoEncodingBitRate(12_000_000)
            setVideoFrameRate(60)
            setVideoSize(width, height)
            setOutputFile(file.absolutePath)
            prepare()
        }
    }

    private fun startForegroundCompat(withMicrophone: Boolean) {
        createNotificationChannel()
        val type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or
            if (withMicrophone) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, recordingNotification(), type)
        } else {
            startForeground(NOTIFICATION_ID, recordingNotification())
        }
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) stopForeground(STOP_FOREGROUND_REMOVE)
        else @Suppress("DEPRECATION") stopForeground(true)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.recording_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = getString(R.string.recording_channel_description) }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun recordingNotification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(android.R.drawable.presence_video_online)
        .setContentTitle(getString(R.string.recording_notification_title))
        .setContentText(getString(R.string.recording_notification_text))
        .setOngoing(true)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .setContentIntent(
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        .addAction(
            android.R.drawable.ic_media_pause,
            getString(R.string.stop_recording),
            PendingIntent.getService(
                this,
                1,
                Intent(this, ScreenRecordingService::class.java).setAction(ACTION_STOP_RECORDING),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        .build()

    @Suppress("DEPRECATION")
    private fun Intent.parcelableIntent(key: String): Intent? = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> getParcelableExtra(key, Intent::class.java)
        else -> getParcelableExtra(key)
    }

    companion object {
        const val ACTION_START_RECORDING = "com.livescope.app.recorder.START"
        const val ACTION_STOP_RECORDING = "com.livescope.app.recorder.STOP"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        const val EXTRA_INCLUDE_MICROPHONE = "include_microphone"
        private const val CHANNEL_ID = "screen_recording"
        private const val NOTIFICATION_ID = 4101

        fun startIntent(context: Context, resultCode: Int, data: Intent, includeMicrophone: Boolean): Intent =
            Intent(context, ScreenRecordingService::class.java).apply {
                action = ACTION_START_RECORDING
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
                putExtra(EXTRA_INCLUDE_MICROPHONE, includeMicrophone)
            }

        fun stopIntent(context: Context): Intent = Intent(context, ScreenRecordingService::class.java).apply {
            action = ACTION_STOP_RECORDING
        }
    }
}
