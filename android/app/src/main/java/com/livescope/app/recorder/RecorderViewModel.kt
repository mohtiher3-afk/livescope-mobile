package com.livescope.app.recorder

import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.livescope.app.data.local.RecordingEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

private fun combineUiState(
    recordings: List<RecordingEntity>,
    isRecording: Boolean,
    configured: Boolean,
    message: String?,
    tab: RecorderTab,
    playing: String?
): RecorderUiState = RecorderUiState(
    recordings = recordings,
    isRecording = isRecording,
    telegramConfigured = configured,
    configurationMessage = message,
    selectedTab = tab,
    playingRecordingId = playing
)

@Singleton
class RecordingSessionState @Inject constructor() {
    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording

    fun setRecording(recording: Boolean) {
        _isRecording.value = recording
    }
}

enum class RecorderTab { Record, Playback }

data class RecorderUiState(
    val recordings: List<RecordingEntity> = emptyList(),
    val isRecording: Boolean = false,
    val telegramConfigured: Boolean = false,
    val configurationMessage: String? = null,
    val selectedTab: RecorderTab = RecorderTab.Record,
    val playingRecordingId: String? = null
)

@HiltViewModel
class RecorderViewModel @Inject constructor(
    private val recordingRepository: RecordingRepository,
    sessionState: RecordingSessionState
) : ViewModel() {
    private val telegramConfigured = MutableStateFlow(recordingRepository.isTelegramConfigured())
    private val configurationMessage = MutableStateFlow<String?>(null)

    private val selectedTab = MutableStateFlow(RecorderTab.Record)
    private val playingRecordingId = MutableStateFlow<String?>(null)

    val uiState: StateFlow<RecorderUiState> = combine(
        recordingRepository.observeRecordings(),
        sessionState.isRecording,
        telegramConfigured,
        configurationMessage,
        selectedTab,
        playingRecordingId
    ) { params: Array<Any?> ->
        @Suppress("UNCHECKED_CAST")
        combineUiState(
            params[0] as List<RecordingEntity>,
            params[1] as Boolean,
            params[2] as Boolean,
            params[3] as String?,
            params[4] as RecorderTab,
            params[5] as String?
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecorderUiState())

    fun saveTelegramConfig(botToken: String, chatId: String) = viewModelScope.launch {
        runCatching { recordingRepository.saveTelegramConfig(botToken, chatId) }
            .onSuccess {
                telegramConfigured.value = true
                configurationMessage.value = "Telegram backup is configured securely on this device."
            }
            .onFailure { configurationMessage.value = it.message ?: "Check the Telegram setup values." }
    }

    fun removeTelegramConfig() = viewModelScope.launch {
        recordingRepository.clearTelegramConfig()
        telegramConfigured.value = false
        configurationMessage.value = "Telegram backup configuration was removed from this device."
    }

    fun retryUpload(recordingId: String) = viewModelScope.launch {
        recordingRepository.enqueueUpload(recordingId)
        configurationMessage.value = "Upload queued. It will start when the device is connected."
    }

    fun selectTab(tab: RecorderTab) { selectedTab.value = tab }
    fun playRecording(id: String) { playingRecordingId.value = id }
    fun stopPlayback() { playingRecordingId.value = null }
    fun deleteRecording(id: String) = viewModelScope.launch {
        recordingRepository.deleteRecording(id)
        if (playingRecordingId.value == id) playingRecordingId.value = null
    }

    fun clearMessage() {
        configurationMessage.value = null
    }
}
