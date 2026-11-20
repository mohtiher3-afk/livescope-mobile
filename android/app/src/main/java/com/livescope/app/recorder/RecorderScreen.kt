package com.livescope.app.recorder

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ScreenShare
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.livescope.app.R
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.livescope.app.data.local.RecordingEntity
import java.io.File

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

    val playingRecording = remember(state.playingRecordingId, state.recordings) {
        state.recordings.firstOrNull { it.id == state.playingRecordingId }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = state.selectedTab.ordinal,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Tab(
                selected = state.selectedTab == RecorderTab.Record,
                onClick = { viewModel.selectTab(RecorderTab.Record) },
                text = { Text("تسجيل جديد (Record)") }
            )
            Tab(
                selected = state.selectedTab == RecorderTab.Playback,
                onClick = { viewModel.selectTab(RecorderTab.Playback) },
                text = { Text("المسجلات (${state.recordings.size})") }
            )
        }

        when (state.selectedTab) {
            RecorderTab.Record -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp)) {
                            Text("مسجل الشاشة الداخلي", style = MaterialTheme.typography.headlineLarge)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "تسجيل فوري بجودة عالية للأحداث والبثوث بدون مغادرة التطبيق.",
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
                    item { Spacer(Modifier.height(20.dp)) }
                }
            }
            RecorderTab.Playback -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)) {
                            Text("التسجيلات المحفوظة", style = MaterialTheme.typography.headlineMedium)
                            Text(
                                "شاهد جميع تسجيلات البث مباشرة من داخل التطبيق.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (state.recordings.isEmpty()) {
                        item { EmptyRecordingState() }
                    } else {
                        items(state.recordings, key = { it.id }) { item ->
                            RecordingItem(
                                item = item,
                                onPlay = { viewModel.playRecording(item.id) },
                                onRetry = { viewModel.retryUpload(item.id) },
                                onDelete = { viewModel.deleteRecording(item.id) }
                            )
                        }
                    }
                    item { Spacer(Modifier.height(20.dp)) }
                }
            }
        }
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

    if (playingRecording != null) {
        LocalVideoPlayerDialog(
            recording = playingRecording,
            onDismiss = { viewModel.stopPlayback() }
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
                    Box(contentAlignment = Alignment.Center) {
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
                        if (isRecording) "التسجيل قيد التشغيل حاليًا" else "جاهز لبدء التسجيل الداخلي",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        if (isRecording) "يمكنك إيقاف التسجيل في أي وقت من هنا أو من شريط الإشعارات."
                        else "سيطلب النظام موافقتك لبدء تسجيل الشاشة بجودة عالية.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = onContainer.copy(alpha = 0.8f)
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (includeMicrophone) Icons.Default.Mic else Icons.Default.MicOff, null)
                Spacer(Modifier.size(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("تضمين صوت الميكروفون", style = MaterialTheme.typography.titleMedium)
                    Text("سجل تعليقك الصوتي بجانب صوت البث.", style = MaterialTheme.typography.bodySmall, color = onContainer.copy(alpha = 0.76f))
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
                Text(if (isRecording) "إيقاف التسجيل وحفظ الفيديو" else "بدء تسجيل البث", style = MaterialTheme.typography.labelLarge)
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
        title = { Text("بدء تسجيل الشاشة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("سيقوم التطبيق بالتقاط شاشة البث وحفظها بجودة MP4 على هاتفك محليًا.")
                Text(
                    if (includeMicrophone) "تم تفعيل تسجيل الميكروفون."
                    else "تسجيل الفيديو بدون ميكروفون."
                )
                Text(
                    if (telegramConfigured) "سيتم حفظ الفيديو محليًا ثم نسخه احتياطيًا إلى تيليجرام تلقائيًا."
                    else "سيتم حفظ الفيديو على الجهاز فقط في مجلد Movies/LiveScope."
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
        confirmButton = {
            Button(onClick = onContinue) { Text("موافق والبدء") }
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
                "تسجيل داخلي آمن: يتم تخزين الفيديوهات مباشرة على جهازك دون أي طرف ثالث.",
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
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.Send, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("النسخ الاحتياطي إلى تيليجرام", style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (configured) "مُهيأ ومشفر على هذا الجهاز." else "إرسال التسجيلات تلقائيًا لقناتك أو بوتك الخاص.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onToggle) { Icon(Icons.Default.Settings, "إعدادات تيليجرام") }
            }
            if (expanded) {
                OutlinedTextField(
                    value = botToken,
                    onValueChange = onTokenChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("رمز البوت (Bot token)") },
                    placeholder = { Text("123456:ABC-DEF...") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    supportingText = { Text("يُحفظ مشفرًا عبر Android Keystore.") }
                )
                OutlinedTextField(
                    value = chatId,
                    onValueChange = onChatIdChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("معرّف المحادثة أو القناة (Chat ID)") },
                    placeholder = { Text("-100… أو @channel") },
                    singleLine = true
                )
                Button(
                    onClick = onSave,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = botToken.isNotBlank() && chatId.isNotBlank(),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(Icons.Default.Lock, null)
                    Spacer(Modifier.size(8.dp))
                    Text("حفظ إعدادات تيليجرام")
                }
            }
            if (configured) {
                OutlinedButton(onClick = onClear, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
                    Text("حذف إعدادات تيليجرام")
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
                Text("لا توجد تسجيلات حتى الآن", style = MaterialTheme.typography.titleMedium)
                Text("عندما تبدأ بتسجيل أي بث مباشر، ستظهر جميع الفيديوهات هنا لتشغيلها.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun RecordingItem(
    item: RecordingEntity,
    onPlay: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onPlay,
                modifier = Modifier
                    .size(46.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
            ) {
                Icon(
                    Icons.Default.PlayArrow,
                    contentDescription = "تشغيل التسجيل",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(
                    "${Formatter.formatFileSize(context, item.sizeBytes)} · ${formatDuration(item.durationMs)} · ${if (item.includeMicrophone) "ميكروفون + فيديو" else "فيديو فقط"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    uploadLabel(item.uploadState, item.errorMessage),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (item.uploadState == UploadState.FAILED || item.uploadState == UploadState.LOCAL) {
                IconButton(onClick = onRetry) { Icon(Icons.Default.Refresh, "إعادة المحاولة") }
            }
            IconButton(onClick = onDelete) { Icon(Icons.Default.DeleteOutline, contentDescription = stringResource(R.string.delete_recording)) }
        }
    }
}

@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocalVideoPlayerDialog(
    recording: RecordingEntity,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val videoUri = remember(recording.fileUri) { Uri.parse(recording.fileUri) }

    val player = remember(videoUri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(videoUri))
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(player) {
        onDispose { player.release() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = { Text(recording.displayName, maxLines = 1) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "إغلاق")
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = Color.Black,
                        titleContentColor = Color.White,
                        navigationIconContentColor = Color.White
                    )
                )
            },
            containerColor = Color.Black
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            this.player = player
                            useController = true
                            setShowNextButton(false)
                            setShowPreviousButton(false)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().aspectRatio(9f / 16f)
                )
            }
        }
    }
}

private fun uploadLabel(state: String, error: String?): String = when (state) {
    UploadState.UPLOADED -> "تم الرفع إلى تيليجرام"
    UploadState.UPLOADING -> "جارٍ الرفع..."
    UploadState.QUEUED -> error ?: "في قائمة الانتظار"
    UploadState.FAILED -> error ?: "فشل الرفع"
    else -> error ?: "محفوظ محليًا على الجهاز"
}

private fun formatDuration(durationMs: Long): String {
    val seconds = durationMs / 1_000
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
