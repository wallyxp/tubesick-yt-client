package com.wally.musesicktube.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

private const val YOUTUBE_LOGIN_URL =
    "https://accounts.google.com/ServiceLogin?service=youtube&uilel=3&passive=true&continue=https%3A%2F%2Fwww.youtube.com%2F%3Fapp%3Ddesktop"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeLoginDialog(
    onLoginSuccess: (cookie: String) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    var isLoading by remember { mutableStateOf(true) }
    var isRecoveringConnection by remember { mutableStateOf(false) }
    var hasCompleted by remember { mutableStateOf(false) }
    var latestDetectedCookie by remember { mutableStateOf<String?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var lastUrl by remember { mutableStateOf<String?>(null) }

    fun getCombinedYouTubeCookie(): String? {
        val cm = CookieManager.getInstance()
        val domains = listOf(
            "https://www.google.com",
            "https://accounts.google.com",
            "https://accounts.youtube.com",
            "https://m.youtube.com",
            "https://www.youtube.com",
            "https://music.youtube.com"
        )
        val cookieMap = LinkedHashMap<String, String>()
        domains.forEach { domain ->
            cm.getCookie(domain).orEmpty().split(";").forEach { part ->
                val trimmed = part.trim()
                val eq = trimmed.indexOf('=')
                if (eq > 0) {
                    val k = trimmed.substring(0, eq).trim()
                    val v = trimmed.substring(eq + 1).trim()
                    if (k.isNotEmpty() && v.isNotEmpty()) cookieMap[k] = v
                }
            }
        }
        return if (cookieMap.isEmpty()) null else cookieMap.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    fun hasValidAuthCookie(cookieStr: String?): Boolean {
        if (cookieStr.isNullOrBlank()) return false
        val hasSapisid = cookieStr.contains("SAPISID=") ||
            cookieStr.contains("__Secure-3PAPISID=") ||
            cookieStr.contains("__Secure-1PAPISID=")
        val hasSid = cookieStr.contains("SID=") ||
            cookieStr.contains("__Secure-1PSID=") ||
            cookieStr.contains("__Secure-3PSID=")
        return hasSapisid && hasSid
    }

    fun hasValidYouTubeDomainCookie(): Boolean {
        val cm = CookieManager.getInstance()
        return hasValidAuthCookie(cm.getCookie("https://www.youtube.com")) ||
            hasValidAuthCookie(cm.getCookie("https://music.youtube.com")) ||
            hasValidAuthCookie(cm.getCookie("https://accounts.youtube.com"))
    }

    fun tryCompleteIfAuthenticated(url: String? = lastUrl, forceIfCookiePresent: Boolean = false): Boolean {
        if (hasCompleted) return true
        val combined = getCombinedYouTubeCookie()
        if (hasValidAuthCookie(combined)) {
            latestDetectedCookie = combined
            val hasYtCookie = hasValidYouTubeDomainCookie()
            val isOnYouTubeLanding = url != null && (
                (url.contains("youtube.com") && !url.contains("accounts.google.com")) ||
                    url.contains("accounts.youtube.com/accounts/SetSID") ||
                    url.contains("myaccount.google.com")
                )
            if (forceIfCookiePresent || (hasYtCookie && isOnYouTubeLanding)) {
                hasCompleted = true
                CookieManager.getInstance().flush()
                onLoginSuccess(combined!!)
                return true
            }
        }
        return false
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && !hasCompleted) {
                if (!tryCompleteIfAuthenticated(forceIfCookiePresent = false) && isRecoveringConnection) {
                    webViewRef?.let { wv ->
                        val target = lastUrl ?: YOUTUBE_LOGIN_URL
                        if (target.contains("music.youtube.com")) {
                            wv.loadUrl("https://www.youtube.com/")
                        } else {
                            wv.reload()
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0E0E0E))
                    .border(0.8.dp, Color.White.copy(alpha = 0.22f), RectangleShape)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = Color.White,
                        modifier = Modifier
                            .size(28.dp)
                            .clickable(onClick = onDismiss)
                            .padding(2.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "sign in with youtube",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Light,
                            color = Color.White
                        )
                        Text(
                            text = if (isRecoveringConnection) "completing google verification..." else "sync playlists & subscriptions with tubesick",
                            fontSize = 11.5.sp,
                            color = MetroColors.SubtleText
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Reload",
                        tint = Color.White,
                        modifier = Modifier
                            .size(26.dp)
                            .clickable {
                                if (!tryCompleteIfAuthenticated(forceIfCookiePresent = true)) {
                                    isRecoveringConnection = false
                                    webViewRef?.reload()
                                }
                            }
                            .padding(2.dp)
                    )
                    if (latestDetectedCookie != null && !hasCompleted) {
                        Text(
                            text = "done",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier
                                .background(accent, RectangleShape)
                                .clickable {
                                    hasCompleted = true
                                    CookieManager.getInstance().flush()
                                    onLoginSuccess(latestDetectedCookie!!)
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            if (isLoading || isRecoveringConnection) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = accent
                )
            }

            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        WebView(context).apply {
                            webViewRef = this
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            val cm = CookieManager.getInstance()
                            cm.setAcceptCookie(true)
                            cm.setAcceptThirdPartyCookies(this, true)

                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                setSupportZoom(true)
                                builtInZoomControls = true
                                displayZoomControls = false
                                val defaultUa = userAgentString ?: ""
                                userAgentString = defaultUa
                                    .replace("; wv", "")
                                    .replace("Version/4.0 ", "")
                                    .ifBlank {
                                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                                    }
                            }

                            webViewClient = object : WebViewClient() {
                                private val mainHandler = Handler(Looper.getMainLooper())

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    super.onPageStarted(view, url, favicon)
                                    if (!url.isNullOrBlank() && url != "about:blank") lastUrl = url
                                    isLoading = true
                                    if (tryCompleteIfAuthenticated(url, forceIfCookiePresent = false)) {
                                        view?.stopLoading()
                                    }
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    isLoading = false
                                    if (url != "about:blank") isRecoveringConnection = false
                                    tryCompleteIfAuthenticated(url, forceIfCookiePresent = false)
                                }

                                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                    super.doUpdateVisitedHistory(view, url, isReload)
                                    if (!url.isNullOrBlank() && url != "about:blank") lastUrl = url
                                    if (tryCompleteIfAuthenticated(url, forceIfCookiePresent = false)) {
                                        view?.stopLoading()
                                    }
                                }

                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    val reqUrl = request?.url?.toString() ?: return false
                                    if (!reqUrl.startsWith("http://") && !reqUrl.startsWith("https://")) {
                                        tryCompleteIfAuthenticated(reqUrl, forceIfCookiePresent = true)
                                        return true
                                    }
                                    if (reqUrl.contains("music.youtube.com")) {
                                        if (tryCompleteIfAuthenticated(reqUrl, forceIfCookiePresent = true)) return true
                                        view?.loadUrl("https://www.youtube.com/")
                                        return true
                                    }
                                    return false
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?
                                ) {
                                    super.onReceivedError(view, request, error)
                                    if (request?.isForMainFrame == true) {
                                        val failingUrl = request.url?.toString()
                                        if (tryCompleteIfAuthenticated(failingUrl, forceIfCookiePresent = true)) return
                                        isRecoveringConnection = true
                                        view?.loadUrl("about:blank")
                                        mainHandler.postDelayed({
                                            if (!hasCompleted && !tryCompleteIfAuthenticated(failingUrl, forceIfCookiePresent = true)) {
                                                view?.loadUrl(failingUrl ?: YOUTUBE_LOGIN_URL)
                                            }
                                        }, 800L)
                                    }
                                }
                            }
                            loadUrl(YOUTUBE_LOGIN_URL)
                        }
                    }
                )

                if (isRecoveringConnection) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color.Black),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            MetroCirclingDots(ringSize = 38.dp, dotRadius = 2.8.dp)
                            Spacer(modifier = Modifier.padding(top = 12.dp))
                            Text("completing google verification...", color = Color.White, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}
