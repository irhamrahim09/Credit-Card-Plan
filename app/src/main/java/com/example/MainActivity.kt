package com.example

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import java.io.ByteArrayInputStream
import java.io.File

private const val LOCAL_ORIGIN_HOST = "foldcredit.local"
private const val LOCAL_ENTRY_URL = "https://$LOCAL_ORIGIN_HOST/index.html"
private val ObsidianCanvas = Color(0xFF0B0E14)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.parseColor("#0B0E14")),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.parseColor("#0B0E14"))
        )

        setContent {
            FoldCreditHostScreen()
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun FoldCreditHostScreen() {
    val context = LocalContext.current

    val webView = remember {
        WebView(context).apply {
            setBackgroundColor(AndroidColor.parseColor("#0B0E14"))
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                blockNetworkLoads = false
                builtInZoomControls = false
                displayZoomControls = false
                setSupportZoom(false)
            }

            addJavascriptInterface(FoldCreditBridge(context), "FoldCreditAndroid")

            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView,
                    request: WebResourceRequest
                ): WebResourceResponse? {
                    val uri = request.url
                    // Air-gapped security boundary: ONLY serve local assets from https://foldcredit.local
                    if (!uri.scheme.equals("https", ignoreCase = true) ||
                        !uri.host.equals(LOCAL_ORIGIN_HOST, ignoreCase = true)
                    ) {
                        return WebResourceResponse(
                            "text/plain",
                            "utf-8",
                            403,
                            "Blocked by Air-Gapped Policy",
                            emptyMap(),
                            ByteArrayInputStream(ByteArray(0))
                        )
                    }

                    val assetPath = when (val rawPath = uri.path.orEmpty().trimStart('/')) {
                        "", "index.html" -> "index.html"
                        "manifest.json" -> "manifest.json"
                        "sw.js" -> "sw.js"
                        else -> return WebResourceResponse(
                            "text/plain",
                            "utf-8",
                            404,
                            "Not Found",
                            emptyMap(),
                            ByteArrayInputStream(ByteArray(0))
                        )
                    }

                    val mime = when {
                        assetPath.endsWith(".html") -> "text/html"
                        assetPath.endsWith(".json") -> "application/manifest+json"
                        assetPath.endsWith(".js") -> "application/javascript"
                        else -> "application/octet-stream"
                    }

                    return try {
                        val stream = context.assets.open(assetPath)
                        WebResourceResponse(mime, "utf-8", stream)
                    } catch (_: Exception) {
                        WebResourceResponse(
                            "text/plain",
                            "utf-8",
                            404,
                            "Missing Asset",
                            emptyMap(),
                            ByteArrayInputStream(ByteArray(0))
                        )
                    }
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest
                ): Boolean {
                    val uri = request.url
                    if (uri.host.equals(LOCAL_ORIGIN_HOST, ignoreCase = true)) {
                        return false
                    }
                    // Route explicit user-tapped Google Calendar intent externally; never navigate WebView off-origin
                    if (uri.scheme.equals("https", ignoreCase = true) &&
                        uri.host.equals("calendar.google.com", ignoreCase = true)
                    ) {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                        }
                    }
                    return true
                }
            }

            loadUrl(LOCAL_ENTRY_URL)
        }
    }

    BackHandler(enabled = true) {
        webView.evaluateJavascript("typeof handleAndroidBack === 'function' ? handleAndroidBack() : false") { result ->
            if (result != "true") {
                (context as? ComponentActivity)?.finish()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webView.removeJavascriptInterface("FoldCreditAndroid")
            webView.destroy()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianCanvas)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("foldcredit_ledger_host")
    ) {
        AndroidView(
            factory = { webView },
            modifier = Modifier
                .fillMaxSize()
                .testTag("foldcredit_webview")
        )
    }
}

private class FoldCreditBridge(private val context: Context) {

    @JavascriptInterface
    fun copyText(text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(
            ClipData.newPlainText(context.getString(R.string.clipboard_label), text)
        )
    }

    @JavascriptInterface
    fun openExternalUrl(url: String) {
        val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return
        if (parsed.scheme.equals("https", ignoreCase = true) &&
            parsed.host.equals("calendar.google.com", ignoreCase = true)
        ) {
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW, parsed).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
    }

    @JavascriptInterface
    fun shareFile(filename: String, mimeType: String, content: String) {
        val safeName = filename.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val safeMime = when (mimeType) {
            "text/calendar", "text/html" -> mimeType
            else -> "text/plain"
        }
        runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, safeName)
            outFile.writeText(content, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = safeMime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(
                shareIntent,
                context.getString(R.string.share_calendar_title)
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }
}
