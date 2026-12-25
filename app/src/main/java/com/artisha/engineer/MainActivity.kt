package com.artisha.engineer

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.artisha.engineer.notifications.NotificationPollService
import com.artisha.engineer.ota.AppUpdater
import com.artisha.engineer.ui.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val deepLink = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            ArtishaTheme {
                val state = remember { AppState(applicationContext) }
                val scope = rememberCoroutineScope()
                LaunchedEffect(Unit) { state.bootstrap(scope) }
                val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
                val activeUserId = state.me?.user?.id
                LaunchedEffect(activeUserId, state.booting) {
                    val uid = state.me?.user?.id
                    if (uid == null) {
                        if (!state.booting) NotificationPollService.stop(applicationContext)
                        return@LaunchedEffect
                    }
                    NotificationPollService.start(applicationContext, uid)
                    while (isActive) {
                        state.pollNotifications()
                        state.pollPendingState()
                        delay(1000)
                    }
                }
                LaunchedEffect(activeUserId) {
                    if (activeUserId != null && Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                val link by deepLink
                LaunchedEffect(link) {
                    val raw = link ?: return@LaunchedEffect
                    val uri = Uri.parse(raw)
                    if (uri.scheme == "artishacabinet") {
                        val err = uri.getQueryParameter("error")
                        val ticket = uri.getQueryParameter("ticket")
                        if (!err.isNullOrBlank()) {
                            state.authNotice = when (err) { "denied" -> "Вход через Google отменён."; "rate-limited" -> "Слишком много попыток входа. Попробуй чуть позже."; "not-configured" -> "Вход через Google не настроен."; else -> "Не удалось войти через Google. Попробуй ещё раз." }
                        } else if (!ticket.isNullOrBlank()) { state.exchangeTicket(ticket) }
                    }
                    deepLink.value = null
                }
                if (state.suiPanelOpen && state.suiPanelAccess != null) SuiPanelScreen(state) else Root(state)
                if (state.updatesOpen) UpdateDialog(state)
                if (state.accessRequestNotification != null) AccessRequestDialog(state)
            }
        }
    }

    override fun onResume() { super.onResume(); AppUpdater.get(this).onHostResumed(this) }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); handleIntent(intent) }
    private fun handleIntent(intent: Intent?) { val d = intent?.data; if (d != null && d.scheme == "artishacabinet") deepLink.value = d.toString() }
}

@Composable
private fun Root(state: AppState) {
    when {
        state.booting -> Box(Modifier.fillMaxSize()) { AppBackground { Column(Modifier.fillMaxSize().padding(30.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { BrandMark(60.dp); Spacer(Modifier.height(16.dp)); Text("Artisha Continuum Engineer", style = MaterialTheme.typography.displaySmall); Spacer(Modifier.height(8.dp)); Text("Личный кабинет Artisha Continuum", color = Ab.muted, style = MaterialTheme.typography.bodyMedium); Spacer(Modifier.height(28.dp)); CircularProgressIndicator(color = Ab.accent, strokeWidth = 2.dp) } } }
        state.me == null -> GuestRoot(state)
        state.me?.accessState == "profile_required" -> OnboardingScreen(state)
        state.me?.accessState == "awaiting_code" -> { val scope = rememberCoroutineScope(); AwaitCodeScreen(state, onLogout = { scope.launch { state.logout() } }) }
        state.me?.accessState == "suspended" -> SuspendedScreen(state)
        state.me?.accessState == "rejected" -> RejectedScreen(state)
        else -> MainShell(state)
    }
}
