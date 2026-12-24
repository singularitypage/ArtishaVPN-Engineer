package com.artisha.engineer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.artisha.engineer.AppState
import com.artisha.engineer.data.AdminLive
import com.artisha.engineer.data.AdminOverview
import com.artisha.engineer.data.AdminUser
import com.artisha.engineer.data.ApiException
import com.artisha.engineer.data.Invitation
import com.artisha.engineer.data.Maintenance
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale
import kotlin.math.ceil

private enum class AdminSection(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) { Overview("Обзор", Icons.Rounded.SpaceDashboard), Users("Люди", Icons.Rounded.Group), Invites("Инвайты", Icons.Rounded.MarkEmailRead), Live("Live", Icons.Rounded.MonitorHeart), Sui("S-UI", Icons.Rounded.Dns), Support("Поддержка", Icons.Rounded.SupportAgent), Banner("Баннер", Icons.Rounded.NotificationsActive), Devices("Клиенты", Icons.Rounded.Devices) }

@Composable
fun AdminRoot(state: AppState) {
    val scope = rememberCoroutineScope()
    var section by rememberSaveable { mutableIntStateOf(0) }
    var lastRefresh by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) { state.loadAdmin(); state.loadAdminLive(); state.loadAdminSui(); state.loadAdminTelemetry(); lastRefresh = System.currentTimeMillis() }
    LaunchedEffect(state.adminSupportOpenId) { if (state.adminSupportOpenId != null) section = AdminSection.Support.ordinal }
    LaunchedEffect(section) { if (AdminSection.entries[section] == AdminSection.Sui) state.loadAdminSui(); if (AdminSection.entries[section] == AdminSection.Support) state.loadAdminSupport(); if (AdminSection.entries[section] == AdminSection.Devices) state.loadAdminTelemetry() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Eyebrow("АДМИНИСТРИРОВАНИЕ", Ab.violet); Text("Панель разработчика", style = MaterialTheme.typography.displayMedium) }; TinyIconButton(Icons.Rounded.Refresh, { scope.launch { state.loadAdmin(); state.loadAdminLive(); state.loadAdminSui(); state.loadAdminTelemetry(); if (AdminSection.entries[section] == AdminSection.Support) state.loadAdminSupport(); lastRefresh = System.currentTimeMillis(); state.toast("Данные обновлены") } }, tint = Ab.accent, contentDescription = "Обновить") }
        Spacer(Modifier.height(4.dp)); Text("Пользователи, ключи, приглашения и живое состояние S-UI.", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(14.dp))
        Spacer(Modifier.height(12.dp)); SecondaryButton(if (state.suiPanelLoading) "Открываем S-UI панель…" else "Открыть S-UI панель", icon = Icons.Rounded.OpenInNew, modifier = Modifier.fillMaxWidth(), enabled = !state.suiPanelLoading, onClick = { scope.launch { state.openSuiPanel() } })
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) { AdminSection.entries.forEachIndexed { i, s -> AdminChip(s.label, section == i) { section = i } } }
        Spacer(Modifier.height(16.dp))
        state.adminError?.let { ErrorBox(it) { scope.launch { state.loadAdmin(); state.loadAdminLive() } }; Spacer(Modifier.height(12.dp)) }
        when (AdminSection.entries[section]) {
            AdminSection.Overview -> AdminOverviewSection(state, scope, lastRefresh)
            AdminSection.Users -> AdminUsersSection(state, scope)
            AdminSection.Invites -> AdminInvitesSection(state, scope)
            AdminSection.Live -> AdminLiveSection(state, scope)
            AdminSection.Sui -> AdminSuiSection(state, scope)
            AdminSection.Support -> AdminSupportSection(state, scope)
            AdminSection.Banner -> AdminBannerSection(state, scope)
            AdminSection.Devices -> AdminTelemetrySection(state, scope)
        }
        Spacer(Modifier.height(30.dp))
    }
}

@Composable private fun AdminChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(Modifier.clip(shape).background(if (selected) Ab.accent else Ab.surface).border(1.dp, if (selected) Ab.accent else Ab.line, shape).clickable(onClick = onClick).padding(horizontal = 13.dp, vertical = 8.dp)) { Text(label, color = if (selected) Color(0xFF031322) else Ab.soft, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
}

@Composable private fun AdminOverviewSection(state: AppState, scope: kotlinx.coroutines.CoroutineScope, lastRefresh: Long) {
    val ov = state.adminOverview
    if (ov == null) { if (state.adminLoading) LoadingBox() else EmptyMessage("Нет данных панели"); return }
    val c = ov.counts
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) { MetricTile("Всего", c.total.toString(), "пользователей", Ab.accent, Modifier.weight(1f)); MetricTile("Активны", c.active.toString(), "с доступом", Ab.green, Modifier.weight(1f)) }
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) { MetricTile("Ждут код", c.pending.toString(), "pending", Ab.amber, Modifier.weight(1f)); MetricTile("S-UI ключи", c.keys.toString(), "выпущено", Ab.violet, Modifier.weight(1f)) }
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) { MetricTile("Приостановлены", c.suspended.toString(), "suspended", Ab.red, Modifier.weight(1f)); MetricTile("Инвайты", c.invitesActive.toString(), "активных", Ab.teal, Modifier.weight(1f)) }
        GlassCard { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { StatusDot(if (ov.nodeOnline) Ab.green else Ab.red); Spacer(Modifier.width(7.dp)); Text("Узел " + if (ov.nodeOnline) "online" else "offline", color = Ab.soft, style = MaterialTheme.typography.bodySmall); Spacer(Modifier.weight(1f)); Pill(if (ov.coreApiOnline) "S-UI API ONLINE" else "S-UI API OFFLINE", if (ov.coreApiOnline) Ab.green else Ab.red) }; Spacer(Modifier.height(8.dp)); Text("Снимок обновлён " + timeAgo(lastRefresh / 1000), color = Ab.dim, style = MaterialTheme.typography.bodySmall) }
        SectionLine("ЖУРНАЛ", "Последние события")
        if (ov.audit.isEmpty()) EmptyMessage("Событий пока нет")
        ov.audit.forEach { e -> Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Ab.surface.copy(alpha = 0.7f)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) { IconTile(if (e.action.contains("delete") || e.action.contains("suspend") || e.action.contains("revok")) Icons.Rounded.Warning else Icons.Rounded.History, if (e.action.contains("maintenance")) Ab.amber else Ab.accent, 32.dp); Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(actionTitle(e.action), style = MaterialTheme.typography.titleSmall, color = Ab.ink); Text(e.target.ifBlank { "—" } + " · " + timeAgo(e.at), color = Ab.muted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }; Text(timeAgo(e.at), color = Ab.dim, style = MaterialTheme.typography.bodySmall) } }
    }
}

@Composable private fun AdminUsersSection(state: AppState, scope: kotlinx.coroutines.CoroutineScope) {
    val ov = state.adminOverview
    var selected by remember { mutableStateOf<Long?>(null) }
    var createOpen by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { SectionLine("УПРАВЛЕНИЕ", "Пользователи"); }
        SecondaryButton("Создать аккаунт вручную", icon = Icons.Rounded.PersonAdd, modifier = Modifier.fillMaxWidth(), onClick = { createOpen = true })
        if (ov == null) LoadingBox() else ov.users.forEach { u -> AdminUserCard(u) { selected = u.id } }
        if (ov != null && ov.users.isEmpty()) EmptyMessage("Пользователи не найдены")
    }
    if (createOpen) CreateUserDialog(state, onClose = { createOpen = false })
    selected?.let { id -> UserDetailDialog(state, id) { selected = null } }
}

@Composable private fun AdminUserCard(u: AdminUser, onClick: () -> Unit) {
    val b = u.base
    GlassCard(modifier = Modifier.clickable(onClick = onClick), padding = 13.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(if (b.isAdmin) Ab.violet.copy(alpha = 0.18f) else Ab.accent.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) { Text(b.displayName.take(1).uppercase(), color = if (b.isAdmin) Ab.violet else Ab.accent, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Row(verticalAlignment = Alignment.CenterVertically) { Text(b.displayName, color = Ab.ink, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false)); if (u.isOwner) { Spacer(Modifier.width(5.dp)); Pill("OWNER", Ab.violet) } else if (b.isAdmin) { Spacer(Modifier.width(5.dp)); Pill("ADMIN", Ab.violet) } }; Text(b.email, color = Ab.muted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis); Spacer(Modifier.height(4.dp)); Row(verticalAlignment = Alignment.CenterVertically) { StatusDot(stateColor(b.accessState), 6.dp); Spacer(Modifier.width(4.dp)); Text(accessStateLabel(b.accessState), color = stateColor(b.accessState), fontSize = 10.5.sp); Spacer(Modifier.width(7.dp)); Text(bytesHuman(u.used) + " / " + bytesHuman(u.volume), color = Ab.dim, fontSize = 10.5.sp) } }
            Icon(Icons.Rounded.ChevronRight, null, tint = Ab.dim)
        }
    }
}

@Composable private fun UserDetailDialog(state: AppState, uid: Long, onClose: () -> Unit) {
    val user = state.adminOverview?.users?.firstOrNull { it.id == uid } ?: run { onClose(); return }
    val b = user.base; val scope = rememberCoroutineScope(); val clipboard = LocalClipboardManager.current
    var busy by remember { mutableStateOf(false) }
    var issuedCode by remember(uid) { mutableStateOf<String?>(null) }
    var issuedExpiry by remember(uid) { mutableStateOf(0L) }
    var editLimits by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    fun applyAdmin(path: String, body: JSONObject = JSONObject(), onOk: (JSONObject) -> Unit = {}) { scope.launch { busy = true; try { val o = state.api.adminPost(path, body); state.loadAdmin(); state.loadAdminLive(); onOk(o); state.toast("Готово") } catch (e: ApiException) { state.toast(e.message) } catch (t: Throwable) { state.toast(t.message ?: "Ошибка") } finally { busy = false } } }
    if (confirmDelete) ConfirmDialog("Удалить пользователя?", "Аккаунт " + b.email + " будет удалён вместе с ключом S-UI. Это действие нельзя отменить.", "Удалить", danger = true, onDismiss = { confirmDelete = false }, onConfirm = { confirmDelete = false; applyAdmin("/api/admin/users/" + uid + "/reject") { onClose() } })
    if (editLimits) LimitsDialog(state, user, onClose = { editLimits = false })
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, top = 50.dp, bottom = 16.dp), contentAlignment = Alignment.BottomCenter) {
            GlassCard(Modifier.fillMaxWidth(), color = Color(0xFF0C1E32), line = Ab.lineBright, padding = 18.dp) {
                Column(Modifier.heightIn(max = 690.dp).verticalScroll(rememberScrollState())) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Eyebrow("ПОЛЬЗОВАТЕЛЬ #" + b.id, Ab.violet); Text(b.displayName, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(b.email, color = Ab.muted, style = MaterialTheme.typography.bodySmall) }; TinyIconButton(Icons.Rounded.Close, onClose) }
                    Spacer(Modifier.height(10.dp)); Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { Pill(roleLabel(b.role), if (b.isAdmin) Ab.violet else Ab.accent); Pill(accessStateLabel(b.accessState), stateColor(b.accessState)); if (user.isOwner) Pill("Владелец защищён", Ab.violet) }
                    Spacer(Modifier.height(12.dp))
                    GlassCard(padding = 12.dp) { ProfileLine("Тариф", b.planGb.toString() + " ГБ · " + if (b.planDays > 0) b.planDays.toString() + " дн." else "без срока"); ProfileLine("Использовано", bytesHuman(user.used) + " из " + bytesHuman(user.volume)); ProfileLine("Срок", if (b.planExpiresAt != null) dateTime(b.planExpiresAt) else "не задан"); ProfileLine("S-UI ключ", if (b.suiClientId != null) "#" + b.suiClientId!! + if (user.live) " · live" else "" else "не выпущен"); ProfileLine("Настоящее имя", b.realName.ifBlank { "—" }); ProfileLine("Создан", dateTime(b.createdAt)); ProfileLine("Последний вход", b.lastLoginAt?.let { dateTime(it) } ?: "—") }
                    if (issuedCode != null) { Spacer(Modifier.height(12.dp)); GlassCard(color = Ab.mixGreen, line = Ab.green.copy(alpha = 0.3f), padding = 14.dp) { Eyebrow("КОД ДОСТУПА", Ab.green); Text(issuedCode ?: "", style = MaterialTheme.typography.displaySmall, color = Ab.green, letterSpacing = 3.sp); Text("Действует до " + dateTime(issuedExpiry), color = Ab.muted, style = MaterialTheme.typography.bodySmall); Spacer(Modifier.height(7.dp)); Text("Скопировать код", color = Ab.accent, modifier = Modifier.clickable { clipboard.setText(AnnotatedString(issuedCode ?: "")); state.toast("Код скопирован") }, style = MaterialTheme.typography.labelMedium) } }
                    Spacer(Modifier.height(14.dp))
                    if (b.role == "admin") {
                        if (b.email == state.me?.user?.email) Text("Это твой аккаунт.", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
                        if (user.canDemote) SecondaryButton("Снять права администратора", icon = Icons.Rounded.AdminPanelSettings, modifier = Modifier.fillMaxWidth(), color = Ab.amber, onClick = { applyAdmin("/api/admin/users/" + uid + "/role", JSONObject().put("role", "user")) })
                    } else {
                        if (b.status == "pending") {
                            if (b.accessState == "rejected") { Text("Заявка отклонена. Можно одобрить её без кода.", color = Ab.red, style = MaterialTheme.typography.bodySmall); Spacer(Modifier.height(6.dp)) }
                            PrimaryButton("Одобрить без кода", enabled = !busy, icon = Icons.Rounded.CheckCircle, onClick = { applyAdmin("/api/admin/users/" + uid + "/approve-direct") { onClose() } }); Spacer(Modifier.height(8.dp))
                            if (b.accessState != "rejected") { PrimaryButton("Выдать одноразовый код", enabled = !busy, icon = Icons.Rounded.Password, onClick = { applyAdmin("/api/admin/users/" + uid + "/access-code") { o -> issuedCode = o.optString("code"); issuedExpiry = o.optLong("expires_at") } }); Spacer(Modifier.height(8.dp)); SecondaryButton("Отклонить заявку", enabled = !busy, icon = Icons.Rounded.Cancel, modifier = Modifier.fillMaxWidth(), color = Ab.red, onClick = { applyAdmin("/api/admin/users/" + uid + "/reject-request") { onClose() } }); Spacer(Modifier.height(8.dp)) }
                        }
                        if (b.status == "suspended") { SecondaryButton("Восстановить доступ", icon = Icons.Rounded.Restore, modifier = Modifier.fillMaxWidth(), onClick = { applyAdmin("/api/admin/users/" + uid + "/approve") }); Spacer(Modifier.height(8.dp)) }
                        if (b.status == "active") { SecondaryButton("Перевыпустить ключ", icon = Icons.Rounded.Autorenew, modifier = Modifier.fillMaxWidth(), onClick = { applyAdmin("/api/admin/users/" + uid + "/rotate") }); Spacer(Modifier.height(8.dp)); SecondaryButton("Приостановить доступ", icon = Icons.Rounded.Block, modifier = Modifier.fillMaxWidth(), color = Ab.amber, onClick = { applyAdmin("/api/admin/users/" + uid + "/suspend") }); Spacer(Modifier.height(8.dp)) }
                        SecondaryButton("Изменить лимиты", icon = Icons.Rounded.Tune, modifier = Modifier.fillMaxWidth(), onClick = { editLimits = true }); Spacer(Modifier.height(8.dp))
                        SecondaryButton("Сделать администратором", icon = Icons.Rounded.AdminPanelSettings, modifier = Modifier.fillMaxWidth(), onClick = { applyAdmin("/api/admin/users/" + uid + "/role", JSONObject().put("role", "admin")) }); Spacer(Modifier.height(8.dp))
                        SecondaryButton("Удалить аккаунт", icon = Icons.Rounded.DeleteForever, modifier = Modifier.fillMaxWidth(), color = Ab.red, onClick = { confirmDelete = true })
                    }
                    Spacer(Modifier.height(8.dp)); Text("Закрыть", modifier = Modifier.fillMaxWidth().clickable(onClick = onClose).padding(12.dp), color = Ab.muted, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable private fun ProfileLine(label: String, value: String) { Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) { Text(label, color = Ab.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.4f)); Text(value, color = Ab.ink, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.6f)) } }

@Composable private fun LimitsDialog(state: AppState, user: AdminUser, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var gb by remember(user.id) { mutableStateOf(user.base.planGb.toString()) }
    var days by remember(user.id) { mutableStateOf(if (user.base.planExpiresAt != null) ceil((user.base.planExpiresAt - System.currentTimeMillis() / 1000).coerceAtLeast(0) / 86400.0).toLong().toString() else "0") }
    var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf<String?>(null) }
    Dialog(onDismissRequest = onClose) {
        GlassCard(color = Color(0xFF0C1E32), line = Ab.lineBright) {
            Text("Тариф и лимиты пользователя", style = MaterialTheme.typography.titleLarge); Text(user.base.email, color = Ab.muted, style = MaterialTheme.typography.bodySmall); Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Лайт" to "500", "Плюс" to "1000", "Премиум" to "9999").forEach { (name, value) ->
                    SecondaryButton(name, modifier = Modifier.weight(1f), onClick = { gb = value; days = "30" })
                }
            }
            Spacer(Modifier.height(8.dp))
            AppField(gb, { gb = it.filter { c -> c.isDigit() } }, "Трафик, ГБ", keyboardType = KeyboardType.Number); Spacer(Modifier.height(8.dp)); AppField(days, { days = it.filter { c -> c.isDigit() } }, "Срок, дней от сегодня (0 = бессрочно)", keyboardType = KeyboardType.Number)
            Spacer(Modifier.height(6.dp)); Text("Новые лимиты применяются и к S-UI-клиенту, и к профилю.", color = Ab.muted, style = MaterialTheme.typography.bodySmall); err?.let { Text(it, color = Ab.red, style = MaterialTheme.typography.bodySmall) }; Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { SecondaryButton("Отмена", modifier = Modifier.weight(1f), onClick = onClose); SecondaryButton(if (busy) "Сохраняем…" else "Сохранить", modifier = Modifier.weight(1f), color = Ab.accent, onClick = { val p = gb.toLongOrNull(); val d = days.toLongOrNull(); if (p == null || p !in 1..1000000 || d == null || d < 0) { err = "Проверь значения полей"; return@SecondaryButton }; scope.launch { busy = true; err = null; try { val exp = if (d == 0L) 0L else System.currentTimeMillis() / 1000 + d * 86400; state.api.adminPost("/api/admin/users/" + user.id + "/limits", JSONObject().put("plan_gb", p).put("expires_at", exp)); state.loadAdmin(); state.toast("Лимиты сохранены"); onClose() } catch (e: ApiException) { err = e.message } catch (t: Throwable) { err = t.message } finally { busy = false } } }) }
        }
    }
}

@Composable private fun CreateUserDialog(state: AppState, onClose: () -> Unit) {
    val scope = rememberCoroutineScope(); var email by remember { mutableStateOf("") }; var name by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf<String?>(null) }
    Dialog(onDismissRequest = onClose) { GlassCard(color = Color(0xFF0C1E32), line = Ab.lineBright) { Text("Новый пользователь", style = MaterialTheme.typography.titleLarge); Spacer(Modifier.height(10.dp)); AppField(email, { email = it }, "Email Google-аккаунта", keyboardType = KeyboardType.Email); Spacer(Modifier.height(8.dp)); AppField(name, { name = it }, "Настоящее имя"); err?.let { Text(it, color = Ab.red, style = MaterialTheme.typography.bodySmall) }; Spacer(Modifier.height(10.dp)); PrimaryButton("Создать и выпустить ключ", loading = busy, enabled = email.contains("@") && name.length >= 2, onClick = { scope.launch { busy = true; err = null; try { state.api.adminPost("/api/admin/users", JSONObject().put("email", email.trim()).put("name", name.trim())); state.loadAdmin(); state.toast("Аккаунт создан"); onClose() } catch (e: ApiException) { err = e.message } catch (t: Throwable) { err = t.message } finally { busy = false } } }); Spacer(Modifier.height(8.dp)); Text("Отмена", color = Ab.muted, modifier = Modifier.fillMaxWidth().clickable(onClick = onClose).padding(8.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium) } }
}

@Composable private fun AdminInvitesSection(state: AppState, scope: kotlinx.coroutines.CoroutineScope) {
    val ov = state.adminOverview; val clipboard = LocalClipboardManager.current
    var createOpen by remember { mutableStateOf(false) }; var revokeId by remember { mutableStateOf<Long?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        SectionLine("ПРИГЛАШЕНИЯ", "Инвайты")
        SecondaryButton("Создать приглашение", icon = Icons.Rounded.Add, modifier = Modifier.fillMaxWidth(), onClick = { createOpen = true })
        if (ov == null) LoadingBox() else ov.invitations.forEach { inv ->
            GlassCard(padding = 13.dp) { Row(verticalAlignment = Alignment.CenterVertically) { Pill(inv.state.uppercase(), when (inv.state) { "active" -> Ab.green; "used" -> Ab.blue; "revoked" -> Ab.red; else -> Ab.amber }); Spacer(Modifier.width(7.dp)); Text(inv.email.ifBlank { "Любой Google-аккаунт" }, color = Ab.ink, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }; Spacer(Modifier.height(4.dp)); Text(inv.note.ifBlank { "без заметки" } + " · " + inv.uses + "/" + inv.maxUses + " использований", color = Ab.muted, style = MaterialTheme.typography.bodySmall); CodeText(inv.code, Ab.accent); Spacer(Modifier.height(5.dp)); Text(inv.planGb.toString() + " ГБ / " + inv.planDays.toString() + " дн." + if (inv.expiresAt != null) " · до " + dateShort(inv.expiresAt) else " · бессрочно", color = Ab.soft, style = MaterialTheme.typography.bodySmall); Spacer(Modifier.height(8.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { SecondaryButton("Копировать", icon = Icons.Rounded.ContentCopy, modifier = Modifier.weight(1f), onClick = { clipboard.setText(AnnotatedString(inv.url)); state.toast("Ссылка-приглашение скопирована") }); if (inv.state == "active") SecondaryButton("Отозвать", icon = Icons.Rounded.LinkOff, modifier = Modifier.weight(1f), color = Ab.red, onClick = { revokeId = inv.id }) } }
        }
        if (ov != null && ov.invitations.isEmpty()) EmptyMessage("Активных приглашений нет")
    }
    if (createOpen) CreateInviteDialog(state, onClose = { createOpen = false })
    revokeId?.let { id -> ConfirmDialog("Отозвать приглашение?", "Ссылка перестанет работать для новых входов. Уже активированные пользователи не пострадают.", "Отозвать", danger = true, onDismiss = { revokeId = null }, onConfirm = { revokeId = null; scope.launch { try { state.api.adminDelete("/api/admin/invitations/" + id); state.loadAdmin(); state.toast("Приглашение отозвано") } catch (e: ApiException) { state.toast(e.message) } } }) }
}

@Composable private fun CreateInviteDialog(state: AppState, onClose: () -> Unit) {
    val scope = rememberCoroutineScope(); var email by remember { mutableStateOf("") }; var note by remember { mutableStateOf("") }; var gb by remember { mutableStateOf("1000") }; var days by remember { mutableStateOf("30") }; var expire by remember { mutableStateOf("7") }; var uses by remember { mutableStateOf("1") }; var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf<String?>(null) }
    Dialog(onDismissRequest = onClose) { GlassCard(Modifier.heightIn(max = 680.dp), color = Color(0xFF0C1E32), line = Ab.lineBright) { Column(Modifier.verticalScroll(rememberScrollState())) { Text("Новое приглашение", style = MaterialTheme.typography.titleLarge); Spacer(Modifier.height(9.dp)); AppField(email, { email = it }, "Email (необязательно)", keyboardType = KeyboardType.Email); Spacer(Modifier.height(6.dp)); AppField(note, { note = it }, "Заметка"); Spacer(Modifier.height(6.dp)); Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) { AppField(gb, { gb = it.filter { c -> c.isDigit() } }, "ГБ", Modifier.weight(1f), keyboardType = KeyboardType.Number); AppField(days, { days = it.filter { c -> c.isDigit() } }, "Дней", Modifier.weight(1f), keyboardType = KeyboardType.Number) }; Spacer(Modifier.height(6.dp)); Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) { AppField(expire, { expire = it.filter { c -> c.isDigit() } }, "Ссылка живёт, дн.", Modifier.weight(1f), keyboardType = KeyboardType.Number); AppField(uses, { uses = it.filter { c -> c.isDigit() } }, "Активаций", Modifier.weight(1f), keyboardType = KeyboardType.Number) }; err?.let { Text(it!!, color = Ab.red, style = MaterialTheme.typography.bodySmall) }; Spacer(Modifier.height(10.dp)); PrimaryButton("Создать", loading = busy, onClick = { val a = gb.toLongOrNull(); val b = days.toLongOrNull(); val c = expire.toLongOrNull(); val d = uses.toLongOrNull(); if (a == null || b == null || c == null || d == null) { err = "Заполни числовые поля"; return@PrimaryButton }; scope.launch { busy = true; err = null; try { val o = JSONObject().put("email", email.trim()).put("note", note.trim()).put("plan_gb", a).put("plan_days", b).put("expires_days", c).put("max_uses", d); state.api.adminPost("/api/admin/invitations", o); state.loadAdmin(); state.toast("Приглашение создано"); onClose() } catch (e: ApiException) { err = e.message } catch (t: Throwable) { err = t.message } finally { busy = false } } }); Spacer(Modifier.height(5.dp)); Text("Отмена", color = Ab.muted, modifier = Modifier.fillMaxWidth().clickable(onClick = onClose).padding(8.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium) } } }
}

@Composable private fun AdminLiveSection(state: AppState, scope: kotlinx.coroutines.CoroutineScope) {
    LaunchedEffect(Unit) { while (isActive) { state.loadAdminLive(); delay(2200) } }
    val lv = state.adminLive; var confirm by remember { mutableStateOf<String?>(null) }
    if (confirm != null) ConfirmDialog(if (confirm == "stop") "Выключить S-UI?" else "Перезагрузить ядро S-UI?", "Это может ненадолго прервать подключения пользователей.", if (confirm == "stop") "Выключить" else "Перезагрузить", danger = true, onDismiss = { confirm = null }, onConfirm = { val a = confirm; confirm = null; scope.launch { try { state.api.adminPost("/api/admin/core/" + a); state.loadAdminLive(); state.loadAdmin(); state.toast("Команда выполнена") } catch (e: ApiException) { state.toast(e.message) } } })
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLine("S-UI LIVE-МОНИТОРИНГ", "Ядро и сеть")
        if (lv == null) { LoadingBox(); return }
        GlassCard { Row(verticalAlignment = Alignment.CenterVertically) { StatusDot(if (lv.active) Ab.green else Ab.red); Spacer(Modifier.width(7.dp)); Text(if (lv.active) "S-UI ONLINE" else "S-UI OFFLINE", color = if (lv.active) Ab.green else Ab.red, style = MaterialTheme.typography.labelMedium); Spacer(Modifier.weight(1f)); Pill(lv.serviceSystemdFor(), Ab.muted) }; Spacer(Modifier.height(10.dp)); Text(lv.coreStateLabel(), style = MaterialTheme.typography.displaySmall, color = if (lv.core.running) Ab.green else Ab.amber); Text("Core " + (lv.core.appVersion ?: "—") + " · uptime " + uptimeHuman(lv.core.uptimeS), color = Ab.muted, style = MaterialTheme.typography.bodySmall) }
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) { MetricTile("CPU", (lv.core.cpuPercent?.let { String.format(Locale.US, "%.1f", it) } ?: "—") + "%", "нагрузка", Ab.accent, Modifier.weight(1f)); MetricTile("RAM", (lv.core.memoryPercent?.let { String.format(Locale.US, "%.1f", it) } ?: "—") + "%", bytesHuman(lv.core.memoryUsed ?: 0) + " / " + bytesHuman(lv.core.memoryTotal ?: 0), Ab.violet, Modifier.weight(1f)) }
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) { MetricTile("Клиенты", (lv.core.clients ?: 0).toString(), "S-UI", Ab.green, Modifier.weight(1f)); MetricTile("Потоки", (lv.core.threads ?: 0).toString(), "inbounds " + (lv.core.inbounds ?: 0), Ab.amber, Modifier.weight(1f)) }
        GlassCard { Text("Трафик сейчас", style = MaterialTheme.typography.titleMedium); Spacer(Modifier.height(7.dp)); Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) { MetricTile("RX", speedHuman(lv.throughput.rxBytesPerSecond), bytesHuman(lv.throughput.rxTotalBytes) + " всего", Ab.accent, Modifier.weight(1f)); MetricTile("TX", speedHuman(lv.throughput.txBytesPerSecond), bytesHuman(lv.throughput.txTotalBytes) + " всего", Ab.green, Modifier.weight(1f)) }; Spacer(Modifier.height(8.dp)); Text("Латентность S-UI API: " + (lv.core.latencyMs?.let { String.format(Locale.US, "%.1f", it) + " мс" } ?: "—"), color = Ab.muted, style = MaterialTheme.typography.bodySmall) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { SecondaryButton("Рестарт ядра", icon = Icons.Rounded.Autorenew, modifier = Modifier.weight(1f), onClick = { confirm = "restart" }); SecondaryButton(if (lv.active) "Стоп S-UI" else "Старт S-UI", icon = if (lv.active) Icons.Rounded.StopCircle else Icons.Rounded.PlayCircle, modifier = Modifier.weight(1f), color = if (lv.active) Ab.amber else Ab.green, onClick = { if (lv.active) confirm = "stop" else scope.launch { try { state.api.adminPost("/api/admin/core/start"); state.loadAdminLive(); state.toast("S-UI запущен") } catch (e: ApiException) { state.toast(e.message) } } }) }
        InfoBanner("Показатели обновляются автоматически каждые 2 секунды. Не перезапускай S-UI без необходимости.")
    }
}
private fun AdminLive.serviceSystemdFor(): String = if (active) "systemd: " + systemd else "systemd: " + systemd
private fun AdminLive.coreStateLabel(): String = when (core.state) { "running" -> "Ядро работает"; "disabled" -> "Ядро выключено"; "inactive" -> "Ядро неактивно"; else -> "Ядро: " + core.state }

@Composable private fun AdminBannerSection(state: AppState, scope: kotlinx.coroutines.CoroutineScope) {
    val current = state.adminLive?.maintenance ?: state.monitor?.maintenance
    var enabled by remember(current?.updatedAt) { mutableStateOf(current?.enabled ?: false) }
    var message by remember(current?.updatedAt) { mutableStateOf(current?.message ?: "") }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { state.loadAdminLive() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLine("LANDING", "Важный баннер")
        Text("Показывается на главной странице сайта и в приложении. Если включён, сообщение видят все пользователи.", color = Ab.muted, style = MaterialTheme.typography.bodySmall)
        GlassCard { Row(verticalAlignment = Alignment.CenterVertically) { Text("Показывать баннер", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f)); Switch(enabled, { enabled = it }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Ab.accent, uncheckedTrackColor = Ab.line)) }; Spacer(Modifier.height(10.dp)); AppField(message, { message = it.take(180) }, "Текст сообщения", singleLine = false); Spacer(Modifier.height(6.dp)); Text(message.length.toString() + " / 180", color = Ab.dim, style = MaterialTheme.typography.bodySmall) }
        PrimaryButton(if (busy) "Сохраняем…" else "Сохранить баннер", loading = busy, onClick = { scope.launch { busy = true; try { state.api.adminPost("/api/admin/maintenance", JSONObject().put("enabled", enabled).put("message", message)); state.loadAdminLive(); state.loadAdmin(); state.reloadPublic(); state.toast("Баннер сохранён") } catch (e: ApiException) { state.toast(e.message) } catch (t: Throwable) { state.toast(t.message ?: "Ошибка") } finally { busy = false } } })
        InfoBanner("Если текст пустой, сервер подставит стандартное сообщение о технических работах.")
    }
}
