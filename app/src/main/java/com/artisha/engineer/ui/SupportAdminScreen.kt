package com.artisha.engineer.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.artisha.engineer.AppState
import com.artisha.engineer.R
import com.artisha.engineer.data.SupportTicketDetail
import com.artisha.engineer.data.SupportTicketMessage
import com.artisha.engineer.data.SupportTicketSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun supportTimeExact(epoch: Long): String = if (epoch <= 0) "—" else SimpleDateFormat("dd.MM.yyyy, HH:mm:ss", Locale("ru")).format(Date(epoch * 1000))
private fun supportStatusLabel(status: String): String = when (status) { "open" -> "Ждёт ответа"; "answered" -> "Есть ответ"; "closed" -> "Закрыт"; else -> status }
private fun supportStatusTint(status: String): Color = when (status) { "open" -> Ab.amber; "answered" -> Ab.accent; "closed" -> Ab.muted; else -> Ab.soft }

@Composable
fun AdminSupportSection(state: AppState, scope: CoroutineScope) {
    ProvideAdminSkin { AdminSupportSectionContent(state, scope) }
}

@Composable
private fun AdminSupportSectionContent(state: AppState, scope: CoroutineScope) {
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(Unit) { state.loadAdminSupport() }
    LaunchedEffect(state.adminSupportOpenId) { val id = state.adminSupportOpenId; if (id != null) { openId = id; state.adminSupportOpenId = null } }
    LaunchedEffect(openId) {
        val id = openId
        if (id == null) {
            while (isActive) { delay(7000); state.loadAdminSupport(quiet = true) }
        } else {
            state.loadAdminSupportTicket(id)
            while (isActive) { delay(7000); state.loadAdminSupportTicket(id, quiet = true) }
        }
    }
    val detail = state.adminSupportDetail
    if (openId != null) {
        if (detail != null && detail.ticket.id == openId) {
            AdminSupportDetail(state, detail, scope, onBack = { openId = null; scope.launch { state.loadAdminSupport(true) } })
        } else if (state.adminSupportLoading) {
            LoadingBox()
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton("← Все тикеты", onClick = { openId = null }); state.adminSupportError?.let { ErrorBox(it) { scope.launch { openId?.let { id -> state.loadAdminSupportTicket(id) } } } }
            }
        }
    } else {
        AdminSupportList(state, scope, onOpen = { openId = it })
    }
}

@Composable
private fun AdminSupportList(state: AppState, scope: CoroutineScope, onOpen: (Long) -> Unit) {
    val counts = state.adminSupportCounts
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AdminSectionHeader(
            kicker = "ПОДДЕРЖКА · ТИКЕТЫ",
            code = "H1",
            title = "Очередь обращений",
            description = "Все тикеты видны с первого сообщения клиента. Ответы публикуются анонимно: «Саша» или «Женя» — Старший специалист.",
        ) {
            TinyIconButton(Icons.Rounded.Refresh, { scope.launch { state.loadAdminSupport() } }, tint = Adm.kicker, contentDescription = "Обновить тикеты")
        }
        InfoBanner("Система тикетов поддержки сейчас тестируется. Ответы на обращения не гарантируются.", Icons.Rounded.SupportAgent)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            SupportCountChip("Всего", counts.total, Adm.statAccent, Modifier.weight(1f))
            SupportCountChip("Ждут ответа", counts.open, Adm.statAmber, Modifier.weight(1f))
            SupportCountChip("Специалист", counts.escalated, Adm.statViolet, Modifier.weight(1f))
            SupportCountChip("Закрыто", counts.closed, Adm.statSub, Modifier.weight(1f))
        }
        state.adminSupportError?.let { ErrorBox(it) { scope.launch { state.loadAdminSupport() } } }
        if (state.adminSupportLoading && state.adminSupportTickets.isEmpty()) LoadingBox()
        else if (state.adminSupportTickets.isEmpty()) EmptyMessage("Обращений пока нет")
        else state.adminSupportTickets.forEach { t ->
            SupportTicketListCard(t) { onOpen(t.id) }
        }
        if (state.adminSupportLoading) LoadingBox(Modifier.height(32.dp))
    }
}

@Composable private fun SupportCountChip(label: String, value: Int, tint: Color, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Column(modifier.clip(shape).background(Brush.verticalGradient(listOf(Color(0xA0132740), Color(0x990C1D31)))).border(1.dp, Adm.line, shape).padding(horizontal = 7.dp, vertical = 9.dp)) {
        Text(label.uppercase(), color = Adm.statLabel, fontSize = 8.sp, lineHeight = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Text(value.toString(), color = tint, fontSize = 20.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SupportTicketListCard(t: SupportTicketSummary, onOpen: () -> Unit) {
    val tint = if (t.escalated && t.status != "closed") Ab.amber else supportStatusTint(t.status)
    GlassCard(modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen), color = if (t.escalated && t.status != "closed") Ab.mixAmber else Ab.surface, line = tint.copy(alpha = 0.32f), padding = 14.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Text("#" + t.id, color = Ab.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp); Spacer(Modifier.width(6.dp)); Text(t.subject, color = Ab.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                Spacer(Modifier.height(7.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pill(supportStatusLabel(t.status), supportStatusTint(t.status))
                    if (t.escalated && t.status != "closed") Pill("СПЕЦИАЛИСТ", Ab.amber)
                    if (t.unread > 0) Pill("НОВЫХ: " + t.unread, Ab.accent, solid = true)
                }
                Spacer(Modifier.height(8.dp))
                Text((t.user?.name ?: "Клиент") + (t.user?.email?.takeIf { it.isNotBlank() }?.let { " · " + it } ?: ""), color = Ab.soft, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(4.dp))
                Text(t.lastMessage, color = Ab.muted, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(5.dp))
                Text("Создано: " + supportTimeExact(t.createdAt) + " · обновлено: " + supportTimeExact(t.updatedAt), color = Ab.dim, fontSize = 10.5.sp)
            }
            Spacer(Modifier.width(8.dp)); Icon(Icons.Rounded.ChevronRight, null, tint = Ab.dim, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun AdminSupportDetail(state: AppState, detail: SupportTicketDetail, scope: CoroutineScope, onBack: () -> Unit) {
    val t = detail.ticket
    var reply by rememberSaveable(t.id) { mutableStateOf("") }
    var confirmClose by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SecondaryButton("← Все тикеты", onClick = onBack); Spacer(Modifier.weight(1f)); TinyIconButton(Icons.Rounded.Refresh, { scope.launch { state.loadAdminSupportTicket(t.id) } }, tint = Ab.accent, contentDescription = "Обновить тикет")
        }
        Text("#" + t.id + " · " + t.subject, style = MaterialTheme.typography.headlineMedium, color = Ab.ink)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Pill(supportStatusLabel(t.status), supportStatusTint(t.status)); if (t.escalated) Pill("СПЕЦИАЛИСТ", Ab.amber)
        }
        Text("Клиент: " + (t.user?.name ?: "—") + " · " + (t.user?.email ?: "—"), color = Ab.soft, style = MaterialTheme.typography.bodySmall)
        Text("Создано: " + supportTimeExact(t.createdAt) + " · обновлено: " + supportTimeExact(t.updatedAt), color = Ab.dim, fontSize = 11.sp)
        if (t.escalated && t.status != "closed") InfoBanner("Клиент вызвал специалиста — подключитесь к диалогу.", Icons.Rounded.SupportAgent)
        if (detail.messages.isEmpty()) EmptyMessage("Сообщений пока нет")
        detail.messages.forEach { m -> SupportMessageCard(state, m) }
        if (t.status == "closed") {
            InfoBanner("Тикет закрыт. Его можно открыть снова, чтобы ответить.", Icons.Rounded.Lock)
            PrimaryButton("Открыть снова", icon = Icons.Rounded.LockOpen, onClick = { scope.launch { state.reopenAdminSupport(t.id) } })
        } else {
            GlassCard(Modifier.fillMaxWidth(), color = Ab.surfaceHigh, line = Ab.lineBright, padding = 14.dp) {
                Text("ОТВЕТ КЛИЕНТУ", color = Ab.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(3.dp)); Text("Публикуется как «Саша» или «Женя» · Старший специалист", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(9.dp))
                AppField(reply, { reply = it }, "Напишите ответ…", singleLine = false, enabled = !state.adminSupportSending, modifier = Modifier.heightIn(min = 120.dp))
                Spacer(Modifier.height(9.dp))
                PrimaryButton("Отправить ответ", icon = Icons.Rounded.Send, enabled = reply.isNotBlank() && !state.adminSupportSending, loading = state.adminSupportSending, onClick = {
                    val text = reply
                    scope.launch { if (state.replyAdminSupport(t.id, text)) reply = "" }
                })
                Spacer(Modifier.height(8.dp))
                SecondaryButton("Закрыть тикет", icon = Icons.Rounded.Close, modifier = Modifier.fillMaxWidth(), enabled = !state.adminSupportSending, onClick = { confirmClose = true })
            }
        }
    }
    if (confirmClose) ConfirmDialog("Закрыть тикет?", "Клиент увидит, что обращение закрыто. При необходимости тикет можно открыть снова.", "Закрыть", onConfirm = { confirmClose = false; scope.launch { state.closeAdminSupport(t.id) } }, onDismiss = { confirmClose = false }, danger = true)
}

@Composable
private fun SupportMessageCard(state: AppState, m: SupportTicketMessage) {
    if (m.authorType == "system") {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Text(m.body + " · " + supportTimeExact(m.createdAt), color = Ab.muted, fontSize = 10.5.sp, textAlign = TextAlign.Center, modifier = Modifier.clip(RoundedCornerShape(9.dp)).background(Ab.surface.copy(alpha = 0.65f)).padding(horizontal = 9.dp, vertical = 5.dp)) }
        return
    }
    val isUser = m.authorType == "user"; val isAdmin = m.authorType == "admin"
    val tint = if (isUser) Ab.accent2 else if (isAdmin) Ab.accent else Ab.violet
    val bg = if (isUser) Color(0xFF192C52) else if (isAdmin) Color(0xFF0E2A43) else Color(0xFF1B2145)
    val avatar = m.authorName.trim().take(1).uppercase().ifBlank { "?" }
    val avatarRes = when (m.authorType) { "admin" -> R.drawable.support_avatar; "bot" -> R.drawable.support_bot_avatar; else -> 0 }
    Box(Modifier.fillMaxWidth(), contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart) {
        Column(Modifier.fillMaxWidth(0.95f).clip(RoundedCornerShape(16.dp)).background(bg).border(1.dp, tint.copy(alpha = 0.27f), RoundedCornerShape(16.dp)).padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (avatarRes != 0) Image(painterResource(avatarRes), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(29.dp).clip(CircleShape))
                else Box(Modifier.size(29.dp).clip(CircleShape).background(tint.copy(alpha = 0.24f)), contentAlignment = Alignment.Center) { Text(avatar, color = tint, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp) }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(m.authorName.ifBlank { "Участник" }, color = Ab.ink, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        if (m.authorRole.isNotBlank()) { Spacer(Modifier.width(5.dp)); Text(m.authorRole, color = tint, fontSize = 10.sp, fontWeight = FontWeight.Medium) }
                    }
                    Text(supportTimeExact(m.createdAt), color = Ab.dim, fontSize = 10.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(m.body, color = if (isUser) Color(0xFFE1E9FF) else Ab.soft, style = MaterialTheme.typography.bodySmall, lineHeight = 19.sp)
            if (m.hasScreenshot) { Spacer(Modifier.height(8.dp)); SupportScreenshot(state, m) }
        }
    }
}

@Composable
private fun SupportScreenshot(state: AppState, m: SupportTicketMessage) {
    var bitmap by remember(m.id) { mutableStateOf<ImageBitmap?>(null) }
    var loading by remember(m.id) { mutableStateOf(true) }
    var failed by remember(m.id) { mutableStateOf(false) }
    var open by remember(m.id) { mutableStateOf(false) }
    LaunchedEffect(m.id) {
        try { val bytes = state.api.getBytes(m.screenshotUrl); bitmap = decodeSupportBitmap(bytes); if (bitmap == null) failed = true }
        catch (_: Throwable) { failed = true }
        finally { loading = false }
    }
    if (bitmap != null) {
        Image(bitmap!!, contentDescription = "Скриншот к обращению", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().heightIn(min = 130.dp, max = 250.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, Ab.line, RoundedCornerShape(12.dp)).clickable { open = true })
    } else if (loading) {
        Box(Modifier.fillMaxWidth().height(90.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Ab.accent, strokeWidth = 2.dp, modifier = Modifier.size(22.dp)) }
    } else if (failed) {
        Text("Скриншот не загрузился", color = Ab.muted, fontSize = 11.sp)
    }
    if (open && bitmap != null) {
        Dialog(onDismissRequest = { open = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color(0xF0000000)).clickable { open = false }.padding(12.dp), contentAlignment = Alignment.Center) {
                Image(bitmap!!, contentDescription = "Скриншот к обращению", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

private fun decodeSupportBitmap(bytes: ByteArray): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
}
