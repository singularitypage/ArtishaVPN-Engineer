package com.artisha.engineer.ui

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.artisha.engineer.AppState

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SuiPanelScreen(state: AppState) {
    val access = state.suiPanelAccess ?: return
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    BackHandler { state.closeSuiPanel() }
    AppBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Eyebrow("S-UI · АДМИН-ПАНЕЛЬ", Ab.accent); Text("Полный доступ · автовход выполнен", style = MaterialTheme.typography.titleMedium, color = Ab.ink) }
                TinyIconButton(Icons.Rounded.Refresh, { webView?.reload() }, tint = Ab.accent, contentDescription = "Обновить S-UI")
                TinyIconButton(Icons.Rounded.Close, { state.closeSuiPanel() }, contentDescription = "Закрыть S-UI")
            }
            if (loading) Text("Загружаем S-UI панель…", color = Ab.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            error?.let { Text(it, color = Ab.red, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
            AndroidView(factory = { ctx ->
                WebView(ctx).apply {
                    webView = this
                    setBackgroundColor(AndroidColor.parseColor("#07111F"))
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.allowFileAccess = false
                    settings.javaScriptCanOpenWindowsAutomatically = true
                    settings.setSupportMultipleWindows(true)
                    settings.userAgentString = "Mozilla/5.0 (Linux; Android 14; Pixel 7 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    CookieManager.getInstance().setCookie(access.url, access.cookieName + "=" + access.cookieValue + "; Path=/; Secure")
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String?) { loading = false }
                        override fun onReceivedError(view: WebView, request: WebResourceRequest, errorResponse: WebResourceError) {
                            if (request.isForMainFrame) { loading = false; error = "S-UI панель не загрузилась: " + (errorResponse.description ?: "ошибка сети") }
                        }
                    }
                    loadUrl(access.url)
                }
            }, modifier = Modifier.fillMaxWidth().weight(1f), update = { })
        }
    }
}
