package com.livescope.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceError
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.ScreenShare
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

private fun liveUrlFor(username: String): String {
    val cleanUsername = username
        .trim()
        .removePrefix("@")
        .filter { it.isLetterOrDigit() || it == '_' || it == '.' }
    return "https://www.tiktok.com/@$cleanUsername/live"
}

private fun openInTikTokOrBrowser(context: Context, url: String) {
    val uri = Uri.parse(url)
    val packageNames = listOf(
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill"
    )
    val appIntent = packageNames
        .asSequence()
        .map { packageName -> Intent(Intent.ACTION_VIEW, uri).setPackage(packageName) }
        .firstOrNull { intent -> intent.resolveActivity(context.packageManager) != null }

    context.startActivity(appIntent ?: Intent(Intent.ACTION_VIEW, uri))
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TikTokLiveWebViewScreen(
    username: String,
    onBack: () -> Unit,
    onRequestScreenCapture: (includeMicrophone: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val liveUrl = remember(username) { liveUrlFor(username) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var progress by remember { mutableStateOf(0) }
    var includeMicrophone by rememberSaveable { mutableStateOf(false) }
    var recordingDisclosure by rememberSaveable { mutableStateOf(false) }

    BackHandler {
        val currentWebView = webView
        if (currentWebView?.canGoBack() == true) {
            currentWebView.goBack()
        } else {
            onBack()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.apply {
                stopLoading()
                loadUrl("about:blank")
                clearHistory()
                removeAllViews()
                destroy()
            }
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = "TikTok LIVE · @$username",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        val currentWebView = webView
                        if (currentWebView?.canGoBack() == true) {
                            currentWebView.goBack()
                        } else {
                            onBack()
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { openInTikTokOrBrowser(context, liveUrl) }) {
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open in TikTok"
                        )
                    }
                    IconButton(onClick = { recordingDisclosure = true }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ScreenShare,
                            contentDescription = "Record this LIVE"
                        )
                    }
                    IconButton(onClick = {
                        webView?.reload()
                        isLoading = true
                    }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh live page")
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color.Black)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize().background(Color.White),
                factory = {
                    WebView(context).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            loadWithOverviewMode = true
                            useWideViewPort = true
                            mediaPlaybackRequiresUserGesture = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            safeBrowsingEnabled = true
                            setSupportZoom(false)
                            layoutAlgorithm = android.webkit.WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                                forceDark = android.webkit.WebSettings.FORCE_DARK_ON
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                return request.url.scheme != "https"
                            }

                            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                                isLoading = true
                                super.onPageStarted(view, url, favicon)
                            }

                            override fun onPageFinished(view: WebView, url: String?) {
                                isLoading = false
                                progress = 100
                                super.onPageFinished(view, url)
                            }

                            override fun onReceivedError(
                                view: WebView,
                                request: WebResourceRequest,
                                error: WebResourceError
                            ) {
                                if (request.isForMainFrame) isLoading = false
                                super.onReceivedError(view, request, error)
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView, newProgress: Int) {
                                progress = newProgress
                                if (newProgress == 100) isLoading = false
                                super.onProgressChanged(view, newProgress)
                            }

                            override fun onPermissionRequest(request: android.webkit.PermissionRequest) {
                                request.deny()
                            }
                        }
                        loadUrl(liveUrl)
                        webView = this
                    }
                },
                update = { currentWebView ->
                    if (currentWebView.url == null) currentWebView.loadUrl(liveUrl)
                }
            )

            if (isLoading) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .align(Alignment.TopCenter),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }

    if (recordingDisclosure) {
        RecordingDisclosureDialog(
            includeMicrophone = includeMicrophone,
            onDismiss = { recordingDisclosure = false },
            onContinue = {
                recordingDisclosure = false
                onRequestScreenCapture(includeMicrophone)
            }
        )
    }
}

@Composable
private fun RecordingDisclosureDialog(
    includeMicrophone: Boolean,
    onDismiss: () -> Unit,
    onContinue: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.WarningAmber, contentDescription = null) },
        title = { Text("Record this LIVE") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("LiveScope will capture the TikTok LIVE screen you are watching. Recording starts only after you approve Android's system prompt.")
                Text(
                    if (includeMicrophone) "Microphone audio is included in this recording."
                    else "Video only — microphone audio is not selected."
                )
                Text("The recording is saved on this device in Movies/LiveScope and appears in the app's Playback tab.")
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
