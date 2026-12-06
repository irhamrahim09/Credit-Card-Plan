package com.example

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import java.io.ByteArrayInputStream
import java.io.File

private const val LOCAL_ORIGIN_HOST = "appassets.androidplatform.net"
private const val LOCAL_ENTRY_URL = "https://$LOCAL_ORIGIN_HOST/assets/index.html"
private const val DARK_CANVAS_HEX = "#0B0E14"
private const val LIGHT_CANVAS_HEX = "#F4F7FB"
private val ObsidianCanvas = Color(0xFF0B0E14)
private val BrightLightCanvas = Color(0xFFF4F7FB)

class MainActivity : ComponentActivity() {

    private var activeWebView: WebView? = null
    private val systemDarkState = mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            WebView.setWebContentsDebuggingEnabled(true)
        }
        val initialDark = isNightMode(resources.configuration)
        systemDarkState.value = initialDark
        applyAdaptiveSystemBars(initialDark)

        setContent {
            val isDark by systemDarkState
            FoldCreditHostScreen(
                isSystemDark = isDark,
                onWebViewCreated = { wv -> activeWebView = wv },
                onWebViewDisposed = { activeWebView = null }
            )
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val nowDark = isNightMode(newConfig)
        if (systemDarkState.value != nowDark) {
            systemDarkState.value = nowDark
            applyAdaptiveSystemBars(nowDark)
            WidgetSummaryStore.refreshAllWidgets(applicationContext)
        }
    }

    override fun onResume() {
        super.onResume()
        activeWebView?.let { wv ->
            wv.resumeTimers()
            wv.onResume()
        }
    }

    override fun onPause() {
        activeWebView?.let { wv ->
            wv.onPause()
            wv.pauseTimers()
        }
        super.onPause()
    }

    override fun onStop() {
        activeWebView?.let { wv ->
            wv.onPause()
            wv.pauseTimers()
        }
        super.onStop()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN) {
            activeWebView?.clearCache(false)
        }
    }

    private fun isNightMode(config: Configuration): Boolean {
        return (config.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }

    private fun applyAdaptiveSystemBars(isDark: Boolean) {
        if (isDark) {
            val darkInt = AndroidColor.parseColor(DARK_CANVAS_HEX)
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.dark(darkInt),
                navigationBarStyle = SystemBarStyle.dark(darkInt)
            )
        } else {
            val lightInt = AndroidColor.parseColor(LIGHT_CANVAS_HEX)
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.light(lightInt, lightInt),
                navigationBarStyle = SystemBarStyle.light(lightInt, lightInt)
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun FoldCreditHostScreen(
    isSystemDark: Boolean,
    onWebViewCreated: (WebView) -> Unit,
    onWebViewDisposed: () -> Unit
) {
    val context = LocalContext.current
    val initialDark = remember { isSystemDark }

    val webView = remember {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            isFocusable = true
            isFocusableInTouchMode = true
            setBackgroundColor(
                AndroidColor.parseColor(if (initialDark) DARK_CANVAS_HEX else LIGHT_CANVAS_HEX)
            )
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                cacheMode = WebSettings.LOAD_NO_CACHE
                builtInZoomControls = false
                displayZoomControls = false
                setSupportZoom(false)
                useWideViewPort = true
                loadWithOverviewMode = true
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    safeBrowsingEnabled = false
                }
            }

            addJavascriptInterface(FoldCreditBridge(context.applicationContext), "FoldCreditAndroid")
            webChromeClient = WebChromeClient()

            webViewClient = object : WebViewClient() {
                override fun onRenderProcessGone(view: WebView?, detail: android.webkit.RenderProcessGoneDetail?): Boolean {
                    return true
                }

                override fun onPageFinished(view: WebView, url: String?) {
                    super.onPageFinished(view, url)
                    val darkFlag = (context.resources.configuration.uiMode and
                        Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
                    view.evaluateJavascript(
                        "if (window.applySystemTheme) window.applySystemTheme($darkFlag);",
                        null
                    )
                }

                override fun shouldInterceptRequest(
                    view: WebView,
                    request: WebResourceRequest
                ): WebResourceResponse {
                    val uri = request.url
                    // Air-gapped boundary: never return null (no outbound network calls allowed)
                    if (!uri.scheme.equals("https", ignoreCase = true) ||
                        !uri.host.equals(LOCAL_ORIGIN_HOST, ignoreCase = true)
                    ) {
                        return emptyResponse(403, "Blocked by Air-Gapped Policy")
                    }

                    val normalizedPath = uri.path.orEmpty().trimStart('/').removePrefix("assets/")
                    if (normalizedPath == "favicon.ico") {
                        return emptyResponse(204, "No Content")
                    }

                    val assetPath = when (normalizedPath) {
                        "", "index.html" -> "index.html"
                        "manifest.json" -> "manifest.json"
                        "sw.js" -> "sw.js"
                        else -> return emptyResponse(404, "Not Found")
                    }

                    val mime = when {
                        assetPath.endsWith(".html") -> "text/html"
                        assetPath.endsWith(".json") -> "application/manifest+json"
                        assetPath.endsWith(".js") -> "application/javascript"
                        else -> "application/octet-stream"
                    }

                    return try {
                        val stream = context.assets.open(assetPath)
                        WebResourceResponse(
                            mime,
                            "utf-8",
                            200,
                            "OK",
                            mapOf("Cache-Control" to "no-store"),
                            stream
                        )
                    } catch (_: Exception) {
                        emptyResponse(404, "Missing Asset")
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
                    // Route explicit user-tapped Google Calendar link externally; never navigate off-origin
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

    LaunchedEffect(isSystemDark) {
        webView.setBackgroundColor(
            AndroidColor.parseColor(if (isSystemDark) DARK_CANVAS_HEX else LIGHT_CANVAS_HEX)
        )
        webView.evaluateJavascript(
            "if (window.applySystemTheme) window.applySystemTheme($isSystemDark);",
            null
        )
    }

    BackHandler(enabled = true) {
        webView.evaluateJavascript("typeof handleAndroidBack === 'function' ? handleAndroidBack() : false") { result ->
            if (result != "true") {
                (context as? ComponentActivity)?.finish()
            }
        }
    }

    DisposableEffect(webView) {
        onWebViewCreated(webView)
        onDispose {
            onWebViewDisposed()
            webView.onPause()
            webView.pauseTimers()
            webView.removeJavascriptInterface("FoldCreditAndroid")
            webView.clearHistory()
            webView.clearCache(true)
            webView.destroy()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isSystemDark) ObsidianCanvas else BrightLightCanvas)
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

private fun emptyResponse(statusCode: Int, reason: String): WebResourceResponse {
    return WebResourceResponse(
        "text/plain",
        "utf-8",
        statusCode,
        reason,
        emptyMap(),
        ByteArrayInputStream(ByteArray(0))
    )
}

private class FoldCreditBridge(private val appContext: Context) {

    @JavascriptInterface
    fun syncWidgetSummary(
        utilPct: Double,
        capPct: Double,
        payoffNeeded: String,
        cutoffText: String,
        headlineText: String,
        subText: String,
        profileName: String,
        isOverCap: Boolean,
        isLocked: Boolean
    ) {
        WidgetSummaryStore.saveAndRefresh(
            appContext,
            WidgetSummary(
                utilPct = utilPct.toFloat().coerceIn(0f, 999f),
                capPct = capPct.toFloat().coerceIn(1f, 100f),
                payoffNeeded = payoffNeeded.take(24),
                cutoffText = cutoffText.take(48),
                headlineText = headlineText.take(96),
                subText = subText.take(96),
                profileName = profileName.take(32),
                isOverCap = isOverCap,
                isLocked = isLocked
            )
        )
    }

    @JavascriptInterface
    fun copyText(text: String) {
        val clipboard = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(
            ClipData.newPlainText(appContext.getString(R.string.clipboard_label), text)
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
                appContext.startActivity(intent)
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
            val exportDir = File(appContext.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, safeName)
            outFile.writeText(content, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                outFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = safeMime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(
                shareIntent,
                appContext.getString(R.string.share_calendar_title)
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(chooser)
        }
    }
}
