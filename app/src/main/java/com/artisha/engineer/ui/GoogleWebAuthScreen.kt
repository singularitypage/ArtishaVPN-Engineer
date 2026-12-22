package com.artisha.engineer.ui

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.artisha.engineer.AppState
import com.artisha.engineer.BuildConfig
import java.net.URLEncoder

private fun handleGoogleWebReturn(state: AppState, uri: Uri): Boolean {
    val path = uri.path ?: return false
    if (path == "/cabinet" || path == "/admin") {
        val cookie = CookieManager.getInstance().getCookie(BuildConfig.SITE_URL)
        if (!cookie.isNullOrBlank() && cookie.contains("artishavpn_session=")) { state.acceptWebCookie(cookie); return true }
    }
    if (path == "/" && uri.getQueryParameter("auth") != null) {
        state.authNotice = when (uri.getQueryParameter("auth")) {
            "denied" -> "Вход через Google отменён."; "rate-limited" -> "Слишком много попыток входа. Попробуй чуть позже."
            "not-configured" -> "Вход через Google сейчас не настроен."; else -> "Не удалось войти через Google. Попробуй ещё раз."
        }
        state.cancelGoogleWeb(); return true
    }
    return false
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun GoogleWebAuthScreen(state: AppState) {
    val invite = state.googleWebInvite
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    val startUrl = remember(invite) {
        var u = BuildConfig.SITE_URL.trimEnd('/') + "/auth/google"
        if (invite.isNotBlank()) u += "?invite=" + URLEncoder.encode(invite.trim(), "UTF-8")
        u
    }
    AppBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Eyebrow("ВХОД ЧЕРЕЗ GOOGLE"); Text("Выбор аккаунта", style = MaterialTheme.typography.titleLarge) }
                TinyIconButton(Icons.Rounded.Close, { state.cancelGoogleWeb() }, contentDescription = "Закрыть")
            }
            if (loading) { Text("Загружаем защищённую страницу Google…", color = Ab.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) }
            loadError?.let { Text(it, color = Ab.red, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 18.dp)) }
            AndroidView(factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(android.graphics.Color.parseColor("#07111F"))
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.userAgentString = "Mozilla/5.0 (Linux; Android 14; Pixel 7 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    CookieManager.getInstance().removeAllCookies(null)
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            return handleGoogleWebReturn(state, request.url) || super.shouldOverrideUrlLoading(view, request)
                        }
                        override fun onPageFinished(view: WebView, url: String?) {
                            loading = false
                            if (url != null) handleGoogleWebReturn(state, Uri.parse(url))
                        }
                        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: android.webkit.WebResourceError) {
                            if (request.isForMainFrame) loadError = "Нет соединения с Google. Проверь интернет и попробуй ещё раз."
                        }
                    }
                    loadUrl(startUrl)
                }
            }, modifier = Modifier.fillMaxWidth().weight(1f), update = {})
        }
    }
}
