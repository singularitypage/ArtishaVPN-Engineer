package com.artisha.engineer.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.artisha.engineer.AppState
import com.artisha.engineer.BuildConfig
import com.artisha.engineer.data.BACKUP_ACCESS_DEFAULT_TITLE
import com.artisha.engineer.data.BACKUP_ACCESS_DESCRIPTION
import com.artisha.engineer.data.ApiException
import com.artisha.engineer.data.BackupAccessLink
import com.artisha.engineer.data.KeyInfo
import com.artisha.engineer.data.KeyLink
import com.artisha.engineer.data.MePayload
import com.artisha.engineer.data.UserDto
import com.artisha.engineer.ota.AppUpdater
import com.artisha.engineer.ota.OtaPhase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Locale

@Composable
fun AvatarImage(state: AppState, url: String, name: String, size: Dp = 48.dp) {
    var image by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) {
        if (url.isBlank()) { image = null; return@LaunchedEffect }
        try { val bytes = state.api.getBytes(url); val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size); image = bmp?.asImageBitmap() } catch (_: Throwable) {}
    }
    if (image != null) {
        Image(image!!, contentDescription = name, contentScale = ContentScale.Crop, modifier = Modifier.size(size).clip(CircleShape).border(2.dp, Ab.accent.copy(alpha = 0.4f), CircleShape))
    } else {
        Box(Modifier.size(size).clip(CircleShape).background(Brush.linearGradient(listOf(Ab.accent2, Ab.blue))).border(1.dp, Ab.accent.copy(alpha = 0.35f), CircleShape), contentAlignment = Alignment.Center) {
            Text(name.split(" ").take(2).joinToString("") { it.take(1) }.uppercase(), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = (size.value * 0.34f).sp)
        }
    }
}

private data class MainTab(val label: String, val icon: ImageVector)

@Composable
fun MainShell(state: AppState) {
    val me = state.me ?: return
    val user = me.user
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = buildList {
        add(MainTab("Кабинет", Icons.Rounded.Dashboard)); add(MainTab("Ключ", Icons.Rounded.Key))
        if (user.isAdmin) add(MainTab("Админ", Icons.Rounded.AdminPanelSettings)); add(MainTab("Уведомления", Icons.Rounded.Notifications)); add(MainTab("Профиль", Icons.Rounded.Person))
    }
    if (tab !in tabs.indices) tab = 0
    LaunchedEffect(state.adminSupportOpenId) { if (state.adminSupportOpenId != null) { val idx = tabs.indexOfFirst { it.label == "Админ" }; if (idx >= 0) tab = idx } }
    // A key can be reissued in S-UI (or the S-UI client recreated) while Engineer is
    // already open. Refresh /api/me on every foreground resume and every 15 seconds
    // while visible, so the key, QR and subscription link never stay on the old token.
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, user.id) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                state.reloadMe()
                delay(15_000)
            }
        }
    }
    Scaffold(containerColor = Ab.bg, bottomBar = {
        NavigationBar(containerColor = Ab.surface, tonalElevation = 0.dp) {
            tabs.forEachIndexed { i, t -> NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { if (t.label == "Уведомления" && state.notificationUnread > 0) BadgedBox(badge = { Badge(containerColor = Ab.red, contentColor = Color(0xFF1B0609)) { Text(if (state.notificationUnread > 99) "99+" else state.notificationUnread.toString(), fontSize = 9.sp) } }) { Icon(t.icon, null, modifier = Modifier.size(22.dp)) } else Icon(t.icon, null, modifier = Modifier.size(22.dp)) }, label = { Text(t.label, fontSize = if (t.label == "Уведомления") 9.5.sp else 10.5.sp, fontWeight = FontWeight.SemiBold) }, colors = NavigationBarItemDefaults.colors(selectedIconColor = Ab.accent, selectedTextColor = Ab.accent, indicatorColor = Ab.accent.copy(alpha = 0.14f), unselectedIconColor = Ab.dim, unselectedTextColor = Ab.muted)) }
        }
    }) { pad ->
        AppBackground {
            Box(Modifier.fillMaxSize().padding(pad)) {
                when (tabs[tab].label) {
                    "Кабинет" -> DashboardScreen(state, onOpenKey = { tab = tabs.indexOfFirst { it.label == "Ключ" } })
                    "Ключ" -> KeyScreen(state)
                    "Админ" -> AdminRoot(state)
                    "Уведомления" -> NotificationsScreen(state)
                    else -> ProfileScreen(state)
                }
            }
        }
    }
}

@Composable
fun DashboardScreen(state: AppState, onOpenKey: () -> Unit) {
    val me = state.me ?: return; val user = me.user; val key = me.key
    val scope = rememberCoroutineScope(); val clipboard = LocalClipboardManager.current
    val ota by AppUpdater.get(state.context).state.collectAsState()
    var refreshing by remember { mutableStateOf(false) }
    fun doRefresh() { scope.launch { refreshing = true; state.reloadMe(); state.refreshMonitorOnly(); refreshing = false } }
    // Entering the cabinet (tab switch, login, app start) re-reads the user's fallback links.
    LaunchedEffect(user.id, me.accessState) { state.loadBackupAccess() }
    LazyColumn(Modifier.fillMaxSize().testTag("dashboard-list"), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { BraNdHeader("ЛИЧНЫЙ КАБИНЕТ"); Spacer(Modifier.weight(1f)); AvatarImage(state, user.avatarUrl, user.displayName, 44.dp) } }
        item { Column { Text("Привет, " + user.displayName.substringBefore(" "), style = MaterialTheme.typography.displayMedium); Spacer(Modifier.height(5.dp)); Row(verticalAlignment = Alignment.CenterVertically) { StatusDot(if (me.accessState == "active") Ab.green else Ab.amber); Spacer(Modifier.width(7.dp)); Text(user.email, color = Ab.soft, style = MaterialTheme.typography.bodySmall) } } }
        item { UpdateBanner(state) }
        state.monitor?.maintenance?.let { mm -> if (mm.enabled) item { GlassCard(color = Ab.mixAmber, line = Ab.amber.copy(alpha = 0.3f), padding = 14.dp) { Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.Warning, null, tint = Ab.amber); Spacer(Modifier.width(9.dp)); Column { Eyebrow("ВАЖНЫЙ БАННЕР", Ab.amber); Text(mm.message, color = Ab.soft, style = MaterialTheme.typography.bodySmall) } } } } }
        item {
            if (key != null) {
                GlassCard(color = Color(0xFF10283F), line = Ab.accent.copy(alpha = 0.28f)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Eyebrow("ТВОЙ КЛЮЧ"); Spacer(Modifier.weight(1f)); Pill(if (key.expired) "ИСТЁК" else if (key.enable) "АКТИВЕН" else "ВЫКЛЮЧЕН", if (key.expired) Ab.red else Ab.green) }
                    Spacer(Modifier.height(10.dp)); Text(bytesHuman(key.used), style = MaterialTheme.typography.displayLarge, color = Ab.ink); Text("из " + bytesHuman(key.volume) + " · " + String.format(Locale.US, "%.1f", key.percent) + "%", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(10.dp)); val frac = (key.used.toDouble() / key.volume.coerceAtLeast(1).toDouble()).coerceIn(0.0, 1.0).toFloat(); ProgressBar(frac, if (key.expired) Ab.red else Ab.accent)
                    Spacer(Modifier.height(12.dp)); Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) { MetricTile("Осталось", bytesHuman((key.volume - key.used).coerceAtLeast(0)), null, Ab.blue, Modifier.weight(1f)); MetricTile(if (key.expiry > 0) "Дней" else "Срок", if (key.expiry > 0) key.daysLeft.toString() else "∞", if (key.expiry > 0) "до " + dateShort(key.expiry) else "бессрочно", Ab.green, Modifier.weight(1f)) }
                    Spacer(Modifier.height(16.dp)); PrimaryButton("Открыть ключ и QR", icon = Icons.Rounded.QrCode2, onClick = onOpenKey); Spacer(Modifier.height(8.dp)); SecondaryButton("Скопировать ссылку подписки", icon = Icons.Rounded.ContentCopy, modifier = Modifier.fillMaxWidth(), onClick = { clipboard.setText(AnnotatedString(key.subscriptionUrl)); state.toast("Ссылка подписки скопирована") })
                }
            } else {
                GlassCard { Eyebrow("ТВОЙ КЛЮЧ"); Spacer(Modifier.height(8.dp)); Text("Ключ ещё не выпущен", style = MaterialTheme.typography.titleLarge); Spacer(Modifier.height(6.dp)); Text(me.keyError ?: "Обнови состояние — ядро выпустит ключ автоматически.", color = Ab.soft, style = MaterialTheme.typography.bodySmall); Spacer(Modifier.height(12.dp)); PrimaryButton("Обновить", loading = refreshing, onClick = ::doRefresh) }
            }
        }
        // Fallback links are per-user: the backend returns only assigned items. The section is
        // hidden for an empty reply or a non-active account; a failed load is retryable inline.
        if (me.accessState == "active" && (state.backupLinks.isNotEmpty() || state.backupLinksError != null)) {
            item { BackupAccessCard(state, state.backupLinks, state.backupLinksError, state.backupLinksLoading) }
        }
        item {
            GlassCard { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Eyebrow("ИНФРАСТРУКТУРА"); Spacer(Modifier.weight(1f)); Text("обновить", color = Ab.accent, modifier = Modifier.clickable { doRefresh() }, style = MaterialTheme.typography.labelMedium) }; Spacer(Modifier.height(12.dp)); Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) { MetricTile("Узел", if (me.nodeOnline) "ONLINE" else "OFFLINE", "ARTISHA-01", if (me.nodeOnline) Ab.green else Ab.red, Modifier.weight(1f)); MetricTile("Пинг", String.format(Locale.US, "%.1f", state.status?.coreLatencyMs ?: 0.0) + " мс", "S-UI ядро", Ab.accent, Modifier.weight(1f)) }; Spacer(Modifier.height(9.dp)); Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) { MetricTile("Протоколы", (state.status?.protocols ?: 7).toString(), "подключения", Ab.violet, Modifier.weight(1f)); MetricTile("Локации", (state.status?.countries ?: 1).toString(), "сервер", Ab.teal, Modifier.weight(1f)) } }
        }
        state.androidLatest?.let { latest -> if (latest.ok) item { GlassCard(color = Ab.mixBlue, line = Ab.blue.copy(alpha = 0.25f), padding = 15.dp) { Row(verticalAlignment = Alignment.CenterVertically) { IconTile(Icons.Rounded.PhoneAndroid, Ab.blue); Spacer(Modifier.width(11.dp)); Column(Modifier.weight(1f)) { Text("Artisha Connect " + latest.versionName, style = MaterialTheme.typography.titleMedium); Text("Скачать приложение для подключения", color = Ab.muted, style = MaterialTheme.typography.bodySmall) }; SecondaryButton("APK", icon = Icons.Rounded.Download, onClick = { state.openUrl(latest.downloadUrl) }) } } } }
        item { Text("Нажми «обновить», если менял настройки с другого устройства.", color = Ab.dim, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
    }
}

/**
 * User-facing «Резервный доступ» card. Shows only links the backend assigned to this account;
 * the URLs are selectable plain text (never auto-opened) and copying uses the sensitive
 * clipboard helper. Rendered only when there is at least one link or a load error to retry.
 */
@Composable
internal fun BackupAccessCard(state: AppState, links: List<BackupAccessLink>, error: String?, loading: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    GlassCard(color = Ab.mixGreen, line = Ab.teal.copy(alpha = 0.3f)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.Rounded.Backup, Ab.teal)
            Spacer(Modifier.width(11.dp))
            Text(BACKUP_ACCESS_DEFAULT_TITLE, style = MaterialTheme.typography.titleMedium, color = Ab.ink, modifier = Modifier.weight(1f))
            if (links.isNotEmpty()) Pill(links.size.toString(), Ab.teal)
        }
        Spacer(Modifier.height(8.dp))
        Text(BACKUP_ACCESS_DESCRIPTION, color = Ab.soft, style = MaterialTheme.typography.bodySmall)
        links.forEachIndexed { index, link ->
            Spacer(Modifier.height(if (index == 0) 12.dp else 9.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Ab.bg.copy(alpha = 0.5f)).border(1.dp, Ab.line, RoundedCornerShape(14.dp)).padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(link.displayTitle, color = Ab.ink, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    if (link.updatedAt > 0) Text("обновлено " + dateShort(link.updatedAt), color = Ab.muted, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(6.dp))
                SelectionContainer {
                    Text(link.url, color = Ab.accent, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, lineHeight = 17.sp)
                }
                Spacer(Modifier.height(9.dp))
                SecondaryButton("Копировать", icon = Icons.Rounded.ContentCopy, modifier = Modifier.fillMaxWidth(), onClick = {
                    copySensitiveText(context, "Artisha VPN · " + link.displayTitle, link.url)
                    state.toast("Резервная ссылка скопирована")
                })
            }
        }
        if (error != null) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Warning, null, tint = Ab.amber, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(error, color = Ab.amber, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                if (!loading) Text("Повторить", color = Ab.accent, style = MaterialTheme.typography.labelMedium, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { scope.launch { state.loadBackupAccess() } }.padding(horizontal = 6.dp, vertical = 4.dp))
            }
        }
    }
}

@Composable
fun ProgressBar(fraction: Float, color: Color) {
    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(Ab.line)) { Box(Modifier.fillMaxWidth(fraction.coerceIn(0.002f, 1f)).fillMaxHeight().background(Brush.horizontalGradient(listOf(color, Ab.accent2)))) }
}

private fun schemeColor(scheme: String): Color = when (scheme.lowercase()) { "vless" -> Ab.accent; "trojan" -> Ab.violet; "hysteria2", "hysteria" -> Ab.green; "tuic" -> Ab.amber; else -> Ab.blue }

@Composable
fun KeyScreen(state: AppState) {
    val me = state.me ?: return; val key = me.key
    val scope = rememberCoroutineScope(); val clipboard = LocalClipboardManager.current; val ctx = LocalContext.current
    var qr by remember { mutableStateOf<ImageBitmap?>(null) }
    var qrError by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirmRotate by remember { mutableStateOf(false) }
    LaunchedEffect(key?.id, key?.subscriptionUrl) {
        qr = null; qrError = null
        if (key != null) { try { val bytes = state.api.getBytes("/api/qr?kind=subscription"); qr = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() } catch (t: Throwable) { qrError = t.message } }
    }
    fun copy(sub: String) { clipboard.setText(AnnotatedString(sub)); state.toast("Скопировано") }
    fun share(sub: String) { val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, sub) }; ctx.startActivity(Intent.createChooser(i, "Поделиться подпиской")) }
    if (confirmRotate) ConfirmDialog("Перевыпустить ключ?", "Старый ключ будет удалён из S-UI. Все устройства нужно будет подключить заново по новой ссылке. Лимиты и срок действия сохранятся.", "Перевыпустить", danger = true, onDismiss = { confirmRotate = false }, onConfirm = { confirmRotate = false; scope.launch { busy = true; val ok = state.regenerateKey(); busy = false; state.toast(if (ok) "Новый ключ выпущен" else state.lastError ?: "Не удалось перевыпустить ключ") } })
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Eyebrow("МОЙ КЛЮЧ"); Text("Подключение", style = MaterialTheme.typography.displayMedium) }; AvatarImage(state, me.user.avatarUrl, me.user.displayName, 42.dp) } }
        if (key == null) {
            item { GlassCard { Text("Ключ ещё не выпущен", style = MaterialTheme.typography.titleLarge); Spacer(Modifier.height(6.dp)); Text(me.keyError ?: "Нажми обновить — ключ создастся автоматически.", color = Ab.soft, style = MaterialTheme.typography.bodySmall); Spacer(Modifier.height(12.dp)); PrimaryButton("Обновить", loading = busy, onClick = { scope.launch { busy = true; state.reloadMe(); busy = false } }) } }
        } else {
            item {
                GlassCard(color = Color(0xFF0D2439), line = Ab.accent.copy(alpha = 0.3f)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Eyebrow("QR-КОД ПОДПИСКИ"); Spacer(Modifier.weight(1f)); Pill(if (key.enable && !key.expired) "ГОТОВ" else "НЕДОСТУПЕН", if (key.enable && !key.expired) Ab.green else Ab.red) }
                    Spacer(Modifier.height(14.dp)); Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White).padding(12.dp), contentAlignment = Alignment.Center) {
                        when { qr != null -> Image(qr!!, "QR-код подписки", modifier = Modifier.size(238.dp).clip(RoundedCornerShape(10.dp))); qrError != null -> Text(qrError ?: "", color = Color(0xFF8A1A2A), modifier = Modifier.padding(40.dp), style = MaterialTheme.typography.bodySmall); else -> CircularProgressIndicator(Modifier.padding(78.dp), color = Ab.blue, strokeWidth = 2.dp) }
                    }
                    Spacer(Modifier.height(12.dp)); Text("Отсканируй код в Artisha Connect или другом совместимом клиенте — откроется готовая подписка.", color = Ab.muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
            item {
                GlassCard {
                    Text("Ссылка подписки", style = MaterialTheme.typography.titleMedium); Spacer(Modifier.height(8.dp)); Text(key.subscriptionUrl, color = Ab.accent, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Ab.bg.copy(alpha = 0.55f)).padding(11.dp)); Spacer(Modifier.height(10.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { SecondaryButton("Копировать", icon = Icons.Rounded.ContentCopy, modifier = Modifier.weight(1f), onClick = { copy(key.subscriptionUrl) }); SecondaryButton("Поделиться", icon = Icons.Rounded.Share, modifier = Modifier.weight(1f), onClick = { share(key.subscriptionUrl) }) }
                    Spacer(Modifier.height(12.dp)); HorizontalDivider(color = Ab.line); Spacer(Modifier.height(10.dp)); Row(Modifier.fillMaxWidth()) { Column(Modifier.weight(1f)) { Text("ТРАФИК", color = Ab.muted, style = MaterialTheme.typography.labelSmall); Text(bytesHuman(key.used) + " / " + bytesHuman(key.volume), style = MaterialTheme.typography.titleMedium); Text(String.format(Locale.US, "%.2f", key.percent) + "%", color = Ab.muted, style = MaterialTheme.typography.bodySmall) }; Column(Modifier.weight(1f)) { Text("СРОК", color = Ab.muted, style = MaterialTheme.typography.labelSmall); Text(if (key.expiry > 0) dateShort(key.expiry) else "Бессрочно", style = MaterialTheme.typography.titleMedium); Text(if (key.expiry > 0) key.daysLeft.toString() + " дн." else "∞", color = Ab.muted, style = MaterialTheme.typography.bodySmall) } }
                    Spacer(Modifier.height(10.dp)); HorizontalDivider(color = Ab.line); Spacer(Modifier.height(8.dp))
                    Text("S-UI активность: " + (if (key.lastOnline > 0) timeAgo(key.lastOnline) else "—") + " · IP сейчас: " + key.lastIpCount + " · лимит: " + (if (key.limitIp > 0) key.limitIp.toString() else "∞"), color = Ab.soft, style = MaterialTheme.typography.bodySmall)
                    Text("Автосброс трафика: " + (if (key.autoReset) key.resetDays.toString() + " дн." else "выключен") + " · режим: " + key.ipLimitMode.ifBlank { "—" }, color = Ab.muted, style = MaterialTheme.typography.bodySmall)
                }
            }
            item { SectionLine("ПОДКЛЮЧЕНИЯ", "Протоколы ключа") }
            item { Column(verticalArrangement = Arrangement.spacedBy(9.dp)) { key.links.forEachIndexed { i, link -> KeyLinkCard(link, i, onCopy = { copy(link.uri) }) } } }
            item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { SecondaryButton("Перевыпустить ключ", icon = Icons.Rounded.Autorenew, modifier = Modifier.weight(1f), color = Ab.amber, onClick = { confirmRotate = true }) } }
            item { GlassCard { Row(verticalAlignment = Alignment.CenterVertically) { IconTile(Icons.Rounded.MenuBook, Ab.green); Spacer(Modifier.width(11.dp)); Text("Как подключить", style = MaterialTheme.typography.titleMedium) }; Spacer(Modifier.height(10.dp)); Text("1. Скопируй ссылку подписки или отсканируй QR в Artisha Connect.", color = Ab.soft, style = MaterialTheme.typography.bodySmall); Spacer(Modifier.height(5.dp)); Text("2. В приложении выбери импорт подписки и вставь ссылку либо открой QR-сканер.", color = Ab.soft, style = MaterialTheme.typography.bodySmall); Spacer(Modifier.height(5.dp)); Text("3. Нажми «Подключиться». Все 7 протоколов и локации появятся в списке.", color = Ab.soft, style = MaterialTheme.typography.bodySmall) } }
            item { Text("ID ключа: " + key.id + " · " + (key.name.ifBlank { "личный ключ" }), color = Ab.dim, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
        }
    }
}

@Composable
private fun KeyLinkCard(link: KeyLink, index: Int, onCopy: () -> Unit) {
    val color = schemeColor(link.scheme)
    GlassCard(padding = 13.dp, line = color.copy(alpha = 0.22f)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Pill(link.scheme.uppercase(), color); Spacer(Modifier.width(8.dp)); Text(link.remark.ifBlank { "Подключение " + (index + 1) }, style = MaterialTheme.typography.titleSmall, color = Ab.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)); TinyIconButton(Icons.Rounded.ContentCopy, onCopy, tint = color, contentDescription = "Копировать") }
        Spacer(Modifier.height(6.dp)); Text(link.uri, color = Ab.muted, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun ProfileScreen(state: AppState) {
    val me = state.me ?: return; val user = me.user
    val scope = rememberCoroutineScope(); val ctx = LocalContext.current
    val ota by AppUpdater.get(state.context).state.collectAsState()
    var busy by remember { mutableStateOf(false) }; var confirmLogout by remember { mutableStateOf(false) }
    var avatarErr by remember { mutableStateOf<String?>(null) }
    val otaSuffix = when (ota.phase) { OtaPhase.AVAILABLE -> " · доступно"; OtaPhase.READY_TO_INSTALL -> " · готово"; else -> "" }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) scope.launch { busy = true; avatarErr = null; try { val bytes = withContext(Dispatchers.IO) { prepareAvatarJpeg(ctx, uri) }; state.me = state.api.uploadAvatar(bytes); state.toast("Аватар обновлён") } catch (e: ApiException) { avatarErr = e.message } catch (t: Throwable) { avatarErr = t.message ?: "Не удалось обработать изображение" } finally { busy = false } }
    }
    if (confirmLogout) ConfirmDialog("Выйти из аккаунта?", "Приложение забудет сессию. Чтобы вернуться, снова войди через Google или Telegram.", "Выйти", danger = true, onDismiss = { confirmLogout = false }, onConfirm = { confirmLogout = false; scope.launch { state.logout() } })
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Eyebrow("ПРОФИЛЬ"); Spacer(Modifier.weight(1f)); Text("выйти", color = Ab.muted, modifier = Modifier.clickable { confirmLogout = true }, style = MaterialTheme.typography.labelMedium) } }
        item { Row(verticalAlignment = Alignment.CenterVertically) { AvatarImage(state, user.avatarUrl, user.displayName, 76.dp); Spacer(Modifier.width(15.dp)); Column(Modifier.weight(1f)) { Text(user.displayName, style = MaterialTheme.typography.headlineMedium); Text(user.email, color = Ab.muted, style = MaterialTheme.typography.bodySmall); Spacer(Modifier.height(5.dp)); Text(roleLabel(user.role).uppercase(), color = if (user.isAdmin) Ab.violet else Ab.accent, style = MaterialTheme.typography.labelSmall) } } }
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { SecondaryButton(if (busy) "Загрузка…" else "Сменить фото", icon = Icons.Rounded.PhotoCamera, modifier = Modifier.weight(1f), enabled = !busy, onClick = { picker.launch("image/*") }); if (user.avatarUrl.isNotBlank()) SecondaryButton("Удалить фото", icon = Icons.Rounded.Delete, modifier = Modifier.weight(1f), enabled = !busy, color = Ab.red, onClick = { scope.launch { busy = true; try { state.me = state.api.deleteAvatar(); state.toast("Аватар удалён") } catch (t: Throwable) { avatarErr = t.message } finally { busy = false } } }) } }
        avatarErr?.let { item { Text(it, color = Ab.red, style = MaterialTheme.typography.bodySmall) } }
        item { GlassCard { ProfileRow("Настоящее имя", user.realName.ifBlank { "—" }); ProfileRow("Telegram", user.telegramUsername?.let { "@" + it } ?: "—"); ProfileRow("Роль", roleLabel(user.role)); ProfileRow("Статус", accessStateLabel(user.accessState)); ProfileRow("Аккаунт создан", dateShort(user.createdAt)); ProfileRow("Последний вход", user.lastLoginAt?.let { dateTime(it) } ?: "—") } }
        item { GlassCard { Row(verticalAlignment = Alignment.CenterVertically) { IconTile(Icons.Rounded.Diamond, Ab.amber); Spacer(Modifier.width(11.dp)); Column { Text("Твой тариф", style = MaterialTheme.typography.titleMedium); Text(user.planGb.toString() + " ГБ · " + if (user.planDays > 0) user.planDays.toString() + " дн." else "без срока", color = Ab.muted, style = MaterialTheme.typography.bodySmall) } }; Spacer(Modifier.height(8.dp)); if (user.planExpiresAt != null) Text("Действует до " + dateTime(user.planExpiresAt), color = Ab.soft, style = MaterialTheme.typography.bodySmall) } }
        item { GlassCard { Text("Сервис и документы", style = MaterialTheme.typography.titleMedium); Spacer(Modifier.height(8.dp)); LinkRow("Обновления приложения" + otaSuffix, Icons.Rounded.SystemUpdate) { state.updatesOpen = true }; LinkRow("Открыть сайт artishavpn.hopto.org", Icons.Rounded.OpenInNew) { state.openUrl(BuildConfig.SITE_URL) }; LinkRow("Условия использования", Icons.Rounded.Gavel) { state.openUrl(BuildConfig.SITE_URL + "/terms") }; LinkRow("Политика конфиденциальности", Icons.Rounded.PrivacyTip) { state.openUrl(BuildConfig.SITE_URL + "/privacy") }; LinkRow("Поддержка в Telegram", Icons.Rounded.Send) { state.openUrl("https://t.me/artishavpn_bot") } } }
        item { SecondaryButton("Выйти из аккаунта", icon = Icons.Rounded.Logout, modifier = Modifier.fillMaxWidth(), color = Ab.red, onClick = { confirmLogout = true }) }
        item { Text("Artisha VPN Engineer " + BuildConfig.VERSION_NAME + " · API " + (state.status?.version ?: "—"), color = Ab.dim, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun ProfileRow(label: String, value: String) { Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.Top) { Text(label, color = Ab.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.44f)); Text(value, color = Ab.ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.56f)) } }
@Composable
private fun LinkRow(label: String, icon: ImageVector, onClick: () -> Unit) { Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) { Icon(icon, null, tint = Ab.accent, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(10.dp)); Text(label, color = Ab.soft, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f)); Icon(Icons.Rounded.ChevronRight, null, tint = Ab.dim, modifier = Modifier.size(18.dp)) } }

private fun prepareAvatarJpeg(context: Context, uri: Uri): ByteArray {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IllegalArgumentException("Не удалось прочитать изображение")
    var sample = 1
    while (bounds.outWidth / sample > 1400 || bounds.outHeight / sample > 1400) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    val bmp = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: throw IllegalArgumentException("Не удалось открыть изображение")
    val side = minOf(bmp.width, bmp.height); val x = (bmp.width - side) / 2; val y = (bmp.height - side) / 2
    val cropped = Bitmap.createBitmap(bmp, x, y, side, side)
    val scaled = Bitmap.createScaledBitmap(cropped, 512, 512, true)
    val out = ByteArrayOutputStream(); if (!scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)) throw IllegalStateException("Не удалось сжать изображение")
    if (bmp != scaled) bmp.recycle()
    return out.toByteArray()
}
