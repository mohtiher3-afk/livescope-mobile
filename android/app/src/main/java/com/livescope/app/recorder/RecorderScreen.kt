package com.livescope.app.recorder

import android.content.Intent
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ScreenShare
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.livescope.app.data.local.RecordingEntity

@Composable
fun RecorderScreen(
    onRequestScreenCapture: (includeMicrophone: Boolean) -> Unit,
    viewModel: RecorderViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var includeMicrophone by rememberSaveable { mutableStateOf(false) }
    var botToken by rememberSaveable { mutableStateOf("") }
    var chatId by rememberSaveable { mutableStateOf("") }
    var showSetup by rememberSaveable { mutableStateOf(!state.telegramConfigured) }
    var showRecordingDisclosure by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp)) {
                Text("Screen recorder", style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Record only what you are allowed to capture. Each session needs Android approval.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            RecorderHero(
                isRecording = state.isRecording,
                includeMicrophone = includeMicrophone,
                onMicrophoneChange = { includeMicrophone = it },
                onStart = { showRecordingDisclosure = true },
                onStop = { context.startService(ScreenRecordingService.stopIntent(context)) }
            )
        }
        item { PrivacyNotice() }
        item {
            TelegramSetupSurface(
                configured = state.telegramConfigured,
                expanded = showSetup,
                botToken = botToken,
                chatId = chatId,
                message = state.configurationMessage,
                onToggle = { showSetup = !showSetup },
                onTokenChange = { botToken = it },
                onChatIdChange = { chatId = it },
                onSave = {
                    viewModel.saveTelegramConfig(botToken, chatId)
                    botToken = ""
                    chatId = ""
                    showSetup = false
                },
                onClear = viewModel::removeTelegramConfig
            )
        }
        item {
            Text(
                "Local recordings",
                modifier = Modifier.padding(horizontal = 20.dp),
                style = MaterialTheme.typography.titleLarge
            )
        }
        if (state.recordings.isEmpty()) {
            item { EmptyRecordingState() }
        } else {
            items(state.recordings, key = { it.id }) { item ->
                RecordingItem(item = item, onRetry = { viewModel.retryUpload(item.id) })
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }

    if (showRecordingDisclosure) {
        RecordingDisclosureDialog(
            includeMicrophone = includeMicrophone,
            telegramConfigured = state.telegramConfigured,
            onDismiss = { showRecordingDisclosure = false },
            onContinue = {
                showRecordingDisclosure = false
                onRequestScreenCapture(includeMicrophone)
            }
        )
    }
}

@Composable
private fun RecorderHero(
    isRecording: Boolean,
    includeMicrophone: Boolean,
    onMicrophoneChange: (Boolean) -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit
) {
    val container = if (isRecording) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
    val onContainer = if (isRecording) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = MaterialTheme.shapes.extraLarge,
        color = container,
        contentColor = onContainer
    ) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(52.dp)
                ) {
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (isRecording) Icons.Default.StopCircle else Icons.AutoMirrored.Filled.ScreenShare,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                            tint = if (isRecording) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
                Spacer(Modifier.size(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (isRecording) "Recording is active" else "Ready for a local recording",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        if (isRecording) "A persistent notification and Android indicator remain visible until you stop."
                        else "Android will ask what screen or app you want to share before recording starts.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = onContainer.copy(alpha = 0.8f)
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (includeMicrophone) Icons.Default.Mic else Icons.Default.MicOff, null)
                Spacer(Modifier.size(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Include microphone audio", style = MaterialTheme.typography.titleMedium)
                    Text("Optional. Internal app audio and DRM-protected content are not promised.", style = MaterialTheme.typography.bodySmall, color = onContainer.copy(alpha = 0.76f))
                }
                Switch(checked = includeMicrophone, onCheckedChange = onMicrophoneChange, enabled = !isRecording)
            }
            Button(
                onClick = if (isRecording) onStop else onStart,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = MaterialTheme.shapes.large,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    contentColor = if (isRecording) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(if (isRecording) Icons.Default.StopCircle else Icons.AutoMirrored.Filled.ScreenShare, null)
                Spacer(Modifier.size(10.dp))
                Text(if (isRecording) "STOP & QUEUE BACKUP" else "REVIEW & REQUEST RECORDING", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun RecordingDisclosureDialog(
    includeMicrophone: Boolean,
    telegramConfigured: Boolean,
    onDismiss: () -> Unit,
    onContinue: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.WarningAmber, contentDescription = null) },
        title = { Text("Before you record") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("LiveScope will ask Android to let you choose the screen or app to capture. Recording starts only after you approve Android's system prompt.")
                Text(
                    if (includeMicrophone) "Microphone audio is selected. Android will request microphone permission if it is not already granted."
                    else "Microphone audio is not selected for this recording."
                )
                Text(
                    if (telegramConfigured) "The recording is saved on this device first and may then be uploaded to the Telegram destination you configured."
                    else "The recording is saved on this device. It is not uploaded unless you later configure Telegram backup."
                )
                Text("Record only content you have permission to capture and share.", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL") }
        },
        confirmButton = {
            Button(onClick = onContinue) { Text("CONTINUE TO ANDROID APPROVAL") }
        }
    )
}

@Composable
private fun PrivacyNotice() {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Lock, null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.size(12.dp))
            Text(
                "The app does not start hidden recordings. You approve every session, and every recording is saved locally before any optional Telegram upload.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun TelegramSetupSurface(
    configured: Boolean,
    expanded: Boolean,
    botToken: String,
    chatId: String,
    message: String?,
    onToggle: () -> Unit,
    onTokenChange: (String) -> Unit,
    onChatIdChange: (String) -> Unit,
    onSave: () -> Unit,
    onClear: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.size(40.dp)) {
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.Send, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Telegram automatic backup", style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (configured) "Configured securely on this device." else "Configure your own bot and destination before automatic uploads can start.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onToggle) { Icon(Icons.Default.Settings, "Open Telegram setup") }
            }
            if (expanded) {
                OutlinedTextField(
                    value = botToken,
                    onValueChange = onTokenChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Bot token") },
                    placeholder = { Text("123456:ABC-DEF...") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    supportingText = { Text("Stored encrypted with Android Keystore. Never share this token with others.") }
                )
                OutlinedTextField(
                    value = chatId,
                    onValueChange = onChatIdChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Chat ID or channel @username") },
                    placeholder = { Text("-100… or @your_channel") },
                    singleLine = true,
                    supportingText = { Text("For a channel, add your bot and give it permission to post.") }
                )
                Button(
                    onClick = onSave,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = botToken.isNotBlank() && chatId.isNotBlank(),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(Icons.Default.Lock, null)
                    Spacer(Modifier.size(8.dp))
                    Text("SAVE ENCRYPTED BACKUP SETTINGS")
                }
            }
            if (configured) {
                OutlinedButton(onClick = onClear, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
                    Text("REMOVE TELEGRAM CONFIGURATION")
                }
            }
            message?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun EmptyRecordingState() {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.CloudUpload, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.size(12.dp))
            Column {
                Text("No recordings yet", style = MaterialTheme.typography.titleMedium)
                Text("Finished recordings will appear here and upload automatically when Telegram backup is configured.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun RecordingItem(item: RecordingEntity, onRetry: () -> Unit) {
    val context = LocalContext.current
    val statusColor = when (item.uploadState) {
        UploadState.UPLOADED -> MaterialTheme.colorScheme.tertiaryContainer
        UploadState.FAILED -> MaterialTheme.colorScheme.errorContainer
        UploadState.UPLOADING, UploadState.QUEUED -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val onStatusColor = when (item.uploadState) {
        UploadState.UPLOADED -> MaterialTheme.colorScheme.onTertiaryContainer
        UploadState.FAILED -> MaterialTheme.colorScheme.onErrorContainer
        UploadState.UPLOADING, UploadState.QUEUED -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = statusColor, modifier = Modifier.size(42.dp)) {
                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                    Icon(
                        when (item.uploadState) {
                            UploadState.UPLOADED -> Icons.Default.CloudUpload
                            UploadState.FAILED -> Icons.Default.WarningAmber
                            else -> Icons.AutoMirrored.Filled.Send
                        },
                        null,
                        tint = onStatusColor
                    )
                }
            }
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(
                    "${Formatter.formatFileSize(context, item.sizeBytes)} · ${formatDuration(item.durationMs)} · ${if (item.includeMicrophone) "Mic" else "Video only"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    uploadLabel(item.uploadState, item.errorMessage),
                    style = MaterialTheme.typography.labelMedium,
                    color = onStatusColor
                )
            }
            if (item.uploadState == UploadState.FAILED || item.uploadState == UploadState.LOCAL) {
                IconButton(onClick = onRetry) { Icon(Icons.Default.Refresh, "Retry upload") }
            }
        }
    }
}

private fun uploadLabel(state: String, error: String?): String = when (state) {
    UploadState.UPLOADED -> "Uploaded to Telegram"
    UploadState.UPLOADING -> "Uploading securely…"
    UploadState.QUEUED -> error ?: "Queued for upload"
    UploadState.FAILED -> error ?: "Upload failed"
    else -> error ?: "Saved locally"
}

private fun formatDuration(durationMs: Long): String {
    val seconds = durationMs / 1_000
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
